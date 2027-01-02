// Minecrafts Endstadt samt Endschiff soll es nicht geben: In der Java-Mod steht die Sternwarte an ihrer Stelle. Bedrock kennt keinen Schalter dafür, und ein anderes Biom hilft
// im Ende nicht (ersetzen lassen sich nur Biome der Oberwelt und des Nethers, gemessen auf 1.26.71). Wo Minecraft eine Stadt baut, sagt aber der Weltsame: das Raster (vanilla.js:
// `spots`) und die Höhe des Landes dort. Darum verschwindet jede, lange bevor jemand sie sehen kann: Diese Datei lädt ihr Land voraus, nimmt sie samt ihren Shulkern fort und
// merkt sich die Stelle. Sie steht frei auf dem Endstein, darunter fehlt danach nichts; Choruspflanzen und alles, was von uns ist, bleiben.
//
//   await tidy(dimension, kasten)      // bevor hier etwas von uns entsteht: Eine Stadt, die hineinragt, ist danach fort
//
// Nichts, was ein Spieler schon gesehen haben kann, darf verschwinden: In Land, das eine frühere Fassung erzeugt hat, bleibt sie für immer stehen (`KEPT`) – dort fehlt die Marke, die
// der Weltgenerator seither in jeden neuen Chunk setzt (tools/kaw/cities.py) –, und ebenso, wenn in neuem Land schon jemand in ihrer Nähe ist, ehe das Räumen beginnt.
import { BlockTypes, BlockVolume, system, world } from "@minecraft/server";
import { everyoneIn } from "../core/everyone.js";
import { book } from "../core/store.js";
import { every, job, report } from "../core/time.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { cubes, turn, work } from "./pace.js";
import { BUILDING, CELL, isSettled, placesNear } from "./places.js";
import { spots } from "./vanilla.js";

const END = "minecraft:the_end", BIOME = "minecraft:the_end", AIR = "minecraft:air";
const mc = names => names.split(" ").map(name => `minecraft:${name}`).filter(id => BlockTypes.get(id));
let lists;
/** Woran man sie erkennt; was sonst zu ihr gehört (gezählt an drei Städten). Zuerst fällt, was an einer Wand hängt: Sonst bliebe es als Gegenstand liegen */
const names = () => (lists ??= { signs: { includeTypes: mc("purpur_block purpur_pillar purpur_stairs end_bricks") }, parts: [
  mc("wall_banner standing_banner ladder frame end_rod dragon_head brewing_stand chest ender_chest"),
  mc("purpur_block purpur_pillar purpur_stairs purpur_slab purpur_double_slab end_bricks end_brick_stairs end_stone_brick_slab end_stone_brick_double_slab magenta_stained_glass magenta_stained_glass_pane obsidian"),
] });
const LITTER = /^minecraft:(?:banner|ladder|frame|end_rod|dragon_head|brewing_stand|chest|ender_chest|elytra|purpur_\w+|end_bricks|magenta_stained_glass)$/;
/** Niedriger als LOWEST liegt keine Stadt, höher als TOP reicht keine */
const LOWEST = 60, BASE = 48, TOP = 255;
/** So viele Chunks weit reicht sie samt Schiff von ihrem Anfang nach Nordwesten und nach Südosten (gemessen: 56 und 105 Blöcke). Reicht eine doch einmal bis NEAR Chunks an den Rand,
 *  geht es nebenan weiter, höchstens PATCHES Stücke: Das Endschiff schwebt ein Stück neben der Stadt, ohne Verbindung. */
const WEST = 4, EAST = 6, NEAR = 1, PATCHES = 6, REACH = 170;
/** So nah war jemand an ihrem Land, dass er sie gesehen haben kann: Dann bleibt sie. */
const SEEN = 128;
/** Die Marke in jedem Chunk, der mit dieser Fassung entstand, und so oft (alle fünf Ticks) wird auf sie gewartet */
const MARK = "kingdomsatwar:site_hush", PATIENCE = 24;
/** So oft (alle zehn Ticks) wird nachgesehen, ehe feststeht, dass hier doch keine ist */
const WAITS = 5;
/** So weit wird vorausgeräumt: Weiter sieht im Ende niemand. Wer fliegt, für den zählt auch, wo er in so vielen Sekunden ist */
const AHEAD = 512, SOON = 8;
/** Schneller fliegt niemand (Blöcke je Sekunde): Dann hat ihn etwas versetzt */
const FASTEST = 90;
/** Die zwanzig Endtransittore stehen im Kreis um die Hauptinsel; wer hindurchgeht, kommt in derselben Richtung so weit draußen heraus */
const GATES = 96, AT_GATE = 64, OUT = 1040;
export const GONE = 1, KEPT = 2;

