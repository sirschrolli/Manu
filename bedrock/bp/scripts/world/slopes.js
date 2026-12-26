// Böschungen: Der Weltgenerator stellt jedes Bauwerk auf eine ebene Platte (tools/kaw/puzzle.py: `beard_box`), wie steil das Land auch ist und ob dort Wasser steht.
// Am Hang ragte sie fünf Blöcke dick frei über das Tal, im See stand sie mit scharfen Ecken im Wasser. Ist ein Bauwerk eingetroffen, sieht diese Datei nach, wo das
// Land vor der Platte abfällt, und schüttet dort einen natürlichen Hang an: mit dem Boden, der oben liegt, an manchen Stellen breiter, an manchen schmaler.
// Und wo die Platte in einen Berg schneidet, liegt am Fuß der senkrechten Wand Geröll, statt dass sie wie ein Steinbruch gerade aus dem Boden kommt.
// Abgetragen wird nichts, und wo das Land eben ist, geschieht nichts.
//
// `entry.b` im Verzeichnis merkt sich, dass hier noch nachzusehen ist – auch über einen Neustart hinweg.
import { on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { sweep } from "./build.js";
import { PUZZLE } from "./generated/puzzle.js";
import { SITES } from "./generated/sites.js";
import { byGenerator } from "./grid.js";
import { isNatural, Relief, under } from "./ground.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { work } from "./pace.js";
import { DEEP } from "./layers.js";
import { placesNear, spin } from "./places.js";
import { calm } from "./pulse.js";
import { Slate } from "./slate.js";

/** So weit reicht die Platte höchstens über das Bauwerk hinaus, so breit wird der Hang davor, ab so vielen Blöcken Gefälle lohnt er sich */
const PLATE = 13, WIDTH = 14, DROP = 3, AROUND = PLATE + WIDTH;
/** Ab dieser Höhe ist es eine Wand, so weit reicht das Geröll höchstens von ihr weg, und so weit bleibt es vom Bauwerk fort */
const WALL = 5, SCREE = 6, FREE = 5;
const ROCK = /:(?:stone|granite|diorite|andesite|tuff|calcite|deepslate|dripstone_block|cobblestone|mossy_cobblestone|bedrock|magma|\w+_ore)$/;
const SEA = 62, LOG = /_log$|_wood$|_stem$/, WEED = /kelp|seagrass/, PLANTS = /grass|fern|flower|bush|litter|petals|snow_layer|daisy|tulip|dandelion|poppy|bluet|orchid|allium/;
/** Woraus der Hang tief drinnen besteht */
const core = id => (/clay|terracotta/.test(id) ? "minecraft:hardened_clay" : /red_sand/.test(id) ? "minecraft:red_sandstone" : /sand/.test(id) ? "minecraft:sandstone" : "minecraft:stone");
/** Sanfte Wellen zwischen 0 und 1, überall gleich */
const wave = (x, z) => 0.5 + 0.25 * (Math.sin(x * 0.29 + 1.9 * Math.sin(z * 0.17)) + Math.sin(z * 0.33 + 1.7 * Math.sin(x * 0.21 + 2)));
/** Ein fester Würfel je Säule, 0 bis 1 */
const dice = (x, z) => {
  const s = Math.sin(x * 127.1 + z * 311.7) * 43758.5453;
  return s - Math.floor(s);
};

/** Gehört diese Säule der Welt zum Grundriss? */
function footprintOf({ x, z, turn, spec: { rows } }) {
  if (!rows?.length) return () => true;
  return (px, pz) => {
    const [a, c] = spin(px - x, pz - z, (4 - turn) % 4), row = c - rows[0];
    return row >= 0 && 2 * row + 2 < rows.length && a >= rows[1 + 2 * row] && a <= rows[2 + 2 * row];
  };
}
const floorOf = place => place.y - 1 + (SITES[place.kind].ground === "rock" ? 31 : 0);
/** Von manchem Bauwerk ist oben nur ein kleiner Teil zu sehen (das Brunnenhaus über den Stollen, die Kapelle über der Gruft): Nur um ihn ist das Land geebnet */
const tops = new Map(Object.entries(PUZZLE.top ?? {}).map(([number, top]) => [PUZZLE.anchors[number]?.slice(0, 2).join("/"), top]));
function areaOf({ kind, entry, turn, x, z, box }) {
  const top = tops.get(`${kind}/${entry.v ?? 0}`);
  if (!top) return box;
  const [[ax, az], [bx, bz]] = [spin(top[0], top[1], turn), spin(top[2], top[3], turn)];
  return { x0: x + Math.min(ax, bx), z0: z + Math.min(az, bz), x1: x + Math.max(ax, bx), z1: z + Math.max(az, bz) };
}

/** Fällt das Land rings um das Bauwerk irgendwo ab, oder steht dort eine Wand? (nur einzelne Säulen: Das kostet fast nichts) */
function* uneven(place, relief) {
  const { x0, z0, x1, z1 } = areaOf(place), floor = floorOf(place);
  let low = 0, high = 0;
  for (const out of [6, 10, 14, 18]) {
    const look = (x, z) => {
      const g = relief.at(x, z);
      if (g && isNatural(g.id)) g.y < floor - DROP ? low++ : g.y > floor + WALL && high++;
    };
    for (let x = x0 - out; x <= x1 + out; x += 5) look(x, z0 - out), look(x, z1 + out);
    for (let z = z0 - out; z <= z1 + out; z += 5) look(x0 - out, z), look(x1 + out, z);
    yield;
  }
  return low >= 3 || high >= 3;
}

/** Liegt diese Säule auf dem Grund eines anderen Bauwerks (der Garten eines Dorfs nebenan)? Dort wird nichts angeschüttet. */
function neighbours(place, floor) {
  const boxes = placesNear(place.dimension, place, 220, undefined, true).filter(p => p.id !== place.id).map(p => p.box).filter(b => b.y1 > floor - 24);
  return (x, z) => boxes.some(b => x >= b.x0 - 2 && x <= b.x1 + 2 && z >= b.z0 - 2 && z <= b.z1 + 2);
}

/** Schreibt den Hang auf die Tafel; gibt zurück, wie viele Säulen er hat. */
function* bank(place, relief, slate) {
  const { dimension } = place, box = areaOf(place), floor = floorOf(place), x0 = box.x0 - AROUND, z0 = box.z0 - AROUND, wide = box.x1 - box.x0 + 1 + 2 * AROUND, long = box.z1 - box.z0 + 1 + 2 * AROUND;
  // Die Platte: der Grundriss (sites.js: `rows`; sein Graben und seine Gruben gehören ihm) und alles, was von dort aus auf seiner Höhe zusammenhängt
  const far = new Uint8Array(wide * long).fill(255), nearest = new Int32Array(wide * long).fill(-1), open = [], own = footprintOf(place);
  const inner = (i, j) => i >= AROUND && i < wide - AROUND && j >= AROUND && j < long - AROUND, within = (i, j, by) => i >= AROUND - by && i < wide - AROUND + by && j >= AROUND - by && j < long - AROUND + by;
  for (let j = AROUND; j < long - AROUND; j++) for (let i = AROUND; i < wide - AROUND; i++) if (own(x0 + i, z0 + j)) far[j * wide + i] = 0;
  // … außer wo ein Fluss oder See von außen hineinreicht: Dort hat die Vorlage keinen Boden, und tiefes Wasser füllt die Platte des Generators nicht (ein Burggraben ist ringsum geschlossen)
  const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]], flood = [], wet = at => {
    const g = relief.at(x0 + (at % wide), z0 + Math.floor(at / wide));
    return g && g.water > 0 && g.y < floor && g.y + g.water === SEA && isNatural(g.id);
  };
  for (let at = wide; at < far.length - wide; at++) {
    if (far[at]) continue;
    if (SIDES.some(([a, b]) => far[at + a + b * wide] === 255 && wet(at + a + b * wide)) && wet(at)) flood.push(at), (far[at] = 254);
    if (at % 90 === 0) yield;
  }
  for (let k = 0; k < flood.length; k++) {
    if (k % 60 === 59) yield;
    for (const [a, b] of SIDES) {
      const next = flood[k] + a + b * wide;
      if (!far[next] && wet(next)) far[next] = 254, flood.push(next);
    }
  }
  for (const at of flood) far[at] = 255;
  for (let at = 0; at < far.length; at++) if (!far[at]) open.push(at);
  for (let k = 0; k < open.length; k++) {
    const at = open[k], i = at % wide, j = (at - i) / wide;
    if (k % 60 === 59) yield;
    for (const [a, b] of SIDES) {
      const next = at + a + b * wide;
      if (!within(i + a, j + b, PLATE) || !far[next]) continue;
      const g = relief.at(x0 + i + a, z0 + j + b);
      if (!g || Math.abs(g.y - floor) > 1 || (g.water && g.y < floor)) continue;
      far[next] = 0;
      open.push(next);
    }
  }
  for (const at of open) nearest[at] = at;
  // Abstand zur Platte in halben Blöcken (waagerecht und senkrecht 2, schräg 3), und welche Säule der Platte die nächste ist
  const relax = (i, j, cost) => {
    if (far[j] + cost < far[i]) [far[i], nearest[i]] = [far[j] + cost, nearest[j]];
  };
  for (let z = 0; z < long; z++) {
    for (let x = 0; x < wide; x++) {
      const i = z * wide + x;
      if (x) relax(i, i - 1, 2);
      if (z) relax(i, i - wide, 2);
      if (z && x) relax(i, i - wide - 1, 3);
      if (z && x < wide - 1) relax(i, i - wide + 1, 3);
    }
    if (z % 8 === 7) yield;
  }
  for (let z = long - 1; z >= 0; z--) {
    for (let x = wide - 1; x >= 0; x--) {
      const i = z * wide + x;
      if (x < wide - 1) relax(i, i + 1, 2);
      if (z < long - 1) relax(i, i + wide, 2);
      if (z < long - 1 && x < wide - 1) relax(i, i + wide + 1, 3);
      if (z < long - 1 && x) relax(i, i + wide - 1, 3);
    }
    if (z % 8 === 0) yield;
  }
  // Womit der Hang bedeckt wird: mit dem, was am Rand der Platte oft liegt – nicht mit einer einzelnen Felszacke oder dem blanken Stein einer Uferkante
  const seen = new Map(), bare = [];
  let all = 0;
  for (const at of open) {
    const i = at % wide, j = (at - i) / wide, g = inner(i, j) ? undefined : relief.at(x0 + i, z0 + j);
    if (g && isNatural(g.id)) {
      if (ROCK.test(g.id)) g.water || bare.push([x0 + i, g.y, z0 + j]);
      else seen.set(g.id, (seen.get(g.id) ?? 0) + 1), all++;
    }
    if (at % 200 === 0) yield;
  }
  const main = [...seen].sort((a, b) => b[1] - a[1])[0]?.[0], often = id => (seen.get(id) ?? 0) > all * 0.12;
  const taken = neighbours(place, floor);
  let columns = 0, n = 0;
  // Wo die Platte in den Berg schneidet, liegt nackter Stein als eckiger Fleck auf ihr: Er bekommt denselben Boden wie der Rest (im Gebirge, wo Stein üblich ist, nicht)
  if (main && bare.length < all * 0.5) for (const [x, y, z] of bare) {
    if (dimension.getBlock({ x, y: y + 1, z })?.isAir) slate.run(x, z, y, y, main);
    if (++n % 60 === 0) yield;
  }
  for (let at = 0; at < far.length; at++) {
    if (!far[at] || far[at] > 2 * WIDTH) continue;
    if (++n % 40 === 0) yield;
    const x = x0 + (at % wide), z = z0 + Math.floor(at / wide), g = relief.at(x, z);
    // (was höher liegt, bleibt; was schon jemand gebaut hat, auch)
    if (!g || g.y >= floor - (g.water ? 0 : 1) || !isNatural(g.id) || taken(x, z)) continue;
    const e = Math.max(0, far[at] / 2 - 4 * wave(x, z)), top = floor - Math.round(0.85 * e + 0.075 * e * e + 0.8 * (dice(x, z) - 0.5));
    if (top <= g.y) continue;
    const from = nearest[at], edge = relief.at(x0 + (from % wide), z0 + Math.floor(from / wide)), skin = edge && often(edge.id) ? edge.id : main ?? g.id;
    const cover = g.water > 0 && top < SEA && !/sand$|gravel/.test(skin) ? under(skin) : skin, soil = under(skin);
    let foot = g.y + 1;
    // ein Baum, der dort steht, bleibt stehen: Sein Stamm steckt danach im Hang
    if (!g.water && LOG.test(dimension.getBlock({ x, y: foot, z })?.typeId ?? "")) while (foot <= top && LOG.test(dimension.getBlock({ x, y: foot, z })?.typeId ?? "")) foot++;
    if (foot > top) continue;
    if (foot < top - 3) slate.run(x, z, foot, top - 4, core(skin));
    if (foot < top) slate.run(x, z, Math.max(foot, top - 3), top - 1, soil);
    slate.run(x, z, top, top, cover);
    const above = dimension.getBlock({ x, y: top + 1, z });
    if (g.water && above && WEED.test(above.typeId)) slate.run(x, z, top + 1, g.y + g.water, "minecraft:water");
    else if (!g.water && above && !above.isAir && PLANTS.test(above.typeId)) slate.run(x, z, top + 1, top + 1, "minecraft:air");
    else if (cover === "minecraft:grass_block" && above?.isAir && dice(z, x) < 0.16) slate.run(x, z, top + 1, top + 1, dice(x + 7, z) < 0.8 ? "minecraft:short_grass" : "minecraft:fern");
    columns++;
  }
  return columns + (yield* scree(place, relief, slate, { far, open, x0, z0, wide, main, within, taken }));
}

