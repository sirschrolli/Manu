// Stufen vor der Haustür: In einem Dorf (oder einer eigenen Siedlung) am Hang hängt manche Tür über dem Boden oder liegt hinter einer Böschung. Findet ein
// Bewohner keinen Weg hinein, legt er dort Stufen an – hinab bis zum Boden oder durch die Böschung hinauf. Angerührt wird nur gewachsener Boden, nie Gebautes.
import { BlockPermutation, BlockTypes } from "@minecraft/server";
import { sound } from "../core/fx.js";
import { go } from "../core/mind.js";
import { report } from "../core/time.js";
import { changed, passable, standable } from "../core/walk.js";
import { isGrowth } from "./sites.js";

const INDOORS = 420, HOUSE = 14, FAR = 9, MOST = 60;
const SOIL = /^minecraft:(grass_block|dirt|coarse_dirt|podzol|dirt_with_roots|mud|moss_block|stone|granite|diorite|andesite|tuff|deepslate|gravel|sand|red_sand|sandstone|red_sandstone|snow|clay|hardened_clay|white_terracotta|orange_terracotta|yellow_terracotta|brown_terracotta|red_terracotta|light_gray_terracotta|terracotta|calcite|dripstone_block|coal_ore|iron_ore|copper_ore|packed_ice|ice|blue_ice)$/;
const isDoor = id => /_door$/.test(id) && !/trapdoor/.test(id);
const natural = block => block.isAir || isGrowth(block.typeId) || SOIL.test(block.typeId);
/** Aufsteigend nach Osten, Westen, Süden, Norden: weirdo_direction */
const UPWARD = (dx, dz) => (dx > 0 ? 0 : dx < 0 ? 1 : dz > 0 ? 2 : 3);
const SIDES = [[1, 0], [-1, 0], [0, 1], [0, -1]];
/** Türen, um die sich schon jemand gekümmert hat. */
const seen = new Set();
/** Für Proben: wo Stufen angelegt wurden: [„Tür bei x y z: 5 Blöcke“ …]; `tell` erfährt, warum es nicht ging. */
export const laid = [];
export const doubts = { tell: undefined };

/**
 * Von wo man nach `from` kommt – hinauf eine Stufe, hinab bis zu drei – oder (`out`) wohin man von dort kommt. Generator; Map „x,y,z“ -> { x, y, z, from };
 * Bei `INDOORS` ist Schluss: Dann ist man längst im Freien – vielleicht aber nur oben am Hang, und die Haustür unten hängt trotzdem in der Luft.
 */
