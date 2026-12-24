// Baut: setzt ein Bauwerk aus seinen Kacheln in die Welt, ebnet vorher den Platz und beschriftet die Schilder. Alles ist auf viele Ticks verteilt, und die
// Geräte der Spieler müssen jeden 16er-Würfel nur wenige Male neu zeichnen: Roden, Ebnen und Landschaft entstehen auf einer Schiefertafel (slate.js) und kommen
// je Chunk auf einmal in die Welt, danach Kachel für Kachel – nahe an Spielern langsam (pace.js: turn).
//
//   import { raise } from "../world/build.js";
//   await raise("crypt", { dimension, x, y, z, variant: 1 });              // y = erste freie Schicht über dem Boden (bei „rock“: Boden der Halle)
//   await raise("crypt", { dimension, x, y, z, level: false });            // ohne den Platz zu ebnen (eigene Welten, Räume)
//
// Das Gebiet muss geladen sein (load.js: withLoaded) – in ungeladene Chunks setzt das Spiel die Kacheln erst, wenn sie geladen werden.
import { BlockTypes, system, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { SITES } from "./generated/sites.js";
import { clearTrees, fill, isNatural, isSoft, isWater, level, Relief, sift, steady, weed } from "./ground.js";
import { trace } from "./load.js";
import { cubes, turn, work } from "./pace.js";
import { Slate } from "./slate.js";

export { work };
export const variants = kind => SITES[kind]?.variants ?? [];
const exists = id => BlockTypes.get(id) !== undefined;

/** Setzt ein Stück, sobald die Geräte ringsum Luft haben. */
function* settle(tile, name, dimension, x, y, z) {
  const { size } = tile ?? {};
  if (size) yield* turn(dimension, x + size.x / 2, z + size.z / 2, cubes(x, y, z, size));
  try {
    world.structureManager.place(tile ?? `kaw:${name}`, dimension, { x, y, z });
  } catch (error) {
    report(`Kachel ${name}`, error);
  }
}

/** Setzt die Kacheln eines Bauteils: je Schritt eine, von unten nach oben. `bends`: die Ecken runder Treppen (`mend`). */
function tiles(name, corners, dimension, x, y, z, bends) {
  trace("setze", name, corners.length, "Kacheln");
  return work((function* () {
    for (let i = 0; i < corners.length; i++) {
      const [a, b, c] = corners[i], tile = world.structureManager.get(`kaw:${name}_${i}`);
      yield* settle(tile, `${name}_${i}`, dimension, x + a, y + b, z + c);
      // im selben Tick: Dann wird der Würfel nur einmal neu gezeichnet
      if (bends && tile) bend(bends, [a, b, c, a + tile.size.x, b + tile.size.y, c + tile.size.z], dimension, x, y, z);
      yield;
    }
    yield* mend(bends, dimension, x, y, z);
  })(), "Kacheln");
}

/** Räumt auf, was beim Bauen ins Rutschen kam und irgendwo hängen blieb (am Rand des geladenen Gebiets fällt nichts zu Ende). */
async function sweep(dimension, [x0, y0, z0, x1, y1, z1], x, y, z) {
  const area = { location: { x: x + x0 - 8, y: y + y0 - 24, z: z + z0 - 8 }, volume: { x: x1 - x0 + 16, y: y1 - y0 + 48, z: z1 - z0 + 16 } };
  const falling = () => dimension.getEntities({ ...area, type: "minecraft:falling_block" });
  try {
    for (let i = 0; i < 6 && falling().length; i++) await system.waitTicks(10);
    for (const e of falling()) e.remove();
  } catch (error) {
    report("Aufräumen", error);
  }
}

/** Reihenfolge wie in tools/kaw/structures.py (CORNERS) */
const CORNERS = ["none", "inner_left", "inner_right", "outer_left", "outer_right"];

/** Von Hand gelegte Treppenecken (Kegeldächer): Beim Setzen einer Kachel rechnet das Spiel sie neu, hier kommen sie zurück – die in diesem Kasten. */
function bend(list, [x0, y0, z0, x1, y1, z1], dimension, x, y, z) {
  for (let i = 0; i < list.length; i += 4) {
    const [a, b, c] = [list[i], list[i + 1], list[i + 2]];
    if (a >= x0 && a < x1 && b >= y0 && b < y1 && c >= z0 && c < z1) turnCorner(dimension, { x: x + a, y: y + b, z: z + c }, CORNERS[list[i + 3]]);
  }
}
function turnCorner(dimension, at, corner) {
  const block = dimension.getBlock(at)?.permutation, now = block?.getState("minecraft:corner");
  if (now === undefined || now === corner) return false;
  dimension.setBlockPermutation(at, block.withState("minecraft:corner", corner));
  return true;
}
/** Sieht am Ende noch zweimal nach: Die Nachbarkachel rührt daran, und eine Ecke an der nächsten. */
function* mend(list, dimension, x, y, z) {
  for (let round = 0; list && round < 2; round++) {
    for (let i = 0; i < list.length; i += 4) {
      turnCorner(dimension, { x: x + list[i], y: y + list[i + 1], z: z + list[i + 2] }, CORNERS[list[i + 3]]);
      if (i % 80 === 0) yield;
    }
  }
}

/** Ein Text aus der Java-Mod: Wort oder Schlüssel. */
const words = lines => ({ rawtext: lines.flatMap((line, i) => [...(i ? [{ text: "\n" }] : []), typeof line === "string" ? { text: line } : line]) });

/** Schreibt die Schilder (Zeilen je Seite). */
function label(signs, dimension, x, y, z) {
  for (const [a, b, c, front, back] of signs ?? []) {
    try {
      const sign = dimension.getBlock({ x: x + a, y: y + b, z: z + c })?.getComponent("minecraft:sign");
      if (!sign) continue;
      sign.setText(words(front), "Front");
      if (back) sign.setText(words(back), "Back");
    } catch (error) {
      report("Schild", error);
    }
  }
}

/** Der Grundriss in Nähe des Bodens als Rechteck [x0, z0, x1, z1]. */
export function footprint(rows, box) {
  if (!rows?.length) return box ? [box[0], box[2], box[3], box[5]] : [0, 0, 0, 0];
  let x0 = Infinity, x1 = -Infinity;
  for (let i = 1; i < rows.length; i += 2) {
    if (rows[i] <= rows[i + 1]) {
      x0 = Math.min(x0, rows[i]);
      x1 = Math.max(x1, rows[i + 1]);
    }
  }
  return [x0, rows[0], x1, rows[0] + (rows.length - 1) / 2 - 1];
}

/** So weit neben dem gerodeten Kasten verschwinden noch Äste und liegende Stämme (boughs.js) – mit dem Laub, das darauf liegt */
const BRANCHES = 13;
/** Macht auf der Tafel den Platz für einen Grundriss frei und eben; `floor`: Höhe des obersten Bodenblocks. */
async function prepare(slate, relief, rows, x, z, floor, { margin = 7, clear = 6, fluid, sea, base } = {}) {
  if (!rows?.length) return;
  const [x0, z0, x1, z1] = footprint(rows);
  trace("ebne", x + x0, z + z0, x + x1, z + z1, "auf", floor);
  if (!fluid) await work(clearTrees(slate, x + x0 - 3, floor - 2, z + z0 - 3, x + x1 + 3, Math.min(floor + 38, relief.dimension.heightRange.max - 1), z + z1 + 3, exists), "Roden");
  await work(level(relief, rows, x, z, floor, { margin, clear, fluid, sea, base, slate }), "Ebnen");
  // im Grundriss selbst kommt gleich das Bauwerk: Dort weicht alles, was wächst
  const within = (px, py, pz) => {
    const row = pz - z - rows[0];
    return row >= 0 && 2 * row + 2 < rows.length && px - x >= rows[1 + 2 * row] && px - x <= rows[2 + 2 * row] && py > floor;
  };
  const far = fluid ? margin : Math.max(margin, BRANCHES);
  await work(weed(slate, x + x0 - far, floor - 24, z + z0 - far, x + x1 + far, fluid ? Math.max(63, floor + 8) : floor + 38, z + z1 + far, within), "Mähen");
}

/** Was in den Fels der Unterwelt geschmolzen ist: [mittlerer Halbmesser, Scheitelhöhe] (AshForge.clearing). */
const DOMES = { ash_forge: [26, 70] };
/**
 * Der Glutdom: Rings um den Turm ist das Gestein zu einer gewölbten Höhle fortgeschmolzen, am Grund liegt ein See aus Lava. Ohne ihn steckten Säle und Dach
 * der Aschenesse im Fels, wo das Gelände höher reicht (die Kacheln lassen stehen, worüber der Bauplan nichts sagt).
 */
function* dome(slate, x, y, z, [radius, high]) {
  const [p1, p2, p3] = [0, 0, 0].map(() => Math.random() * Math.PI * 2), turned = a => radius + 2.2 * Math.sin(3 * a + p1) + 1.3 * Math.sin(5 * a + p2) + 0.8 * Math.sin(7 * a + p3);
  const wide = Math.ceil(radius + 4), half = (dz, side, k) => {                 // so weit reicht die Höhle in dieser Reihe nach Westen oder Osten
    const r = turned(Math.atan2(dz, side * Math.sqrt(Math.max(0, radius * radius - dz * dz)))) * k;
    return r > Math.abs(dz) ? Math.floor(Math.sqrt(r * r - dz * dz)) : -1;
  };
  /** Je Lage und Reihe: von wo bis wo ist die Höhle offen? */
  const open = new Map(), room = (dy, dz) => {
    const key = dy * 256 + dz + 128;
    let found = open.get(key);
    if (!found) {
      const k = dy < 0 ? 1 : Math.sqrt(1 - ((dy - (dy & 1) + 1) / high) ** 2);
      open.set(key, (found = [-half(dz, -1, k), half(dz, 1, k)]));
      if (found[0] > 0 || found[1] < 0) found[0] = 999;
    }
    return found;
  };
  const inside = (px, py, pz) => {
    const [west, east] = room(py - y, pz - z);
    return px - x >= west && px - x <= east;
  };
  yield* sift(slate, x - wide, y, z - wide, x + wide, y + high - 1, z + wide, "minecraft:air", { excludeTypes: ["minecraft:air", "minecraft:bedrock"] }, inside);
  yield* sift(slate, x - wide, y - 1, z - wide, x + wide, y - 1, z + wide, "minecraft:lava", { excludeTypes: ["minecraft:air", "minecraft:lava", "minecraft:flowing_lava", "minecraft:bedrock"] }, inside);
}

/** Ein Bauwerk aus einem Stück. */
async function single(site, spec, { dimension, x, y, z, relief, level: flat, spread }) {
  // je schräger das Land, desto weiter der Übergang
  const margin = 7 + Math.min(9, Math.round(spread / 3)), slate = new Slate(dimension);
  if (flat && (site.ground === "land" || site.ground === "coast" || site.ground === "edge" || site.ground === "rock")) {
    await prepare(slate, relief, spec.rows, x, z, y - 1 + (site.ground === "rock" ? 31 : 0), { margin, sea: site.world === "overworld" ? 62 : undefined, base: site.world === "end" ? "minecraft:end_stone" : undefined });
  } else if (flat && site.ground === "seabed") {
    await prepare(slate, relief, spec.rows, x, z, y - 1, { fluid: "minecraft:water", clear: 0, margin: 6 });
  }
  const [x0, y0, z0, x1, y1, z1] = spec.box, cave = DOMES[spec.info?.sample];
  if (cave) await work(dome(slate, x, y, z, cave), "Glutdom");
  // unter der Erde: erst den Kies ringsum festigen, sonst rutscht er in die Räume
  if (site.ground === "rock" || y + y1 < 40) await work(steady(slate, x + x0 - 1, Math.max(y + y0, dimension.heightRange.min), z + z0 - 1, x + x1 + 1, y + (site.ground === "rock" ? Math.min(y1, 28) : y1 + 2), z + z1 + 1), "Festigen");
  await work(slate.carve(), "Gelände");
  await tiles(spec.name, spec.tiles, dimension, x, y, z, spec.corners);
  label(spec.signs, dimension, x, y, z);
  return undefined;
}

/** Was an einem anderen Block hängt: Steht der im Nachbar-Chunk, kommt er vielleicht erst einen Augenblick später – dann fiele es ab. */
const HANGS = /banner|torch|lantern|ladder|_sign$|_button$|lever|vine|frame$|chain$|bell$|tripwire_hook/;
/** Legt eine Straße (oder eine Landschaft) Säule für Säule auf das Gelände: Die Kachel sagt, was wo liegt, das Land, wie hoch. `clean`: Gras und
 *  Blumen, die im Weg wären, verschwinden vorher, statt herunterzufallen. `late`: eine zweite Tafel für alles, was hängt (danach setzen). */
function* drape(slate, name, part, { x, z }, height, clean = false, late = slate) {
  for (let i = 0; i < part.tiles.length; i++) {
    const tile = world.structureManager.get(`kaw:${name}_${i}`), [a, b, c] = part.tiles[i];
    if (!tile) continue;
    const { x: sx, y: sy, z: sz } = tile.size;
    for (let tx = 0; tx < sx; tx++) {
      for (let tz = 0; tz < sz; tz++) {
        const blocks = [];
        for (let ty = 0; ty < sy; ty++) {
          const block = tile.getBlockPermutation({ x: tx, y: ty, z: tz });
          if (block) blocks.push([b + ty, block]);
        }
        if ((tx * sz + tz) % 16 === 0) yield;
        if (!blocks.length) continue;
        const px = x + a + tx, pz = z + c + tz, top = height(px, pz);
        if (top === undefined) continue;
        if (clean) {
          const above = slate.block({ x: px, y: top + 1, z: pz });
          if (above && !above.isAir && !above.isLiquid && isSoft(above.typeId)) {
            const second = slate.block({ x: px, y: top + 2, z: pz });
            slate.run(px, pz, top + 1, top + (second && !second.isAir && isSoft(second.typeId) ? 2 : 1), "minecraft:air");
          }
        }
        for (const [dy, block] of blocks) (HANGS.test(block.type.id) ? late : slate).run(px, pz, top + 1 + dy, top + 1 + dy, block);
      }
    }
  }
}

/**
 * Die Landschaft um ein Drachennest: Asche, Schnee, Sturmstein … auf dem Land, wie es ist; Bäume, die dort nicht wüchsen, verschwinden.
 * Sie reicht viel weiter als das Nest – `SITES[kind].zone.box` sagt, was dafür geladen sein muss.
 */
export async function landscape(kind, { dimension, x, y, z }) {
  const site = SITES[kind], zone = site.zone;
  if (!zone) return;
  const relief = new Relief(dimension), sea = site.ground === "seabed", [x0, , z0, x1, , z1] = zone.box, slate = new Slate(dimension);
  if (!sea && !zone.name.includes("nature")) await work(clearTrees(slate, x + x0, y - 12, z + z0, x + x1, y + 30, z + z1, exists), "Roden");
  const height = (px, pz) => {
    const g = relief.at(px, pz);
    return g && isNatural(g.id) && Boolean(g.water) === sea ? g.y : undefined;
  };
  await work(drape(slate, zone.name, zone, { x, z }, height, !sea), "Landschaft");
  await work(weed(slate, x + x0 - BRANCHES, y - 40, z + z0 - BRANCHES, x + x1 + BRANCHES, y + 40, z + z1 + BRANCHES), "Mähen");
  await work(slate.carve(), "Gelände");
  await sweep(dimension, [x0, -60, z0, x1, 60, z1], x, y, z);
}

/** Ein Dorf: Jedes Haus bekommt seine eigene Höhe, die Wege folgen dem Land. Gibt die Höhen der Bauteile zurück (0 = wie im Muster). */
async function village(site, spec, { dimension, x, y, z, relief, level: flat }) {
  const lifts = [], houses = [], slate = new Slate(dimension);
  // erst die Höhen aller Häuser, dann die Wege, zuletzt die Häuser (sie liegen über den Wegen)
  for (const [i, part] of spec.parts.entries()) {
    if (part.floor === undefined) {
      lifts.push(0);
      continue;
    }
    const [x0, z0, x1, z1] = footprint(part.rows, part.box);
    const lie = relief.survey(x + x0, z + z0, x + x1, z + z1, 4);
    // y − 1 ist der Boden in der Mitte des Dorfs, floor die Höhe des Hauses im Muster
    const floor = flat && lie.n ? Math.max(lie.water > 0.3 ? 62 : -60, lie.middle) : y - 1 + part.floor;
    lifts.push(floor - (y - 1) - part.floor);
    houses.push([i, part, floor]);
  }
  for (const [, part, floor] of houses) {
    if (flat) await prepare(slate, relief, part.rows, x, z, floor, { margin: 4, clear: 8, sea: 62 });
  }
  const smooth = (px, pz) => {
    let sum = 0, n = 0;
    for (let dx = -1; dx <= 1; dx++) {
      for (let dz = -1; dz <= 1; dz++) {
        const g = relief.at(px + dx, pz + dz);
        if (g) {
          sum += isWater(g.id) || g.water ? g.y + g.water : g.y;
          n++;
        }
      }
    }
    return n ? Math.round(sum / n) : undefined;
  };
  const roads = spec.parts.map((part, i) => [`${spec.name}/${part.n ?? i}`, part]).filter(([, part]) => part.floor === undefined);
  if (flat) {
    // erst alle Wege roden, dann alle legen: Sonst nähme der nächste Weg dem vorigen die Laternenpfähle
    for (const [, part] of roads) {
      const [x0, z0, x1, z1] = footprint(part.rows, part.box);
      await work(clearTrees(slate, x + x0 - 1, y - 12, z + z0 - 1, x + x1 + 1, y + 26, z + z1 + 1, exists), "Roden");
    }
    const late = new Slate(dimension);
    for (const [name, part] of roads) {
      await work(drape(slate, name, part, { x, z }, smooth, false, late), "Wege");
      const [x0, z0, x1, z1] = footprint(part.rows, part.box);
      await work(weed(slate, x + x0 - BRANCHES, y - 24, z + z0 - BRANCHES, x + x1 + BRANCHES, y + 30, z + z1 + BRANCHES), "Mähen");
    }
    await work(slate.carve(), "Gelände");
    await work(late.carve(), "Laternen am Weg");
  } else for (const [name, part] of roads) await tiles(name, part.tiles, dimension, x, y, z);
  for (const [i, part] of houses) {
    await tiles(`${spec.name}/${part.n ?? i}`, part.tiles, dimension, x, y + lifts[i], z, part.corners);
    label(part.signs, dimension, x, y + lifts[i], z);
  }
  return lifts.some(l => l) ? lifts : undefined;
}

/**
 * Setzt ein Bauwerk. `kind`: Art wie in Java („crypt“, „village_timber“), `variant`: Nummer der Spielart; x, y, z: Ursprung.
 * Gibt { variant, lifts } zurück (`lifts`: um wie viel jedes Haus eines Dorfs höher steht als im Muster).
 */
export async function raise(kind, { dimension, x, y, z, variant = 0, relief = new Relief(dimension), level: flat = true, spread = 0 }) {
  const site = SITES[kind], spec = site?.variants[variant % site.variants.length];
  if (!spec) throw new Error(`kein Bauwerk „${kind}“`);
  const place = { dimension, x: Math.floor(x), y: Math.floor(y), z: Math.floor(z), relief, level: flat, spread };
  const lifts = await (spec.parts ? village : single)(site, spec, place);
  for (const part of spec.parts ?? [spec]) await sweep(dimension, part.box, place.x, place.y, place.z);
  return { variant: variant % site.variants.length, lifts };
}

/**
 * Setzt etwas Großes, das frei schwebt, Streifen für Streifen: Nur das Stück, an dem gerade gebaut wird, ist geladen. `load(kasten, arbeit)` lädt es
 * (load.js: withLoaded). Für Bauwerke ohne Schilder und runde Treppen.
 */
export async function raiseInStrips(kind, { dimension, x, y, z, variant = 0 }, load, wide = 64) {
  const spec = SITES[kind].variants[variant], strips = new Map();
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}_${i}`);
    if (!tile) throw new Error(`Kachel ${spec.name}_${i} fehlt`);
    const key = Math.floor((x + a) / wide), box = { x0: x + a, z0: z + c, x1: x + a + tile.size.x - 1, z1: z + c + tile.size.z - 1 }, strip = strips.get(key);
    if (!strip) strips.set(key, { ...box, tiles: [[tile, a, b, c]] });
    else {
      Object.assign(strip, { x0: Math.min(strip.x0, box.x0), z0: Math.min(strip.z0, box.z0), x1: Math.max(strip.x1, box.x1), z1: Math.max(strip.z1, box.z1) });
      strip.tiles.push([tile, a, b, c]);
    }
  }
  for (const { tiles: list, ...box } of strips.values()) {
    await load(box, () => work((function* () {
      for (const [tile, a, b, c] of list) {
        yield* settle(tile, spec.name, dimension, x + a, y + b, z + c);
        yield;
      }
    })(), "Kacheln"));
  }
}

/** Räumt einen Kasten leer (für Räume, die neu gebaut werden). */
export const empty = (dimension, from, to, block = "minecraft:air") => work(fill(dimension, from.x, from.y, from.z, to.x, to.y, to.z, block), "Räumen");
