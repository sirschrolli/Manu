// Was ein Soldat tut: erst sehen, ob ein Feind da ist – dann kämpft er nach seiner Art (fight.js) –, sonst folgt er, hält Stellung oder geht Streife.
import { system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { particle } from "../../core/fx.js";
import { afterDamage } from "../../core/damage.js";
import { chance, rand } from "../../core/vec.js";
import { STROLL, standNear } from "../../core/walk.js";
import { hands, sees, vantage } from "../blows.js";
import { FIGHT, bar, everyFighter, fullLife, hunters, isBarred, life, mend, wake } from "../fighter.js";
import { go, halt, pace, place, turn, turnTo } from "../march.js";
import { foesOf } from "../scene.js";
import { allied, foeByRule, foeRule, kindOf, lordsAllied, outOfPlay, sideOf } from "../sides.js";
import { fight } from "../fight.js";
import { onTheMove, slotOf, towed, tracksOf } from "./follow.js";
import { lordOf, note } from "./men.js";
import { mealtime } from "./provisions.js";
import { tend } from "./steed.js";
import { FOLLOW, HOLD } from "./types.js";
import { LEGEND_RANGE } from "./veterancy.js";

const SIGHT = 32, LEASH = 20, RIOT = 32;
/** Einen Befehl führt er aus, bis der Gegner so weit fort ist oder er ihn so lange (Sekunden) nicht mehr gesehen hat: Wer eine Burg stürmt, sieht ihren Herrn erst im
 *  Thronsaal. */
const ORDERED = { far: 110, unseen: 90 };

// ------------------------------------------------------------------------------------------------ Feinde
/** Herr -> (Wesen -> bis wann): Wer den Herrn oder einen der Seinen angriff, und wen der Herr angriff. */
const grudges = new Map();
export function grudge(lord, entity, ticks = 400) {
  if (!grudges.has(lord)) grudges.set(lord, new Map());
  grudges.get(lord).set(entity.id, system.currentTick + ticks);
}
export const bears = (lord, id) => (grudges.get(lord)?.get(id) ?? 0) > system.currentTick;
system.runInterval(() => {
  for (const [lord, foes] of grudges) {
    for (const [id, until] of foes) if (until < system.currentTick) foes.delete(id);
    if (!foes.size) grudges.delete(lord);
  }
}, 200);

/** Einen anderen Spieler (und was ihm gehört) greift ein Heer nur an, wo Spieler gegen Spieler erlaubt ist – oder in einer Fehde (foeRule). */
const sparedPlayer = (own, side, entity) => {
  if (!side.lord || !own.lord || side.lord === own.lord) return false;
  return lordsAllied(side.lord, own.lord) || !world.gameRules.pvp && !(entity && foeByRule(own, { e: entity, id: entity.id, kind: kindOf(entity), side }));
};

/** Darf er dieses Wesen überhaupt angreifen? */
export function mayAttack(f, entity) {
  if (!alive(entity) || entity.id === f.id || outOfPlay(entity) || kindOf(entity).inanimate) return false;
  const side = sideOf(entity);
  return !allied(f.side, side) && !sparedPlayer(f.side, side, entity);
}

/** Wen greift ein Heer dieses Herrn von sich aus an? Wird für den ganzen Trupp gemeinsam gefragt (scene.js). */
function hostile(own, seen) {
  const { kind, side } = seen;
  if (allied(own, side) || kind.player && outOfPlay(seen.e)) return false;
  const ruled = foeByRule(own, seen);
  if (ruled !== undefined) return ruled;
  if (own.lord && bears(own.lord, seen.id)) return !sparedPlayer(own, side, seen.e);
  return kind.monster || kind.bandit;                                       // (seit Java 1.1.4 auch Creeper, siehe ../fuse.js)
}
/** Bürger, die sich gegen ihren Herrn erheben: Sein Heer und das seiner Mitregenten stellen sich vor ihn (town/reign.js). */
foeRule((side, { e, kind }) => (side.lord && kind.people && ask("rebel_against", { entity: e, lord: side.lord }, false) ? true : undefined));
/** Wer Stellung hält, jagt niemanden weit weg vom Posten – im Aufstand etwas weiter. */
const leashed = (f, seen) => {
  const post = f.me.m !== FOLLOW && f.me.p;
  return !!post && Math.hypot(seen.p.x - post[0], seen.p.y - post[1], seen.p.z - post[2]) > (seen.kind.people ? RIOT : LEASH);
};
/** Ist das ein Feind, den er von sich aus angreift? */
export const isFoe = (f, seen) => hostile(f.side, seen) && !leashed(f, seen);
/** Seine Feinde im Umkreis. */
const foesNear = (f, at, radius) => foesOf(f.side, f.entity.dimension, at, hostile).filter(seen => seen.e.isValid && Math.hypot(seen.p.x - at.x, seen.p.y - at.y, seen.p.z - at.z) <= radius && alive(seen.e));
/** Sieht er ihn? Ein Schütze, der Stellung hält, auch über die Brüstung seiner Mauer hinweg. */
const spots = (f, target) => (f.type.ranged && f.me.m === HOLD ? !!vantage(f, target) : sees(f.entity, target));
/** Der günstigste Gegner in Sicht: nah, und nicht schon von vielen angegangen. */
function pick(f, now) {
  const { entity } = f, at = entity.location, list = [];
  for (const seen of foesOf(f.side, entity.dimension, at, hostile)) {
    const far = Math.hypot(seen.p.x - at.x, seen.p.y - at.y, seen.p.z - at.z);
    if (far > SIGHT || !seen.e.isValid || f.ignore?.id === seen.id && f.ignore.until > now || leashed(f, seen) || (!f.type.ranged || far > 17) && isBarred(f, seen.id, seen.p)) continue;
    list.push([far + Math.min(4, hunters(seen.id, now)) * (f.type.ranged ? 1 : 3), seen.e]);
  }
  list.sort((a, b) => a[0] - b[0]);
  for (let i = 0; i < list.length && i < 4; i++) if (alive(list[i][1]) && spots(f, list[i][1])) return list[i][1];
  return undefined;
}

/** Nimmt sich ein Ziel vor. */
export function setTarget(f, entity, { ordered = false } = {}) {
  const before = f.target;
  f.target = entity;
  f.ordered = ordered && entity ? entity.id : undefined;
  f.unseen = 0;
  if (entity) wake(f);
  if (entity && !before) for (const fn of spotters) fn(f, entity);
}
const spotters = [];
/** `fn(soldat, feind)`: Er hat gerade einen Feind entdeckt (die Wachen melden Eindringlinge, siehe land.js). */
export const onSpot = fn => void spotters.push(fn);

/** So weit lässt sich das Gefolge zurückfallen, wenn sein Herr weiterzieht: Dann lässt es vom Gegner ab und kommt nach. (In Java kämpft es dort zu Ende, und der Herr
 *  steht siebzig Blöcke weiter allein da.) Bleibt er stehen, kämpfen sie fertig; ein Befehl anzugreifen geht immer vor. */
const LEFT = 30;
function leftBehind(f, q, now) {
  const lord = lordOf(f.me);
  if (!lord?.isValid || !alive(lord) || lord.dimension.id !== f.entity.dimension.id || !onTheMove(lord, now)) return false;
  const p = lord.location;
  return Math.hypot(p.x - q.x, p.z - q.z) > LEFT;
}
function aim(f, now) {
  const { entity, target } = f;
  if (target) {
    const ordered = f.ordered === target.id;
    if (!target.isValid || !alive(target) || outOfPlay(target) || target.dimension.id !== entity.dimension.id) f.target = undefined;
    else if (now >= (f.check ?? 0)) {
      f.check = now + 20;
      const p = target.location, q = entity.location, far = Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z), post = f.me.m !== FOLLOW && f.me.p;
      f.unseen = spots(f, target) ? 0 : (f.unseen ?? 0) + 1;
      if (!ordered && !f.wish && f.me.m === FOLLOW && leftBehind(f, q, now)) {
        f.target = undefined;
        f.letGo = now + 100;
      } else if (far > (ordered ? ORDERED.far : SIGHT * 1.3) || f.unseen > (ordered ? ORDERED.unseen : 4) || post && !ordered && Math.hypot(p.x - post[0], p.z - post[2]) > LEASH + 14 || !mayAttack(f, target)) f.target = undefined;
    }
    if (f.target) {
      // kommt er nicht heran, weil andere davorstehen, nimmt er den Nächsten, der sich bietet
      if (!ordered && f.move?.slow >= 4) {
        const other = pick(f, now);
        if (other && other.id !== target.id) setTarget(f, other);
      }
      return;
    }
    hands(f, 0);
  }
  if (now < (f.letGo ?? 0)) return;
  // erst, wer ihm im Weg steht, dann der Befehl, dann alle anderen
  const found = pick(f, now), p = entity.location, q = found?.location, close = !!q && Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z) < 5;
  if (!close && f.wish && resume(f, now)) return;
  if (found) setTarget(f, found);
}