/** Geröll am Fuß der Wände, die die Platte in den Berg geschnitten hat: mal höher, mal flacher, mit dem Boden der Umgebung bewachsen */
function* scree(place, relief, slate, { far, open, x0, z0, wide, main, within, taken }) {
  const { dimension } = place, floor = floorOf(place), step = new Map(), queue = [];
  const skin = main ?? "minecraft:stone", stony = /grass_block|podzol|dirt|mycelium|stone$/.test(skin);
  let columns = 0, n = 0;
  // Wie weit ist jede Säule der Platte von der nächsten Wand weg, und wie hoch ist die?
  for (const at of open) {
    if (++n % 60 === 0) yield;
    let wall = 0;
    for (const next of [at + 1, at - 1, at + wide, at - wide]) {
      if (!far[next]) continue;
      const g = relief.at(x0 + (next % wide), z0 + Math.floor(next / wide));
      if (g && g.y > floor + WALL && isNatural(g.id)) wall = Math.max(wall, g.y - floor);
    }
    if (wall) step.set(at, [0, wall]), queue.push(at);
  }
  for (let k = 0; k < queue.length; k++) {
    const at = queue[k], [d, wall] = step.get(at);
    if (d + 1 >= SCREE) break;
    for (const next of [at + 1, at - 1, at + wide, at - wide]) if (!far[next] && !step.has(next)) step.set(next, [d + 1, wall]), queue.push(next);
  }
  for (const at of queue) {
    if (++n % 40 === 0) yield;
    const i = at % wide, j = Math.floor(at / wide), x = x0 + i, z = z0 + j, [d, wall] = step.get(at), g = relief.at(x, z);
    // (rings um das Bauwerk bleibt der Weg frei)
    if (within(i, j, FREE) || !g || g.water || !isNatural(g.id) || taken(x, z)) continue;
    const w = wave(x * 1.7, z * 1.7), high = Math.min(5, wall * 0.45) * (0.35 + w) * (1 - d / (2.5 + 3.5 * w)) + 0.7 * dice(x, z) - 0.2, top = g.y + Math.min(6, Math.round(high));
    if (top <= g.y || LOG.test(dimension.getBlock({ x, y: g.y + 1, z })?.typeId ?? "")) continue;
    const loose = stony && dice(z, x) < 0.3;
    if (g.y + 1 < top) slate.run(x, z, g.y + 1, top - 1, core(skin));
    slate.run(x, z, top, top, loose ? (dice(x + 3, z) < 0.5 ? "minecraft:cobblestone" : dice(x + 3, z) < 0.8 ? "minecraft:mossy_cobblestone" : "minecraft:gravel") : skin);
    const above = dimension.getBlock({ x, y: top + 1, z });
    if (above && !above.isAir && PLANTS.test(above.typeId)) slate.run(x, z, top + 1, top + 1, "minecraft:air");
    columns++;
  }
  return columns;
}

