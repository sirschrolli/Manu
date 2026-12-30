// Die Krieger der Reiche: Fußknechte und der Hauptmann gehen im Hof umher, Schützen stehen auf dem Wehrgang, Ritter und Herrscher im Thronsaal. Wen sie für
// einen Eindringling halten, den stellen sie gemeinsam; über ihre Burg hinaus verfolgen sie niemanden. Dieselben Leute ziehen als Heerhaufen gegen Siedlungen
// (raids.js), halten Wache auf den Grenztürmen (towers.js) und folgen als Waffenhilfe einem Verbündeten. Zahlen wie in WarriorRole und RealmWarriorEntity.
// Hier steht, wen sie für einen Feind halten und wohin sie gehören. Wie sie kämpfen, wissen sie selbst: `f.man` (reich/trooper.js), der Herrscher `f.brain` (reich/lord.js).
//
// Was einer tut, steht am Wesen (Eigenschaft „kaw:warrior“): { r: Reich, v: Gesicht, c: Burg (Kennung des Bauwerks), p: Posten [x, y, z], y: Blickrichtung,
//   raid, goal: [x, y, z], tower: [x, y, z], hunt: { home, prey, until }, lord: Waffenhilfe für diesen Spieler, until, m und mt: wer gegen den Herrscher
//   kämpft und seit wann (lordfight.js) }
import { ItemStack, system, world } from "@minecraft/server";
import { MAX_PARTY, PER_ALLY } from "../../boss/core/party.js";
import { emit } from "../../core/bus.js";
import { alive, culprit } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { particle, sound } from "../../core/fx.js";
import { mountBelow } from "../../core/riding.js";
import { read, write } from "../../core/store.js";
import { actionbar, t, tell } from "../../core/text.js";
import { chance } from "../../core/vec.js";
import { STROLL, seen as watchedBy, standNear } from "../../core/walk.js";
import { groundAt, isFirm, isNatural } from "../../world/ground.js";
import { placeById, stepsIn } from "../../world/places.js";
import { ATTACK } from "../../data/war.js";
import { accompany, finale } from "../../boss/core/music.js";
import { sees, vantage } from "../blows.js";
import { bears } from "../army/brain.js";
import { conscript, mount, saddleUp } from "../army/steed.js";
import { FIGHT, everyFighter, fighterOf, fighters, hunters, isBarred, mend, rethink, setShare, share, wake } from "../fighter.js";
import { go, halt, pace, place, turn, yawOf } from "../march.js";
import { foesOf } from "../scene.js";
import { allied, foeRule, kindOf, outOfPlay } from "../sides.js";
import { fooled, fools } from "./disguise.js";
import { YIELDS, declareWar, rumoured, treachery, welcome } from "./diplomacy.js";
import { whiteFlag } from "./flag.js";
import { RANGE, lordBar } from "./lordbar.js";
import { atRest, field } from "../reich/dynasty.js";
import { enliven } from "../reich/beings.js";
import { Chariot } from "../reich/chariot.js";
import { Hound } from "../reich/hound.js";
import { crown } from "../reich/lord.js";
import { train } from "../reich/trooper.js";
import { ROLES, WARRIORS } from "./roles.js";
import { fullName, greatRealms, healthFactor, realmAt, realmOf, shortName } from "./realms.js";
import { alarm, atWar, isConquered, losses } from "./state.js";
import { giveParole } from "./parole.js";

const S = "kingdomsatwar:", KEY = "kaw:warrior";
export { ROLES, WARRIORS };
/** Farben des Waffenrocks der Turnierritter und auf den Bildern des Gesandten: erst die großen Reiche, dann die der kleinen (tools/kaw/war.py, LIVERIES). */
export const LIVERY = ["eisenmark", "rabenstein", "dornfels", "silberau", "black", "blue", "green", "purple", "red", "white", "yellow"];
export const liveryOf = realm => Math.max(0, LIVERY.indexOf(realm.great ? realm.id : realm.dye));

const CASTLE = 44, LEASH = 70, SHOTS = 26, WATCH = 48;

