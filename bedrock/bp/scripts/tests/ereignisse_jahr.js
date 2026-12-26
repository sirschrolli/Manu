// Jahreszeiten (Kalender, Schnee, Tauwetter, Felder) und Dorffeste.
import { ItemStack, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { count, total } from "../core/coins.js";
import { season, seasonOf } from "../events/calendar.js";
import { firework, ring } from "../events/festival.js";
import { running } from "../events/frame.js";
import { pretend } from "../events/land.js";
import { grow } from "../events/crops.js";
import { tend } from "../events/fields.js";
import { checkSeason, settle, thaw } from "../events/seasons.js";
import { raining, realWeather, setSnowfall, snowfall } from "../events/weather.js";
import { spawnCitizen } from "../town/api.js";
import { jump, listen, rewind, tap } from "./lib/ereignisse.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

probe("Jahreszeiten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const before = world.getAbsoluteTime();
  const heard = listen("season", "feat");
  equal([0, 7, 8, 16, 31, 32].map(seasonOf), ["spring", "spring", "summer", "autumn", "winter", "spring"], "Kalender");
  pretend.biome = "plains";
  const turn = async d => {
    await jump(d, 1000, wait, 0);
    checkSeason();
  };
  await turn(23);
  await turn(24);
  equal([season(), heard.filter(h => h.startsWith("season")).length], ["winter", 2], "der Winter beginnt");
  ok(snowfall()?.left > 20000 && raining(), `erster Schnee: ${JSON.stringify(snowfall())}`);
  // Schnee bleibt liegen, Wasser gefriert – nicht unter der Fackel, nicht in der Wüste
  const pool = { x: at.x + 8, y: at.y - 1, z: at.z + 8 };
  dimension.setBlockType(pool, "minecraft:water");
  equal([settle(dimension, at.x + 6, at.z + 2), settle(dimension, pool.x, pool.z), settle(dimension, at.x + 6, at.z + 2), settle(dimension, at.x + 5, at.z + 2, { biome: "desert" })], ["snow", "ice", undefined, undefined], "Schnee und Eis");
  equal([dimension.getBlock({ x: at.x + 6, y: at.y, z: at.z + 2 }).typeId, dimension.getBlock(pool).typeId], ["minecraft:snow_layer", "minecraft:ice"], "was dort liegt");
  dimension.setBlockType({ x: at.x - 8, y: at.y, z: at.z + 8 }, "minecraft:torch");
  await wait(4);
  equal(settle(dimension, at.x - 9, at.z + 8), undefined, "Schnee neben der Fackel");
  // Regen wird zu Schnee
  setSnowfall();
  dimension.setWeather("Rain", 3000);
  await wait(10);
  equal([realWeather(), Math.ceil((snowfall()?.left ?? 0) / 100)], ["Clear", 30], "Schnee statt Regen");
  // Felder: Sie wachsen halb so schnell, im Winter draußen noch einmal halb so schnell – und nie vor den Augen eines Spielers zurück
  dimension.runCommand(`fill ${at.x - 12} ${at.y - 1} ${at.z - 12} ${at.x - 3} ${at.y - 1} ${at.z - 7} farmland`);
  const sow = growth => dimension.runCommand(`fill ${at.x - 12} ${at.y} ${at.z - 12} ${at.x - 3} ${at.y} ${at.z - 7} wheat ["growth"=${growth}]`);
  const field = () => {
    let sum = 0;
    for (let x = at.x - 12; x <= at.x - 3; x++) for (let z = at.z - 12; z <= at.z - 7; z++) sum += dimension.getBlock({ x, y: at.y, z }).permutation.getState("growth") ?? 0;
    return sum;
  };
  const look = now => void [...tend(dimension, [me.location], now)];
  const turnTo = yaw => me.teleport(me.location, { rotation: { x: 0, y: yaw } });
  turnTo(-45); // das Feld liegt im Nordwesten, er sieht nach Südosten
  await wait(3);
  sow(3);
  look("winter");
  equal(field(), 180, "Saat");
  sow(4);
  look("winter");
  ok(field() >= 184 && field() <= 206, `Winter: von 60 Schritten bleiben ${field() - 180} (ein Viertel)`);
  sow(1);
  look("summer");
  sow(2);
  look("summer");
  ok(field() >= 74 && field() <= 106, `Sommer: von 60 Schritten bleiben ${field() - 60} (die Hälfte)`);
  sow(1);
  look("summer");
  turnTo(135);
  await wait(3);
  sow(2);
  look("summer");
  equal(field(), 120, "Wer hinsieht, sieht nichts schrumpfen");
  turnTo(-45);
  await wait(3);
  look("summer");
  ok(field() >= 74 && field() <= 106, `erst wenn niemand hinsieht: es bleiben ${field() - 60}`);
  sow(4);
  look("summer");
  equal(field(), 240, "Mehrere Stufen auf einmal: gedüngt, das bleibt");
  for (let x = at.x - 12; x <= at.x - 3; x++) for (let z = at.z - 12; z <= at.z - 7; z++) grow(dimension.getBlock({ x, y: at.y, z }));
  look("summer");
  equal(field(), 300, "mit Absicht um eine Stufe: das bleibt");
  // Tauwetter
  await turn(32);
  equal([season(), snowfall() ?? null, heard.includes("adventure/four_seasons")], ["spring", null, false], "Frühling");
  equal([thaw(dimension, at.x + 6, at.z + 2), thaw(dimension, pool.x, pool.z), dimension.getBlock(pool).typeId], ["snow", "ice", "minecraft:water"], "es taut");
  dimension.setBlockType(pool, "minecraft:stone");
  await turn(40);
  await turn(48);
  ok(heard.includes("adventure/four_seasons"), "Ein ganzes Jahr");
  dimension.setWeather("Clear");
  await wait(3);
  pretend.biome = undefined;
  await rewind(before, wait);
}, { seconds: 30 });

