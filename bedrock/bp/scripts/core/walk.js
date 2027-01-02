// Zu Fuß: Wesen gehen dorthin, wohin ein Script sie schickt. Bedrock kennt dafür keinen Befehl – darum sucht dieses Modul den Weg selbst
// (A* über die Blöcke, verteilt auf mehrere Ticks) und schiebt das Wesen ihm entlang. So laufen Bürger, Dorfbewohner und Soldaten zuverlässig:
// durch Türen und Zauntore (die sie hinter sich schließen), Treppen und Leitern hinauf und hinab, um Zäune, Feuer und Felder herum.
//
//   const state = walkTo(bürger, { x, y, z }, { speed: STROLL, reach: 1.5 });   // immer wieder aufrufen; das Ziel darf sich bewegen
//      "there"  ist da (näher als `reach`)       "going"  unterwegs (oder sucht noch)
//      "lost"   es gibt keinen Weg; er steht so nah am Ziel, wie es ging – nach acht Sekunden (sieht es niemand: nach zwei) wird er hingesetzt
//               und gilt als da; `wait` ändert die Frist (Ticks), mit jump: false bleibt er stehen; strict: true geht gar nicht erst los
//      `fields: true`: Er darf über Felder gehen (der Bauer), alle anderen gehen lieber weit darum herum
//   stopWalk(wesen)          anhalten
//   walking(wesen)           geht er gerade?
//   seen(dimension, ort)     könnte es ein Spieler sehen?
//   standNear(dimension, ort, { from, to })   ein freier Platz zum Stehen in der Nähe
//   escape(dimension, von, vor)   der Weg fort von jemandem (für `walkAlong`), reachable(dimension, von)   wohin man von hier überall käme
//   changed(dimension, ort)  hier hat ein Script einen Block gesetzt (sonst weiß es die Wegsuche erst nach ein paar Sekunden)
//
// Das Wesen braucht im Verhalten "minecraft:variable_max_auto_step" mit 1.3 (dann steigt es über ganze Blöcke, auch aus Schlamm oder Schnee, ohne zu springen – und
// zertrampelt kein Feld) und keine eigenen Ziele, die laufen (random_stroll, panic …) – siehe bp/entities/siedlung.patch.json. Gemessen auf
// 1.26.71 (tests/walk.js): alle kommen an; 24 Leute zugleich kosten 0,2 ms je Tick, eine Wegsuche höchstens ein paar Ticks nebenher.
import { system, world } from "@minecraft/server";
import { everyone } from "./everyone.js";
import { LOCKED } from "./locked.js";
import { GROUND } from "../data/ground.js";
import { guard, job, report } from "./time.js";

/** Tempo in Blöcken je Tick: bummeln, gehen, sich beeilen, rennen. */
export const STROLL = 0.09, WALK = 0.12, HURRY = 0.16, RUN = 0.21;

// ------------------------------------------------------------------------------------------- Was ein Block für einen Fußgänger ist
// (die ersten zehn Nummern stehen auch in tools/kaw/town.py)
const FREE = 0, FULL = 1, WALL = 2, DOOR = 3, GATE = 4, BAD = 5, WATER = 6, SLAB = 7, LOW = 8, CLIMB = 9, LAYER = 10, FIELD = 11, ROAD = 12, FLAP = 13, THIN = 14, PERCH = 15, SNOW = 16;
/** Hier geht man ungehindert, auch schräg: leer, oder nur eine dünne Lage Schnee */
const clear = kind => kind === FREE || kind === SNOW;

const list = text => text.split(" ");
const KINDS = new Map();
for (const [kind, names] of [
  [FREE, "air allium azure_bluet bamboo_sapling beetroot blue_orchid brown_mushroom red_mushroom bush cactus_flower carrots closed_eyeblossom open_eyeblossom cornflower crimson_roots warped_roots"
    + " crimson_fungus warped_fungus dandelion golden_dandelion deadbush fern firefly_bush frame glow_frame glow_lichen hanging_roots large_fern leaf_litter lever lilac lily_of_the_valley melon_stem"
    + " pumpkin_stem nether_sprouts nether_wart oxeye_daisy pale_hanging_moss peony pink_petals pitcher_crop pitcher_plant poppy potatoes powered_comparator unpowered_comparator powered_repeater"
    + " unpowered_repeater red_shrub redstone_wire reeds resin_clump rose_bush sculk_vein short_dry_grass tall_dry_grass short_grass tall_grass spore_blossom sunflower torchflower torchflower_crop"
    + " trip_wire tripwire_hook vine wheat wildflowers cave_vines cave_vines_body_with_berries cave_vines_head_with_berries twisting_vines weeping_vines structure_void moss_carpet pale_moss_carpet"
    + " shelf_mushroom torch soul_torch copper_torch redstone_torch unlit_redstone_torch underwater_torch rail golden_rail detector_rail activator_rail standing_banner wall_banner waterlily"],
  [BAD, "lava flowing_lava fire soul_fire cactus sweet_berry_bush campfire soul_campfire magma wither_rose powder_snow web pointed_dripstone sulfur_spike portal end_portal"],
  [WATER, "water flowing_water bubble_column seagrass kelp"],
  [WALL, "iron_door flower_pot lantern soul_lantern copper_lantern end_rod brewing_stand cauldron hopper composter bell lectern grindstone stonecutter_block enchanting_table conduit decorated_pot sniffer_egg"
    + " turtle_egg sea_pickle cake dragon_egg chest trapped_chest ender_chest bamboo chorus_plant chorus_flower cocoa scaffolding azalea flowering_azalea big_dripleaf small_dripleaf_block heavy_core"
    + " dried_ghast candle piston_arm_collision sticky_piston_arm_collision border_block barrier"],
  [LOW, "bed straw_bed daylight_detector daylight_detector_inverted"], [CLIMB, "ladder"], [LAYER, "snow_layer"], [FIELD, "farmland"], [ROAD, "grass_path"], [DOOR, "wooden_door"], [GATE, "fence_gate"],
  [FLAP, "trapdoor"],
  // (Oben eben, aber kein Boden: Darauf stellt sich niemand, der auch daneben stehen kann, und kein Weg führt darüber, wenn es einen anderen gibt.)
  [PERCH, "barrel crafting_table furnace lit_furnace smoker lit_smoker blast_furnace lit_blast_furnace bookshelf chiseled_bookshelf loom cartography_table fletching_table smithing_table jukebox"
    + " noteblock beehive bee_nest hay_block melon_block pumpkin carved_pumpkin lit_pumpkin dispenser dropper"],
]) for (const name of list(names)) KINDS.set(`minecraft:${name}`, kind);
for (const [name, kind] of Object.entries(GROUND)) KINDS.set(`kingdomsatwar:${name}`, kind);
KINDS.set(LOCKED, PERCH);

