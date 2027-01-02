// Die Belagerungsgeräte: Katapult, Tribok, Balliste, Rammbock, dazu Belagerungsturm und Planwagen (tower.js, wagon.js). Ein Gerät fährt, zielt und schießt auf
// Befehl dessen, der an ihm steht – ein Spieler mit Laufrichtung, Blick und Springen, oder ein Soldat (crew.js).
//
//   Antippen                  an die Waffe treten (Ducken: zurücktreten); vor und zurück fährt, sie dreht sich langsam dorthin, wohin man blickt
//   Springen                  feuert: Wurfwaffen treffen, wohin man schaut (eine Leuchtspur zeigt Bahn und Einschlag), die Balliste schießt in Blickrichtung
//   Antippen mit Munition     lädt nach        mit Brettern: bessert ein Zehntel aus        geduckt mit leerer Hand: zerlegen (Planwagen: Laderaum; mit der Axt zerlegen)
//
// Was ein Gerät weiß, steht am Wesen (Eigenschaft „kaw:siege“: { a: Vorrat }, „kaw:siege_owner“: wem es gehört); sein Leben ist das des Wesens.
import { ItemStack, MolangVariableMap, system, world } from "@minecraft/server";
import { alive, health } from "../../core/combat.js";
import { count, hand, take } from "../../core/coins.js";
import { onDamage } from "../../core/damage.js";
import { particle, particleId, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { list } from "../../core/menu.js";
import { aimedAt } from "../../core/ray.js";
import { read, write } from "../../core/store.js";
import { actionbar, join, lines, t } from "../../core/text.js";
import { guard, report, soon } from "../../core/time.js";
import { mountBelow } from "../../core/riding.js";
import { keys, onPress, touches } from "../../companions/inputs.js";
import { fighterOf } from "../fighter.js";
import { handOf, consume, touch } from "../touch.js";
import { sideOf } from "../sides.js";
import { forward, range, solve, trace, velocity } from "./aim.js";
import { friendly, protection, ram, wreck } from "./impacts.js";
import { BRUSH, search, solid, tall } from "./route.js";
import { launch } from "./shots.js";
import { ENGINES, SALVAGE, typeOf } from "./types.js";

const KEY = "kaw:siege", OWNER = "kaw:siege_owner", AIM_RANGE = 160;
export const S = (id, ...args) => t(`siege.kingdomsatwar.${id}`, ...args), K = (id, ...args) => t(`kaw.war.siege.${id}`, ...args);
const engines = new Map();
/** Das Gerät zu einem Wesen: { entity, type, own (Vorrat …), fired, releaseAt, shooter, orders, … } */
export const engineOf = entity => engines.get(entity?.id);
export const everyEngine = () => engines.values();
/** Geräte, die gerade in jedem Tick etwas tun. */
const busy = new Set();
export const stir = g => void busy.add(g);

function meet(entity) {
  if (engines.has(entity.id)) return engines.get(entity.id);
  const type = typeOf(entity), g = { entity, id: entity.id, type, own: read(entity, KEY, { a: 0 }), fired: -1e5, releaseAt: 0, orders: {}, yaw: entity.getRotation().y, power: type.max, pitch: 0, dents: new Map(), speed: 0 };
  engines.set(entity.id, g);
  for (const fn of arrivals) fn(g);
  show(g);
  stir(g);
  return g;
}
/** Andere, die ein Gerät einrichten (Turm, Wagen): `fn(gerät)`. */
export const arrivals = [];
export const saveEngine = g => write(g.entity, KEY, g.own);
export const ownerOf = g => g.entity.getDynamicProperty(OWNER);
export const setOwner = (g, id) => g.entity.setDynamicProperty(OWNER, id);
export const sideFor = g => ({ lord: ownerOf(g) });
export const riders = g => (g.entity.isValid ? g.entity.getComponent("minecraft:rideable")?.getRiders() ?? [] : []);
export const share = g => {
  const h = health(g.entity);
  return h ? h.currentValue / h.effectiveMax : 0;
};
export const setShare = (g, part) => health(g.entity)?.setCurrentValue(Math.max(0.5, Math.min(1, part) * health(g.entity).effectiveMax));
export const nameOf = g => ({ translate: g.entity.localizationKey });

// ------------------------------------------------------------------------------------------------ Bereit und geladen
export const since = (g, now = system.currentTick) => now - g.fired;
export const ready = g => since(g) >= g.type.reload && !g.releaseAt;
export const loaded = g => !g.type.ammo || g.own.a >= g.type.per;
/** Zeigt, ob etwas im Löffel, in der Schlinge, auf der Bahn liegt. */
export function show(g) {
  if (!g.type.ammo) return;
  const full = loaded(g) && ready(g) || g.releaseAt > 0;
  if (g.shown !== full) g.entity.setProperty("kingdomsatwar:loaded", (g.shown = full));
}

/** Wo das Geschoss die Waffe verlässt – oder wo der Widder trifft. */
export function muzzle(g) {
  const p = g.entity.location, f = forward(g.yaw), at = (ahead, high) => ({ x: p.x + f.x * ahead, y: p.y + high, z: p.z + f.z * ahead });
  if (g.type.id === "catapult") return at(-0.09, 2.06);
  if (g.type.id === "trebuchet") return at(1.104, 8.509);
  if (g.type.id === "battering_ram") return at(2.55, 1.63);
  const a = g.pitch * Math.PI / 180;
  return at(Math.cos(a) - Math.sin(a) * 0.125, 0.875 + Math.sin(a) + Math.cos(a) * 0.125);
}
export const muzzleVelocity = g => velocity(g.type, g.yaw, g);
/** Zielt auf einen Punkt: Wurfweite oder Neigung. */
export function aimAt(g, target) {
  if (g.type.lobs) g.power = solve(g.type, muzzle(g), target);
  else if (g.type.id === "ballista") {
    const from = muzzle(g);
    lean(g, Math.atan2(target.y - from.y, Math.hypot(target.x - from.x, target.z - from.z)) * 180 / Math.PI);
  }
}
export function lean(g, pitch) {
  g.pitch = Math.max(-16, Math.min(20, pitch));
  if (Math.abs(g.pitch - (g.leaned ?? 0)) > 0.4) g.entity.setProperty("kingdomsatwar:aim", (g.leaned = g.pitch));
}
export const wrap = degrees => ((degrees + 540) % 360 + 360) % 360 - 180;
/** Dreht sich höchstens `rate` Grad weiter in diese Richtung; gibt zurück, was noch fehlt. */
export function turnToward(g, yaw, rate) {
  const by = wrap(yaw - g.yaw);
  if (g.towed || Math.abs(by) < 0.05) return Math.abs(by);
  g.yaw = wrap(g.yaw + Math.max(-rate, Math.min(rate, by)));
  g.entity.setRotation({ x: 0, y: g.yaw });
  return Math.abs(wrap(yaw - g.yaw));
}

// ------------------------------------------------------------------------------------------------ Feuern
const WIND = { catapult: ["mob.zombie.wood", 1.2, 0.55, "crossbow.shoot", 1, 0.35], trebuchet: ["block.chain.break", 1.4, 0.5, "mob.zombie.wood", 1.6, 0.4], ballista: ["crossbow.quick_charge.end", 1, 0.5], battering_ram: ["block.chain.step", 1.2, 0.6] };
/** Zieht den Hebel: Der Arm holt aus, das Geschoss fliegt, sobald er oben ist. Fehlt Munition, kommt sie aus dem Gepäck des Schützen. */
export function fire(g, shooter) {
  const { type, entity } = g;
  if (type.vehicle || !ready(g)) return false;
  const player = shooter?.typeId === "minecraft:player" ? shooter : undefined;
  if (type.ammo) {
    if (!loaded(g) && player) loadFrom(g, player, type.capacity);
    if (!loaded(g)) {
      sound(entity.dimension, "random.click", entity.location, { volume: 0.8, pitch: 0.6 });
      if (player) actionbar(player, "§c", K("no_ammo", { translate: `item.${type.ammo}` }));
      return false;
    }
    g.own.a -= type.per;
    saveEngine(g);
  }
  g.fired = system.currentTick;
  g.releaseAt = g.fired + type.release;
  g.shooter = shooter;
  entity.playAnimation(`animation.kaw.siege.${type.id}.schuss`, { blendOutTime: 0 });
  const [a, av, ap, b, bv, bp] = WIND[type.id];
  sound(entity.dimension, a, entity.location, { volume: av, pitch: ap });
  if (b) sound(entity.dimension, b, entity.location, { volume: bv, pitch: bp });
  show(g);
  stir(g);
  return true;
}
function release(g) {
  const { shooter } = g, by = shooter?.isValid ? shooter : undefined, shot = { type: g.type, side: by ? sideOf(by) : sideFor(g), by, engine: g.id, pickup: by?.typeId === "minecraft:player" && by.getGameMode() !== "Creative" };
  if (!shot.side.lord && ownerOf(g)) shot.side = sideFor(g);
  g.releaseAt = 0;
  g.shooter = undefined;
  if (g.type.id === "battering_ram") {
    const dir = { ...forward(g.yaw), y: 0 };
    ram(g.entity.dimension, shot, muzzle(g), dir, (block, part) => dent(g, block, part));
  } else launch(g.entity.dimension, shot, muzzle(g), muzzleVelocity(g));
  if (g.orders.at) g.orders.shots = (g.orders.shots ?? 0) + 1;
  show(g);
}
/** Ein Stoß gegen ein Tor: Nach genug Stößen bricht es. Ruht der Rammbock eine halbe Minute, ist alles wieder heil, was er angeschlagen hat. */
function dent(g, { location: { x, y, z } }, part) {
  const key = `${x},${y},${z}`, now = system.currentTick;
  if (now - (g.rammed ?? now) > 600) g.dents.clear();
  g.rammed = now;
  const sum = (g.dents.get(key) ?? 0) + part;
  if (sum >= 0.999) return g.dents.delete(key), true;
  g.dents.set(key, sum);
  return false;
}
/** So oft (Ticks) werden die Risse nachgezeichnet: Ein Teilchen lebt nur wenig länger, damit nichts in der Luft hängt, wenn der Block bricht. */
const CRACKS = 10, WAYS = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] }, TURNED = { east: "north", south: "east", west: "south", north: "west" };
/** Wie tief im Block liegt, was der Widder trifft? Gitter, Zäune und Scheiben stehen in der Mitte, eine geschlossene Tür an der Seite, von der sie wegschaut. */
function inset({ typeId: id, permutation }, [dx, dz]) {
  if (/(?<!trap)door$/.test(id)) {
    const turn = permutation.getState("minecraft:cardinal_direction"), [fx, fz] = WAYS[id.startsWith("minecraft:") ? TURNED[turn] : turn] ?? [0, 0];
    return fx * dx + fz * dz < 0 ? 13 / 16 : 0;
  }
  return /bars$|fence|pane$|chain$|_grate$/.test(id) ? 7 / 16 : 0;
}
/** Zeigt, wie weit die Blöcke vor dem Widder schon angeschlagen sind: Risse auf der Seite, die er trifft (das Spiel zeichnet sie sonst nur beim Abbauen). */
function cracks(g, now) {
  if (now - g.rammed > 600) return void g.dents.clear();
  const { dimension } = g.entity, f = forward(g.yaw), east = Math.abs(f.x) > Math.abs(f.z), way = east ? [Math.sign(f.x), 0] : [0, Math.sign(f.z)], plus = way[0] + way[1] > 0;
  for (const [key, part] of g.dents) {
    const [x, y, z] = key.split(",").map(Number), block = dimension.getBlock({ x, y, z });
    if (!block || block.isAir) {
      g.dents.delete(key);
      continue;
    }
    const deep = inset(block, way) - 0.01, side = plus ? deep : 1 - deep;
    particle(dimension, `kingdomsatwar:ram_crack_${Math.floor(part * 10 + 0.01)}${east ? "x" : "z"}`, east ? { x: x + side, y: y + 0.5, z: z + 0.5 } : { x: x + 0.5, y: y + 0.5, z: z + side });
  }
}
/** Lädt höchstens `most` Stück aus dem Gepäck. */
export function loadFrom(g, player, most = 64) {
  if (!g.entity.isValid) return 0;                                         // zerbrochen oder zerlegt, während sein Fenster offen stand
  const n =Math.min(most, g.type.capacity - g.own.a), free = player.getGameMode() === "Creative", got = free ? n : Math.min(n, count(player, g.type.ammo));
  if (got <= 0) return 0;
  if (!free) take(player, g.type.ammo, got);
  g.own.a += got;
  saveEngine(g);
  show(g);
  return got;
}

