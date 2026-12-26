// Der Dungeonhändler baut im Dorf seinen Stand auf; der Goblin unten verkauft; Schriftrolle, Kompass und Karte tun, was sie sollen.
import { ItemStack } from "@minecraft/server";
import { give, total } from "../core/coins.js";
import { purge } from "../dungeon/belongings.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { CHART, draw } from "../dungeon/map.js";
import { mark, marked } from "../dungeon/loot.js";
import { travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { read, target } from "../dungeon/spoils.js";
import { settle } from "../dungeon/stall.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { offers, serve } from "../dungeon/trader.js";
import { finish as fold, place as pack } from "../hero/backpack.js";
import { usedOf } from "../hero/pack_store.js";
import { until } from "./lib/dungeon.js";
import { poseOf } from "../gear/arms.js";
import { answers, probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
probe("Dungeonhändler und Beute", async ({ ok, equal, player, wait, dimension, at }) => {
  const { me } = await player(), worn = me.getComponent("minecraft:equippable"), bag = me.getComponent("minecraft:inventory").container;
  // ---- Der Stand auf dem Platz (die Probenplatte ist der Dorfplatz)
  const place = { id: "probe", dimension, x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z), data: {}, save() {} };
  const trader = await settle(place, 1), stand = place.data.dungeonhaendler;
  ok(trader?.typeId === `${OWN}dungeon_trader`, `kein Dungeonhändler: ${JSON.stringify(stand)}`);
  if (stand) {
    const [x, y, z] = stand.h, [fx, fz] = { north: [0, -1], east: [1, 0], south: [0, 1], west: [-1, 0] }[stand.f], block = (d, w, up) => dimension.getBlock({ x: x + fx * d - fz * w, y: y + up, z: z + fz * d + fx * w })?.typeId;
    equal([stand.s, block(1, -1, 0), block(1, 0, 0), block(1, 1, 0), block(1, -1, 1), block(1, 0, 1), block(1, 1, 1)], [1, "minecraft:barrel", "minecraft:dark_oak_slab", "minecraft:barrel", "minecraft:skeleton_skull", "minecraft:purple_candle", "minecraft:soul_lantern"], "Theke");
    equal([block(0, -1, 0), block(0, 1, 2), block(0, -1, 3), block(0, 0, 3), block(2, 0, 3), block(0, 0, 0), block(2, 0, 0)], ["minecraft:dark_oak_fence", "minecraft:soul_lantern", "minecraft:purple_wool", "minecraft:black_wool", "minecraft:dark_oak_slab", "minecraft:air", "minecraft:air"], "Segel und Pfosten");
    ok(trader && Math.hypot(trader.location.x - x - 0.5, trader.location.z - z - 0.5) < 1.5, "Der Händler steht nicht hinter der Theke");
    equal((await settle(place, 1))?.id, trader?.id, "Es kommt kein zweiter");
    for (let d = 0; d <= 2; d++) for (let w = -1; w <= 1; w++) for (let up = 0; up <= 3; up++) dimension.setBlockType({ x: x + fx * d - fz * w, y: y + up, z: z + fz * d + fx * w }, "minecraft:air");
  }
  trader?.remove();

  // ---- Der Goblin
  const wares = offers({ floor: 3, seed: 7, stock: 0 });
  ok(wares.length >= 7 && wares[0].get[2].p === "healing" && wares.some(w => w.get[0] === "minecraft:golden_apple"), `Waren: ${wares.map(w => w.get?.[0])}`);
  const goblin = dimension.spawnEntity(`${OWN}goblin_trader`, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  goblin.nameTag = "Grimsnik";
  give(me, 500, "probe");
  const before = total(me);
  answers(me, [0, [1]]);
  await serve(goblin, me);
  await wait(5);
  const potion = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(s => s?.typeId === "minecraft:potion");
  ok(potion && total(me) < before, `Kein Heiltrank gekauft: ${total(me)} statt ${before}`);
  goblin.applyDamage(50, { cause: "entityAttack", damagingEntity: me });
  ok(goblin.isValid && goblin.getComponent("minecraft:health").currentValue === goblin.getComponent("minecraft:health").effectiveMax, "Der Goblin lässt sich verletzen");
  goblin.remove();

  // ---- Karte, Kompass, Schriftrolle in einem Dungeon des Kartographen
  const dungeon = create({ theme: DungeonTheme.CLOCKWORK, seed: 9, banes: [DungeonBane.CARTOGRAPHER], stage: 0 }), home = { ...me.location };
  await travel(me, dungeon, { d: dimension.id, ...home, yaw: 0 });
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  const chart = () => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(s => s?.typeId === CHART);
  ok(await until(chart, 60), "Keine Karte im Gepäck");
  const rows = draw(dungeon.plan, 0, {}), wide = rows.map(row => [...row].filter(c => c >= "\uea00" && c <= "\ueaff").length);
  ok(rows.length > 5 && wide.every(n => n === wide[0]) && rows.some(row => row.includes("§c")), `Karte: ${wide}`);
  equal([target(dungeon, 0)?.key, target(dungeon, 99)], ["lair", undefined], "Kompass");
  dungeon.data.open |= 1;
  equal(target(dungeon, 0)?.key, "stairs", "Kompass hinter dem Wächter");
  bag.setItem(12, mark(new ItemStack("minecraft:diamond", 2)));
  // ein Rucksack mit gezeichneter Beute und etwas Eigenem
  bag.setItem(13, new ItemStack(`${OWN}backpack`));
  const open = pack(me, 13);
  if (ok(open?.entity?.isValid, "Der Rucksack steht nicht da")) {
    const inner = open.entity.getComponent("minecraft:inventory").container;
    inner.setItem(0, mark(new ItemStack("minecraft:emerald", 3)));
    inner.setItem(1, new ItemStack("minecraft:apple", 4));
    open.touched = true;
    fold(open);
  }
  worn.setEquipment("Mainhand", new ItemStack(`${OWN}return_scroll`, 2));
  read(me);
  equal(poseOf(me).right, "read", "Zum Lesen hebt er die Hand");
  ok(await until(() => me.dimension.id === dimension.id, 200), "Die Schriftrolle trägt ihn nicht heim");
  await wait(10);
  equal(poseOf(me).right, "none", "Nach dem Lesen sinkt sie");
  equal([worn.getEquipment("Mainhand")?.amount, bag.getItem(12)?.amount, marked(bag.getItem(12)), chart()?.typeId], [1, 2, false, undefined], "Daheim mit der Beute, ohne die Karte");
  ok(Math.hypot(me.location.x - home.x, me.location.z - home.z) < 1.5, "nicht am alten Ort");
  const again = pack(me, 13), content = again?.entity?.getComponent("minecraft:inventory").container;
  equal([content?.getItem(0)?.amount, marked(content?.getItem(0)), content?.getItem(1)?.amount], [3, false, 4], "Beute im Rucksack gehört ihm");
  // … und wer stirbt, verliert sie auch dort
  content?.setItem(2, mark(new ItemStack("minecraft:gold_ingot", 5)));
  if (again) again.touched = true;
  equal([purge(me, () => false), usedOf(bag.getItem(13))], [true, 2], "Beute im Rucksack ist fort");
  bag.setItem(13, undefined);
  forget(dungeon);
}, { seconds: 90 });
