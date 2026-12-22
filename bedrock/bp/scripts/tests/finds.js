// Probe: Karten mit Ziel, Ausgrabungen, der Archäologe.
import { ItemStack, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { chart, goal, isMap, KINDS, mapTo } from "../finds/maps.js";
import { answers, probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";

probe("maps", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  ok(Object.values(KINDS).every(k => new ItemStack(MOD + k.item).maxAmount === 1), "jede Karte gibt es");
  // zu einem festen Ort: Punkt auf der Ortungsleiste, solange man sie hält
  const legend = mapTo("legend", { x: at.x + 300, y: 64, z: at.z - 300, dimension }, { label: { text: "Sagenkarte: Probe" } });
  equal([goal(legend).x, goal(legend).z, goal(legend).d], [at.x + 300, at.z - 300, "minecraft:overworld"], "Ziel gemerkt");
  equal(legend.getLore().length, 1, "der genaue Name steht daran");
  const before = me.locatorBar.count;
  bag.setItem(0, legend);
  await wait(25);
  equal(me.locatorBar.count, before + 1, "roter Punkt, solange man sie hält");
  // aufschlagen
  let opened;
  on("map_read", ({ player: who, kind }) => void (opened = [who.id === me.id, kind]));
  answers(me, [0]);
  await act("use", 0);
  await wait(10);
  equal(opened, [true, "legend"], "Antippen schlägt sie auf");
  bag.setItem(0);
  await wait(25);
  equal(me.locatorBar.count, before, "weggelegt: der Punkt verschwindet");
  // zwei Karten zu Ausgrabungen führen zu zwei verschiedenen; dorthin, wo man steht, keine
  const one = await chart("dig_site", { from: me.location }), two = await chart("dig_site", { from: me.location });
  if (ok(one && two, "Karten zu Ausgrabungen")) {
    const a = goal(one), b = goal(two), far = Math.round(Math.hypot(a.x - me.location.x, a.z - me.location.z));
    ok(a.id && a.id !== b.id, "jede führt zu einer anderen");
    ok(far > 48, `nicht zur eigenen (${far} Blöcke)`);
    console.warn(`[KAW] Ausgrabung in ${far} Blöcken, die zweite in ${Math.round(Math.hypot(b.x - me.location.x, b.z - me.location.z))}`);
  }
  for (const kind of ["village", "mage_tower", "nest", "realm", "seal_circle", "dungeon", "pirate_treasure", "tide_shrine"]) {
    const map = await chart(kind, { from: me.location });
    const to = map && goal(map);
    ok(to, `Karte: ${kind}`);
    if (to) console.warn(`[KAW] Karte ${kind}: ${to.id ?? "-"} ${to.x} ${to.z} ${JSON.stringify(to.label ?? "")}`);
  }
  // eine Karte aus der Truhe sucht sich ihr Ziel, sobald man sie in die Hand nimmt
  bag.setItem(0, new ItemStack(`${MOD}pirate_treasure_map`));
  for (let i = 0; i < 20 && !goal(bag.getItem(0)); i++) await wait(10);
  ok(isMap(bag.getItem(0).typeId) && goal(bag.getItem(0)), "eine leere Karte findet ihr Ziel in der Hand");
}, { seconds: 90 });
