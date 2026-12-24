// Erze der eigenen Welten: so dicht wie in Java, nur dass das Land hier wenige Schichten dick ist. [Erz, in welchem Fels, Adern je Chunk und zehn
// Schichten dieses Felsens, Blöcke je Ader] – umgerechnet aus placed_feature/<welt>/ore_* für die Höhen, in denen das Land hier liegt.
// Sie liegen schon im Boden, wenn er gesetzt wird (settle.js).
import { world } from "@minecraft/server";
import { Dice } from "../world/random.js";
import { Slate } from "../world/slate.js";
import { block, NONE, SIDE } from "./piece.js";

const own = name => `kingdomsatwar:${name}`;
const VEINS = {
  fae: [["moonstone_ore", "faestone", 1, 4], ["rose_quartz_ore", "faestone", 1, 4]],
  shadow: [["moonsilver_ore", "shadow_stone", 2, 7], ["dusk_quartz_ore", "shadow_stone", 1.2, 5], ["nightsteel_ore", "shadow_stone", 0.5, 5], ["deep_nightsteel_ore", "deep_shadow_stone", 2, 5],
    ["deep_moonsilver_ore", "deep_shadow_stone", 0.8, 6], ["deep_dusk_quartz_ore", "deep_shadow_stone", 0.8, 5], ["soul_crystal_ore", "deep_shadow_stone", 0.7, 4],
    ["abyssite_ore", "deep_shadow_stone", 0.6, 3]],
  void: [["sky_iron_ore", "void_stone", 1.2, 5]],
  abyss: [["chaos_iron_ore", "chaos_stone", 3.5, 5]],
  urmeer: [["aquamarine_ore", "tide_stone", 1.3, 5], ["sea_silver_ore", "tide_stone", 0.6, 4]],
};
/** Mehr Adern einer Art gibt es in keinem Chunk, auch nicht in den höchsten Bergen. */
const MOST = 8;

/** Von wo bis wo liegt dieser Fels in einer Säule? [unten, oben] oder nichts */
function band(realm, { top, low, skin }, i, rock) {
  if (top[i] === NONE) return undefined;
  const s = realm.skins[skin[i]], soil = top[i] - (s.depth ?? 3), foot = low[i] + (s.floor ? 1 : 0), deep = s.deep ? Math.min(soil, Math.max(low[i] + s.deep[0], s.deep[2])) : foot;
  const [from, to] = s.deep && rock === s.deep[1] ? [foot, deep - 1] : rock === s.rock ? [deep, soil - 1] : [1, 0];
  return from <= to ? [from, to] : undefined;
}

/** Alle Erze einer Scholle, je Chunk eine Liste [x, y, z, Block, …] in Koordinaten der Welt. */
export function* veins(realm, piece) {
  const dice = new Dice(0x0e5, piece.X >> 6, piece.Z >> 6, realm.name.length), found = Array.from({ length: 16 }, () => []);
  for (const [name, host, each, size] of VEINS[realm.name]) {
    const ore = block(own(name)), rock = own(host);
    for (const layer of piece.layers) {
      for (let chunk = 0; chunk < 16; chunk++) {
        const cx = (chunk >> 2) * 16, cz = (chunk & 3) * 16, sample = band(realm, layer, (cx + 8) * SIDE + cz + 8, rock);
        const count = Math.min(MOST, Math.floor((each * (sample ? sample[1] - sample[0] + 1 : 4)) / 10 + dice.next()));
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
