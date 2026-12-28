// Die Rätsel-Schatzsuche (wie `riddle` in Java): Eine Rätselkarte ist ein vergilbtes Blatt voller Verse. Wer sie in der Oberwelt zum ersten Mal liest,
// für den erwacht sie: Von dieser Stelle führt der erste Vers so viele Schritte in eine Richtung – die Sonne weist den Weg – zu einem Wahrzeichen, der
// zweite von dort zu einem weiteren, der dritte zu einer vergrabenen Truhe. Am Ziel gelesen, gibt die Karte den nächsten Vers preis.
//
// In Java weiß der Weltenbauer schon vorher, wie das Land in der Ferne liegt; hier wird es dafür kurz geladen und das Wahrzeichen gleich gebaut. Aus dem
// Wegkreuz ist eine Weglaterne geworden (seit 1.1 auch in Java). Der Schatz liegt unter einem X aus grober Erde; bis 1.0.12 war es ein Ring, und eine Karte von damals
// spricht weiter davon.
import { BlockPermutation, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { block as blockPart } from "../core/components.js";
import { particle, soundTo } from "../core/fx.js";
import { drawn, grid, list, windowOpen } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { book } from "../core/store.js";
import { actionbar, join, lines, suited, t } from "../core/text.js";
import { every, guard, report, soon, wait } from "../core/time.js";
import { chance, flat, pick, rand } from "../core/vec.js";
import { LEAF, PAGES } from "../data/windows.js";
import { isFirm } from "../world/ground.js";
import { NotNow, withLoaded } from "../world/load.js";
import { placeAt } from "../world/places.js";
import { ground, wet } from "./ambush.js";
import { bearing, roundish } from "./chapters.js";
import * as icons from "./icons.js";

export const MAP = "kingdomsatwar:riddle_map", STONE = "kingdomsatwar:riddle_stone", TREASURE = "treasure";
const OVER = "minecraft:overworld", STATE = "kaw:riddle";
export const MARKS = ["cairn", "stone_circle", "dead_tree", "lantern"];
/** So weit (Schritte) führt der erste Vers, der zweite, der letzte. */
export const STEPS = [[120, 210], [90, 160], [8, 16]];
/** So nah muss man einem Wahrzeichen sein – beim Schatz näher. */
const REACH = 7, REACH_TREASURE = 3.5;
/** So oft wird höchstens nachgesehen (dafür lädt das Land), so oft gewürfelt und so lange (Ticks) gesucht: Danach bleibt sie lieber stumm, als dass er minutenlang davorsteht. */
const LOOKS = 24, ROLLS = 40, LONGEST = 900, SEA = 63;
/** So lange (Ticks) wartet sie auf das Land an einer Stelle, dann sieht sie woanders nach. */
const PATIENT = 240;
const WET = /ocean|river|beach|shore/;

const between = ([low, high]) => low + Math.floor(Math.random() * (high - low + 1));
/** `steps` Schritte in Richtung `direction` (0 = Mitternacht, in Achteln im Uhrzeigersinn). */
export function step({ x, z }, direction, steps) {
  const angle = direction * Math.PI / 4;
  return { x: x + Math.round(Math.sin(angle) * steps), z: z - Math.round(Math.cos(angle) * steps) };
}
const around = ({ x, z }, r = 9) => ({ x0: x - r, z0: z - r, x1: x + r, z1: z + r });

// ------------------------------------------------------------------------------------------------------------------ Eine neue Jagd
/** Taugt die Stelle? Trockenes, nicht zu steiles Land, nicht am Meer, an Flüssen, am Strand oder hoch auf Gipfeln, und nichts Gebautes. */
function landAt(dimension, { x, z }) {
  const found = ground(dimension, x, z);
  if (!found || found.y <= SEA + 1 || found.y > SEA + 70 || WET.test(dimension.getBiome(found)?.id ?? "") || placeAt(dimension, found, 14)) return undefined;
  const sides = [[4, 0], [-4, 0], [0, 4], [0, -4]].map(([dx, dz]) => ground(dimension, x + dx, z + dz));
  return sides.every(side => side && Math.abs(side.y - found.y) <= 4) ? found : undefined;
}

/** Sieht sich eine Stelle an, sobald ihr Land geladen ist. Kommt es nicht an, taugt sie nicht (die nächste kommt in eine andere Reihe, sonst stünde sie hinter dieser an). */
const look = (dimension, box, see, search) => Promise.race([
  withLoaded(dimension, box, see, `raetsel${search.looks++ % 3}`).catch(error => (error instanceof NotNow ? undefined : Promise.reject(error))),
  wait(Math.max(1, Math.min(PATIENT, search.until - system.currentTick))),
]);
const goes = ({ rolls, looks, until }) => rolls < ROLLS && looks < LOOKS && system.currentTick < until;
/** Geradewegs zurück geht es nie. */
const returns = (direction, last) => last !== undefined && (direction - last + 8) % 8 === 4;

/** Ein Wahrzeichen, `steps` Schritte von `from`: { direction, steps, x, y, z } – oder nichts. */
async function landmark(dimension, from, steps, last, search) {
  for (search.rolls = 0; goes(search); search.rolls++) {
    await wait(1);
    const direction = Math.floor(Math.random() * 8), far = Math.floor(between(steps) / 10) * 10, to = step(from, direction, far);
    if (returns(direction, last) || wet(dimension, to)) continue;
    const land = await look(dimension, around(to), () => landAt(dimension, to), search);
    if (land) return { direction, steps: far, ...land };
  }
  return undefined;
}
/** Der Schatz, `steps` Schritte vom letzten Wahrzeichen, in einer der vier Hauptrichtungen: Das Land ringsum wird nur einmal geladen und dann jede Stelle angesehen. */
async function hoard(dimension, from, [low, high], last, search) {
  const spots = [0, 2, 4, 6].filter(direction => !returns(direction, last)).flatMap(direction => Array.from({ length: high - low + 1 }, (_, i) => ({ direction, steps: low + i })));
  const see = () => {
    for (const spot of spots.sort(() => Math.random() - 0.5)) {
      const land = landAt(dimension, step(from, spot.direction, spot.steps));
      if (land) return { ...spot, ...land };
    }
    return undefined;
  };
  return (await look(dimension, around(from, high + 9), see, search)) ?? look(dimension, around(from, high + 9), see, search);
}

/** Legt die Jagd von `start` aus fest – oder nichts, wenn sich kein Weg findet. */
export async function create(dimension, start) {
  const clues = [], marks = [...MARKS], search = { rolls: 0, looks: 0, until: system.currentTick + LONGEST };
  let from = { x: Math.floor(start.x), z: Math.floor(start.z) }, last;
  for (const [i, steps] of STEPS.entries()) {
    const treasure = i === 2, land = await (treasure ? hoard : landmark)(dimension, from, steps, last, search);
    if (!land) return undefined;
    clues.push({ mark: treasure ? TREASURE : marks.splice(Math.floor(Math.random() * marks.length), 1)[0], ...(treasure ? { sign: "x" } : {}), verse: Math.floor(Math.random() * 2), ...land });
    [from, last] = [land, land.direction];
  }
  return { start: { x: Math.floor(start.x), z: Math.floor(start.z) }, clues, found: 0 };
}

// ------------------------------------------------------------------------------------------------------------------ Die Orte entstehen
/** Was noch zu bauen ist: [{ mark, sign, x, y, z }] (sign „x“: der Schatz liegt unter einem X, sonst unter einem Ring) – geht die Welt mittendrin zu, wird beim nächsten Mal weitergebaut. */
const sites = book("kaw:riddles", () => ({ v: 1, open: [] }));
let busy = false;
export async function construct() {
  if (busy) return;
  busy = true;
  try {
    const dimension = world.getDimension(OVER);
    while (sites.data.open.length) {
      const [site] = sites.data.open;
      const wait = await withLoaded(dimension, around(site), () => build(dimension, site), "raetsel").then(() => false, error => error instanceof NotNow || void report("Wahrzeichen", error));
      if (wait) return;                                    // (dort lädt gerade nichts: In zehn Sekunden noch einmal, sonst fehlte es für immer)
      sites.data.open.shift();
      sites.touch();
    }
  } finally {
    busy = false;
  }
}
every(200, () => void (sites.data.open.length && construct()), "Wahrzeichen");

const REPLACEABLE = /^minecraft:(air|short_grass|tall_grass|fern|large_fern|snow_layer|dandelion|poppy|vine|deadbush|bush|firefly_bush|leaf_litter|wildflowers|pink_petals|short_dry_grass|tall_dry_grass|blue_orchid|allium|azure_bluet|(red|orange|white|pink)_tulip|oxeye_daisy|cornflower|lily_of_the_valley|sunflower|lilac|rose_bush|peony|brown_mushroom|red_mushroom|web|sweet_berry_bush)$|_leaves$/;
const free = block => !!block && (REPLACEABLE.test(block.typeId) || block.isAir);
const SIDES = [{ x: 1, z: 0, stair: 0, axis: "x" }, { x: -1, z: 0, stair: 1, axis: "x" }, { x: 0, z: 1, stair: 2, axis: "z" }, { x: 0, z: -1, stair: 3, axis: "z" }];
const back = side => SIDES[SIDES.indexOf(side) ^ 1];

/** Setzt Blöcke um einen Ort herum: `put(dx, dy, dz, Block, Zustände)`; dy 0 ist der Boden, 1 das, was darauf steht. */
function mason(dimension, site) {
  const floor = (ground(dimension, site.x, site.z)?.y ?? site.y) - 1;
  const at = (dx, dy, dz) => dimension.getBlock({ x: site.x + dx, y: floor + dy, z: site.z + dz });
  const put = (dx, dy, dz, id, states) => at(dx, dy, dz)?.setPermutation(BlockPermutation.resolve(`${id.includes(":") ? "" : "minecraft:"}${id}`, states));
  return {
    at, put,
    /** Macht Platz: Gras, Blumen, Schnee und Laub fort. */
    clear(radius, height) {
      for (let dy = 1; dy <= height; dy++) for (let dx = -radius; dx <= radius; dx++) for (let dz = -radius; dz <= radius; dz++) {
        const block = at(dx, dy, dz);
        if (block && !block.isAir && REPLACEABLE.test(block.typeId)) block.setType("minecraft:air");
      }
    },
    /** Der Boden unter einem Bauteil reicht bis hinab (keine schwebenden Steine an Hängen). */
    footing(dx, dy, dz, id) {
      for (let i = 1; i <= 4 && (free(at(dx, dy - i, dz)) || at(dx, dy - i, dz)?.isLiquid); i++) put(dx, dy - i, dz, id);
    },
  };
}

const STONES = ["cobblestone", "mossy_cobblestone", "cobblestone", "stone"], STAIRS = ["stone_stairs", "mossy_cobblestone_stairs", "normal_stone_stairs"], SLABS = ["cobblestone_slab", "mossy_cobblestone_slab", "normal_stone_slab"];
const BOTTOM = { "minecraft:vertical_half": "bottom" };
const BUILD = {
  /** Steinmann: ein Kegel aus Bruch- und Moossteinen; obenauf der Rätselstein und ein schmaler Stein als Spitze, ringsum ein paar Kiesel. */
  cairn({ at, put, clear, footing }) {
    clear(3, 5);
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) {
      const corner = dx && dz;
      if (corner && chance(0.25)) continue;
      footing(dx, 1, dz, "cobblestone");
      if (corner) put(dx, 1, dz, pick(SLABS), BOTTOM);
      else put(dx, 1, dz, pick(STONES));
    }
    put(0, 2, 0, pick(STONES));
    for (const side of SIDES) {
      if (chance(0.75)) {
        footing(side.x * 2, 1, side.z * 2, "cobblestone");
        put(side.x * 2, 1, side.z * 2, pick(STAIRS), { weirdo_direction: back(side).stair });
      }
      if (chance(0.75)) put(side.x, 2, side.z, pick(STAIRS), { weirdo_direction: back(side).stair });
    }
    put(0, 3, 0, STONE);
    put(0, 4, 0, chance(0.5) ? "cobblestone_wall" : "mossy_cobblestone_wall");
    for (let i = 0; i < 3; i++) {
      const dx = Math.round(rand(-3, 3)), dz = Math.round(rand(-3, 3));
      if (Math.max(Math.abs(dx), Math.abs(dz)) > 2 && at(dx, 1, dz)?.isAir && isFirm(at(dx, 0, dz))) put(dx, 1, dz, "stone_button", { facing_direction: 1 });
    }
  },
  /** Steinkreis: acht graue Steine im Ring, manche bemoost, in der Mitte der Rätselstein. */
  stone_circle({ put, clear, footing }) {
    clear(5, 4);
    for (let k = 0; k < 8; k++) {
      const a = (k * 45 + 22.5) * Math.PI / 180, dx = Math.round(Math.cos(a) * 4), dz = Math.round(Math.sin(a) * 4), height = chance(0.5) ? 2 : 3;
      footing(dx, 1, dz, "stone");
      for (let dy = 1; dy <= height; dy++) put(dx, dy, dz, pick(["mossy_stone_bricks", "andesite", "andesite", "stone", "stone", "stone"]));
    }
    footing(0, 1, 0, "stone");
    put(0, 1, 0, STONE);
    for (const dz of [-1, 1]) {
      footing(0, 1, dz, "stone");
      put(0, 1, dz, "normal_stone_slab", BOTTOM);
    }
  },
  /** Toter Baum: ein kahler, grauer Stamm mit verdorrten Ästen, an seinem Fuß zwischen den Wurzeln der Rätselstein, ringsum dürrer Boden. */
  dead_tree({ at, put, clear, footing }) {
    clear(4, 12);
    const height = 6 + Math.floor(Math.random() * 2), face = pick(SIDES), [left, right] = SIDES.filter(side => side.axis !== face.axis).sort(() => Math.random() - 0.5), behind = back(face);
    const wood = (side, far, up, axis = side.axis) => put(side.x * far, up, side.z * far, "acacia_wood", { pillar_axis: axis });
    const twigs = (side, far, up, count) => {
      for (let i = 0; i < count; i++) put(side.x * far, up + i, side.z * far, "dark_oak_fence");
    };
    footing(0, 1, 0, "dirt");
    put(0, 0, 0, "coarse_dirt");
    for (let dy = 1; dy <= height; dy++) put(0, dy, 0, "acacia_log", { pillar_axis: "y" });
    for (const side of [right, behind, left]) {
      footing(side.x, 1, side.z, "dirt");
      if (side === left && chance(0.5)) put(side.x, 1, side.z, "mangrove_roots");
      else wood(side, 1, 1);
    }
    footing(face.x, 1, face.z, "dirt");
    put(face.x, 1, face.z, STONE);
    // unten ein Ast, der erst hinaus- und dann hinaufwächst; in der Mitte ein langer; oben ein schräger und ganz oben einer nach vorn, über dem Stein
    wood(right, 1, height - 3);
    wood(right, 2, height - 3);
    wood(right, 2, height - 2, "y");
    twigs(right, 2, height - 1, 2);
    const reach = 2 + Math.floor(Math.random() * 2);
    for (let i = 1; i <= reach; i++) wood(left, i, height - 2);
    if (chance(0.5)) twigs(left, reach, height - 1, 1);
    else put(left.x * reach, height - 1, left.z * reach, "mangrove_roots");
    wood(behind, 1, height - 1);
    wood(behind, 2, height);
    twigs(behind, 2, height + 1, 1 + Math.floor(Math.random() * 2));
    wood(face, 1, height);
    wood(face, 2, height);
    twigs(face, 2, height + 1, 1 + Math.floor(Math.random() * 2));
    twigs(face, 0, height + 1, 2);
    for (let i = 0; i < 9; i++) {
      const dx = Math.round(rand(-2, 2)), dz = Math.round(rand(-2, 2)), soil = at(dx, 0, dz);
      if (/grass_block|:dirt$|podzol/.test(soil?.typeId ?? "")) put(dx, 0, dz, chance(0.33) ? "dirt_with_roots" : "coarse_dirt");
      if (i > 6 && at(dx, 1, dz)?.isAir && /dirt/.test(at(dx, 0, dz)?.typeId ?? "")) put(dx, 1, dz, "deadbush");
    }
  },
  /** Weglaterne: ein Pfahl mit einem Arm, an dem eine Laterne hängt; davor der Rätselstein und ein paar Blumen. */
  lantern({ at, put, clear, footing }) {
    clear(2, 6);
    const arm = pick(SIDES), front = pick(SIDES.filter(side => side.axis !== arm.axis)), behind = back(front);
    footing(0, 1, 0, "cobblestone");
    put(0, 0, 0, "cobblestone");
    for (const side of SIDES) if (chance(0.66)) put(side.x, 0, side.z, chance(0.5) ? "mossy_cobblestone" : "cobblestone");
    for (let dy = 1; dy <= 4; dy++) put(0, dy, 0, "stripped_spruce_log", { pillar_axis: "y" });
    put(arm.x, 4, arm.z, "stripped_spruce_log", { pillar_axis: arm.axis });
    put(0, 5, 0, "dark_oak_slab", BOTTOM);                          // obenauf ein Brett als Kappe gegen den Regen
    put(arm.x, 3, arm.z, "lantern", { hanging: true });
    footing(front.x, 1, front.z, "dirt");
    put(front.x, 1, front.z, STONE);
    for (const [dx, dz] of [[front.x + arm.x, front.z + arm.z], [front.x - arm.x, front.z - arm.z], [behind.x - arm.x, behind.z - arm.z], [front.x * 2, front.z * 2]]) {
      if (at(dx, 1, dz)?.isAir && /grass_block|dirt$|podzol/.test(at(dx, 0, dz)?.typeId ?? "")) put(dx, 1, dz, pick(["poppy", "dandelion", "cornflower", "oxeye_daisy"]));
    }
  },
  /** Der Schatz: eine Truhe zwei Spaten tief unter einem X aus grober Erde. */
  treasure({ at, put, clear }, { sign }) {
    clear(1, 2);
    for (const [dx, dy, dz] of [[0, -3, 0], [1, -2, 0], [-1, -2, 0], [0, -2, 1], [0, -2, -1], [0, -1, 0]]) if (free(at(dx, dy, dz)) || at(dx, dy, dz)?.isLiquid || !dx && !dz) put(dx, dy, dz, "dirt");
    put(0, -2, 0, "chest", { "minecraft:cardinal_direction": pick(["north", "south", "east", "west"]) });
    const tables = world.getLootTableManager(), table = tables.getLootTable("riddle/treasure"), { container } = at(0, -2, 0).getComponent("minecraft:inventory");
    const slots = Array.from({ length: container.size }, (_, i) => i).sort(() => Math.random() - 0.5);
    for (const stack of (table && tables.generateLootFromTable(table)) ?? []) if (slots.length) container.setItem(slots.pop(), stack);
    if (sign === "x") for (const [dx, dz] of [[0, 0], [1, 1], [-1, 1], [1, -1], [-1, -1]]) put(dx, 0, dz, "coarse_dirt");
    else {
      put(0, 0, 0, "grass_block");
      for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) if (dx || dz) put(dx, 0, dz, "coarse_dirt");
    }
  },
};
/** Baut einen Ort auf den Boden, wie er dort ist (das Gebiet muss geladen sein). */
export function build(dimension, site) {
  BUILD[site.mark](mason(dimension, site), site);
}

