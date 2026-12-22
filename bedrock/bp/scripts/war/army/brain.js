// Was ein Soldat tut: erst sehen, ob ein Feind da ist – dann kämpft er nach seiner Art (fight.js) –, sonst folgt er, hält Stellung oder geht Streife.
import { system, world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { particle } from "../../core/fx.js";
import { afterDamage } from "../../core/damage.js";
import { chance, rand } from "../../core/vec.js";
import { STROLL, standNear } from "../../core/walk.js";
import { sees } from "../blows.js";
import { everyFighter, fullLife, life, mend } from "../fighter.js";
import { go, halt, place, turn, turnTo } from "../march.js";
import { nearest } from "../scene.js";
import { allied, foeByRule, kindOf, lordsAllied, outOfPlay, sideOf } from "../sides.js";
import { fight } from "./fight.js";
import { slotOf, towed } from "./follow.js";
import { hands, lordOf, note } from "./men.js";
import { mealtime } from "./provisions.js";
import { tend } from "./steed.js";
import { FOLLOW, HOLD, PATROL, pace } from "./types.js";

const SIGHT = 32, LEASH = 20;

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
const sparedPlayer = (f, side, entity) => {
  if (!side.lord || !f.side.lord || side.lord === f.side.lord) return false;
  return lordsAllied(side.lord, f.side.lord) || !world.gameRules.pvp && !(entity && foeByRule(f, { e: entity, id: entity.id, kind: kindOf(entity), side }));
};

/** Darf er dieses Wesen überhaupt angreifen? */
export function mayAttack(f, entity) {
  if (!alive(entity) || entity.id === f.id || outOfPlay(entity) || kindOf(entity).inanimate) return false;
  const side = sideOf(entity);
  return !allied(f.side, side) && !sparedPlayer(f, side, entity);
}

/** Ist das ein Feind, den er von sich aus angreift? */
export function isFoe(f, seen) {
  const { kind, side } = seen;
  if (allied(f.side, side) || kind.player && outOfPlay(seen.e)) return false;
  const post = f.me.m !== FOLLOW && f.me.p, far = post ? Math.hypot(seen.p.x - post[0], seen.p.y - post[1], seen.p.z - post[2]) : 0;
  const ruled = foeByRule(f, seen);
  if (ruled !== undefined) return ruled && far <= LEASH + 12;
  if (far > LEASH) return false;                                          // wer Stellung hält, jagt niemanden weit weg vom Posten
  if (f.side.lord && bears(f.side.lord, seen.id)) return !sparedPlayer(f, side, seen.e);
  return (kind.monster || kind.bandit) && !kind.creeper;
}

/** Nimmt sich ein Ziel vor. */
export function setTarget(f, entity, { ordered = false } = {}) {
  const before = f.target;
  f.target = entity;
  f.ordered = ordered && entity ? entity.id : undefined;
  f.unseen = 0;
  if (entity && !before) for (const fn of spotters) fn(f, entity);
}
const spotters = [];
/** `fn(soldat, feind)`: Er hat gerade einen Feind entdeckt (die Wachen melden Eindringlinge, siehe land.js). */
export const onSpot = fn => void spotters.push(fn);

function aim(f, now) {
  const { entity, target } = f;
  if (target) {
    const ordered = f.ordered === target.id;
    if (!target.isValid || !alive(target) || outOfPlay(target) || target.dimension.id !== entity.dimension.id) f.target = undefined;
    else if (now >= (f.check ?? 0)) {
      f.check = now + 20;
      const p = target.location, q = entity.location, far = Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z), post = f.me.m !== FOLLOW && f.me.p;
      f.unseen = sees(entity, target) ? 0 : (f.unseen ?? 0) + 1;
      if (far > (ordered ? 64 : SIGHT * 1.3) || f.unseen > (ordered ? 20 : 4) || post && !ordered && Math.hypot(p.x - post[0], p.z - post[2]) > LEASH + 14 || !mayAttack(f, target)) f.target = undefined;
    }
    if (f.target) return;
    f.look = 0;
    hands(f, 0);
  }
  if (now < (f.look ?? 0)) return;
  f.look = now + 10;
  const found = nearest(entity.dimension, entity.location, SIGHT, seen => (f.ignore?.id !== seen.id || f.ignore.until < now) && isFoe(f, seen) && sees(entity, seen.e));
  if (found) setTarget(f, found.e);
}

