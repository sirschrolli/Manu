// Stufen vor der Haustür: In einem Dorf (oder einer eigenen Siedlung) am Hang hängt manche Tür über dem Boden oder liegt hinter einer Böschung. Findet ein
// Bewohner keinen Weg hinein, legt er dort Stufen an – hinab bis zum Boden oder durch die Böschung hinauf. Reicht das nicht, treten die Leute einer Siedlung einen
// Pfad. Angerührt wird nur gewachsener Boden, nie Gebautes.
import { BlockPermutation, BlockTypes, system } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { go } from "../core/mind.js";
import { report } from "../core/time.js";
import { changed, passable, standNear, standable } from "../core/walk.js";
import { bounds, inside as within, planOf, spot } from "./plans.js";
import { isGrowth } from "./sites.js";

const INDOORS = 420, HOUSE = 14, FAR = 9, MOST = 60;
const SOIL = /^minecraft:(grass_block|dirt|coarse_dirt|podzol|dirt_with_roots|mud|moss_block|stone|granite|diorite|andesite|tuff|deepslate|gravel|sand|red_sand|sandstone|red_sandstone|snow|clay|hardened_clay|white_terracotta|orange_terracotta|yellow_terracotta|brown_terracotta|red_terracotta|light_gray_terracotta|terracotta|calcite|dripstone_block|coal_ore|iron_ore|copper_ore|packed_ice|ice|blue_ice)$/;
const isDoor = id => /_door$/.test(id) && !/trapdoor/.test(id);
const natural = block => block.isAir || isGrowth(block.typeId) || SOIL.test(block.typeId);
/** Aufsteigend nach Osten, Westen, Süden, Norden: weirdo_direction */
const UPWARD = (dx, dz) => (dx > 0 ? 0 : dx < 0 ? 1 : dz > 0 ? 2 : 3);
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
/** Türen, um die sich schon jemand gekümmert hat -> wann. Nach fünf Minuten darf es noch einmal jemand versuchen: Vielleicht steht dort längst ein anderes Haus. */
const AGAIN = 6000;
export const seen = new Map();
/** Für Proben: wo Stufen angelegt wurden: [„Tür bei x y z: 5 Blöcke“ …]; `tell` erfährt, warum es nicht ging. */
export const laid = [];
export const doubts = { tell: undefined };

/**
 * Von wo man nach `from` kommt – hinauf eine Stufe, hinab bis zu drei – oder (`out`) wohin man von dort kommt. Generator; Map „x,y,z“ -> { x, y, z, from };
 * Bei `INDOORS` ist Schluss: Dann ist man längst im Freien – vielleicht aber nur oben am Hang, und die Haustür unten hängt trotzdem in der Luft.
 */
function* indoors(dimension, from, out, shun) {
  const start = { x: Math.floor(from.x), y: Math.floor(from.y + 0.05), z: Math.floor(from.z) }, found = new Map([[`${start.x},${start.y},${start.z}`, start]]), open = [start];
  const add = (x, y, z, parent) => {
    const key = `${x},${y},${z}`;
    if (found.has(key) || !standable(dimension, { x, y, z }) || shun?.(x, y, z)) return found.has(key);
    const cell = { x, y, z, from: parent };
    found.set(key, cell);
    open.push(cell);
    return true;
  };
  for (let i = 0; i < open.length; i++) {
    if (open.length > INDOORS) break;
    if (i % 12 === 11) yield 1;
    const cell = open[i], { x, y, z } = cell;
    for (const [dx, dz] of SIDES) {
      for (const dy of out ? [0, 1, -1, -2, -3] : [0, -1, 1, 2, 3]) {
        // beim Steigen und Fallen muss über dem unteren Platz so viel frei sein, dass der Kopf nicht anstößt (ein Dachüberstand genügt)
        const lower = dy < 0 ? { x: x + dx, z: z + dz } : { x, z }, low = Math.min(y, y + dy), high = Math.max(y, y + dy);
        let free = true;
        for (let k = low + 2; k <= high + 1 && free; k++) free = passable(dimension, { ...lower, y: k });
        if (free && add(x + dx, y + dy, z + dz, cell)) break;
      }
    }
    for (const dy of [1, -1]) if (dimension.getBlock({ x, y: Math.min(y, y + dy), z })?.typeId === "minecraft:ladder") add(x, y + dy, z, cell);
  }
  return found;
}

