// Einem Bauwerk fehlt ein Stück (altes Land, torn.js), und genau dort hat schon jemand gebaut: Der Bauhof setzt nichts darüber. Ist dort niemand, baut er es nach.
// Der fehlende Chunk wird hier nachgestellt: herausgenommen und mit Fels gefüllt.      TESTS=bewohnt … 500
import { ItemStack, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { fill } from "../../world/ground.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { placeById } from "../../world/places.js";
import { nearest, realize, settleCell } from "../../world/plan.js";
import { marksOf, stands } from "../../world/torn.js";

probe("Wo schon jemand wohnt", async ({ ok, equal, wait }) => {
  const dimension = world.getDimension("overworld"), steps = [];
  watchBuilding(text => steps.push(text));
  for (const [kind, rock] of [["trial_arena", "minecraft:deepslate"], ["dwarf_hall", "minecraft:deepslate"], ["crypt", "minecraft:stone"]]) {
    const told = await nearest(kind, dimension, { x: 2500, y: 64, z: -1500 }), id = told && (await realize(told))?.id, place = id && placeById(id);
    if (!ok(place?.standing, `${kind}: steht`)) continue;
    const b = place.box, area = { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, [cx, cz] = place.key.split("/")[0].split(",").map(Number);
    const again = async () => {
      steps.length = 0;
      place.entry.c = [key];
      place.save();
      // (der Bauhof merkt es beim nächsten Blick; ohne Spieler in der Nähe hilft ihm der Befehl)
      for (let i = 0; i < 12 && place.entry.c?.length; i++) {
        await wait(20);
        await settleCell("overworld", cx, cz);
      }
      return steps.filter(step => /baue nach|nachgebaut|bleibt|hier war/.test(step)).join(" | ");
    };
    let key, at;
    await withLoaded(dimension, area, async () => {
      for (let i = 0; i < 40 && place.entry.f; i++) await wait(20);
      // der Chunk mit den meisten Erkennungsstellen, herausgenommen
      const marks = await work(marksOf(place), "Spuren");
      key = [...marks].filter(([, list]) => !list.plain).sort((p, q) => q[1].length - p[1].length)[0][0];
      const [ax, az] = key.split(",").map(Number), x0 = Math.max(b.x0, ax * 16), z0 = Math.max(b.z0, az * 16), x1 = Math.min(b.x1, ax * 16 + 15), z1 = Math.min(b.z1, az * 16 + 15);
      await work(fill(dimension, x0, b.y0, z0, x1, b.y1, z1, rock), "Herausnehmen");
      at = { x: (x0 + x1) >> 1, y: Math.floor((b.y0 + b.y1) / 2), z: (z0 + z1) >> 1 };
      dimension.getBlock(at).setType("minecraft:chest");
      await wait(2);
      dimension.getBlock(at).getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:diamond", 7));
    }, "probe");
    const first = await again();
    ok(!place.entry.c?.length && first.includes("bleibt angeschnitten"), `${kind}: Wo jemand gebaut hat, setzt niemand etwas (${first})`);
    await withLoaded(dimension, area, async () => {
      equal(dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container.getItem(0)?.amount, 7, `${kind}: seine Truhe und was darin lag`);
      dimension.getBlock(at).setType(rock);
    }, "probe");
    const second = await again();
    ok(!place.entry.c?.length && second.includes("nachgebaut"), `${kind}: Ohne Truhe wird es ganz (${second})`);
    await withLoaded(dimension, area, async () => {
      await wait(10);
      const share = stands(dimension, (await work(marksOf(place), "Spuren")).get(key));
      ok(share >= 0.9, `${kind}: Der Chunk steht wieder (${share})`);
    }, "probe");
  }
  watchBuilding(undefined);
}, { seconds: 460 });