/** So lange (Ticks) erinnert er sich an einen Befehl anzugreifen. */
const WISH = 6000;
/** Der Herr befiehlt: Greif diesen an. Der Befehl bleibt bestehen, auch wenn ihn unterwegs einer stellt oder gerade kein Weg hinführt – bis der Gegner fällt oder ein
 *  anderer Befehl kommt (men.js: order). */
export function command(f, target) {
  f.wish = { id: target.id, until: system.currentTick + WISH, again: 0 };
  setTarget(f, target, { ordered: true });
}
function resume(f, now) {
  const { wish } = f;
  if (now >= wish.until) return f.wish = undefined, false;
  if (now < wish.again) return false;
  wish.again = now + 40;
  const target = world.getEntity(wish.id);
  if (!target?.isValid) return false;
  if (!alive(target) || !mayAttack(f, target)) return f.wish = undefined, false;
  const p = target.location, q = f.entity.location;
  if (target.dimension.id !== f.entity.dimension.id || Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z) > ORDERED.far || isBarred(f, target.id, p)) return false;
  setTarget(f, target, { ordered: true });
  return true;
}

/** Der Weg zu einem Ziel durch eine Bresche: `fn(soldat, ziel, jetzt)` -> Ort oder nichts (realm/storm.js). */
export const ways = [];
/** Ein Soldat findet keinen Weg zu dem, den er angreifen soll: `fn(soldat, ziel)`. */
export const thwarted = [];
/** Dorthin kommt er nicht: eine Weile andere Gegner suchen. `shut`: Es führt kein Weg hin – das wissen dann auch seine Kameraden. */
export function giveUp(f, shut = false) {
  const { target } = f;
  if (target) f.ignore = { id: target.id, until: system.currentTick + 160 };
  if (target?.isValid && shut) {
    // Steht eine Bresche offen, liegt es nur an ihm (er steckt im Graben oder im Gedränge): Er versucht es gleich noch einmal, die anderen laufen weiter
    if (mind.via(f, target, system.currentTick)) {
      if (f.wish) f.wish.again = system.currentTick + 60;
    } else {
      if (!isBarred(f, target.id, target.location)) bar(f, target);
      if (f.ordered === target.id) for (const fn of thwarted) fn(f, target);
    }
  }
  f.target = undefined;
  halt(f);
  hands(f, 0);
}

