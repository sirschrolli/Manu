// Was der Abgleich mit dem Quelltext der Java-Mod bei Geschossen und Tieren ergab: Wen Silber doppelt trifft, was ein Brandpfeil anzündet, und die Steinbilder im
// Brunnen des Basilisken. (Der Schneeball ins Auge des Zyklopen steht in bosse3_besonderes.js, die Stürme in ereignisse_natur.js.)
import { BlockPermutation, BlockVolume } from "@minecraft/server";
import { bloodMoonDay, eclipseDay, eruptionTime, heatRoll, meteorRoll, wind } from "../events/clock.js";
import { isBane, kindle } from "../items/shots.js";
import { dress } from "../mobs/beasts/statue.js";
import { CELL, enter, entryAt, strike } from "../world/places.js";
import { SITES } from "../world/generated/sites.js";
import { job } from "../core/time.js";
import { VEINS, veins } from "../worlds/ores.js";
import { REALMS } from "../worlds/realms.js";
import { probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:", STATUE = `${MOD}stone_statue`;

probe("silber", async ({ equal, player, dimension, at }) => {
  await player();
  const feared = name => {
    const mob = dimension.spawnEntity(name.includes(":") ? name : MOD + name, { x: at.x + 6.5, y: at.y, z: at.z + 6.5 }), yes = isBane(mob);
    mob.remove();
    return yes;
  };
  const dreads = ["minecraft:zombie", "minecraft:phantom", "minecraft:wither_skeleton", "vampire", "sand_wraith", "ghost_hound", "werewolf", "shade_stalker", "crystal_crawler", "night_wing",
    "shadow_archivist"], calm = ["minecraft:cow", "minecraft:spider", "soot_wing", "vampire_bat", "umbrer", "umbrer_guard", "basilisk"];
  equal([dreads.filter(name => !feared(name)), calm.filter(feared)], [[], []], "wen Silber doppelt trifft");
});

probe("brandpfeil", async ({ ok, equal, player, dimension, at, wait }) => {
  await player();
  const row = [["campfire", { extinguished: true }], ["soul_campfire", { extinguished: true }], ["candle", { lit: false }], ["red_candle", { lit: false, candles: 2 }], ["candle_cake", { lit: false }]];
  const spot = i => ({ x: at.x - 9 + 3 * i, y: at.y, z: at.z + 6 }), look = i => dimension.getBlock(spot(i));
  row.forEach(([id, states], i) => dimension.setBlockPermutation(spot(i), BlockPermutation.resolve(`minecraft:${id}`, states)));
  dimension.setBlockType(spot(5), "minecraft:tnt");
  const shoot = (type, to) => {
    const arrow = dimension.spawnEntity(type, { x: to.x + 0.5, y: to.y + 2.6, z: to.z + 0.5 });
    arrow.getComponent("minecraft:projectile").shoot({ x: 0, y: -1.2, z: 0 });
  };
  const burning = () => row.map(([id], i) => (look(i).permutation.getState("lit") ?? look(i).permutation.getState("extinguished") === false) && look(i).typeId === `minecraft:${id}`);
  // ein Stahlpfeil zündet nichts an
  for (let i = 0; i < 6; i++) shoot(`${MOD}steel_arrow_shot`, spot(i));
  await wait(14);
  equal([burning(), look(5).typeId], [[false, false, false, false, false], "minecraft:tnt"], "ein gewöhnlicher Pfeil");
  for (let i = 0; i < 6; i++) shoot(`${MOD}fire_arrow_shot`, spot(i));
  await wait(14);
  equal(burning(), [true, true, true, true, true], "der Brandpfeil zündet Lagerfeuer, Kerzen und Kuchen");
  const lit = dimension.getEntities({ type: "minecraft:tnt" });
  ok(look(5).isAir && lit.length === 1, `TNT: ${look(5).typeId}, ${lit.length} gezündet`);
  for (const e of [...lit, ...dimension.getEntities({ families: ["inanimate"], location: at, maxDistance: 24 })]) if (e.isValid && e.typeId !== "minecraft:player") e.remove();
  // unter Wasser brennt nichts an
  const wet = look(0);
  wet.setPermutation(BlockPermutation.resolve("minecraft:campfire", { extinguished: true }));
  wet.setWaterlogged(true);
  kindle(wet);
  equal(wet.permutation.getState("extinguished"), true, "unter Wasser bleibt das Lagerfeuer aus");
  wet.setWaterlogged(false);
  for (let i = 0; i < 6; i++) look(i).setType("minecraft:air");
});

probe("steinbilder", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  const put = (x, y, z) => dimension.spawnEntity(STATUE, { x: at.x + x, y: at.y + y, z: at.z + z });
  const things = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 16 });
  // (wer so nah steht, hebt den Schutt gleich auf: Darum zählt auch sein Beutel)
  const bag = me.getComponent("minecraft:inventory").container;
  const sum = () => [...things().map(e => e.getComponent("minecraft:item").itemStack), ...[...Array(bag.size).keys()].map(i => bag.getItem(i))].filter(stack => stack && !stack.typeId.endsWith(":chronicle"))
    .reduce((all, { typeId, amount }) => ({ ...all, [typeId]: (all[typeId] ?? 0) + amount }), {});
  for (const e of things()) e.remove();

  // Im Brunnen steht jeder an seinem Platz: Gesicht und Haltung wie im Bauplan von Java
  const cx = Math.floor(at.x / CELL), cz = Math.floor(at.z / CELL), before = entryAt("overworld", cx, cz)?.entry;
  enter("overworld", cx, cz, { k: "basilisk_well", v: 0, p: [at.x, at.y, at.z], s: 3 });
  const crowd = SITES.basilisk_well.variants[0].people.filter(([id]) => id === STATUE).map(([, x, y, z]) => put(x, y, z));
  crowd.forEach(dress);
  strike("overworld", cx, cz);
  if (before) enter("overworld", cx, cz, before);
  await wait(2);                                                             // (eine Eigenschaft gilt erst im nächsten Tick)
  const seen = crowd.map(statue => [statue.getProperty(`${MOD}look`), statue.getProperty(`${MOD}stance`)]);
  for (const statue of crowd) statue.remove();
  equal(seen, [[0, 0], [1, 2], [2, 4], [4, 3], [3, 2], [1, 0], [0, 1]], "sieben Leute, jeder in seiner Haltung");

  // Nur der Hieb eines Spielers zerlegt es
  const statue = put(0.5, 0, 3);
  await wait(4);
  ok(statue.getDynamicProperty("kaw:dressed"), "es hat kein Gesicht bekommen");
  statue.applyDamage(50, { cause: "entityExplosion" });
  const arrow = dimension.spawnEntity("minecraft:arrow", { x: at.x + 3.5, y: at.y + 1.2, z: at.z + 3 });
  arrow.getComponent("minecraft:projectile").shoot({ x: -1.5, y: 0, z: 0 });
  const zombie = dimension.spawnEntity("minecraft:zombie", { x: at.x + 8.5, y: at.y, z: at.z + 8.5 });
  statue.applyDamage(9, { cause: "entityAttack", damagingEntity: zombie });
  zombie.remove();
  await wait(10);
  if (arrow.isValid) arrow.remove();
  ok(statue.isValid && !things().length, "es zerfällt von selbst, unter einem Pfeil oder dem Hieb eines Monsters");
  // Es steht fest wie ein Block: Man läuft dagegen, nicht hindurch, und schiebt es nicht
  const stood = statue.isValid && { ...statue.location };
  await act("move", 0, 1, 1);
  await wait(30);
  await act("stop");
  ok(me.location.z < at.z + 2.6 && me.location.z > at.z + 1.2, `der Spieler steht bei ${(me.location.z - at.z).toFixed(2)} statt vor dem Steinbild (3)`);
  ok(statue.isValid && Math.hypot(statue.location.x - stood.x, statue.location.z - stood.z) < 0.05, "es lässt sich schieben");
  await act("attack", statue.id);
  await wait(6);
  const { "minecraft:cobblestone": cobble = 0, "minecraft:gravel": gravel = 0, ...other } = sum();
  ok(!statue.isValid && cobble >= 1 && cobble <= 2 && gravel <= 1 && !Object.keys(other).length, `nach dem Hieb: ${statue.isValid ? "steht noch" : "Schutt"}, ${JSON.stringify(sum())}`);
  for (const e of things()) e.remove();
  bag.clearAll();
  // Der Schöpfer nimmt keinen Schutt mit
  me.setGameMode("Creative");
  const second = put(0.5, 0, 3.4);
  await wait(4);
  await act("attack", second.id);
  await wait(6);
  ok(!second.isValid && !Object.keys(sum()).length, `im Kreativmodus: ${second.isValid ? "steht noch" : JSON.stringify(sum())}`);
  me.setGameMode("Survival");
});

