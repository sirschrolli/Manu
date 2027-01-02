// Wer mitten in etwas die Welt verlässt und später wiederkommt: Gruppe, Auftrag, Gepäck, Zubehör und Held sind noch da, nichts ist doppelt, keine Taste bleibt
// gesperrt; aus einer Kampfwelt oder einem Dungeon, der inzwischen vorbei ist, findet er heim. (Wie ein Probenspieler wiederkommt: lib/wieder.js.)
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { hurt } from "../core/combat.js";
import { marked } from "../core/screen.js";
import { watchTexts } from "../core/text.js";
import { bossIn, fightOf, fights, inArena, startArena, summonBoss } from "../boss/core/index.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { close } from "../dungeon/collapse.js";
import { sendHome, travel } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { begin as watch, watching } from "../dungeon/watch.js";
import { hero, save } from "../hero/state.js";
import { accept, invite, partyOf, reindex, resetGroups } from "../story/group.js";
import { isDown } from "../story/downed.js";
import { log, resetQuests, roll, take, TEMPLATES } from "../story/quests.js";
import { asleep, bedDown } from "../war/camp/bed.js";
import { tentsNear } from "../war/camp/camp.js";
import { until } from "./lib/dungeon.js";
import { steel } from "./lib/boss.js";
import { answers, probe } from "./lib/probe.js";
import { away, locked } from "./lib/wieder.js";

const bag = player => player.getComponent("minecraft:inventory").container;
const content = player => Array.from({ length: bag(player).size }, (_, i) => bag(player).getItem(i)).filter(stack => stack && stack.typeId !== "kingdomsatwar:chronicle").map(stack => `${stack.typeId.replace(/^\w+:/, "")}*${stack.amount}`).sort();
/** Die Chronik hat jeder, und jeder genau eine. */
const books = player => Array.from({ length: bag(player).size }, (_, i) => bag(player).getItem(i)).filter(stack => stack?.typeId === "kingdomsatwar:chronicle").length;
const respawn = name => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name, action: "respawn", args: [] }));
const life = entity => entity.getComponent("minecraft:health").currentValue;