/**
 * Der Eingang eines Baus der eigenen Siedlung, soweit man von drinnen kommt: die äußerste Schwelle und woher man sie betritt. Sein Plan kennt ihn – auch Felder,
 * Minen und Schuppen haben einen, nur keine Tür.
 */
function entrance(found, b) {
  const door = planOf(b)?.door;
  if (!door) return undefined;
  const out = spot(b, door), back = spot(b, [door[0], door[1], door[2] + 1]), dx = out.x - back.x, dz = out.z - back.z;
  for (let k = 1; k <= 3; k++) for (const y of [b.at[1] + 1, b.at[1]]) {
    const x = out.x - dx * k, z = out.z - dz * k;
    if (found.has(`${x},${y},${z}`)) return { x, y, z, from: { x: x - dx, y, z: z - dz } };
  }
  return undefined;
}

/** Offene Seiten eines Baus (der Schuppen des Holzfällers hat keine Tür, nur eine Schwelle): Plätze am Rand, von denen es geradewegs hinausgeht. */
function openings(found, b) {
  const { x0, x1, z0, z1 } = bounds(b), indoors = (x, z) => x >= x0 && x <= x1 && z >= z0 && z <= z1, out = [];
  for (const { x, y, z } of found.values()) for (const [dx, dz] of SIDES) if (indoors(x, z) && !indoors(x + dx, z + dz)) out.push({ x, y, z, from: { x: x - dx, y, z: z - dz } });
  return out;
}

/** Legt Stufen vor die Tür, durch die niemand nach `inside` hineinkommt (`out`: von dort hinaus; `b`: der Bau, wenn wir ihn kennen); `true`: Es hat sich etwas
 *  geändert. Generator. */
export function* doorsteps(dimension, inside, out = false, b) {
  let found;
  try {
    found = yield* indoors(dimension, inside, out);
    doubts.tell?.(`${Math.floor(inside.x)} ${Math.floor(inside.y)} ${Math.floor(inside.z)}${out ? " hinaus" : ""}: ${found.size} Plätze, Türen ${[...found.values()].filter(cell => isDoor(dimension.getBlock(cell)?.typeId ?? "")).map(d => `${d.x} ${d.y} ${d.z}`)}`);
    // (die Türen dieses Hauses, nicht die der Nachbarn)
    const doors = [...found.values()].filter(cell => cell.from && Math.hypot(cell.x - inside.x, cell.z - inside.z) < HOUSE && isDoor(dimension.getBlock(cell)?.typeId ?? ""));
    // (Eine andere offene Seite nur, wenn man von drinnen wirklich nirgends hinkommt.)
    for (const door of [b && entrance(found, b), ...doors, ...(b && found.size < INDOORS ? openings(found, b) : [])]) {
      if (!door) continue;
      const key = `${dimension.id} ${door.x},${door.y},${door.z}`;
      if (system.currentTick - (seen.get(key) ?? -AGAIN) < AGAIN) continue;
      const plan = lay(dimension, door, Math.sign(door.x - door.from.x), Math.sign(door.z - door.from.z), found);
      if (!plan) continue;
      seen.set(key, system.currentTick);
      for (const [at, what] of plan) {
        const block = dimension.getBlock(at), trunk = TRUNK.test(block.typeId);
        if (typeof what === "string") block.setType(what);
        else block.setPermutation(what);
        changed(dimension, at);
        if (trunk) fell(dimension, at);
        yield 1;
      }
      sound(dimension, "dig.stone", door, { volume: 0.7 });
      laid.push(`Tür bei ${door.x} ${door.y} ${door.z}: ${plan.length} Blöcke`);
      return true;
    }
  } catch (error) {
    if (!/Unloaded/.test(error?.constructor?.name ?? "")) report("Stufen vor der Tür", error);
  }
  return false;
}