// Treibsand: Unter jeder Säule liegt fester Grund, auch über einer Höhle, und manchmal warnt am Rand ein Schädel
probe("treibsand", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ at: { x: at.x + 15.5, y: at.y, z: at.z + 15.5 } });
  const low = at.y - 12, box = (from, to, y0, y1, block) => dimension.runCommand(`fill ${at.x + from} ${y0} ${at.z + from} ${at.x + to} ${y1} ${at.z + to} ${block}`);
  for (const [feature, ground, sink, floor, share] of [["desert_quicksand", "sand", "quicksand", "minecraft:sandstone", 0.3], ["swamp_quagmire", "grass_block", "quagmire", "minecraft:mud", 0.2]]) {
    let pits = 0, open = 0, skulls = 0;
    const COUNT = 60, volume = new BlockVolume({ x: at.x - 8, y: low, z: at.z - 8 }, { x: at.x + 8, y: low + 6, z: at.z + 8 }), bare = [MOD + sink, floor, "minecraft:sandstone"];
    for (let i = 0; i < COUNT; i++) {
      box(-9, 9, low, low + 8, "air");
      // eine Decke von zwei Blöcken über einer Höhle
      box(-9, 9, low + 3, low + 3, "sandstone");
      box(-9, 9, low + 4, low + 4, ground);
      if (!dimension.placeFeature(`${MOD}${feature}`, { x: at.x, y: low + 5, z: at.z }, false)) continue;
      pits++;
      skulls += [...dimension.getBlocks(volume, { includeTypes: ["minecraft:skeleton_skull"] }).getBlockLocationIterator()].length;
      for (const { x, y, z } of dimension.getBlocks(volume, { includeTypes: [MOD + sink] }).getBlockLocationIterator()) if (!bare.includes(dimension.getBlock({ x, y: y - 1, z }).typeId)) open++;
      if (i % 6 === 5) await wait(1);
    }
    console.warn(`[KAW] MESS ${feature}: ${pits} Stellen, ${skulls} Schädel (erwartet etwa ${(pits * share).toFixed(0)}), ${open} Säulen ohne Grund`);
    ok(pits > COUNT * 0.8 && open === 0, `${feature}: ${pits} Stellen, ${open} Säulen ohne festen Grund`);
    ok(skulls > pits * share * 0.4 && skulls < pits * share * 1.9, `${feature}: ${skulls} Schädel an ${pits} Stellen`);
  }
  box(-9, 9, low, low + 8, "air");
}, { seconds: 90 });