probe("Dorffest", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } });
  const before = world.getAbsoluteTime();
  const heard = listen("festival", "feat");
  answer("festival_places", () => (running("festival") ? [{ x: at.x, y: at.y, z: at.z, name: "Probedorf" }] : []));
  const plan = ring(dimension, at);
  equal([plan.poles.length, plan.chains.length], [8, 8], "Ring auf freiem Platz");
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 6} ${at.z + 16} stone`);
  const tight = ring(dimension, at);
  ok(tight && tight.poles.every(p => p.x < at.x + 4), "Mast in der Wand");
  dimension.runCommand(`fill ${at.x + 4} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 6} ${at.z + 16} air`);
  await jump(35, 2000, wait);
  equal([running("festival")?.id, heard[0], ask("festival")?.treat.item], ["may", "festival:start", "kingdomsatwar:may_punch"], "Maifest");
  const here = type => dimension.getEntities({ type: `kingdomsatwar:festival_${type}` });
  equal([here("pole").length, here("garland").length], [8, 8], "Schmuck");
  const chain = here("garland")[0];
  ok(chain.getProperty("kingdomsatwar:span") > 5 && chain.getProperty("kingdomsatwar:span") < 7.5, `Spannweite ${chain.getProperty("kingdomsatwar:span")}`);
  ok(heard.includes("adventure/village_festival"), "Begrüßung");
  // die Leckerei am Mast
  me.getComponent("minecraft:inventory").container.addItem(new ItemStack("kingdomsatwar:bronze_coin", 10));
  answers(me, [0]);
  const pole = here("pole")[0];
  me.teleport({ x: pole.location.x + 1.5, y: pole.location.y, z: pole.location.z });
  await wait(3);
  await tap(act, pole);
  await wait(4);
  equal([total(me), count(me, "kingdomsatwar:may_punch")], [1, 1], "Maibowle für neun Bronze (sechs, mal Härte)");
  await jump(35, 15000, wait);
  firework(dimension, { x: at.x, y: at.y + 5, z: at.z }, [0xff5a4a, 0xffc640]);
  await wait(30);
  await jump(35, 17510, wait);
  equal([running("festival") ?? null, here("pole").length, here("garland").length, heard.at(-1)], [null, 0, 0, "festival:end"], "vorbei");
  await rewind(before, wait);
}, { seconds: 30 });

// Auch die eigene Siedlung feiert, sobald ein paar Leute dort wohnen (ein leeres Lager nicht)
probe("Dorffest in der eigenen Siedlung", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } });
  const before = world.getAbsoluteTime(), heard = listen("festival", "feat"), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z }, "Probestadt");
  const asked = () => ask("festival_places", { dimension, at: me.location, radius: 80 }, []).filter(place => place.name === "Probestadt").length;
  equal(asked(), 0, "ein leeres Lager feiert nicht");
  for (const job of ["farmer", "farmer", "miner", "lumberjack"]) spawnCitizen(town, job);
  equal([town.people.length, asked()], [4, 1], "vier Leute wohnen hier");
  await jump(35, 2000, wait);
  for (let i = 0; i < 30 && !heard.includes("adventure/village_festival"); i++) await wait(10);
  const poles = dimension.getEntities({ type: "kingdomsatwar:festival_pole", location: at, maxDistance: 12 });
  ok(poles.length >= 6 && heard.includes("adventure/village_festival"), `Fest am Banner: ${poles.length} Masten, ${heard}`);
  await jump(35, 17510, wait);
  equal(dimension.getEntities({ type: "kingdomsatwar:festival_pole" }).length, 0, "danach ist alles weggeräumt");
  endTown(town);
  await rewind(before, wait);
}, { seconds: 45 });