const ENDS = [
  [/iron_trapdoor$/, WALL], [/trapdoor$/, FLAP], [/_door$/, DOOR], [/_fence_gate$/, GATE], [/_hanging_sign$/, WALL],
  [/(_sapling|_propagule|_carpet|_button|_pressure_plate|_sign|_torch|_tulip|_coral|_fan|_coral_fan)$/, FREE], [/^minecraft:light_block/, FREE],
  [/(_leaves|_leaves_flowered|_fence|_wall|_pane|_bars|_chain|_lantern|_candle|_candle_cake|_head|_skull|anvil|_bud|_cluster|lightning_rod|_golem_statue|_chest)$/, WALL],
  [/double_slab$|double_cut_copper_slab$/, FULL], [/_slab$/, SLAB],
];

function kindOf(id) {
  let kind = KINDS.get(id);
  if (kind === undefined) {
    kind = ENDS.find(([end]) => end.test(id))?.[1] ?? FULL;
    KINDS.set(id, kind);
  }
  return kind;
}

// Was wir von der Welt schon wissen, gilt ein paar Sekunden: Ein Weg fragt dieselben Blöcke immer wieder.
const FRESH = 100, MOST = 40000;
const memos = new Map();
const memo = dimension => {
  let found = memos.get(dimension.id);
  if (!found) memos.set(dimension.id, (found = { cells: new Map(), born: system.currentTick }));
  if (system.currentTick - found.born > FRESH || found.cells.size > MOST) {
    found.cells.clear();
    found.born = system.currentTick;
  }
  return found.cells;
};
const code = (x, y, z) => ((x + 2097152) * 4194304 + (z + 2097152)) * 512 + (y + 128);

/** Die Art eines Blocks; −1: nicht geladen. */
function look(dimension, x, y, z) {
  let block;
  try {
    block = dimension.getBlock({ x, y, z });
  } catch {
    return -1;                                                            // über oder unter der Welt
  }
  if (!block) return -1;
  const id = block.typeId, kind = kindOf(id);
  if (kind === SLAB) {
    const p = block.permutation;
    return p.getState("minecraft:vertical_half") === "top" || p.getState("kaw:double") === true ? FULL : LOW;
  }
  if (kind === LAYER) {
    const height = block.permutation.getState("height") ?? 0;
    // (auch auf einer dünnen Lage Schnee steht er höher: Unter einem Ast zwei Blöcke darüber passt sein Kopf nicht mehr hindurch)
    return height >= 6 ? FULL : height >= 3 ? LOW : SNOW;
  }
  if (kind === FLAP) {
    const p = block.permutation;
    return p.getState("open_bit") ? WALL : p.getState("upside_down_bit") ? FULL : THIN;
  }
  if (kind === FREE && id !== "minecraft:air" && block.isWaterlogged) return WATER;
  return kind;
}

class Ground {
  constructor(dimension) {
    this.dimension = dimension;
    this.cells = memo(dimension);
    this.field = 5;                                                       // so viel kostet ein Schritt über ein Feld
  }

  kind(x, y, z) {
    const key = code(x, y, z);
    let kind = this.cells.get(key);
    if (kind === undefined) this.cells.set(key, (kind = look(this.dimension, x, y, z)));
    return kind;
  }

  /** Kommt man mit Kopf oder Beinen hindurch? */
  open(x, y, z) {
    const kind = this.kind(x, y, z);
    return kind === FREE || kind === DOOR || kind === GATE || kind === CLIMB || kind === WATER || kind === THIN || kind === SNOW;
  }

  /** Was es kostet, hier zu stehen (Füße in dieser Zelle); 0: Hier kann man nicht stehen. */
  cost(x, y, z) {
    const here = this.kind(x, y, z);
    if (!this.open(x, y + 1, z)) return 0;
    if (here === LOW) return this.open(x, y + 2, z) ? 4 : 0;
    if (here === WATER) return this.kind(x, y + 1, z) === WATER ? 9 : 5;
    if (here === CLIMB) return 2;
    if (here === THIN) return 1.2;
    if (!clear(here) && here !== DOOR && here !== GATE) return 0;
    // (auf Schnee unter einem niedrigen Dach oder Ast stieße er sich den Kopf: lieber außen herum, sonst muss er erst fegen)
    const below = this.kind(x, y - 1, z), more = !clear(here) ? 2 : here === SNOW && !this.open(x, y + 2, z) ? 5 : 0;
    if (below === ROAD) return 0.8 + more;
    if (below === FULL) return 1 + more;
    if (below === PERCH) return 6;
    if (below === FIELD) return this.field;
    return 0;
  }

  /** Wie hoch die Füße in dieser Zelle über ihrem Boden stehen. */
  lift(x, y, z) {
    return this.kind(x, y, z) === LOW ? 0.5 : 0;
  }
}

/** Hier hat jemand gebaut: Die Wegsuche schaut neu hin. */
export function changed(dimension, at) {
  memos.get(dimension.id)?.cells.delete(code(Math.floor(at.x), Math.floor(at.y), Math.floor(at.z)));
}

/** Nur für Proben: Alles wird neu angesehen (sie bauen im selben Augenblick um, in dem die vorige noch gesucht hat). */
export const forgetGround = () => memos.clear();

/** Kommt man hier mit Kopf oder Beinen hindurch? */
export const passable = (dimension, at) => new Ground(dimension).open(Math.floor(at.x), Math.floor(at.y), Math.floor(at.z));
/** Kann man hier stehen? */
export const standable = (dimension, at) => new Ground(dimension).cost(Math.floor(at.x), Math.floor(at.y), Math.floor(at.z)) > 0;

/** Ein Platz zum Stehen, `from` bis `to` Blöcke neben `at` (der nächste zuerst); `ok(x, y, z)` darf weitere Bedingungen stellen. */
export function standNear(dimension, at, { from = 0, to = 3, up = 1, down = 2, ok } = {}) {
  const ground = new Ground(dimension), cx = Math.floor(at.x), cy = Math.floor(at.y), cz = Math.floor(at.z);
  for (let r = from; r <= to; r++) {
    for (let dx = -r; dx <= r; dx++) {
      for (let dz = -r; dz <= r; dz++) {
        if (Math.max(Math.abs(dx), Math.abs(dz)) !== r) continue;
        for (let step = 0; step <= up + down; step++) {
          const dy = step === 0 ? 0 : step <= 2 * Math.min(up, down) ? (step % 2 ? 1 : -1) * Math.ceil(step / 2) : (up > down ? 1 : -1) * (step - Math.min(up, down));
          const x = cx + dx, y = cy + dy, z = cz + dz, cost = ground.cost(x, y, z);
          if (cost > 0 && cost < 4 && (!ok || ok(x, y, z))) return { x: x + 0.5, y: y + ground.lift(x, y, z), z: z + 0.5 };
        }
      }
    }
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------- Der Weg
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]], CORNERS = [[1, 1], [1, -1], [-1, 1], [-1, -1]];
const LIMIT = 2600, BREATH = 20;

/** Ein Haufen, dessen kleinster Wert oben liegt. */
class Heap {
  constructor() {
    this.items = [];
    this.values = [];
  }