// ------------------------------------------------------------------------------------------------ Fahren
/** Die Säulen, in die das Gerät neu hineinragte, rückte es `reach` Blöcke weiter in diese Richtung. (Der Raum, den es im Spiel einnimmt, dreht sich nicht mit: Schräg
 *  voran stößt es mit der Ecke an.) */
function entering(g, dir, reach) {
  const { x, z } = g.entity.location, half = g.type.wide / 2 - 0.05, out = [];
  const [ax, bx, az, bz] = [x - half, x + half, z - half, z + half].map(Math.floor), [cx, dx, cz, dz] = [x + dir.x * reach - half, x + dir.x * reach + half, z + dir.z * reach - half, z + dir.z * reach + half].map(Math.floor);
  for (let i = cx; i <= dx; i++) for (let k = cz; k <= dz; k++) if (i < ax || i > bx || k < az || k > bz) out.push([i, k]);
  return out;
}
/** Ist der Weg frei? Sieht auf Rad- und Rahmenhöhe nach; eine Stufe von einem Block nimmt das Gerät (keinen Zaun). Gibt "", "step" oder "wall" zurück. */
function barrier(g, dir, reach) {
  const { dimension, location: p } = g.entity;
  let step = false;
  for (const [x, z] of entering(g, dir, reach)) {
    const low = dimension.getBlock({ x, y: p.y + 0.1, z });
    if (tall(low) || solid(dimension.getBlock({ x, y: p.y + 1.1, z })) || solid(dimension.getBlock({ x, y: p.y + 2.05, z }))) return "wall";
    step ||= solid(low);
  }
  return step ? "step" : "";
}
/** Laub, Ranken und Gestrüpp hielten in Java jedes Gerät auf. So ein Ungetüm walzt sie nieder – nur in Siedlungen, und wo nichts zu Bruch gehen darf, bleibt alles heil.
 *  `head`: auch, was der Widderkopf vor sich hat. */
