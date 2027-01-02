// Die Insel eines Horts in seiner Kampfwelt (boss/core/island.js): Block für Block dieselbe wie nach dem alten, langsamen Verfahren (tests/lib/insel_alt.js) – nur sind Truhen darin leer (sonst
// ließe sich ihr Inhalt in der Kampfwelt ein zweites Mal holen), Portale und Rahmen fehlen, und Zauntore kommen mit.
import { BlockPermutation, ItemStack, world } from "@minecraft/server";
import { withArea } from "../boss/core/index.js";
import { copyIsland } from "../boss/core/island.js";
import { copyIsland as before } from "./lib/insel_alt.js";
import { probe } from "./lib/probe.js";

const SHAPES = { stage_hat: { radius: 31, below: 18, above: 32, salt: 11, taper: 0.86 }, glut_anvil: { radius: 40, below: 12, above: 58, salt: 23, taper: 0.6, jagged: true } };
const bag = block => block?.getComponent("minecraft:inventory")?.container;
const items = block => {
  const own = bag(block);
  return own ? Array.from({ length: own.size }, (_, i) => own.getItem(i)?.amount ?? 0).reduce((a, b) => a + b, 0) : undefined;
};

probe("Insel der Kampfwelt", async ({ ok, equal, dimension, wait }) => {
  const home = { x: 4200, y: 0, z: 2600 }, to = world.getDimension("kingdomsatwar:moon_stage");
  // ein Platz an Land: Wasser fließt weiter, während verglichen wird
  for (let i = 0, dry = false; i < 14 && !dry; i++) {
    home.x = 4200 + 160 * i;
    await withArea(dimension, { ...home, y: 100 }, 44, async () => {
      dry = [-42, -21, 0, 21, 42].every(dx => [-42, -21, 0, 21, 42].every(dz => !/water|kelp|seagrass|ice$/.test(dimension.getTopmostBlock({ x: home.x + dx, z: home.z + dz })?.typeId ?? "water")));
    });
  }
  await withArea(dimension, { ...home, y: 100 }, 44, async () => {
    const y = (dimension.getTopmostBlock({ x: home.x, z: home.z })?.y ?? 80), origin = { ...home, y }, set = (dx, id, states, dy = 1, dz = 0) => {
      dimension.setBlockPermutation({ x: home.x + dx, y: y + dy, z: home.z + dz }, BlockPermutation.resolve(id, states));
      return dimension.getBlock({ x: home.x + dx, y: y + dy, z: home.z + dz });
    };
    for (let dx = 4; dx < 14; dx++) for (let dz = -1; dz <= 1; dz++) {
      set(dx, "minecraft:stone", undefined, 0, dz);
      for (let dy = 1; dy < 4; dy++) set(dx, "minecraft:air", undefined, dy, dz);
    }
    bag(set(5, "minecraft:chest", { "minecraft:cardinal_direction": "east" })).setItem(3, new ItemStack("minecraft:diamond", 5));
    bag(set(6, "minecraft:barrel")).setItem(0, new ItemStack("minecraft:emerald", 3));
    bag(set(7, "minecraft:furnace")).setItem(1, new ItemStack("minecraft:coal", 2));
    set(8, "minecraft:fence_gate");
    set(9, "kingdomsatwar:fae_portal");
    set(10, "minecraft:standing_sign").getComponent("minecraft:sign").setText("Schrolli");
    set(11, "minecraft:stone");
    set(12, "minecraft:frame", { facing_direction: 5 });
    await wait(5);
    let n = 0;
    for (const [name, shape] of Object.entries(SHAPES)) {
      const old = { x: 60000 + 300 * n, y: 100, z: 0 }, now = { x: 60000 + 300 * n, y: 100, z: 300 }, r = shape.radius;
      n++;
      await withArea(to, old, r + 4, () => withArea(to, now, r + 4, async () => {
        // (drüben steht noch etwas von einem früheren Kampf)
        to.setBlockType({ x: now.x + r, y: now.y - shape.below, z: now.z + r }, "minecraft:stone");
        to.setBlockType({ x: now.x, y: now.y + shape.above, z: now.z }, "minecraft:stone");
        const a = Date.now();
        await before(dimension, origin, to, old, shape);
        const b = Date.now();
        await copyIsland(dimension, origin, to, now, shape);
        const c = Date.now();
        console.warn(`[KAW] Insel ${name}: ${b - a} ms wie bisher, ${c - b} ms jetzt`);
        const other = {};
        let same = 0, blocks = 0;
        for (let x = -r; x <= r; x++) {
          for (let z = -r; z <= r; z++) for (let dy = -shape.below; dy <= shape.above; dy++) {
            const p = to.getBlock({ x: old.x + x, y: old.y + dy, z: old.z + z })?.permutation, q = to.getBlock({ x: now.x + x, y: now.y + dy, z: now.z + z })?.permutation;
            const air = p?.type.id === "minecraft:air";
            if (!air) blocks++;
            if (p && q && p.type.id === q.type.id && (air || JSON.stringify(p.getAllStates()) === JSON.stringify(q.getAllStates()))) same++;
            else other[`${p?.type.id} -> ${q?.type.id}`.replace(/minecraft:/g, "")] = (other[`${p?.type.id} -> ${q?.type.id}`.replace(/minecraft:/g, "")] ?? 0) + 1;
          }
          await wait(1);
        }
        // (Laub, Gras und Schnee leben: Daheim und drüben ändert sich zwischen den beiden Abbildern der eine oder andere Block)
        const wanted = new Set(["air -> fence_gate", "kingdomsatwar:fae_portal -> air", "frame -> air"]), alive = key => key.split(" -> ").every(id => /^(air|dirt|grass_block|snow_layer|.*leaves)$/.test(id));
        const odd = Object.entries(other).filter(([key, count]) => !wanted.has(key) && !(alive(key) && count < 40)), strange = odd.reduce((sum, [, count]) => sum + count, 0);
        console.warn(`[KAW] Insel ${name}: ${blocks} Blöcke, ${same} Stellen gleich, anders ${JSON.stringify(other)}; in Truhe, Fass und Ofen lagen bisher ${[5, 6, 7].map(dx => items(to.getBlock({ x: old.x + dx, y: old.y + 1, z: old.z })))}`);
        ok(blocks > 5000 && strange <= 4, `${name}: ${strange} Stellen anders als bisher: ${JSON.stringify(Object.fromEntries(odd)).slice(0, 300)}`);
        const at = (base, dx) => to.getBlock({ x: base.x + dx, y: base.y + 1, z: base.z });
        equal([5, 6, 7].map(dx => at(now, dx)?.typeId), ["minecraft:chest", "minecraft:barrel", "minecraft:furnace"], `${name}: Truhe, Fass, Ofen stehen da`);
        equal([5, 6, 7].map(dx => items(at(now, dx))), [0, 0, 0], `${name}: und sind leer (wie bisher: ${[5, 6, 7].map(dx => items(at(old, dx)))})`);
        equal([at(now, 8)?.typeId, at(now, 9)?.typeId, at(now, 12)?.typeId], ["minecraft:fence_gate", "minecraft:air", "minecraft:air"], `${name}: Zauntor, Portal, Rahmen`);
        equal(at(now, 10)?.getComponent("minecraft:sign")?.getText(), "Schrolli", `${name}: das Schild behält seine Schrift`);
        for (const base of [old, now]) for (let y0 = base.y - shape.below; y0 <= base.y + shape.above; y0 += 4) {
          const top = Math.min(base.y + shape.above, y0 + 3);
          to.runCommand(`fill ${base.x - r} ${y0} ${base.z - r} ${base.x + r} ${top} ${base.z + r} air`);
          await wait(1);
        }
      }));
    }
    equal([5, 6, 7].map(dx => items(dimension.getBlock({ x: home.x + dx, y: y + 1, z: home.z }))), [5, 3, 2], "daheim ist noch alles in den Truhen");
    for (let dx = 4; dx < 14; dx++) set(dx, "minecraft:air");
  });
}, { seconds: 240 });
