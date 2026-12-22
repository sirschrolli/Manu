// Probe: jedes zähmbare Tier einmal mit dem richtigen Futter gewinnen, sitzen und folgen lassen, heilen – und was es Besonderes kann.
import { EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { hasPose } from "../core/body.js";
import { answer, on } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { probe } from "./lib/probe.js";
import { companionsOf, ownerId } from "../companions/bond.js";
import { creatureOf } from "../companions/creatures.js";
import { FOLLOW, SIT, modeOf, order, petOf, tame } from "../companions/pets.js";
import { keepWatch } from "../companions/beasts/owl.js";
import { scout } from "../companions/beasts/raven.js";
import { dig, rollFind } from "../companions/beasts/fox.js";
import { findSpot, hunt as searchTruffle } from "../companions/beasts/truffle_pig.js";
import { mend } from "../companions/beasts/mushroomling.js";
import { rise } from "../companions/beasts/mimic.js";
import { revealed } from "../hero/marks.js";

const say = (...x) => console.warn("[KAW] Tiere:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))));
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const feats = [];
on("feat", ({ id }) => feats.push(id));
let trail;
answer("trail", () => trail);

const KINDS = [
  ["raven", "gold_nugget", { sneak: true, health: 12, flies: true }], ["owl", "rabbit", { sneak: true, health: 16, flies: true }], ["carrier_pigeon", "wheat_seeds", { sneak: true, health: 10, flies: true }],
  ["griffin", "rabbit", { sneak: true, health: 50, flies: true, rest: "rest" }], ["fox", "chicken", { sneak: true, health: 20, id: "minecraft:fox", rest: null }], ["bloodhound", "beef", { health: 32 }],
  ["truffle_pig", "brown_mushroom", { health: 14, stands: true }], ["snow_leopard", "mutton", { health: 36, rest: "lie" }], ["ember_salamander", "magma_cream", { health: 12, rest: "bask" }],
  ["mushroomling", "red_mushroom", { health: 10, rest: "hide" }],
];

probe("Tiere zähmen", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const hold = (id, n = 1) => {
    me.selectedSlotIndex = 0;
    bag.setItem(0, id ? new ItemStack(id, n) : undefined);
  };
  const until = async (test, ticks, step = 5) => {
    for (let i = 0; i < ticks; i += step) {
      if (test()) return true;
      await wait(step);
    }
    return !!test();
  };
  const sneak = async value => {
    me.isSneaking = value;
    await wait(2);
  };
  // ---- Gewinnen: mit dem richtigen Futter, Scheue nur geduckt
  const herd = [];
  for (const [n, [name, food, want]] of KINDS.entries()) {
    const id = want.id ?? `kingdomsatwar:${name}`, rest = want.rest === undefined ? "sit" : want.rest, spot = { x: 0.5, y: at.y, z: 2.3 };
    me.teleport({ x: 0.5, y: at.y, z: 0.5 });
    await sneak(!!want.sneak);
    const beast = dimension.spawnEntity(id, spot);
    beast.triggerEvent("minecraft:ageable_grow_up");
    await wait(3);
    const state = petOf(beast), wild = health(beast).effectiveMax, tap = async () => {
      await act("lookAtEntity", beast.id);
      await act("interactEntity", beast.id);
      await wait(3);
    };
    if (name === "raven" || name === "fox") {                                // aufrecht scheut er
      await sneak(false);
      hold(food, 5);
      await tap();
      ok(bag.getItem(0)?.amount === 5 && ownerId(beast) === undefined, `${name}: scheut nicht vor dem, der aufrecht steht`);
      if (want.flies) ok(state.air && hasPose(beast, "fly"), `${name}: fliegt nicht auf`);
      await sneak(true);
      await wait(3);
      if (state.air) {
        beast.teleport(spot);
        state.airBudget = 0;
        state.spot = spot;
        for (let i = 0; i < 6; i++) {
          await wait(10);
          say("landen", state.air, state.airTicks, state.airBudget, state.spot, beast.location, beast.getVelocity(), state.v, state.touch, state.pet === beast);
        }
        ok(await until(() => !state.air, 120), `${name}: landet nicht`);
      }
    }
    let bites = 0;
    for (; bites < 60 && ownerId(beast) === undefined; bites++) {
      if (!bag.getItem(0) || bag.getItem(0).amount < 2) hold(food, 60);
      if (state.air || flat(beast.location, me.location) > 3) beast.teleport(spot);
      await tap();
      await wait(1);
    }
    if (!ok(ownerId(beast) === me.id, `${name}: nach ${bites} Bissen noch wild`)) {
      beast.remove();
      continue;
    }
    await wait(3);
    equal(health(beast).effectiveMax, want.health, `${name}: Leben gezähmt (wild ${wild})`);
    ok(health(beast).currentValue >= want.health - 0.1, `${name}: nicht bei vollem Leben ${health(beast).currentValue}`);
    ok(companionsOf(me).some(([key]) => key === beast.id) && beast.hasComponent("minecraft:is_tamed"), `${name}: fehlt im Buch der Gefährten oder ist nicht „zahm“`);
    equal(modeOf(beast), want.stands ? FOLLOW : SIT, `${name}: nach dem Zähmen`);
    if (rest && !want.stands) ok(hasPose(beast, rest), `${name}: Haltung ${rest}`);
    await sneak(false);
    health(beast).setCurrentValue(want.health - 5);                          // verletzt: Futter heilt
    hold(food, 7);
    await tap();
    ok(health(beast).currentValue > want.health - 5 && bag.getItem(0)?.amount === 6, `${name}: Futter heilt nicht (${health(beast).currentValue}, ${bag.getItem(0)?.amount})`);
    hold();
    await wait(4);
    const before = modeOf(beast);
    await tap();
    equal(modeOf(beast), before === SIT ? FOLLOW : SIT, `${name}: Antippen schaltet um`);
    order(state, SIT);
    beast.teleport({ x: -14.5 + n * 3, y: at.y, z: -12.5 });
    herd.push({ name, beast, state });
    say(name, `zahm nach ${bites} Bissen, Leben ${wild} -> ${want.health}`);
  }
  // ---- Alle zugleich: sitzen bleiben, dann mitkommen
  await wait(10);
  for (const one of herd) one.sat = { ...one.beast.location };
  me.teleport({ x: 0.5, y: at.y, z: 12.5 });
  await wait(40);
  for (const { name, beast, sat } of herd) ok(beast.isValid && flat(sat, beast.location) < 0.8, `${name}: bleibt nicht sitzen (${beast.isValid ? flat(sat, beast.location).toFixed(2) : "weg"})`);
  for (const { state } of herd) order(state, FOLLOW);
  const here = ({ beast, state }) => beast.isValid && flat(me.location, beast.location) < 6.5 && !state.air;
  await until(() => herd.every(here), 260);
  for (const one of herd) ok(here(one), `${one.name}: folgt nicht (${one.beast.isValid ? flat(me.location, one.beast.location).toFixed(1) : "weg"}${one.state.air ? ", in der Luft" : ""})`);
  for (const { beast } of herd) if (beast.isValid) beast.remove();
}, { seconds: 90 });