  push(item, value) {
    const { items, values } = this;
    let i = items.length;
    items.push(item);
    values.push(value);
    while (i > 0) {
      const up = (i - 1) >> 1;
      if (values[up] <= value) break;
      items[i] = items[up];
      values[i] = values[up];
      i = up;
    }
    items[i] = item;
    values[i] = value;
  }

  pop() {
    const { items, values } = this, top = items[0], item = items.pop(), value = values.pop();
    const n = items.length;
    if (n) {
      let i = 0;
      for (;;) {
        let next = 2 * i + 1;
        if (next >= n) break;
        if (next + 1 < n && values[next + 1] < values[next]) next++;
        if (values[next] >= value) break;
        items[i] = items[next];
        values[i] = values[next];
        i = next;
      }
      items[i] = item;
      values[i] = value;
    }
    return top;
  }
}

/**
 * Er steht auf einer Kante, in einer Hecke oder an den Zaun gedrückt: Der Weg beginnt am nächsten freien Platz – gemessen an seinen Füßen, nicht am
 * Block, sonst begänne er jenseits des Zauns, und er liefe ewig dagegen.
 */
function footing(ground, from) {
  const cx = Math.floor(from.x), cy = Math.floor(from.y + 0.05), cz = Math.floor(from.z);
  let best, least = Infinity;
  for (let x = cx - 2; x <= cx + 2; x++) {
    for (let z = cz - 2; z <= cz + 2; z++) {
      for (let y = cy + 1; y >= cy - 3; y--) {
        const cost = ground.cost(x, y, z);
        if (!(cost > 0)) continue;
        // (lieber auf festen Boden – aber wer im Feld am Zaun steht, beginnt im Feld und nicht dahinter)
        const far = Math.hypot(x + 0.5 - from.x, z + 0.5 - from.z) + Math.abs(y + ground.lift(x, y, z) - from.y) * 0.7 + (cost >= 4 ? 0.5 : 0);
        if (far < least) [best, least] = [[x, y, z], far];
      }
    }
  }
  return best;
}

const WONDER = 160, SEALED = 120, NEARER = 400;
/**
 * Ist das Ziel ringsum zu (hinter einer Theke, in einer Wand)? Vom Ziel aus gesehen ist das nach ein paar Dutzend Blicken klar, während die Suche vom Gehenden aus
 * erst das halbe Dorf ablaufen müsste. Großzügig gerechnet: Auch wo man in Wahrheit nicht weiterkäme, gilt es als offen – `true` heißt also sicher zu.
 */
function* sealed(ground, [sx, sy, sz], { tx, ty, tz, gx, gz, close, up }) {
  if (!(ground.cost(sx, sy, sz) > 0)) return false;                       // (er steht selbst irgendwo, wo man nicht stehen kann: Das lässt sich so nicht sagen)
  const seen = new Set(), next = [], look = (x, y, z) => {
    const key = code(x, y, z);
    if (seen.has(key) || !(ground.cost(x, y, z) > 0)) return false;
    seen.add(key);
    next.push([x, y, z]);
    return x === sx && y === sy && z === sz;
  };
  const r = Math.ceil(Math.sqrt(close));
  for (let x = gx - r; x <= gx + r; x++) {
    for (let z = gz - r; z <= gz + r; z++) {
      if (!((x - tx) ** 2 + (z - tz) ** 2 <= close || x === gx && z === gz)) continue;
      for (let y = Math.floor(ty - up) - 1; y <= Math.ceil(ty + up); y++) if (Math.abs(y + ground.lift(x, y, z) - ty) <= up && look(x, y, z)) return false;
    }
  }
  for (let n = 1; next.length; n++) {
    if (seen.size > SEALED) return false;
    if (n % 4 === 0) yield;
    const [x, y, z] = next.pop();
    // von wo käme man hierher? einen hinauf, eben, bis zu drei hinunter; Leitern hinauf und hinab
    if (look(x, y - 1, z) || look(x, y + 1, z)) return false;
    for (const [dx, dz] of SIDES) for (let dy = -1; dy <= 3; dy++) if (look(x + dx, y + dy, z + dz)) return false;
  }
  return true;
}

/**
 * Sucht einen Weg; ein Generator, der nach je zwanzig Schritten Luft holt (etwa eine halbe Millisekunde). Ergebnis: { points, reached } – `points` sind Stehplätze
 * ({ x, y, z, climb, gate }), der letzte liegt am Ziel oder (reached: false) so nah daran, wie es geht.
 */