/** Was fight.js von einem Soldaten wissen will. */
export const mind = {
  near: foesNear, giveUp, holds: f => f.me.m === HOLD,
  via(f, target, now) {
    for (const fn of ways) {
      const at = fn(f, target, now);
      if (at) return at;
    }
    return undefined;
  },
};

// Wer dem Herrn etwas tut, bekommt es mit seinem Heer zu tun – und wen er selbst angreift, ebenso
afterDamage("Heer verteidigt den Herrn", ({ target, attacker }) => {
  if (!attacker?.isValid || !target?.isValid || attacker.id === target.id) return;
  const foe = target.typeId === "minecraft:player" ? [target.id, attacker] : attacker.typeId === "minecraft:player" ? [attacker.id, target] : undefined;
  if (foe && alive(foe[1]) && !kindOf(foe[1]).inanimate && !allied({ lord: foe[0] }, sideOf(foe[1]))) grudge(foe[0], foe[1]);
});

// ------------------------------------------------------------------------------------------------ Denken
/** Andere Aufgaben, die vorgehen (Belagerungswaffe bedienen, im Zelt schlafen …): `fn(soldat, jetzt)` gibt wahr zurück, solange er beschäftigt ist – oder die Ticks bis zum nächsten Mal. */
export const duties = [];
export const duty = fn => void duties.push(fn);

