// Proben für den Kern: Münzen und Werte an einem echten Spieler.
import { ItemStack, world } from "@minecraft/server";
import { canAfford, give, pay, total } from "../core/coins.js";
import { pretendDevice } from "../core/device.js";
import { menuEntry, openHub } from "../core/hub.js";
import { hurt } from "../core/combat.js";
import { decides, list } from "../core/menu.js";
import { setStats, stat } from "../core/stats.js";
import { t } from "../core/text.js";
import { answers, probe } from "./lib/probe.js";

const known = id => {
  try {
    return !!new ItemStack(id);
  } catch {
    return false;
  }
};

probe("Kern", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player();
  const health = () => me.getComponent("minecraft:health");
  if (known("kingdomsatwar:gold_coin")) {
    give(me, 100);
    equal(total(me), 100, "Münzen geben");
    ok(pay(me, 5) && total(me) === 95, `Wechselgeld: ${total(me)}`);
    ok(!pay(me, 96) && total(me) === 95, "zu wenig Geld nimmt nichts");
    ok(canAfford(me, 95) && !canAfford(me, 96), "canAfford");
  }
  setStats(me, "a", { health: 6, melee: 0.5 });
  setStats(me, "b", { health: 3, speed: 0.2 });
  await wait(6);
  equal(stat(me, "health"), 9, "Summe");
  equal(health().effectiveMax, 28, "zwei Herzen dazu");
  equal(health().currentValue, 28, "neue Herzen sind gefüllt");
  ok(Math.abs(me.getComponent("minecraft:movement").currentValue - 0.12) < 0.001, `Tempo ${me.getComponent("minecraft:movement").currentValue}`);
  await act("sprint", true);
  await wait(8);
  ok(Math.abs(me.getComponent("minecraft:movement").currentValue - 0.156) < 0.001, `Rennen ${me.getComponent("minecraft:movement").currentValue}`);
  await act("sprint", false);
  hurt(me, 10);
  await wait(2);
  ok(Math.abs(health().currentValue - (28 - 10 * 28 / 29)) < 0.05, `halbes Herz als Schaden: ${health().currentValue}`);
  setStats(me, "a");
  setStats(me, "b");
  await wait(8);
  equal(health().effectiveMax, 20, "wieder zehn Herzen");
  ok(Math.abs(me.getComponent("minecraft:movement").currentValue - 0.1) < 0.001, "Tempo zurück");
  const cow = me.dimension.spawnEntity("minecraft:cow", { x: me.location.x + 1.5, y: me.location.y, z: me.location.z });
  const hits = [];
  const seen = world.afterEvents.entityHurt.subscribe(e => e.hurtEntity.id === cow.id && hits.push(e.damage));
  await wait(5);
  const blow = () => cow.applyDamage(2, { cause: "entityAttack", damagingEntity: me });
  blow();
  await wait(12);
  setStats(me, "a", { melee: 1 });
  blow();
  await wait(12);
  hurt(cow, 2, me);
  await wait(3);
  world.afterEvents.entityHurt.unsubscribe(seen);
  ok(hits.length === 3 && Math.abs(hits[1] / hits[0] - 2) < 0.01 && Math.abs(hits[2] / hits[0] - 1) < 0.01, `ein Hieb doppelt, was ein Script austeilt nicht: ${hits}`);
  let opened = false, trying = true;
  menuEntry({ order: 1, text: "Probe", show: () => trying, run: () => (opened = true) });         // (danach ist sie fort: Andere Proben zählen die Kacheln)
  answers(me, ["Probe"]);
  await openHub(me);
  trying = false;
  ok(opened, "Hauptmenü");
  // Auf ein Handy passen etwa acht Knöpfe: Was nicht hineinpasst, liegt hinter „Mehr …“; lange Listen kommen in Seiten
  const sizes = [], find = (buttons, key) => buttons.findIndex(b => b.text?.translate === key);
  decides(me, ({ buttons }) => void sizes.push(buttons.length));
  for (const mode of ["Touch", "KeyboardAndMouse"]) {
    pretendDevice(me, mode);
    await openHub(me);
  }
  pretendDevice(me);
  ok(sizes[0] <= 8 && sizes[1] >= sizes[0], `Hauptmenü mit ${sizes[0]} Knöpfen am Handy, ${sizes[1]} Plätzen am PC`);
  let picked;
  const long = () => list(me, { title: "Lange Liste", entries: [...Array.from({ length: 40 }, (_, i) => ({ text: `Nr. ${i}`, run: () => (picked === undefined ? (picked = i, long()) : undefined) })), { text: t("gui.back"), run: () => {} }] });
  const steps = [b => find(b, "kaw.menu.next"), b => b.findIndex(one => one.text === "Nr. 16"), b => find(b, "kaw.menu.previous"), b => find(b, "gui.back")];
  sizes.length = 0;
  decides(me, ({ buttons }) => (sizes.push(buttons.length), steps.shift()(buttons)));
  await long();
  equal([sizes, picked, steps.length], [[19, 20, 20, 19], 16, 0], "vierzig Einträge: blättern, auswählen, auf derselben Seite weiter");
  answers(me, []);
});