export function* search(dimension, from, to, { reach = 1, up = 1.6, limit = LIMIT, fields = false, strict = false } = {}) {
  const ground = new Ground(dimension);
  if (fields) ground.field = 1.5;
  let sx = Math.floor(from.x), sy = Math.floor(from.y + 0.05), sz = Math.floor(from.z);
  if (!ground.cost(sx, sy, sz)) [sx, sy, sz] = footing(ground, from) ?? [sx, sy, sz];
  const tx = to.x - 0.5, ty = to.y, tz = to.z - 0.5, close = Math.max(0, reach - 0.35) ** 2, gx = Math.floor(to.x), gz = Math.floor(to.z);
  const guess = (x, y, z) => {
    const dx = Math.abs(x - tx), dz = Math.abs(z - tz);
    return (Math.max(dx, dz) + 0.414 * Math.min(dx, dz) + Math.abs(y - ty) * 0.8) * 1.15;
  };
  const known = new Map(), heap = new Heap();
  const visit = (x, y, z, cost, parent) => {
    const key = code(x, y, z), old = known.get(key);
    if (old !== undefined && (old.done || old.cost <= cost)) return;
    const node = { x, y, z, cost, parent, done: false };
    known.set(key, node);
    heap.push(node, cost + guess(x, y, z));
  };
  visit(sx, sy, sz, 0, null);
  let best = null, nearest = Infinity, reached = false, steps = 0, nearer = 0, closed = false;
  while (heap.items.length) {
    const node = heap.pop();
    if (node.done) continue;
    node.done = true;
    const { x, y, z, cost } = node;
    const away = (x - tx) ** 2 + (z - tz) ** 2, lift = ground.lift(x, y, z);
    const left = away + (y + lift - ty) ** 2 * 1.5;
    if (left < nearest) {
      nearest = left;
      best = node;
      nearer = steps;
    }
    if ((away <= close || x === gx && z === gz) && Math.abs(y + lift - ty) <= up) {
      best = node;
      reached = true;
      break;
    }
    if (++steps > limit || closed && steps - nearer > NEARER) break;
    // Dauert es länger, lohnt der Blick vom Ziel her. Ist dort alles zu, geht der eine gar nicht erst los (`strict`), der andere, solange er ihm noch näher kommt
    if (steps === WONDER && (closed = yield* sealed(ground, [sx, sy, sz], { tx, ty, tz, gx, gz, close, up })) && strict) return { points: [], reached: false, steps };
    if (steps % BREATH === 0) yield;
    const here = ground.kind(x, y, z), high = y + lift;
    const roof = ground.open(x, y + 2, z);
    // eine Leiter hinauf und hinunter
    if (here === CLIMB && ground.open(x, y + 1, z) && ground.open(x, y + 2, z) && ground.kind(x, y + 1, z) === CLIMB) visit(x, y + 1, z, cost + 1.5, node);
    if (ground.kind(x, y - 1, z) === CLIMB) visit(x, y - 1, z, cost + 1.5, node);
    let sides = 0;
    for (let i = 0; i < 4; i++) {
      const nx = x + SIDES[i][0], nz = z + SIDES[i][1];
      const flat = ground.cost(nx, y, nz);
      if (flat > 0) {
        if (ground.lift(nx, y, nz) - lift <= 0.6) visit(nx, y, nz, cost + flat, node);
        if (flat < 2.9 && clear(ground.kind(nx, y, nz))) sides |= 1 << i;
        continue;
      }
      if (roof) {
        const above = ground.cost(nx, y + 1, nz);
        if (above > 0 && y + 1 + ground.lift(nx, y + 1, nz) - high <= 1.07) {
          visit(nx, y + 1, nz, cost + above + 0.6, node);
          continue;
        }
      }
      // hinunter: höchstens drei Blöcke, auf ein Feld nie
      if (!ground.open(nx, y, nz) || !ground.open(nx, y + 1, nz)) continue;
      for (let drop = 1; drop <= 3; drop++) {
        const low = ground.cost(nx, y - drop, nz);
        if (low > 0) {
          if (ground.kind(nx, y - drop - 1, nz) !== FIELD) visit(nx, y - drop, nz, cost + low + (drop === 1 ? 0.4 : drop * 1.5), node);
          break;
        }
        if (!ground.open(nx, y - drop, nz)) break;
      }
    }
    for (const [dx, dz] of CORNERS) {
      if (!(sides & (dx > 0 ? 1 : 2)) || !(sides & (dz > 0 ? 4 : 8)) || here !== FREE) continue;
      const flat = ground.cost(x + dx, y, z + dz);
      if (flat > 0 && clear(ground.kind(x + dx, y, z + dz))) visit(x + dx, y, z + dz, cost + flat * 1.414, node);
    }
  }
  const points = trace(ground, best);
  if (reached && best.x === gx && best.z === gz) {                         // die letzten Zentimeter genau
    const end = points[points.length - 1];
    if (!end.gate && !end.climb) [end.x, end.z] = [gx + Math.max(0.3, Math.min(0.7, to.x - gx)), gz + Math.max(0.3, Math.min(0.7, to.z - gz))];
  }
  return { points: shorten(ground, points), reached, steps };
}
/** Der Weg bis zu diesem Platz, vom Anfang an. */
function trace(ground, end) {
  const points = [];
  for (let node = end; node; node = node.parent) {
    const kind = ground.kind(node.x, node.y, node.z);
    points.unshift({ x: node.x + 0.5, y: node.y + ground.lift(node.x, node.y, node.z), z: node.z + 0.5, climb: kind === CLIMB, gate: kind === DOOR || kind === GATE,
      plain: clear(kind) && ground.kind(node.x, node.y - 1, node.z) !== FIELD, snow: kind === SNOW, low: !ground.open(node.x, node.y + 2, node.z) });
  }
  // Unter ein niedriges Dach oder darunter hervor, und es liegt Schnee: Dort wird gefegt
  for (let i = 1; i < points.length; i++) points[i].sweep = (points[i].snow || points[i - 1].snow) && (points[i].low || points[i - 1].low);
  return points;
}

// ------------------------------------------------------------------------------------------- Fort von hier – und wohin man von hier aus überall käme
/** `visit(x, y, z, cost)` für jeden Platz, auf den man von hier mit einem Schritt kommt: eben, einen Block hinauf, höchstens `drop` hinunter. */
function around(ground, { x, y, z }, drop, visit) {
  const lift = ground.lift(x, y, z), roof = ground.open(x, y + 2, z);
  for (const [dx, dz] of SIDES) {
    const nx = x + dx, nz = z + dz, flat = ground.cost(nx, y, nz);
    if (flat > 0) {
      if (ground.lift(nx, y, nz) - lift <= 0.6) visit(nx, y, nz, flat);
      continue;
    }
    const above = roof ? ground.cost(nx, y + 1, nz) : 0;
    if (above > 0 && 1 + ground.lift(nx, y + 1, nz) - lift <= 1.07) {
      visit(nx, y + 1, nz, above + 0.6);
      continue;
    }
    if (!ground.open(nx, y, nz) || !ground.open(nx, y + 1, nz)) continue;
    for (let down = 1; down <= drop; down++) {
      const low = ground.cost(nx, y - down, nz);
      if (low > 0 && ground.kind(nx, y - down - 1, nz) !== FIELD) visit(nx, y - down, nz, low + down);
      if (low > 0 || !ground.open(nx, y - down, nz)) break;
    }
  }
}
const cellOf = (ground, from) => {
  const cell = [Math.floor(from.x), Math.floor(from.y + 0.05), Math.floor(from.z)];
  return ground.cost(...cell) ? cell : footing(ground, from) ?? cell;
};

/**
 * Der Weg fort von `danger`. Statt eines Ziels sucht er den Platz, an dem er am weitesten von ihr weg wäre, ohne dass der Weg dicht an ihr vorbeiführt; nur in der Sackgasse bleibt
 * der. Auch im schmalen Gang findet er so immer einen. Ein Generator wie `search`; Ergebnis: Stehplätze für `walkAlong` (leer: Er kann keinen Schritt tun).
 */
export function* escape(dimension, from, danger, { far = 15, limit = 200 } = {}) {
  const ground = new Ground(dimension), away = (x, y, z) => Math.hypot(x + 0.5 - danger.x, y - danger.y, z + 0.5 - danger.z);
  const [x, y, z] = cellOf(ground, from), start = away(x, y, z), known = new Set([code(x, y, z)]), heap = new Heap();
  heap.push({ x, y, z, cost: 0, long: 0, near: Infinity, parent: null }, 0);
  let best, top = -Infinity, steps = 0;
  while (heap.items.length) {
    const node = heap.pop();
    if (node.worth > top) [best, top] = [node, node.worth];
    if (node.gain >= far || ++steps > limit) break;
    if (steps % BREATH === 0) yield;
    around(ground, node, 3, (nx, ny, nz, step) => {
      const key = code(nx, ny, nz);
      if (known.has(key)) return;
      known.add(key);
      const gone = away(nx, ny, nz), near = Math.min(node.near, gone), long = node.long + 1, cost = node.cost + step, value = gone + Math.min(near, 8);
      // (nur ein, zwei Schritte weit lohnt es nicht: In die Enge getrieben, träte er sonst auf der Stelle, statt hin und her zu rennen)
      heap.push({ x: nx, y: ny, z: nz, cost, long, near, parent: node, gain: gone - start, worth: value - Math.max(0, 4 - long) * 3 }, cost * 0.3 - value);
    });
  }
  return best ? shorten(ground, trace(ground, best)) : [];
}

