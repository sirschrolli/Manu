// Das Versteck einer Bande (Java: bounty/Hideout und der Teil „Das Versteck entsteht“ aus Bounties): Kommt jemand auf hundertsechzig Blöcke heran, schlägt die
// Bande ihr Lager auf – Feuer, zwei Sitzstämme, zwei Zelte aus Wolle, eine Kiste mit Beute –, und dort warten der Hauptmann und zwei bis vier Leute.
import { BlockPermutation, world } from "@minecraft/server";
import { look } from "../../core/body.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { every, report } from "../../core/time.js";
import { clearing, ground } from "../../story/ambush.js";
import { Dice } from "../../world/random.js";
import { CAMPED, OVER, WAITING, deliverPosters, gangs, save } from "./gangs.js";

const APPROACH = 160, SIZE = 7, GANG = "kaw:gang";
const block = (id, states) => BlockPermutation.resolve(`minecraft:${id}`, states);

/** Räumt den Platz: was darüber wächst, fort; Löcher aufgefüllt; der Boden festgetreten. */
function level(dimension, center, dice) {
  for (let dx = -SIZE; dx <= SIZE; dx++) for (let dz = -SIZE; dz <= SIZE; dz++) {
    if (dx * dx + dz * dz > (SIZE + 0.6) ** 2) continue;
    const top = ground(dimension, center.x + dx, center.z + dz), at = y => ({ x: center.x + dx, y, z: center.z + dz });
    const skin = top && dimension.getBlock(at(top.y - 1))?.typeId, sandy = /sand$/.test(skin ?? "");
    for (let y = 0; y < 7; y++) {
      const found = dimension.getBlock(at(center.y + y));
      if (found && !found.isAir) found.setType("minecraft:air");
    }
    for (let y = -1; y >= -4; y--) {
      const found = dimension.getBlock(at(center.y + y));
      if (!found || y < -1 && !found.isAir && !found.isLiquid) break;
      found.setType(y < -1 ? (sandy ? skin : "minecraft:dirt") : Math.max(Math.abs(dx), Math.abs(dz)) <= 2 && !sandy && dice.next() < 0.6 ? (dice.next() < 0.5 ? "minecraft:coarse_dirt" : "minecraft:grass_path") : skin ?? "minecraft:grass_block");
    }
  }
}
/** Ein Zelt aus Wolle, drei Blöcke lang, First längs oder quer; innen Stroh und eine Decke. */
function tent(set, x, z, along, cloth, blanket) {
  const wool = block(`${cloth}_wool`), put = (i, side, y) => set(x + (along ? i : side), y, z + (along ? side : i), wool);
  for (let i = -1; i <= 1; i++) {
    put(i, 0, 2);
    for (const side of [-1, 1]) {
      put(i, side, 1);
      put(i, side * 2, 0);
    }
  }
  set(x + (along ? 1 : 0), 0, z + (along ? 0 : 1), block("hay_block"));
  set(x, 0, z, block(`${blanket}_carpet`));
}
/** Baut das Lager, so nah wie möglich an der gemeinten Stelle; gibt die Mitte zurück – oder nichts, wenn dort noch nicht alles geladen ist. */
export function build(dimension, camp, seed) {
  const center = clearing(dimension, camp.x, camp.z, SIZE - 1, 60), { min, max } = dimension.heightRange;
  if (!center || center.y + 8 > max || center.y - 5 < min) return undefined;
  const dice = new Dice(0x1a6e, seed), set = (dx, dy, dz, permutation) => dimension.setBlockPermutation({ x: center.x + dx, y: center.y + dy, z: center.z + dz }, permutation);
  level(dimension, center, dice);
  set(0, 0, 0, block("campfire", { "minecraft:cardinal_direction": "north", extinguished: false }));
  set(-2, 0, 0, block("stripped_spruce_log", { pillar_axis: "z" }));
  set(0, 0, 2, block("stripped_spruce_log", { pillar_axis: "x" }));
  tent(set, -1, -4, true, "brown", "red");
  tent(set, 4, 1, false, "light_gray", "green");
  set(-3, 0, 2, block("chest", { "minecraft:cardinal_direction": "east" }));
  set(-3, 0, 3, block("barrel", { facing_direction: 1 }));
  set(1, 0, 4, block("spruce_fence"));
  set(1, 1, 4, block("lantern", { hanging: false }));
  dimension.runCommand(`loot insert ${center.x - 3} ${center.y} ${center.z + 2} loot "chests/site/bounty_hideout"`);
  return center;
}