/** Erledigte Stellen: Feld im Raster -> GONE (geräumt, oder da war keine) oder KEPT (altes Land) */
const cities = book("kaw:endstaedte", () => ({})), running = new Map(), failed = new Map();
export const mark = (key, how) => {
  cities.data[key] = how;
  cities.touch();
};
/** Für Proben: `on` hält den Räumer an; was bisher geschah; was aus einer Stelle wurde (0: noch offen) */
export const hold = { on: false }, tally = { spots: 0, cities: 0, blocks: 0, shulkers: 0 }, fate = key => cities.data[key] ?? 0;

/** Könnte hier eine stehen? Der Weltsame kennt die Höhe des Landes, und Minecraft misst sie an vier Ecken: bei 7, 7 im ersten Chunk und fünf Blöcke daneben, je nach Drehung zu
 *  einer anderen Seite. (In schon erzeugtem Land antwortet er eher zu hoch als zu niedrig.) */
export function possible(dimension, { x, z }) {
  const high = (a, b) => {
    const at = dimension.calculateClosestBiomeFromSeed({ x: x + a, y: 64, z: z + b }, BIOME, { boundingSize: { x: 128, y: 128, z: 128 } });
    return Boolean(at && at.x === x + a && at.z === z + b && at.y >= LOWEST);
  };
  return high(7, 7) && [2, 12].some(a => high(a, 7) && [2, 12].some(b => high(7, b) && high(a, b)));
}

/** Kästen dessen, was von uns hier steht oder gerade entsteht */
const ours = (dimension, { x, z }) => placesNear(dimension, { x, z }, 420, undefined, true).filter(place => place.entry.s >= BUILDING).map(place => place.box);
const inside = (b, { x, y, z }) => x >= b.x0 - 1 && x <= b.x1 + 1 && y >= b.y0 - 1 && y <= b.y1 + 1 && z >= b.z0 - 1 && z <= b.z1 + 1;

/** Räumt ein geladenes Stück. Gibt zurück, wie viele Blöcke es waren und in welchen Nachbarstücken noch etwas sein kann: { found, beyond: Set("dx,dz") } */
function* sweep(dimension, { x0, z0, x1, z1 }, own) {
  const out = { found: 0, beyond: new Set() }, { signs, parts } = names();
  for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    if (!marked(dimension, x, z)) continue;
    const halves = [[BASE, 127], [128, TOP]].map(([low, high]) => new BlockVolume({ x, y: low, z }, { x: x + 15, y: high, z: z + 15 })).filter(half => dimension.containsBlock(half, signs, true));
    yield;
    if (!halves.length) continue;
    const near = own.filter(b => b.x0 - 1 <= x + 15 && b.x1 + 1 >= x && b.z0 - 1 <= z + 15 && b.z1 + 1 >= z);
    let here = 0;
    yield* turn(dimension, x + 8, z + 8, cubes(x, BASE, z, { x: 16, y: 112, z: 16 }));
    for (const types of parts) for (const half of halves) {
      const filter = { includeTypes: types };
      if (!near.length) {
        const n = dimension.getBlocks(half, filter, true).getCapacity();
        if (n) dimension.fillBlocks(half, AIR, { blockFilter: filter });
        here += n;
      } else for (const at of dimension.getBlocks(half, filter, true).getBlockLocationIterator()) {
        if (near.some(b => inside(b, at))) continue;
        dimension.setBlockType(at, AIR);
        here++;
      }
      yield;
    }
    if (!here) continue;
    out.found += here;
    const close = NEAR * 16, a = x < x0 + close ? -1 : x > x1 - close ? 1 : 0, b = z < z0 + close ? -1 : z > z1 - close ? 1 : 0;
    for (const side of [`${a},0`, `0,${b}`, `${a},${b}`]) if (side !== "0,0") out.beyond.add(side);
  }
  return out;
}
/** Ihre Shulker, und was beim Räumen doch abfiel */
function empty(dimension, { x0, z0, x1, z1 }, own) {
  let n = 0;
  for (const thing of dimension.getEntities({ location: { x: x0, y: BASE, z: z0 }, volume: { x: x1 - x0 + 1, y: TOP - BASE, z: z1 - z0 + 1 } })) {
    const guard = thing.typeId === "minecraft:shulker" && !thing.getDynamicProperty("kaw:place"), litter = thing.typeId === "minecraft:item" && LITTER.test(thing.getComponent("minecraft:item")?.itemStack.typeId ?? "");
    if ((!guard && !litter) || own.some(b => inside(b, thing.location))) continue;
    if (guard) n++;
    thing.remove();
  }
  return n;
}