/** Alle Plätze, auf die man von hier aus zu Fuß kommt und von denen man auch wieder zurückkäme, die nächsten zuerst: [{ x, y, z, long }] (höchstens `far` Schritte weit). Ein Generator wie `search`. */
export function* reachable(dimension, from, { far = 24, limit = 900 } = {}) {
  const ground = new Ground(dimension), [x, y, z] = cellOf(ground, from), known = new Set([code(x, y, z)]), found = [{ x, y, z, long: 0 }];
  for (let i = 0; i < found.length && i < limit; i++) {
    const node = found[i];
    if (i % BREATH === BREATH - 1) yield;
    if (node.long >= far) break;
    around(ground, node, 1, (nx, ny, nz) => {
      const key = code(nx, ny, nz);
      if (known.has(key)) return;
      known.add(key);
      found.push({ x: nx, y: ny, z: nz, long: node.long + 1 });
    });
  }
  return found;
}

/** Zieht den Weg gerade: Wo man quer über freien, ebenen Boden gehen kann, fallen die Ecken dazwischen weg. */
function shorten(ground, points) {
  const out = [];
  let i = 0;
  while (i < points.length) {
    out.push(points[i]);
    let next = i + 1;
    if (points[i].plain) {
      for (let j = i + 2; j < points.length && j <= i + 14; j++) {
        if (!points[j].plain || points[j].y !== points[i].y) break;
        if (straight(ground, points[i], points[j])) next = j;
      }
    }
    i = next;
  }
  return out;
}

function straight(ground, a, b) {
  const length = Math.hypot(b.x - a.x, b.z - a.z), n = Math.ceil(length / 0.4), y = Math.floor(a.y);
  const sx = (b.z - a.z) / length * 0.34, sz = -(b.x - a.x) / length * 0.34;
  for (let k = 0; k <= n; k++) {
    const x = a.x + (b.x - a.x) * k / n, z = a.z + (b.z - a.z) * k / n;
    for (const side of [-1, 1]) {
      const px = Math.floor(x + sx * side), pz = Math.floor(z + sz * side);
      if (ground.kind(px, y, pz) !== FREE) return false;
      const cost = ground.cost(px, y, pz);
      if (!(cost > 0) || cost > 1.1) return false;
    }
  }
  return true;
}

// Alle Suchen laufen nebeneinander in einer einzigen Arbeit, die je Tick nur ein paar Millisekunden bekommt (`job`). Dran ist immer, wer bisher am wenigsten gesucht
// hat: Kurze Wege stehen dann sofort fest, statt hinter einem zu warten, der kein Ziel findet. Wer steht, kommt vor dem, der seinen alten Weg noch weitergehen kann,
// und wer schon lange wartet, vor allen.
const TOGETHER = 12, BEHIND = 6, PATIENT = 8;
/** { walk, token, keep, since (Tick), spent: so oft war er dran, steps: seine Suche, wenn sie läuft } */
const asked = [];
let busy = false;
/** Wer ist dran? Mehr als TOGETHER zugleich wären zu viel Speicher: Dann kommt erst ein anderer zum Ende. */
function upNext() {
  const now = system.currentTick, full = asked.reduce((n, one) => n + (one.steps ? 1 : 0), 0) >= TOGETHER;
  let best = -1, low = Infinity;
  for (let i = 0; i < asked.length; i++) {
    const { spent, keep, since, steps } = asked[i], rank = spent + (keep ? BEHIND : 0) - (now - since) / PATIENT;
    if (rank < low && (steps || !full)) [best, low] = [i, rank];
  }
  return best;
}
function* work() {
  try {
    while (asked.length) {
      const i = upNext(), one = asked[i], { walk, token } = one;
      let found;
      if (walks.get(walk.id) === walk && walk.token === token && walk.entity.isValid) {
        try {
          one.steps ??= search(walk.entity.dimension, walk.entity.location, walk.to, walk);
          const { done, value } = one.steps.next();
          one.spent++;
          if (!done) {
            yield;
            continue;
          }
          found = value;
        } catch (error) {
          report("Wegsuche", error);
          found = { points: [], reached: false };
        }
      }
      asked.splice(i, 1);
      if (found) {
        const waited = system.currentTick - one.since;
        tally.waited += waited;
        take(walk, found);
        trouble.found?.(walk, { waited, steps: found.steps ?? 0, reached: found.reached, keep: one.keep });
      }
      yield;
    }
  } finally {
    busy = false;                                                         // auch nach einem Fehler: Sonst fände von da an niemand mehr einen Weg. Der Nächste, der fragt, fängt wieder an
  }
}

/** Wer die Suchen antreibt (Proben messen damit andere Arten). */
export const engine = { run: generator => job(generator, "Wegsuche") };
/** Sucht den Weg neu. `keep`: Er geht den alten weiter, bis der neue gefunden ist. */
function ask(walk, keep = false) {
  walk.token = ++tokens;
  walk.pending = true;
  if (!keep) walk.points = undefined;
  asked.push({ walk, token: walk.token, keep, since: system.currentTick, spent: 0 });
  if (!busy) {
    busy = true;
    engine.run(work());
  }
}

// ------------------------------------------------------------------------------------------- Gehen
/** Kennung -> { entity, id, to, reach, speed, jump, points, index, last, … } */
const walks = new Map();
let tokens = 0;
/** Wer an sein Ziel gesetzt werden musste, wie oft überhaupt gegangen wurde und wie viele Ticks alle zusammen auf ihren Weg gewartet haben (für Proben). */
export const tally = { walks: 0, arrived: 0, hops: 0, jumps: 0, lost: 0, searches: 0, waited: 0 };

const near = (p, to, reach, up = 1.6) => (p.x - to.x) ** 2 + (p.z - to.z) ** 2 <= reach * reach && Math.abs(p.y - to.y) <= up;

export function walkTo(entity, to, { speed = WALK, reach = 1, up = 1.6, jump = true, wait = 160, limit = LIMIT, strict = false, fields = false } = {}) {
  let walk = walks.get(entity.id);
  if (near(entity.location, to, reach, up)) {
    if (walk) finish(walk);
    return "there";
  }
  if (walk?.settled && near(walk.to, to, 0.5) && near(entity.location, to, 4.5, 4)) {
    walk.asked = system.currentTick;
    return "there";
  }
  if (!walk || walk.settled) {
    walk = { entity, id: entity.id, to: { x: to.x, y: to.y, z: to.z }, reach, up, speed, jump, wait, limit, strict, fields, index: 0, since: system.currentTick, stuck: 0, tries: 0, next: system.currentTick + REPLAN, turns: 0 };
    walks.set(entity.id, walk);
    tally.walks++;
    ask(walk);
  } else {
    const shift = (walk.to.x - to.x) ** 2 + (walk.to.y - to.y) ** 2 + (walk.to.z - to.z) ** 2;
    if (shift > 0.3 || walk.reach !== reach) aimAnew(walk, to, reach, up, shift);
  }
  walk.speed = speed;
  walk.jump = jump;
  walk.strict = strict;
  walk.asked = system.currentTick;
  return walk.lost ? "lost" : "going";
}