export function think(f, now) {
  if (now >= (f.chore ?? 0)) {
    f.chore = now + 20;
    chores(f, now);
    if (!f.entity.isValid) return undefined;
  }
  for (const fn of duties) {
    const busy = fn(f, now);
    if (busy) return busy === true ? undefined : busy;
  }
  if (f.type.mounted && tend(f, now)) return undefined;
  aim(f, now);
  return f.target ? fight(f, now) : atEase(f, now);
}

/** Einmal je Sekunde: erholen, essen, die Leute des Hauptmanns stärken. */
function chores(f, now) {
  const { me, entity, type } = f, master = me.r >= 3;
  // Außerhalb des Kampfes heilen Wunden – ein Lebenspunkt alle vier Sekunden, ein Meister doppelt so schnell, im Zelt und nach warmem Essen auch
  if (!me.hu && now - f.lastHurt > (master ? 120 : 200)) {
    const every = 4 / (master ? 2 : 1) / (f.resting === 1 ? 2 : 1) / (me.hm === Math.floor(world.getAbsoluteTime() / 24000) ? 2 : 1);
    if (life(f) < fullLife(f)) mend(f, 1 / every);
  }
  if (type.id === "captain") rally(f, 12, mate => (mate.brave = now + 60));
  if (me.r === 4) rally(f, LEGEND_RANGE, mate => (mate.taught = now + 60));
  if (me.r === 4 && chance(0.6)) {
    const p = entity.location;
    particle(entity.dimension, "dust", { x: p.x + rand(-0.3, 0.3), y: p.y + rand(0.3, 1.8), z: p.z + rand(-0.3, 0.3) }, { color: 0xf2c14e, size: 0.55 });
  }
  f.minute = (f.minute ?? Math.floor(Math.random() * 5)) + 1;
  if (f.minute % 5 === 0) {
    if (me.n) mealtime(f);
    note(f);
  }
}
/** Die Seinen im Umkreis: Beim Hauptmann schlagen sie härter zu und halten mehr aus, neben einer Legende lernen sie schneller. */
function rally(f, radius, fn) {
  const p = f.entity.location;
  for (const mate of everyFighter()) {
    if (!mate.me || mate === f && f.type.id !== "captain" || !mate.entity.isValid || mate.entity.dimension.id !== f.entity.dimension.id || !allied(f.side, mate.side)) continue;
    const q = mate.entity.location;
    if (Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z) <= radius) fn(mate);
  }
}

