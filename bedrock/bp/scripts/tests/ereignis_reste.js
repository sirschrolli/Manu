// Was ein Ereignis jemandem vor die Augen legt, geht nicht mit ihm fort: Wer mitten im Sturm die Welt verlässt, aus der Asche in eine andere Welt gerät oder weit weg wieder
// aufwacht, sieht danach klar. Dazu, was sonst noch übrig bliebe: der Schmuck vom vorigen Fest und der Schneefall, der nach jedem Neustart von vorn begänne.
import { BlockPermutation, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { read } from "../core/store.js";
import { MOON, nextStart } from "../events/calendar.js";
import { DAY, eclipseDay } from "../events/clock.js";
import { running } from "../events/frame.js";
import { pretend } from "../events/land.js";
import { checkSeason } from "../events/seasons.js";
import { stormOf } from "../events/storms.js";
import { cure, turn } from "../events/vampire/blood.js";
import { lieDown, resting } from "../events/vampire/coffin.js";
import { fogOf, veilOf } from "../events/veil.js";
import { callEruption, eruptions, RUMBLE } from "../events/volcano.js";
import { setSnowfall, snowfall } from "../events/weather.js";
import { stage } from "./lib/boss.js";
import { clock, feast, jump, listen, rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

/** Was von unseren Ereignissen wirklich auf seinem Nebelstapel liegt. */
const fogs = me => me.fogSettings.getStack().filter(name => name.includes("event_"));
/** Alles auf einmal: Nebelstapel, was wir davon wissen, Tönung. */
const sight = me => [fogs(me), fogOf(me), veilOf(me)];
const CLEAR = [[], "", ""];
const nether = () => world.getDimension("nether");
/** Hinab in den Nether – sacht: Lädt das Land dort, fiele er sonst zu Tode. */
const descend = me => {
  me.addEffect("slow_falling", 1200, { showParticles: false });
  me.teleport({ x: 0.5, y: 100, z: 0.5 }, { dimension: nether() });
};
/** Mitten im Sommer (im Winter schneit unser eigener Schnee weiter, auch wenn das Spiel aufklart). */
const summer = async (dimension, wait) => {
  await jump(nextStart("summer") + 3, 6000, wait, 45);
  dimension.setWeather("Clear");
  setSnowfall();
  await wait(10);
};
const until = async (test, wait, most = 40) => {
  for (let i = 0; i < most && !test(); i++) await wait(5);
  return test();
};
const sandstorm = async (dimension, me, wait) => {
  pretend.biome = "desert";
  dimension.setWeather("Rain", 6000);
  return until(() => stormOf(me).sand > 0.75, wait);
};
const calm = dimension => {
  pretend.biome = undefined;
  dimension.setWeather("Clear");
};

probe("Reste: Sturm", async ({ ok, equal, player, dimension, at, wait }) => {
  const before = world.getAbsoluteTime(), heard = listen("sandstorm");
  let { me } = await player({ name: "Hanna" });
  await summer(dimension, wait);
  try {
    // Er verlässt die Welt mitten im Sandsturm; als er wiederkommt, ist der Himmel klar (den Nebelstapel hebt das Spiel mit seinem Spielstand auf: lib/wieder.js)
    ok(await sandstorm(dimension, me, wait), `kein Sandsturm: ${JSON.stringify(stormOf(me))}`);
    ok(fogs(me).length === 1 && /sandstorm_/.test(fogs(me)[0]), `im Sturm: ${fogs(me)}`);
    me = await away(me, async () => {
      calm(dimension);
      await wait(20);
    });
    await wait(45);
    equal(sight(me), CLEAR, "wieder da, der Himmel ist klar: Nebelstapel, Nebel, Tönung");
    // Er kommt zurück, während es noch stürmt: genau ein Nebel
    ok(await sandstorm(dimension, me, wait), "kein zweiter Sandsturm");
    me = await away(me, () => wait(20));
    ok(await until(() => stormOf(me).sand > 0.75, wait), "der Sturm findet ihn nicht wieder");
    equal(fogs(me).length, 1, `ein Nebel, nicht zwei: ${fogs(me)}`);
    // Aus dem Sturm in eine andere Welt: Dort ist die Luft klar, und kein Wind heult
    descend(me);
    await wait(30);
    equal([me.dimension.id, ...sight(me), stormOf(me).sand, heard.at(-1)], ["minecraft:nether", ...CLEAR, 0, "sandstorm:end"], "im Nether");
    // … und bei der Rückkehr tobt er wieder
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    ok(await until(() => fogs(me).length === 1 && /sandstorm/.test(fogOf(me)), wait), `zurück im Sturm: ${JSON.stringify(sight(me))}`);
    // Dasselbe im Schneefall des Winters
    calm(dimension);
    ok(await until(() => !fogs(me).length, wait), "der Sturm legt sich nicht");
    await jump(nextStart("winter") + 3, 6000, wait, 25);
    pretend.biome = "plains";
    setSnowfall({ left: 6000, thunder: false });
    ok(await until(() => fogOf(me) === "snowfall", wait), `kein Schneefall: ${JSON.stringify(sight(me))}`);
    descend(me);
    await wait(30);
    equal(sight(me), CLEAR, "im Nether schneit es nicht");
    // Der Schneefall zählt herunter, und das steht auch auf der Platte: Sonst begänne er nach jedem Neustart von vorn
    await wait(300);
    const saved = read(world, "kaw:snowfall")?.snow?.left;
    ok(snowfall().left < 5700 && saved - snowfall().left <= 80, `noch ${snowfall().left} Ticks Schnee, gespeichert sind ${saved}`);
  } finally {
    calm(dimension);
    setSnowfall();
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 90 });

probe("Reste: Asche und Finsternis", async ({ ok, equal, player, dimension, at, wait }) => {
  const before = world.getAbsoluteTime(), crater = { x: at.x, y: at.y, z: at.z };
  const { me: ada } = await player({ name: "Ada", at: { x: at.x + 13.5, y: at.y, z: at.z + 0.5 } }), { me: bodo } = await player({ name: "Bodo", at: { x: at.x + 13.5, y: at.y, z: at.z + 3.5 } });
  for (const me of [ada, bodo]) {
    me.addEffect("resistance", 2400, { amplifier: 4, showParticles: false });
    me.addEffect("fire_resistance", 2400, { showParticles: false });
  }
  const home = me => me.teleport({ x: at.x + 13.5, y: at.y, z: at.z + 0.5 }, { dimension }), ashen = me => fogOf(me) === "ash" && veilOf(me) === "asche" && fogs(me).length === 1;
  await summer(dimension, wait);
  try {
    // Einer bleibt in der Asche, den anderen holt etwas in eine andere Welt; dann verstummt der Berg
    callEruption(crater, RUMBLE + 100);
    ok(await until(() => ashen(ada) && ashen(bodo), wait), `keine Asche: ${JSON.stringify([sight(ada), sight(bodo)])}`);
    descend(ada);
    await wait(20);
    equal([sight(ada), ashen(bodo)], [CLEAR, true], "drüben fällt keine Asche, hier schon");
    callEruption(crater, 2390);
    await wait(20);
    home(ada);
    await wait(30);
    equal([eruptions().length, sight(ada), sight(bodo)], [0, CLEAR, CLEAR], "der Berg ist still, beide sehen klar");
    // Beide wachen weit weg wieder auf: Dort sieht niemand mehr nach dem Berg
    callEruption(crater, RUMBLE + 100);
    ok(await until(() => ashen(ada) && ashen(bodo), wait), "keine Asche beim zweiten Mal");
    for (const me of [ada, bodo]) me.teleport({ x: at.x + 700.5, y: 250, z: at.z + 0.5 });
    await wait(10);
    equal([sight(ada), sight(bodo)], [CLEAR, CLEAR], "weit weg von der Asche");
    callEruption(crater, 2399);
    await wait(5);
    [ada, bodo].forEach(home);

    // Die Dämmerung der Finsternis: Wer sie in einer anderen Welt verbringt, nimmt sie nicht mit – und wer erst danach wiederkommt, behält sie nicht
    let d = 1;
    while (!eclipseDay(d)) d++;
    await jump(d, 4300, wait, 25);
    ok(/^dunkel/.test(veilOf(ada)) && fogs(ada).length === 1, `keine Dämmerung: ${JSON.stringify(sight(ada))}`);
    descend(ada);
    await wait(30);
    equal(sight(ada), CLEAR, "im Nether dämmert nichts");
    await jump(d, 7000, wait, 45);
    home(ada);
    await wait(45);
    // (der Dunst der Jahreszeit darf bleiben: Der Tag der Finsternis liegt je nach Welt im Herbst)
    const season = /^(kingdomsatwar:event_)?(spring|summer|autumn|winter)_\d$/, plain = me => [fogs(me).filter(name => !season.test(name)), fogOf(me).replace(season, ""), veilOf(me)];
    equal([plain(ada), plain(bodo)], [CLEAR, CLEAR], "nach der Finsternis ist es für beide wieder hell");
  } finally {
    [ada, bodo].forEach(home);
    dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 3} ${at.z + 16} air`);
    await rewind(before, wait);
  }
}, { seconds: 90 });

/** Ein Dorf, das nur hier gefeiert wird – weit weg von allen Spielern. */
const VILLAGE = { x: 640, y: 150, z: -640 };
let feasting = false;
answer("festival_places", () => (feasting && running("festival") ? [{ ...VILLAGE, name: "Probedorf" }] : undefined));

probe("Reste: Schmuck vom vorigen Fest", async ({ ok, equal, player, dimension, wait }) => {
  await player({ name: "Fest" });
  const before = world.getAbsoluteTime(), place = await stage(dimension, { ...VILLAGE, size: 24 }), loaded = () => dimension.isChunkLoaded(VILLAGE);
  const here = type => dimension.getEntities({ type: `kingdomsatwar:festival_${type}` }).length, both = () => [here("pole"), here("garland")];
  feasting = true;
  try {
    const may = feast("may");
    await jump(may, 2000, wait);
    // (geschmückt wird gleich zu Beginn – war das Land da noch nicht geladen, beim nächsten Nachsehen, alle fünf Sekunden)
    await until(() => here("pole") > 0, wait);
    equal([running("festival")?.id, both()], ["may", [8, 8]], "das Dorf feiert");
    // Das Fest geht zu Ende, während niemand dort ist
    place.drop();
    ok(await until(() => !loaded() && !here("pole"), wait, 80), "das Dorf bleibt geladen");
    await jump(may, 17510, wait);
    // Beim nächsten Fest (acht Tage später ist es dasselbe) kommt wieder jemand vorbei
    await jump(may + MOON, 2000, wait);
    equal([running("festival")?.id, both()], ["may", [0, 0]], "das nächste Fest beginnt, dort ist niemand");
    place.claim();
    ok(await until(() => loaded() && here("pole") > 0, wait, 80), "das Dorf lädt nicht");
    await wait(130);                                              // (alle fünf Sekunden wird geschmückt)
    equal(both(), [8, 8], "ein Schmuck, nicht zwei");
    const from = new Set(dimension.getEntities({ type: "kingdomsatwar:festival_pole" }).map(pole => pole.getDynamicProperty("kaw:feast_day")));
    equal([...from], [may + MOON], "alle Masten gehören zu diesem Fest");
    // Wer am selben Tag fortgeht und wiederkommt, findet ihn noch vor
    place.drop();
    await until(() => !loaded() && !here("pole"), wait, 80);
    place.claim();
    ok(await until(() => loaded() && here("pole") > 0, wait, 80), "das Dorf lädt nicht wieder");
    await wait(130);
    equal(both(), [8, 8], "am selben Tag bleibt er stehen");
    await jump(may + MOON, 17510, wait);
    equal([running("festival") ?? null, both()], [null, [0, 0]], "danach ist alles fort");
  } finally {
    feasting = false;
    place.claim();
    await until(loaded, wait, 80);
    place.clean();
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 120 });

probe("Reste: aus dem Sarg geholt", async ({ ok, equal, player, dimension, at, wait }) => {
  const before = world.getAbsoluteTime(), { me } = await player({ name: "Vlad", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
  await clock(6000, wait);
  turn(me);
  const spot = { x: at.x + 3, y: at.y, z: at.z + 3 };
  try {
    for (const part of [0, 1]) dimension.setBlockPermutation({ ...spot, z: spot.z - part }, BlockPermutation.resolve("kingdomsatwar:coffin", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": part }));
    await wait(5);
    ok(lieDown(me, dimension.getBlock(spot)) && resting(me), "er legt sich nicht in den Sarg");
    // Ein Freund weckt nebenan einen Boss, und dessen Kampfwelt holt alle zu sich
    me.teleport({ x: 40.5, y: 100, z: 60.5 }, { dimension: nether() });
    await wait(15);
    const { x, z } = me.location;
    equal([resting(me), me.dimension.id, Math.round(x), Math.round(z)], [false, "minecraft:nether", 41, 61], "er steht auf, wo er jetzt ist, nicht wo in der Oberwelt sein Sarg liegt");
  } finally {
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    cure(me);
    dimension.runCommand(`fill ${spot.x} ${spot.y} ${spot.z - 1} ${spot.x} ${spot.y} ${spot.z} air`);
    world.setAbsoluteTime(before);
    await wait(5);
  }
}, { seconds: 30 });
