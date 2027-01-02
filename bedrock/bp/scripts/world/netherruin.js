// Eine Portalruine im Nether verschwindet (wo sie steht, sagt vanilla.js). Einen Boden, an dem man sich halten könnte, gibt es dort nicht: Sie steht in Höhlen, klebt an Hängen,
// steckt im Fels. Darum zählt jede Höhe für sich: Was links, rechts, davor und dahinter liegt – Fels, Luft oder Lava –, setzt sich in das Loch hinein fort, und das Nähere zählt
// mehr. So läuft ein Höhlenboden durch, ein Hang bleibt ein Hang, und im vollen Fels bleibt nichts als Fels.
import { BlockTypes, BlockVolume } from "@minecraft/server";
import { isNatural, isSoft } from "./ground.js";
import { breath } from "./heal.js";
import { Slate } from "./slate.js";

let kinds;
/** Woran man sie erkennt (nichts davon wächst im Nether); und was sonst noch zu ihrem Gemäuer gehört */
const names = () => (kinds ??= Object.fromEntries(Object.entries({
  sign: "obsidian crying_obsidian gold_block",
  walls: "obsidian crying_obsidian gold_block chest iron_bars iron_chain chain polished_blackstone chiseled_polished_blackstone polished_blackstone_bricks cracked_polished_blackstone_bricks gilded_blackstone "
    + ["polished_blackstone", "polished_blackstone_brick", "blackstone", "stone_brick", "mossy_stone_brick"].flatMap(kind => ["stairs", "slab", "double_slab", "wall"].map(form => `${kind}_${form}`)).join(" ")
    + " stone_bricks mossy_stone_bricks cracked_stone_bricks chiseled_stone_bricks",
}).map(([key, list]) => [key, list.split(" ").map(name => `minecraft:${name}`).filter(id => BlockTypes.get(id))])));
const AIR = "minecraft:air", LAVA = "minecraft:lava", ROCK = "minecraft:netherrack", MAGMA = "minecraft:magma";
/** Unter dieser Höhe steht das Lavameer; zwischen diesen Höhen stehen Ruinen */
const SEA = 31, LOW = 5, HIGH = 122;
/** So weit reicht ihr Gemäuer von der Ecke ihres Chunks; so weit verstreut liegen ringsum Netherrack und Magma (Schritte, nicht Luftlinie) */
const REACH = 18, STREWN = 15;
/** Der Rand ringsum, an dem abgelesen wird: Er beginnt zwei Blöcke neben dem Gemäuer und ist drei tief */
const GAP = 2, DEPTH = 3;

/** Alle Blöcke dieser Sorten in einem Kasten */
function* find(dimension, [x0, y0, z0, x1, y1, z1], includeTypes, rest, fn) {
  for (let y = y0; y <= y1; y += 32) for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    const box = new BlockVolume({ x, y, z }, { x: Math.min(x + 15, x1), y: Math.min(y + 31, y1), z: Math.min(z + 15, z1) });
    for (const at of dimension.getBlocks(box, { includeTypes }, true).getBlockLocationIterator()) fn(at);
    yield* rest();
  }
}

/** Wo genau steht sie? { x0, y0, z0, x1, y1, z1, x, z } – der Kasten um ihr Gemäuer und seine Mitte; undefined: Hier ist keine (mehr). `spared(x, z)`: gehört uns. */
export function* findNether(dimension, { x, z }, spared = () => false, rest = breath(1)) {
  const box = { x0: 1e9, y0: 1e9, z0: 1e9, x1: -1e9, y1: -1e9, z1: -1e9 };
  const grow = at => {
    if (spared(at.x, at.z)) return;
    for (const axis of ["x", "y", "z"]) {
      box[`${axis}0`] = Math.min(box[`${axis}0`], at[axis]);
      box[`${axis}1`] = Math.max(box[`${axis}1`], at[axis]);
    }
  };
  yield* find(dimension, [x - REACH, LOW, z - REACH, x + REACH, HIGH, z + REACH], names().sign, rest, grow);
  if (box.x1 < box.x0) return undefined;
  // (das übrige Gemäuer nur dicht dabei: Ein Stück weiter kann etwas anderes stehen)
  yield* find(dimension, [Math.max(box.x0 - 6, x - REACH), Math.max(LOW, box.y0 - 6), Math.max(box.z0 - 6, z - REACH), Math.min(box.x1 + 6, x + REACH), Math.min(box.y1 + 8, HIGH), Math.min(box.z1 + 6, z + REACH)], names().walls, rest, grow);
  return { ...box, x: Math.round((box.x0 + box.x1) / 2), z: Math.round((box.z0 + box.z1) / 2) };
}

