// Der Rucksack liegt am Boden, und sein Land wird entladen: Jemand starb fern der Heimat und erscheint an seinem Bett (Nachprüfung vom 27.12.2026). Kommt er zurück, liegt der Rucksack noch
// dort, und alles ist darin – weder ausgeschüttet noch doppelt.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { finish, place } from "../hero/backpack.js";
import { forgotten, inside, packId } from "../hero/pack_store.js";
import { bag, items, sweepUp } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const FAR = { x: 640.5, y: 150, z: 1280.5 }, AREA = "kaw_probe_rucksack";

probe("Held: Rucksack in entladenem Land", async ({ ok, equal, player, dimension, at, wait }) => {
  const areas = world.tickingAreaManager, { me } = await player();
  const until = async (test, ticks) => {
    for (let i = 0; i < ticks; i++) {
      if (test()) return true;
      await wait(1);
    }
    return !!test();
  };
  const list = container => [...Array(container.size).keys()].map(i => container.getItem(i)).filter(Boolean).map(stack => `${stack.typeId.split(":")[1]}*${stack.amount}`).sort();
  const claim = () => areas.createTickingArea(AREA, { dimension, from: { x: FAR.x - 32, y: 0, z: FAR.z - 32 }, to: { x: FAR.x + 32, y: 0, z: FAR.z + 32 } });
  const release = () => areas.hasTickingArea(AREA) && areas.removeTickingArea(AREA);
  bag(me).setItem(0, new ItemStack("kingdomsatwar:backpack"));
  const own = place(me, 0);
  inside(own.entity).setItem(0, new ItemStack("minecraft:emerald", 5));
  inside(own.entity).setItem(7, new ItemStack("minecraft:diamond", 2));
  await wait(6);
  finish(own);
  const pack = bag(me).getItem(0), id = packId(pack);
  bag(me).setItem(0, undefined);
  try {
    await claim();
    dimension.fillBlocks(new BlockVolume({ x: FAR.x - 6, y: FAR.y - 1, z: FAR.z - 6 }, { x: FAR.x + 6, y: FAR.y - 1, z: FAR.z + 6 }), "minecraft:stone");
    // dreimal: Der Blick auf die liegenden Rucksäcke kommt nur einmal in der Sekunde, und jedes Mal fällt das Entladen anders hinein
    let lies = dimension.spawnItem(pack, { ...FAR, y: FAR.y + 0.2 });
    const between = [];
    for (let round = 0; round < 3; round++) {
      await wait(30 + round * 7);
      release();
      let odd = 0;                                                            // (Ticks, in denen das Land noch da ist, der Rucksack aber nicht mehr)
      ok(await until(() => {
        const land = dimension.isChunkLoaded(FAR);
        if (land && !lies.isValid) odd++;
        return !land;
      }, 600), "sein Land ist noch geladen");
      between.push(odd);
      await wait(45);
      await claim();
      ok(await until(() => items(dimension, FAR, 8).length > 0, 200), "dort liegt nichts mehr");
      await wait(25);
      lies = dimension.getEntities({ type: "minecraft:item", location: FAR, maxDistance: 8 }).find(entity => packId(entity.getComponent("minecraft:item").itemStack) === id) ?? lies;
    }
    const there = items(dimension, FAR, 8).map(stack => `${stack.typeId.split(":")[1]}*${stack.amount}`).sort();
    console.warn("[KAW] Rucksack in entladenem Land: Ticks ohne ihn bei geladenem Land", JSON.stringify(between), "dort liegt", JSON.stringify(there));
    equal([there, forgotten(id)], [["backpack*1"], false], "wo er lag (nur der Rucksack, nichts daneben)");
    // und in ihm ist noch alles
    bag(me).setItem(0, lies.isValid ? lies.getComponent("minecraft:item").itemStack : pack);
    if (lies.isValid) lies.remove();
    const again = place(me, 0);
    equal(list(inside(again.entity)), ["diamond*2", "emerald*5"], "darin");
    finish(again);
  } finally {
    if (dimension.isChunkLoaded(FAR)) sweepUp(dimension, FAR);
    release();
    sweepUp(dimension, at);
  }
}, { seconds: 100 });