/** Dorthin kommt er nicht: eine Weile andere Gegner suchen. */
export function giveUp(f, ticks = 100) {
  if (f.target) f.ignore = { id: f.target.id, until: system.currentTick + ticks };
  f.target = undefined;
  hands(f, 0);
}

// Wer dem Herrn etwas tut, bekommt es mit seinem Heer zu tun – und wen er selbst angreift, ebenso
afterDamage("Heer verteidigt den Herrn", ({ target, attacker }) => {
  if (!attacker?.isValid || !target?.isValid || attacker.id === target.id) return;
  const foe = target.typeId === "minecraft:player" ? [target.id, attacker] : attacker.typeId === "minecraft:player" ? [attacker.id, target] : undefined;
  if (foe && alive(foe[1]) && !kindOf(foe[1]).inanimate && !allied({ lord: foe[0] }, sideOf(foe[1]))) grudge(foe[0], foe[1]);
});

// ------------------------------------------------------------------------------------------------ Denken
/** Andere Aufgaben, die vorgehen (Belagerungswaffe bedienen, im Zelt schlafen …): `fn(soldat, jetzt)` gibt wahr zurück, solange er beschäftigt ist. */
export const duties = [];
export const duty = fn => void duties.push(fn);

export function think(f, now) {
  if (now >= (f.chore ?? 0)) {
    f.chore = now + 20;
    chores(f, now);
    if (!f.entity.isValid) return;
  }
  for (const fn of duties) if (fn(f, now)) return;
  if (f.type.mounted && tend(f, now)) return;
  aim(f, now);
  if (f.target) fight(f, now);
  else atEase(f, now);
}

/** Einmal je Sekunde: erholen, essen, die Leute des Hauptmanns stärken. */
function chores(f, now) {
  const { me, entity, type } = f, master = me.r >= 3;
  // Außerhalb des Kampfes heilen Wunden – ein Lebenspunkt alle vier Sekunden, ein Meister doppelt so schnell, im Zelt und nach warmem Essen auch
  if (!me.hu && now - f.lastHurt > (master ? 120 : 200)) {
    const every = 4 / (master ? 2 : 1) / (f.resting === 1 ? 2 : 1) / (me.hm === Math.floor(world.getAbsoluteTime() / 24000) ? 2 : 1);
    if (life(f) < fullLife(f)) mend(f, 1 / every);
  }
  if (type.id === "captain") inspire(f, now);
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
/** Der Hauptmann: Wer bis zwölf Blöcke bei ihm steht, schlägt härter zu und hält mehr aus. */
function inspire(f, now) {
  const p = f.entity.location;
  for (const mate of everyFighter()) {
    if (!mate.me || !mate.entity.isValid || mate.entity.dimension.id !== f.entity.dimension.id || !allied(f.side, mate.side)) continue;
    const q = mate.entity.location;
    if (Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z) <= 12) mate.brave = now + 60;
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

function follow(f, now) {
  const lord = lordOf(f.me), { entity, type } = f;
  if (!lord || !alive(lord) || lord.dimension.id !== entity.dimension.id || lord.getGameMode() === "Spectator") return halt(f);
  const p = entity.location, q = lord.location, far = Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z);
  if (far > 24) return towed(f, lord);
  const slot = slotOf(f, lord, now), off = Math.hypot(p.x - slot.x, p.z - slot.z);
  // steht der Herr still, rückt niemand mehr nach, der nah genug ist
  if (slot.still && far < 9 && off < 4 || off < 0.8) {
    halt(f);
    if (far < 12 && chance(0.02)) turnTo(f, q);
    return undefined;
  }
  // wer zurückliegt, beeilt sich
  const speed = Math.min(0.34, pace(type.speed, 1.1) * (off > 6 ? 1.35 : off > 3 ? 1.12 : 1));
  if (go(f, slot, { speed, reach: 0.7 }) === "stuck" && go(f, q, { speed, reach: 3 }) === "stuck" && far > 12) towed(f, lord);
  return undefined;
}
