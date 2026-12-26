// Der rollende Felsen des Fallentempels: Er fällt aus einer Felsenfalle, rollt dann in eine Richtung – erst langsam, dann immer schneller, bergab noch
// schneller; ein wenig langsamer als jemand, der rennt, schneller als jeder, der geht. Wen er erfasst, den zermalmt er fast; was keinen Halt hat (Fackeln,
// Pflanzen, Spinnweben), walzt er nieder. An der ersten Wand zerschellt er. (Wie er sich dreht, zeigt rp/entity/dungeon.patch.json.)
import { system, world } from "@minecraft/server";
import { everyoneIn } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { late } from "../core/lag.js";
import { guard } from "../core/time.js";
import { isFirm } from "../world/ground.js";
import { shake } from "./collapse.js";
import { DIRS } from "./darts.js";
import { springs } from "./temple.js";
import { trapHurt } from "./traps.js";

const BOULDER = "kingdomsatwar:rolling_boulder", SIZE = 2.8, RADIUS = 1.4;
/** Größte Geschwindigkeit auf ebenem Boden (Blöcke je Tick; wer rennt, schafft 0,28), wie schnell sie wächst, was es bergab dazugibt. */
const FASTEST = 0.265, GAIN = 0.011, STEEP = 0.02, DOWNHILL = 0.09;
/** So viele Stellen merkt er sich, eine je Tick (weiter weg ist niemand, siehe `late`). */
const MEMORY = 9;
const YAW = { south: 0, west: 90, north: 180, east: -90 };
const rolling = new Map();
let running;