// ------------------------------------------------------------------------------------------------ Körper
const castles = new Map();
/** Die Burg eines Kriegers: { x, y, z (Mitte), half (halbe Breite) }; gemerkt, denn sie rührt sich nicht. */
export function castleOf(id) {
  if (!castles.has(id)) {
    const found = placeById(id), box = found?.standing && found.box;
    if (!box) return undefined;
    castles.set(id, { id, x: (box.x0 + box.x1 + 1) / 2, y: found.y, z: (box.z0 + box.z1 + 1) / 2, half: Math.min(CASTLE, Math.max(box.x1 - box.x0, box.z1 - box.z0) / 2 + 5), place: found });
  }
  return castles.get(id);
}
function sideFor(w) {
  if (w.lord) return { escort: w.lord, realm: w.r, key: `e:${w.lord}` };
  return { realm: w.r, c: w.c, raid: w.raid, tower: w.tower && true, wild: !w.c && !w.raid && !w.tower, key: `r:${w.r}:${w.raid ?? w.c ?? (w.tower ? `t${w.tower}` : "")}` };
}
function adopt(entity) {
  const role = ROLES[entity.typeId.slice(20)];
  let w = read(entity, KEY, undefined);
  if (!w) {
    // aus einem Befehl: Er gehört dem Reich, in dessen Land er steht
    const p = entity.location, realm = entity.dimension.id === "minecraft:overworld" && realmAt(p.x, p.z) || greatRealms()[Math.floor(Math.random() * 4)];
    if (!realm) return undefined;
    write(entity, KEY, (w = { r: realm.id, v: Math.floor(Math.random() * role.faces) }));
  }
  const realm = realmOf(w.r);
  if (!realm) return undefined;
  return { w, role, realm, side: sideFor(w), type: role };
}
/** Merkt sich am Wesen, was sich an seinem Auftrag geändert hat. */
export function keep(f) {
  f.side = sideFor(f.w);
  write(f.entity, KEY, f.w);
}
/** Die Härte des Spiels gilt auch für sie (Java: rules/Hardness): doppelt so viel Leben, der Herrscher als Boss ein Viertel mehr. (Fünfzig Prozent mehr Schaden
 *  bekommen sie in mobs/hardness.js, er seine fünfzehn in lordfight.js.) */
