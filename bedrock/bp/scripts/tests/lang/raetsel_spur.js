// Wie lange sucht eine Rätselkarte ihren Weg, und woran liegt es? Jede Suche mit allen Ladegebieten im Protokoll. Läuft nur, wenn man sie nennt: --proben raetsel_spur
import { EquipmentSlot, ItemStack, system } from "@minecraft/server";
import { create, huntOf, MAP, mapOf, open } from "../../story/riddle.js";
import { wet } from "../../story/ambush.js";
import { watchBuilding } from "../../world/load.js";
import { answers, probe } from "../lib/probe.js";

probe("raetsel_spur", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Annika", mode: "Creative" }), gear = me.getComponent("minecraft:equippable");
  let from = 0;
  watchBuilding(text => /raetsel/.test(text) && console.warn(`[KAW] SPUR ${system.currentTick - from} ${text}`));
  const lands = ["plains", "forest", "savanna", "taiga"].map(id => dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, `minecraft:${id}`, { boundingSize: { x: 4096, y: 128, z: 4096 } })).filter(Boolean);
  for (const [name, spot] of [["hier", at], ...lands.map((land, i) => [`Land ${i}`, land])]) {
    me.teleport({ x: spot.x + 0.5, y: 140, z: spot.z + 0.5 });
    gear.setEquipment(EquipmentSlot.Mainhand, new ItemStack(MAP));
    await wait(20);
    const start = Date.now(), dry = Array.from({ length: 8 }, (_, i) => !wet(dimension, { x: spot.x + Math.sin(i * Math.PI / 4) * 160, z: spot.z - Math.cos(i * Math.PI / 4) * 160 }));
    console.warn(`[KAW] SPUR ${name} ${Math.round(spot.x)},${Math.round(spot.z)}: ${dry.filter(Boolean).length} von 8 Richtungen trocken (${Date.now() - start} ms)`);
    from = system.currentTick;
    answers(me, []);
    let over = false;
    open(me).then(() => (over = true), error => console.warn(`[KAW] SPUR ${name}: ${(over = true) && error}`));
    for (let i = 0; i < 260 && !over; i++) await wait(20);
    console.warn(`[KAW] SPUR ${name}: ${over ? (huntOf(mapOf(me)) ? "erwacht" : "bleibt stumm") : "sucht noch"} nach ${system.currentTick - from} Ticks`);
    if (!over) break;
  }
  ok(true, "gemessen");
}, { seconds: 1000 });