/** Geht einen Weg, der schon feststeht (`escape`), ohne dabei stehen zu bleiben. Gibt sein Ziel zurück; danach wie immer `walkTo` dorthin (`jump: false`). */
export function walkAlong(entity, points, { speed = WALK, reach = 1, up = 1.6 } = {}) {
  const { x, y, z } = points[points.length - 1], old = walks.get(entity.id), now = system.currentTick;
  const walk = { entity, id: entity.id, to: { x, y, z }, reach, up, speed, jump: false, wait: 160, limit: LIMIT, strict: false, fields: false, index: 0, since: now, stuck: 0, tries: 0, next: now + REPLAN, turns: 0,
    asked: now, token: ++tokens, last: old?.last, yaw: old?.yaw, watched: old?.watched };
  walks.set(entity.id, walk);
  tally.walks++;
  take(walk, { points, reached: true });
  return walk.to;
}

/** So oft (Ticks) wird höchstens neu gesucht, wenn sich das Ziel bewegt. */
const REPLAN = 10;
/** Das Ziel ist ein anderes (oder läuft davon): Er geht weiter und biegt ab, sobald der neue Weg gefunden ist – sonst käme niemand voran, der jemanden verfolgt. */
function aimAnew(walk, to, reach, up, shift) {
  walk.to = { x: to.x, y: to.y, z: to.z };
  walk.reach = reach;
  walk.up = up;
  walk.lost = undefined;
  walk.tries = 0;
  walk.gap = undefined;
  walk.again = true;
  if (shift < 9) return;
  walk.since = system.currentTick;
  // Springt das Ziel dauernd hin und her, lenken ihn zwei zugleich – das soll man merken
  if (system.currentTick - (walk.counted ?? 0) > 200) walk.counted = system.currentTick, walk.turns = 0;
  if (++walk.turns === 25) report("Gehen", new Error(`${walk.entity.typeId} bekommt ständig andere Ziele: Lenken ihn zwei zugleich? (lead in core/mind.js)`));
}

function finish(walk) {
  walks.delete(walk.id);
  tally.arrived++;
}

export const stopWalk = entity => void walks.delete(entity.id);
export const walking = entity => walks.has(entity.id) && !walks.get(entity.id).settled;
/** Für Proben: wohin er gerade geht und wie weit er damit ist; `trouble.tell(walk, was)` erfährt, wenn jemand versetzt werden musste, `trouble.found(walk, { waited,
 *  steps, reached, keep })` von jeder Suche, die zu Ende ist: wie viele Ticks er auf sie wartete, wie viele Schritte sie brauchte. */
export const course = entity => walks.get(entity.id);
export const trouble = { tell: undefined, found: undefined };

function take(walk, { points, reached }) {
  tally.searches++;
  walk.pending = false;
  walk.points = points;
  walk.index = points.length > 1 ? 1 : 0;
  // während der Suche ist er weitergegangen: nicht zum Ausgangspunkt zurück
  const p = walk.entity.location, away = q => (q.x - p.x) ** 2 + (q.z - p.z) ** 2 + (q.y - p.y) ** 2;
  for (let i = walk.index + 1; i < Math.min(points.length, 4); i++) if (away(points[i]) < 1.2 && away(points[i]) < away(points[walk.index])) walk.index = i;
  walk.reached = reached;
  walk.near = Infinity;
  if (walk.strict && !reached) {                                          // es gibt keinen Weg: gar nicht erst losgehen
    walk.points = [];
    walk.index = 0;
    walk.lost ??= system.currentTick;
  }
}

const eyes = [];
let looked = -100;
/** Könnte ein Spieler diese Stelle sehen? (In der Nähe – oder weiter weg in seiner Blickrichtung.) */
export function seen(dimension, at, distance = 40) {
  if (system.currentTick - looked > 10) {
    looked = system.currentTick;
    eyes.length = 0;
    for (const player of everyone()) if (player.isValid) eyes.push({ dimension: player.dimension.id, at: player.location });
  }
  return eyes.some(eye => eye.dimension === dimension.id && (eye.at.x - at.x) ** 2 + (eye.at.y - at.y) ** 2 + (eye.at.z - at.z) ** 2 < distance * distance);
}

/** Setzt ihn hin (nur, wenn dort Platz ist). */
function put(walk, at) {
  try {
    walk.entity.clearVelocity();
    walk.entity.teleport(at, { dimension: walk.entity.dimension, keepVelocity: false });
  } catch {
    return false;                                                         // nicht geladen
  }
  walk.last = undefined;
  walk.stuck = walk.held = 0;
  walk.near = Infinity;
  return true;
}

/** Ganz ans Ziel: Es gab keinen Weg, oder es hat zu lange gedauert. */
function leap(walk) {
  const spot = standNear(walk.entity.dimension, walk.to, { to: 3 });
  walk.from = { ...walk.entity.location };
  if (!spot || !put(walk, spot)) return false;
  tally.jumps++;
  trouble.tell?.(walk, "ans Ziel gesetzt");
  walk.settled = true;                                                    // näher geht es nicht: Damit gilt er als da
  return true;
}

