// Baut: setzt ein Bauwerk aus seinen Kacheln in die Welt, ebnet vorher den Platz und beschriftet die Schilder. Alles ist auf viele Ticks verteilt.
//
//   import { raise } from "../world/build.js";
//   await raise("crypt", { dimension, x, y, z, variant: 1 });              // y = erste freie Schicht über dem Boden (bei „rock“: Boden der Halle)
//   await raise("crypt", { dimension, x, y, z, level: false });            // ohne den Platz zu ebnen (eigene Welten, Räume)
//
// Das Gebiet muss geladen sein (load.js: withLoaded) – in ungeladene Chunks setzt das Spiel die Kacheln erst, wenn sie geladen werden.
import { BlockTypes, BlockVolume, system, world } from "@minecraft/server";
import { report } from "../core/time.js";
import { SITES } from "./generated/sites.js";
import { clearTrees, fill, isNatural, isSoft, isWater, level, Relief, steady } from "./ground.js";
import { trace } from "./load.js";
import { work } from "./pace.js";

export { work };
export const variants = kind => SITES[kind]?.variants ?? [];
const exists = id => BlockTypes.get(id) !== undefined;

/** Setzt die Kacheln eines Bauteils: je Schritt eine, von unten nach oben. */
function tiles(name, corners, dimension, x, y, z) {
  trace("setze", name, corners.length, "Kacheln");
  return work((function* () {
    for (let i = 0; i < corners.length; i++) {
      const [a, b, c] = corners[i];
      try {
        world.structureManager.place(`kaw:${name}_${i}`, dimension, { x: x + a, y: y + b, z: z + c });
      } catch (error) {
        report(`Kachel ${name}_${i}`, error);
      }
      yield;
    }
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

/** Von Hand gelegte Treppenecken (Kegeldächer): Beim Setzen einer Kachel rechnet das Spiel sie neu, hier kommen sie zurück. */
function* mend(list, dimension, x, y, z) {
  if (!list) return;
  for (let round = 0; round < 2; round++) {
    for (let i = 0; i < list.length; i += 4) {
      const at = { x: x + list[i], y: y + list[i + 1], z: z + list[i + 2] }, corner = CORNERS[list[i + 3]];
      const block = dimension.getBlock(at)?.permutation;
      if (block && block.getState("minecraft:corner") !== corner && block.getState("minecraft:corner") !== undefined) {
        dimension.setBlockPermutation(at, block.withState("minecraft:corner", corner));
      }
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

/** Macht den Platz für einen Grundriss frei und eben; `floor`: Höhe des obersten Bodenblocks. */
async function prepare(relief, rows, x, z, floor, { margin = 7, clear = 6, fluid, sea, base } = {}) {
  if (!rows?.length) return;
  const [x0, z0, x1, z1] = footprint(rows);
  trace("ebne", x + x0, z + z0, x + x1, z + z1, "auf", floor);
  if (!fluid) await work(clearTrees(relief.dimension, x + x0 - 3, floor - 2, z + z0 - 3, x + x1 + 3, Math.min(floor + 38, relief.dimension.heightRange.max - 1), z + z1 + 3, exists), "Roden");
  await work(level(relief, rows, x, z, floor, { margin, clear, fluid, sea, base }), "Ebnen");
}

/** Was in den Fels der Unterwelt geschmolzen ist: [mittlerer Halbmesser, Scheitelhöhe] (AshForge.clearing). */
const DOMES = { ash_forge: [26, 70] };
/**
 * Der Glutdom: Rings um den Turm ist das Gestein zu einer gewölbten Höhle fortgeschmolzen, am Grund liegt ein See aus Lava. Ohne ihn steckten Säle und Dach
 * der Aschenesse im Fels, wo das Gelände höher reicht (die Kacheln lassen stehen, worüber der Bauplan nichts sagt).
 */
function* dome(dimension, x, y, z, [radius, high]) {
  const [p1, p2, p3] = [0, 0, 0].map(() => Math.random() * Math.PI * 2), turn = a => radius + 2.2 * Math.sin(3 * a + p1) + 1.3 * Math.sin(5 * a + p2) + 0.8 * Math.sin(7 * a + p3);
  const wide = Math.ceil(radius + 4), half = (dz, side, k) => {                 // so weit reicht die Höhle in dieser Reihe nach Westen oder Osten
    const r = turn(Math.atan2(dz, side * Math.sqrt(Math.max(0, radius * radius - dz * dz)))) * k;
    return r > Math.abs(dz) ? Math.floor(Math.sqrt(r * r - dz * dz)) : -1;
  };
  const cut = (dy, tall, dz, k, block, options) => {
    const west = half(dz, -1, k), east = half(dz, 1, k);
    if (west < 0 || east < 0) return;
    dimension.fillBlocks(new BlockVolume({ x: x - west, y: y + dy, z: z + dz }, { x: x + east, y: y + dy + tall - 1, z: z + dz }), block, { ignoreChunkBoundErrors: true, ...options });
  };
  for (let dz = -wide; dz <= wide; dz++) {
    for (let dy = 0; dy < high; dy += 2) cut(dy, 2, dz, Math.sqrt(1 - ((dy + 1) / high) ** 2), "minecraft:air", { blockFilter: { excludeTypes: ["minecraft:air", "minecraft:bedrock"] } });
    cut(-1, 1, dz, 1, "minecraft:lava", { blockFilter: { excludeTypes: ["minecraft:air", "minecraft:lava", "minecraft:flowing_lava", "minecraft:bedrock"] } });
    yield;
  }
}

/** Ein Bauwerk aus einem Stück. */
async function single(site, spec, { dimension, x, y, z, relief, level: flat, spread }) {
  // je schräger das Land, desto weiter der Übergang
  const margin = 7 + Math.min(9, Math.round(spread / 3));
  if (flat && (site.ground === "land" || site.ground === "coast" || site.ground === "edge" || site.ground === "rock")) {
    await prepare(relief, spec.rows, x, z, y - 1 + (site.ground === "rock" ? 31 : 0), { margin, sea: site.world === "overworld" ? 62 : undefined, base: site.world === "end" ? "minecraft:end_stone" : undefined });
  } else if (flat && site.ground === "seabed") {
    await prepare(relief, spec.rows, x, z, y - 1, { fluid: "minecraft:water", clear: 0, margin: 6 });
  }
  const [x0, y0, z0, x1, y1, z1] = spec.box, cave = DOMES[spec.info?.sample];
  if (cave) await work(dome(dimension, x, y, z, cave), "Glutdom");
  // unter der Erde: erst den Kies ringsum festigen, sonst rutscht er in die Räume
  if (site.ground === "rock" || y + y1 < 40) await work(steady(dimension, x + x0 - 1, Math.max(y + y0, dimension.heightRange.min), z + z0 - 1, x + x1 + 1, y + (site.ground === "rock" ? Math.min(y1, 28) : y1 + 2), z + z1 + 1), "Festigen");
  await tiles(spec.name, spec.tiles, dimension, x, y, z);
  await work(mend(spec.corners, dimension, x, y, z), "Treppen");
  label(spec.signs, dimension, x, y, z);
  return undefined;
}

/** Legt eine Straße (oder eine Landschaft) Säule für Säule auf das Gelände: Die Kachel sagt, was wo liegt, das Land, wie hoch. `clean`: Gras und
 *  Blumen, die im Weg wären, verschwinden vorher, statt herunterzufallen. */
function* drape(name, part, { dimension, x, z }, height, clean = false) {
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
          const above = dimension.getBlock({ x: px, y: top + 1, z: pz });
          if (above && !above.isAir && !above.isLiquid && isSoft(above.typeId)) {
            if (isSoft(above.above()?.typeId ?? "") && !above.above().isAir) dimension.setBlockType({ x: px, y: top + 2, z: pz }, "minecraft:air");
            dimension.setBlockType({ x: px, y: top + 1, z: pz }, "minecraft:air");
          }
        }
        for (const [dy, block] of blocks) dimension.setBlockPermutation({ x: px, y: top + 1 + dy, z: pz }, block);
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
  const relief = new Relief(dimension), sea = site.ground === "seabed", [x0, , z0, x1, , z1] = zone.box;
  if (!sea && !zone.name.includes("nature")) await work(clearTrees(dimension, x + x0, y - 12, z + z0, x + x1, y + 30, z + z1, exists), "Roden");
  const height = (px, pz) => {
    const g = relief.at(px, pz);
    return g && isNatural(g.id) && Boolean(g.water) === sea ? g.y : undefined;
  };
  await work(drape(zone.name, zone, { dimension, x, z }, height, !sea), "Landschaft");
  await sweep(dimension, [x0, -60, z0, x1, 60, z1], x, y, z);
}

/** Ein Dorf: Jedes Haus bekommt seine eigene Höhe, die Wege folgen dem Land. Gibt die Höhen der Bauteile zurück (0 = wie im Muster). */
async function village(site, spec, { dimension, x, y, z, relief, level: flat }) {
  const lifts = [], houses = [];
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
    if (flat) await prepare(relief, part.rows, x, z, floor, { margin: 4, clear: 8, sea: 62 });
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
  for (const [i, part] of spec.parts.entries()) {
    if (part.floor !== undefined) continue;
    if (flat) {
      const [x0, z0, x1, z1] = footprint(part.rows, part.box);
      await work(clearTrees(dimension, x + x0 - 1, y - 12, z + z0 - 1, x + x1 + 1, y + 26, z + z1 + 1, exists), "Roden");
      const seen = new Relief(dimension);
      await work(drape(`${spec.name}/${part.n ?? i}`, part, { dimension, x, z }, (px, pz) => smooth(px, pz) ?? seen.at(px, pz)?.y), "Wege");
    } else {
      await tiles(`${spec.name}/${part.n ?? i}`, part.tiles, dimension, x, y, z);
    }
  }
  for (const [i, part] of houses) {
    await tiles(`${spec.name}/${part.n ?? i}`, part.tiles, dimension, x, y + lifts[i], z);
    await work(mend(part.corners, dimension, x, y + lifts[i], z), "Treppen");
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
        world.structureManager.place(tile, dimension, { x: x + a, y: y + b, z: z + c });
        yield;
      }
    })(), "Kacheln"));
  }
}

/** Räumt einen Kasten leer (für Räume, die neu gebaut werden). */
export const empty = (dimension, from, to, block = "minecraft:air") => work(fill(dimension, from.x, from.y, from.z, to.x, to.y, to.z, block), "Räumen");