function flatten(g, dir, head) {
  const { dimension, location: p } = g.entity, half = g.type.wide / 2, found = new Map(), cells = entering(g, dir, 0.4);
  if (head) for (const w of [-half, -half / 2, 0, half / 2, half]) cells.push([Math.floor(p.x + dir.x * 2.6 - dir.z * w), Math.floor(p.z + dir.z * 2.6 + dir.x * w)]);
  for (const [x, z] of cells) {
    for (const h of [0.1, 1.1, 2.05]) {
      const at = { x, y: Math.floor(p.y + h), z }, block = dimension.getBlock(at);
      if (block && BRUSH.test(block.typeId)) found.set(`${at.x},${at.y},${at.z}`, block);
    }
  }
  const spared = found.size && protection(dimension, p);
  if (!spared) return;
  let heard = false;
  for (const block of found.values()) {
    if (spared(block.location)) continue;
    const { typeId, location: { x, y, z } } = block;
    block.setType("minecraft:air");
    particle(dimension, "block", { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, { block: typeId, count: 5, spread: 0.3, speed: 0.05 });
    if (!heard) sound(dimension, "dig.grass", block.location, { volume: 0.8, pitch: 0.7 });
    heard = true;
  }
}
/** So weit (Grad) sieht ein Soldat links und rechts, ob er an einem Hindernis vorbeikommt. */
const FEELERS = [30, -30, 60, -60, 90, -90, 120, -120];
/** So lange (Ticks) sucht er nach einer Suche nicht noch einmal. */
const SOUGHT = 60;
/**
 * Wohin ein Soldat das Gerät lenkt, um nach `goal` zu kommen: geradeaus. Steht etwas im Weg, sucht er sich einen Weg darum herum (route.js, bis `stop` Blöcke vor das Ziel) und
 * fährt ihn von Punkt zu Punkt; findet er keinen, tastet er sich ein Stück daran vorbei. In Grad; undefined: Er überlegt noch, oder sie sind eingekeilt.
 */
export function steer(g, goal, now, stop = 2.7) {
  const p = g.entity.location, toward = at => Math.atan2(p.x - at.x, at.z - p.z) * 180 / Math.PI, straight = toward(goal), blocked = g.barrier === "wall" && !g.speed;
  if (g.route && Math.hypot(g.route.goal.x - goal.x, g.route.goal.z - goal.z) > 2) g.route = undefined;
  if (g.route) {
    const { route, route: { points } } = g;
    while (points.length && Math.hypot(points[0].x - p.x, points[0].z - p.z) < 0.5) points.shift();
    if (points.length) {
      // Der Widderkopf stößt oft schon an, ehe sie am Wendepunkt sind: Dann geht es gleich mit dem nächsten weiter
      if (!blocked || Math.abs(wrap(toward(points[0]) - g.yaw)) > 20) route.seen = now;
      else if (now - route.seen > 15) {
        points.shift();
        route.seen = now;
        g.barrier = "";
      }
    }
    if (points.length) return toward(points[0]);
    g.route = undefined;
    return straight;
  }
  const fresh = g.detour && now - g.detour.since < 30;
  if (g.detour && now < g.detour.until && (fresh || g.barrier !== "wall")) return g.detour.yaw;
  g.detour = undefined;
  if (!blocked) return straight;
  if (g.seeking) return undefined;
  if (now >= (g.sought ?? 0)) {
    g.seeking = true;
    search(g, { x: goal.x, z: goal.z }, stop, points => {
      g.seeking = false;
      g.sought = system.currentTick + SOUGHT;
      if (points?.length) Object.assign(g, { route: { goal: { x: goal.x, z: goal.z }, points, seen: system.currentTick }, barrier: "" });
    });
    return undefined;
  }
  for (const off of FEELERS) {
    const yaw = wrap(straight + off), way = forward(yaw);
    if (![0.2, 1.2, 2.2, 3.2].every(d => barrier(g, way, d) !== "wall")) continue;
    g.detour = { yaw, since: now, until: now + 40 + Math.round(3 / g.type.speed) };
    g.barrier = "";
    return yaw;
  }
  return undefined;
}
/** Rollt mit `want` Blöcken je Tick in Fahrtrichtung (negativ: zurück); am Boden bremst es von selbst. */
function roll(g, want) {
  const { entity, type } = g, now = system.currentTick;
  g.speed += (want - g.speed) * 0.25;
  if (Math.abs(g.speed) < 0.002) g.speed = 0;
  if (!g.speed) return;
  const f = forward(g.yaw), way = Math.sign(g.speed), dir = { x: f.x * way, z: f.z * way };
  if (now % 4 === 0 || g.way !== way) {
    g.way = way;
    const head = type.id === "battering_ram" && way > 0;
    flatten(g, dir, head);
    g.barrier = barrier(g, dir, 0.12);
    // der Widderkopf ragt vorn hinaus: Er legt sich ans Tor an (eine Stufe am Hang ist kein Tor)
    if (g.barrier !== "wall" && head) {
      const { x, y, z } = entity.location, at = { x: x + f.x * 2.5, z: z + f.z * 2.5 };
      if (solid(entity.dimension.getBlock({ ...at, y: y + 1.4 })) || tall(entity.dimension.getBlock({ ...at, y: y + 0.7 }))) g.barrier = "wall";
    }
  }
  if (g.barrier === "wall") return void (g.speed = 0);
  if (g.barrier === "step" && entity.isOnGround) {
    const p = entity.location;
    entity.teleport({ x: p.x + dir.x * 0.25, y: Math.floor(p.y + 0.1) + 1.02, z: p.z + dir.z * 0.25 }, { rotation: { x: 0, y: g.yaw } });
    g.barrier = "";
    return;
  }
  const v = entity.getVelocity();
  entity.applyImpulse({ x: f.x * g.speed - v.x, y: 0, z: f.z * g.speed - v.z });
  if (now % 9 === 0) sound(entity.dimension, "step.wood", entity.location, { volume: 0.7, pitch: 0.6 });
}
/** Wird es an der Leine gezogen? tow.js trägt sich hier ein: `fn(gerät)` gibt wahr zurück, solange es am Seil hängt. */
export const towing = { pull: () => false };

// ------------------------------------------------------------------------------------------------ Wer bedient es?
/** Fahrbefehl eines Soldaten: crew.js trägt sich hier ein. */
export const crew = { drive: () => 0, clear: () => undefined };
/** Was ein Fahrzeug tut, wenn der Lenker springt (Turm: die Brücke), und seine Anzeige. */
export const vehicles = { jump: () => undefined, status: () => undefined, rolls: () => true };
const stands = new Map();

function control(g, now) {
  const all = riders(g), driver = all[0];
  for (const rider of all) stand(g, rider, now);
  let drive = 0;
  if (driver?.typeId === "minecraft:player") {
    const { forward: ahead } = keys(driver);
    drive = g.type.speed ? (ahead > 0.3 ? 1 : ahead < -0.3 ? -0.6 : 0) : 0;
    if (g.type.speed) turnToward(g, driver.getRotation().y, g.type.turn * (drive ? 0.6 : 1));
    if (!g.type.vehicle) sight(g, driver, now);
  } else if (driver) drive = crew.drive(g, fighterOf(driver), now);
  if (now >= (g.hud ?? 0)) {
    g.hud = now + 10;
    all.forEach((rider, i) => rider.typeId === "minecraft:player" && actionbar(rider, i && g.type.vehicle ? vehicles.status(g, true) ?? "" : status(g)));
  }
  return { drive, all };
}
/** Alle stehen (nur auf dem Wagen sitzt man): Das Spiel ließe sonst jeden Reiter sitzen. */
function stand(g, rider, now) {
  if (g.type.sits || rider.typeId !== "minecraft:player" || (stands.get(rider.id) ?? 0) > now) return;
  stands.set(rider.id, now + 40);
  rider.playAnimation(`animation.kaw.war.${g.type.id === "siege_tower" ? "stand" : "work"}`, { blendOutTime: 0.1, stopExpression: "!query.is_riding", controller: "kaw_siege" });
}
/** Zielen mit dem Blick, dazu die Leuchtspur (nur für den Schützen). */
function sight(g, player, now) {
  const { type } = g;
  if (type.id === "ballista") lean(g, -player.getRotation().x);
  else if (type.lobs && now % 2 === 0) aimAt(g, aimedAt(player, AIM_RANGE));
  if (type.ammo && now % 5 === 0) preview(g, player);
}
const dot = (player, at, color, size) => {
  const map = new MolangVariableMap();
  map.setColorRGB("variable.color", { red: (color >> 16) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 });
  map.setFloat("variable.size", size);
  try {
    player.spawnParticle(particleId("dust"), at, map);
  } catch {
    // nicht geladen
  }
};
function preview(g, player) {
  const { at, points } = trace(g.entity.dimension, muzzle(g), muzzleVelocity(g), g.type.lobs ? 7 : 3, g.type.fall);
  points.forEach((p, i) => i > 1 && i % (g.type.lobs ? 4 : 2) === 0 && i < 90 && dot(player, p, g.type.lobs ? 0xffb05a : 0xffd27a, 1.1));
  if (!at) return;
  const r = Math.max(1, (g.type.blast ?? 0) * 0.6);
  for (let k = 0; k < 12; k++) dot(player, { x: at.x + Math.cos(k * Math.PI / 6) * r, y: at.y + 0.15, z: at.z + Math.sin(k * Math.PI / 6) * r }, 0xff4030, 1.4);
}
/** Der Griff zum Auslöser: Wer die Waffe bedient, wirft, schießt, stößt zu oder bewegt die Brücke. Wahr, wenn er an einer steht. */
export function pull(player) {
  const g = engines.get(mountBelow(player)?.id);
  if (!g || riders(g)[0]?.id !== player.id) return false;
  if (g.type.vehicle) vehicles.jump(g, player);
  else fire(g, player);
  return true;
}
onPress((player, button) => void (button === "jump" && pull(player)));
// Am Handy ist beim Reiten nicht immer ein Sprungknopf da: Dort löst auch ein Tippen ins Leere aus (und der Kommandostab, siehe crew.js)
const tipped = new Map();
world.afterEvents.playerSwingStart.subscribe(guard("Auslöser", ({ player, swingSource }) => {
  if (swingSource !== "Attack" && swingSource !== "None" || !player.isValid || !touches(player) || system.currentTick - (tipped.get(player.id) ?? -20) < 10) return;
  tipped.set(player.id, system.currentTick);
  pull(player);
}));

/** Die Winde knarrt beim Nachladen und klackt, wenn die Waffe wieder bereit ist. */
function windlass(g, now) {
  const { dimension, location } = g.entity, { reload } = g.type, t = since(g, now);
  if (t > 12 && t < reload && t % 12 === 0) sound(dimension, "crossbow.loading.middle", location, { volume: 0.5, pitch: 0.45 + Math.random() * 0.1 });
  else if (t === reload) sound(dimension, "crossbow.loading.end", location, { volume: 0.8, pitch: 0.5 });
}
/** Zustand in Prozent, rot, wenn es bald auseinanderbricht. */
export const healthLine = g => join(share(g) < 0.35 ? "§c" : "§7", S("health", Math.round(share(g) * 100)), "§r");
function status(g) {
  const { type } = g, name = join("§6", nameOf(g), "§r");
  if (type.vehicle) return vehicles.status(g, false) ?? name;
  const state = !loaded(g) ? join("§c", S("empty"), "§r") : ready(g) ? join("§a", K("ready"), "§r") : join("§7", S("reloading", Math.min(99, Math.round(since(g) / type.reload * 100))), "§r");
  if (type.id === "battering_ram") return S("status.ram", name, state, healthLine(g));
  const ammo = { translate: `item.${type.ammo}` };
  return type.id === "ballista" ? S("status.ballista", name, g.own.a, ammo, state, Math.round(g.pitch), healthLine(g)) : S("status", name, g.own.a, ammo, state, Math.round(range(type, g.power)), healthLine(g));
}

// ------------------------------------------------------------------------------------------------ Ablauf
system.runInterval(() => {
  if (!busy.size) return;
  const now = system.currentTick;
  for (const g of busy) {
    try {
      if (!g.entity.isValid) {
        busy.delete(g);
        continue;
      }
      const { drive, all } = control(g, now);
      if (g.releaseAt && now >= g.releaseAt) release(g);
      if (g.type.ammo) windlass(g, now);
      if (g.dents.size && now % CRACKS === 0) cracks(g, now);
      if (g.type.ammo && g.shown === false && ready(g)) show(g);
      g.towed = towing.pull(g, now);
      if (!g.towed) roll(g, vehicles.rolls(g, drive) ? drive * g.type.speed * (0.5 + 0.5 * share(g)) : 0);
      for (const fn of chores) fn(g, now);
      if (!all.length && !g.towed && !g.releaseAt && !g.speed && !g.orders.boarding?.length && ready(g) && !g.active) busy.delete(g);
    } catch (error) {
      busy.delete(g);
      if (g.entity.isValid) report(`Gerät ${g.type.id}`, error);
    }
  }
}, 1);
/** Was andere je Tick mit einem tätigen Gerät tun (Brücke des Turms, Aufsitzen): `fn(gerät, jetzt)`. */
export const chores = [];

kind(ENGINES, {
  every: 20,
  spawn: meet,
  load: meet,
  tick(entity) {
    const g = engines.get(entity.id) ?? meet(entity);
    if (riders(g).length || entity.getComponent("minecraft:leashable")?.isLeashed) stir(g);
    if (share(g) < 0.35) particle(entity.dimension, "smoke", { ...entity.location, y: entity.location.y + g.type.tall * 0.5 }, { count: 4, spread: { x: g.type.wide / 2, y: 0.4, z: g.type.wide / 2 }, speed: 0.01 });
  },
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  const g = engines.get(removedEntityId);
  if (!g) return;
  engines.delete(removedEntityId);
  busy.delete(g);
});
world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Gerät besetzt", ({ entity, eventId }) => {
  if (eventId !== "kaw:rider_on" && eventId !== "kaw:rider_off") return;
  const g = engines.get(entity.id);
  if (!g) return;
  stir(g);
  if (eventId === "kaw:rider_on") soon(() => entity.isValid && boarded(g), "An Bord");
}));
/** Wer neu aufgestiegen ist, liest, wie es geht; ein herrenloses Gerät gehört ihm. */
function boarded(g) {
  for (const [i, rider] of riders(g).entries()) {
    if (rider.typeId !== "minecraft:player" || g.greeted?.has(rider.id)) continue;
    (g.greeted ??= new Set()).add(rider.id);
    if (!ownerOf(g)) setOwner(g, rider.id);
    actionbar(rider, "§7", K(`controls.${g.type.key}${i && g.type.vehicle ? ".rider" : ""}`), !i && g.type.key !== "wagon" && touches(rider) ? join("\n§8", K("controls.touch")) : "");
    g.hud = system.currentTick + 60;
  }
  for (const id of g.greeted ?? []) if (!riders(g).some(r => r.id === id)) g.greeted.delete(id);
}

