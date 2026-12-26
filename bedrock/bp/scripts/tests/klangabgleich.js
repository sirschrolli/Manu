// Was der Abgleich mit dem Quelltext der Java-Mod an Klängen ergab: Jede Wurfwaffe hat ihren eigenen Wurf, die Vögel geben Laut, wenn sie aus der Hand fressen,
// und ein Hüter, der sich wieder schlafen legt, tut es mit seiner Stimme.
import { ItemStack } from "@minecraft/server";
import { summonBoss } from "../boss/core/index.js";
import { pecks } from "../companions/birds.js";
import { sound } from "../core/fx.js";
import { soundId } from "../core/sounds.js";
import { heard, listening } from "./lib/hear.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";
const near = (value, wanted) => Math.abs(value - wanted) < 0.001;

probe("Klänge wie in Java", listening(async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container;
  for (const [item, id, volume, low, high, hold] of [
    ["throwing_knife", "WITCH_THROW", 0.8, 0.9, 1.15], ["bola", "WITCH_THROW", 0.8, 0.9, 1.15], ["throwing_axe", "PLAYER_ATTACK_SWEEP", 0.8, 0.9, 1.15],
    ["javelin", "TRIDENT_THROW", 0.8, 0.9, 1.15, 25], ["frost_spear", "TRIDENT_THROW", 0.8, 0.9, 1.15, 25],
    ["gladiator_net", "entity.ventor.net", 0.8, 1.3, 1.3], ["ice_chunk", "SNOWBALL_THROW", 0.7, 0.35, 0.45],
  ]) {
    bag.clearAll();
    bag.setItem(0, new ItemStack(MOD + item));
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 8 });
    await act("lookAt", { x: at.x + 0.5, y: at.y + 1.5, z: at.z + 12 });
    await wait(6);
    heard.length = 0;
    await act("use", 0);
    if (hold) {
      await wait(hold);
      await act("stopUse");
    }
    await wait(6);
    const [swish, ...more] = heard.filter(h => h.id === soundId(id));
    ok(swish && !more.length && near(swish.volume, volume) && swish.pitch >= low - 0.001 && swish.pitch <= high + 0.001, `${item}: ${JSON.stringify(swish)} (${heard.map(h => h.id)})`);
    for (const shot of dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] })) shot.remove();
  }
  bag.clearAll();

  for (const [name, song] of [["raven", "caw"], ["owl", "hoot"], ["carrier_pigeon", "coo"]]) {
    const pet = dimension.spawnEntity(MOD + name, { x: at.x + 3.5, y: at.y, z: at.z + 3.5 });
    await wait(4);
    heard.length = 0;
    pecks({ pet });
    equal(heard.filter(h => h.id === `kaw.entity.${name}.${song}`).map(h => h.volume), [0.5], `${name}: ein leiser Laut beim Picken`);
    pet.remove();
  }

  // Drei gleiche Klänge im selben Augenblick wären ein einziger, viel zu lauter Schlag
  heard.length = 0;
  for (let i = 0; i < 3; i++) sound(dimension, "block.bell.hit", at, { pitch: 1 });
  await wait(1);
  sound(dimension, "block.bell.hit", at, { pitch: 1 });
  equal(heard.filter(h => h.id === "block.bell.hit").map(h => Math.round(h.pitch * 100)), [100, 104, 96, 100], "jede Wiederholung im selben Tick in eigener Stimmlage");

  const home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  me.setGameMode("Creative");
  for (const [name, sleep, volume, pitch, away] of [["stone_keeper", "ambient", 2, 0.6, "shatter"], ["soul_shepherd", "ambient", 2, 0.7, "fog"], ["hour_warden", "time_stop", 1.5, 0.7, "blink"],
    ["star_weaver", "thread", 2, 0.7, "thread 0,8"]]) {
    const boss = summonBoss(MOD + name, dimension, home, { home });
    await wait(20);
    heard.length = 0;
    boss.def.goHome(boss);
    const mine = heard.filter(h => h.id.startsWith(`kaw.entity.${name}.`));
    ok(mine.length === 1 && mine[0].id.endsWith(`.${sleep}`) && mine[0].volume >= volume && near(mine[0].pitch, pitch), `${name} legt sich mit „${sleep}“ schlafen, nicht mit „${away}“: ${JSON.stringify(mine)}`);
    boss.entity.remove();
    await wait(4);
  }
}), { seconds: 120 });
