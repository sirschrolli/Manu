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
import { later, report } from "../core/time.js";
import { SITES } from "./generated/sites.js";
import { clearTrees, fill, groundAt, isFirm, isNatural, isSoft, isWater, level, Relief, sift, steady, weed } from "./ground.js";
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

/** So viele Blöcke (auch leere) fassen die Kacheln, die in einem Tick kommen, höchstens: rund acht Millisekunden */
const BULK = 8000;
/** Setzt die Kacheln eines Bauteils von unten nach oben. Dichtes Mauerwerk ist in dünne Scheiben geschnitten: Liegen mehrere übereinander, kommen sie in einem
 *  Tick, denn sie berühren dieselben 16er-Würfel. `bends`: die Ecken runder Treppen (`mend`). */
function tiles(name, corners, dimension, x, y, z, bends) {
  trace("setze", name, corners.length, "Kacheln");
  return work((function* () {
    for (let i = 0; i < corners.length;) {
      const [a, b, c] = corners[i], group = [];
      let wide = 1, high = 1, long = 1, low = b, bulk = 0;
      for (; i < corners.length && corners[i][0] === a && corners[i][2] === c; i++) {
        const tile = world.structureManager.get(`kaw:${name}_${i}`), { x: w, y: h, z: l } = tile?.size ?? { x: 1, y: 1, z: 1 };
        if (group.length && bulk + w * h * l > BULK) break;
        group.push([tile, i, corners[i][1]]);
        bulk += w * h * l;
        const top = Math.max(low + high, corners[i][1] + h);
        low = Math.min(low, corners[i][1]);
        [wide, high, long] = [Math.max(wide, w), top - low, Math.max(long, l)];
      }
      yield* turn(dimension, x + a + wide / 2, z + c + long / 2, cubes(x + a, y + low, z + c, { x: wide, y: high, z: long }));
      for (const [tile, n, up] of group) {
        try {
          world.structureManager.place(tile ?? `kaw:${name}_${n}`, dimension, { x: x + a, y: y + up, z: z + c });
        } catch (error) {
          report(`Kachel ${name}_${n}`, error);
        }
      }
      // im selben Tick: Dann wird der Würfel nur einmal neu gezeichnet
      if (bends) bend(bends, [a, low, c, a + wide, low + high, c + long], dimension, x, y, z);
      yield;
    }
    yield* mend(bends, dimension, x, y, z);
  })(), "Kacheln");
}

/** Was von Bäumen, Ranken, Gras und Blumen abfällt, wenn der Bauplatz gerodet wird */
const CHAFF = /(?:berries|_sapling|_propagule|_seeds|_petals|:(?:bamboo|stick|snowball|apple|leaf_litter|sugar_cane|reeds|kelp|vine|cocoa_beans|\w*(?:tulip|orchid|bluet|daisy|flowers?|mushroom|moss_carpet|eyeblossom|bush|fern|grass)|dandelion|poppy|allium|cornflower|lilac|peony|sunflower|lily_of_the_valley))$/;
/** Räumt auf, was beim Bauen ins Rutschen kam und irgendwo hängen blieb (am Rand des geladenen Gebiets fällt nichts zu Ende) – und was beim Roden abfiel: Im Hof einer
 *  neuen Burg lagen sonst siebzig Leuchtbeeren, in einem Bambuswald achtzig Stangen, jede ein eigenes Wesen. */
export async function sweep(dimension, [x0, y0, z0, x1, y1, z1], x, y, z) {
  const area = { location: { x: x + x0 - 8, y: y + y0 - 24, z: z + z0 - 8 }, volume: { x: x1 - x0 + 16, y: y1 - y0 + 48, z: z1 - z0 + 16 } };
  const falling = () => dimension.getEntities({ ...area, type: "minecraft:falling_block" });
  const chaff = () => {
    for (const e of dimension.getEntities({ ...area, type: "minecraft:item" })) if (CHAFF.test(e.getComponent("minecraft:item")?.itemStack.typeId ?? "")) e.remove();
  };
  try {
    for (let i = 0; i < 6 && falling().length; i++) await system.waitTicks(10);
    for (const e of falling()) e.remove();
    chaff();
    later(160, chaff, "Aufräumen");                                       // (Ranken lösen sich erst nach und nach)
  } catch (error) {
    report("Aufräumen", error);
  }
}