/** Für Proben: was zuletzt geschah: [„Art x z: 120 Säulen“ …] */
export const banked = [];
let busy;
export async function shape(place) {
  const { dimension } = place, box = areaOf(place), done = () => {
    delete place.entry.b;
    place.save();
  };
  const by = AROUND + 1;
  await withLoaded(dimension, { x0: box.x0 - by, z0: box.z0 - by, x1: box.x1 + by, z1: box.z1 + by }, async () => {
    const relief = new Relief(dimension);
    if (!(await work(uneven(place, relief), "Hang?"))) return done();
    const slate = new Slate(dimension), columns = await work(bank(place, relief, slate), "Hang");
    if (columns) {
      await work(slate.carve(), "Gelände");
      // (Zuckerrohr, das nun nicht mehr am Wasser steht, fällt ab)
      await sweep(dimension, [box.x0 - AROUND, -16, box.z0 - AROUND, box.x1 + AROUND, 16, box.z1 + AROUND], 0, floorOf(place), 0);
    }
    trace("Hang an", place.kind, box.x0, box.z0, "Säulen", columns);
    banked.push(`${place.kind} ${place.x} ${place.z}: ${columns} Säulen`);
    done();
  }, "bau");
}

on("place_built", ({ place }) => {
  // (`entry.f`: Das kam eben vom Weltgenerator; was der Bauhof baut, auch von derselben Art, hat sein Gelände schon)
  if (!place.entry.f || !byGenerator(place.kind) || DEEP.has(place.kind) || !["land", "rock"].includes(SITES[place.kind].ground)) return;
  place.entry.b = 1;
  place.save();
});
every(40, () => {
  if (busy || !calm()) return;
  for (const player of everyone()) {
    if (player.dimension.id !== "minecraft:overworld") continue;
    // (`f`: Es fehlen noch Chunks; `c`: Am Rand von älterem Land fehlt noch ein Stück, das erst nachgebaut wird)
    const place = placesNear(player.dimension, player.location, 150).find(p => p.entry.b && !p.entry.f && !p.entry.c?.length);
    if (!place) continue;
    busy = place;
    shape(place).catch(error => error instanceof NotNow || report("Böschung", error)).finally(() => (busy = undefined));
    return;
  }
}, "Böschungen");
