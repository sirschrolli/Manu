// Was schicken unsere Gegenstände von selbst, während man sie nur in der Hand hält oder trägt? Acht Leute nehmen bei Nacht nacheinander jeden Gegenstand der Mod in
// die Hand (je eine Sekunde), legen jeden Schmuck und jede Rüstung an, und jeder Aufruf wird dem zugerechnet, bei dem er ankommt. Gemeldet wird, was mehr als
// VIEL Aufrufe derselben Art je Sekunde braucht: So etwas gehört in eine Wolke, nicht in viele einzelne Teilchen.
//   TESTS=last_dinge … 600
import { BlockTypes, EquipmentSlot, ItemStack, ItemTypes, world } from "@minecraft/server";
import { equip, kindOf, placesOf, unequip } from "../../hero/worn.js";
import { bag } from "../lib/hero.js";
import { arrivals } from "../lib/ankunft.js";
import { probe } from "../lib/probe.js";

const PEOPLE = 8, APART = 40, VIEL = 6;
const SLOTS = { helmet: "Head", chestplate: "Chest", leggings: "Legs", boots: "Feet" };
const OWN = "kingdomsatwar:";

probe("last_dinge", async ({ ok, player, at, wait }) => {
  world.setTimeOfDay(18000);
  const people = [];
  for (let i = 0; i < PEOPLE; i++) people.push((await player({ name: `Dinge ${i}`, at: { x: at.x + 0.5 + i * APART, y: at.y, z: at.z + 0.5 } })).me);
  await wait(60);
  /** Wem gilt dieser Aufruf? Dem Spieler selbst oder dem, bei dessen Füßen es geschieht. */
  const owner = (self, args) => {
    const direct = people.findIndex(p => p.id === self?.id);
    if (direct >= 0) return direct;
    const place = args.find(a => a && typeof a === "object" && Number.isFinite(a.x) && Number.isFinite(a.z)) ?? (typeof self?.location?.x === "number" ? self.location : undefined);
    if (!place) return undefined;
    const near = people.findIndex(p => Math.hypot(p.location.x - place.x, p.location.z - place.z) < APART / 2 - 2);
    return near < 0 ? undefined : near;
  };
  const load = arrivals(owner), found = [];
  /** `jobs`: [Name, anlegen(spieler), ablegen(spieler)] */
  const round = async (jobs, ticks) => {
    for (let i = 0; i < jobs.length; i += PEOPLE) {
      const now = jobs.slice(i, i + PEOPLE);
      now.forEach(([, on], k) => on(people[k]));
      await wait(4);
      load.take();
      await wait(ticks);
      const sums = now.map(() => []);
      for (const [id, n] of load.take()) {
        const [, what, k] = /^(.*) @(\d+)$/.exec(id) ?? [];
        if (what && k < now.length && !/^Container|setDynamicProperty|\.setEquipment/.test(what) && n * 20 / ticks >= VIEL) sums[k].push([what, Math.round(n * 20 / ticks)]);
      }
      sums.forEach((list, k) => list.length && found.push([now[k][0], list]));
      now.forEach(([, , off], k) => off(people[k]));
    }
  };
  const all = ItemTypes.getAll().map(({ id }) => id).filter(id => id.startsWith(OWN)), stack = id => new ItemStack(id);
  const hands = all.filter(id => !BlockTypes.get(id) && !kindOf(id)).map(id => [id, p => bag(p).setItem(p.selectedSlotIndex, stack(id)), p => bag(p).setItem(p.selectedSlotIndex, undefined)]);
  const jewels = all.filter(kindOf).map(id => [id, p => {
    bag(p).setItem(8, stack(id));
    equip(p, 8);
    bag(p).setItem(8, undefined);
  }, p => {
    for (const place of placesOf(kindOf(id))) unequip(p, place);
    bag(p).clearAll();
  }]);
  const suits = [...new Set(all.map(id => /^(.*)_(helmet|chestplate|leggings|boots)$/.exec(id)?.[1]).filter(Boolean))].map(suit => [`${suit}_*`, p => {
    for (const [part, slot] of Object.entries(SLOTS)) if (all.includes(`${suit}_${part}`)) p.getComponent("minecraft:equippable").setEquipment(EquipmentSlot[slot], stack(`${suit}_${part}`));
  }, p => Object.values(SLOTS).forEach(slot => p.getComponent("minecraft:equippable").setEquipment(EquipmentSlot[slot], undefined))]);
  await round(hands, 20);
  await round(jewels, 40);
  await round(suits, 40);
  load.stop();
  console.warn(`[KAW] DINGE ${hands.length} in der Hand, ${jewels.length} Schmuckstücke, ${suits.length} Rüstungen; auffällig: ${found.length}`);
  for (const [name, list] of found) console.warn(`[KAW] DING ${name.replace(OWN, "")}: ${list.map(([what, n]) => `${n}/s ${what}`).join(" | ")}`);
  ok(found.length < 12, `${found.length} Gegenstände schicken viel von selbst`);
}, { seconds: 560 });
