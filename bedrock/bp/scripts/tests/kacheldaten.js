// Was nur eine Kachel kann, kein Script: die Leuchtschrift über jedem Dorftor (Farbe, Leuchten, Wachs), Truhen, von denen je zwei eine große sind, auch wenn vier in einer Reihe stehen,
// in den Dungeons das aufgeschlagene Buch auf dem Pult und die Haltung einer Statue. Alles beim Vergleich der Vorlagen mit der Java-Mod aufgefallen (tools/vergleiche_java.py).
import { BlockPermutation, BlockVolume, DyeColor, ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { B } from "../dungeon/generated/blocks.js";
import { Ground } from "../dungeon/ground.js";
import { label } from "../world/build.js";
import { SITES } from "../world/generated/sites.js";

/** Legt die Kachel auf die Platte der Proben, in der diese Stelle eines Dorfs liegt; ruft `look` mit dem Weg von Dorfstelle zu Weltstelle. */
async function tiled({ dimension, at, wait }, spec, wanted, look) {
  for (const [i, part] of spec.parts.entries()) {
    for (const [t, corner] of part.tiles.entries()) {
      const name = `kaw:${spec.name}/${part.n ?? i}_${t}`, { size } = world.structureManager.get(name), base = { x: at.x - 16, y: at.y, z: at.z - 16 };
      const has = ([x, y, z]) => x >= corner[0] && x < corner[0] + size.x && y >= corner[1] && y < corner[1] + size.y && z >= corner[2] && z < corner[2] + size.z;
      const found = wanted(part, has);
      if (!found) continue;
      const box = new BlockVolume(base, { x: base.x + size.x - 1, y: base.y + size.y - 1, z: base.z + size.z - 1 });
      dimension.fillBlocks(box, "minecraft:air");
      world.structureManager.place(name, dimension, base);
      await wait(4);
      await look(found, ([x, y, z]) => ({ x: base.x + x - corner[0], y: base.y + y - corner[1], z: base.z + z - corner[2] }), box);
      dimension.fillBlocks(box, "minecraft:air");
      await wait(2);
    }
  }
}

probe("Leuchtschrift", async scene => {
  const { ok, equal, dimension, player } = scene;
  await player({ mode: "Creative" });
  for (const [kind, name, color] of [["village_clay", "village/clay/angerdorf_0", DyeColor.White], ["village_vampire", "village/vampire/angerdorf_0", DyeColor.Red]]) {
    const spec = SITES[kind].variants.find(v => v.name === name);
    let lit = 0, plain = 0;
    await tiled(scene, spec, (part, has) => (found => found?.length && found)(part.signs?.filter(has)), (signs, spot) => {
      for (const sign of signs) {
        const at = spot(sign);
        label(sign, dimension, at);
        const one = dimension.getBlock(at)?.getComponent("minecraft:sign");
        if (!ok(one, `${name}: kein Schild bei ${sign.slice(0, 3)}`)) continue;
        const words = JSON.stringify(one.getRawText("Front") ?? "");
        if (one.isWaxed) {
          lit++;
          equal(one.getTextDyeColor("Front"), color, `${name}: Schrift bei ${sign.slice(0, 3)}`);
        } else {
          plain++;
          ok([undefined, DyeColor.Black].includes(one.getTextDyeColor("Front")), `${name}: ein gewöhnliches Schild ist ${one.getTextDyeColor("Front")}`);
        }
        // (der Name des Dorfs ist ein Wort wie „Waldwiesen“, eine Tafel hat Textschlüssel)
        ok(/"text":"\w|"translate"/.test(words), `${name}: Schild bei ${sign.slice(0, 3)} hat keine Worte (${words})`);
      }
    });
    console.warn(`[KAW] MESS ${name}: ${lit} Leuchtschilder, ${plain} gewöhnliche`);
    ok(lit >= 4, `${name}: nur ${lit} Leuchtschilder`);
  }
}, { seconds: 120 });

probe("Doppeltruhen", async scene => {
  const { ok, equal, dimension, player } = scene, stick = new ItemStack("minecraft:stick", 1);
  await player({ mode: "Creative" });
  for (const [kind, name] of [["village_nordic", "village/nordic/marktflecken_0"], ["village_timber", "village/timber/marktflecken_0"]]) {
    const spec = SITES[kind].variants.find(v => v.name === name), pairs = [];
    let single = 0;
    await tiled(scene, spec, part => part.kind === "barn", (_, __, box) => {
      const all = [...dimension.getBlocks(box, { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()], inside = at => dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
      for (const at of all) {
        if (inside(at).size !== 54) {
          single++;
          continue;
        }
        inside(at).clearAll();
        inside(at).setItem(0, stick);
        const other = all.filter(b => b !== at && Math.abs(b.x - at.x) + Math.abs(b.z - at.z) + Math.abs(b.y - at.y) === 1 && inside(b).contains(stick));
        inside(at).clearAll();
        pairs.push([at.x + at.z, other.map(b => b.x + b.z)]);
      }
    });
    // (in Java stehen hier zwei Paare in einer Reihe, das eine mit Beute, das andere leer, und noch eins um die Ecke)
    console.warn(`[KAW] MESS ${name}: ${pairs.length} Hälften, ${single} einzelne, ${JSON.stringify(pairs)}`);
    ok(pairs.every(([, other]) => other.length === 1), `${name}: ${JSON.stringify(pairs)}`);
    equal(pairs.length, 6, `${name}: Hälften großer Truhen`);
  }
}, { seconds: 90 });

probe("Buch und Statue im Dungeon", async ({ ok, equal, dimension, at, wait }) => {
  // Ein Komparator daneben liest beides: ob auf dem Pult ein Buch liegt, und in welcher Haltung die Statue steht (1 bis 4)
  const ground = new Ground(dimension), read = async state => {
    ground.single(at, state);
    dimension.setBlockPermutation({ ...at, x: at.x + 1 }, BlockPermutation.resolve("minecraft:unpowered_comparator", { "minecraft:cardinal_direction": "west" }));
    dimension.setBlockPermutation({ ...at, x: at.x + 2 }, BlockPermutation.resolve("minecraft:redstone_wire"));
    await wait(10);
    const power = dimension.getBlock({ ...at, x: at.x + 2 }).getRedstonePower();
    dimension.fillBlocks(new BlockVolume(at, { ...at, x: at.x + 2 }), "minecraft:air");
    await wait(3);
    return power;
  };
  equal(await read(B.lectern.base.setValue("facing", "south")), 0, "leeres Pult");
  ok(await read(B.lectern.base.setValue("facing", "south").setValue("has_book", true)) > 0, "Pult der Bibliothek: Es liegt kein Buch darauf");
  for (const [i, pose] of ["standing", "sitting", "running", "star"].entries()) {
    equal(await read(B.waxed_copper_golem_statue.base.setValue("copper_golem_pose", pose)), i + 1, `Statue ${pose}`);
  }
}, { seconds: 60 });
