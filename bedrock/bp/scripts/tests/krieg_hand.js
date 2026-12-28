// Heer und Belagerungsgeräte mit der Hand bedient, wie in Java: Ein Klick mit leerer Hand gibt dem Soldaten den nächsten Befehl, eine Münze heuert den Söldner an, der Stab schickt geduckt
// heim und entlässt; geduckt mit leerer Hand zerlegt man ein Gerät oder öffnet den Laderaum. Genau so steht es in den Beschreibungen – bis 1.0.14 öffnete sich überall ein Fenster.
import { ItemStack } from "@minecraft/server";
import { give, total as purse } from "../core/coins.js";
import { decides } from "../core/menu.js";
import { free, watchTexts } from "../core/text.js";
import { useBaton } from "../war/army/orders.js";
import { raise } from "../war/army/men.js";
import { spawnMercenary } from "../war/army/mercenaries.js";
import { menOf } from "../war/army/roster.js";
import { gearOf } from "../war/army/gear.js";
import { FOLLOW, HOLD, PATROL } from "../war/army/types.js";
import { concerns, engineOf, mayDismantle } from "../war/siege/engine.js";
import { ram } from "../war/siege/impacts.js";
import { setUp } from "../war/siege/kits.js";
import { cargo, holdOpen } from "../war/siege/wagon.js";
import { SIEGE } from "../war/siege/types.js";
import { openGroup, invite, resetGroups } from "../story/group.js";
import { answers, probe } from "./lib/probe.js";
import { listening, heard } from "./lib/hear.js";
import { endTown, newTown } from "./lib/siedlung.js";

const S = "kingdomsatwar:", hold = (me, id, amount = 1) => me.getComponent("minecraft:equippable").setEquipment("Mainhand", id && new ItemStack(id, amount));
const bag = me => me.getComponent("minecraft:inventory").container;
const has = (me, id) => Array.from({ length: bag(me).size }, (_, i) => bag(me).getItem(i)).filter(stack => stack?.typeId === id).length;

probe("Hand: Soldat und Söldner", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), read = [], last = () => read.at(-1) ?? "";
  watchTexts((who, kind, text) => who.id === me.id && kind === "bar" && read.push(JSON.stringify(text)));
  const f = raise(me, "knight", dimension, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 }), quiet = async () => {
    for (let i = 0; i < 60 && !free(me); i++) await wait(10);           // (spricht der Erzähler, gehört ihm die Zeile)
  }, tap = async () => {
    await quiet();
    await act("lookAtEntity", f.entity.id);
    await act("interactEntity", f.entity.id);
    await wait(24);                                                     // (so lange gälte eine gehaltene Taste als derselbe Druck)
  };
  await wait(10);
  hold(me);
  answers(me, []);
  const modes = [];
  for (let i = 0; i < 3; i++) {
    const from = read.length;
    await tap();
    modes.push([f.me.m, read.slice(from).some(line => line.includes(`soldier_order.${f.me.m}`)) || !free(me)]);      // (fiel ihm der Erzähler eben ins Wort?)
  }
  equal(modes, [[HOLD, true], [PATROL, true], [FOLLOW, true]], "leere Hand: der nächste Befehl, und er sagt ihn");
  me.isSneaking = true;
  await tap();
  equal([f.me.m, last().includes("soldier_status")], [FOLLOW, true], "geduckt sagt er, wie es ihm geht");
  me.isSneaking = false;
  hold(me, "minecraft:torch");
  read.length = 0;
  await tap();
  equal([f.me.m, read.filter(text => /soldier_/.test(text)).length], [FOLLOW, 0], "mit einer Fackel in der Hand geschieht nichts");
  // der Stab: wie es ihm geht; geduckt: entlassen (einmal nachgefragt), und was er von mir hatte, kommt zurück
  f.me.w = gearOf(new ItemStack("minecraft:netherite_sword"));
  hold(me, `${S}command_baton`);
  await tap();
  ok(last().includes("soldier_status"), "Stab am Soldaten: wie es ihm geht");
  me.isSneaking = true;
  answers(me, [false]);
  await tap();
  equal(menOf(me.id).length, 1, "doch nicht entlassen");
  answers(me, [true]);
  await tap();
  equal([menOf(me.id).length, f.entity.isValid, has(me, "minecraft:netherite_sword")], [0, false, 1], "entlassen, sein Schwert ist zurück");
  // geduckt in den Himmel: heim – ohne Siedlung sagt er es, mit einer gehen alle
  const men = [0, 1].map(i => raise(me, "swordsman", dimension, { x: at.x + 2 + i, y: at.y, z: at.z + 3 }));
  await wait(10);
  await act("lookAt", { x: at.x + 0.5, y: at.y + 60, z: at.z + 1 });
  await wait(10);
  await quiet();
  useBaton(me);
  await wait(10);
  equal([last().includes("garrison.no_town"), men.map(m => m.me.m)], [true, [FOLLOW, FOLLOW]], "keine Siedlung, keine Garnison");
  const town = newTown(me, dimension, { x: at.x - 8, y: at.y, z: at.z - 8 });
  try {
    await quiet();
    useBaton(me);
    await wait(10);
    equal([last().includes("garrison.sent_home"), men.map(m => [m.me.m, !!m.me.ca])], [true, [[PATROL, false], [PATROL, false]]], "geduckt in den Himmel: heim in die Garnison");
  } finally {
    endTown(town);
  }
  me.isSneaking = false;
  men.forEach(m => m.entity.isValid && m.entity.remove());
  // ein Söldner: ohne Münze nennt er seinen Sold, mit einer tritt er in den Dienst
  const board = { x: at.x + 6, y: at.y, z: at.z }, man = spawnMercenary(dimension, board, { x: at.x + 4.5, y: at.y, z: at.z + 0.5 }, "archer", 0), speak = async () => {
    await quiet();
    await act("lookAtEntity", man.entity.id);
    await act("interactEntity", man.entity.id);
    await wait(24);
  };
  me.teleport({ x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  hold(me);
  await speak();
  equal([!!man.me.hall, last().includes("soldier_price")], [true, true], "er nennt seinen Sold");
  hold(me, `${S}bronze_coin`);
  await speak();
  equal([!!man.me.hall, last().includes("soldier_price")], [true, true], "zu wenig Geld: Er nennt ihn noch einmal");
  give(me, 900);
  const before = purse(me);
  await speak();
  equal([!!man.me.hall, man.me.o === me.id, before - purse(me) >= 63], [false, true, true], "mit einer Münze in der Hand ist er angeheuert");
  watchTexts(undefined);
}, { seconds: 90 });

