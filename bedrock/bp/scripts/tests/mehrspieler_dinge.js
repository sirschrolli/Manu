// Zwei Spieler greifen im selben Augenblick nach demselben: Händler, Baustelle, Söldner, Steckbrief, Bosshort, Dungeonschlund. Nichts gibt es doppelt, niemand
// zahlt für nichts, und wer zu spät kommt, behält, was er in der Hand hält. Dazu, wer in einer Siedlung was darf – auch in einem Fenster, das noch offen steht.
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { allBosses } from "../boss/core/index.js";
import { touch } from "../boss/welten/lairs.js";
import { on } from "../core/bus.js";
import { count, give, total } from "../core/coins.js";
import { decides } from "../core/menu.js";
import { mayAdmin } from "../core/admin.js";
import { openTrade, shop } from "../core/trade.js";
import { enter, sendHome } from "../dungeon/passage.js";
import { allDungeons, forget } from "../dungeon/record.js";
import { resetGroups } from "../story/group.js";
import { cancelSite, startSite } from "../town/sites.js";
import { rules, save } from "../town/state.js";
import { hire as hireCitizen, openTown } from "../town/windows.js";
import { gangs, offers, store as bounties, take } from "../war/bounty/gangs.js";
import { plunder } from "../war/bounty/pirates.js";
import { spawnMercenary } from "../war/army/mercenaries.js";
import { hire } from "../war/army/windows.js";
import { menOf, strike } from "../war/army/roster.js";
import { until } from "./lib/dungeon.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

const bag = player => player.getComponent("minecraft:inventory").container, OWN = "kingdomsatwar:";
const hold = (player, stack) => {
  bag(player).setItem(player.selectedSlotIndex, stack);
};
const held = player => bag(player).getItem(player.selectedSlotIndex);
/** Was in einem Fenster zur Wahl steht, als Text zum Suchen. */
const row = (window, piece) => window.buttons.findIndex(button => JSON.stringify(button).includes(piece));