probe("Mehrspieler: fort und zurück", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  let { me: bert } = await player({ name: "Bert", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  resetQuests(bert);
  answers(bert, []);
  invite(anna, bert);
  await wait(4);
  accept(bert, anna.id);
  const hunt = roll(TEMPLATES.find(one => one.target));
  take(bert, hunt);
  log(bert).active[0].progress = 1;
  bag(bert).setItem(0, new ItemStack("minecraft:diamond", 3));
  bag(bert).setItem(8, new ItemStack("kingdomsatwar:bronze_coin", 40));
  bert.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("minecraft:iron_chestplate"));
  await wait(60);                                   // (was er eben bekam, bringt ihm Fortschritte und die Erfahrung dafür)
  hero(bert).xp = 777;
  save(bert);
  const had = content(bert), old = bert.id;

  // Er geht, bleibt eine Weile fort und kommt wieder: Alles gehört noch ihm, und zwar genau einmal
  bert = await away(bert, async () => {
    await wait(30);
    ok(JSON.stringify(marked(anna, "kaw:gruppe") ?? "").includes("offline"), "Solange er fort ist, steht er bei Anna als „nicht da“");
  }, { memory: reindex });
  await wait(45);
  ok(bert.id !== old, "neue Kennung");
  equal([content(bert), books(bert)], [had, 1], "Gepäck und genau eine Chronik");
  equal(bert.getComponent("minecraft:equippable").getEquipment("Chest")?.typeId, "minecraft:iron_chestplate", "Rüstung");
  equal([hero(bert).xp, partyOf(bert)?.members.map(member => member.name), log(bert).active.map(quest => [quest.id, quest.progress])], [777, ["Anna", "Bert"], [[hunt.id, 1]]], "Held, Gruppe, Auftrag");
  equal(locked(bert), [], "keine Taste gesperrt");
  ok(JSON.stringify(marked(bert, "kaw:gruppe") ?? "").includes("Anna") && !JSON.stringify(marked(anna, "kaw:gruppe") ?? "").includes("offline"), "Beide sehen einander wieder am Bildrand");

  // Im Zelt eingeschlafen und fort
  const base = { x: at.x + 6, y: at.y, z: at.z + 6 };
  for (const [part, z] of [0, 1].entries()) dimension.setBlockPermutation({ x: base.x, y: base.y, z: base.z - z }, BlockPermutation.resolve("kingdomsatwar:tent", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": part }));
  await wait(100);
  world.setTimeOfDay(15000);
  bert.teleport({ x: base.x + 2.5, y: at.y, z: base.z + 0.5 });
  await wait(5);
  const tent = tentsNear(dimension, bert.location)[0];
  if (ok(tent, "kein Zelt")) {
    bedDown(bert, tent);
    await wait(10);
    ok(asleep(bert) && locked(bert).length > 0, "Er liegt im Zelt und ist festgehalten");
    bert = await away(bert, () => wait(20), { memory: reindex });
    await wait(20);
    equal([asleep(bert), locked(bert)], [false, []], "Zurück aus dem Zelt: wach, und nichts ist gesperrt");
    equal(tent.player, undefined, "Das Zelt ist wieder frei");
  }
  world.setTimeOfDay(6000);
  for (const z of [0, 1]) dimension.setBlockType({ x: base.x, y: base.y, z: base.z - z }, "minecraft:air");

  // Am Boden liegend fort: Dem Tod entkommt er so nicht, und er kriecht danach nicht weiter
  bert.teleport({ x: at.x + 3.5, y: at.y, z: at.z + 0.5 });
  await wait(5);
  hurt(bert, 1000, undefined, "magic");
  await wait(5);
  ok(isDown(bert), "Er liegt am Boden");
  bert = await away(bert, () => wait(20), { memory: reindex });
  await wait(50);
  equal([isDown(bert), life(bert) <= 0], [false, true], "Beim Wiederkommen stirbt er");
  respawn("Bert");
  await wait(20);
  equal([life(bert) > 0, locked(bert)], [true, []], "danach steht er wieder auf beiden Beinen");
}, { seconds: 90 });

probe("Mehrspieler: Kampfwelt verlassen", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE übersprungen: Die Bühnen fehlen im Paket");
  resetGroups();
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } });
  let { me: bert } = await player({ name: "Bert", at: { x: at.x - 2.5, y: at.y, z: at.z + 0.5 } }), { me: cora } = await player({ name: "Cora", at: { x: at.x + 0.5, y: at.y, z: at.z + 9.5 } });
  for (const me of [anna, bert, cora]) {
    steel(me).heal();
    bag(me).setItem(0, new ItemStack("minecraft:cobblestone", 5));
  }
  const enemy = (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true }), home = me => Math.hypot(me.location.x - at.x, me.location.z - at.z) < 14 && me.dimension.id === "minecraft:overworld";
  const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: 11 }, players: [anna, bert], boss: enemy });
  if (!ok(fight, "kein Kampf")) return;
  await wait(30);
  // Er geht, während der Kampf läuft, und kommt zurück, solange er noch läuft
  bert = await away(bert, () => wait(40));
  await wait(30);
  ok(fights().includes(fight) && fightOf(bert) === fight && inArena(bert, fight), `Der Kampf läuft noch: Er steht wieder darin (${bert.dimension.id})`);
  equal(content(bert), ["cobblestone*5"], "mit allem, was er hatte");
  // Er geht noch einmal; inzwischen gewinnt Anna
  bert = await away(bert, async () => {
    const boss = bossIn(fight);
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    for (let i = 0; i < 20 && boss.valid && boss.state !== "dying"; i++) {
      hurt(boss.entity, 1e5, anna);
      await wait(12);
    }
    for (let i = 0; i < 120 && fightOf(anna); i++) await wait(5);
    ok(home(anna), "Anna ist nach dem Sieg daheim");
  });
  await wait(40);
  ok(home(bert), `Der Kampf ist vorbei: Er findet heim (${bert.dimension.id} ${JSON.stringify(bert.location)})`);
  equal([content(bert), bert.getGameMode(), locked(bert)], [["cobblestone*5"], "Survival", []], "ohne etwas zu verlieren");
  // Der Letzte geht: Der Kampf geht verloren, niemand bleibt darin gefangen
  const lonely = await startArena({ world: "arcane_sphere", stage: "ice", dimension, focus: at, lair: { probe: 12 }, players: [cora], boss: enemy });
  await wait(20);
  cora = await away(cora, async () => {
    if (lonely) lonely.empty = 1190;
    for (let i = 0; i < 60 && fights().length; i++) await wait(5);
    equal(fights().length, 0, "Niemand mehr da: Der Kampf endet von selbst");
  });
  await wait(40);
  ok(home(cora), `Auch sie findet heim (${cora.dimension.id})`);
  equal(content(cora), ["cobblestone*5"], "Cora verliert nichts");
}, { seconds: 150 });

