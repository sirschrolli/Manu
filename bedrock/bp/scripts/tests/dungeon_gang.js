// Ein Dungeon von Anfang bis Ende: hinein, Gegner erwachen, Wächter sperren ein und fallen, hinab bis zum Endgegner, Schatzkammer, heim.
import { system } from "@minecraft/server";
import { on } from "../core/bus.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../dungeon/generated/plan.js";
import { DungeonBuilder } from "../dungeon/generated/rooms.js";
import { guardians } from "../dungeon/lairs.js";
import { marked } from "../dungeon/loot.js";
import { travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { cost } from "../dungeon/work.js";
import { probe } from "./lib/probe.js";

/** Samen mit drei Ebenen (der Turm hat fünf), jede Art eine andere Bauform: Irrgarten, Höhlen, Inseln, Ring, Palast, Netz, Turm, Zitadelle. */
export const SEEDS = { crypt: 195, forge: 1174, ice: 808, sunken: 1087, tomb: 269, nest: 477, fungal: 144, clockwork: 620 };
const until = async (what, ticks = 400) => {
  for (let i = 0; i < ticks; i += 5) {
    if (await what()) return true;
    await system.waitTicks(5);
  }
  return false;
};
const middle = (dungeon, room, up = 0) => {
  const { corner } = dungeon;
  return { x: corner.x + (room.i0 + room.i1 + 1) * 7 + 0.5, y: DungeonRealm.floorY(room.floor) + up, z: corner.z + (room.j0 + room.j1 + 1) * 7 + 0.5 };
};

probe("Dungeon von Anfang bis Ende", async ({ ok, equal, player, at, wait }) => {
  const { me } = await player();
  me.addEffect("resistance", 200000, { amplifier: 4, showParticles: false });
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: SEEDS.crypt, banes: [DungeonBane.CAT_EYES] }), { plan } = dungeon, home = { ...me.location };
  const told = [];
  on("dungeon_entered", e => told.push(`entered ${e.theme} ${e.tier}`));
  on("dungeon_cleared", e => told.push(`cleared ${e.floors}`));
  Object.assign(cost, { step: 0, name: "", tick: 0, ticks: 0, sum: 0 });
  const t0 = Date.now();
  await travel(me, dungeon, { d: "minecraft:overworld", ...home, yaw: 90 });
  ok(dungeon.contains(me), `nicht angekommen (${me.dimension.id})`);
  console.warn(`[KAW] Ankunft nach ${((Date.now() - t0) / 1000).toFixed(1)} s, ${plan.shape} ${plan.grid}², ${plan.floors} Ebenen; längster Schritt ${cost.step} ms (${cost.name})`);
  await wait(20);
  const under = me.dimension.getBlock({ ...me.location, y: me.location.y - 0.5 });
  ok(under && !under.isAir, "steht nicht auf festem Boden");
  equal(me.dimension.getSkyLightLevel(me.location), 0, "Himmelslicht in der Ankunft");
  ok(await until(() => dungeon.data.built.reduce((n, w) => n + (w >>> 0).toString(2).replaceAll("0", "").length, 0) > 20, 600), "der Bau geht nicht weiter");
  for (let floor = 0; floor < plan.floors; floor++) {
    const lair = plan.lair(floor), last = floor === plan.floors - 1, spot = plan.bossDoor(floor);
    // vor das Tor der Halle: von dort aus entsteht sie
    me.teleport({ ...DungeonRealm.cellCenter(dungeon.index, floor, spot.i, spot.j), y: DungeonRealm.floorY(floor) });
    ok(await until(() => dungeon.built(lair), 900), `Ebene ${floor}: Die Halle entsteht nicht`);
    me.teleport(middle(dungeon, lair, 0.2));
    ok(await until(() => guardians(dungeon, floor).length === 1), `Ebene ${floor}: ${guardians(dungeon, floor).length} Wächter`);
    const [guardian] = guardians(dungeon, floor);
    ok(await until(() => dungeon.locked(floor), 100), `Ebene ${floor}: Das Gitter fällt nicht`);
    const bars = DungeonBuilder.bossDoorBars(plan, dungeon.index, floor);
    ok(bars.every(b => me.dimension.getBlock(b)?.typeId === "minecraft:iron_bars"), `Ebene ${floor}: Tor nicht vergittert`);
    const life = guardian?.getComponent("minecraft:health");
    console.warn(`[KAW] Ebene ${floor}: ${guardian?.typeId} mit ${life?.effectiveMax} Leben (Faktor ${dungeon.data.guards[floor].health.toFixed(2)})`);
    guardian?.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
    ok(await until(() => dungeon.open(floor), 300), `Ebene ${floor}: Das Gitter zur Treppe öffnet sich nicht`);
    const gate = DungeonBuilder.gateBars(plan, dungeon.index, floor);
    ok(await until(() => gate.every(b => me.dimension.getBlock(b)?.isAir), 600), `Ebene ${floor}: Gitter steht noch`);
    ok(await until(() => bars.every(b => me.dimension.getBlock(b)?.isAir), 60), `Ebene ${floor}: Tor noch vergittert`);
    if (!last) ok(dungeon.built(plan.entry(floor + 1)), `Ebene ${floor + 1}: Der Fuß der Treppe fehlt`);
  }
  equal(told, ["entered crypt 0", `cleared ${plan.floors}`], "Ansagen");
  // Schatzkammer: Truhen gefüllt und gezeichnet, das helle Tor führt heim
  const vault = plan.first(Kind.VAULT);
  me.teleport(middle(dungeon, vault, 0.2));
  ok(await until(() => dungeon.built(vault), 600), "Schatzkammer fehlt");
  const found = [];
  let exit;
  const { corner } = dungeon;
  for (let x = vault.i0 * 14; x <= vault.i0 * 14 + 14; x++) for (let z = vault.j0 * 14; z <= vault.j0 * 14 + 14; z++) for (let y = 0; y < 5; y++) {
    const block = me.dimension.getBlock({ x: corner.x + x, y: DungeonRealm.floorY(vault.floor) + y, z: corner.z + z });
    if (block?.typeId === "minecraft:chest") found.push(block.getComponent("minecraft:inventory").container);
    if (block?.typeId === "kingdomsatwar:dungeon_exit") exit ??= block.location;
  }
  ok(found.length >= 1, "keine Truhe in der Schatzkammer");
  for (const container of found) {
    const stacks = Array.from({ length: container.size }, (_, i) => container.getItem(i)).filter(s => s);
    ok(stacks.length > 0 && stacks.every(marked), `Truhe: ${stacks.length} Stücke, gezeichnet ${stacks.filter(marked).length}`);
  }
  const loot = found[0]?.getItem(Array.from({ length: 27 }, (_, i) => i).find(i => found[0].getItem(i)));
  if (loot) me.getComponent("minecraft:inventory").container.setItem(3, loot);
  await wait(45);
  ok(exit, "kein helles Tor");
  if (exit) me.teleport({ x: exit.x + 0.5, y: exit.y, z: exit.z + 0.5 });
  ok(await until(() => me.dimension.id === "minecraft:overworld", 200), "das Tor führt nicht heim");
  await wait(10);
  ok(Math.hypot(me.location.x - home.x, me.location.z - home.z) < 1.5, `nicht am alten Ort: ${me.location.x.toFixed(1)} ${me.location.z.toFixed(1)}`);
  const mine = me.getComponent("minecraft:inventory").container.getItem(3);
  ok(mine && !marked(mine), "die Beute gehört ihm nicht");
  console.warn(`[KAW] längster Schritt ${cost.step} ms (${cost.name}), längster Tick ${cost.tick} ms, im Mittel ${(cost.sum / cost.ticks).toFixed(1)} ms`);
  forget(dungeon);
}, { seconds: 150 });