probe("Hand: Belagerungsgeräte", listening(async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), spots = { catapult: [6, 6], ballista: [-6, 6], wagon: [6, -6] }, made = {};
  for (const [id, [x, z]] of Object.entries(spots)) made[id] = setUp(dimension, { x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 }, SIEGE[id], { owner: me.id });
  await wait(10);
  const asks = (id, item, sneaking) => concerns({ entity: made[id], player: me, item: item && new ItemStack(item), sneaking });
  equal([asks("catapult", "minecraft:iron_axe", false), asks("catapult", "minecraft:ladder", false), asks("catapult", undefined, false), asks("wagon", undefined, true)], [false, false, false, false], "aufsteigen (auch mit einer Axt) und den Laderaum macht das Spiel");
  equal([asks("catapult", `${S}siege_stone`, false), asks("catapult", undefined, true), asks("wagon", "minecraft:iron_axe", true), asks("wagon", "minecraft:lead", true)], [true, true, true, false], "laden und zerlegen machen wir, die Leine das Spiel");
  // (geduckt drückt ein Testspieler für das Spiel nichts, das Ereignis kommt darum von hier; den Laderaum selbst öffnet nur ein echtes Gerät)
  const tap = async entity => {
    me.teleport({ x: entity.location.x, y: at.y, z: entity.location.z + (entity.location.z > at.z ? -3 : 3) });
    await wait(4);
    entity.triggerEvent("kaw:touch");
    await wait(24);
  };
  me.isSneaking = true;
  hold(me);
  await tap(made.catapult);
  equal([made.catapult.isValid, has(me, `${S}catapult`)], [false, 1], "geduckt mit leerer Hand: zerlegt, der Bausatz ist im Gepäck");
  hold(me);
  await tap(made.wagon);
  ok(made.wagon.isValid, "den Planwagen zerlegt eine leere Hand nicht");
  // geht der Laderaum nicht von selbst auf, kommt das Fenster des Wagens
  let seen = 0;
  decides(me, () => void seen++);
  holdOpen(me, made.wagon);
  await wait(16);
  equal(seen, 1, "statt des Laderaums das Fenster");
  cargo(engineOf(made.wagon)).setItem(0, new ItemStack("minecraft:bread", 3));
  me.teleport({ x: at.x, y: at.y, z: at.z });
  await wait(20);
  hold(me, "minecraft:iron_axe");
  await tap(made.wagon);
  equal([made.wagon.isValid, has(me, `${S}wagon`)], [false, 1], "mit der Axt zerlegt");
  me.isSneaking = false;
  // die Balliste knarrt beim Nachladen und klackt am Ende
  const g = engineOf(made.ballista);
  ok(mayDismantle(g, me), "sie gehört mir");
  made.ballista.getComponent("minecraft:rideable").addRider(me);
  g.own.a = 3;
  await wait(5);
  heard.length = 0;
  const { fire } = await import("../war/siege/engine.js");
  ok(fire(g, me), "schießt nicht");
  await wait(75);
  const near = heard.filter(h => Math.hypot(h.at.x - made.ballista.location.x, h.at.z - made.ballista.location.z) < 2).map(h => h.id);
  equal([near.filter(id => id === "crossbow.loading.middle").length, near.filter(id => id === "crossbow.loading.end").length], [3, 1], "die Winde: dreimal knarren (24, 36, 48), einmal klacken");
  made.ballista.remove();
}), { seconds: 90 });

