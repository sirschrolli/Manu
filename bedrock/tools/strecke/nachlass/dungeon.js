// Wer mitten in einem Dungeon steckt, wenn eine neue Fassung kommt: Diese Datei läuft IN der alten Fassung (tools/umzug.sh legt sie hinein), schickt fünf Spieler durch
// drei Schlünde, lässt zwei weitere offen und hört mitten darin auf. Danach startet dieselbe Welt mit der neuen Fassung, und
// bp/scripts/tests/lang/umzug_dungeon.js sieht nach, ob alles weitergeht: Stufe, Truhen, Wächter, Fristen, Rückweg und Gefährten.
//
// (Wie in hinterlassen.js: Ein simulierter Spieler wird nicht gespeichert, darum kommen seine Eigenschaften in die Welt und sein Gepäck in Fässer.)
import { BlockPermutation, BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { write } from "../core/store.js";
import { giveBeast } from "../companions/admin.js";
import { companionsOf } from "../companions/bond.js";
import { prepareRoom } from "../dungeon/construction.js";
import { open } from "../dungeon/curses/chests.js";
import { boxOf } from "../dungeon/floors.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../dungeon/generated/plan.js";
import { fallen, guardians } from "../dungeon/lairs.js";
import { attend, rootOf } from "../dungeon/master.js";
import { choice, choose, create } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { begin } from "../dungeon/watch.js";
import { skipStart } from "../story/start.js";
import { imprint } from "./abdruck.js";

const MOD = "kingdomsatwar:", YARD = { x: 600, y: 150, z: 600 }, SLOTS = ["Head", "Chest", "Legs", "Feet", "Offhand"], OVER = "minecraft:overworld";
const wait = ticks => system.waitTicks(ticks), say = text => console.warn(`[KAW] NACHLASS ${text}`), facts = {};
skipStart();

async function step(name, run) {
  const from = Date.now();
  try {
    const value = await run();
    if (value !== undefined) facts[name] = value;
    say(`${name}: ${JSON.stringify(value ?? "erledigt").slice(0, 700)} (${Date.now() - from} ms)`);
  } catch (error) {
    console.error(`[KAW] NACHLASS ${name}: ${error}\n${error?.stack ?? ""}`);
  }
}
const bag = player => player.getComponent("minecraft:inventory").container, gear = player => player.getComponent("minecraft:equippable");
async function person(name, at) {
  system.sendScriptEvent("kawprobe:spawn", JSON.stringify({ name, at, mode: "Survival" }));
  for (let i = 0; i < 200; i++) {
    await wait(1);
    const found = world.getAllPlayers().find(p => p.name === name);
    if (!found) continue;
    await wait(10);
    found.teleport(at);
    found.addEffect("resistance", 1000000, { amplifier: 255, showParticles: false });
    found.addEffect("saturation", 1000000, { amplifier: 0, showParticles: false });
    return found;
  }
  throw new Error(`${name} kommt nicht`);
}
/** Beschreibt einen Gegenstand so, dass man ihn wiedererkennt (wie tests/lib/nachlass.js). */
const word = stack => stack && `${stack.typeId.replace(MOD, "").replace("minecraft:", "~")}*${stack.amount}${stack.nameTag ? `"${stack.nameTag}"` : ""}`;
const inside = box => Array.from({ length: box.size }, (_, i) => word(box.getItem(i)) ?? "");
const middle = (dungeon, room) => ({ x: dungeon.corner.x + (room.i0 + room.i1 + 1) * 7 + 0.5, y: DungeonRealm.floorY(room.floor), z: dungeon.corner.z + (room.j0 + room.j1 + 1) * 7 + 0.5 });
/** Alle Truhen der Räume, die schon stehen: [[x, y, z, Inhalt], …] */
function chests(dungeon) {
  const out = [];
  for (const room of dungeon.plan.rooms()) {
    if (!dungeon.built(room)) continue;
    const { x0, x1, y0, y1, z0, z1 } = boxOf(dungeon.index, room);
    for (const { x, y, z } of dungeon.dimension.getBlocks(new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()) {
      if (!out.some(c => c[0] === x && c[1] === y && c[2] === z)) out.push([x, y, z, inside(dungeon.dimension.getBlock({ x, y, z }).getComponent("minecraft:inventory").container)]);
    }
  }
  return out;
}
const gates = { A: "forge", B: "nest", C: "ice", D: "tomb", E: "sunken" }, spotOf = key => ({ x: YARD.x + 12 * Object.keys(gates).indexOf(key), y: YARD.y, z: YARD.z });

async function main() {
  const dimension = world.getDimension("overworld");
  emit("world_mode", { mode: "standard" });
  for (const rule of ["domobspawning false", "doweathercycle false", "dofiretick false", "mobgriefing false"]) dimension.runCommand(`gamerule ${rule}`);
  dimension.runCommand(`tickingarea add circle ${YARD.x + 24} 0 ${YARD.z} 3 nachlass true`);
  for (let i = 0; i < 200 && ![[-10, -14], [58, -14], [-10, 14], [58, 14]].every(([x, z]) => dimension.getBlock({ x: YARD.x + x, y: 149, z: YARD.z + z })); i++) await wait(10);
  dimension.runCommand(`fill ${YARD.x - 10} 149 ${YARD.z - 14} ${YARD.x + 58} 149 ${YARD.z + 14} stone`);
  dimension.runCommand(`fill ${YARD.x - 10} 150 ${YARD.z - 14} ${YARD.x + 58} 156 ${YARD.z + 14} air`);
  for (const [key, theme] of Object.entries(gates)) {
    const { x, y, z } = spotOf(key), door = BlockPermutation.resolve(`${MOD}dungeon_gate`, { "kaw:axis": "x", "kaw:theme": theme });
    for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 3; dy++) dimension.setBlockPermutation({ x: x + dx, y: y + dy, z }, door);
  }
  const gateOf = key => ({ d: OVER, ...spotOf(key), axis: "x" }), front = (key, side = 0) => ({ x: spotOf(key).x + 0.5 + side, y: YARD.y, z: YARD.z - 3.5 });
  // Was Manuel vor den Schlünden auswürfelte: vor dem ersten Stufe 2, vor dem dritten Stufe 3 – durch den ist noch niemand gegangen
  choose(gateOf("A"), 2);
  choose(gateOf("C"), 3);
  const dungeons = {
    A: create({ gate: gateOf("A"), theme: DungeonTheme.FORGE, seed: 1174, banes: [DungeonBane.CARTOGRAPHER], stage: choice(gateOf("A")) }),
    B: create({ gate: gateOf("B"), theme: DungeonTheme.NEST, seed: 477, banes: [DungeonBane.LOOT_FOR_ALL, DungeonBane.BLOOD_BOND], stage: 0 }),
    D: create({ gate: gateOf("D"), theme: DungeonTheme.TOMB, seed: 269, banes: [DungeonBane.CAT_EYES], stage: 1 }),
  };
  // Vor dem fünften wartet er noch darauf, dass jemand seinen Würfel wirft
  attend(rootOf(dimension, spotOf("E")));
  await wait(5);
  // (Ungeheuer in der Nähe schöben ihn herum; die übrigen bleiben, wie sie sind)
  system.runInterval(() => {
    for (const player of world.getAllPlayers()) {
      if (!player.isValid || !player.dimension.id.includes("dungeon")) continue;
      for (const mob of player.dimension.getEntities({ location: player.location, maxDistance: 14, tags: ["kaw_dungeon_mob"] })) mob.remove();
    }
  }, 5);
  const through = async (key, ...players) => {
    players.forEach((player, i) => player.teleport({ x: spotOf(key).x + 0.5 - i, y: YARD.y, z: YARD.z + 0.3 }));
    for (let i = 0; i < 160 && !players.every(player => dungeons[key].contains(player)); i++) await wait(10);
    if (!players.every(player => dungeons[key].contains(player))) throw new Error(`Schlund ${key}: nicht alle sind drin`);
    await wait(60);
  };
  const dora = await person("Dora", front("A")), emil = await person("Emil", front("B")), frida = await person("Frida", front("B", -1)), gerd = await person("Gerd", front("D")), hans = await person("Hans", front("B", 3));
  say(`Kennungen ${[dora, emil, frida, gerd, hans].map(p => p.id).join(" ")}`);

  await step("hund", async () => {
    const hound = giveBeast(dora, "bloodhound");
    hound.nameTag = "Bruno";
    await wait(10);
    return [hound.id, hound.typeId];
  });
  // ---- Dora: tief in Stufe 2, eine Truhe geöffnet, Beute in der Tasche
  await step("dora", async () => {
    await through("A", dora);
    const dungeon = dungeons.A, room = dungeon.plan.rooms().find(r => r.floor === 0 && r.kind === Kind.TREASURE);
    await prepareRoom(dungeon, room);
    dora.teleport(middle(dungeon, room));
    await wait(100);
    const all = chests(dungeon), full = all.filter(([, , , words]) => words.some(Boolean));
    if (full.length < 3) throw new Error(`nur ${full.length} Truhen mit Inhalt`);
    const [x, y, z] = full[0], block = dungeon.dimension.getBlock({ x, y, z });
    open(dora, block, undefined, fn => fn());
    await wait(3);
    const box = block.getComponent("minecraft:inventory").container, slot = inside(box).findIndex(Boolean);
    bag(dora).setItem(5, box.getItem(slot));
    box.setItem(slot);
    await wait(10);
    return { room: room.id, opened: [x, y, z], took: word(bag(dora).getItem(5)) };
  });
  // ---- Emil und Frida: zu zweit in der Halle des ersten Wächters, das Gitter ist zu, er blutet schon
  await step("paar", async () => {
    await through("B", emil, frida);
    const dungeon = dungeons.B, hall = dungeon.plan.lair(0), at = middle(dungeon, hall);
    await prepareRoom(dungeon, hall);
    emil.teleport({ ...at, x: at.x - 2 });
    frida.teleport({ ...at, x: at.x + 2 });
    for (let i = 0; i < 60 && !(dungeon.locked(0) && guardians(dungeon, 0).length); i++) await wait(10);
    const [warden] = guardians(dungeon, 0);
    if (!warden) throw new Error("kein Wächter");
    await wait(60);
    warden.applyDamage(40, { cause: "entityAttack", damagingEntity: emil });
    await wait(20);
    const life = warden.getComponent("minecraft:health");
    return { hall: hall.id, id: warden.id, type: warden.typeId, locked: dungeon.locked(0), share: life.currentValue / life.effectiveMax };
  });
  // ---- Hans sieht den beiden zu
  await step("hans", async () => {
    if (!begin(hans, dungeons.B)) throw new Error("Hans sieht nicht zu");
    await wait(30);
    return [hans.getGameMode(), hans.dimension.id];
  });
  // ---- Gerd: Der Endgegner ist gefallen, der Dungeon stürzt in zehn Minuten ein
  await step("gerd", async () => {
    await through("D", gerd);
    fallen(dungeons.D, dungeons.D.plan.floors - 1);
    return { doom: dungeons.D.data.doom };
  });

  // ---------------------------------------------------------------------------------------------- Gepäck in Fässer, Eigenschaften in die Welt
  await wait(40);
  facts.dungeons = Object.fromEntries(Object.entries(dungeons).map(([key, d]) => [key, { n: d.index, seed: d.seed, theme: d.theme.id(), stage: d.mastery, banes: d.data.banes, imprint: imprint(d), chests: chests(d),
    built: d.plan.rooms().filter(room => d.built(room)).map(room => room.id), awake: d.plan.rooms().filter(room => d.awake(room)).map(room => room.id), open: d.data.open,
    mobs: d.dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).filter(mob => d.contains(mob)).length }]));
  facts.gates = Object.fromEntries(Object.keys(gates).map(key => [key, [spotOf(key), gates[key]]]));
  const people = {};
  [dora, emil, frida, gerd, hans].forEach((me, i) => {
    const at = { x: YARD.x - 8 + 3 * i, y: YARD.y, z: YARD.z + 10 }, boxes = [0, 1].map(n => {
      const block = dimension.getBlock({ ...at, x: at.x + n });
      block.setPermutation(BlockPermutation.resolve("minecraft:barrel"));
      return block.getComponent("minecraft:inventory").container;
    });
    const words = {}, props = Object.fromEntries(me.getDynamicPropertyIds().map(id => [id, me.getDynamicProperty(id)])), box = bag(me), { x, y, z } = me.location;
    (facts.orte ??= {})[me.name] = { x, y, z, dimension: me.dimension.id };
    for (let slot = 0; slot < box.size; slot++) {
      const stack = box.getItem(slot);
      if (!stack) continue;
      words[slot] = word(stack);
      boxes[slot < 27 ? 0 : 1].setItem(slot % 27, stack);
    }
    SLOTS.forEach((slot, n) => {
      const stack = gear(me).getEquipment(slot);
      if (!stack) return;
      words[slot] = word(stack);
      boxes[1].setItem(15 + n, stack);
    });
    people[me.name] = { id: me.id, props, words, tags: me.getTags(), barrels: [0, 1].map(n => ({ ...at, x: at.x + n })) };
  });
  write(world, "kaw:nachlass_spieler", people);
  facts.manuel = dimension.getEntities({ type: `${MOD}dungeon_master` }).map(e => e.id);
  facts.gefaehrten = companionsOf(dora).map(([id, c]) => [id, c.t, c.n]);
  facts.zeit = gameTime();
  write(world, "kaw:nachlass_soll", facts);
  say(`am Ende: ${JSON.stringify(Object.fromEntries(Object.entries(facts.dungeons).map(([key, { chests: c, built, mobs }]) => [key, [c.length, built.length, mobs]])))}, ${JSON.stringify(facts.orte)}`);
  await wait(80);                                                         // was das Addon noch nicht geschrieben hat, ist nach zwei Sekunden geschrieben
  say("ENDE");
}
world.afterEvents.worldLoad.subscribe(() => system.runTimeout(() => main().catch(error => {
  console.error(`[KAW] NACHLASS bricht ab: ${error}\n${error?.stack ?? ""}`);
  say("ENDE");
}), 40));
