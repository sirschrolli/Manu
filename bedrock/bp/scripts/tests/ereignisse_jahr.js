// Jahreszeiten (Kalender, Schnee, Tauwetter, Felder) und Dorffeste.
import { ItemStack, world } from "@minecraft/server";
import { answer, ask } from "../core/bus.js";
import { count, total } from "../core/coins.js";
import { dayInSeason, days, LENGTH, monthly, MOON, nextStart, pretendCalendar, season, seasonOf, SEASONS, setLength, stretch, turnDays, untilMonthly } from "../events/calendar.js";
import { openLength } from "../events/admin.js";
import { DAY, day } from "../events/clock.js";
import { FEAST_DAY, firework, ring } from "../events/festival.js";
import { running } from "../events/frame.js";
import { pretend } from "../events/land.js";
import { grow } from "../events/crops.js";
import { tend } from "../events/fields.js";
import { checkSeason, jumpTo, settle, turned } from "../events/seasons.js";
import { melt } from "../events/thaw.js";
import { raining, realWeather, setSnowfall, snowfall } from "../events/weather.js";
import { spawnCitizen } from "../town/api.js";
import { feast, jump, listen, rewind, tap } from "./lib/ereignisse.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";

// Die Jahreszeiten werden länger, aber in einer bestehenden Welt springt nichts (dieselben Rechnungen wie Fix11WeltGameTests.calendar in Java)
probe("Kalender", async ({ ok, equal, player, wait }) => {
  const old = { days: MOON, ahead: 0 }, mod = (a, n) => ((a % n) + n) % n;
  const seasonIn = (known, d) => SEASONS[mod(Math.floor((d + known.ahead) / known.days), 4)], dayIn = (known, d) => mod(d + known.ahead, known.days) + 1;
  const bad = [];
  for (let today = 1; today < 200; today++) {
    const now = stretch(old, 32, today), name = seasonIn(old, today), last = today + 32 - dayIn(old, today) * 4;
    if (seasonIn(now, today) !== name || dayIn(now, today) !== dayIn(old, today) * 4) bad.push(`Tag ${today}: ${name} ${dayIn(old, today)}/8 wird ${seasonIn(now, today)} ${dayIn(now, today)}/32`);
    if (seasonIn(now, last) !== name || seasonIn(now, last + 1) === name || dayIn(now, last + 1) !== 1) bad.push(`Tag ${today}: Nach ${name} geht es nicht weiter`);
    for (const length of [4, 5, 7, 8, 31, 120]) if (seasonIn(stretch(now, length, today), today) !== name) bad.push(`Tag ${today}: Mit ${length} Tagen springt ${name}`);
  }
  equal(bad.slice(0, 5), [], "die laufende Jahreszeit geht an derselben Stelle weiter");
  equal([stretch(old, 32, 2), stretch(old, 32, 0)], [{ days: 32, ahead: 9 }, { days: 32, ahead: 0 }], "Tag 3 von 8 wird Tag 12 von 32; eine neue Welt beginnt am ersten Frühlingstag");
  // Dasselbe in dieser Welt: Herbst, Tag 3 von 8, und noch kein Kalender
  const { me } = await player({ mode: "Creative" }), before = world.getAbsoluteTime(), kept = pretendCalendar();
  try {
    world.setAbsoluteTime(18 * DAY + 1000);
    await wait(2);
    equal([season(), dayInSeason(day()) + 1, days(), turnDays()], ["autumn", 12, 32, 6], "die alte Welt geht über");
    const seen = SEASONS.map(name => [name, dayInSeason(nextStart(name)), seasonOf(nextStart(name) - 1) !== name]);
    equal(seen, SEASONS.map(name => [name, 0, true]), "die nächsten Jahreszeiten");
    // Feste und Wettbewerbe: alle acht Tage, gleich wie lang die Jahreszeiten sind; sind sie kürzer, einmal in jeder
    equal(Array.from({ length: 40 }, (_, d) => d).filter(d => monthly(d, FEAST_DAY)), [3, 11, 19, 27, 35], "Feste wie bisher");
    for (const length of [4, 5, 6, 7, 8, 9, 12, 32, 120]) {
      setLength(length);
      const feasts = new Set();
      let far = 0;
      for (let d = 0; d < length * 4; d++) {
        far = Math.max(far, untilMonthly(FEAST_DAY, d), untilMonthly(6, d));
        if (monthly(d, FEAST_DAY)) feasts.add(seasonOf(d));
      }
      ok(days() === length && season() === "autumn" && feasts.size === 4 && far < MOON, `${length} Tage: ${season()}, Feste in ${[...feasts]}, höchstens ${far} Tage hin`);
    }
    // Der Spielleiter stellt es ein
    setLength(32);
    const at = dayInSeason(day());
    answers(me, [[16]]);
    await openLength(me);
    equal([season(), days(), Math.abs(dayInSeason(day()) + 1 - (at + 1) / 2) <= 1], ["autumn", 16, true], "eingestellt auf sechzehn");
    setLength(4000);
    equal(days(), LENGTH.max, "höchstens 120");
    setLength(32);
    // Er springt zum Winter: Der beginnt mit seinem ersten Tag, das Laub des Herbstes färbt sich nach und nach
    jumpTo("winter");
    await wait(1);
    equal([season(), dayInSeason(day())], ["winter", 0], "der erste Wintertag");
    const autumn = nextStart("autumn");
    equal([0, 2, 5, 20].map(d => Math.round(turned(autumn + d) * 100)), [17, 50, 100, 100], "in sechs Tagen umgefärbt");
  } finally {
    pretendCalendar(kept);
    setSnowfall();
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 30 });

probe("Jahreszeiten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player();
  const before = world.getAbsoluteTime();
  const heard = listen("season", "feat");
  pretend.biome = "plains";
  const turn = async d => {
    await jump(d, 1000, wait, 0);
    checkSeason();
  };
  const winter = nextStart("winter");
  await turn(winter - 1);
  await turn(winter);
  equal([season(), heard.filter(h => h.startsWith("season")).length], ["winter", 2], "der Winter beginnt");
  ok(snowfall()?.left > 20000 && raining(), `erster Schnee: ${JSON.stringify(snowfall())}`);
  // Schnee bleibt liegen, Wasser gefriert – nicht unter der Fackel, nicht in der Wüste
  const pool = { x: at.x + 8, y: at.y - 1, z: at.z + 8 };
  dimension.setBlockType({ ...pool, y: pool.y - 1 }, "minecraft:stone");                          // (Eis über Luft wäre ein Dach und taute nie)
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
  await turn(nextStart("spring"));
  equal([season(), snowfall() ?? null, heard.includes("adventure/four_seasons")], ["spring", null, false], "Frühling");
  const corner = v => Math.floor(v / 16) * 16, lies = () => [dimension.getBlock({ x: at.x + 6, y: at.y, z: at.z + 2 }).typeId, dimension.getBlock(pool).typeId];
  for (const steps = melt(dimension, corner(pool.x), corner(pool.z), { all: true }); !steps.next().done;);
  equal(lies(), ["minecraft:air", "minecraft:water"], "es taut (mehr dazu: tauen.js)");
  dimension.setBlockType(pool, "minecraft:stone");
  dimension.setBlockType({ ...pool, y: pool.y - 1 }, "minecraft:air");
  await turn(nextStart("summer"));
  await turn(nextStart("autumn"));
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
  const may = feast("may");
  await jump(may, 2000, wait);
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
  await jump(may, 15000, wait);
  firework(dimension, { x: at.x, y: at.y + 5, z: at.z }, [0xff5a4a, 0xffc640]);
  await wait(30);
  await jump(may, 17510, wait);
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
  const may = feast("may");
  await jump(may, 2000, wait);
  for (let i = 0; i < 30 && !heard.includes("adventure/village_festival"); i++) await wait(10);
  const poles = dimension.getEntities({ type: "kingdomsatwar:festival_pole", location: at, maxDistance: 12 });
  ok(poles.length >= 6 && heard.includes("adventure/village_festival"), `Fest am Banner: ${poles.length} Masten, ${heard}`);
  await jump(may, 17510, wait);
  equal(dimension.getEntities({ type: "kingdomsatwar:festival_pole" }).length, 0, "danach ist alles weggeräumt");
  endTown(town);
  await rewind(before, wait);
}, { seconds: 45 });
