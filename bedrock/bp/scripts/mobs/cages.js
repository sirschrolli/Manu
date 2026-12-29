// Spawner rufen auch bei Licht (Java: rules/LitSpawners): Eine Fackel daneben stellt keinen mehr ab, weder die von Minecraft noch unsere. Alles andere gilt weiter:
// Es braucht Platz und jemanden in der Nähe, mehr als sechs stehen nie darum, und wo es friedlich ist, kommt niemand.
//
// Bedrocks Spawner fragt selbst nach dem Licht, je Art verschieden (gemessen: tests/spawner.js – Zombies ruft er nur bei 0, Lohen bis 11, nachts im Freien auch bei
// 4), und ein Script kann ihn nicht umstimmen. Darum hört dieses hin: Ruft das Spiel selbst, schweigt es. War jemand lange genug in der Nähe, und nichts kam, dann
// ruft es an seiner Stelle, in dessen Takt, bis das Spiel wieder selbst ruft. So kommt nie das Doppelte, welche Art es auch ist. Bauende stört es nicht: Es braucht
// jemanden, der nicht im Kreativmodus spielt.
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
/** So lange (Ticks) hört das Script hin, ehe es ruft: wenn jemand eben erst kam, und nachdem das Spiel zuletzt selbst gerufen hat (dessen Pause dauert höchstens 800). */
const FIRST = 300, QUIET = 900;
/** Breite und Höhe derer, die in Käfigen sitzen; alle anderen brauchen so viel Platz wie MIDDLING. */
const MIDDLING = [0.9, 1.9], SIZES = { creeper: [0.6, 1.7], spider: [1.4, 0.9], cave_spider: [0.7, 0.5], silverfish: [0.4, 0.3], enderman: [0.6, 2.9], blaze: [0.6, 1.8], magma_cube: [1.04, 1.04],
  crystal_crawler: [1.2, 0.65], ...Object.fromEntries(["zombie", "zombie_villager_v2", "husk", "drowned", "skeleton", "stray", "bogged", "witch"].map(name => [name, [0.6, 1.95]])) };

const plain = id => id.slice(id.indexOf(":") + 1);
const centre = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
const keyOf = ({ id }, { x, y, z }) => `${plain(id)} ${x} ${y} ${z}`;
/** Die Käfige bis `far` weit um diese Stelle (nach oben und unten `high`). */
function cagesIn(dimension, { x, y, z }, far, high = far) {
  const { min, max } = dimension.heightRange, low = Math.max(min, y - high), top = Math.min(max - 1, y + high);
  if (low > top) return [];
  return [...dimension.getBlocks(new BlockVolume({ x: x - far, y: low, z: z - far }, { x: x + far, y: top, z: z + far }), { includeTypes: [CAGE] }, true).getBlockLocationIterator()];
}

// ------------------------------------------------------------------------------------------- Hinhören: Wen ruft das Spiel selbst?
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
/** Käfige, bei denen gerade jemand ist: Schlüssel -> { next: ab diesem Tick darf das Script rufen, game, own: so viele rief seither das Spiel, so viele das Script } */
const near = new Map();
/** Wen dieses Script selbst gerufen hat (daraus lernt es nichts). */
const called = new Set();
/** Wer kann in einem Käfig sitzen? Jedes Tier und jedes Ungeheuer des Spiels, denn ein Ei stellt ihn um; unsere eigenen setzt nur die Kristallmine hinein. */
const caged = entity => entity.typeId === CRAWLER || entity.typeId.startsWith("minecraft:") && entity.hasComponent("minecraft:health");
/** Wer reitet, kam nicht aus dem Käfig: Jede hundertste Spinne bringt ein Skelett auf dem Rücken mit, und danach riefe ihr Käfig sonst Skelette. */
const rides = entity => !!entity.getComponent("minecraft:riding")?.entityRidingOn;
world.afterEvents.entitySpawn.subscribe(guard("Spawner", ({ entity, cause }) => {
  if (cause !== "Spawned" || !entity.isValid || called.delete(entity.id) || !caged(entity) || rides(entity)) return;
  const { dimension, location } = entity;
  // (von selbst erscheint niemand so nah bei einem Spieler)
  if (!dimension.getPlayers({ location, maxDistance: RANGE + 6, closest: 1 }).length) return;
  const cages = cagesIn(dimension, location, SPREAD + 0.5, 2);
  if (cages.length === 1) learn(dimension, cages[0], entity.typeId);
  for (const at of cages) {
    const own = near.get(keyOf(dimension, at));
    if (!own) continue;
    own.next = Math.max(own.next, system.currentTick + QUIET);
    own.game++;
  }
}));

