// Spawner rufen auch bei Licht (Java: rules/LitSpawners): Eine Fackel daneben stellt keinen mehr ab, weder die von Minecraft noch unsere. Alles andere gilt weiter:
// Es braucht Platz und jemanden in der Nähe, mehr als sechs stehen nie darum, und wo es friedlich ist, kommt niemand.
//
// Bedrocks Spawner fragt selbst nach dem Licht (gemessen: tests/spawner.js): Lohen und Silberfischchen ruft er bis zur Helligkeit 11, alle anderen nur, wo es ganz
// finster ist. Ein Script kann ihn nicht umstimmen. Darum ruft dieses an seiner Stelle, aber nur an die Plätze, die ihm zu hell sind – sonst kämen an den übrigen
// zweimal so viele. Bauende stört es nicht: Es braucht jemanden, der nicht im Kreativmodus spielt.
//
// Wer im Käfig sitzt, verrät das Spiel einem Script nicht, darum merkt es sich ihn: Fast jeder betritt so einen Raum zuerst im Dunkeln, und dann ruft der Spawner
// selbst. Für die übrigen weiß es, wen wir in unsere Bauwerke gesetzt haben, und bei denen des Spiels sagt es das, was ringsum verbaut ist.
import { BlockVolume, Difficulty, GameMode, system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { particle } from "../core/fx.js";
import { book } from "../core/store.js";
import { every, guard } from "../core/time.js";
import { rand, randInt } from "../core/vec.js";
import { isFirm } from "../world/ground.js";
import { placeAt } from "../world/places.js";

const CAGE = "minecraft:mob_spawner", CRAWLER = "kingdomsatwar:crystal_crawler";
/** Wie in Java (BaseSpawner): So nah muss jemand sein, so weit um den Käfig erscheinen sie, so viele auf einmal; stehen so viele darum, kommt keiner mehr; so viele
 *  Ticks ruht er danach. */
const RANGE = 16, SPREAD = 4, COUNT = 4, MOST = 6, PAUSE = [200, 800];
/** Wen dieses Script ruft: [Breite, Höhe, ab diesem Licht ruft ihn das Spiel nicht mehr selbst]. */
const SHY = Object.fromEntries(Object.entries({
  zombie: [0.6, 1.95, 1], zombie_villager_v2: [0.6, 1.95, 1], husk: [0.6, 1.95, 1], drowned: [0.6, 1.95, 1], skeleton: [0.6, 1.99, 1], stray: [0.6, 1.99, 1], bogged: [0.6, 1.99, 1],
  creeper: [0.6, 1.7, 1], spider: [1.4, 0.9, 1], cave_spider: [0.7, 0.5, 1], enderman: [0.6, 2.9, 1], witch: [0.6, 1.95, 1], magma_cube: [1.04, 1.04, 1],
  blaze: [0.6, 1.8, 12], silverfish: [0.4, 0.3, 12],
}).map(([name, traits]) => [`minecraft:${name}`, traits]).concat([[CRAWLER, [1.2, 0.65, 1]]]));
/** Ab welchem Licht das Spiel diese Art nicht mehr selbst ruft. */
export const silentFrom = id => SHY[id]?.[2];

const centre = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
const keyOf = ({ id }, { x, y, z }) => `${id.slice(id.indexOf(":") + 1)} ${x} ${y} ${z}`;
/** Die Käfige bis `far` weit um diese Stelle (nach oben und unten `high`). */
function cagesIn(dimension, { x, y, z }, far, high = far) {
  const { min, max } = dimension.heightRange, low = Math.max(min, y - high), top = Math.min(max - 1, y + high);
  if (low > top) return [];
  return [...dimension.getBlocks(new BlockVolume({ x: x - far, y: low, z: z - far }, { x: x + far, y: top, z: z + far }), { includeTypes: [CAGE] }, true).getBlockLocationIterator()];
}

// ------------------------------------------------------------------------------------------- Wer sitzt darin?
/** „welt x y z“ -> Art; die zuletzt gelernte steht hinten, mehr als KNOWN merkt sich niemand. */
const known = book("kaw:cages", () => ({})), KNOWN = 300;
/** Einmal kann ein Zufall sein (jemand lockte einen anderen her): Umlernen braucht zwei von derselben Art nacheinander. */
const doubts = new Map();
export function learn(dimension, at, id) {
  const key = keyOf(dimension, at), { data } = known;
  if (data[key] === id) return void doubts.delete(key);
  if (data[key] && doubts.get(key) !== id) return void doubts.set(key, id);
  doubts.delete(key);
  delete data[key];
  data[key] = id;
  for (const old of Object.keys(data).slice(0, -KNOWN)) delete data[old];
  known.touch();
}
/** Wen dieses Script selbst gerufen hat (daraus lernt es nichts). */
const called = new Set();
/** Wer kann in einem Käfig sitzen? Jedes Tier und jedes Ungeheuer des Spiels, denn ein Ei stellt ihn um; unsere eigenen setzt nur die Kristallmine hinein. */
const caged = entity => entity.typeId === CRAWLER || entity.typeId.startsWith("minecraft:") && entity.hasComponent("minecraft:health");
world.afterEvents.entitySpawn.subscribe(guard("Spawner", ({ entity, cause }) => {
  if (cause !== "Spawned" || !entity.isValid || called.delete(entity.id) || !caged(entity)) return;
  const { dimension, location } = entity;
  // (von selbst erscheint niemand so nah bei einem Spieler)
  if (!dimension.getPlayers({ location, maxDistance: RANGE + 6, closest: 1 }).length) return;
  const cages = cagesIn(dimension, location, SPREAD + 0.5, 2);
  if (cages.length === 1) learn(dimension, cages[0], entity.typeId);
}));

/** Wer in den Käfigen unserer Bauwerke sitzt (setzt tools/kaw/structures.py hinein; in den Tiefendungeons sind es verschiedene) … */
const SKELETON = "minecraft:skeleton", BLAZE = "minecraft:blaze", SPIDER = "minecraft:cave_spider", MAGMA = "minecraft:magma_cube";
const HOMES = { barrow: SKELETON, crypt: SKELETON, forgotten_vault: SKELETON, ember_dungeon: BLAZE, ash_forge: BLAZE, brood_grotto: SPIDER, hortfeste: MAGMA, crystal_mine: CRAWLER };
/** … und in denen des Spiels, nach dem, was ringsum verbaut ist: Mine, Netherfestung, Festung, Bastion. */
const SIGNS = [["minecraft:web", SPIDER], ["minecraft:nether_brick", BLAZE], ["minecraft:end_portal_frame", "minecraft:silverfish"], ["minecraft:polished_blackstone_bricks", MAGMA]];
function guess(dimension, { x, y, z }) {
  const kind = placeAt(dimension, { x, y, z }, 2)?.kind;
  if (HOMES[kind]) return HOMES[kind];
  const { min, max } = dimension.heightRange, box = new BlockVolume({ x: x - 5, y: Math.max(min, y - 3), z: z - 5 }, { x: x + 5, y: Math.min(max - 1, y + 3), z: z + 5 });
  return SIGNS.find(([sign]) => dimension.containsBlock(box, { includeTypes: [sign] }, true))?.[1] ?? (kind === "deep_dungeon" ? SKELETON : "minecraft:zombie");
}
/** Käfig -> geratene Art (bis zum Neuladen; wer lernt, rät nicht mehr). */
const guessed = new Map();
export function tenant(dimension, at) {
  const key = keyOf(dimension, at);
  if (known.data[key]) return known.data[key];
  if (!guessed.has(key)) guessed.set(key, guess(dimension, at));
  return guessed.get(key);
}

// ------------------------------------------------------------------------------------------- Rufen
/** Hat jemand dieser Größe hier Platz? */
function roomy(dimension, { x, y, z }, [wide, high]) {
  const cells = (from, to) => Array.from({ length: Math.floor(to) - Math.floor(from) + 1 }, (_, i) => Math.floor(from) + i), half = wide / 2;
  return cells(y, y + high).every(cy => cells(x - half, x + half).every(cx => cells(z - half, z + half).every(cz => {
    const block = dimension.getBlock({ x: cx, y: cy, z: cz });
    return block && !block.isLiquid && !isFirm(block);
  })));
}
/** Ist es dem Spawner des Spiels an dieser Stelle zu hell? Der Himmel stört ihn erst am Tag: Nachts im Freien (Licht 4) ruft er selbst. */
function glaring(dimension, spot, id) {
  const light = dimension.getLightLevel(spot), from = silentFrom(id);
  return light >= (light > dimension.getSkyLightLevel(spot) ? from : Math.max(from, 8));
}
/** Ruft einmal an die hellen Plätze um diesen Käfig; gibt zurück, ob er danach ruht (sonst versucht er es gleich wieder, wie in Java). */
function call(dimension, at, id) {
  const { x, y, z } = at;
  let room = MOST - dimension.getEntities({ type: id, location: { x: x - SPREAD, y: y - SPREAD, z: z - SPREAD }, volume: { x: SPREAD * 2 + 1, y: SPREAD * 2 + 1, z: SPREAD * 2 + 1 } }).length;
  if (room <= 0) return true;
  let came = 0, left = 0;
  for (let i = 0; i < COUNT && came < room; i++) {
    const spot = { x: x + 0.5 + (Math.random() - Math.random()) * SPREAD, y: y + randInt(-1, 1), z: z + 0.5 + (Math.random() - Math.random()) * SPREAD };
    if (!roomy(dimension, spot, SHY[id])) continue;
    if (!glaring(dimension, spot, id)) {
      left++;                                        // (dorthin ruft er selbst)
      continue;
    }
    called.add(dimension.spawnEntity(id, spot, { initialRotation: rand(-180, 180) }).id);
    particle(dimension, "poof", { ...spot, y: spot.y + 0.5 }, { count: 6, spread: 0.3, speed: 0.02 });
    came++;
  }
  if (came) for (const name of ["flame", "smoke"]) particle(dimension, name, centre(at), { count: 10, spread: 0.5, speed: 0.01 });
  return came + left > 0;
}

/** Käfig -> ab diesem Tick ruft er wieder. */
const rest = new Map();
/** Nur für Proben: Alle Käfige sind sofort wieder an der Reihe. */
export const awake = () => rest.forEach((_, key) => rest.set(key, 0));
/** Sieht nach, wer an der Reihe ist (jede Sekunde; nach Käfigen gesucht wird nur um die, für die einer rufen darf). */
export function look() {
  if (world.getDifficulty() === Difficulty.Peaceful) return;
  const now = system.currentTick, near = new Map();
  for (const player of everyone()) {
    if (!player.isValid || !alive(player) || [GameMode.Creative, GameMode.Spectator].includes(player.getGameMode())) continue;
    const { dimension, location } = player;
    for (const at of cagesIn(dimension, location, RANGE)) {
      const c = centre(at);
      if (Math.hypot(c.x - location.x, c.y - location.y, c.z - location.z) <= RANGE) near.set(keyOf(dimension, at), [dimension, at]);
    }
  }
  for (const [key, [dimension, at]] of near) {
    if (!rest.has(key)) rest.set(key, now + randInt(20, 100));          // (eben erst kam jemand dazu)
    if (now < rest.get(key)) continue;
    const id = tenant(dimension, at);
    if (!SHY[id] || call(dimension, at, id)) rest.set(key, now + randInt(...PAUSE));
  }
  for (const [key, until] of rest) if (!near.has(key) && now > until + 1200) rest.delete(key);
}
every(20, look, "Spawner bei Licht");