function step(walk, now) {
  const { entity } = walk;
  if (now - walk.asked > 100) return void walks.delete(walk.id);          // niemand fragt mehr danach
  if (walk.settled) return;
  // (läuft noch eine Suche, wartet er ihr Ergebnis ab: Sonst käme bei einem Ziel, das sich dauernd bewegt, nie eine zu Ende)
  if (walk.again && now >= walk.next && !walk.pending) {
    walk.again = false;
    walk.next = now + REPLAN;
    ask(walk, true);
  }
  if (!walk.points) return;
  const p = entity.location;
  if (near(p, walk.to, walk.reach, walk.up)) return finish(walk);
  const { points } = walk;
  // am Ende des Wegs: entweder da (dann meldet es walkTo) oder so nah, wie es ging
  if (walk.index >= points.length) {
    if (walk.pending || walk.again) return;                               // der neue Weg kommt gleich
    if (walk.reached && walk.tries < 3) {
      walk.tries++;
      return ask(walk);
    }
    // ein weiter Weg wird stückweise gesucht: weiter, solange er dem Ziel dabei näher kommt
    const gap = Math.hypot(walk.to.x - p.x, walk.to.y - p.y, walk.to.z - p.z);
    if (!walk.reached && !walk.strict && !(gap > walk.gap - 6)) {
      walk.gap = gap;
      return ask(walk);
    }
    if (!walk.lost) {
      walk.lost = now;
      tally.lost++;
    }
    const waited = now - walk.lost;
    if (walk.jump && (waited > walk.wait || waited > 40 && !seen(entity.dimension, p) && !seen(entity.dimension, walk.to))) {
      if (leap(walk)) return;
      walk.lost = now;
    }
    if (waited > 0 && waited % 60 === 0) ask(walk);
    return;
  }
  // wo niemand zusieht, genügt es, ihn alle paar Ticks ein Stück weiterzusetzen
  if (now % 20 === 0 || walk.watched === undefined) walk.watched = seen(entity.dimension, p, 48);
  if (!walk.watched) return glide(walk, now);
  const next = points[walk.index], before = points[walk.index - 1];
  const dx = next.x - p.x, dz = next.z - p.z, dy = next.y - p.y, flat = Math.hypot(dx, dz);
  const climbing = next.climb || before?.climb;
  if (flat < (walk.index === points.length - 1 ? 0.25 : next.gate || climbing ? 0.22 : 0.4) && Math.abs(dy) < (climbing ? 0.35 : 1.1)) {
    walk.index++;
    walk.near = Infinity;
    walk.stuck = walk.held = 0;
    if (!climbing) return step(walk, now);
    return;
  }
  // Türen und Tore auf dem nächsten Stück – und die, in der er steht (sie schlug eben zu, oder der Baumeister hat sie um ihn herum eingesetzt)
  if (walk.index === 1 && points[0].gate && Math.hypot(points[0].x - p.x, points[0].z - p.z) < 0.8) openGate(entity.dimension, points[0], points[1]);
  for (let i = Math.max(1, walk.index); i < Math.min(points.length, walk.index + 2); i++) {
    if (points[i].gate && Math.hypot(points[i].x - p.x, points[i].z - p.z) < 2) openGate(entity.dimension, points[i], points[i - 1]);
  }
  // kommt er voran?
  const left = flat + Math.abs(dy);
  if (now < walk.waits) return back(walk, next, p);                       // er lässt jemanden vor
  if (left < walk.near - 0.15) {
    if (walk.near < Infinity) walk.held = 0;
    walk.near = left;
    walk.stuck = walk.held ?? 0;
  } else if (++walk.stuck % 12 === 0 && crowded(walk, next, flat)) {
    walk.waits = now + 16 + Math.floor(Math.random() * 10);
    return;
  } else if (walk.stuck === 40 || walk.stuck === 75) {
    walk.tries++;
    memos.get(entity.dimension.id)?.cells.clear();
    if (walk.tries < 6) {
      walk.held = walk.stuck;                                             // (ob er damit vorankommt, zeigt sich erst: Bis dahin zählt weiter, wie lange er schon dasteht)
      return ask(walk);                                                   // neuer Weg
    }
  } else if (walk.stuck > 95) {
    tally.hops++;
    trouble.tell?.(walk, `über eine Stelle gehoben, nächster Punkt ${next.x} ${next.y} ${next.z}`);
    return void put(walk, { x: next.x, y: next.y + 0.05, z: next.z });    // einen Schritt weiter
  }
  if (walk.stuck === 6 || next.sweep && flat < 1.5) {
    next.sweep = false;
    sweep(entity.dimension, p, next);
  }
  if (now - walk.since > 2400 && walk.jump && leap(walk)) return;
  // anschieben: Was er noch an Schwung hat, wird verrechnet (am Boden bleiben 54,6 % je Tick)
  const last = walk.last, vx = last ? (p.x - last.x) * 0.546 : 0, vz = last ? (p.z - last.z) * 0.546 : 0;
  walk.last = p;
  let speed = Math.min(walk.speed, Math.max(0.04, flat)), lift = 0;
  if (climbing) {
    const vy = entity.getVelocity().y;
    if (dy > -0.1 && flat > 0.6 && !next.climb) {                         // erst ganz hinauf (ein wenig über die Kante) …
      lift = 0.16 - vy;
      speed = 0;
    } else if (next.climb && flat < 0.6) {
      lift = Math.max(-0.16, Math.min(0.16, dy + (dy > 0 ? 0.1 : -0.1))) - vy + 0.02;
      speed = Math.min(0.08, flat);
    } else lift = 0.07 - vy;                                              // … dann hinüber, ohne abzurutschen
  }
  const [ax, az] = climbing || flat < 0.3 ? [dx, dz] : bearing(walk, before, next, p, now), long = Math.hypot(ax, az) || 1;
  const fx = flat > 1e-3 ? ax / long * speed : 0, fz = flat > 1e-3 ? az / long * speed : 0;
  entity.applyImpulse({ x: fx - vx, y: lift, z: fz - vz });
  if (flat > 0.3) turn(walk, Math.atan2(-ax, az) * 180 / Math.PI);
}

/** Unter ein niedriges Dach (den Stand eines Händlers) kommt nicht, wer auf einer Schneedecke steht oder auf sie hinaus will: Er stieße sich den Kopf. Dann fegt er den Schnee weg. */
function sweep(dimension, ...spots) {
  const ground = new Ground(dimension), cells = spots.map(q => ({ x: Math.floor(q.x), y: Math.floor(q.y + 0.05), z: Math.floor(q.z) }));
  if (cells.every(({ x, y, z }) => ground.open(x, y + 2, z))) return;
  for (const at of cells) {
    const block = dimension.getBlock(at);
    if (block?.typeId !== "minecraft:snow_layer") continue;
    block.setType("minecraft:air");
    changed(dimension, at);
    dimension.playSound("dig.snow", block.center(), { volume: 0.5 });
  }
}

/** So weit voraus (Blöcke) zielt er auf seiner Linie. */
const AHEAD = 1.2, DODGE = 11;
/**
 * Wohin er steuert: auf die Linie zwischen den beiden Punkten, nicht bloß auf den nächsten Punkt – nur auf ihr ist ringsum Platz; wer daneben geht, bleibt
 * an der nächsten Mauerecke hängen. Kommt er trotzdem nicht voran (jemand steht im Weg), weicht er ein paar Schritte zur Seite aus.
 */
function bearing(walk, before, next, p, now) {
  let x = next.x - p.x, z = next.z - p.z;
  if (before) {
    const lx = next.x - before.x, lz = next.z - before.z, length = Math.hypot(lx, lz);
    if (length > 0.1) {
      const t = Math.min(1, Math.max(0, ((p.x - before.x) * lx + (p.z - before.z) * lz) / (length * length)) + AHEAD / length);
      x = before.x + lx * t - p.x;
      z = before.z + lz * t - p.z;
    }
  }
  if (walk.stuck > 0 && walk.stuck % 30 === 15) {
    walk.side = -(walk.side ?? (walk.token % 2 ? 1 : -1));
    walk.dodge = now + DODGE;
  }
  if (!(walk.dodge > now)) return [x, z];
  const { dimension } = walk.entity, long = Math.hypot(x, z) || 1;
  for (const side of [walk.side, -walk.side]) {
    // fast quer zum Weg, ein wenig nach vorn – wenn dort Boden ist
    const sx = (x * 0.35 - z * side) / long, sz = (z * 0.35 + x * side) / long;
    if (standable(dimension, { x: p.x + sx * 0.8, y: p.y + 0.2, z: p.z + sz * 0.8 })) {
      walk.side = side;
      return [sx, sz];
    }
  }
  return [x, z];
}