// ------------------------------------------------------------------------------------------- Wer sitzt darin?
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
/** Ist es hier finster (ohne Lampe, und kein Tageslicht)? Dorthin ruft das Spiel gewiss selbst, da braucht niemand hinzuhören. */
function dark(dimension, spot) {
  const light = dimension.getLightLevel(spot);
  return light < 8 && light <= dimension.getSkyLightLevel(spot);
}
/** Ruft einmal um diesen Käfig; gibt zurück, ob er danach ruht (sonst versucht er es gleich wieder, wie in Java). */
function call(dimension, at, own) {
  const { x, y, z } = at, id = tenant(dimension, at);
  const room = MOST - dimension.getEntities({ type: id, location: { x: x - SPREAD, y: y - SPREAD, z: z - SPREAD }, volume: { x: SPREAD * 2 + 1, y: SPREAD * 2 + 1, z: SPREAD * 2 + 1 } }).length;
  if (room <= 0) return true;
  let came = 0, left = 0;
  for (let i = 0; i < COUNT && came < room; i++) {
    const spot = { x: x + 0.5 + (Math.random() - Math.random()) * SPREAD, y: y + randInt(-1, 1), z: z + 0.5 + (Math.random() - Math.random()) * SPREAD };
    if (!roomy(dimension, spot, SIZES[plain(id)] ?? MIDDLING)) continue;
    if (dark(dimension, spot)) {
      left++;
      continue;
    }
    called.add(dimension.spawnEntity(id, spot, { initialRotation: rand(-180, 180) }).id);
    particle(dimension, "poof", { ...spot, y: spot.y + 0.5 }, { count: 6, spread: 0.3, speed: 0.02 });
    came++;
  }
  if (came) for (const name of ["flame", "smoke"]) particle(dimension, name, centre(at), { count: 10, spread: 0.5, speed: 0.01 });
  own.own += came;
  return came + left > 0;
}

/** Nur für Proben: was bei diesem Käfig geschah; als hätte niemand gerufen, seit jemand da ist; als hätte das Script noch nie einen Käfig gesehen. */
export const record = (dimension, at) => near.get(keyOf(dimension, at));
export const awake = () => near.forEach(own => (own.next = 0));
export function forget() {
  for (const key of Object.keys(known.data)) delete known.data[key];
  for (const memory of [doubts, guessed, near]) memory.clear();
}
/** Wo jeder beim letzten Nachsehen war: Wer seither weiter kam als PASSING Blöcke, reitet nur vorbei. Bis jemand riefe (FIRST), ist er längst fort. */
let places = new Map();
const PASSING = 8;
/** Sieht nach, wer an der Reihe ist (jede Sekunde; nach Käfigen gesucht wird nur um die, für die einer rufen darf). */
export function look() {
  if (world.getDifficulty() === Difficulty.Peaceful) return;
  const now = system.currentTick, seen = new Set(), was = places;
  places = new Map();
  for (const player of everyone()) {
    if (!player.isValid || !alive(player) || [GameMode.Creative, GameMode.Spectator].includes(player.getGameMode())) continue;
    const { dimension, location } = player, from = was.get(player.id) ?? location;
    places.set(player.id, location);
    if (Math.hypot(location.x - from.x, location.z - from.z) > PASSING) continue;
    for (const at of cagesIn(dimension, location, RANGE)) {
      const c = centre(at), key = keyOf(dimension, at);
      if (seen.has(key) || Math.hypot(c.x - location.x, c.y - location.y, c.z - location.z) > RANGE) continue;
      seen.add(key);
      const own = near.get(key) ?? { next: now + FIRST, game: 0, own: 0 };
      near.set(key, own);
      own.left = undefined;
      if (now >= own.next && call(dimension, at, own)) own.next = now + randInt(...PAUSE);
    }
  }
  // Wer kurz um die Ecke geht, fängt nicht von vorn an
  for (const [key, own] of near) if (!seen.has(key) && now - (own.left ??= now) > QUIET) near.delete(key);
}
every(20, look, "Spawner bei Licht");
