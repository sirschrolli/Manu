// Wann erfährt jemand, in wessen Land er steht (war/realm/land.js)? Der Nutzer sah beim schnellen Wechsel zwischen den Grafschaften jedes Mal das Banner (26.12.2026).
import { probe } from "./lib/probe.js";
import { placeFor, tidings } from "../war/realm/land.js";

const LOOK = 40;
const someone = () => ({ lines: {}, big: -1200, fresh: new Set() });
/** Geht einen Weg ab: [[Land, Blicke, Blöcke je Sekunde, neu?] …]; was dabei gesagt wird, mit dem Land. */
function walk(own, way, start = { t: 100, x: 0 }) {
  const said = [];
  for (const [land, looks, speed, isNew] of way) {
    for (let i = 0; i < looks; i++) {
      start.t += LOOK;
      start.x += speed * 2;
      const news = tidings(own, land, { x: start.x, z: 0 }, start.t, !!isNew && i === 0);
      if (news) said.push(`${news} ${land}`);
    }
  }
  return said;
}

probe("krieg_grenzgang", ({ equal }) => {
  const flyer = someone(), at = { t: 100, x: 0 };
  equal(walk(flyer, [["a", 6, 20, true], ["b", 6, 20, true], ["c", 8, 20, true], ["d", 5, 20, true]], at), [], "wer schnell über vier neue Grafschaften fliegt, sieht kein Banner");
  equal(walk(flyer, [["d", 6, 0]], at), ["big d"], "bleibt er in der letzten, stellt sie sich vor");
  equal(walk(flyer, [["c", 6, 4], ["b", 5, 4]], at), ["line c", "line b"], "zwei Banner in derselben Minute gibt es nicht, die Zeile schon");
  equal(walk(flyer, [["b", 40, 0], ["c", 6, 4]], at), ["big c"], "später stellt sich auch die übersprungene vor");
  const wanderer = someone(), now = { t: 100, x: 0 };
  equal(walk(wanderer, [["a", 10, 4]], now), [], "wer eben erst in die Welt kommt, liest über bekanntes Land nichts");
  equal(walk(wanderer, [["b", 1, 4], ["a", 1, 4], ["b", 1, 4], ["a", 2, 4], ["b", 1, 4], ["a", 3, 4]], now), [], "an der Grenze hin und her: nichts");
  equal(walk(wanderer, [["b", 5, 4], ["a", 5, 4], ["b", 5, 4], ["a", 5, 4]], now), ["line b", "line a"], "langsamer hin und her: jedes Land einmal");
  equal(walk(wanderer, [["a", 95, 1], ["b", 5, 4]], now), ["line b"], "nach drei Minuten wieder");
});

// Wo steht der Stein an der Grenze zweier Reiche? Auf gewachsenem Boden, nicht neben Gebautem oder Wasser (RealmBorders.spot) und nie in einem Spieler.
probe("Grenzsteine der Reiche finden ihren Platz", async ({ equal, dimension, at, player, wait }) => {
  const { me } = await player(), x0 = Math.floor(at.x) + 5, y = Math.floor(at.y), z0 = Math.floor(at.z) + 5, before = new Map();
  const set = (dx, dy, dz, id) => {
    const spot = { x: x0 + dx, y: y + dy, z: z0 + dz }, name = `${dx} ${dy} ${dz}`;
    if (!before.has(name)) before.set(name, [spot, dimension.getBlock(spot).permutation]);
    dimension.setBlockType(spot, id);
  };
  const place = () => {
    const spot = placeFor(dimension, { x: x0, z: z0 });
    return spot?.location ? [spot.location.x - x0, spot.location.y - y, spot.location.z - z0] : spot ?? "keiner";
  };
  try {
    me.teleport({ x: x0 - 4.5, y, z: z0 - 4.5 }, { keepVelocity: false });
    for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) set(dx, -1, dz, "minecraft:grass_block");
    await wait(4);
    equal(place(), [0, 0, 0], "auf der Wiese genau an der Marke");
    set(1, 0, 0, "minecraft:oak_planks");
    equal(place(), [-1, 0, 0], "neben einem Brett weicht er aus");
    set(1, 0, 0, "kingdomsatwar:border_stone");
    equal(place(), [-1, 0, 0], "nie zwei Steine nebeneinander");
    set(1, 0, 0, "minecraft:short_dry_grass");
    equal(place(), [0, 0, 0], "trockenes Gras daneben stört nicht");
    set(1, 0, 0, "minecraft:air");
    set(0, 0, 0, "minecraft:flower_pot");
    equal(place(), "keiner", "ein Blumentopf ist nicht wild gewachsen");
    set(0, 0, 0, "minecraft:air");
    set(1, -2, 0, "minecraft:stone");                                       // (die Probenplatte ist dünn: Sonst läuft es in die Tiefe)
    set(1, -1, 0, "minecraft:water");
    equal(place(), [-1, 0, 0], "nicht am Wasser");
    for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) set(dx, -1, dz, "minecraft:stone_bricks");
    equal(place(), "keiner", "auf einem gebauten Platz steht keiner");
    for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) set(dx, -1, dz, "minecraft:grass_block");
    me.teleport({ x: x0 + 0.5, y, z: z0 + 0.5 }, { keepVelocity: false });
    await wait(4);
    equal(place(), "later", "nicht in einen Spieler hinein");
    me.teleport({ x: x0 - 4.5, y, z: z0 - 4.5 }, { keepVelocity: false });
    await wait(4);
    equal(place(), [0, 0, 0], "ist er fort, geht es");
  } finally {
    for (const [spot, permutation] of before.values()) dimension.setBlockPermutation(spot, permutation);
  }
}, { seconds: 40 });