// ------------------------------------------------------------------------------------------------------------------ Die Karte lesen
const SLOTS = ["Mainhand", "Offhand"];
export function mapOf(player) {
  const gear = player.getComponent("minecraft:equippable");
  for (const name of SLOTS) {
    const slot = gear?.getEquipmentSlot(name);
    if (slot?.hasItem() && slot.typeId === MAP) return slot;
  }
  return undefined;
}
export function huntOf(stack) {
  const text = stack.getDynamicProperty(STATE);
  return typeof text === "string" ? JSON.parse(text) : undefined;
}
function store(slot, hunt) {
  slot.setDynamicProperty(STATE, JSON.stringify(hunt));
  const solved = hunt.found >= hunt.clues.length;
  slot.setLore([{ rawtext: [{ text: solved ? "§r§a" : "§r§6" }, solved ? t("item.kingdomsatwar.riddle_map.solved") : t("item.kingdomsatwar.riddle_map.progress", hunt.found + 1, hunt.clues.length)] }]);
}

/** Wer gerade eine Karte liest (das Land in der Ferne lädt noch). */
const reading = new Set();
/** Liest die Karte; gibt { hunt, now: der eben gelöste Hinweis } zurück oder nichts, wenn sie stumm bleibt. */
export async function read(player) {
  let slot = mapOf(player);
  if (!slot) return undefined;
  let hunt = huntOf(slot);
  if (!hunt) {
    if (player.dimension.id !== OVER) return void actionbar(player, "§7", t("message.kingdomsatwar.riddle.overworld"));
    soundTo(player, "SoundEvents.BOOK_PAGE_TURN", { volume: 1, pitch: 0.8 });
    actionbar(player, "§6", t("kaw.riddle.waking"));
    const again = system.runInterval(() => player.isValid && actionbar(player, "§6", t("kaw.riddle.waking")), 30);
    try {
      hunt = await create(player.dimension, player.location);
    } finally {
      system.clearRun(again);
    }
    slot = player.isValid && mapOf(player);
    if (!slot || huntOf(slot)) return undefined;
    if (!hunt) return void actionbar(player, "§7", t("message.kingdomsatwar.riddle.faded"));
    store(slot, hunt);
    sites.data.open.push(...hunt.clues.map(({ mark, sign, x, y, z }) => ({ mark, sign, x, y, z })));
    sites.touch();
    construct();
    soundTo(player, "SoundEvents.BOOK_PAGE_TURN", { volume: 1, pitch: 1.1 });
    return { hunt };
  }
  const clue = hunt.clues[hunt.found];
  if (!clue || player.dimension.id !== OVER || flat(player.location, { x: clue.x + 0.5, z: clue.z + 0.5 }) > (clue.mark === TREASURE ? REACH_TREASURE : REACH)) return { hunt };
  const now = hunt.found++;
  store(slot, hunt);
  const { x, y, z } = player.location;
  soundTo(player, "SoundEvents.AMETHYST_BLOCK_CHIME", { volume: 1, pitch: 1.2 });
  soundTo(player, "SoundEvents.BOOK_PAGE_TURN", { volume: 1, pitch: 1.1 });
  particle(player.dimension, "enchant", { x, y: y + 1.2, z }, { count: 24, spread: { x: 0.5, y: 0.6, z: 0.5 }, speed: 0.6 });
  actionbar(player, "§6", t(`message.kingdomsatwar.riddle.${clue.mark === TREASURE ? "dig" : "found"}`));
  if (clue.mark === TREASURE) emit("feat", { player, id: "adventure/riddle_treasure" });
  return { hunt, now };
}