const HARD = 2, HARD_LORD = 1.25;
/** Der Herrscher hält mit jedem weiteren Mitstreiter mehr aus. */
const crowd = f => 1 + PER_ALLY * (Math.min(MAX_PARTY, Math.max(1, f.w.m?.length ?? 1)) - 1);
function stats(f) {
  if (f.brain) {
    const own = f.brain._stats;
    return { ...own, health: own.health * HARD_LORD * healthFactor(f.realm) * crowd(f) };
  }
  const { role } = f;
  return { health: role.health * HARD * healthFactor(f.realm), armor: role.armor, tough: role.tough, stand: role.stand, attack: role.attack + (role.ranged ? 0 : ATTACK[role.main] ?? 0) };
}
/** Stellt einen Krieger auf; `duty`: seine Angaben (siehe oben), ohne das Reich. */
export function muster(dimension, role, realm, at, duty = {}, yaw = 0) {
  const entity = dimension.spawnEntity(`${S}realm_${role}`, at, { initialRotation: yaw, initialPersistence: true });
  write(entity, KEY, { r: realm.id, v: Math.floor(Math.random() * ROLES[role].faces), ...duty });
  const f = rethink(entity);
  if (f && ROLES[role].mounted) {
    // (der Lanzenreiter im Stahlharnisch, der Schütze im Kettenharnisch, darüber die Schabracke in den Farben des Reichs)
    const horse = saddleUp(dimension, at, { yaw, armor: role === "lancer" ? 2 : 1, breed: chance(1 / 3) ? "schimmel" : "friese" });
    conscript(horse, liveryOf(realm) + 1);
    if (mount(entity, horse)) f.mount = horse;
  }
  return f;
}
export function vanish(f) {
  const { entity } = f;
  if (!entity.isValid) return;
  const p = entity.location;
  f.dead = true;
  particle(entity.dimension, "poof", { ...p, y: p.y + 1 }, { count: 12, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
  entity.remove();
}
/** Alle wachen Krieger eines Reichs, die `fits` erfüllen. */
export const warriorsOf = (realmId, fits = () => true) => [...everyFighter()].filter(f => f.w && f.w.r === realmId && f.entity.isValid && fits(f));

// ------------------------------------------------------------------------------------------------ Wer ist ein Eindringling?
/** Für den ganzen Trupp gemeinsam gefragt; ob einer nah genug ist, entscheidet jeder Krieger selbst (`wants`). */
function hostile(side, seen) {
  const { kind, e } = seen, lord = seen.side.lord ?? seen.side.escort;
  if (seen.side.realm === side.realm && !seen.side.escort || allied(side, seen.side)) return false;
  if (side.escort) return bears(side.escort, seen.id) && !(kind.player && outOfPlay(e)) || kind.monster || kind.bandit;
  if (kind.monster || kind.bandit) return true;
  if (!lord || kind.player && outOfPlay(e) || !(kind.player || kind.soldier || kind.dragon || kind.realm)) return false;
  const realm = realmOf(side.realm);
  if (!realm || welcome(realm, lord, kind.player && whiteFlag(e.id))) return false;         // (ohne Reich: einer aus dem Spawn-Ei)
  const war = atWar(realm.id, lord);
  if (!side.raid && !side.wild && isConquered(realm.id) || atRest(realm.id)) return false;
  if (kind.player && fools(e, realm)) {
    fooled(e, realm);
    return false;
  }
  // (geliehene Leute kämpfen gegen den, gegen den der Heerhaufen zieht, auch wenn ihr eigenes Reich nicht im Krieg mit ihm liegt)
  if (side.raid || side.tower) return war || !!side.raid && field.quarry(side.raid) === lord;
  if (side.wild) return true;
  const c = castleOf(side.c);
  if (!c) return war;
  const dx = Math.abs(seen.p.x - c.x), dz = Math.abs(seen.p.z - c.z), dy = seen.p.y - c.y;
  return dx < c.half && dz < c.half && dy > -12 && dy < 48 || war && Math.hypot(dx, dz) < 64;
}
/** Hält dieser Krieger ihn für einen Eindringling? `seen`: { e, id, p, kind, side } wie in scene.js. */
export const intrudes = (f, seen) => hostile(f.side, seen);
const flies = seen => seen.kind.dragon && !seen.e.isOnGround;
function wants(f, seen, at) {
  const { w, role } = f, far = Math.hypot(seen.p.x - at.x, seen.p.y - at.y, seen.p.z - at.z);
  if (flies(seen) && !role.ranged) return false;
  if (w.tower) return far <= WATCH;
  if (w.raid || w.lord) return far <= 28;
  if (!w.c) return far <= 16;
  if (role.id === "hound" && f.man?.befriended(seen.id)) return false;     // (er bekam heute schon Fleisch von ihm)
  const post = w.p ?? [at.x, at.y, at.z], off = Math.hypot(seen.p.x - post[0], seen.p.y - post[1], seen.p.z - post[2]);
  if (seen.kind.monster || seen.kind.bandit) return off <= 14;
  return role.ranged ? far <= SHOTS : off <= role.engage + 4;
}
/** Von Wehrgang und Turm sieht er alles, was vor der Mauer steht: Er tritt an die Brüstung (blows.js: vantage). */
const views = (f, target) => (f.w.tower || mind.holds(f) ? !!vantage(f, target) : sees(f.entity, target));
function pick(f, now) {
  const { entity } = f, at = entity.location, list = [];
  for (const seen of foesOf(f.side, entity.dimension, at, hostile)) {
    if (!seen.e.isValid || f.ignore?.id === seen.id && f.ignore.until > now || !wants(f, seen, at) || !f.role.ranged && isBarred(f, seen.id, seen.p)) continue;
    list.push([Math.hypot(seen.p.x - at.x, seen.p.y - at.y, seen.p.z - at.z) + Math.min(4, hunters(seen.id, now)) * (f.role.ranged ? 1 : 3), seen]);
  }
  list.sort((a, b) => a[0] - b[0]);
  for (let i = 0; i < list.length && i < 4; i++) if (alive(list[i][1].e) && views(f, list[i][1].e)) return list[i][1];
  return undefined;
}
const mind = { holds: f => f.role.posted && !f.w.raid && !f.w.lord && !f.w.hunt };

/** Nimmt sich jemanden vor – und ruft die Seinen (in der Burg läutet dann die Glocke). */
export function engage(f, target, quiet = false) {
  const before = f.target;
  f.target = target;
  f.unseen = 0;
  wake(f);
  if (before || quiet) return;
  const kind = kindOf(target);
  if (!kind.player && !kind.soldier && !kind.dragon) return;
  for (const fn of alarms) if (fn(f, target)) return;
  const at = f.entity.location;
  for (const mate of everyFighter()) {
    if (!mate.w || mate === f || mate.target || mate.yields || mate.side.key !== f.side.key || !mate.entity.isValid) continue;
    const p = mate.entity.location;
    if (Math.hypot(p.x - at.x, p.z - at.z) > 24 || Math.abs(p.y - at.y) > 10) continue;
    if (wants(mate, { e: target, id: target.id, p: target.location, kind }, p)) engage(mate, target, true);
  }
  const castle = f.w.c && castleOf(f.w.c);
  if (castle && kind.player && alarm(f.realm.id)) {
    sound(f.entity.dimension, "block.bell.use", { x: castle.x, y: castle.y + 8, z: castle.z }, { volume: 3, pitch: 0.8 });
    actionbar(target, "§c", t("realm.kingdomsatwar.alarm", shortName(f.realm)));
  }
}
/** Andere Folgen, wenn einer einen Feind entdeckt (die Turmwache ruft ihre Streife): `fn(krieger, ziel)` gibt wahr zurück, wenn es damit getan ist. */
export const alarms = [];

// ------------------------------------------------------------------------------------------------ Denken
/** Weitere Aufgaben je Krieger (Turmwache, Heerhaufen): `fn(krieger, jetzt)`, einmal je Sekunde. */
export const chores = [];
/** Ein Spieler hat die Hand gegen einen Gast im Rat der Herrscher erhoben: `fn(krieger, spieler)` (plans/council.js). */
export const insults = [];
export function think(f, now) {
  const { entity, w, role } = f;
  if (f.yields) return now >= f.yields ? void vanish(f) : 10;
  if (w.guest) {                                                           // er berät, er kämpft nicht
    for (const fn of chores) if (fn(f, now)) return undefined;
    f.target = undefined;
    return 20;
  }
  if (f.brain?.fate()) {                                                   // besiegt: Er kniet, geht an der Kette, sitzt im Kerker (reich/dynasty.js)
    f.target = undefined;
    lordBar(f, now);
    return undefined;
  }
  if (now >= (f.chore ?? 0)) {
    f.chore = now + 20;
    if (w.lord && gameTime() >= w.until) {
      const lord = world.getEntity(w.lord);
      if (lord) actionbar(lord, "§7", t("diplomacy.kingdomsatwar.aid_leaves", shortName(f.realm)));
      return void vanish(f);
    }
    for (const fn of chores) if (fn(f, now)) return undefined;
    if (now - f.lastHurt > 300 && share(f) < 1) mend(f, f.role.health / 30);             // außerhalb des Kampfes erholen sie sich
  }
  const { target } = f;
  if (target) {
    if (!target.isValid || !alive(target) || outOfPlay(target) || target.dimension.id !== entity.dimension.id) f.target = undefined;
    else if (now >= (f.check ?? 0)) {
      f.check = now + 20;
      f.unseen = views(f, target) ? 0 : f.unseen + 1;
      if (f.unseen > 5 || strays(f, target)) f.target = undefined;
    }
  }
  // (ein Späher geht jedem Kampf aus dem Weg, solange ihn niemand angreift)
  if (!f.target && !w.spy) {
    const found = pick(f, now);
    if (found) engage(f, found.e);
  }
  if (role.id === "lord") {
    lordBar(f, now);
    // (wie er kämpft, denkt er selbst, jeden Tick: reich/lord.js)
    return f.target || f.brain.busy ? undefined : idle(f, now);
  }
  // (wie er kämpft, denkt er selbst, jeden Tick: reich/trooper.js)
  if (f.target || !f.man || f.man._dying) return FIGHT;
  if (role.mounted && !rides(f, now)) return undefined;
  if (f.man.aboard() || role.id === "chariot") return FIGHT;               // (der Streitwagen fährt selbst: reich/chariot.js)
  if (f.man.fighter()?.acting() || f.man.fighter()?.ordered() || f.man.rests(!!watchedBy(entity.dimension, entity.location, 32))) return FIGHT;
  return idle(f, now);
}
/** Der Reiter und sein Ross: Beim Laden finden sie sich wieder. Hat er keines mehr, kämpft er zu Fuß weiter (`afoot`). */
function rides(f, now) {
  if (f.mount?.isValid && alive(f.mount)) return true;
  f.mount = mountBelow(f.entity);
  if (f.mount?.isValid) return true;
  if (now - (f.lame ??= now) > 30) afoot(f);
  return false;
}
/** Aus dem Sattel: der Lanzenreiter als Ritter, der berittene Schütze als Bogenschütze, mit dem, was ihm an Kraft blieb. */
export function afoot(f) {
  const { entity, realm, role, w, target } = f, { r: _, v, ...duty } = w, at = entity.location, part = share(f);
  const g = muster(entity.dimension, role.id === "lancer" ? "knight" : "archer", realm, at, { v, ...duty }, entity.getRotation().y);
  if (!g) return undefined;
  setShare(g, part);
  stepsIn(entity, g.entity);
  f.dead = true;
  entity.remove();
  for (const fn of swaps) fn(f, g);
  g.man.setLoaded(true);
  if (target?.isValid) engage(g, target, true);
  g.man.fighter()?.stagger(g.man.level());
  return g;
}
/** Wer Listen führt, trägt den neuen für den alten ein: `fn(alt, neu)`. */
export const swaps = [];
/** Zu weit fort – oder er ist jetzt willkommen (weiße Fahne, Vertrag, seine Farben). */
function strays(f, target) {
  const { w, realm } = f, p = target.location, q = f.entity.location;
  if (target.typeId === "minecraft:player" && !w.lord && (welcome(realm, target.id, whiteFlag(target.id)) || f.lastHurt < f.check - 220 && fools(target, realm))) return true;
  const castle = w.c && castleOf(w.c);
  if (castle) {
    const war = target.typeId === "minecraft:player" && atWar(realm.id, target.id);
    if (Math.hypot(p.x - castle.x, p.z - castle.z) > LEASH + (war ? 20 : 0)) return true;
    return !!w.p && !f.role.ranged && Math.hypot(q.x - w.p[0], q.y - w.p[1], q.z - w.p[2]) > f.role.engage + 16;
  }
  return Math.hypot(p.x - q.x, p.z - q.z) > (w.tower ? WATCH + 6 : 44);
}

/** Er steht hoch oben (auf einem Dach, einer Felsnadel) oder tief unten: der nächste Boden in seiner Richtung, gleich wie hoch – oder die Fläche des Wassers dort. */
function down(dimension, p, way) {
  for (const far of [6, 9, 12]) {
    const x = Math.floor(p.x + way.x * far), z = Math.floor(p.z + way.z * far), g = groundAt(dimension, x, z);
    if (g) return { x: x + 0.5, y: g.y + 1 + (g.water || 0), z: z + 0.5 };
  }
  return undefined;
}
/** Steht auf den nächsten sechs Blöcken etwas Gebautes im Weg? */
function built(dimension, p, way) {
  for (let s = 0.7; s <= 6; s += 0.8) {
    for (const h of [0.5, 1.5]) {
      const block = dimension.getBlock({ x: p.x + way.x * s, y: p.y + h, z: p.z + way.z * s });
      if (block && isFirm(block) && !isNatural(block.typeId) && !/_log$|_wood$|leaves|mushroom|_stem$/.test(block.typeId)) return true;
    }
  }
  return false;
}
function idle(f, now) {
  const { w, entity, role } = f, p = entity.location;
  if (f.rally) {
    // eine Bresche: Dort stellen sie sich dem Sturm entgegen (realm/storm.js)
    if (now < f.rally.until) return go(f, f.rally.at, { speed: pace(role.speed, 1.15), reach: 3.5, up: 3 }) === "stuck" ? void (f.rally = undefined) : FIGHT;
    f.rally = undefined;
  }
  if (w.lord) {
    const lord = world.getEntity(w.lord);
    if (!lord?.isValid || lord.dimension.id !== entity.dimension.id) return halt(f);
    const q = lord.location, far = Math.hypot(p.x - q.x, p.z - q.z);
    if (far > 28 && lord.isOnGround) {
      const spot = standNear(lord.dimension, q, { from: 2, to: 4 });
      if (spot) place(f, spot);
    } else if (far > 5) go(f, lord, { speed: pace(role.speed, far > 10 ? 1.3 : 1.1), reach: 3.5 });
    else if (far < 4) halt(f);
    return FIGHT;
  }
  if (w.goal) {
    const goal = { x: w.goal[0] + 0.5, y: w.goal[1], z: w.goal[2] + 0.5 }, along = f.detour?.until > now ? f.detour.at : undefined;
    const state = go(f, along ?? goal, { speed: pace(role.speed, 1.05), reach: along ? 2 : 3.5, up: 6 });
    if (along && state !== "going") f.detour = undefined;
    else if (state === "stuck" && now - (f.jam ??= now) > 200) {
      f.jam = undefined;
      const d = Math.hypot(goal.x - p.x, goal.z - p.z) || 1, way = { x: (goal.x - p.x) / d, z: (goal.z - p.z) / d };
      const spot = standNear(entity.dimension, { x: p.x + way.x * 6, y: p.y, z: p.z + way.z * 6 }, { to: 4, up: 6, down: 6 });
      if (built(entity.dimension, p, way)) {
        // Vor einer Mauer, die jemand gebaut hat, gehen sie entlang und suchen das Tor – erst nach einer Seite, dann ein Stück weiter nach der anderen
        const turn = (f.turns = (f.turns ?? (f.id.length + Number(f.id.slice(-1)) || 0) % 2) + 1), far = (turn % 2 ? 1 : -1) * (10 + turn * 4);
        f.detour = { at: { x: p.x - way.z * far, y: p.y, z: p.z + way.x * far }, until: now + 100 + Math.abs(far) * 8 };
      } else {
        const on = spot ?? down(entity.dimension, p, way);
        if (on) place(f, on);                                             // Baum, Fels, Graben, Dach: ein Stück weiter, damit der Haufen nicht hängen bleibt
      }
    }
    return FIGHT;
  }
  if (!w.p) return halt(f);
  const post = { x: w.p[0] + 0.5, y: w.p[1], z: w.p[2] + 0.5 }, off = Math.hypot(p.x - post.x, p.z - post.z);
  const quiet = watchedBy(entity.dimension, p, 60) ? undefined : 60;                       // niemand in der Nähe: seltener denken
  if (off > (role.walks ? 7 : 1.2) || Math.abs(p.y - post.y) > 3) {
    f.stroll = undefined;
    if (go(f, post, { speed: pace(role.speed, 0.9), reach: role.walks ? 2 : 0.6 }) === "stuck" && now - (f.lost ??= now) > 300) {
      f.lost = undefined;
      place(f, standNear(entity.dimension, post, { to: 2 }) ?? post);
    }
    return undefined;
  }
  f.lost = undefined;
  if (!role.walks) {
    halt(f);
    if (w.y !== undefined) turn(entity, w.y, 40);
    return quiet;
  }
  if (f.stroll) {
    if (go(f, f.stroll, { speed: STROLL, reach: 0.8 }) !== "going") f.stroll = undefined;
  } else if (!quiet && chance(0.16)) {
    const a = Math.random() * Math.PI * 2, d = 2 + Math.random() * 4;
    f.stroll = standNear(entity.dimension, { x: post.x + Math.cos(a) * d, y: post.y, z: post.z + Math.sin(a) * d }, { to: 2, up: 1, down: 2 });
  }
  return quiet;
}

// ------------------------------------------------------------------------------------------------ Treffer, Aufgeben, Fallen
const playerBehind = attacker => (attacker?.typeId === "minecraft:player" ? attacker : undefined);
/** Rüstung und Gefasstsein: Wer sich ergeben hat, wird geschont; die Waffenhilfe nimmt ihrem Schützling keinen Streich übel. (Vor dem Schaden darf nichts
 *  geändert werden – was daraus folgt, geschieht im nächsten Augenblick.) */
function shielding(f, hit) {
  if (f.yields) return void (hit.cancel = true);
  const player = playerBehind(hit.attacker), { realm } = f;
  if (!player || player.getGameMode() === "Creative" || f.w.lord || isConquered(realm.id)) return undefined;
  const flag = whiteFlag(player.id);
  if (flag || welcome(realm, player.id)) system.run(() => player.isValid && betrayed(player, realm, flag));
  return undefined;
}
/** Ein Schlag gegen Leute, die ihn in Frieden ließen. */
function betrayed(player, realm, flag) {
  if (!flag) return void (welcome(realm, player.id) && announceWar(player, realm, declareWar(realm, player.id)));
  if (!treachery(realm, player.id)) return undefined;
  tell(player, "§c", t("diplomacy.kingdomsatwar.treachery", fullName(realm)));
  sound(player.dimension, "event.raid.horn", player.location, { volume: 1, pitch: 0.8 });
  return undefined;
}
/** Sagt, was eine Kriegserklärung bedeutet. */
export function announceWar(player, realm, news) {
  if (!news) return;
  if (news === "oathbreaker") tell(player, "§c", t("diplomacy.kingdomsatwar.oathbreaker", fullName(realm)));
  else if (news === "void") tell(player, "§c", t("diplomacy.kingdomsatwar.void", fullName(realm)));
  else tell(player, "§c", t("kaw.war.declared", fullName(realm)));
  emit("moment", { player, id: "realm_war" });
}
/** Der letzte Hieb: Manchmal ergibt sich ein Ritter oder Hauptmann einem Spieler, statt zu fallen. */
function last(f, hit) {
  if (f.brain) return void f.brain._last(hit);
  const player = playerBehind(hit.attacker), odds = YIELDS[f.role.id];
  if (!player || !odds || f.w.lord || f.man._dying || !chance(odds * (rumoured(f.realm, player.id) ? 2 : 1))) {
    if (!f.man._dying && !f.man.cries) system.run(() => cry(f, "death"));
    return void f.man._last(hit);
  }
  hit.cancel = true;
  f.yields = system.currentTick + 60;
  f.target = undefined;
  system.run(() => f.entity.isValid && player.isValid && yieldTo(f, player));
}
export function yieldTo(f, player) {
  const { entity, realm } = f, p = entity.location;
  f.yields = system.currentTick + 60;
  f.target = undefined;
  halt(f);
  entity.setRotation({ x: 0, y: yawOf(p, player.location) });
  f.man._yield();
  const name = giveParole(player, realm, f.role.id);
  tell(player, "§6", t("diplomacy.kingdomsatwar.yields", { rawtext: [t(`diplomacy.kingdomsatwar.rank.${f.role.id}`), { text: ` ${name}` }] }, fullName(realm)));
  emit("feat", { player, id: "kingdoms/parole" });
  sound(entity.dimension, "armor.equip_iron", p, { volume: 1, pitch: 0.7 });
  fell(f, player);
  announceWar(player, realm, declareWar(realm, player.id));
}
/** Er zählt zu den Verlusten (nicht die Turmwache: ihr Turm schweigt fortan – und der Heerhaufen führt eigene Listen). */
function fell(f, by) {
  for (const fn of falls) fn(f, by);
  if (!f.w.raid && !f.w.tower && !f.w.lord && f.w.c) losses(f.realm.id, 1);
}
/** `fn(krieger, spieler)`: Einer ist gefallen oder hat sich ergeben. */
export const falls = [];

/** Er schreit auf (Hunde und Rosse mit ihrer eigenen Stimme). */
function cry(f, what) {
  const { entity } = f, [id, pitch] = f.man?.cries?.[what] ?? [`kingdomsatwar:entity.soldier.${what}`, f.brain ? 0.8 : 1];
  if (entity.isValid) sound(entity.dimension, id, entity.location, { pitch: (0.94 + Math.random() * 0.1) * pitch });
}
function hurt(f, hit) {
  if ((f.brain ?? f.man)?._dying) return;                                  // (der letzte Hieb: Er fällt schon, `countHit`)
  const foe = hit.attacker;
  f.man?._hurt();
  cry(f, "hurt");
  if (!foe?.isValid || foe.id === f.id || f.yields) return;
  if (f.w.spy) {                                                           // ertappt: Jetzt wehrt er sich
    delete f.w.spy;
    keep(f);
  }
  const from = fighterOf(foe);
  if (from?.w && from.side.realm === f.side.realm || allied(f.side, from?.side ?? {})) return;
  if (!f.target || foe.id !== f.target.id && chance(0.35)) engage(f, foe);
}
function die(f, event) {
  const { entity, realm, role } = f, by = playerBehind(event.damageSource.damagingEntity);
  if (!f.man?._dying) cry(f, "death");
  else if (by) drop(f);
  const killer = culprit(event.damageSource);
  for (const fn of deaths) fn(f, by, killer);
  if (role.id === "lord") finale(entity);
  fell(f, by);
  if (by) announceWar(by, realm, declareWar(realm, by.id));
}
/** Selten bleibt seine Waffe liegen (Java: fünf von hundert, wenn ein Spieler ihn besiegt). */
function drop({ entity, role, realm }) {
  for (const id of [role.main, role.shielded && realm.shield]) if (id && chance(0.05)) entity.dimension.spawnItem(new ItemStack(id), entity.location);
}
/** Was andere wissen müssen, wenn einer fällt (der Herrscher!): `fn(krieger, spieler, täter)` – der Täter kann auch ein Soldat sein */
export const deaths = [];

fighters(WARRIORS, {
  adopt, stats, think, hurt, die, last, guard: shielding,
  start(f) {
    if (f.role.beast) return void enliven((f.man = new (f.role.id === "hound" ? Hound : Chariot)(f.entity, f)));
    if (f.role.id !== "lord") return void train(f);
    crown(f);
    // Wer den Herrscher eines Reichs stellt, hört „Krone und Klinge“, solange dessen Leiste steht (lordbar.js)
    accompany(f.entity, { theme: "royal", range: RANGE, share: () => share(f), active: () => !!f.gauge && !f.gauge.closed });
  },
  /** Weicht er aus, wehrt er ab? */
  glance(f, hit) {
    if (f.w.guest) {
      hit.cancel = true;
      for (const fn of insults) fn(f, playerBehind(hit.attacker));
    } else if (f.man?._dying || !(f.brain ?? f.man)?._struck(hit)) hit.cancel = true;
  },
});

// Ein Heer greift die Krieger eines Reichs an, mit dem sein Herr im Krieg liegt – nie die Waffenhilfe eines Verbündeten
foeRule((side, seen) => {
  if (!side.lord || !seen.side.realm || seen.side.escort) return undefined;
  if (atWar(seen.side.realm, side.lord)) return !whiteFlag(side.lord);
  return bears(side.lord, seen.id);
});
