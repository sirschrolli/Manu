// Erze der eigenen Welten: Je Chunk gibt es so viel zu holen wie in Java (placed_feature/<welt>/ore_*, jede zweite Ader entfällt: HardWorld.ORE_KEEP) – das
// Land ist hier nur wenige Schichten dick, darum liegen sie darin dichter. Sie liegen schon im Boden, wenn er gesetzt wird (settle.js).
import { world } from "@minecraft/server";
import { Dice } from "../world/random.js";
import { Slate } from "../world/slate.js";
import { block, NONE, SIDE } from "./piece.js";

const own = name => `kingdomsatwar:${name}`;
/**
 * [Erz, in welchem Fels (ohne Angabe: in jedem), Adern, Schritte je Ader, Blöcke je Chunk in Java]. Adern: im festen Land je Chunk, in den schwebenden Welten je
 * Chunk und zehn Schichten Fels. Die letzte Zahl ist aus den Dichtefunktionen und dem Verteilen der Adern in Java gerechnet; danach sind die Adern gestimmt.
 */
export const VEINS = {
  fae: [["moonstone_ore", "faestone", 3.55, 4, 12.2], ["rose_quartz_ore", "faestone", 2.7, 2, 5.3]],
  shadow: [["moonsilver_ore", "shadow_stone", 2.55, 9, 15.5], ["dusk_quartz_ore", "shadow_stone", 2.45, 5, 9.3], ["nightsteel_ore", "shadow_stone", 1.92, 6, 8.3],
    ["deep_nightsteel_ore", "deep_shadow_stone", 1.92, 6, 8.7], ["deep_moonsilver_ore", "deep_shadow_stone", 0.6, 9, 3.6], ["deep_dusk_quartz_ore", "deep_shadow_stone", 0.9, 5, 3.5],
    ["soul_crystal_ore", "deep_shadow_stone", 1.6, 4, 5.2], ["abyssite_ore", "deep_shadow_stone", 0.4, 1, 0.4]],
  void: [["sky_iron_ore", "void_stone", 0.78, 5, 0.45]],
  abyss: [["chaos_iron_ore", undefined, 4.6, 5, 4.5]],
  urmeer: [["aquamarine_ore", "tide_stone", 4.1, 5, 14.8], ["sea_silver_ore", "tide_stone", 2.66, 4, 8]],
};
/** Mehr Adern einer Art gibt es in keinem Chunk. */
const MOST = 12;

/** Von wo bis wo liegt dieser Fels in einer Säule? [unten, oben] oder nichts */
function band(realm, { top, low, skin }, i, rock) {
  if (top[i] === NONE) return undefined;
  const s = realm.skins[skin[i]], soil = top[i] - (s.depth ?? 3), foot = low[i] + (s.floor ? 1 : 0), deep = s.deep ? Math.min(soil, Math.max(foot, low[i] + s.deep[0], s.deep[2])) : foot;
  const [from, to] = s.deep && rock === s.deep[1] ? [foot, deep - 1] : rock === undefined || rock === s.rock ? [deep, soil - 1] : [1, 0];
  return from <= to ? [from, to] : undefined;
}

/** Alle Erze einer Scholle, je Chunk eine Liste [x, y, z, Block, …] in Koordinaten der Welt. */
export function* veins(realm, piece) {
  const dice = new Dice(0x0e5, piece.X >> 6, piece.Z >> 6, realm.name.length), found = Array.from({ length: 16 }, () => []);
  // (auf den Eilanden hoch über dem festen Land liegen auch in Java keine)
  const layers = piece.floating ? piece.layers : piece.layers.slice(0, 1);
  for (const [name, host, each, size] of VEINS[realm.name]) {
    const ore = block(own(name)), rock = host && own(host);
    for (const layer of layers) {
      for (let chunk = 0; chunk < 16; chunk++) {
        const cx = (chunk >> 2) * 16, cz = (chunk & 3) * 16, sample = piece.floating && band(realm, layer, (cx + 8) * SIDE + cz + 8, rock);
        const count = Math.min(MOST, Math.floor((piece.floating ? (each * (sample ? sample[1] - sample[0] + 1 : 4)) / 10 : each) + dice.next()));
        for (let k = 0; k < count; k++) {
          let x = cx + dice.int(16), z = cz + dice.int(16);
          const here = band(realm, layer, x * SIDE + z, rock);
          if (!here) continue;
          let y = dice.range(here[0], here[1]);
          // eine Ader kriecht von Block zu Block; was nicht im passenden Fels liegt, entfällt
          for (let n = 0; n < size; n++) {
            const now = x >= 0 && z >= 0 && x < SIDE && z < SIDE ? band(realm, layer, x * SIDE + z, rock) : undefined;
            if (now && y >= now[0] && y <= now[1]) found[(x >> 4) * 4 + (z >> 4)].push(piece.X + x, y, piece.Z + z, ore);
            const way = dice.int(6), step = way & 1 ? 1 : -1;
            if (way < 2) x += step;
            else if (way < 4) y += step;
            else z += step;
          }
        }
        if (chunk % 4 === 3) yield;
      }
    }
  }
  return found;
}
/** Schreibt die Erze eines Chunks auf die Tafel. */
export function sprinkle(slate, list) {
  for (let k = 0; k < list.length; k += 4) slate.run(list[k], list[k + 2], list[k + 1], list[k + 1], list[k + 3]);
}
/** Für Land aus einer älteren Fassung, in dessen Boden noch keine liegen. */
export function* ores(realm, piece) {
  const slate = new Slate(world.getDimension(realm.id));
  for (const list of yield* veins(realm, piece)) sprinkle(slate, list);
  yield* slate.carve();
}