probe("Mehrspieler: am selben Ding", async ({ ok, equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 1.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Bert", at: { x: at.x - 1.5, y: at.y, z: at.z + 0.5 } });
  for (const me of [anna, bert]) {
    bag(me).clearAll();
    me.selectedSlotIndex = 0;
  }

  // Der Händler: Während Annas Schieber noch auf sechzehn steht, handelt Bert schon zehnmal
  const trader = dimension.spawnEntity("minecraft:villager_v2", { x: at.x + 0.5, y: at.y, z: at.z + 2.5 });
  await wait(5);
  const goods = [{ get: ["minecraft:apple", 1], pay: 2 }], options = { kind: "probe", offers: goods, title: "Probe", voices: {} };
  give(anna, 500, "probe");
  give(bert, 500, "probe");
  const purse = [total(anna), total(bert)];
  let windows = 0;
  decides(anna, window => {
    windows++;
    if (windows === 1) return 0;
    if (windows === 2) {
      trader.setDynamicProperty("kaw:trades", JSON.stringify({ n: 10, until: 0 }));                            // (Bert, inzwischen)
      return [16];
    }
    return window.buttons.length - 1;
  });
  await openTrade(anna, trader, options);
  equal([count(anna, "minecraft:apple"), shop(trader).wait > 0], [6, true], "Von sechzehn Äpfeln gibt es noch sechs, dann macht er Pause");
  ok(purse[0] - total(anna) <= 6 * 4 && purse[0] > total(anna), `Sie bezahlt nur, was sie bekam (${purse[0] - total(anna)})`);
  trader.remove();

  // Die Baustelle: Zwei Regenten brechen sie zugleich ab – erstattet wird einmal
  const town = newTown(anna, dimension, { x: at.x + 8, y: at.y, z: at.z + 8 });
  town.rulers.push({ id: bert.id, name: "Bert" });
  save();
  const site = startSite(town, { type: "house", d: 0, r: 0, at: [at.x - 10, at.y, at.z - 12] }), before = [total(anna), total(bert)];
  const results = [cancelSite(anna, town, site), cancelSite(bert, town, site)];
  ok(results[0] && results[1] === undefined && total(anna) > before[0] && total(bert) === before[1], `Zweimal abgebrochen: ${results}, ${total(anna) - before[0]} und ${total(bert) - before[1]} zurück`);

  // Wer darf was: Bert regiert mit, dann setzt Anna ihn ab, während sein Fenster noch offen steht
  equal([rules(town, anna.id), rules(town, bert.id), mayAdmin(bert)], [true, true, false], "Herrin und Mitregent; Spielleiter ist im Überleben niemand");
  const mood = town.rule.tax;
  let steps = 0;
  decides(bert, window => {
    steps++;
    const next = row(window, "tab.reign");
    if (next >= 0) return next;
    const taxes = row(window, "reign.taxes");
    if (taxes >= 0) return taxes;
    if (row(window, "reign.kingdomsatwar.tax.") >= 0) {
      town.rulers = [];                                                                                    // (Anna, inzwischen)
      return window.buttons.findIndex(button => /tax\.(heavy|crushing|high|oppressive)/.test(JSON.stringify(button)));
    }
    return window.buttons.length - 1;
  });
  await Promise.race([openTown(bert, town), wait(200)]);
  ok(steps >= 3, `Er kam bis zu den Steuern (${steps} Fenster)`);
  equal([rules(town, bert.id), town.rule.tax], [false, mood], "Abgesetzt ändert er nichts mehr, auch nicht im offenen Fenster");
  equal(hireCitizen(bert, town, "farmer"), "not_owner", "… und wirbt niemanden an");
  answers(bert, []);
  endTown?.(town, dimension);

  // Ein Söldner, zwei Dienstherren
  const board = { x: at.x + 4, y: at.y, z: at.z - 8 }, man = spawnMercenary(dimension, board, { x: at.x + 0.5, y: at.y, z: at.z - 4.5 }, "swordsman", 0);
  await wait(5);
  if (ok(man, "kein Söldner")) {
    const money = total(bert), took = [hire(anna, man), hire(bert, man)];
    equal([took, menOf(anna.id).length, menOf(bert.id).length, total(bert)], [["hired", "not_here"], 1, 0, money], "Er dient, wer zuerst zahlt; der andere zahlt nichts");
    for (const me of menOf(anna.id)) strike(me);
    man.entity.remove();
  }

  // Ein Steckbrief, zwei Jäger
  const wanted = { x: 40000, y: 70, z: 40000 }, offer = offers(dimension, wanted)[0], known = gangs().length;
  if (ok(offer, "keine Steckbriefe")) {
    const first = take(anna, wanted, offer), second = take(bert, wanted, offer);
    ok(first && !second && gangs().length === known + 1, "Den Steckbrief bekommt nur, wer zuerst greift");
    if (first) delete bounties.data.gangs[first.id];
  }

  // Ein Hort, zwei Gaben: Der Feenstaub weckt Noctua einmal, der zweite behält seinen
  const cocoon = { x: at.x + 0, y: at.y + 6, z: at.z - 12 };
  dimension.setBlockType(cocoon, `${OWN}moth_cocoon`);
  await wait(15);
  for (const me of [anna, bert]) {
    me.teleport({ x: cocoon.x + 0.5, y: at.y, z: cocoon.z + 3.5 });
    hold(me, new ItemStack(`${OWN}fae_dust`, 1));
  }
  await wait(3);
  const core = dimension.getBlock(cocoon);
  touch(core, anna);
  touch(core, bert);
  await wait(10);
  const moths = allBosses().filter(boss => boss.id === `${OWN}moth_queen`);
  equal([moths.length, held(anna)?.typeId, held(bert)?.typeId], [1, undefined, `${OWN}fae_dust`], "Eine Noctua, und Berts Feenstaub liegt noch in seiner Hand");
  moths.forEach(boss => boss.leave());
  dimension.setBlockType(cocoon, "minecraft:air");
  for (const me of [anna, bert]) me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 90 });

probe("Mehrspieler: der Schatz der Piraten", async ({ equal, player, at, wait }) => {
  const { me: anna } = await player({ name: "Anna", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Bert", at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } });
  const won = [], isle = { id: `probe ${system.currentTick}`, kind: "treasure_isle" };
  on("feat", ({ player: who, id }) => id === "adventure/pirate_treasure" && won.push(who.name));
  equal([plunder(bert, isle), plunder(anna, isle), plunder(bert, isle), plunder(anna, { id: "Bucht", kind: "pirate_cove" })], [true, false, false, false], "Nur wer die Truhe als Erster öffnet");
  await wait(2);
  equal(won, ["Bert"], "bekommt den Fortschritt");
});

probe("Mehrspieler: zugleich durch den Schlund", async ({ ok, equal, player, dimension: over, at, wait }) => {
  resetGroups();
  const x = Math.floor(at.x) - 6, y = Math.floor(at.y), z = Math.floor(at.z), door = BlockPermutation.resolve(`${OWN}dungeon_gate`, { "kaw:axis": "x", "kaw:theme": "nest" });
  const all = [];
  for (const [i, name] of ["Anna", "Bert", "Cora"].entries()) all.push((await player({ name, at: { x: at.x - 1.5 + i * 2, y: at.y, z: at.z - 4.5 } })).me);
  for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockPermutation({ x: x + dx, y: y + dy, z }, door);
  const gate = { d: over.id, x, y, z, axis: "x", theme: "nest" }, here = () => allDungeons().filter(one => one.data.gate && one.data.gate.x === x && one.data.gate.z === z);
  await wait(45);                                                     // (sonst gälte er gerade als hindurchgegangen)
  await Promise.all(all.map(me => enter(me, gate)));
  const [dungeon, more] = here();
  ok(dungeon && !more, `Hinter einem Schlund liegt ein Dungeon (${here().length})`);
  if (dungeon) {
    equal(all.map(me => dungeon.contains(me)), [true, true, true], "alle drei im selben");
    const homes = all.map(me => dungeon.returnOf(me));
    ok(homes.every(Boolean), "jeder findet heim");
    for (const me of all) sendHome(me, dungeon);
    await until(() => all.every(me => me.dimension.id === over.id), 200);
    ok(all.every(me => me.dimension.id === over.id), "alle wieder draußen");
    here().forEach(forget);
  }
  for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockType({ x: x + dx, y: y + dy, z }, "minecraft:air");
}, { seconds: 90 });