/** Reihenfolge wie in tools/kaw/structures.py (CORNERS); die nächste Nummer meint einen Stiel, der sich zu seiner Frucht neigt */
const CORNERS = ["none", "inner_left", "inner_right", "outer_left", "outer_right"], STEM = CORNERS.length;
/** Wohin er sich neigt: `facing_direction` 2 bis 5 */
const ASIDE = [[0, -1], [0, 1], [-1, 0], [1, 0]];

/** Von Hand gelegte Treppenecken (Kegeldächer): Beim Setzen einer Kachel rechnet das Spiel sie neu, hier kommen sie zurück – die in diesem Kasten. */
function bend(list, [x0, y0, z0, x1, y1, z1], dimension, x, y, z) {
  for (let i = 0; i < list.length; i += 4) {
    const [a, b, c] = [list[i], list[i + 1], list[i + 2]];
    if (a >= x0 && a < x1 && b >= y0 && b < y1 && c >= z0 && c < z1) turnCorner(dimension, { x: x + a, y: y + b, z: z + c }, list[i + 3]);
  }
}
/** Setzt eine handgelegte Treppenecke (Nummer in CORNERS); false, wenn dort noch nichts geladen ist. */
export function cornerAt(dimension, at, number) {
  if (!dimension.getBlock(at)) return false;
  turnCorner(dimension, at, number);
  return true;
}
function turnCorner(dimension, at, number) {
  if (number === STEM) return void lean(dimension, at);
  const block = dimension.getBlock(at)?.permutation, now = block?.getState("minecraft:corner"), corner = CORNERS[number];
  if (now === undefined || now === corner) return;
  dimension.setBlockPermutation(at, block.withState("minecraft:corner", corner));
}
/** Neigt den Stiel wieder zu seinem Kürbis: Lag der beim Setzen der Kachel noch nicht da, hat das Spiel ihn aufgerichtet. */
function lean(dimension, { x, y, z }) {
  const stem = dimension.getBlock({ x, y, z });
  if (!/:(?:pumpkin|melon)_stem$/.test(stem?.typeId ?? "") || stem.permutation.getState("facing_direction") > 1) return;
  const side = ASIDE.findIndex(([east, south]) => /:(?:pumpkin|melon_block)$/.test(dimension.getBlock({ x: x + east, y, z: z + south })?.typeId ?? ""));
  if (side >= 0) stem.setPermutation(stem.permutation.withState("facing_direction", side + 2));
}
/** Sieht am Ende noch zweimal nach: Die Nachbarkachel rührt daran, und eine Ecke an der nächsten. */
function* mend(list, dimension, x, y, z) {
  for (let round = 0; list && round < 2; round++) {
    for (let i = 0; i < list.length; i += 4) {
      turnCorner(dimension, { x: x + list[i], y: y + list[i + 1], z: z + list[i + 2] }, list[i + 3]);
      if (i % 80 === 0) yield;
    }
  }
}

/** Ein Text aus der Java-Mod: Wort oder Schlüssel. */
const words = lines => ({ rawtext: lines.flatMap((line, i) => [...(i ? [{ text: "\n" }] : []), typeof line === "string" ? { text: line } : line]) });

