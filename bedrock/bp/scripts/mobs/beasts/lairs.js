// Wo Mimiken lauern (Java: MimicLairs, seit 1.1.4): nur in Bauwerken, genau dort, wo ohnehin eine volle Truhe steht – jede vierte (seit Java 1.1.6; vorher jede achte), nach ihrem Ort, für
// jede Welt fest. Kommt jemand in die Nähe, tritt an ihre Stelle eine, die genauso dasteht und ihre Beute im Bauch trägt; nie vor jemandes Augen oder neben ihm, und nie zwei nah
// beieinander. In Dörfern, Burgen, den Horten der Bosse und in allem, was selbst eine Höhle ist, ist jede Truhe echt (deren Truhen stehen gar nicht erst im Verzeichnis:
// tools/kaw/structures.py). In den Dungeons entscheidet dungeon/curses/chests.js.
//
// Jedes Bauwerk merkt sich in `entry.m`, was noch offen ist: [[x, y, z, Tabelle] …] sind die Truhen, die es treffen soll, 0 heißt fertig. Ob eine Truhe noch voll ist, sieht ihr niemand an
// (das Spiel füllt sie erst beim Öffnen). Darum bleibt alles, wie es ist, wo schon jemand war, bevor es das hier gab, und wer eine der gemerkten Truhen öffnet, bevor es so weit war, hat sie.
import { Difficulty, world } from "@minecraft/server";
import { firm } from "../../blocks/ground.js";
import { lie } from "../../companions/beasts/mimic.js";
import { everyone } from "../../core/everyone.js";
import { ownerId } from "../../core/owner.js";
import { every, guard } from "../../core/time.js";
import { untouched } from "../../craft/treasure.js";
import { CELL, cellPlaces, worldOf } from "../../world/places.js";
import { mix } from "../../world/random.js";
import { noticed } from "./unseen.js";

const MIMIC = "kingdomsatwar:mimic", CHEST = "minecraft:chest";
/** Jede so vielte volle Truhe eines Bauwerks ist keine (bis Java 1.1.5 jede achte; die es damals traf, trifft es weiter). */
export const ODDS = 4;
/** So weit (Blöcke) rund um einen Spieler wird nachgesehen; in diesem Umkreis darf keine zweite wilde Mimik sein (bis Java 1.1.5: 24). */
const REACH = 56, CROWD = 16;
const YAW = { south: 0, west: 90, north: 180, east: -90 };

/** Ist die Truhe an dieser Stelle eine Mimik? */
export const chosen = ({ x, y, z }) => mix(0x4d494d49, x, y, z) % ODDS === 0;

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

/** Was von selbst im Fels steckt oder in Höhlen wächst; und wodurch man hindurchgeht (zählt nicht mit). */
const GROWN = /^minecraft:((cobbled_)?deepslate|stone|granite|diorite|andesite|tuff|calcite|smooth_basalt|basalt|blackstone|netherrack|end_stone|dirt|coarse_dirt|grass_block|podzol|mycelium|dirt_with_roots|mud|muddy_mangrove_roots|moss_block|pale_moss_block|clay|gravel|sand|red_sand|suspicious_\w+|sculk|magma|amethyst_block|budding_amethyst|dripstone_block)$|_ore$/;
const THIN = /air$|water$|lava$|torch|rail$|(short|tall|sea)_?grass|fern|flower|sapling|mushroom$|web$|vine|lichen|button|lever|sign$|pressure_plate|fire$|wire|string|carpet|snow_layer|dripleaf|sprouts|roots$|fungus|kelp|petals|litter/;
/**
 * Steht die Truhe im Dunkeln auf gewachsenem Boden, und ist auch ringsum fast alles gewachsen (seit Java 1.1.7)? Dann sieht es dort aus wie in einer Höhle, selbst wenn die Stelle zu einem
 * Bauwerk gehört – so in den kleinen Erzkammern neben der Zwergenhalle.
 */
export function rock(dimension, { x, y, z }) {
  if (dimension.getSkyLightLevel({ x, y, z }) > 0 || !GROWN.test(dimension.getBlock({ x, y: y - 1, z })?.typeId ?? "")) return false;
  let solid = 0, grown = 0;
  for (let dx = -3; dx <= 3; dx++) {
    for (let dz = -3; dz <= 3; dz++) {
      for (let dy = -1; dy <= 3; dy++) {
        const id = dx || dy || dz ? dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz })?.typeId : undefined;
        if (!id || THIN.test(id)) continue;
        solid++;
        if (GROWN.test(id)) grown++;
      }
    }
  }
  return grown * 100 >= solid * 85;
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
    const { entry } = place, raw = entry.f, chests = place.chests();
    // (nennt das Verzeichnis keine mehr, etwa in einer Grotte seit Java 1.1.6, dann gilt auch das Gemerkte nicht mehr)
    const listed = !chests.length ? [] : entry.m ?? (entry.w?.length ? [] : chests.filter(chosen).map(({ x, y, z, loot }) => [x, y, z, loot]));
    // (`entry.f`: In diesen Chunks steht vom Bauwerk vielleicht noch nicht alles, anchors.js)
    const waits = ([x, , z]) => raw && (raw === 1 || raw.includes(`${x >> 4},${z >> 4}`)) || Math.max(Math.abs(x - location.x), Math.abs(z - location.z)) > REACH;
    const bait = ([x, y, z, loot]) => (dimension.getBlock({ x, y, z }) && rock(dimension, { x, y, z }) ? false : lurk(dimension, { x, y, z }, loot));
    const left = listed.filter(chest => waits(chest) || bait(chest) === undefined);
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