/** Setzt einen Mann der Bande an seinen Platz im Lager. */
export function member(dimension, gang, kind, at) {
  const entity = dimension.spawnEntity(`kingdomsatwar:${kind}`, at, { initialRotation: Math.random() * 360, initialPersistence: true });
  entity.setDynamicProperty(GANG, gang.id);
  entity.triggerEvent("kaw:gang");
  return entity;
}
export const gangIdOf = entity => entity.getDynamicProperty(GANG);
export function captain(dimension, gang, at) {
  const entity = member(dimension, gang, "bandit_captain", { x: at.x + 1.5, y: at.y, z: at.z + 0.5 });
  look(entity, gang.face % 3);
  entity.nameTag = NAMES(gang);
  gang.captain = entity.id;
  save();
  return entity;
}
/** Namensschilder kann das Spiel nicht übersetzen: der Vorname und sein Beiname auf Deutsch. */
const EPITHETS = ["der Rote", "der Schwarze", "der Krumme", "der Einäugige", "der Narbige", "der Hinkende", "der Graue", "der Zahnlose", "der Blutige", "der Stumme", "der Lange", "der Fuchs", "der Wolf", "Eisenfaust"];
const NAMES = gang => `§c${gang.first} ${EPITHETS[gang.epithet % 14]}`;
const SPOTS = [[-1, -1.4], [1.6, -1.4], [-1.4, 3], [2, 3]];
export function settleCamp(dimension, gang) {
  const center = build(dimension, gang, gang.id);
  if (!center) return undefined;
  Object.assign(gang, { x: center.x, y: center.y, z: center.z, s: CAMPED });
  const dice = new Dice(0x6a6a, gang.id), chief = captain(dimension, gang, center), n = 2 + dice.int(3);
  for (let i = 0; i < n; i++) member(dimension, gang, i % 2 ? "bandit_archer" : "bandit", { x: center.x + SPOTS[i][0] + 0.5, y: center.y, z: center.z + SPOTS[i][1] + 0.5 });
  sound(dimension, "fire.fire", center, { volume: 0.6 });
  save();
  return chief;
}

const missing = new Map();
every(40, () => {
  deliverPosters(everyone());
  const list = gangs().filter(gang => gang.s <= CAMPED);
  if (!list.length) return;
  const seekers = everyone().filter(p => p.dimension.id === OVER && p.getGameMode() !== "Spectator").map(p => p.location);
  if (!seekers.length) return;
  const dimension = world.getDimension(OVER);
  for (const gang of list) {
    const far = Math.min(...seekers.map(p => Math.hypot(p.x - gang.x, p.z - gang.z)));
    try {
      if (gang.s === WAITING) {
        // erst, wenn das Land ringsum geladen ist: Dort sucht die Bande ihren Platz
        if (far < APPROACH && [[0, 0], [20, 20], [-20, 20], [20, -20], [-20, -20]].every(([x, z]) => dimension.isChunkLoaded({ x: gang.x + x, y: 64, z: gang.z + z }))) settleCamp(dimension, gang);
        continue;
      }
      // Ist der Hauptmann fort, ohne dass ihn jemand besiegt hat (friedlich, Befehl), führt bald ein neuer die Bande
      if (far > 48 || !dimension.isChunkLoaded(gang) || gang.captain && world.getEntity(gang.captain)?.isValid && alive(world.getEntity(gang.captain))) {
        missing.delete(gang.id);
        continue;
      }
      const n = (missing.get(gang.id) ?? 0) + 1;
      missing.set(gang.id, n);
      if (n >= 4 && world.getDifficulty() !== "Peaceful") {
        missing.delete(gang.id);
        captain(dimension, gang, gang);
      }
    } catch (error) {
      if (!/nloaded/.test(String(error))) report("Lager der Bande", error);
    }
  }
}, "Banden");