/** Beschriftet ein Schild ([a, b, c, Vorderseite, Rückseite]) an seinem Ort in der Welt; false, wenn dort noch nichts geladen ist. */
export function label([, , , front, back], dimension, at) {
  const found = dimension.getBlock(at);
  if (!found) return false;
  const sign = found.getComponent("minecraft:sign");
  if (!sign) return true;
  sign.setText(words(front), "Front");
  if (back) sign.setText(words(back), "Back");
  return true;
}
function labels(signs, dimension, x, y, z) {
  for (const sign of signs ?? []) {
    try {
      label(sign, dimension, { x: x + sign[0], y: y + sign[1], z: z + sign[2] });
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
async function prepare(slate, relief, rows, x, z, floor, { margin = 7, clear = 6, fluid, sea, base, track } = {}) {
  if (!rows?.length) return;
  const [x0, z0, x1, z1] = footprint(rows);
  trace("ebne", x + x0, z + z0, x + x1, z + z1, "auf", floor);
  if (!fluid) await work(clearTrees(slate, x + x0 - 3, floor - 2, z + z0 - 3, x + x1 + 3, Math.min(floor + 38, relief.dimension.heightRange.max - 1), z + z1 + 3, exists), "Roden");
  await work(level(relief, rows, x, z, floor, { margin, clear, fluid, sea, base, slate, track }), "Ebnen");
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

/** Auch um die Wachtürme am Ende der Brücken (spec.info.towers, tools/kaw/pflege_esse.py) ist der Fels geschmolzen: [Halbmesser, Scheitelhöhe] */
const NICHE = [9, 17];
function* niche(slate, x, y, z, [radius, high]) {
  const inside = (px, py, pz) => ((px - x) ** 2 + (pz - z) ** 2) / radius ** 2 + (Math.max(0, py - y) / high) ** 2 < 1;
  yield* sift(slate, x - radius, y, z - radius, x + radius, y + high - 1, z + radius, "minecraft:air", { excludeTypes: ["minecraft:air", "minecraft:bedrock"] }, inside);
  yield* sift(slate, x - radius, y - 1, z - radius, x + radius, y - 1, z + radius, "minecraft:lava", { excludeTypes: ["minecraft:air", "minecraft:lava", "minecraft:flowing_lava", "minecraft:bedrock"] }, inside);
}

/**
 * Wohin das Tor einer Burg zeigt: { x, z, out } – die Richtung und wie weit das Bauwerk dorthin reicht. Die kleineren strecken ihr Torhaus vor, bei den Stammburgen
 * liegt der Thron dem Tor gegenüber. (An allen zwanzig Entwürfen nachgesehen: Das Fallgitter liegt immer auf der Mittelachse.)
 */
export function gateOf(spec) {
  const [x0, , z0, x1, , z1] = spec.box, sides = [[1, 0, x1], [-1, 0, -x0], [0, 1, z1], [0, -1, -z0]].sort((a, b) => b[2] - a[2]), throne = spec.anchors?.throne;
  const [x, z, out] = sides[0][2] > sides[1][2] + 2 || !throne ? sides[0] : sides.sort((a, b) => a[0] * throne[0] + a[1] * throne[2] - b[0] * throne[0] - b[1] * throne[2])[0];
  return { x, z, out };
}
/** Vor ihrem Tor hält jede Burg den Wald klein (so breit nach beiden Seiten, so weit hinaus): Angreifer sollen dort keine Deckung finden – und Rammbock, Turm und
 *  Planwagen kommen ans Tor. In der Mitte führt ein ausgefahrener Weg hinaus. */
const AVENUE = { wide: 7, long: 18 }, WAY = ["minecraft:gravel", "minecraft:coarse_dirt", "minecraft:grass_path"];
const glade = (x, z, { x: gx, z: gz, out }) => {
  const ends = [x + gx * (out + 1), x + gx * (out + AVENUE.long)], along = [z + gz * (out + 1), z + gz * (out + AVENUE.long)], a = gz ? AVENUE.wide : 0, b = gx ? AVENUE.wide : 0;
  return [Math.min(...ends) - a, Math.min(...along) - b, Math.max(...ends) + a, Math.max(...along) + b];
};
function* pave(dimension, x, z, gate) {
  for (let d = 0; d <= AVENUE.long; d++) {
    for (let w = -2; w <= 2; w++) {
      const at = { x: x + gate.x * (gate.out + d) + gate.z * w, z: z + gate.z * (gate.out + d) + gate.x * w }, dice = Math.random();
      // an den Rändern und zum Ende hin franst er aus
      if (dice > (Math.abs(w) === 2 ? 0.5 : 1.2 - 0.7 * d / AVENUE.long)) continue;
      const g = groundAt(dimension, at.x, at.z);
      if (!g || g.water || !isNatural(g.id) || !isFirm(dimension.getBlock({ ...at, y: g.y - 1 }))) continue;
      const above = dimension.getBlock({ ...at, y: g.y + 1 });
      if (above && !above.isAir && isSoft(above.typeId)) above.setType("minecraft:air");
      dimension.setBlockType({ ...at, y: g.y }, WAY[Math.floor(Math.random() * WAY.length)]);
    }
    yield;
  }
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
  for (const [tx, tz] of spec.info?.towers ?? []) await work(niche(slate, x + tx, y, z + tz, NICHE), "Glutdom");
  // unter der Erde: erst den Kies ringsum festigen, sonst rutscht er in die Räume
  if (site.ground === "rock" || y + y1 < 40) await work(steady(slate, x + x0 - 1, Math.max(y + y0, dimension.heightRange.min), z + z0 - 1, x + x1 + 1, y + (site.ground === "rock" ? Math.min(y1, 28) : y1 + 2), z + z1 + 1), "Festigen");
  const gate = flat && site === SITES.realm_castle && gateOf(spec);
  if (gate) {
    const [gx0, gz0, gx1, gz1] = glade(x, z, gate);
    await work(clearTrees(slate, gx0, y - 14, gz0, gx1, Math.min(y + 34, dimension.heightRange.max - 1), gz1, exists), "Vorfeld");
  }
  trace("forme");
  await work(slate.carve(), "Gelände");
  await tiles(spec.name, spec.tiles, dimension, x, y, z, spec.corners);
  if (gate) await work(pave(dimension, x, z, gate), "Weg zum Tor");
  labels(spec.signs, dimension, x, y, z);
  return undefined;
}

/** Was an einem anderen Block hängt: Steht der im Nachbar-Chunk, kommt er vielleicht erst einen Augenblick später – dann fiele es ab. */
const HANGS = /banner|torch|lantern|ladder|_sign$|_button$|lever|vine|frame$|chain$|bell$|tripwire_hook/;
/** Legt eine Straße (oder eine Landschaft) Säule für Säule auf das Gelände: Die Kachel sagt, was wo liegt, das Land, wie hoch. `clean`: Gras und
 *  Blumen, die im Weg wären, verschwinden vorher, statt herunterzufallen. `late`: eine zweite Tafel für alles, was hängt (danach setzen). */
function* drape(slate, name, part, { x, z }, height, clean = false, late = slate, wanted = () => true) {
  for (let i = 0; i < part.tiles.length; i++) {
    if (!wanted(part.tiles[i])) continue;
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

/** Was auf einem Dorfweg gebaut und höchstens so viele Blöcke breit ist, bleibt in einem Stück; so tief reichen seine Pfosten, wo daneben ein Graben ist */
const WHOLE = 11, DEEPEST = 24;
/** Wie `drape`, für die Wege eines Dorfs: Der Belag liegt Säule für Säule auf dem Land. Ein Torbogen, eine Laterne mit Arm, ein Wegweiser aber stehen auf EINER Höhe und
 *  bekommen festen Stand (wie VillageGates in Java) – sonst wären sie am Hang in Stufen zerschert. Gibt die Tafeln zurück: [[Schild, Stelle in der Welt] …]
 *  `rises` (Pfahldorf): Hierher kommen die Treppen vom Land auf die Stege als [x, z, Stufe], sie richten sich nach dem Steg und nicht nach ihrer Säule (`ascent`). */
function* street(slate, name, part, { x, z }, height, late, rises) {
  const columns = new Map(), built = new Map(), keyOf = (a, c) => (a + 512) * 1024 + c + 512, solid = block => block && block.type.id !== "minecraft:air";
  // Steigt der Weg schon im Muster (Hangdorf), zählt jede Lage ab seinem Belag: Das Land hat hier seinen eigenen Hang
  const [dx, dz, ox, oz, ...rise] = part.slope ?? [], baseOf = (a, c) => (rise.length ? rise[Math.max(0, Math.min(rise.length - 1, (a - ox) * dx + (c - oz) * dz))] + 1 : 0);
  for (const [i, [a, b, c]] of part.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${name}_${i}`);
    if (!tile) continue;
    const { x: sx, y: sy, z: sz } = tile.size;
    for (let tx = 0; tx < sx; tx++) for (let tz = 0; tz < sz; tz++) {
      const key = keyOf(a + tx, c + tz);
      let column = columns.get(key);
      for (let ty = 0; ty < sy; ty++) {
        const block = tile.getBlockPermutation({ x: tx, y: ty, z: tz });
        if (!block) continue;
        if (!column) columns.set(key, (column = { a: a + tx, c: c + tz, base: baseOf(a + tx, c + tz), blocks: new Map() }));
        column.blocks.set(b + ty, block);
        if (b + ty >= column.base + 2 && solid(block)) built.set(key * 128 + b + ty + 32, column);
      }
      if ((tx * sz + tz) % 16 === 0) yield;
    }
  }
  // Was wenigstens zwei Blöcke über dem Weg zusammenhängt, ist ein Ding – samt den Pfosten, auf denen es steht
  const seen = new Set();
  for (const first of built.keys()) {
    if (seen.has(first)) continue;
    const thing = [first], area = [Infinity, Infinity, -Infinity, -Infinity];
    seen.add(first);
    for (let k = 0; k < thing.length; k++) {
      const { a, c } = built.get(thing[k]), dy = thing[k] % 128 - 32;
      [area[0], area[1], area[2], area[3]] = [Math.min(area[0], a), Math.min(area[1], c), Math.max(area[2], a), Math.max(area[3], c)];
      for (let da = -1; da <= 1; da++) for (let dc = -1; dc <= 1; dc++) for (let d = dy - 1; d <= dy + 1; d++) {
        const next = keyOf(a + da, c + dc) * 128 + d + 32;
        if (built.has(next) && !seen.has(next)) seen.add(next), thing.push(next);
      }
      if (k % 24 === 23) yield;
    }
    if (area[2] - area[0] >= WHOLE || area[3] - area[1] >= WHOLE) continue;                     // (eine Mauer folgt weiter dem Land)
    // (`ground`: um so viel liegt das ganze Ding höher als im Muster)
    const heights = [];
    for (let a = area[0]; a <= area[2]; a++) for (let c = area[1]; c <= area[3]; c++) heights.push((height(x + a, z + c) ?? -999) + 1 - baseOf(a, c));
    const ground = heights.sort((p, q) => p - q)[heights.length >> 1];
    if (ground < -500) continue;
    for (const cell of thing) {
      const column = built.get(cell);
      let low = Math.min(column.low ?? 99, cell % 128 - 32);
      while (low > column.base && solid(column.blocks.get(low - 1))) low--;
      Object.assign(column, { ground, low });
    }
    yield;
  }
  let n = 0;
  for (const { a, c, base, blocks, ground, low = 99 } of columns.values()) {
    if (++n % 16 === 0) yield;
    const px = x + a, pz = z + c, top = height(px, pz);
    if (top === undefined) continue;
    const put = (from, to, block) => (HANGS.test(block.type.id) ? late : slate).run(px, pz, from, to, block);
    if (rises && /_stairs$/.test(blocks.get(1)?.type.id ?? "")) {
      rises.push([px, pz, blocks.get(1)]);
      blocks.delete(1);
    }
    for (const [dy, block] of blocks) if (dy < low) put(top + 1 + dy - base, top + 1 + dy - base, block);
    for (const [dy, block] of blocks) if (dy >= low) put(ground + dy, ground + dy, block);
    if (low === base && ground + low > top + 1) put(Math.max(top + 1, ground + low - DEEPEST), ground + low - 1, blocks.get(low));
  }
  return (part.signs ?? []).flatMap(sign => {
    const [a, dy, c] = sign, column = columns.get(keyOf(a, c)), up = column && (dy >= (column.low ?? 99) ? column.ground : (height(x + a, z + c) ?? NaN) + 1 - column.base);
    return Number.isFinite(up) ? [[sign, { x: x + a, y: up + dy, z: z + c }]] : [];
  });
}

/** Wohin eine Treppe ansteigt (weirdo_direction), und so viele Stufen führen höchstens hinab */
const UPHILL = [[1, 0], [-1, 0], [0, 1], [0, -1]], FLIGHT = 8;
/**
 * Der Aufgang auf den Steg eines Pfahldorfs: Stufe um Stufe hinaus und hinab, bis das Land sie trägt – im Wasser bis unter seinen Spiegel, damit auch ein Schwimmer
 * hinaufkommt. (px, pz) ist das Ende des Stegs, `step` die Stufe, die das Muster dort hat (tools/kaw/pflege_orte.py: landing). `taken`: Steht an dieser Stelle ein Haus?
 */
function* ascent(slate, relief, [px, pz, step], height, taken) {
  const uphill = step.getState("weirdo_direction"), [dx, dz] = UPHILL[uphill], way = height(px + dx, pz + dz), boards = step.type.id.replace(/_stairs$/, "_planks");
  if (way === undefined) return;
  for (let k = 0; k < FLIGHT; k++) {
    // (die Planken des Stegs liegen zwei über dem Weg)
    const x = px - dx * k, z = pz - dz * k, y = way + 2 - k, ground = relief.at(x, z);
    if (!ground || k && taken(x, z)) return;
    const land = ground.y + ground.water;
    if (ground.water ? land > y : land >= y) {
      // liegt das Land gleich hinter dem Steg eine Stufe höher als er, führt die Treppe dorthin hinauf
      if (!k && land === y + 1) slate.run(x, z, land, land, step.withState("weirdo_direction", uphill ^ 1));
      return;
    }
    slate.run(x, z, y, y, step, land >= y);
    slate.run(x, z, y + 1, y + 3, "minecraft:air");
    if (y - 1 > land) slate.run(x, z, land + 1, y - 1, boards);
    yield;
  }
}

/** So viel muss rings um ein Bauwerk geladen sein: so weit wird geebnet, gerodet und gemäht (die Aschenesse reicht mit ihren Brücken weiter als ihr Dom). */
export const RIM = 18;
const RIM_DOME = 4;
/** Der Kasten in der Welt, der für ein Bauwerk geladen sein muss: { x0, z0, x1, z1 } */
export function grounds(kind, { x, z, variant = 0 }) {
  const spec = SITES[kind].variants[variant], rim = DOMES[spec.info?.sample] ? RIM_DOME : spec.parts ? RIM - 2 : RIM, boxes = (spec.parts ?? [spec]).map(part => part.box);
  const low = i => Math.min(...boxes.map(b => b[i])), high = i => Math.max(...boxes.map(b => b[i]));
  return { x0: x + low(0) - rim, z0: z + low(2) - rim, x1: x + high(3) + rim, z1: z + high(5) + rim };
}

/**
 * Die Landschaft um ein Drachennest: Asche, Schnee, Sturmstein … auf dem Land, wie es ist; Bäume, die dort nicht wüchsen, verschwinden.
 * Sie reicht viel weiter als das Nest. Darum entsteht sie in vier Vierteln: `load(kasten, arbeit)` lädt jedes für sich (load.js: withLoaded) – sonst hielte sie
 * eine Minute lang fast alles besetzt, was das Spiel dem Paket an Chunks erlaubt, und nirgends sonst entstünde etwas.
 */
export async function landscape(kind, at, load = (box, fn) => fn()) {
  const zone = SITES[kind].zone;
  if (!zone) return;
  // geteilt wird zwischen zwei Kacheln
  const halves = i => {
    const starts = [...new Set(zone.tiles.map(tile => tile[i]))].sort((a, b) => a - b), middle = starts[Math.ceil(starts.length / 2)] ?? Infinity;
    return [[-Infinity, middle], [middle, Infinity]];
  };
  const [x0, , z0, x1, , z1] = zone.box;
  for (const [west, east] of halves(0)) {
    for (const [north, south] of halves(2)) {
      const box = [Math.max(x0, west), Math.max(z0, north), Math.min(x1, east - 1), Math.min(z1, south - 1)];
      if (box[2] < box[0] || box[3] < box[1]) continue;
      await load({ x0: at.x + box[0] - RIM, z0: at.z + box[1] - RIM, x1: at.x + box[2] + RIM, z1: at.z + box[3] + RIM }, () => quarter(kind, at, box));
    }
  }
}
async function quarter(kind, { dimension, x, y, z }, [x0, z0, x1, z1]) {
  const site = SITES[kind], zone = site.zone, relief = new Relief(dimension), sea = site.ground === "seabed", slate = new Slate(dimension);
  if (!sea && !zone.name.includes("nature")) await work(clearTrees(slate, x + x0, y - 12, z + z0, x + x1, y + 30, z + z1, exists), "Roden");
  const height = (px, pz) => {
    const g = relief.at(px, pz);
    return g && isNatural(g.id) && Boolean(g.water) === sea ? g.y : undefined;
  };
  await work(drape(slate, zone.name, zone, { x, z }, height, !sea, slate, ([a, , c]) => a >= x0 && a <= x1 && c >= z0 && c <= z1), "Landschaft");
  await work(weed(slate, x + x0 - BRANCHES, y - 40, z + z0 - BRANCHES, x + x1 + BRANCHES, y + 40, z + z1 + BRANCHES), "Mähen");
  await work(slate.carve(), "Gelände");
  await sweep(dimension, [x0, -60, z0, x1, 60, z1], x, y, z);
}

/** Ein Dorf: Jedes Haus bekommt seine eigene Höhe, die Wege folgen dem Land. Gibt die Höhen der Bauteile zurück (0 = wie im Muster). `former`: So hoch standen sie schon einmal (nach einem
 *  Absturz fehlt ein Teil des Dorfs, der Rest steht noch: Aus dem Land lässt sich ihre Höhe nicht mehr lesen). */
async function village(site, spec, { dimension, x, y, z, relief, level: flat, former }) {
  const lifts = [], houses = [], squares = [], slate = new Slate(dimension);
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
  /** Ein schmaler Graben quer über den Weg bekommt eine Brücke, statt dass der Weg hineinfällt */
  const known = new Map(), over = (px, pz) => {
    const key = px * 65536 + pz;
    if (known.has(key)) return known.get(key);
    let own = smooth(px, pz);
    if (own !== undefined) {
      const near = [[5, 0], [-5, 0], [0, 5], [0, -5], [4, 4], [-4, 4], [4, -4], [-4, -4]].map(([dx, dz]) => smooth(px + dx, pz + dz) ?? own).sort((p, q) => p - q), middle = near[4];
      if (middle - own > 3) own = middle;
    }
    known.set(key, own);
    return own;
  };
  // Im Pfahldorf liegen die Stege im Muster zwei Blöcke über dem Land, die Häuser stehen hier nur eine Stufe darüber (sonst käme niemand ohne eigene Blöcke hinauf: tools/begehen.py).
  // Die Stege kommen auf dieselbe Höhe – sonst läge vor jeder Haustür eine Stufe.
  const piles = spec.info?.style === "stilt" ? 1 : 0, way = (px, pz) => {
    const h = over(px, pz);
    return h === undefined ? h : h - piles;
  };
  // Der Platz ist eben wie in Java (VillageSquare): Brunnenhaus und Marktstände stehen gerade. Danach richten sich Häuser und Wege ringsum. (Im Pfahldorf trägt ihn das Wasser.)
  for (const [i, part] of spec.parts.entries()) {
    if (!flat || part.kind !== "square" || spec.info?.style === "stilt") continue;
    const [x0, z0, x1, z1] = footprint(part.rows, part.box), lie = relief.survey(x + x0, z + z0, x + x1, z + z1, 3);
    if (!lie.n) continue;
    const ground = former ? (former[i] ?? 0) + y - 1 : Math.max(lie.water > 0.3 ? 63 : -60, lie.middle);
    lifts[i] = ground - (y - 1);
    squares.push([i, part, ground]);
    await prepare(slate, relief, part.rows, x, z, ground, { margin: 7, clear: 12, sea: 62, track: true });
  }
  // erst die Höhen aller Häuser, dann die Wege, zuletzt die Häuser (sie liegen über den Wegen)
  for (const [i, part] of spec.parts.entries()) {
    if (lifts[i] !== undefined) continue;
    if (part.floor === undefined) {
      // (Wege, Plätze und Mauern liegen Säule für Säule auf dem Land. Wer dort steht, richtet sich nach dem Land an seinem Platz: der Händler am Marktstand, die Wachen.)
      if (former) {
        lifts[i] = former[i] ?? 0;
        continue;
      }
      const lift = ([a, , c]) => (smooth(x + Math.floor(a), z + Math.floor(c)) ?? y - 1) - (y - 1) - piles, spots =(part.people ?? []).map(p => p[5]?.work ?? p.slice(1, 4));
      lifts[i] = !flat ? 0 : spots.length ? spots.map(lift) : lift([(part.box[0] + part.box[3]) / 2, 0, (part.box[2] + part.box[5]) / 2]);
      continue;
    }
    const [x0, z0, x1, z1] = footprint(part.rows, part.box), lie = flat && relief.survey(x + x0, z + z0, x + x1, z + z1, 4);
    if (!lie?.n) {
      lifts[i] = 0;
      houses.push([i, part, y + part.floor]);
      continue;
    }
    // Wie in Java (VillagePlanner.floor): Der Fußboden liegt im Land, nicht darauf – so hoch wie der Weg vor der Haustür oder eine Stufe darüber. Weicht das Land unter
    // dem Haus weiter davon ab, folgt es dem Weg höchstens drei Blöcke hinauf oder hinab. Pfahlbauten stehen eine Stufe über Land und Wasser, genau so hoch wie der Steg vor ihrer
    // Tür (seine Planken liegen zwei über `way`).
    const stilt = part.floor > 0, wet = lie.water > 0.3, ahead = part.front ? (stilt ? way : smooth)(x + part.front[0], z + part.front[1]) : undefined;
    let floor = lie.middle;
    if (stilt) {
      const land = Math.max(wet ? 62 : -60, floor);
      floor = ahead === undefined ? land + 1 : Math.max(land - 2, Math.min(land + 4, ahead + 2));
    } else {
      if (ahead !== undefined) floor = Math.max(lie.middle - 3, Math.min(lie.middle + 3, Math.max(ahead, Math.min(ahead + 1, floor))));
      floor = Math.max(wet ? 63 : -60, floor);
    }
    if (former) floor = (former[i] ?? 0) + y + part.floor;
    lifts[i] = floor - y - part.floor;
    houses.push([i, part, stilt ? floor - 1 : floor]);
  }
  for (const [, part, ground] of houses) {
    if (flat) await prepare(slate, relief, part.rows, x, z, ground, { margin: 4, clear: 8, sea: 62, track: true });
  }
  const roads = spec.parts.map((part, i) => [`${spec.name}/${part.n ?? i}`, part, i]).filter(([, part, i]) => part.floor === undefined && !squares.some(([square]) => square === i));
  if (flat) {
    // erst alle Wege roden, dann alle legen: Sonst nähme der nächste Weg dem vorigen die Laternenpfähle
    for (const [, part] of roads) {
      const [x0, z0, x1, z1] = footprint(part.rows, part.box);
      await work(clearTrees(slate, x + x0 - 1, y - 12, z + z0 - 1, x + x1 + 1, y + 26, z + z1 + 1, exists), "Roden");
    }
    const late = new Slate(dimension), boards = [], rises = [];
    for (const [name, part] of roads) {
      boards.push(...await work(street(slate, name, part, { x, z }, way, late, piles ? rises : undefined), "Wege"));
      const [x0, z0, x1, z1] = footprint(part.rows, part.box);
      await work(weed(slate, x + x0 - BRANCHES, y - 24, z + z0 - BRANCHES, x + x1 + BRANCHES, y + 30, z + z1 + BRANCHES), "Mähen");
    }
    const taken = (px, pz) => houses.some(([, { box: [x0, , z0, x1, , z1] }]) => px - x >= x0 && px - x <= x1 && pz - z >= z0 && pz - z <= z1);
    for (const rise of rises) await work(ascent(slate, relief, rise, way, taken), "Aufgang");
    await work(slate.carve(), "Gelände");
    await work(late.carve(), "Laternen am Weg");
    // (am Dorftor steht der Name des Dorfs)
    for (const [sign, at] of boards) {
      try {
        label(sign, dimension, at);
      } catch (error) {
        report("Schild", error);
      }
    }
  } else for (const [name, part] of roads) {
    await tiles(name, part.tiles, dimension, x, y, z);
    labels(part.signs, dimension, x, y, z);
  }
  for (const [i, part] of [...squares, ...houses]) {
    await tiles(`${spec.name}/${part.n ?? i}`, part.tiles, dimension, x, y + lifts[i], z, part.corners);
    labels(part.signs, dimension, x, y + lifts[i], z);
  }
  return lifts.some(l => (Array.isArray(l) ? l.some(Boolean) : l)) ? lifts : undefined;
}

/**
 * Setzt ein Bauwerk. `kind`: Art wie in Java („crypt“, „village_timber“), `variant`: Nummer der Spielart; x, y, z: Ursprung.
 * Gibt { variant, lifts } zurück (`lifts`: um wie viel jedes Haus eines Dorfs höher steht als im Muster; bei Wegen, Plätzen und Mauern je Bewohner eine Zahl).
 */
export async function raise(kind, { dimension, x, y, z, variant = 0, relief = new Relief(dimension), level: flat = true, spread = 0, former }) {
  const site = SITES[kind], spec = site?.variants[variant % site.variants.length];
  if (!spec) throw new Error(`kein Bauwerk „${kind}“`);
  const place = { dimension, x: Math.floor(x), y: Math.floor(y), z: Math.floor(z), relief, level: flat, spread, former };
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