probe("Hand: Risse am Tor", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 12 } }), errors = [];
  for (let y = 0; y < 3; y++) dimension.setBlockType({ x: at.x, y: at.y + y, z: at.z }, "minecraft:oak_planks");
  const entity = setUp(dimension, { x: at.x + 0.5, y: at.y, z: at.z - 2.6 }, SIEGE.battering_ram, { owner: me.id });
  await wait(5);
  entity.getComponent("minecraft:rideable").addRider(me);
  const { fire } = await import("../war/siege/engine.js"), g = engineOf(entity), sent = [], { spawnParticle } = Object.getPrototypeOf(dimension);
  Object.getPrototypeOf(dimension).spawnParticle = function (id, where, map) {
    if (id.includes("ram_crack")) sent.push([id, Math.round((where.z - at.z) * 100) / 100]);
    return spawnParticle.call(this, id, where, map);
  };
  try {
    const stages = [];
    for (let i = 0; i < 3; i++) {
      fire(g, me);
      await wait(24);                                                   // (bis der Widder trifft, stehen noch die alten Risse da)
      sent.length = 0;
      await wait(12);
      stages.push([...new Set(sent.map(([id]) => id.slice(-2)))]);
      if (i === 0) equal([...new Set(sent.map(([, z]) => z))], [-0.01], "auf der Seite, die er trifft");
    }
    equal(stages, [["3z"], ["6z"], []], "Bretter: zwei Stöße lang wachsen die Risse, der dritte bricht sie");
    ok(dimension.getBlock({ x: at.x, y: at.y + 1, z: at.z }).isAir, "das Tor ist offen");
  } finally {
    Object.getPrototypeOf(dimension).spawnParticle = spawnParticle;
  }
  equal([errors, typeof ram], [[], "function"], "Fehler");
}, { seconds: 60 });

probe("Hand: Truppen im Gruppenfenster", async ({ equal, player, dimension, at, wait }) => {
  resetGroups();
  const { me: anna } = await player({ name: "Annika", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Berthold", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  answers(bert, ["gui.kingdomsatwar.group.accept"]);
  invite(anna, bert);
  await wait(12);
  const men = ["swordsman", "archer"].map((type, i) => raise(anna, type, dimension, { x: at.x + i, y: at.y, z: at.z + 4 }));
  await wait(10);
  answers(anna, ["Berthold", "gui.kingdomsatwar.group.lend", [1, 1]]);
  await openGroup(anna);
  await wait(5);
  equal([menOf(bert.id).length, menOf(anna.id).length], [2, 0], "auf der Seite des Freundes verliehen");
  answers(anna, ["Berthold", "gui.kingdomsatwar.group.recall"]);
  await openGroup(anna);
  await wait(5);
  equal([menOf(bert.id).length, menOf(anna.id).length], [0, 2], "und zurückgerufen");
  men.forEach(f => f.entity.isValid && f.entity.remove());
  resetGroups();
}, { seconds: 60 });
