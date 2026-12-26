// Der Schauplatz des Intros: Es spielt im eigenen Land, gleich am Anfang der Welt. Hier wird nachgesehen, wie das Land liegt, wohin man blickt, wie
// hoch die Drachen schweben müssen und wo das Heer einen freien Platz hat (wie der Anfang von `IntroFlight` in Java).
import { job, wait } from "../../core/time.js";
import { crown } from "../../events/land.js";
import { withLoaded } from "../../world/load.js";
import { ground } from "../ambush.js";
import { AHEAD, at, dir, pillar, plus, RADIUS } from "./paths.js";

export const REACH = 102, STEP = 3, SIDE = (2 * REACH) / STEP + 1;
/** So lange (Ticks) wird höchstens auf das Land gewartet; was dann fehlt, wird geschätzt. */
const PATIENCE = 260;
const TREE = /leaves|_log$|_stem$|wood$|mushroom_block|bamboo|mangrove_roots/, TALL = 34;

/** Tastet das Land rings um `home` ab: Höhe des obersten Blocks, Laub, Wasser. (`getTopmostBlock` sieht durch Laub und Wasser hindurch: Was über dem Boden
 *  steht, sagt erst der Blick von oben – aus Baumhöhe, von ganz oben dauerte er zu lange.) */
export function survey(dimension, home) {
  const map = new Array(SIDE * SIDE);
  return new Promise(resolve => job((function* () {
    try {
      for (let i = 0; i < SIDE; i++) {
        for (let j = 0; j < SIDE; j++) {
          try {
            const x = home.x - REACH + i * STEP, z = home.z - REACH + j * STEP, block = dimension.getTopmostBlock({ x, z }), top = block && crown(dimension, x, z, block.y + TALL);
            const tree = TREE.test(top?.typeId ?? "") || TREE.test(block?.typeId ?? ""), wet = !!top?.isLiquid;
            if (block) map[i * SIDE + j] = { y: (tree || wet ? Math.max(block.y, top?.y ?? 0) : block.y) + 1, tree, wet };
          } catch {
            // hier ist nichts geladen
          }
          if (j % 6 === 0) yield;
        }
      }
    } finally {
      resolve(map);
    }
  })(), "Schauplatz", { hurry: true }));
}

const YAWS = [-90, -45, 45, 90, 0];       // am liebsten der aufgehenden Sonne entgegen; nie genau nach Norden (dort springt der Winkel der Kamera)
const facing = yaw => ({ x: -Math.sin(yaw * Math.PI / 180), y: 0, z: Math.cos(yaw * Math.PI / 180) });

function build(map, home, low) {
  const cell = (x, z) => map[Math.round((x - home.x + REACH) / STEP) * SIDE + Math.round((z - home.z + REACH) / STEP)];
  const inside = (x, z) => Math.abs(x - home.x) <= REACH && Math.abs(z - home.z) <= REACH;
  const height = (x, z) => (inside(x, z) ? cell(x, z)?.y : undefined) ?? low;
  const heights = (x, z, radius, step = 3) => {
    const out = [];
    for (let dx = -radius; dx <= radius; dx += step) for (let dz = -radius; dz <= radius; dz += step) if (dx * dx + dz * dz <= radius * radius) out.push(height(x + dx, z + dz));
    return out.sort((a, b) => a - b);
  };
  const part = (list, share) => list[Math.min(list.length - 1, Math.floor(list.length * share))];

  // Wohin? Dorthin, wo zwischen Kamera und Mitte am wenigsten im Weg steht
  let best;
  YAWS.forEach((yaw, order) => {
    const forward = facing(yaw), c = plus(home, forward, AHEAD), top = part(heights(c.x, c.z, 15), 0.9);
    let wall = top;
    for (let way = -50; way <= AHEAD; way += 6) wall = Math.max(wall, part(heights(home.x + forward.x * way, home.z + forward.z * way, 9), 0.9));
    const rough = part(heights(c.x, c.z, 36, 6), 0.97) - part(heights(c.x, c.z, 36, 6), 0.1);
    const score = (wall - top) * 1.2 + rough * 0.5 + order * 2.5;
    if (!best || score < best.score) best = { score, forward };
  });
  const { forward } = best, right = { x: -forward.z, y: 0, z: forward.x }, c = plus(home, forward, AHEAD);
  const floor = Math.max(height(c.x, c.z), part(heights(c.x, c.z, 15), 0.9));
  const center = { x: Math.floor(c.x) + 0.5, y: floor, z: Math.floor(c.z) + 0.5 };
  const stage = { home, forward, right, center, angle: Math.atan2(forward.z, forward.x), height };
  stage.hover = Math.max(Math.max(floor, ...heights(center.x, center.z, 56, 8).slice(-1)) + 16, floor + 27);
  stage.ground = Array.from({ length: 6 }, (_, i) => {
    const spot = plus(center, dir(stage, i), RADIUS);
    return at(spot, height(spot.x, spot.z));
  });

  // Ein freier Platz für das Heer: ohne Laub darüber, nicht im Wasser, eben – und davor Platz für die Kamera, die ihm ins Gesicht sieht
  const wanted = plus(home, forward, 9);
  let place;
  for (let dx = -54; dx <= 54; dx += STEP) {
    for (let dz = -54; dz <= 54; dz += STEP) {
      const x = wanted.x + dx, z = wanted.z + dz;
      let open = 0, least = Infinity, most = -Infinity, unknown = false;
      for (let side = -4; side <= 4 && !unknown; side += 4) {
        for (let way = -4; way <= 14; way += STEP) {
          const px = x + right.x * side - forward.x * way, pz = z + right.z * side - forward.z * way, found = inside(px, pz) ? cell(px, pz) : undefined;
          if (!found) {
            unknown = true;
            break;
          }
          if (!found.tree && !found.wet) open++;
          least = Math.min(least, found.y);
          most = Math.max(most, found.y);
        }
      }
      if (unknown) continue;
      const lookout = height(x - forward.x * 14, z - forward.z * 14);
      const score = open * 3.4 - (most - least) * 3 - Math.max(0, lookout - most - 4) * 0.6 - Math.hypot(dx, dz) * 0.12;
      if (!place || score > place.score) place = { score, x, z };
    }
  }
  const s = place ?? wanted;
  stage.soldiers = { x: Math.floor(s.x) + 0.5, y: height(s.x, s.z), z: Math.floor(s.z) + 0.5 };
  return stage;
}