/** Stand ein Baum im Weg, fällt er ganz, statt in der Luft zu hängen (sein Laub vergeht von selbst); ein Pfosten, über dem kein Laub ist, bleibt stehen. */
function fell(dimension, { x, y, z }) {
  let top = y + 1;
  while (top < y + 16 && TRUNK.test(dimension.getBlock({ x, y: top, z })?.typeId ?? "")) top++;
  if (!/leaves/.test(dimension.getBlock({ x, y: top, z })?.typeId ?? "")) return;
  for (let h = y + 1; h < top; h++) {
    dimension.getBlock({ x, y: h, z }).setType("minecraft:air");
    changed(dimension, { x, y: h, z });
  }
}

/** Was zu setzen ist: [[Ort, Kennung oder Permutation] …]; undefined: Hier geht es nicht (etwas Gebautes ist im Weg, zu weit). */
function lay(dimension, door, dx, dz, found) {
  if (!dx === !dz) return undefined;
  const plan = [], block = (k, y) => dimension.getBlock({ x: door.x + dx * k, y, z: door.z + dz * k });
  const doorstep = block(1, door.y - 1), stairs = doorstep && /_stairs$/.test(doorstep.typeId) ? doorstep.permutation : undefined;
  const step = stairs ?? BlockPermutation.resolve("minecraft:stone_stairs", { weirdo_direction: UPWARD(-dx, -dz), upside_down_bit: false });
  const base = stairs?.type.id.replace(/_stairs$/, ""), fill = [base, `${base}s`].find(id => base && BlockTypes.get(id)) ?? "minecraft:cobblestone";
  let high = door.y;
  const cut = (i, y) => plan.some(([at, what]) => what === "minecraft:air" && at.x === door.x + dx * i && at.y === y && at.z === door.z + dz * i);
  // Über den Stufen muss Platz sein: Wer eine hinaufgeht, braucht drei Blöcke. Äste hängen dort gern tief – sonst nützt die schönste Treppe nichts.
  const levels = [door.y], done = () => {
    for (let k = 1; k < levels.length; k++) {
      for (let y = levels[k]; y <= Math.max(levels[k], levels[k - 1], levels[k + 1] ?? levels[k]) + 1; y++) {
        const at = { x: door.x + dx * k, y, z: door.z + dz * k };
        if (isGrowth(block(k, y)?.typeId ?? "") && !passable(dimension, at) && !cut(k, y)) plan.push([at, "minecraft:air"]);
      }
    }
    return plan.length ? plan : undefined;
  };
  for (let k = 1; k <= FAR && plan.length < MOST; k++) {
    const here = { x: door.x + dx * k, z: door.z + dz * k };
    levels[k] = high;
    if (found.has(`${here.x},${high},${here.z}`)) continue;               // die Schwelle selbst
    // so hoch steht man hier
    const free = (y, i = k) => block(i, y)?.isAir || isGrowth(block(i, y)?.typeId ?? "") || i < k && cut(i, y);
    let ground = high;
    if (free(ground)) while (ground > high - 10 && free(ground - 1)) ground--;
    else while (ground < high + 4 && !free(ground)) ground++;
    // (hinauf nur, wo über dem Platz davor kein Dach mehr übersteht: sonst stieße er sich den Kopf)
    if (Math.abs(ground - high) <= 1 && (ground <= high || free(high + 2, k - 1)) && standable(dimension, { ...here, y: ground })) {
      levels[k] = high = ground;
      if (!found.has(`${here.x},${ground},${here.z}`)) return done();
      continue;
    }
    if (ground < high) {
      levels[k] = --high;
      for (let y = high + 1; y >= high; y--) if (!natural(block(k, y))) return undefined;
      plan.push([{ ...here, y: high - 1 }, step]);
      for (let y = high - 2; y >= ground; y--) plan.push([{ ...here, y }, fill]);
      for (const y of [high, high + 1]) if (!block(k, y).isAir) plan.push([{ ...here, y }, "minecraft:air"]);
      if (ground >= high) return done();
    } else {
      // die Böschung hinauf, Stufe um Stufe
      if (ground > high && free(high + 2, k - 1)) levels[k] = ++high;
      for (let y = high; y <= high + 2; y++) {
        const there = block(k, y);
        if (!there || !natural(there)) {
          if (y === high + 2) break;                                      // der Dachüberstand bleibt
          return undefined;
        }
        if (!there.isAir) plan.push([{ ...here, y }, "minecraft:air"]);
      }
      if (!natural(block(k, high - 1))) return undefined;
    }
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------------ Ein Pfad, wo Stufen vor der Tür nicht reichen
/**
 * Höchstens so viele Blöcke bewegen sie für einen Pfad, so weit vom Haus; an einer Stelle graben sie höchstens drei tief und schütten zwei hoch auf; nach so
 * vielen Schritten geben sie das Suchen auf. Mauern und Gräben bleiben: Was so schmal ist, dass es dahinter gleich wieder hinuntergeht, hat jemand hingestellt
 * (`narrow`) – da graben sie nicht hindurch und legen auch keine Rampe an, die hinüberführt –, und tiefer, als Haus und Gehender liegen, graben sie nirgends.
 */
const EARTH = 28, AWAY = 12, FILL = 2, LOOK = 3000, SPADE = 4, THIN = 3;
const TRUNK = /_(log|wood|stem|hyphae)$/, TURF = /^minecraft:(grass_block|dirt|coarse_dirt|podzol|dirt_with_roots)$/;

/** Was zu tun ist, damit man hier (Füße in Höhe y) stehen kann: { n, dig, fill } mit den Höhen; undefined: Hier geht es nicht (Gebautes, Wasser, ein Baum, zu tief). */
function effort(dimension, x, y, z) {
  const dig = [], fill = [], at = (h, dx = 0, dz = 0) => dimension.getBlock({ x: x + dx, y: h, z: z + dz }), above = at(y + 3);
  if (!above || above.isLiquid || SOIL.test(above.typeId)) return undefined;   // (darüber noch mehr Erde: Das würde ein Stollen)
  for (const h of [y, y + 1, y + 2]) {
    const block = at(h);
    if (!block || block.isLiquid) return undefined;
    const green = isGrowth(block.typeId) && !TRUNK.test(block.typeId);
    if (block.isAir || green && passable(dimension, { x, y: h, z })) continue;
    if (!green && !SOIL.test(block.typeId) || SIDES.some(([dx, dz]) => at(h, dx, dz)?.isLiquid)) return undefined;      // (Gebautes, oder das Wasser nebenan liefe herein)
    dig.push(h);
  }
  for (let h = y - 1; ; h--) {
    const block = at(h);
    if (!block || block.isLiquid) return undefined;
    if (SOIL.test(block.typeId)) break;
    if (!block.isAir && !(isGrowth(block.typeId) && passable(dimension, { x, y: h, z })) || fill.length >= FILL) return undefined;
    fill.push(h);
  }
  return { n: dig.length + fill.length, dig, fill };
}

/** Ist hier nur ein schmaler Wall? (In Höhe y ist es auf zwei gegenüberliegenden Seiten gleich wieder frei.) */
function narrow(dimension, x, y, z) {
  const low = (dx, dz) => {
    for (let k = 1; k <= THIN; k++) if (passable(dimension, { x: x + dx * k, y, z: z + dz * k }) && passable(dimension, { x: x + dx * k, y: y + 1, z: z + dz * k })) return true;
    return false;
  };
  return low(1, 0) && low(-1, 0) || low(0, 1) && low(0, -1);
}
/**
 * Endet der Weg an einer Kante, die niemand hinaufkommt, und helfen Stufen vor der Tür nicht, treten die Leute einen Pfad: Wo das Land zu hoch liegt, graben sie
 * es ab, wo es fehlt, schütten sie auf – so wenig wie möglich, nur gewachsenen Boden, und nur, wo sie dürfen (`free(x, z)`). Sucht von `from` bis zu einem
 * Platz, von dem es nach `to` weitergeht. `home(x, z)`: Hier steht das Haus, um das es geht. Generator; `true`: Der Pfad ist da.
 */
export function* trail(dimension, from, to, { free, home }) {
  // Stünde man hier oben auf einer Mauer? (Schmale Stufen vor der Haustür sind keine)
  const crests = new Map(), crest = (x, y, z) => {
    const key = `${x},${y},${z}`;
    if (!crests.has(key)) crests.set(key, !home(x, z) && narrow(dimension, x, y - 2, z) && !/_(stairs|slab)$/.test(dimension.getBlock({ x, y: y - 1, z })?.typeId ?? ""));
    return crests.get(key);
  };
  const goals = yield* indoors(dimension, to, false, crest), first = { x: Math.floor(from.x), y: Math.floor(from.y + 0.05), z: Math.floor(from.z) };
  const name = (x, y, z) => `${x},${y},${z}`, tx = Math.floor(to.x), tz = Math.floor(to.z), known = new Map(), works = new Map(), shelves = [];
  const labour = (x, y, z) => {
    const key = name(x, y, z);
    if (!works.has(key)) works.set(key, effort(dimension, x, y, z));
    return works.get(key);
  };
  // `over`: Unterwegs ging es über eine Mauer – dann graben sie danach nicht mehr
  const visit = (x, y, z, cost, earth, work, parent, over) => {
    const key = name(x, y, z), old = known.get(key);
    if (old && old.cost <= cost) return;
    const node = { x, y, z, cost, earth, work, parent, over }, rank = Math.floor(cost + Math.abs(x - tx) + Math.abs(z - tz));
    known.set(key, node);
    (shelves[rank] ??= []).push(node);
  };
  // dort hängt es nicht am Land; oder drinnen ist alles zu, und niemand käme auch nur vors Haus
  if (goals.has(name(first.x, first.y, first.z)) || ![...goals.values()].some(c => SIDES.some(([dx, dz]) => free(c.x + dx, c.z + dz)))) return false;
  const lowest = Math.min(first.y, Math.floor(to.y)) - 1, highest = Math.max(first.y, Math.floor(to.y)) + 2;
  visit(first.x, first.y, first.z, 0, 0, undefined, undefined);
  let end, steps = 0;
  for (let rank = 0; rank < shelves.length && !end; rank++) {
    for (let node = shelves[rank]?.pop(); node; node = shelves[rank].pop()) {
      const { x, y, z, cost, earth } = node;
      if (known.get(name(x, y, z)) !== node) continue;                      // inzwischen gibt es einen kürzeren Weg hierher
      if (goals.has(name(x, y, z))) {
        end = node;
        break;
      }
      if (++steps > LOOK) return false;
      if (steps % 8 === 0) yield 1;
      const high = node.work || passable(dimension, { x, y: y + 2, z });
      for (const [dx, dz] of SIDES) for (const dy of [0, 1, -1]) {
        const nx = x + dx, ny = y + dy, nz = z + dz;
        if (dy > 0 && !high) continue;
        let work;
        if (!standable(dimension, { x: nx, y: ny, z: nz })) {
          if (ny < lowest || ny > highest || !free(nx, nz)) continue;
          work = labour(nx, ny, nz);
          if (!work?.n || earth + work.n > EARTH || node.over || work.dig.some(h => narrow(dimension, nx, h, nz))) continue;
        } else if (earth && crest(nx, ny, nz)) continue;
        // (wer hinabgeht, braucht unten Platz über dem Kopf)
        if (dy < 0 && !work && !passable(dimension, { x: nx, y: ny + 2, z: nz })) continue;
        visit(nx, ny, nz, cost + 1 + Math.abs(dy) + (work?.n ?? 0) * SPADE, earth + (work?.n ?? 0), work, node, node.over || !work && crest(nx, ny, nz));
      }
    }
  }
  if (!end?.earth) return false;                                          // kein Pfad – oder einer, an dem nichts zu tun ist: Dann hängt es an etwas anderem
  const way = [];
  for (let node = end; node; node = node.parent) if (node.work) way.unshift(node);
  if (doubts.tell) for (let node = end; node; node = node.parent) doubts.tell(`Pfad ${node.x} ${node.y} ${node.z}: ${node.work ? `graben ${node.work.dig.length}, aufschütten ${node.work.fill.length}` : "frei"}, schmal ${narrow(dimension, node.x, node.y, node.z)}, Mauer ${crest(node.x, node.y, node.z)}, stehen ${standable(dimension, node)}`);
  for (const { x, y, z } of way) {
    // (seit dem Suchen ist etwas Zeit vergangen: Hat hier inzwischen jemand gebaut, hören sie auf)
    const now = effort(dimension, x, y, z);
    if (!now) return false;
    for (const h of [...now.fill].reverse()) dimension.getBlock({ x, y: h, z }).setType(h === y - 1 ? "minecraft:grass_path" : "minecraft:dirt");
    for (const h of [y + 2, y + 1, y]) if (!dimension.getBlock({ x, y: h, z }).isAir) dimension.getBlock({ x, y: h, z }).setType("minecraft:air");
    const floor = dimension.getBlock({ x, y: y - 1, z });
    if (TURF.test(floor.typeId)) floor.setType("minecraft:grass_path");
    for (let h = y - 1 - FILL; h <= y + 3; h++) changed(dimension, { x, y: h, z });
    sound(dimension, "dig.gravel", { x, y, z }, { volume: 0.6 });
    yield 2;
  }
  laid.push(`Pfad von ${name(first.x, first.y, first.z)} nach ${name(end.x, end.y, end.z)}: ${end.earth} Blöcke an ${way.length} Stellen`);
  return true;
}

/** Wo sie für einen Pfad graben dürfen (`free`): nahe an einem der Häuser `ends`, aber auf keinem Hausgrund (nur unmittelbar vor deren Türen); `home`: bei ihnen. */
function grounds(town, ends) {
  const lots = [...town.buildings, ...town.sites].map(bounds), near = ends.map(bounds), doors = ends.map(b => planOf(b)?.door && spot(b, planOf(b).door)).filter(Boolean);
  const beyond = (box, x, z) => Math.max(box.x0 - x, x - box.x1, box.z0 - z, z - box.z1);
  return {
    free: (x, z) => near.some(box => beyond(box, x, z) <= AWAY) && (doors.some(d => Math.abs(x - d.x) + Math.abs(z - d.z) <= 1) || lots.every(box => beyond(box, x, z) > 0)),
    home: (x, z) => near.some(box => beyond(box, x, z) <= 1),
  };
}

/**
 * Geht hin (`options` wie bei `go`). Führt kein Weg hinein (die Tür hängt über dem Hang) oder hinaus, legen die Leute Stufen an, und er versucht es noch
 * einmal; reicht das nicht, treten sie einen Pfad. Zur Not steht er gleich darauf dort – niemand drückt sich lange an einer Wand herum, auch kein Baumeister,
 * der sich im Rohbau eingebaut hat.
 */
export function* reach(body, goal, options) {
  const { entity, town } = body, { dimension } = entity, cell = at => ({ x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) }), building = at => town?.buildings.find(b => within(bounds(b), cell(at), 1));
  if (yield* go(body, goal, { ...options, jump: false })) return true;
  if ((yield* doorsteps(dimension, goal, false, building(goal))) || (yield* doorsteps(dimension, entity.location, true, building(entity.location)))) if (yield* go(body, goal, { ...options, jump: false })) return true;
  const ends = [...new Set([building(goal), building(entity.location)])].filter(Boolean), key = `Pfad ${dimension.id} ${ends.map(b => b.at).join(" ")}`;
  if (ends.length && system.currentTick - (seen.get(key) ?? -AGAIN) >= AGAIN) {
    seen.set(key, system.currentTick);
    try {
      if (yield* trail(dimension, entity.location, goal, grounds(town, ends))) if (yield* go(body, goal, { ...options, jump: false })) return true;
    } catch (error) {
      if (!/Unloaded/.test(error?.constructor?.name ?? "")) report("Pfad zum Haus", error);
    }
  }
  // (Liegt das Ziel unter dem Hang begraben, gibt es dort auch zur Not keinen Platz: Darauf zu warten, hieße, den ganzen Tag davorzustehen)
  if (!standNear(dimension, goal, { to: 3 })) return false;
  return yield* go(body, goal, { ...options, wait: 40 });
}