/** Nimmt sie fort. Alles ringsum muss geladen sein. `spared(x, z)`: Diese Säulen gehören zu etwas anderem. */
export function* clearNether(dimension, ruin, { most = 1, spared = () => false } = {}) {
  const rest = breath(most), walls = new Set(names().walls), slate = new Slate(dimension), wide = GAP + DEPTH - 1;
  // Der Kasten: das Gemäuer, einen Block Rand, darunter die Zapfen aus Netherrack, die von ihm herabhängen
  const x0 = ruin.x0 - 1, x1 = ruin.x1 + 1, z0 = ruin.z0 - 1, z1 = ruin.z1 + 1, y0 = Math.max(LOW, ruin.y0 - 8), y1 = Math.min(HIGH, ruin.y1 + 2);
  const ax = x0 - wide, az = z0 - wide, nx = x1 - x0 + 1 + 2 * wide, nz = z1 - z0 + 1 + 2 * wide, ny = y1 - y0 + 2, cells = new Array(nx * nz * ny), at = (x, y, z) => ((y - y0) * nz + z - az) * nx + x - ax;
  for (let y = y0; y <= y1 + 1; y++) for (let z = az; z < az + nz; z++) {
    for (let x = ax; x < ax + nx; x++) cells[at(x, y, z)] = dimension.getBlock({ x, y, z })?.typeId ?? ROCK;
    yield* rest();
  }
  /** 0 = offen (Luft, Pflanzen, Feuer), 1 = Lava, 2 = Fels, 3 = ihr Gemäuer */
  const sort = id => (walls.has(id) ? 3 : /lava$/.test(id) ? 1 : isSoft(id) ? 0 : 2), land = dimension.getBiome({ x: ruin.x, y: Math.min(ruin.y0, 100), z: ruin.z })?.id ?? "", delta = /basalt/.test(land);
  /** Der Rand an einer Stelle: wie viel davon Fels ist (0 bis 1), welcher, und ob das Offene Lava ist. (dx, dz): nach außen */
  const rim = (x, y, z, dx, dz) => {
    let solid = 0, seen = 0, lava = 0;
    const many = new Map();
    for (let out = 0; out < DEPTH; out++) for (let side = -1; side <= 1; side++) {
      const px = x + dx * out + (dz ? side : 0), pz = z + dz * out + (dx ? side : 0);
      if (px < ax || pz < az || px >= ax + nx || pz >= az + nz) continue;
      const id = cells[at(px, y, pz)], kind = sort(id);
      seen++;
      if (kind === 1) lava++;
      if (kind !== 2) continue;
      solid++;
      if (id !== MAGMA && isNatural(id) && !/_ore$|ancient_debris|gravel/.test(id)) many.set(id, (many.get(id) ?? 0) + 1);
    }
    return { solid: seen ? solid / seen : 1, lava: lava > seen - solid - lava, id: [...many].sort((a, b) => b[1] - a[1])[0]?.[0] };
  };
  const sides = new Map(), side = (key, ...args) => {
    let found = sides.get(key);
    if (!found) sides.set(key, (found = rim(...args)));
    return found;
  };
  /** Was hier hingehört, nach dem Rand auf derselben Höhe; undefined: Es bleibt, wie es ist. */
  const rightly = (x, y, z) => {
    const id = cells[at(x, y, z)], kind = sort(id), near = [[side(`a${y} ${z}`, x0 - GAP + 1, y, z, -1, 0), x - x0 + GAP], [side(`b${y} ${z}`, x1 + GAP - 1, y, z, 1, 0), x1 - x + GAP],
      [side(`c${y} ${x}`, x, y, z0 - GAP + 1, 0, -1), z - z0 + GAP], [side(`d${y} ${x}`, x, y, z1 + GAP - 1, 0, 1), z1 - z + GAP]].sort((a, b) => a[1] - b[1]);
    let sum = 0, all = 0;
    for (const [{ solid }, d] of near) {
      sum += solid / (d * d);
      all += 1 / (d * d);
    }
    // (ein wenig Unruhe, sonst entstünden gerade Kanten)
    const share = sum / all + ((((x * 73856093) ^ (y * 19349663) ^ (z * 83492791)) >>> 5) % 13 - 6) * 0.012;
    // Im Zweifel bleibt, was nicht ihres ist
    if (share > (kind === 3 ? 0.5 : kind !== 2 ? 0.62 : y < ruin.y0 ? 0.2 : 0.38)) return kind === 2 && id !== MAGMA ? undefined : near.find(([one]) => one.id)?.[0].id ?? ROCK;
    if (kind < 2 && !(kind === 1 && y > SEA)) return undefined;
    return y <= SEA && (near.find(([one]) => one.solid < 1)?.[0].lava ?? true) ? LAVA : AIR;
  };
  const becomes = new Map();
  let changed = 0;
  for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) {
    for (let z = z0; z <= z1; z++) {
      const id = rightly(x, y, z);
      if (id) becomes.set(at(x, y, z), id);
    }
    yield* rest();
  }
  /** Die oberste Schicht ringsum (Nezel, Seelensand …): die häufigste am Rand, sonst Netherrack */
  const tops = new Map(), now = (x, y, z) => becomes.get(at(x, y, z)) ?? cells[at(x, y, z)];
  for (let y = y0; y <= y1; y++) for (let x = ax; x < ax + nx; x++) {
    for (let z = az; z < az + nz; z++) {
      if (x >= x0 && x <= x1 && z >= z0 && z <= z1) continue;
      const id = cells[at(x, y, z)];
      if (sort(id) === 2 && isNatural(id) && id !== MAGMA && !/_ore$|gravel/.test(id) && sort(cells[at(x, y + 1, z)]) === 0) tops.set(id, (tops.get(id) ?? 0) + 1);
    }
    yield* rest();
  }
  const ranked = [...tops].sort((a, b) => b[1] - a[1]), wild = /nether_wastes|hell/.test(land), top = (wild ? ranked : ranked.filter(([id]) => id !== ROCK))[0]?.[0] ?? ROCK;
  yield* rest();
  let n = 0;
  for (const [i, id] of becomes) {
    if (++n % 40 === 0) yield* rest();
    const x = ax + (i % nx), z = az + (Math.floor(i / nx) % nz), y = y0 + Math.floor(i / nx / nz);
    if (spared(x, z)) continue;
    const roofless = y < y1 && sort(now(x, y + 1, z)) === 0;
    let what = id;
    if (id !== AIR && id !== LAVA) what = roofless ? top : /_nylium$/.test(id) ? ROCK : id;
    if (what === cells[i]) continue;
    slate.run(x, z, y, y, what);
    changed++;
  }
  // Ringsum verstreut: Magma, und wo der Boden ein anderer ist, Netherrack obenauf
  const strewn = [ruin.x - STREWN, Math.max(LOW, ruin.y0 - 12), ruin.z - STREWN, ruin.x + STREWN, Math.min(HIGH, ruin.y1 + 3), ruin.z + STREWN], spots = [];
  if (!delta) yield* find(dimension, strewn, top === ROCK ? [MAGMA] : [MAGMA, ROCK], rest, p => spots.push(p));
  for (const p of spots) {
    if (Math.abs(p.x - ruin.x) + Math.abs(p.z - ruin.z) > STREWN || spared(p.x, p.z) || (p.x >= x0 && p.x <= x1 && p.z >= z0 && p.z <= z1 && p.y >= y0 && p.y <= y1)) continue;
    const id = dimension.getBlock(p)?.typeId, around = [[0, 1, 0], [0, -1, 0], [1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1]].map(([dx, dy, dz]) => dimension.getBlock({ x: p.x + dx, y: p.y + dy, z: p.z + dz })?.typeId ?? ROCK);
    const open = sort(around[0]) === 0;
    // (mitten in der Lava: dort war nur Lava)
    if (around.filter(one => one === LAVA || one === MAGMA).length > 3 && around.includes(LAVA) && p.y <= SEA) slate.run(p.x, p.z, p.y, p.y, LAVA);
    else if (id === ROCK && (!open || Math.abs(p.y - ruin.y0) > 4)) continue;
    else slate.run(p.x, p.z, p.y, p.y, open ? top : ROCK);
    changed++;
    yield* rest();
  }
  yield* slate.carve();
  return { healed: changed, buried: 0 };
}
