// Wo Mimiken lauern (Java: MimicLairs, seit 1.1.4): nur in Bauwerken, genau dort, wo ohnehin eine volle Truhe steht – jede achte, nach ihrem Ort, für jede Welt fest. Kommt jemand in die Nähe,
// tritt an ihre Stelle eine, die genauso dasteht und ihre Beute im Bauch trägt; nie vor jemandes Augen oder neben ihm, und nie zwei nah beieinander. In Dörfern, Burgen und den Horten der
// Bosse ist jede Truhe echt (deren Truhen stehen gar nicht erst im Verzeichnis: tools/kaw/structures.py). In den Dungeons entscheidet dungeon/curses/chests.js.
//
// Jedes Bauwerk merkt sich in `entry.m`, was noch offen ist: [[x, y, z, Tabelle] …] sind die Truhen, die es treffen soll, 0 heißt fertig. Ob eine Truhe noch voll ist, sieht ihr niemand an
// (das Spiel füllt sie erst beim Öffnen). Darum bleibt alles, wie es ist, wo schon jemand war, bevor es das hier gab, und wer eine der gemerkten Truhen öffnet, bevor es so weit war, hat sie.
import { Difficulty, world } from "@minecraft/server";
import { firm } from "../../blocks/ground.js";
import { lie } from "../../companions/beasts/mimic.js";
import { everyone, everyoneIn } from "../../core/everyone.js";
import { ownerId } from "../../core/owner.js";
import { clear } from "../../core/ray.js";
import { every, guard } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { untouched } from "../../craft/treasure.js";
import { CELL, cellPlaces, worldOf } from "../../world/places.js";
import { mix } from "../../world/random.js";

const MIMIC = "kingdomsatwar:mimic", CHEST = "minecraft:chest";
/** Jede so vielte volle Truhe eines Bauwerks ist keine. */
export const ODDS = 8;
/** So weit (Blöcke) rund um einen Spieler wird nachgesehen; so nahe darf dabei niemand an der Truhe sein; in diesem Umkreis darf keine zweite wilde Mimik sein. */
const REACH = 56, NEAR = 8, CROWD = 24;
const YAW = { south: 0, west: 90, north: 180, east: -90 };

/** Ist die Truhe an dieser Stelle eine Mimik? */
export const chosen = ({ x, y, z }) => mix(0x4d494d49, x, y, z) % ODDS === 0;

/** Hat er die Truhe vor Augen, und nichts steht dazwischen? (Der Strahl endet kurz vor ihr, sonst träfe er sie selbst.) */
function watched(player, { x, y, z }) {
  const eye = player.getHeadLocation(), view = player.getViewDirection(), to = { x: x + 0.5 - eye.x, y: y + 0.5 - eye.y, z: z + 0.5 - eye.z }, far = Math.hypot(to.x, to.y, to.z);
  if ((to.x * view.x + to.y * view.y + to.z * view.z) / far < 0.35) return false;
  const share = Math.max(0, 1 - 0.95 / far);
  return clear(player.dimension, eye, { x: eye.x + to.x * share, y: eye.y + to.y * share, z: eye.z + to.z * share });
}
/** Bekäme es jemand mit, wenn aus der Truhe dort eben eine andere wird? */
const noticed = (dimension, at) => everyoneIn(dimension.id).some(player => {
  const far = dist(player.location, at);
  return far < 64 && player.getGameMode() !== "Spectator" && (far < NEAR || watched(player, at));
});
const crowded = (dimension, at, crowd) => dimension.getEntities({ type: MIMIC, location: at, maxDistance: crowd }).some(e => ownerId(e) === undefined);

/**
 * Die Truhe bei `at` wird zur lauernden Mimik (die gibt es zurück). `undefined`: noch nicht (nicht geladen, jemand sieht hin oder steht daneben, eine andere ist zu nah); `false`: nie – sie
 * steht nicht mehr da, es liegt schon etwas darin, oder sie ginge gar nicht auf. `loot`: ihre Beutetabelle („chests/site/crypt“).
 */
export function lurk(dimension, at, loot, crowd = CROWD) {
  const block = dimension.getBlock(at);
  if (!block) return undefined;
  const above = block.above(), below = block.below();
  if (block.typeId !== CHEST || !untouched(block) || above && firm(above, "Down") && firm(above, "Up") || below && !firm(below, "Up")) return false;
  if (noticed(dimension, at) || crowded(dimension, at, crowd)) return undefined;
  const yaw = YAW[block.permutation.getState("minecraft:cardinal_direction")] ?? 0, { x, y, z } = block.location;
  // (`setType` schüttete ihre Beute vor aller Augen auf den Boden, selbst wenn man sie vorher leert: Das Spiel zieht sie erst beim Abräumen. Der Befehl räumt sie still fort)
  if (!dimension.runCommand(`setblock ${x} ${y} ${z} air replace`).successCount) return undefined;
  return lie(dimension, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, yaw, loot);
}

/** Die Bauwerke rund um einen Ort, deren Truhen noch nicht alle entschieden sind. */
function* undecided(dimension, { x, z }) {
  const name = worldOf(dimension), cell = v => Math.floor(v / CELL);
  if (!name) return;
  for (let cx = cell(x - 128); cx <= cell(x + 128); cx++) {
    for (let cz = cell(z - 128); cz <= cell(z + 128); cz++) {
      for (const place of cellPlaces(name, cx, cz)) {
        if (place.entry.m === 0 || !place.standing) continue;
        const b = place.box;
        if (Math.max(b.x0 - x, x - b.x1, b.z0 - z, z - b.z1) < REACH) yield place;
      }
    }
  }
}

/** Sieht die Truhen der Bauwerke rund um einen Spieler durch: Aus denen, die es treffen soll, werden Mimiken. */
export function search({ dimension, location }) {
  for (const place of undecided(dimension, location)) {
    const { entry } = place, raw = entry.f;
    const listed = entry.m ?? (entry.w?.length ? [] : place.chests().filter(chosen).map(({ x, y, z, loot }) => [x, y, z, loot]));
    // (`entry.f`: In diesen Chunks steht vom Bauwerk vielleicht noch nicht alles, anchors.js)
    const waits = ([x, , z]) => raw && (raw === 1 || raw.includes(`${x >> 4},${z >> 4}`)) || Math.max(Math.abs(x - location.x), Math.abs(z - location.z)) > REACH;
    const left = listed.filter(chest => waits(chest) || lurk(dimension, { x: chest[0], y: chest[1], z: chest[2] }, chest[3]) === undefined);
    if (entry.m && left.length === entry.m.length) continue;
    entry.m = left.length ? left : 0;
    place.save();
  }
}
every(40, () => {
  if (!world.gameRules.doMobSpawning || world.getDifficulty() === Difficulty.Peaceful) return;
  for (const player of everyone()) if (player.isValid && ["Survival", "Adventure"].includes(player.getGameMode())) search(player);
}, "Mimiken");

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Truhe statt Mimik", ({ block, cancel }) => {
  if (cancel || block.typeId !== CHEST) return;
  const { x, y, z } = block.location;
  for (const place of undecided(block.dimension, block.location)) {
    const left = place.entry.m?.filter(([a, b, c]) => a !== x || b !== y || c !== z);
    if (!left || left.length === place.entry.m.length) continue;
    place.entry.m = left.length ? left : 0;
    place.save();
  }
}));
