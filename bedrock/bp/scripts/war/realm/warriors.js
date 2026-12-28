// Die Krieger der Reiche: Fußknechte und der Hauptmann gehen im Hof umher, Schützen stehen auf dem Wehrgang, Ritter und Herrscher im Thronsaal. Wen sie für
// einen Eindringling halten, den stellen sie gemeinsam; über ihre Burg hinaus verfolgen sie niemanden. Dieselben Leute ziehen als Heerhaufen gegen Siedlungen
// (raids.js), halten Wache auf den Grenztürmen (towers.js) und folgen als Waffenhilfe einem Verbündeten. Zahlen wie in WarriorRole und RealmWarriorEntity.
//
// Was einer tut, steht am Wesen (Eigenschaft „kaw:warrior“): { r: Reich, v: Gesicht, c: Burg (Kennung des Bauwerks), p: Posten [x, y, z], y: Blickrichtung,
//   raid, goal: [x, y, z], tower: [x, y, z], hunt: { home, prey, until }, lord: Waffenhilfe für diesen Spieler, until, m und mt: wer gegen den Herrscher
//   kämpft und seit wann (lordfight.js) }
import { system, world } from "@minecraft/server";
import { MAX_PARTY, PER_ALLY } from "../../boss/core/party.js";
import { look, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { alive, culprit } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { particle, sound } from "../../core/fx.js";
import { read, write } from "../../core/store.js";
import { actionbar, t, tell } from "../../core/text.js";
import { chance } from "../../core/vec.js";
import { STROLL, seen as watchedBy, standNear } from "../../core/walk.js";
import { groundAt, isFirm, isNatural } from "../../world/ground.js";
import { placeById } from "../../world/places.js";
import { ATTACK } from "../../data/war.js";
import { accompany, finale } from "../../boss/core/music.js";
import { arm, hands, sees, vantage } from "../blows.js";
import { bears } from "../army/brain.js";
import { fight } from "../fight.js";
import { FIGHT, bar, everyFighter, fighterOf, fighters, hunters, isBarred, mend, rethink, share, wake } from "../fighter.js";
import { go, halt, pace, place, turn, yawOf } from "../march.js";
import { foesOf } from "../scene.js";
import { allied, foeRule, kindOf, outOfPlay } from "../sides.js";
import { fooled, fools } from "./disguise.js";
import { YIELDS, declareWar, rumoured, treachery, welcome } from "./diplomacy.js";
import { whiteFlag } from "./flag.js";
import { lordBar } from "./lordbar.js";
import { arouse } from "./lordfury.js";
import { aimFactor, fullName, greatRealms, healthFactor, pauseFactor, realmAt, realmOf, shortName } from "./realms.js";
import { alarm, atWar, isConquered, losses } from "./state.js";
import { giveParole } from "./parole.js";

const S = "kingdomsatwar:", M = "minecraft:", KEY = "kaw:warrior";
/** engage: so weit vom Posten stellt er jemanden; walks: geht umher; posted: bleibt auf dem Wehrgang stehen. */
export const ROLES = {
  footman: { health: 30, armor: 9, tough: 0, attack: 3, speed: 0.3, stand: 0.1, faces: 3, engage: 40, walks: true, shielded: true, main: `${M}iron_sword` },
  archer: { health: 24, armor: 4, tough: 0, attack: 2, speed: 0.31, stand: 0, faces: 3, engage: 4, ranged: true, posted: true, main: `${M}bow` },
  crossbowman: { health: 28, armor: 9, tough: 0, attack: 2, speed: 0.28, stand: 0.1, faces: 2, engage: 4, ranged: true, crossbow: true, posted: true, main: `${M}crossbow` },
  knight: { health: 50, armor: 16, tough: 4, attack: 4, speed: 0.28, stand: 0.5, faces: 2, engage: 14, shielded: true, main: `${S}steel_sword` },
  captain: { health: 60, armor: 14, tough: 3, attack: 5, speed: 0.3, stand: 0.4, faces: 1, engage: 40, walks: true, main: `${S}steel_axe` },
  lord: { health: 180, armor: 16, tough: 6, attack: 8.5, speed: 0.3, stand: 0.8, faces: 1, engage: 12, main: `${S}steel_sword` },
};
for (const [id, role] of Object.entries(ROLES)) role.id = id;
export const WARRIORS = Object.keys(ROLES).map(id => `${S}realm_${id}`);
/** Farben des Waffenrocks: erst die großen Reiche, dann die der kleinen (tools/kaw/war.py, LIVERIES). */
export const LIVERY = ["eisenmark", "rabenstein", "dornfels", "silberau", "black", "blue", "green", "purple", "red", "white", "yellow"];
export const liveryOf = realm => Math.max(0, LIVERY.indexOf(realm.great ? realm.id : realm.dye));

const CASTLE = 44, LEASH = 70, SHOTS = 26, WATCH = 48;
/** Wie die Schützen der Reiche schießen: so weit, wie sie sehen, mit Bogen etwas ungenauer als ein Soldat, und mit den Pausen aus Java (20 bis 34, 25 bis 44 Ticks). */
const BOWMEN = { bow: 4, bolt: 6, range: SHOTS, spread: 4, rest: [20, 14], relax: [25, 19] };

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
  return { w, role, realm, side: sideFor(w), mind, hands: -1, shot: { ...BOWMEN, aim: aimFactor(realm), pause: pauseFactor(realm) }, type: role };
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
const stats = f => ({ health: f.role.health * (f.role.id === "lord" ? HARD_LORD : HARD) * healthFactor(f.realm) * crowd(f), armor: f.role.armor, tough: f.role.tough, stand: f.role.stand, attack: (f.role.attack + (f.role.ranged ? 0 : ATTACK[f.role.main] ?? 0)) * (f.rage ?? 1) });
function dress(f) {
  const { entity, realm, role, w } = f, face = Math.min(w.v ?? 0, 2);
  entity.setProperty("kingdomsatwar:livery", liveryOf(realm) * 3 + face);
  if (role.id !== "captain" && role.id !== "lord" && role.faces > 1) look(entity, Math.min(face, role.faces - 1));
  arm(entity, "main", role.main);
  if (role.shielded) arm(entity, "off", realm.shield);
  if (role.id === "lord") entity.nameTag = realm.names ? `${realm.names.first} · ${realm.names.place}` : { eisenmark: "Harald · Eisenmark", rabenstein: "Morwen · Rabenstein", dornfels: "Kasimir · Dornfels", silberau: "Ansgar · Silberau" }[realm.id];
}

/** Stellt einen Krieger auf; `duty`: seine Angaben (siehe oben), ohne das Reich. */
export function muster(dimension, role, realm, at, duty = {}, yaw = 0) {
  const entity = dimension.spawnEntity(`${S}realm_${role}`, at, { initialRotation: yaw, initialPersistence: true });
  write(entity, KEY, { r: realm.id, v: Math.floor(Math.random() * ROLES[role].faces), ...duty });
  return rethink(entity);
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
  if (side.escort) return bears(side.escort, seen.id) && !(kind.player && outOfPlay(e)) || kind.monster && !kind.creeper || kind.bandit;
  if (kind.monster || kind.bandit) return !kind.creeper;
  if (!lord || kind.player && outOfPlay(e) || !(kind.player || kind.soldier || kind.dragon || kind.realm)) return false;
  const realm = realmOf(side.realm);
  if (!realm || welcome(realm, lord, kind.player && whiteFlag(e.id))) return false;         // (ohne Reich: einer aus dem Spawn-Ei)
  const war = atWar(realm.id, lord);
  if (!side.raid && !side.wild && isConquered(realm.id)) return false;
  if (kind.player && fools(e, realm)) {
    fooled(e, realm);
    return false;
  }
  if (side.raid || side.tower) return war;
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
const near = (f, at, radius) => foesOf(f.side, f.entity.dimension, at, hostile).filter(seen => seen.e.isValid && Math.hypot(seen.p.x - at.x, seen.p.y - at.y, seen.p.z - at.z) <= radius && alive(seen.e));
function giveUp(f, shut = false) {
  if (f.target) f.ignore = { id: f.target.id, until: system.currentTick + 160 };
  if (f.target?.isValid && shut) bar(f, f.target);
  f.target = undefined;
  halt(f);
  hands(f, 0);
}
const mind = { near, giveUp, holds: f => f.role.posted && !f.w.raid && !f.w.lord && !f.w.hunt };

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
export function think(f, now) {
  const { entity, w, role } = f;
  if (f.yields) return now >= f.yields ? void vanish(f) : 10;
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
    if (!f.target) hands(f, 0);
  }
  if (!f.target) {
    const found = pick(f, now);
    if (found) engage(f, found.e);
  }
  if (role.id === "lord") lordBar(f, now);
  if (f.target) return fight(f, now);
  hands(f, 0);
  return idle(f, now);
}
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
  if (f.tough > hit.now) hit.amount *= 0.8;                                                // der Trank des Herrschers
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
  const player = playerBehind(hit.attacker), odds = YIELDS[f.role.id];
  if (!player || !odds || f.w.lord || !chance(odds * (rumoured(f.realm, player.id) ? 2 : 1))) return;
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
  hands(f, 0);
  arm(entity, "main");
  arm(entity, "off");
  entity.setRotation({ x: 0, y: yawOf(p, player.location) });
  pose(entity, "kneel", true);
  const name = giveParole(player, realm, f.role.id);
  tell(player, "§6", t("diplomacy.kingdomsatwar.yields", { rawtext: [t(`diplomacy.kingdomsatwar.rank.${f.role.id}`), { text: ` ${name}` }] }, fullName(realm)));
  emit("feat", { player, id: "kingdoms/parole" });
  sound(entity.dimension, "armor.equip_iron", p, { volume: 1, pitch: 0.7 });
  fell(f);
  announceWar(player, realm, declareWar(realm, player.id));
}
/** Er zählt zu den Verlusten (nicht die Turmwache: ihr Turm schweigt fortan – und der Heerhaufen führt eigene Listen). */
function fell(f) {
  for (const fn of falls) fn(f);
  if (!f.w.raid && !f.w.tower && !f.w.lord && f.w.c) losses(f.realm.id, 1);
}
export const falls = [];