/** Trägt dieser Chunk die Marke, die der Weltgenerator seit dieser Fassung in jeden setzt (tools/kaw/cities.py)? In älterem Land fehlt sie. */
const marked = (dimension, x, z) => dimension.getBlock({ x: (x >> 4) * 16 + 8, y: 0, z: (z >> 4) * 16 + 8 })?.typeId === MARK;
/** Ist hier alles neu? (Die Marken kommen als Letztes, nach Pflanzen und Erzen: ein wenig warten. Fehlt danach noch eine, gilt das Land als alt.) */
async function fresh(dimension, { x0, z0, x1, z1 }) {
  for (let i = 0; i < PATIENCE; i++) {
    let all = true;
    for (let x = x0; x <= x1 && all; x += 16) for (let z = z0; z <= z1 && all; z += 16) all = marked(dimension, x, z);
    if (all) return true;
    await system.waitTicks(5);
  }
  return false;
}
/** Wie weit ist der nächste Spieler von diesem Kasten weg? */
const away = ({ x0, z0, x1, z1 }) => Math.min(...everyoneIn(END).map(({ location: { x, z } }) => Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1))));
/** Das Land, auf dem eine Stadt samt Schiff steht, in ganzen Chunks */
const grounds = ({ x, z }) => ({ x0: x - WEST * 16, z0: z - WEST * 16, x1: x + EAST * 16 + 15, z1: z + EAST * 16 + 15 });

/** Räumt eine Stelle ({ x, z, key } aus `spots`), so weit ihre Stadt reicht – oder merkt sich, dass sie bleibt. (Räumt sie schon jemand, wartet man nur mit.) */
export function clear(dimension, spot) {
  let task = running.get(spot.key);
  if (!task) running.set(spot.key, (task = remove(dimension, spot).finally(() => running.delete(spot.key))));
  return task;
}
const keep = (spot, why) => {
  mark(spot.key, KEPT);
  trace("Endstadt bleibt", spot.key, spot.x, spot.z, why);
};
async function remove(dimension, spot) {
  const first = grounds(spot), wide = first.x1 - first.x0 + 1, seen = new Set(["0,0"]), left = [[0, 0]];
  tally.spots++;
  if (!possible(dimension, spot)) return mark(spot.key, GONE);
  let blocks = 0, shulkers = 0, stays;
  for (let n = 0; left.length && n < PATCHES && !stays; n++) {
    const [i, j] = left.shift(), box = { x0: first.x0 + i * wide, z0: first.z0 + j * wide, x1: first.x1 + i * wide, z1: first.z1 + j * wide };
    // (ganz fertig ist ein Chunk erst, wenn auch seine Nachbarn da sind: ringsum einen mehr laden)
    await withLoaded(dimension, { x0: box.x0 - 16, z0: box.z0 - 16, x1: box.x1 + 16, z1: box.z1 + 16 }, async () => {
      // Was jemand gesehen haben kann, bleibt: in Land von früher immer, in neuem, wenn schon jemand in der Nähe ist
      if (!n) stays = !(await fresh(dimension, box)) ? "altes Land" : away(box) < SEEN ? "jemand ist da" : undefined;
      if (stays) return;
      const own = ours(dimension, spot), beyond = new Set();
      let here = 0;
      // (so oft, bis nichts mehr nachkommt: Auch in geladenen Chunks erscheinen ihre Blöcke manchmal erst einen Augenblick später, und ihre Wesen immer)
      for (let quiet = 0, k = 0; quiet < (n || here ? 2 : WAITS) && k < 14; k++) {
        const { found, beyond: more } = await work(sweep(dimension, box, own), "Endstadt"), gone = here + found ? empty(dimension, box, own) : 0;
        for (const side of more) beyond.add(side);
        here += found;
        shulkers += gone;
        quiet = found || gone ? 0 : quiet + 1;
        await system.waitTicks(10);
      }
      blocks += here;
      trace("Endstadt", spot.key, "Stück", `${i},${j}`, "Blöcke", here, "weiter", [...beyond].join(" "));
      for (const side of beyond) {
        const [a, b] = side.split(",").map(Number), key = `${i + a},${j + b}`;
        if (!seen.has(key)) seen.add(key), left.push([i + a, j + b]);
      }
    }, "stadt");
  }
  if (stays) return keep(spot, stays);
  mark(spot.key, GONE);
  tally.blocks += blocks;
  tally.shulkers += shulkers;
  if (blocks) tally.cities++, trace("Endstadt fort", spot.key, spot.x, spot.z, "Blöcke", blocks, "Shulker", shulkers);
}

