// Ansicht und Grundriss eigener Baupläne (town/planart.js, wie architect/PlanScan in Java), dazu das blaue Papier: Ein schiefes Häuschen – Schornstein links, Tür rechts – muss auf dem
// Bild so stehen, wie es davor aussieht; das Bild steht in der Planliste, bei der Königsburg und im Fenster „Hier bauen“, und ein früher gezeichneter Plan wird in der Hand blau.
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { read } from "../core/store.js";
import { INKS, PLAN } from "../data/land_glyphs.js";
import { draw, forget } from "../town/architect.js";
import { BLUEPRINT, OWN_BLUEPRINT, viewOf } from "../town/blueprint.js";
import { GAP, HIGH, WIDE, artOf } from "../town/planart.js";
import { extra } from "../town/windows.js";
import { open as look, scene } from "./lib/augen.js";
import { answers, probe } from "./lib/probe.js";

probe("siedlung_blaupause", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y, z: at.z + 12.5 } }), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  // neun breit, sechs tief, die Tür nach Süden: Wer davorsteht, sieht den Schornstein links (Westen) und die Tür rechts
  const x0 = at.x - 4, z0 = at.z - 4, set = (x, y, z, id, states = {}) => dimension.getBlock({ x: x0 + x, y: at.y + y, z: z0 + z }).setPermutation(BlockPermutation.resolve(id, states));
  for (let x = 0; x < 9; x++) for (let z = 0; z < 6; z++) {
    set(x, -1, z, "minecraft:spruce_planks");
    if (x === 0 || x === 8 || z === 0 || z === 5) for (let y = 0; y < 3; y++) set(x, y, z, "minecraft:quartz_block");
    set(x, 3, z, "minecraft:brick_block");
    if (z > 0 && z < 5) set(x, 4, z, "minecraft:brick_block");
  }
  for (let y = 5; y < 7; y++) set(1, y, 2, "minecraft:coal_block");
  set(6, 0, 5, "minecraft:dark_oak_door", { "minecraft:cardinal_direction": "south", upper_block_bit: false });
  set(6, 1, 5, "minecraft:dark_oak_door", { "minecraft:cardinal_direction": "south", upper_block_bit: true });
  set(2, 1, 5, "minecraft:glass");
  await wait(5);
  const id = await draw(me, dimension, { x: x0, y: at.y - 1, z: z0 }, { x: x0 + 8, y: at.y + 7, z: z0 + 5 }, { name: "Probenhaus", ground: 1, front: 2 });
  if (!ok(id, "Kein Plan")) return;
  const text = await artOf(id), { front, top } = read(world, `kaw:plan_art:${id}`, {}), row = ({ w, cells }, y) => cells.slice(y * w, (y + 1) * w), lines = text.split("\n");
  for (const [name, picture] of [["ANSICHT", front], ["GRUNDRISS", top]]) for (let y = 0; y < picture.h; y++) console.warn(`[KAW] ${name} ${row(picture, y)}`);
  equal([front.w, front.h, top.w, top.h], [9, 8, 9, 6], "Größe der beiden Bilder");
  equal([lines.length, new Set(lines.map(line => line.length)).size, lines[0].length], [HIGH / 2, 1, 2 * WIDE + GAP], "Zeilen und Zeichen des Blatts");
  ok([...text].every(c => c === "\n" || c.charCodeAt(0) >= PLAN && c.charCodeAt(0) < PLAN + 256), "Ein Zeichen gehört nicht auf diese Seite");
  equal([...row(front, 0)].map(c => c !== "0"), [false, true, false, false, false, false, false, false, false], "Der Schornstein steht auf der falschen Seite");
  const wall = row(front, 5), tone = digit => INKS[Number.parseInt(digit, 16) - 2], bright = color => (color >> 16 & 255) + (color >> 8 & 255) + (color & 255);
  ok(wall[6] !== wall[5] && wall[5] === wall[4] && bright(tone(wall[6])) < bright(tone(wall[5])), `Die Tür steht auf der falschen Seite: ${wall}`);
  ok(wall[2] !== "0" && wall[2] !== wall[3], `Durch das Fenster sieht man nicht hinein: ${wall}`);
  // von oben: die Vorderseite unten, die Mauern hell, der Fußboden dunkel, das Dach fehlt
  const low = row(top, 5), middle = row(top, 3);
  ok(low[6] !== low[5] && low[5] === low[4], `Grundriss, unten rechts fehlt die Tür: ${low}`);
  ok(bright(tone(middle[0])) > bright(tone(middle[4])) && middle[4] === middle[5], `Grundriss, der Fußboden ist nicht dunkler als die Mauer: ${middle}`);

  scene("Eigener Bauplan");
  look();
  answers(me, ["Probenhaus", "kaw.town.stall.close", "kaw.town.stall.close"]);
  await extra.plans(me);
  scene("Königsburg");
  answers(me, ["town.import.royal", "kaw.town.stall.close", "kaw.town.stall.close"]);
  const since = system.currentTick, began = Date.now();
  await extra.plans(me);
  console.warn(`[KAW] MESSUNG Königsburg gemalt: ${system.currentTick - since} Ticks, ${Date.now() - began} ms`);
  const castle = read(world, "kaw:plan_art:royal");
  ok(castle?.front.w > 15 && castle.top.h > 15, `Bild der Königsburg: ${castle?.front.w} × ${castle?.front.h}, ${castle?.top.w} × ${castle?.top.h}`);

  // das Papier ist blau, und im Fenster „Hier bauen“ steht das Bild auch
  const slot = Array.from({ length: bag.size }, (_, i) => i).find(i => bag.getItem(i)?.typeId === OWN_BLUEPRINT);
  ok(slot !== undefined, "Der eigene Plan ist kein blauer");
  bag.setItem(slot ?? 0);
  const old = new ItemStack(BLUEPRINT);
  old.setDynamicProperty("kaw:type", "custom");
  old.setDynamicProperty("kaw:plan", id);
  old.setDynamicProperty("kaw:turn", 1);
  me.selectedSlotIndex = 0;
  bag.setItem(0, old);
  me.setRotation({ x: 40, y: 0 });
  await wait(12);
  const paper = bag.getItem(0);
  equal([paper?.typeId, paper?.getDynamicProperty("kaw:plan"), paper?.getDynamicProperty("kaw:turn")], [OWN_BLUEPRINT, id, 1], "Ein früher gezeichneter Plan wird in der Hand blau");
  ok(viewOf(me)?.b.plan === id, "Kein Rahmen zum blauen Bauplan");
  scene("Hier bauen, eigener Plan");
  answers(me, ["kaw.town.plan.release"]);
  await act("use", 0);
  await wait(20);
  ok(!viewOf(me)?.pinned, "Das Fenster „Hier bauen“ ging mit dem blauen Plan nicht auf");
  bag.setItem(0);
  forget(id);
  equal(read(world, `kaw:plan_art:${id}`, "fort"), "fort", "Das Bild bleibt liegen, obwohl der Plan gelöscht ist");
  for (let y = at.y - 1; y < at.y + 8; y += 3) dimension.runCommand(`fill ${x0} ${y} ${z0} ${x0 + 8} ${Math.min(at.y + 8, y + 2)} ${z0 + 5} ${y < at.y ? "stone" : "air"}`);
}, { seconds: 120 });