// Je Chunk so viel Erz wie in Java (dort halbiert die Härte der Welt jede Menge); gerechnet, nicht gesetzt
probe("Erze der eigenen Welten", async ({ ok, wait }) => {
  const COUNT = 36, found = new Map();
  let done = false;
  job((function* () {
    for (const realm of REALMS) for (let n = 0; n < COUNT; n++) {
      const X = Math.floor(Math.sin(n * 91.7) * 40000) * 64, Z = Math.floor(Math.cos(n * 37.3) * 40000) * 64, lists = yield* veins(realm, yield* realm.shape(X, Z));
      for (const list of lists) {
        const seen = new Set();
        for (let k = 0; k < list.length; k += 4) {
          const at = `${list[k]},${list[k + 1]},${list[k + 2]}`, id = list[k + 3].type.id;
          if (!seen.has(at)) seen.add(at), found.set(id, (found.get(id) ?? 0) + 1);
        }
      }
      yield;
    }
    done = true;
  })(), "Probe: Erze");
  for (let i = 0; i < 400 && !done; i++) await wait(5);
  for (const [realm, list] of Object.entries(VEINS)) for (const [name, , , , java] of list) {
    const each = (found.get(MOD + name) ?? 0) / (COUNT * 16);
    // (die Inseln der Leere liegen in Gruppen: So wenige Schollen treffen sie einmal öfter, einmal seltener)
    ok(Math.abs(each / java - 1) < (realm === "void" || realm === "abyss" ? 0.75 : 0.25), `${name}: ${each.toFixed(2)} Blöcke je Chunk statt ${java}`);
  }
}, { seconds: 110 });