// ------------------------------------------------------------------------------------------------------------------ Das Blatt
/** Texte der Java-Mod; eigene stehen für die Weglaterne da (dort heißt sie noch nach dem alten Wegkreuz) und für einen Schatz unter einem Ring. */
const words = (kind, { mark, sign }, verse) => {
  const own = mark === "lantern" || mark === TREASURE && !sign && kind === "verse";
  return t(`${own ? "kaw.riddle" : "riddle.kingdomsatwar"}.${kind}.${mark}${verse === undefined ? "" : `.${verse}`}`);
};
function verse(hunt, i) {
  const clue = hunt.clues[i], direction = t(`riddle.kingdomsatwar.dir.${clue.direction}`);
  const way = i ? t("riddle.kingdomsatwar.way.next", words("from", hunt.clues[i - 1]), clue.steps, direction) : t("riddle.kingdomsatwar.way.first", clue.steps, direction);
  return join(way, " ", words("verse", clue, clue.verse));
}
const NUMERALS = ["I", "II", "III"];
/** „Entrollt etwa 40 Blöcke im Süden“ – Zahlen von Koordinaten bekommt niemand zu sehen. */
function origin(player, { start }) {
  const found = bearing(player.location, start, 12);
  return found.here ? t("kaw.riddle.start.here") : t("kaw.riddle.start", roundish(found.distance), t(`direction.kingdomsatwar.${found.direction}`));
}
export function sheet(player, { hunt, now }) {
  const rows = hunt.clues.map((clue, i) => {
    if (i < hunt.found) return join(`§8${NUMERALS[i]}  ${icons.DONE} `, i === now ? "§a" : "§7", t(`riddle.kingdomsatwar.${i === now ? "found_now" : "found"}`, words("name", clue)), "§r");
    return i === hunt.found ? join(`§c${NUMERALS[i]}  §f`, verse(hunt, i), "§r") : join(`§8${NUMERALS[i]}  `, t("riddle.kingdomsatwar.hidden"), "§r");
  });
  const solved = hunt.found >= hunt.clues.length;
  return lines(...rows.flatMap(row => [row, ""]), ...(solved ? [join("§a", t("riddle.kingdomsatwar.solved"), "§r")] : [
    ...(hunt.found ? [] : [join("§7", origin(player, hunt), "§r")]), join("§7", t("riddle.kingdomsatwar.hint"), "§r"), join("§8", t("kaw.riddle.rose"), "§r"),
  ]));
}
const ROSE = ["north", "south", "west", "east"];
/** Dasselbe Blatt gemalt, wie Java es zeigt (tools/kaw/riddle_ui.py): Hier steht nur, was auf welchen Platz kommt. */
function unrolled(player, { hunt, now }) {
  const cells = [], put = (at, text) => void (cells[at] = { ready: suited(player, join(text)) }), left = hunt.clues.length - hunt.found;
  hunt.clues.slice(0, hunt.found).forEach((clue, i) => put((i === now ? LEAF.now : LEAF.old) + i, t(`riddle.kingdomsatwar.${i === now ? "found_now" : "found"}`, words("name", clue))));
  if (left) put(LEAF.verse + hunt.found, verse(hunt, hunt.found));
  if (left > 1) put(LEAF.hidden + hunt.found, t("riddle.kingdomsatwar.hidden"));
  put(left ? LEAF.hint : LEAF.stamp, t(`riddle.kingdomsatwar.${left ? "hint" : "solved"}`));
  put(LEAF.start, origin(player, hunt));
  ROSE.forEach((side, i) => put(LEAF.rose + i, t(`riddle.kingdomsatwar.compass.${side}`)));
  cells.length = LEAF.count;
  return grid(player, { page: PAGES.riddle, title: t("riddle.kingdomsatwar.title"), cells });
}
export async function open(player) {
  if (reading.has(player.id) || windowOpen(player)) return;
  reading.add(player.id);
  try {
    const found = await read(player);
    if (!found || !player.isValid) return;
    if (drawn(player)) await unrolled(player, found);
    else await list(player, { title: t("riddle.kingdomsatwar.title"), body: sheet(player, found), picture: "textures/kaw/item/riddle_map", entries: [{ text: t("kaw.riddle.close"), icon: "textures/kaw/item/riddle_map", run: () => undefined }] });
  } finally {
    reading.delete(player.id);
  }
}
onUse(guard("Rätselkarte", ({ source, itemStack }) => {
  if (itemStack.typeId === MAP && source.typeId === "minecraft:player") soon(() => source.isValid && open(source), "Rätselkarte");
}));
// Am Rätselstein liest man die Karte auch, wenn man ihn mit ihr antippt
blockPart("kingdomsatwar:riddle_stone", {
  onPlayerInteract({ player }) {
    if (player && mapOf(player)) soon(() => player.isValid && open(player), "Rätselkarte");
  },
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => reading.delete(playerId));
