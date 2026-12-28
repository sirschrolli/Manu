// Das Versteck einer Bande (Java: bounty/Hideout und der Teil „Das Versteck entsteht“ aus Bounties): Kommt jemand auf hundertsechzig Blöcke heran, schlägt die
// Bande ihr Lager auf – Feuer, zwei Sitzstämme, zwei Zelte aus Wolle, eine Kiste mit Beute –, und dort warten der Hauptmann und zwei bis vier Leute.
import { BlockPermutation, system, world } from "@minecraft/server";
import { look } from "../../core/body.js";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { every, report } from "../../core/time.js";
import { clearing, fell, ground } from "../../story/ambush.js";
import { isFirm } from "../../world/ground.js";
import { Dice } from "../../world/random.js";
import { CAMPED, OVER, WAITING, gangs, save } from "./gangs.js";

const APPROACH = 160, SIZE = 4, GANG = "kaw:gang";
const block = (id, states) => BlockPermutation.resolve(`minecraft:${id}`, states);

/** Räumt den Platz: was darüber wächst, fort; Löcher aufgefüllt; der Boden festgetreten. */
function level(dimension, center, dice) {
  fell(dimension, center, SIZE);
  for (let dx = -SIZE; dx <= SIZE; dx++) for (let dz = -SIZE; dz <= SIZE; dz++) {
    const top = ground(dimension, center.x + dx, center.z + dz), at = y => ({ x: center.x + dx, y, z: center.z + dz });
    const skin = top && dimension.getBlock(at(top.y - 1))?.typeId, sandy = /sand$/.test(skin ?? "");
    for (let y = 0; y < 7; y++) {
      const found = dimension.getBlock(at(center.y + y));
      if (found && !found.isAir) found.setType("minecraft:air");
    }
    for (let y = -1; y >= -4 && center.y + y >= dimension.heightRange.min; y--) {
      const found = dimension.getBlock(at(center.y + y));
      if (!found || y < -1 && isFirm(found)) break;
      found.setType(y < -1 ? (sandy ? skin : "minecraft:dirt") : Math.max(Math.abs(dx), Math.abs(dz)) <= 2 && !sandy && dice.next() < 0.625 ? (dice.next() < 0.6 ? "minecraft:coarse_dirt" : "minecraft:grass_path") : skin ?? "minecraft:grass_block");
    }
  }
}
/** Ein niedriges Zelt, drei Blöcke lang: zwei Dachreihen aus Wolltreppen, oben der First aus Stufen; innen eine Schlafdecke. `along`: der First läuft von West nach Ost, sonst von Nord nach Süd. */
function tent(set, x, z, along, cloth, blanket) {
  const put = (i, side, y, permutation) => set(x + (along ? i : side), y, z + (along ? side : i), permutation);
  for (let i = -1; i <= 1; i++) {
    for (const side of [-1, 1]) put(i, side, 0, block(`${cloth}_wool_stairs`, { weirdo_direction: (along ? 2 : 0) + (side > 0 ? 1 : 0), upside_down_bit: false }));      // (0 Osten, 1 Westen, 2 Süden, 3 Norden)
    put(i, 0, 1, block(`${cloth}_wool_slab`, { "minecraft:vertical_half": "bottom" }));
  }
  set(x, 0, z, block(`${blanket}_carpet`));
}
/** Baut das Lager, so nah wie möglich an der gemeinten Stelle; gibt die Mitte zurück – oder nichts, wenn dort noch nicht alles geladen ist. */
export function build(dimension, camp, seed) {
  const center = clearing(dimension, camp.x, camp.z, SIZE, 60, true), { min, max } = dimension.heightRange;
  if (!center || center.y + 8 > max || center.y - 5 < min) return undefined;
  const dice = new Dice(0x1a6e, seed), set = (dx, dy, dz, permutation) => dimension.setBlockPermutation({ x: center.x + dx, y: center.y + dy, z: center.z + dz }, permutation);
  level(dimension, center, dice);
  set(0, 0, 0, block("campfire", { "minecraft:cardinal_direction": "north", extinguished: false }));
  set(-2, 0, 0, block("stripped_spruce_log", { pillar_axis: "z" }));
  set(0, 0, 2, block("stripped_spruce_log", { pillar_axis: "x" }));
  tent(set, -2, -3, true, "brown", "red");
  tent(set, 3, -1, false, "light_gray", "green");
  set(-3, 0, 2, block("chest", { "minecraft:cardinal_direction": "east" }));
  set(-3, 0, 3, block("barrel", { facing_direction: 1 }));
  set(3, 0, 3, block("spruce_fence"));
  set(3, 1, 3, block("lantern", { hanging: false }));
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
  const entity = member(dimension, gang, "bandit_captain", { x: at.x + CHIEF[0], y: at.y, z: at.z + CHIEF[1] });
  look(entity, gang.face % 3);
  entity.nameTag = nameTagOf(gang);
  gang.captain = entity.id;
  save();
  return entity;
}
/** Namensschilder kann das Spiel nicht übersetzen: der Vorname und sein Beiname auf Deutsch. */
const EPITHETS = ["der Rote", "der Schwarze", "der Krumme", "der Einäugige", "der Narbige", "der Hinkende", "der Graue", "der Zahnlose", "der Blutige", "der Stumme", "der Lange", "der Fuchs", "der Wolf", "Eisenfaust"];
export const nameTagOf = gang => `§c${gang.first} ${EPITHETS[gang.epithet % 14]}`;
/** Wo der Hauptmann steht und wo seine Leute, von der Mitte des Lagers aus: am Feuer, neben den Zelten. */
export const CHIEF = [1.5, 1.5], SPOTS = [[-1, -1], [2, 1], [-1, 2], [1, 3]];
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
/** Bande -> wo ihr Hauptmann zuletzt gesehen wurde */
const stood = new Map();
/** Bande -> wann sie wieder nach einem Platz sucht (nur Wasser oder Gebautes ringsum: Das ändert sich nicht jeden Augenblick) */
const seekAgain = new Map();
every(40, () => {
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
        if (far < APPROACH && [[0, 0], [20, 20], [-20, 20], [20, -20], [-20, -20]].every(([x, z]) => dimension.isChunkLoaded({ x: gang.x + x, y: 64, z: gang.z + z })) && system.currentTick >= (seekAgain.get(gang.id) ?? 0)) {
          if (settleCamp(dimension, gang)) seekAgain.delete(gang.id);
          else {
            // (nur Wasser oder Gebautes ringsum: Sie zieht ein Stück weiter, dem Verfolger entgegen – woher er kommt, ist meistens Land)
            const hunter = seekers.reduce((a, b) => (Math.hypot(b.x - gang.x, b.z - gang.z) < Math.hypot(a.x - gang.x, a.z - gang.z) ? b : a));
            const a = far > 50 ? Math.atan2(hunter.z - gang.z, hunter.x - gang.x) + (Math.random() - 0.5) * 0.8 : Math.random() * Math.PI * 2;
            seekAgain.set(gang.id, system.currentTick + 100);
            Object.assign(gang, { x: Math.round(gang.x + Math.cos(a) * 56), z: Math.round(gang.z + Math.sin(a) * 56) });
            save();
          }
        }
        continue;
      }
      // Ist der Hauptmann fort, ohne dass ihn jemand besiegt hat (friedlich, Befehl), führt bald ein neuer die Bande
      // (Stand er zuletzt, wo jetzt nichts geladen ist, ist er nicht fort, sondern nur nicht zu sehen: Sonst käme ein zweiter)
      const chief = gang.captain && world.getEntity(gang.captain), here = chief?.isValid && alive(chief);
      if (here) stood.set(gang.id, chief.location);
      const last = stood.get(gang.id);
      if (far > 48 || !dimension.isChunkLoaded(gang) || here || last && !dimension.isChunkLoaded(last)) {
        missing.delete(gang.id);
        continue;
      }
      const n = (missing.get(gang.id) ?? 0) + 1;
      missing.set(gang.id, n);
      if (n >= (last ? 4 : 30) && world.getDifficulty() !== "Peaceful") {      // (nach einem Neustart weiß niemand, wo er stand: dann eine Minute warten)
        missing.delete(gang.id);
        captain(dimension, gang, gang);
      }
    } catch (error) {
      if (!/nloaded/.test(String(error))) report("Lager der Bande", error);
    }
  }
}, "Banden");
