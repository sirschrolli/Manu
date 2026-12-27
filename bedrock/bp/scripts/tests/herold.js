// Der Gildenherold gehört auf seinen Dorfplatz, und dort steht genau einer. Ziehen die Bewohner gerade erst ein oder ist die Mitte noch nicht geladen, sieht das Spiel ihn nur noch nicht:
// Früher stellte es nach fünf Sekunden einen zweiten dazu. Fehlt er wirklich, kommt einer nach – sobald alle da sind und die Mitte geladen ist, auf seinem Platz, einmal.
import { emit } from "../core/bus.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const HERALD = "kingdomsatwar:guild_herald", OLD = "probe_alt", X = 1511, Y = 150, Z = 904;
/** So weit vom Dorfplatz betreten sie das Dorf: weiter, als die Welt um sie herum mitläuft (vier Chunks) – und sieben Chunks vom Platz des Herolds */
const EDGE = 95, SPOT = { x: X - 13.5, y: Y, z: Z - 0.5 };
/** Ein Dorf, wie es das Verzeichnis der Bauwerke kennt (world/places.js), mit dem Herold auf dem Platz. */
const village = (dimension, s = 3) => ({
  id: "overworld/5,3", kind: "village_timber", x: X, y: Y, z: Z, dimension, turn: 0, entry: { s }, data: {},
  people: () => [{ id: HERALD, ...SPOT, occasion: "bewohner", details: { yaw: 315, home: { x: X - 14, y: Y, z: Z - 1 }, variant: 2, radius: 6 }, high: false }],
});

probe("Gildenherold", async ({ ok, equal, player, dimension, wait }) => {
  const pair = [(await player({ name: "Anna" })).me, (await player({ name: "Bert" })).me];
  const rim = await stage(dimension, { x: X + EDGE, y: Y, z: Z, size: 10 }), toRim = () => pair.forEach((me, i) => me.teleport({ x: X + EDGE + 0.5, y: Y, z: Z + 2 * i }));
  toRim();
  const square = await stage(dimension, { x: X, y: Y, z: Z, size: 24 });
  const there = () => {
    try {
      return !!dimension.getBlock({ x: X, y: Y, z: Z })?.typeId;
    } catch {
      return false;
    }
  };
  const heralds = () => dimension.getEntities({ type: HERALD, location: { x: X, y: Y, z: Z }, maxDistance: 140 });
  const enter = place => pair.forEach(me => emit("place_entered", { player: me, id: "village_timber", first: true, place }));
  const until = async (test, most = 100) => {
    for (let i = 0; i < most && !test(); i++) await wait(5);
    return !!test();
  };
  const leaveSquare = async () => {
    square.drop();
    return ok(await until(() => !there()), "die Dorfmitte bleibt geladen: So prüft es nichts");
  };
  const reachSquare = async () => {
    square.claim();
    return ok(await until(there), "die Dorfmitte lädt nicht");
  };
  try {
    // Er steht auf dem Platz, doch als die beiden am Rand ankommen, läuft das Land der Mitte noch nicht mit. (Den Block unter ihm verrät das Spiel dann nicht, ihn selbst meist schon:
    // `getEntities` sieht auch, was in geladenem Land ruht – gemessen auf sieben Chunks, auch mit SICHT=5)
    dimension.spawnEntity(HERALD, SPOT, { initialPersistence: true }).addTag(OLD);
    await wait(20);
    await leaveSquare();
    await until(() => !heralds().length, 60);
    enter(village(dimension));
    await wait(260);
    const seen = heralds().length;
    console.warn(`[KAW] HEROLD vom Rand aus zu sehen: ${seen}`);
    equal(heralds().filter(one => !one.hasTag(OLD)).length, 0, "am Dorfrand kommt kein zweiter");
    await reachSquare();
    await wait(260);
    equal(heralds().map(one => one.hasTag(OLD)), [true], `auf dem Dorfplatz steht der alte, und nur er (vom Rand aus zu sehen: ${seen})`);

    // Er fehlt wirklich. Solange die Mitte nicht geladen ist, geschieht nichts, und wer inzwischen fortgeht, ruft niemanden mehr herbei
    for (const one of heralds()) one.remove();
    await leaveSquare();
    enter(village(dimension));
    await wait(60);
    pair.forEach(me => me.teleport({ x: 0.5, y: 120, z: 0.5 }));
    await wait(40);
    await reachSquare();
    await wait(260);
    equal(heralds().length, 0, "niemand mehr im Dorf: Es kommt keiner");

    // Sie kommen wieder, zu zweit im selben Augenblick; die Bewohner ziehen gerade erst ein
    toRim();
    await wait(20);
    const moving = village(dimension, 2);
    enter(moving);
    await wait(260);
    equal(heralds().length, 0, "die Leute des Dorfs ziehen noch ein: Der Herold kommt vielleicht mit ihnen");
    moving.entry.s = 3;
    ok(await until(() => heralds().length), "alle sind da, nur er nicht: Es kommt keiner nach");
    await wait(260);
    const [herald, ...more] = heralds();
    equal(more.length, 0, "genau einer, obwohl zwei kamen");
    // Ein zweiter aus einer Welt von früher: Beim nächsten Betreten geht er, der auf dem Platz bleibt
    dimension.spawnEntity(HERALD, { x: SPOT.x + 9, y: Y, z: SPOT.z + 5 }, { initialPersistence: true }).addTag(OLD);
    await wait(10);
    equal(heralds().length, 2, "zwei wie früher");
    enter(moving);
    await wait(60);
    equal(heralds().map(one => one.id), [herald.id], "der zweite von früher ist fort, der auf seinem Platz bleibt");
    const { x, y, z } = herald.location;
    ok(Math.hypot(x - SPOT.x, z - SPOT.z) < 8 && Math.abs(y - Y) < 2, `auf dem Dorfplatz (${[x - X, y - Y, z - Z].map(n => n.toFixed(1))})`);
    ok(/^§6/.test(herald.nameTag) && herald.getDynamicProperty("kaw:place") === "overworld/5,3", `mit Titel, Namen und Heimat: ${herald.nameTag}`);
    enter(village(dimension));
    await wait(260);
    equal(heralds().length, 1, "beim nächsten Besuch kommt kein weiterer");
  } finally {
    await reachSquare();
    for (const one of heralds()) one.remove();
    pair.forEach(me => me.teleport({ x: 0.5, y: 120, z: 0.5 }));
    square.clean();
    rim.clean();
  }
}, { seconds: 200 });
