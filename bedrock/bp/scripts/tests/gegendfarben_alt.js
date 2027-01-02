// Land aus einer früheren Fassung bekommt nachträglich die Farben seiner Gegenden (worlds/repaint.js): Eine fertige Scholle verliert sie erst alle, dann kommt der Maler.
import { probe } from "./lib/probe.js";
import { BlockPermutation, BlockVolume, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { SIDE } from "../worlds/piece.js";
import { realmOf } from "../worlds/realms.js";
import { pale, setPale } from "../worlds/repaint.js";
import { settled } from "../worlds/settle.js";

const LAND = "kaw:land";
const KINDS = { shadow: [["shadow_grass", {}], ["shadow_sprouts", {}], ["shadow_leaves", { "kaw:persistent": false }]], fae: [["fae_grass", {}], ["fae_sprouts", {}]] };

probe("gegendfarben_alt", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Survival" });
  me.addEffect("resistance", 20000, { amplifier: 4 });
  for (const name of ["shadow", "fae"]) {
    const realm = realmOf(name), kinds = KINDS[name].map(([id, states]) => BlockPermutation.resolve(`kingdomsatwar:${id}`, states));
    await ask("travel", { player: me, to: realm.id, at: { x: 40, y: 90, z: 40 } });
    const { dimension } = me, sx = Math.floor(me.location.x / SIDE), sz = Math.floor(me.location.z / SIDE), X = sx * SIDE, Z = sz * SIDE;
    for (let i = 0; i < 90 && !settled(realm, X, Z); i++) await wait(20);
    await wait(100);
    const area = (x, y, z) => new BlockVolume({ x, y, z }, { x: x + 15, y: y + 15, z: z + 15 });
    /** Wie viele Blöcke in dieser Scholle tragen eine Farbe bzw. keine? */
    const count = async () => {
      let own = 0, bare = 0;
      for (let x = X; x < X + SIDE; x += 16) for (let z = Z; z < Z + SIDE; z += 16) {
        for (let y = 32; y < 240; y += 16) for (const plain of kinds) {
          for (const at of dimension.getBlocks(area(x, y, z), { includeTypes: [plain.type.id] }, true).getBlockLocationIterator()) {
            if (dimension.getBlock(at)?.permutation.getState(LAND)) own++;
            else bare++;
          }
        }
        await wait(1);
      }
      return [own, bare];
    };
    await withLoaded(dimension, { x0: X, z0: Z, x1: X + SIDE - 1, z1: Z + SIDE - 1 }, async () => {
      const before = await count();
      let stripped;
      // (wächst nebenan gerade noch ein Bauwerk, bringt es gefärbtes Laub mit: dann noch einmal)
      for (let turn = 0; turn < 4 && stripped?.[0] !== 0; turn++) {
        for (let x = X; x < X + SIDE; x += 16) for (let z = Z; z < Z + SIDE; z += 16) {
          for (let y = 32; y < 240; y += 16) for (const plain of kinds) for (let land = 1; land <= realm.lands.length; land++) {
            dimension.fillBlocks(area(x, y, z), plain, { blockFilter: { includePermutations: [plain.withState(LAND, land)] }, ignoreChunkBoundErrors: true });
          }
          await wait(1);
        }
        stripped = await count();                                    // (ein, zwei Pflanzen verliert jede Scholle dabei: Unter ihnen wechselt der Boden)
      }
      ok(before[0] > 200 && stripped[0] === 0 && stripped[1] >= before[0] - 8, `${name}: abgewaschen ${before} -> ${stripped}`);
      setPale(realm, sx, sz, true);
      const from = Date.now();
      for (let i = 0; i < 60 && pale(realm, sx, sz); i++) await wait(20);
      const after = await count();
      console.warn(`[KAW] ${name}: vorher ${before}, abgewaschen ${stripped}, nachgefärbt ${after} in ${Date.now() - from} ms`);
      ok(!pale(realm, sx, sz), `${name}: der Maler kam nicht`);
      ok(after[1] <= stripped[1] / 100, `${name}: ${after[1]} von ${stripped[1]} blieben ohne Farbe`);
    }, "probe");
  }
  equal(world.getDynamicProperty("kaw:farbe"), 1, "vermerkt, was schon stand");
  me.teleport({ x: 0.5, y: 120, z: 0.5 }, { dimension: world.getDimension("overworld") });
}, { seconds: 400 });