/** Was in diesem Kasten vielleicht von einer Stadt steht, die bleibt: Kästen, denen der Bauhof ausweicht */
export const standing = (dimension, { x0, z0, x1, z1 }) => (dimension.id === END ? [...spots("city", { x0: x0 - REACH, z0: z0 - REACH, x1: x1 + REACH, z1: z1 + REACH })] : [])
  .filter(spot => fate(spot.key) === KEPT && possible(dimension, spot)).map(grounds);

/** Bevor in diesem Kasten etwas von uns entsteht: Eine Stadt, die hineinragt, ist danach fort. */
export async function tidy(dimension, { x0, z0, x1, z1 }) {
  if (dimension.id !== END || !cities.data.since) return;
  for (const spot of [...spots("city", { x0: x0 - REACH, z0: z0 - REACH, x1: x1 + REACH, z1: z1 + REACH })]) if (!cities.data[spot.key]) await clear(dimension, spot);
}

/** Wo vor dieser Fassung schon jemand war, bleibt sie stehen. */
function* old() {
  for (const id of world.getDynamicPropertyIds()) {
    const [, lx, lz] = /^kaw:orte\/end\/(-?\d+),(-?\d+)$/.exec(id) ?? [];
    if (lx === undefined) continue;
    for (let i = 0; i < 256; i++) {
      if (i % 32 === 0) yield;
      const cx = Number(lx) * 16 + (i >> 4), cz = Number(lz) * 16 + (i & 15);
      if (!isSettled("end", cx, cz)) continue;
      for (const { key } of spots("city", { x0: cx * CELL - REACH, z0: cz * CELL - REACH, x1: (cx + 1) * CELL + REACH, z1: (cz + 1) * CELL + REACH })) cities.data[key] = KEPT;
    }
  }
  cities.data.since = 1;
  cities.touch();
}

/** Wo jemand vor etwa einer Sekunde war und wie schnell er seitdem unterwegs ist: { x, z, tick, dx, dz } (Blöcke je Sekunde) */
const trail = new Map();
/** Von wo aus könnte bald jemand eine sehen? Wo er ist, wohin er fliegt, und wo er herauskommt, wenn er durch das Tor neben sich geht */
function* watchers(player) {
  const { x, z } = player.location, now = system.currentTick;
  let last = trail.get(player.id);
  if (!last || now - last.tick >= 16) {
    const time = last && now - last.tick < 100 ? (now - last.tick) / 20 : Infinity;
    trail.set(player.id, (last = { x, z, tick: now, dx: last ? (x - last.x) / time : 0, dz: last ? (z - last.z) / time : 0 }));
  }
  yield { x, z };
  const pace = Math.hypot(last.dx, last.dz);
  if (pace > 3 && pace < FASTEST) yield { x: x + last.dx * SOON, z: z + last.dz * SOON };
  if (Math.hypot(x, z) > GATES + AT_GATE) return;
  for (let i = 0; i < 20; i++) {
    const dx = Math.cos((i * Math.PI) / 10), dz = Math.sin((i * Math.PI) / 10);
    if (Math.hypot(x - dx * GATES, z - dz * GATES) < AT_GATE) yield { x: dx * OUT, z: dz * OUT };
  }
}
/** Welche Stelle ist als Nächste dran? Die nächste, die noch offen ist */
function next() {
  const players = everyoneIn(END), wanted = new Map();
  for (const player of players) for (const at of watchers(player)) {
    for (const spot of spots("city", { x0: at.x - AHEAD, z0: at.z - AHEAD, x1: at.x + AHEAD, z1: at.z + AHEAD })) {
      if (!cities.data[spot.key]) wanted.set(spot.key, [spot, Math.min(wanted.get(spot.key)?.[1] ?? Infinity, Math.hypot(spot.x - at.x, spot.z - at.z))]);
    }
  }
  return [...wanted.values()].sort((a, b) => a[1] - b[1])[0]?.[0];
}
let busy = false;
async function look() {
  if (busy || hold.on || !cities.data.since || !everyoneIn(END).length) return;
  busy = true;
  try {
    for (let spot = next(); spot && !hold.on; spot = next()) {
      try {
        await clear(world.getDimension(END), spot);
      } catch (error) {
        // (gerade ist zu viel anderes geladen: beim nächsten Mal)
        if (error instanceof NotNow) return;
        report("Endstadt", error);
        failed.set(spot.key, (failed.get(spot.key) ?? 0) + 1);
        if (failed.get(spot.key) > 2) mark(spot.key, KEPT);
        return;
      }
    }
  } finally {
    busy = false;
  }
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
world.afterEvents.worldLoad.subscribe(() => {
  if (!cities.data.since) job(old(), "Endstädte in altem Land merken");
  every(20, look, "Endstädte");
});