// ------------------------------------------------------------------------------------------------ Antippen
export const mayDismantle = (g, player) => !ownerOf(g) || ownerOf(g) === player.id || player.getGameMode() === "Creative";
/** Weitere Handgriffe (Leitern, Leine): `fn(gerät, spieler, gegenstand, geduckt)` gibt wahr zurück, wenn es damit getan ist. */
export const uses = [];
/** Geduckt mit leerer Hand am Planwagen: Hat noch jemand etwas vor, ehe das Spiel den Laderaum öffnet (ein Pferd an der Leine, tow.js)? `fn(gerät, spieler)` darf nur lesen. */
export const claims = [];
const PLANKS = /_planks$/, ROPE = /^minecraft:(lead|shears)$/, isWagon = g => g.type.id === "wagon";
/** Geht uns dieses Antippen an? Alles andere macht das Spiel: aufsteigen (auch mit einer Axt in der Hand), anleinen, den Laderaum des Planwagens öffnen (geduckt mit leerer Hand). */
export const concerns = ({ entity, player, item, sneaking }) => {
  const g = engines.get(entity.id), id = item?.typeId;
  if (!g || ROPE.test(id ?? "")) return !!g && sneaking && claims.some(fn => fn(g, player));
  if (sneaking) return !!item || !isWagon(g) || claims.some(fn => fn(g, player));
  return !!id && (id === g.type.ammo || PLANKS.test(id) && share(g) < 1 || id === "kingdomsatwar:command_baton" || id === "minecraft:ladder" && g.type.id === "siege_tower");
};
// Bedient wie in Java (und wie es in der Beschreibung des Bausatzes steht): geduckt mit leerer Hand zerlegt man ein Gerät, den Planwagen mit der Axt. Das Fenster mit allen Handgriffen
// auf einmal öffnet sich am Handy und wenn man geduckt irgendetwas anderes in der Hand hat.
touch(ENGINES, ({ entity, player, item, sneaking }) => {
  const g = engineOf(entity), axe = !!item?.hasTag("minecraft:is_axe");
  if (!g || item?.typeId === "kingdomsatwar:command_baton") return true;
  for (const fn of uses) if (fn(g, player, item, sneaking)) return true;
  if (item?.typeId === g.type.ammo && g.type.ammo) return refill(g, player);
  if (item && PLANKS.test(item.typeId) && share(g) < 1) return mendWith(g, player);
  if (!sneaking || ROPE.test(item?.typeId ?? "") || isWagon(g) && !item) return false;
  return (isWagon(g) ? axe : !item) && !touches(player) ? dismantle(g, player) : openEngine(player, g);
}, { before: concerns });
function refill(g, player) {
  const ammo = { translate: `item.${g.type.ammo}` };
  if (g.own.a >= g.type.capacity) return void actionbar(player, "§7", S("full", ammo));
  loadFrom(g, player, player.getGameMode() === "Creative" ? 16 : handOf(player)?.amount ?? 1);
  sound(g.entity.dimension, g.type.id === "ballista" ? "crossbow.loading.end" : "dig.stone", g.entity.location, { volume: 0.9, pitch: 0.8 });
  actionbar(player, "§6", S("loaded", g.own.a, g.type.capacity, ammo));
}
function mendWith(g, player) {
  const p = g.entity.location;
  consume(player);
  mendEngine(g, 0.1);
  sound(g.entity.dimension, "dig.wood", p, { volume: 1, pitch: 0.9 });
  particle(g.entity.dimension, "block", { x: p.x, y: p.y + g.type.tall / 2, z: p.z }, { block: "minecraft:oak_planks", count: 12, spread: { x: g.type.wide * 0.3, y: 0.4, z: g.type.wide * 0.3 }, speed: 0.05 });
  actionbar(player, "§a", S("repaired", Math.round(share(g) * 100)));
}
/** Bessert aus (Bretter; der Belagerungsknecht mit jedem Hammerschlag ein wenig, crew.js). */
export const mendEngine = (g, part) => void setShare(g, share(g) + part);
/** Das Fenster eines Geräts: was es kann, wer es bedient, zerlegen. `pages`: andere hängen Knöpfe an (Mannschaft, Laderaum, Stockwerke). */
export const pages = [];
export function openEngine(player, g) {
  if (!g.entity.isValid) return undefined;
  const again = () => openEngine(player, g), mine = mayDismantle(g, player), ammo = g.type.ammo && { translate: `item.${g.type.ammo}` };
  return list(player, {
    title: nameOf(g),
    body: lines(healthLine(g), ammo ? K("stock", g.own.a, g.type.capacity, ammo) : undefined, join("§7", K(`about.${g.type.key}`), "§r"), mine ? undefined : join("§c", S("not_yours"), "§r")),
    entries: [
      ammo && g.own.a < g.type.capacity && (count(player, g.type.ammo) || player.getGameMode() === "Creative") && { text: K("load"), icon: `textures/kaw/item/${g.type.ammo.slice(14)}`, info: K("load.info", count(player, g.type.ammo)), run: () => (loadFrom(g, player), again()) },
      ...pages.map(fn => fn(g, player, again)).flat().filter(Boolean),
      mine && { text: join("§4", K("dismantle")), icon: "textures/items/iron_axe", info: K("dismantle.info"), run: () => dismantle(g, player) },
      { text: t("kaw.war.back"), run: () => undefined },
    ].filter(Boolean),
  });
}

