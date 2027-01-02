// Gras und Laub in der Farbe ihrer Gegend: In Java färbt sie das Biom (ShadowClient, FaeClient), und eine eigene Welt hat in Bedrock nur eines. Darum trägt der
// Block seine Gegend selbst, als Zustand „kaw:land“ (tools/kaw/blockstates.py: TINTED; 0 = wie außerhalb dieser Welt). Boden und Pflanzen einer Scholle kommen gleich
// richtig (shadow.js, fae.js, data/flora.js); hier bekommt sie, was danach entsteht: Bauwerke, gewachsene Bäume und was ein Spieler setzt.
//
//   yield* tint(realm, dimension, { x0, y0, z0, x1, y1, z1 })          färbt in diesem Kasten alles, was noch keine Gegend hat
//   ask("tinted", { dimension, at, permutation }) ?? permutation       derselbe Block in der Farbe dieser Stelle
import { BlockPermutation, BlockVolume, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { guard } from "../core/time.js";
import { realmOf } from "./realms.js";

const LAND = "kaw:land", own = name => `kingdomsatwar:${name}`;
/** Welt -> [Block, seine übrigen Zustände] */
const KINDS = {
  shadow: [[own("shadow_grass"), {}], [own("shadow_sprouts"), {}], [own("shadow_leaves"), { "kaw:persistent": false }], [own("shadow_leaves"), { "kaw:persistent": true }]],
  fae: [[own("fae_grass"), {}], [own("fae_sprouts"), {}]],
};
/** Die Nummer der Gegend an dieser Stelle (von 1 an); 0, wo es keine gibt */
const numberAt = (realm, { x, y, z }) => realm.lands.indexOf(ask("land", { dimension: realm.id, x, y, z })) + 1;

export function* tint(realm, dimension, { x0, y0, z0, x1, y1, z1 }) {
  const kinds = KINDS[realm.name] ?? [], { min, max } = dimension.heightRange;
  for (let x = x0; kinds.length && x <= x1; x += 16) {
    for (let z = z0; z <= z1; z += 16) {
      for (let y = Math.max(y0, min); y <= Math.min(y1, max - 1); y += 16) {
        const to = { x: Math.min(x1, x + 15), y: Math.min(y1, y + 15, max - 1), z: Math.min(z1, z + 15) };
        const land = numberAt(realm, { x: (x + to.x) >> 1, y, z: (z + to.z) >> 1 });
        if (!land) continue;
        for (const [id, states] of kinds) {
          const plain = BlockPermutation.resolve(id, { ...states, [LAND]: 0 });
          dimension.fillBlocks(new BlockVolume({ x, y, z }, to), plain.withState(LAND, land), { blockFilter: { includePermutations: [plain] }, ignoreChunkBoundErrors: true });
        }
        yield;
      }
    }
  }
  return true;
}

answer("tinted", ({ dimension, at, permutation }) => {
  const realm = realmOf(dimension);
  if (!KINDS[realm?.name]?.some(([id]) => id === permutation.type.id)) return undefined;
  const land = numberAt(realm, at);
  return land ? permutation.withState(LAND, land) : undefined;
});

world.afterEvents.playerPlaceBlock.subscribe(guard("Farbe der Gegend", ({ block, dimension }) => {
  const found = ask("tinted", { dimension, at: block.location, permutation: block.permutation });
  if (found) block.setPermutation(found);
}), { blockTypes: [...new Set(Object.values(KINDS).flat().map(([id]) => id))] });