/** Ist an dieser Stelle etwas, das ihn trägt oder aufhält? Dann die Höhe seiner Oberkante (0 bis 1), sonst 0. */
function top(dimension, x, y, z) {
  const b = dimension.getBlock({ x, y, z });
  if (!b || b.isAir || b.isLiquid) return 0;
  const { typeId, permutation } = b;
  if (typeId === "kingdomsatwar:temple_door") return permutation.getState("kaw:row") + permutation.getState("kaw:stage") < 4 ? 1 : 0;
  if (typeId === "kingdomsatwar:brittle_tile") return permutation.getState("kaw:stage") === "fallen" ? 0 : 1;
  if (/_slab$/.test(typeId) && !/double/.test(typeId)) return permutation.getState("minecraft:vertical_half") === "top" ? 1 : 0.5;
  return isFirm(b) ? 1 : 0;
}
/** Die Oberkante des Bodens unter (x, z), gesucht von `from` an abwärts, höchstens fünf Blöcke. */
function floorAt(dimension, x, z, from) {
  for (let y = Math.floor(from), i = 0; i <= 5; i++, y--) {
    const high = top(dimension, Math.floor(x), y, Math.floor(z));
    if (high && y + high <= from + 1e-3) return y + high;
  }
  return from - 6;
}
/** Steht vor ihm eine Wand oder eine Stufe, die höher ist als sechs Zehntel? */
function blocked(dimension, x, y, z, dir) {
  const fx = x + dir.x * RADIUS, fz = z + dir.z * RADIUS;
  for (const side of [-1, 0, 1]) for (const high of [0.7, 1.4, 2.3]) {
    const by = Math.floor(y + high), edge = top(dimension, Math.floor(fx - dir.z * side), by, Math.floor(fz + dir.x * side));
    if (edge && by + edge > y + 0.6) return true;
  }
  return false;
}
/** Lässt einen Felsen aus der Falle bei `at` fallen; er rollt nach `facing`. Gibt false zurück, wenn dort kein Platz ist. */
export function dropBoulder(dimension, at, facing) {
  const pos = { x: at.x + 0.5, y: at.y - SIZE - 0.02, z: at.z + 0.5 };
  for (const dx of [-1, 0, 1]) for (const dz of [-1, 0, 1]) for (const up of [0.3, 1.4, 2.4]) if (top(dimension, Math.floor(pos.x + dx), Math.floor(pos.y + up), Math.floor(pos.z + dz))) return false;
  const entity = dimension.spawnEntity(BOULDER, pos, { initialRotation: YAW[facing] ?? 0 });
  rolling.set(entity.id, { entity, dimension, pos, dir: DIRS[facing] ?? DIRS.north, yaw: YAW[facing] ?? 0, speed: 0, fall: 0, age: 0, pace: 0, hits: new Map(), trail: [{ ...pos }] });
  running ??= system.runInterval(guard("Rollender Felsen", roll), 1);
  sound(dimension, "DEEPSLATE_BREAK", at, { volume: 1.6, pitch: 0.45 });
  particle(dimension, "block", { x: at.x + 0.5, y: at.y - 0.2, z: at.z + 0.5 }, { block: "minecraft:sandstone", count: 50, spread: { x: 0.8, y: 0.1, z: 0.8 }, speed: 0.1 });
  return true;
}
function roll() {
  for (const own of rolling.values()) {
    if (own.entity.isValid) step(own);
    else rolling.delete(own.entity.id);
  }
  if (rolling.size) return;
  system.clearRun(running);
  running = undefined;
}
function step(own) {
  const { entity, dimension, pos, dir } = own;
  if (++own.age > 1200 || pos.y < -100) return shatter(own);
  let { y } = pos;
  const floor = floorAt(dimension, pos.x, pos.z, y + 0.6);
  if (y > floor + 1e-3) {
    // im Fall: schneller und schneller hinab, bis zum Boden
    own.fall = Math.max(-1.2, own.fall - 0.08);
    y = Math.max(floor, y + own.fall);
    if (y <= floor) {
      if (own.fall < -0.25) {
        sound(dimension, "ANVIL_LAND", { ...pos, y }, { volume: 0.6, pitch: 0.35 });
        sound(dimension, "DEEPSLATE_BREAK", { ...pos, y }, { volume: 1.5, pitch: 0.5 });
        particle(dimension, "block", { ...pos, y: y + 0.1 }, { block: "minecraft:sandstone", count: 40, spread: { x: 1.2, y: 0.1, z: 1.2 }, speed: 0.1 });
      }
      own.fall = 0;
    }
  } else {
    own.fall = 0;
    y = floor;
  }
  const grounded = y <= floor + 1e-3;
  if (grounded) {
    const downhill = y - floorAt(dimension, pos.x + dir.x * 1.2, pos.z + dir.z * 1.2, y + 0.6) > 0.2;
    own.speed = Math.min(FASTEST + (downhill ? DOWNHILL : 0), own.speed + GAIN + (downhill ? STEEP : 0));
  }
  const x = pos.x + dir.x * own.speed, z = pos.z + dir.z * own.speed;
  if (own.speed > 0 && blocked(dimension, x, y, z, dir)) return shatter(own);
  // eine flache Stufe nimmt er mit
  const next = floorAt(dimension, x, z, y + 0.6);
  if (grounded && next > y && next - y <= 0.6) y = next;
  Object.assign(pos, { x, y, z });
  own.trail = [{ x, y, z }, ...own.trail].slice(0, MEMORY);
  entity.teleport(pos, { rotation: { x: 0, y: own.yaw } });
  const pace = Math.round((own.speed / FASTEST) * 8);
  if (pace !== own.pace) entity.setProperty("kingdomsatwar:pace", Math.min(12, (own.pace = pace)));
  if (own.age % 2 === 0) crush(own);
  if (own.age % 3 === 0) smash(dimension, pos);
  if (!grounded || own.speed <= 0.04 || own.age % 5) return undefined;
  sound(dimension, "GRINDSTONE_USE", { ...pos, y: y + 1 }, { volume: 1.4, pitch: 0.3 });
  sound(dimension, "RAVAGER_STEP", { ...pos, y: y + 1 }, { volume: 1.2, pitch: 0.5 });
  particle(dimension, "block", { x: x - dir.x * 1.1, y: y + 0.1, z: z - dir.z * 1.1 }, { block: "minecraft:sandstone", count: 6, spread: { x: 0.8, y: 0.1, z: 0.8 } });
  // der Boden bebt unter dem, der vor ihm herläuft
  if (own.age % 10 === 0) for (const player of everyoneIn(dimension.id)) {
    const far = Math.hypot(player.location.x - x, player.location.y - y, player.location.z - z);
    if (far < 14) shake(player, 0.3 * (1 - far / 14), 12);
  }
  return undefined;
}
/** Wo er für diesen hier gerade ist: Wer vor ihm davonläuft, sieht ihn noch ein Stück weiter hinten (core/lag.js), über einen Realm fast zwei Blöcke. */
export const looming = (own, victim) => own.trail[Math.min(late(victim), own.trail.length - 1)];
/** Wen er erfasst: viel Schaden, und er schleudert ihn vor sich her. */
function crush(own) {
  if (own.speed < 0.04) return;
  const { dimension, pos, dir, hits, age, trail } = own, back = trail.at(-1), long = Math.hypot(pos.x - back.x, pos.y - back.y, pos.z - back.z);
  for (const victim of dimension.getEntities({ location: { x: (pos.x + back.x) / 2, y: (pos.y + back.y) / 2 + RADIUS, z: (pos.z + back.z) / 2 }, maxDistance: 3.4 + long / 2, excludeTypes: [BOULDER, "minecraft:item", "minecraft:xp_orb"] })) {
    const p = victim.location, at = looming(own, victim);
    if (Math.abs(p.x - at.x) > RADIUS + 0.45 || Math.abs(p.z - at.z) > RADIUS + 0.45 || p.y > at.y + SIZE + 0.1 || p.y < at.y - 1.8 || age - (hits.get(victim.id) ?? -100) < 10 || !springs(victim)) continue;
    hits.set(victim.id, age);
    if (!trapHurt(victim, 4 + 40 * own.speed, "contact", "rolling_boulder")) continue;
    const push = 0.6 + 2.6 * own.speed;
    if (victim.typeId === "minecraft:player") victim.applyKnockback({ x: dir.x * push, z: dir.z * push }, 0.45);
    else victim.applyImpulse({ x: dir.x * push, y: 0.45, z: dir.z * push });
    sound(dimension, "ANVIL_LAND", p, { volume: 0.5, pitch: 0.6 });
  }
}
/** Was keinen Halt hat und ihm im Weg liegt, walzt er nieder. */
function smash(dimension, { x, y, z }) {
  for (let bx = Math.floor(x - 1.2); bx <= Math.floor(x + 1.2); bx++) for (let bz = Math.floor(z - 1.2); bz <= Math.floor(z + 1.2); bz++) for (let by = Math.floor(y + 0.05); by <= Math.floor(y + 2.7); by++) {
    const b = dimension.getBlock({ x: bx, y: by, z: bz });
    if (!b || b.isAir || b.isLiquid || /temple_door$|brittle_tile$|barrier$|light_block|structure_void$/.test(b.typeId) || top(dimension, bx, by, bz)) continue;
    dimension.runCommand(`setblock ${bx} ${by} ${bz} air destroy`);
  }
}
/** Er zerschellt: Splitter, Staub, ein Krachen – und weg ist er. */
export function shatter({ entity, dimension, pos }) {
  const at = { ...pos, y: pos.y + RADIUS };
  sound(dimension, "GENERIC_EXPLODE", at, { volume: 0.8, pitch: 0.55 });
  sound(dimension, "DEEPSLATE_BREAK", at, { volume: 2, pitch: 0.45 });
  particle(dimension, "block", at, { block: "minecraft:sandstone", count: 120, spread: 1, speed: 0.2 });
  particle(dimension, "block", at, { block: "minecraft:smooth_sandstone", count: 50, spread: { x: 1.2, y: 0.8, z: 1.2 }, speed: 0.15 });
  particle(dimension, "poof", at, { count: 24, spread: { x: 1, y: 0.8, z: 1 }, speed: 0.03 });
  rolling.delete(entity.id);
  if (entity.isValid) entity.remove();
}
/** Alle, die gerade rollen (für Proben). */
export const boulders = () => [...rolling.values()];
// Was beim Schließen der Welt gerade rollte, ist fort
world.afterEvents.entityLoad.subscribe(guard("Rollender Felsen", ({ entity }) => entity.isValid && entity.typeId === BOULDER && !rolling.has(entity.id) && entity.remove()));