function hurt(f, hit) {
  const { entity, role } = f, foe = hit.attacker;
  sound(entity.dimension, "kingdomsatwar:entity.soldier.hurt", entity.location, { pitch: 0.94 + Math.random() * 0.1 });
  if (role.id === "lord" && !f.drank && share(f) < 0.3 && f.target) {
    f.drank = true;
    mend(f, 60);
    f.brave = hit.now + 400;
    f.tough = hit.now + 400;
    sound(entity.dimension, "random.drink", entity.location, { volume: 1, pitch: 0.9 });
    sound(entity.dimension, "kingdomsatwar:entity.soldier.warcry", entity.location, { volume: 0.9 });
  }
  if (!foe?.isValid || foe.id === f.id || f.yields) return;
  const from = fighterOf(foe);
  if (from?.w && from.side.realm === f.side.realm || allied(f.side, from?.side ?? {})) return;
  if (!f.target || foe.id !== f.target.id && chance(0.35)) engage(f, foe);
}
function die(f, event) {
  const { entity, realm, role } = f, at = entity.location;
  sound(entity.dimension, "kingdomsatwar:entity.soldier.death", at);
  const by = playerBehind(event.damageSource.damagingEntity);
  const killer = culprit(event.damageSource);
  for (const fn of deaths) fn(f, by, killer);
  if (role.id === "lord") finale(entity);
  fell(f);
  if (by) announceWar(by, realm, declareWar(realm, by.id));
}
/** Was andere wissen müssen, wenn einer fällt (der Herrscher!): `fn(krieger, spieler, täter)` – der Täter kann auch ein Soldat sein */
export const deaths = [];

fighters(WARRIORS, {
  adopt, stats, think, hurt, die, last, guard: shielding,
  start(f) {
    dress(f);
    hands(f, 0);
    // Wer den Herrscher eines Reichs stellt, hört „Schwert und Schild“ (in Java hängt das an seiner Leiste: 28 Blöcke weit, solange er kämpft)
    if (f.role.id !== "lord") return;
    accompany(f.entity, { theme: "warrior", range: 28, share: () => share(f), active: () => !!f.target && !f.yields });
    arouse(f);
  },
  blocked(f) {
    sound(f.entity.dimension, "item.shield.block", f.entity.location, { volume: 1, pitch: 0.8 + Math.random() * 0.4 });
  },
});

// Ein Heer greift die Krieger eines Reichs an, mit dem sein Herr im Krieg liegt – nie die Waffenhilfe eines Verbündeten
foeRule((side, seen) => {
  if (!side.lord || !seen.side.realm || seen.side.escort) return undefined;
  if (atWar(seen.side.realm, side.lord)) return !whiteFlag(side.lord);
  return bears(side.lord, seen.id);
});