/** Lädt ein Gebiet, bis `until` eintritt; kehrt zurück, sobald es da ist – oder nach `patience` Ticks trotzdem. */
async function load(dimension, box, until, line, patience) {
  let there = false;
  withLoaded(dimension, box, () => {
    there = true;
    return until;
  }, line).catch(() => undefined);
  for (let i = 0; i < patience / 5 && !there; i++) await wait(5);
}
const block = (x0, z0, x1, z1) => ({ x0: Math.floor(x0), z0: Math.floor(z0), x1: Math.ceil(x1), z1: Math.ceil(z1) });
/** Was für die Vorstellung geladen bleiben muss: wo geflogen und gestanden wird und wo die fernen Lichtsäulen stehen. */
function needed(stage) {
  const { home, center, soldiers, forward, right } = stage, away = plus(soldiers, forward, 122);
  const spots = [[home, 8], [center, 60], [soldiers, 10], [plus(away, right, 62), 8], [plus(away, right, -62), 8], ...Array.from({ length: 6 }, (_, j) => [pillar(stage, j), 1])];
  const edge = (axis, sign) => sign * Math.max(...spots.map(([spot, radius]) => sign * spot[axis] + radius));
  return block(edge("x", -1), edge("z", -1), edge("x", 1), edge("z", 1));
}

/**
 * Bereitet den Schauplatz vor und ruft `perform(stage)`. Zum Nachsehen wird das Land ringsum einmal ganz geladen, für die Vorstellung nur noch der
 * Teil, in dem etwas geschieht. Lädt es nicht rechtzeitig, beginnt das Intro trotzdem – mit geschätzten Höhen.
 */
export async function setStage(dimension, home, perform) {
  let seen, over;
  const surveyed = new Promise(resolve => (seen = resolve)), finished = new Promise(resolve => (over = resolve));
  try {
    await load(dimension, block(home.x - REACH, home.z - REACH, home.x + REACH, home.z + REACH), surveyed, "intro", PATIENCE);
    const map = await survey(dimension, home);
    const known = map.filter(Boolean).map(cell => cell.y).sort((a, b) => a - b);
    const stage = build(map, home, known.length ? known[Math.floor(known.length / 2)] : Math.floor(home.y));
    stage.dimension = dimension;
    stage.known = known.length / map.length;
    await load(dimension, needed(stage), finished, "intro_b", 60);
    seen();
    await perform(stage);
  } finally {
    seen();
    over();
  }
}

/** Wo die Soldaten stehen: vorn der Hauptmann, dahinter Ritter und Schwertkämpfer, zuletzt die Bogenschützen. Sie sehen die Kamera an. */
const ROWS = [["captain"], ["knight", "swordsman", "swordsman", "knight"], ["archer", "archer", "archer", "archer"]];
export function soldierSpots(stage) {
  const back = { x: -stage.forward.x, y: 0, z: -stage.forward.z }, out = [];
  ROWS.forEach((row, n) => row.forEach((type, i) => {
    const spot = plus(plus(stage.soldiers, back, 2.5 - n * 2), stage.right, (i - (row.length - 1) / 2) * 1.8), floor = ground(stage.dimension, spot.x, spot.z);
    if (floor && Math.abs(floor.y - stage.soldiers.y) < 5) out.push({ type, look: n * 3 + i, x: spot.x, y: floor.y, z: spot.z });
  }));
  if (out.length) stage.soldiers.y = out.reduce((sum, spot) => sum + spot.y, 0) / out.length;
  return out;
}