probe("Mehrspieler: Dungeon verlassen", async ({ ok, equal, player, dimension: over, at, wait }) => {
  resetGroups();
  const x = Math.floor(at.x) - 6, y = Math.floor(at.y), z = Math.floor(at.z), door = BlockPermutation.resolve("kingdomsatwar:dungeon_gate", { "kaw:axis": "x", "kaw:theme": "nest" });
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 2.5, y: at.y, z: at.z - 4.5 } });
  let { me: bert } = await player({ name: "Bert", at: { x: at.x + 4.5, y: at.y, z: at.z - 4.5 } });
  for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockPermutation({ x: x + dx, y: y + dy, z }, door);
  const dungeon = create({ gate: { d: over.id, x, y, z, axis: "x" }, theme: DungeonTheme.NEST, seed: 9, banes: [DungeonBane.CAT_EYES], stage: 0 }), home = { d: over.id, x: x + 0.5, y, z: z - 2.5, yaw: 0 };
  const sweeper = system.runInterval(() => dungeon.dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).forEach(mob => mob.remove()), 5), out = me => me.dimension.id === over.id;
  try {
    bag(bert).setItem(0, new ItemStack("minecraft:cobblestone", 5));
    await Promise.all([anna, bert].map(p => travel(p, dungeon, home)));
    if (!ok(dungeon.contains(anna) && dungeon.contains(bert), "nicht beide angekommen")) return;
    // Er geht drinnen und kommt drinnen zurück
    bert = await away(bert, () => wait(40));
    await wait(30);
    ok(dungeon.contains(bert) && dungeon.returnOf(bert), `Der Dungeon steht noch: Er ist wieder darin und findet den Weg heim (${bert.dimension.id})`);
    equal(content(bert), ["cobblestone*5"], "mit allem, was er hatte");
    // Beim Zusehen gegangen: Beim Wiederkommen steht er draußen und spielt wieder
    sendHome(bert, dungeon);
    await until(() => out(bert), 200);
    ok(watch(bert, dungeon), "Er sieht Anna zu");
    await wait(20);
    equal(bert.getGameMode(), "Spectator", "als Zuschauer");
    bert = await away(bert, () => wait(20));
    await until(() => out(bert) && bert.getGameMode() === "Survival", 200);
    equal([out(bert), bert.getGameMode(), !!watching(bert)], [true, "Survival", false], "Wieder da: draußen und in seiner Spielart");
    // Allein in eine Falle: Er stirbt dort einen Augenblick später – und trotzdem lesen alle, woran
    await travel(bert, dungeon, home);
    await until(() => dungeon.contains(bert), 200);
    sendHome(anna, dungeon);
    await until(() => out(anna), 200);
    const said = [];
    watchTexts((who, kind, text) => kind === "chat" && JSON.stringify(text).includes("death.attack.kingdomsatwar") && said.push(`${who.name}: ${/kingdomsatwar\.(\w+)/.exec(JSON.stringify(text))[1]}`));
    hurt(bert, 1000, undefined, "contact", { death: "dungeon_trap" });
    await until(() => said.length, 60);
    watchTexts(undefined);
    equal(said.sort(), ["Anna: dungeon_trap", "Bert: dungeon_trap"], "In der Falle gestorben: Alle lesen es");
    await wait(4);
    if (life(bert) <= 0) respawn("Bert");
    await until(() => life(bert) > 0 && out(bert), 300);
    await travel(anna, dungeon, home);
    await until(() => dungeon.contains(anna), 200);
    // Drinnen gegangen, inzwischen stürzt der Dungeon ein
    await wait(60);
    await travel(bert, dungeon, home);
    await until(() => dungeon.contains(bert), 200);
    bert = await away(bert, async () => {
      sendHome(anna, dungeon);
      await until(() => out(anna), 200);
      close(dungeon);
      await wait(20);
    });
    await wait(60);
    if (life(bert) <= 0) respawn("Bert");
    await until(() => out(bert), 200);
    ok(out(bert), `Der Dungeon ist verschüttet: Er bleibt nicht darin gefangen (${bert.dimension.id})`);
    equal([bert.getGameMode(), locked(bert), ask("downed", { player: bert }) ?? false], ["Survival", [], false], "und kann weiterspielen");
  } finally {
    system.clearRun(sweeper);
    for (const me of [anna, bert]) if (me.isValid && dungeon.contains(me)) sendHome(me, dungeon);
    for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockType({ x: x + dx, y: y + dy, z }, "minecraft:air");
    forget(dungeon);
  }
}, { seconds: 150 });