// Der Kalender einer Welt, wie ihn Java 21 mit den Formeln der Mod ausrechnet (Vulkan: Krater bei −1204 91 733, Tag:Tageszeit; Wind je Tag im Bogenmaß)
const YEARS = [
  { seed: 1n, blood: "16 24 32 88 104 112 176 192 200 208 216 224 232", eclipse: "12 52 60 92 108 124 220 236", stars: "1 7 12 13 16 17 18 22 24 27 28 32 35 37 46 47 52 55 58 59 60 69 77 79",
    heat: "2 7 10 12 20 22 27 35 46 51 55 59", volcano: "4:11774 10:9554 11:13934 12:18903 13:13192 15:8656 18:10333 28:11844" },
  { seed: -7123123123n, blood: "8 24 48 64 96 104 136 152 160 176 208 224 232", eclipse: "12 44 52 68 132 148 164 212 220", stars: "8 9 10 12 17 18 20 22 23 29 30 32 34 37 41 44 47 59 62 65 67 76 79",
    heat: "0 10 14 15 16 17 20 23 24 25 30 31 35 38 39", volcano: "9:2814 22:16278 23:17114 30:7300 37:6925" },
  { seed: 98234987234987n, blood: "72 104 136 152 224", eclipse: "20 36 108 140 148 172 180 196 212 228", stars: "3 5 8 10 14 23 24 30 40 45 52 53 64 65 66 73 75 76",
    heat: "2 3 4 8 10 24 27 32 36 37 40 41 44 47 49 57", volcano: "9:15377 11:12997 12:15930 15:15520 16:10779 24:1580 33:7997" },
  { seed: -4555666777888999n, blood: "8 40 64 72 80 96 120 136 176 192 208", eclipse: "28 36 140 148 180 212", stars: "3 5 7 12 13 15 16 17 23 24 26 33 40 41 45 48 51 54 60 71 73",
    heat: "4 21 24 29 32 33 34 35 40 49 55 57", volcano: "2:15918 14:5779 28:12217" },
], BREEZES = [5.6983, 0.6279, 5.2681, 3.9662, 5.6222, 2.8841, 3.3414, 2.2925];
probe("Kalender wie in Java", async ({ equal, ok }) => {
  const days = (n, fits) => [...Array(n).keys()].filter(fits).join(" "), crater = { x: -1204, y: 91, z: 733 };
  for (const { seed, blood, eclipse, stars, heat, volcano } of YEARS) {
    const bursts = [...Array(40).keys()].map(d => [d, eruptionTime(crater, d, seed)]).filter(([, start]) => start >= 0).map(e => e.join(":")).join(" ");
    equal([days(240, d => bloodMoonDay(d, seed)), days(240, d => eclipseDay(d, seed)), days(80, d => meteorRoll(d, seed) < 0.3), days(60, d => heatRoll(d, seed)), bursts], [blood, eclipse, stars, heat, volcano], `Startwert ${seed}`);
  }
  const share = [...Array(4000).keys()].filter(d => meteorRoll(d, 1n) < 0.12).length / 4000;
  ok(Math.abs(share - 0.12) < 0.02, `Sternschnuppen im Frühling in ${share} aller Nächte statt 0,12`);
  const off = BREEZES.map((aim, d) => { const turn = wind(d * 24000) - aim; return Math.abs(Math.atan2(Math.sin(turn), Math.cos(turn))); });
  ok(Math.max(...off) < 0.001, `Der Wind: ${off.map(v => v.toFixed(3))}`);
});