// ------------------------------------------------------------------------------------------------ Wenn kein Feind da ist
function atEase(f, now) {
  hands(f, 0);
  const { me, type, entity } = f;
  if (me.m === FOLLOW) return follow(f, now);
  if (!me.p) return halt(f);
  const post = { x: me.p[0] + 0.5, y: me.p[1], z: me.p[2] + 0.5 }, p = entity.location, far = Math.hypot(p.x - post.x, p.z - post.z);
  if (me.m === HOLD) {
    if (far <= 0.7 && Math.abs(p.y - post.y) < 2) {
      halt(f);
      if (me.y !== undefined && now - (f.stood ?? 0) > 20) turn(entity, me.y);
    } else {
      f.stood = now;
      if (go(f, post, { speed: pace(type.speed), reach: 0.6 }) === "stuck") astray(f, post, now);
    }
    return undefined;
  }
  // Streife: gemächlich um den Posten, mit Pausen
  if (far > 10 && !f.stroll) f.stroll = post;
  if (f.stroll) {
    const state = go(f, f.stroll, { speed: far > 12 ? pace(type.speed) : STROLL, reach: 1 });
    if (state === "stuck" && f.stroll === post) astray(f, post, now);
    if (state !== "going") {
      f.stroll = undefined;
      f.pause = now + 80 + Math.floor(Math.random() * 160);
    }
  } else if (now >= (f.pause ?? 0)) {
    const a = Math.random() * Math.PI * 2, d = 2 + Math.random() * 6;
    f.stroll = standNear(entity.dimension, { x: post.x + Math.cos(a) * d, y: post.y, z: post.z + Math.sin(a) * d }, { to: 2, up: 2, down: 3 });
    f.pause = now + 60;
  }
  return undefined;
}

/** Er kommt nicht zu seinem Posten (eingemauert, abgestürzt): Nach einer Weile steht er wieder dort. */
function astray(f, post, now) {
  if (!f.lost) f.lost = now;
  if (now - f.lost < 300) return;
  f.lost = undefined;
  const spot = standNear(f.entity.dimension, post, { to: 3 });
  if (spot) place(f, spot);
}

/** Steckt er in einer Grube, sitzt er auf einem Baum? Fünf Sekunden am selben Fleck kein Weg zu seinem Herrn: Dann holt ihn der heraus, auch wenn er nah ist. */
function trapped(f, p, now) {
  const pit = f.pit;
  if (!pit || now - pit.last > 60 || Math.hypot(p.x - pit.x, p.z - pit.z) > 1.5) return f.pit = { x: p.x, z: p.z, since: now, last: now }, false;
  pit.last = now;
  if (now - pit.since < 100) return false;
  f.pit = undefined;
  return true;
}
function follow(f, now) {
  const lord = lordOf(f.me), { entity, type } = f;
  if (!lord || !alive(lord) || lord.dimension.id !== entity.dimension.id || lord.getGameMode() === "Spectator") return halt(f);
  const p = entity.location, q = lord.location, far = Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z);
  // zu weit zurück: Er holt ihn ein, sobald der Herr festen Boden unter den Füßen (oder Hufen) hat. Schwimmt oder klettert der, läuft er ihm nach wie immer
  if (far > 24) {
    if (towed(f, lord)) return FIGHT;
    if (far > 60) return halt(f);
  }
  const slot = slotOf(f, lord, now), off = Math.hypot(p.x - slot.x, p.z - slot.z), live = () => (lord.isValid ? slotOf(f, lord, system.currentTick) : slot);
  // steht der Herr still, rückt niemand mehr nach, der nah genug ist
  if (slot.still && far < 9 && off < 4 || off < 0.8) {
    halt(f);
    if (far < 12 && chance(0.02)) turnTo(f, q);
    return undefined;
  }
  // wer zurückliegt, beeilt sich
  const speed = Math.min(0.34, pace(type.speed, 1.1) * (off > 6 ? 1.35 : off > 3 ? 1.12 : 1));
  const state = go(f, slot, { speed, reach: 0.7, live, tracks: tracksOf(lord) });
  if (state === "stuck" && (far > 12 || trapped(f, p, now))) towed(f, lord);
  return state === "there" && slot.still ? undefined : FIGHT;
}