// ------------------------------------------------------------------------------------------------ Zerlegen, Schaden
/** Wer aufsitzt, steigt ab; was geladen ist, fällt heraus. tower.js und wagon.js ergänzen es. */
export const unload = [];
function clear(g) {
  crew.clear(g);
  for (const fn of unload) fn(g);
  g.entity.getComponent("minecraft:leashable")?.unleash();
  g.entity.getComponent("minecraft:rideable")?.ejectRiders();
}
const CONDITION = "kaw:condition";
/** Der Bausatz in diesem Zustand. */
export function kit(type, part) {
  const stack = new ItemStack(type.entity);
  if (part < 0.999) stack.setDynamicProperty(CONDITION, Math.max(0.05, part));
  return stack;
}
export const condition = stack => stack.getDynamicProperty(CONDITION) ?? 1;
export function dismantle(g, player) {
  if (!g.entity.isValid || !mayDismantle(g, player)) return void actionbar(player, "§c", S("not_yours"));
  const { entity, type } = g, p = entity.location;
  clear(g);
  hand(player, kit(type, share(g)));
  for (let rest = g.own.a; rest > 0; rest -= 16) hand(player, new ItemStack(type.ammo, Math.min(16, rest)));
  sound(entity.dimension, "dig.wood", p, { volume: 1, pitch: 0.8 });
  particle(entity.dimension, "poof", { ...p, y: p.y + type.tall * 0.4 }, { count: 16, spread: { x: type.wide * 0.4, y: 0.4, z: type.wide * 0.4 }, speed: 0.02 });
  engines.delete(g.id);
  entity.remove();
  return true;
}
function breakApart(g) {
  const { entity, type } = g, { dimension, location: p } = entity, mid = { x: p.x, y: p.y + type.tall / 2, z: p.z };
  clear(g);
  particle(dimension, "block", mid, { block: "minecraft:oak_planks", count: 80, spread: { x: type.wide * 0.4, y: type.tall * 0.4, z: type.wide * 0.4 }, speed: 0.15 });
  particle(dimension, "large_smoke", mid, { count: 20, spread: 0.6, speed: 0.05 });
  sound(dimension, "mob.zombie.woodbreak", p, { volume: 1.4, pitch: 0.7 });
  for (const [id, low, high] of SALVAGE[type.id]) {
    const n = low + Math.floor(Math.random() * (high - low + 1));
    if (n) dimension.spawnItem(new ItemStack(`minecraft:${id}`, n), { ...p, y: p.y + 0.5 });
  }
  engines.delete(g.id);
  entity.remove();
}
/** Schaden in Lebenspunkten, von Geschossen dieses Themas. */
function damage(entity, amount) {
  const g = engineOf(entity), h = entity.isValid && health(entity);
  if (!g || !h) return;
  splinter(g);
  if (h.currentValue - amount <= 0) breakApart(g);
  else h.setCurrentValue(h.currentValue - amount);
}
wreck.hurt = damage;
function splinter(g) {
  const p = g.entity.location;
  sound(g.entity.dimension, "mob.zombie.wood", p, { volume: 0.6, pitch: 1.2 + Math.random() * 0.3 });
  particle(g.entity.dimension, "block", { x: p.x, y: p.y + g.type.tall / 2, z: p.z }, { block: "minecraft:oak_planks", count: 8, spread: { x: g.type.wide * 0.3, y: g.type.tall * 0.3, z: g.type.wide * 0.3 }, speed: 0.1 });
}
const IGNORED = new Set(["fall", "drowning", "suffocation", "starve", "magic", "wither", "freezing", "contact", "flyIntoWall", "temperature"]);
/** Führt er eine Axt? Auch die Labrys zählt, und bei Soldaten und Kriegern das, was sie in der Hand halten (Pioniere und Hauptleute von Haus aus eine). */
function axed(by) {
  if (by?.typeId === "minecraft:player") return !!handOf(by)?.hasTag("minecraft:is_axe");
  const f = fighterOf(by);
  return /_axe$|labrys$/.test(f?.me?.w?.id ?? f?.type?.main ?? f?.role?.main ?? "");
}
onDamage("Belagerungsgerät", 6, hit => {
  const g = engines.get(hit.target.id);
  if (!g) return;
  const by = hit.attacker;
  if (IGNORED.has(hit.cause) || by && friendly({ side: sideFor(g), engine: g.id }, by) && by.id !== ownerOf(g) || by && riders(g).some(r => r.id === by.id)) return void (hit.cancel = true);
  if (by?.typeId === "minecraft:player" && by.getGameMode() === "Creative") {
    hit.cancel = true;
    return void system.run(() => g.entity.isValid && (clear(g), engines.delete(g.id), g.entity.remove()));
  }
  if (hit.cause === "projectile" || hit.projectile) hit.amount *= 0.25;                     // Pfeile bleiben im Holz stecken
  else if (/xplosion/.test(hit.cause)) hit.amount *= 1.5;
  else if (axed(by)) hit.amount *= 2;
  const lethal = hit.amount >= hit.health;
  if (lethal) hit.cancel = true;
  system.run(() => g.entity.isValid && (lethal ? breakApart(g) : splinter(g)));
});
export const usable = entity => !!engineOf(entity) && alive(entity);
