// Eigene Baupläne: ein kleines Haus vermessen (Tür, Bett, Treppen, Schild, Fackel, Glocke, Keller), der Plan steht in jeder Drehung wie das Vorbild, der
// Baumeister braucht die Glocke aus dem Lager, und in der Siedlung steht am Ende dasselbe Haus.
import { BlockPermutation, BlockVolume, ItemStack, world } from "@minecraft/server";
import { open as look, scene } from "./lib/augen.js";
import { answers, probe } from "./lib/probe.js";
import { count } from "../core/coins.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";
import { copy, forget, frontOf, groundLine, limits, plansOf, survey } from "../town/architect.js";
import { lackText } from "../town/jobs/builder.js";
import { bounds, plan, planOf, spot, stands } from "../town/plans.js";
import { startSite } from "../town/sites.js";
import { finishNow, lack } from "../town/work.js";
import { job } from "../core/time.js";

const say = text => console.warn(`[KAW] ${text}`);
probe("town_architect", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 10.5 } }), bag = me.getComponent("minecraft:inventory").container;
  me.runCommand("clear @s");
  // Boden aus Gras über Erde, ringsum; das Haus 7 × 5, die Tür nach Süden, darunter ein kleiner Keller
  dimension.runCommand(`fill ${at.x - 15} ${at.y - 4} ${at.z - 15} ${at.x + 15} ${at.y - 2} ${at.z + 15} dirt`);
  dimension.runCommand(`fill ${at.x - 15} ${at.y - 1} ${at.z - 15} ${at.x + 15} ${at.y - 1} ${at.z + 15} grass_block`);
  const x0 = at.x - 12, z0 = at.z - 12, set = (x, y, z, id, states = {}) => dimension.getBlock({ x: x0 + x, y: at.y + y, z: z0 + z }).setPermutation(BlockPermutation.resolve(id, states));
  for (let x = 0; x < 7; x++) for (let z = 0; z < 5; z++) {
    set(x, -1, z, "minecraft:oak_planks");
    const wall = x === 0 || x === 6 || z === 0 || z === 4;
    if (wall) for (let y = 0; y < 3; y++) set(x, y, z, (x === 0 || x === 6) && (z === 0 || z === 4) ? "minecraft:oak_log" : "minecraft:cobblestone");
    set(x, 3, z, "minecraft:oak_stairs", { weirdo_direction: z < 2 ? 2 : 3 });
  }
  for (const y of [-3, -2]) for (const x of [2, 3]) set(x, y, 2, "minecraft:air");
  set(4, 0, 4, "minecraft:wooden_door", { "minecraft:cardinal_direction": "south", upper_block_bit: false });
  set(4, 1, 4, "minecraft:wooden_door", { "minecraft:cardinal_direction": "south", upper_block_bit: true });
  dimension.runCommand(`setblock ${x0 + 1} ${at.y} ${z0 + 1} bed ["direction"=2,"head_piece_bit"=true]`);
  dimension.runCommand(`setblock ${x0 + 1} ${at.y} ${z0 + 2} bed ["direction"=2,"head_piece_bit"=false]`);
  set(5, 0, 1, "minecraft:bell", { attachment: "standing", direction: 0 });
  set(5, 1, 3, "minecraft:torch", { torch_facing_direction: "east" });
  set(1, 1, 3, "minecraft:wall_sign", { facing_direction: 5 });
  dimension.getBlock({ x: x0 + 1, y: at.y + 1, z: z0 + 3 }).getComponent("minecraft:sign")?.setText("Willkommen");
  set(3, 0, 1, "minecraft:diamond_ore");
  set(2, 0, 3, "minecraft:mob_spawner");
  await wait(5);
  const min = { x: x0, y: at.y - 3, z: z0 }, max = { x: x0 + 6, y: at.y + 5, z: z0 + 4 };
  equal(groundLine(dimension, min, max), 3, "Bodenlinie");
  equal(frontOf(dimension, min, max, 3, me.location), 2, "Vorderseite mit der Tür");

  // ohne Papier geht es nicht
  answers(me, ["architect.save"]);
  await survey(me, dimension, min, max);
  equal(plansOf(me.id).length, 0, "Pläne ohne Papier");
  bag.addItem(new ItemStack("minecraft:paper", 4));
  // (im Fenster steht wie in Java das Bild; erst die Bodenlinie hin und her und einmal ganz herum gedreht: Es bleibt derselbe Plan)
  scene("Bauplan zeichnen");
  look();
  answers(me, ["ground.down", "ground.up", ...Array(4).fill("front.turn"), "architect.save", ["Mein §Haus"]]);
  const id = await survey(me, dimension, min, max);
  if (!ok(id, "Kein Plan")) return;
  equal(count(me, "minecraft:paper"), 3, "Papier");
  const own = plan("custom", 0, id), [, info] = plansOf(me.id)[0];
  equal(own.name, "Mein Haus", "Name");
  say(`Plan: ${JSON.stringify({ ...info, author: undefined })}, Kasten ${own.box}, Betten ${JSON.stringify(own.beds)}, Tür ${own.door}, Fundament ${own.foot.length}`);
  ok(own.box[3] - own.box[0] === 6 && own.box[5] - own.box[2] === 4 && own.box[1] === -3, `Kasten ${own.box}`);
  equal(own.beds.length, 1, "Betten");
  equal(own.door?.[2], own.box[2], "Die Tür ist vorn");
  ok(info.precious.length === 2 && info.precious.every(([, n]) => n === 1), `Kostbar: ${JSON.stringify(info.precious)}`);
  equal([...Array(bag.size).keys()].map(i => bag.getItem(i)).filter(item => item?.typeId === "kingdomsatwar:blueprint_custom").length, 1, "Bauplan im Inventar");

  // Zu viele Blöcke (jemand vermisst den ganzen Berg mit): kein Plan, das Papier bleibt, und nichts Halbes liegt in der Welt herum
  const kept = () => world.structureManager.getWorldStructureIds().filter(one => one.startsWith("kaw:plan_")).length, most = limits.blocks, before = [kept(), plansOf(me.id).length, count(me, "minecraft:paper")];
  limits.blocks = 60;
  answers(me, ["architect.save", ["Mein Berg"]]);
  const heavy = await survey(me, dimension, { x: at.x - 15, y: at.y - 3, z: at.z - 15 }, { x: at.x + 15, y: at.y + 8, z: at.z + 15 });
  limits.blocks = most;
  equal([heavy, kept(), plansOf(me.id).length, count(me, "minecraft:paper")], [undefined, ...before], "Zu viele Blöcke: Plan, beiseitegelegte Stücke, Pläne, Papier");

  // Das Vorbild selbst passt zum Plan (Vorderseite Süden: zwei Vierteldrehungen)
  const here = { type: "custom", d: 0, plan: id, r: 2, at: [x0 + 3, at.y, z0 + 2] };
  const wrong = b => {
    const p = planOf(b), out = [];
    for (let i = 0; i < p.n; i++) {
      const s = spot(b, [p.x[i], p.y[i], p.z[i]]), block = dimension.getBlock(s);
      if (!stands(block, p.piece(i), b.r)) out.push(`${p.piece(i).id}${JSON.stringify(p.piece(i).states[b.r])} statt ${block.typeId}${JSON.stringify(block.permutation.getAllStates())} bei ${p.x[i]} ${p.y[i]} ${p.z[i]}`);
    }
    return out;
  };
  const off = wrong(here);
  ok(!off.length, `Das Vorbild weicht ab: ${off.slice(0, 4).join(" | ")}`);

  // In der Siedlung, um eine Vierteldrehung gedreht: Der Baumeister braucht Glocke und Diamanterz
  const town = newTown(me, dimension, { x: at.x + 13, y: at.y, z: at.z + 13 });
  const site = startSite(town, { type: "custom", d: 0, plan: id, r: 1, at: [at.x + 6, at.y, at.z - 6] });
  ok(site && lack(town, site).items.length === 2, `Es fehlt: ${JSON.stringify(lack(town, site))}`);
  say(`Fehlt: ${JSON.stringify(lackText(lack(town, site)))}`);
  storage(town, dimension, { x: at.x + 13, y: at.y, z: at.z + 11 }, [["minecraft:bell".slice(10), 1], ["oak_planks", 64], ["cobblestone", 64], ["cobblestone", 64]]);
  ok(lack(town, site).items.length === 1 && lack(town, site).items[0][0] === "minecraft:diamond_ore", `Danach fehlt: ${JSON.stringify(lack(town, site).items)}`);
  let done = false;
  job((function* () {
    yield* finishNow(town, site);
    done = true;
  })(), "Probe");
  for (let i = 0; i < 40 && !done; i++) await wait(5);
  await wait(10);
  const built = town.buildings[0], bad = built ? wrong(built) : ["kein Gebäude"];
  ok(!bad.length, `Der Nachbau weicht ab: ${bad.slice(0, 4).join(" | ")}`);
  if (built) {
    const box = bounds(built), sign = [...dimension.getBlocks(new BlockVolume({ x: box.x0, y: box.y0, z: box.z0 }, { x: box.x1, y: box.y1, z: box.z1 }), { includeTypes: ["minecraft:wall_sign"] }, true).getBlockLocationIterator()][0];
    equal(sign && dimension.getBlock(sign).getComponent("minecraft:sign")?.getText(), "Willkommen", "Schrift auf dem Schild");
    equal(dimension.getBlock({ x: box.x0, y: at.y - 2, z: box.z0 }).typeId, "minecraft:dirt", "Erde neben dem Keller");
  }
  // Abschrift, löschen: Was steht, bleibt
  ok(copy(me, id) && count(me, "minecraft:paper") === 2, "Abschrift");
  forget(id);
  ok(!plansOf(me.id).length && plan("custom", 0, id), "Gelöscht, aber das Haus kennt seinen Plan noch");
  endTown(town);
  forget(id);
  ok(!plan("custom", 0, id), "Ganz fort");
  for (let y = at.y - 5; y < at.y + 8; y += 4) dimension.runCommand(`fill ${at.x - 16} ${y} ${at.z - 16} ${at.x + 16} ${y + 3} ${at.z + 16} air`);
  dimension.runCommand("kill @e[type=item]");
  world.setTimeOfDay(6000);
}, { seconds: 80 });