function* indoors(dimension, from, out) {
  const start = { x: Math.floor(from.x), y: Math.floor(from.y + 0.05), z: Math.floor(from.z) }, found = new Map([[`${start.x},${start.y},${start.z}`, start]]), open = [start];
  const add = (x, y, z, parent) => {
    const key = `${x},${y},${z}`;
    if (found.has(key) || !standable(dimension, { x, y, z })) return found.has(key);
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

/** Legt Stufen vor die Tür, durch die niemand nach `inside` hineinkommt (`out`: von dort hinaus); `true`: Es hat sich etwas geändert. Generator. */
export function* doorsteps(dimension, inside, out = false) {
  let found;
  try {
    found = yield* indoors(dimension, inside, out);
    doubts.tell?.(`${Math.floor(inside.x)} ${Math.floor(inside.y)} ${Math.floor(inside.z)}${out ? " hinaus" : ""}: ${found.size} Plätze, Türen ${[...found.values()].filter(cell => isDoor(dimension.getBlock(cell)?.typeId ?? "")).map(d => `${d.x} ${d.y} ${d.z}`)}`);
    // (die Türen dieses Hauses, nicht die der Nachbarn)
    const doors = [...found.values()].filter(cell => cell.from && Math.hypot(cell.x - inside.x, cell.z - inside.z) < HOUSE && isDoor(dimension.getBlock(cell)?.typeId ?? ""));
    for (const door of doors) {
      const key = `${dimension.id} ${door.x},${door.y},${door.z}`;
      if (seen.has(key)) continue;
      const plan = lay(dimension, door, Math.sign(door.x - door.from.x), Math.sign(door.z - door.from.z), found);
      if (!plan) continue;
      seen.add(key);
      for (const [at, what] of plan) {
        if (typeof what === "string") dimension.getBlock(at).setType(what);
        else dimension.getBlock(at).setPermutation(what);
        changed(dimension, at);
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

/** Was zu setzen ist: [[Ort, Kennung oder Permutation] …]; undefined: Hier geht es nicht (etwas Gebautes ist im Weg, zu weit). */
function lay(dimension, door, dx, dz, found) {
  if (!dx === !dz) return undefined;
  const plan = [], block = (k, y) => dimension.getBlock({ x: door.x + dx * k, y, z: door.z + dz * k });
  const doorstep = block(1, door.y - 1), stairs = doorstep && /_stairs$/.test(doorstep.typeId) ? doorstep.permutation : undefined;
  const step = stairs ?? BlockPermutation.resolve("minecraft:stone_stairs", { weirdo_direction: UPWARD(-dx, -dz), upside_down_bit: false });
  const base = stairs?.type.id.replace(/_stairs$/, ""), fill = [base, `${base}s`].find(id => base && BlockTypes.get(id)) ?? "minecraft:cobblestone";
  let high = door.y;
  for (let k = 1; k <= FAR && plan.length < MOST; k++) {
    const here = { x: door.x + dx * k, z: door.z + dz * k };
    if (found.has(`${here.x},${high},${here.z}`)) continue;               // die Schwelle selbst
    // so hoch steht man hier
    const cut = (i, y) => plan.some(([at, what]) => what === "minecraft:air" && at.x === door.x + dx * i && at.y === y && at.z === door.z + dz * i);
    const free = (y, i = k) => block(i, y)?.isAir || isGrowth(block(i, y)?.typeId ?? "") || i < k && cut(i, y);
    let ground = high;
    if (free(ground)) while (ground > high - 10 && free(ground - 1)) ground--;
    else while (ground < high + 4 && !free(ground)) ground++;
    // (hinauf nur, wo über dem Platz davor kein Dach mehr übersteht: sonst stieße er sich den Kopf)
    if (Math.abs(ground - high) <= 1 && (ground <= high || free(high + 2, k - 1)) && standable(dimension, { ...here, y: ground })) {
      if (!found.has(`${here.x},${ground},${here.z}`)) return plan.length ? plan : undefined;
      high = ground;
      continue;
    }
    if (ground < high) {
      high--;
      for (let y = high + 1; y >= high; y--) if (!natural(block(k, y))) return undefined;
      plan.push([{ ...here, y: high - 1 }, step]);
      for (let y = high - 2; y >= ground; y--) plan.push([{ ...here, y }, fill]);
      for (const y of [high, high + 1]) if (!block(k, y).isAir) plan.push([{ ...here, y }, "minecraft:air"]);
      if (ground >= high) return plan;
    } else {
      // die Böschung hinauf, Stufe um Stufe
      if (ground > high && free(high + 2, k - 1)) high++;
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

/**
 * Geht hin (`options` wie bei `go`). Führt kein Weg hinein (die Tür hängt über dem Hang) oder hinaus, legen die Leute Stufen an, und er versucht es noch
 * einmal; zur Not steht er gleich darauf dort – niemand drückt sich lange an einer Wand herum, auch kein Baumeister, der sich im Rohbau eingebaut hat.
 */
export function* reach(body, goal, options) {
  const { entity } = body, { dimension } = entity;
  if (yield* go(body, goal, { ...options, jump: false })) return true;
  if ((yield* doorsteps(dimension, goal)) || (yield* doorsteps(dimension, entity.location, true))) if (yield* go(body, goal, { ...options, jump: false })) return true;
  return yield* go(body, goal, { ...options, wait: 40 });
}