/** Drängen sich zwei vor derselben Tür, kommt keiner hindurch: Wer weiter weg ist, lässt den anderen vor. */
function crowded(walk, next, flat) {
  const p = walk.entity.location;
  for (const other of walks.values()) {
    if (other === walk || other.settled || !other.points || other.index >= other.points.length || other.waits > system.currentTick || !other.entity.isValid || other.entity.dimension.id !== walk.entity.dimension.id) continue;
    const q = other.entity.location;
    if (Math.abs(q.x - p.x) > 1.2 || Math.abs(q.z - p.z) > 1.2 || Math.abs(q.y - p.y) > 1.5) continue;
    const goal = other.points[other.index];
    if (Math.hypot(goal.x - next.x, goal.z - next.z) > 1.3 && Math.hypot(q.x - next.x, q.z - next.z) > 0.9) continue;
    const his = Math.hypot(goal.x - q.x, goal.z - q.z);
    if (his < flat - 0.02 || Math.abs(his - flat) <= 0.02 && other.id < walk.id) return true;
  }
  return false;
}
/** Er tritt einen halben Schritt zurück und wartet. */
function back(walk, next, p) {
  const { entity } = walk, last = walk.last, vx = last ? (p.x - last.x) * 0.546 : 0, vz = last ? (p.z - last.z) * 0.546 : 0, away = Math.hypot(p.x - next.x, p.z - next.z) || 1;
  walk.last = p;
  const room = away < 1.5 ? 0.05 : 0, x = (p.x - next.x) / away * room, z = (p.z - next.z) / away * room;
  // (nur, wo hinter ihm Platz ist – nicht rückwärts über eine Kante)
  if (room && standable(entity.dimension, { x: p.x + x * 8, y: p.y + 0.2, z: p.z + z * 8 })) entity.applyImpulse({ x: x - vx, y: 0, z: z - vz });
  else entity.applyImpulse({ x: -vx, y: 0, z: -vz });
}

/** Dreht ihn nach und nach in seine Richtung. */
function turn(walk, yaw) {
  let by = yaw - (walk.yaw ?? walk.entity.getRotation().y);
  by = ((by + 540) % 360) - 180;
  if (Math.abs(by) < 4 && walk.yaw !== undefined) return;
  walk.yaw = (walk.yaw ?? walk.entity.getRotation().y) + Math.max(-30, Math.min(30, by));
  walk.entity.setRotation({ x: 0, y: walk.yaw });
}

function glide(walk, now) {
  if (now % 8) return;
  const { points, entity } = walk;
  let left = walk.speed * 8, at = entity.location;
  while (walk.index < points.length) {
    const next = points[walk.index], d = Math.hypot(next.x - at.x, next.y - at.y, next.z - at.z);
    if (d > left) {
      at = { x: at.x + (next.x - at.x) * left / d, y: Math.max(at.y, next.y), z: at.z + (next.z - at.z) * left / d };
      break;
    }
    left -= d;
    at = next;
    walk.index++;
  }
  put(walk, { x: at.x, y: at.y, z: at.z });
}

system.runInterval(() => {
  if (!walks.size) return;
  const now = system.currentTick;
  for (const walk of [...walks.values()]) {
    if (!walk.entity.isValid) {
      walks.delete(walk.id);
      continue;
    }
    try {
      step(walk, now);
    } catch (error) {
      report("Gehen", error);
      walks.delete(walk.id);
    }
  }
}, 1);
world.afterEvents.entityRemove.subscribe(event => walks.delete(event.removedEntityId));

// ------------------------------------------------------------------------------------------- Türen und Tore
/** Ort -> { dimension, at, was, since }: Was ein Fußgänger auf- oder zugemacht hat, stellt er hinter sich wieder so hin, wie es war. */
const opened = new Map();
const SIDE = { north: [0, -1], east: [1, 0], south: [0, 1], west: [-1, 0] };

/** Welche Zustände die Tür hat: { block, kind, state, open, side } – `side` zeigt von der Türplatte weg ins Freie (nur bei Türen). */
function leaf(dimension, at) {
  let block = dimension.getBlock(at);
  const kind = block ? kindOf(block.typeId) : -1;
  if (kind !== DOOR && kind !== GATE) return undefined;
  const p = block.permutation, own = p.getState("kaw:open") !== undefined, state = own ? "kaw:open" : "open_bit";
  const open = p.getState(state), side = SIDE[p.getState("minecraft:cardinal_direction")];
  if (open === undefined || !side) return undefined;
  if (kind === GATE) return { block, kind, state, open, side };
  // Minecraft merkt sich in der unteren Hälfte, wohin sie zeigt, und in der oberen, auf welcher Seite die Angel sitzt; unsere Türen zeigen eine Vierteldrehung anders
  let right = p.getState("kaw:hinge") === "right";
  if (!own) right = (p.getState("upper_block_bit") ? p : block.above(1)?.permutation)?.getState("door_hinge_bit") === true;
  const facing = own ? side : [side[1], -side[0]];
  return { block, kind, state, open, side: !open ? facing : right ? [facing[1], -facing[0]] : [-facing[1], facing[0]] };
}

function swing({ block, kind, state }, open) {
  for (const part of [block, block.above(1), block.below(1)]) {
    if (part?.typeId === block.typeId && part.permutation.getState(state) !== undefined) part.setPermutation(part.permutation.withState(state, open));
  }
  block.dimension.playSound(`${open ? "open" : "close"}.${kind === GATE ? "fence_gate" : "wooden_door"}`, block.center(), { volume: 0.7 });
}

/** Macht den Weg von `from` durch `point` frei: eine Tür auf (oder zu, wenn sie gerade quer im Weg steht), ein Tor auf. */
function openGate(dimension, point, from) {
  const key = `${dimension.id} ${Math.floor(point.x)} ${Math.floor(point.y)} ${Math.floor(point.z)}`;
  const known = opened.get(key);
  if (known) known.since = system.currentTick;
  if (point.ready && system.currentTick - point.ready < 10) return;
  point.ready = system.currentTick;
  let door = leaf(dimension, point);
  if (!door) return;
  const along = Math.abs(point.z - from.z) > Math.abs(point.x - from.x) ? 1 : 0;
  if (door.kind === GATE ? !door.open : door.side[along] !== 0) {
    swing(door, !door.open);
    if (!known) opened.set(key, { dimension, at: { x: point.x, y: point.y, z: point.z }, was: door.open, since: system.currentTick });
    door = leaf(dimension, point);
  }
  if (door?.kind === DOOR && !point.moved) {                              // durch die Mitte dessen, was die offene Tür frei lässt
    point.moved = true;
    point.x += door.side[0] * 0.094;
    point.z += door.side[1] * 0.094;
  }
}

system.runInterval(guard("Türen schließen", () => {
  for (const [key, { dimension, at, was, since }] of opened) {
    if (system.currentTick - since < 14) continue;
    try {
      const x = Math.floor(at.x) + 0.5, z = Math.floor(at.z) + 0.5;
      if (dimension.getEntities({ location: { x, y: at.y + 0.5, z }, maxDistance: 1.6 }).some(e => e.isValid && Math.abs(e.location.x - x) < 0.85 && Math.abs(e.location.z - z) < 0.85)) continue;
      const door = leaf(dimension, at);
      if (door && door.open !== was) swing(door, was);
    } catch {
      // nicht geladen: Die Tür bleibt eben, wie sie ist
    }
    opened.delete(key);
  }
}), 8);
