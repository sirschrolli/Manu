// Der Fallentempel in der Wüste: Fallenplatten, Pfeilwände, Bröckelplatten, Felsenfallen, das Rätsel der Symbolsteine, die Tempeltore und das goldene Idol,
// das den ganzen Tempel weckt. Alles steckt an den Blöcken selbst (bp/blocks/dungeon.patch.json) – so wirkt es auch in selbst gebauten Fallen, mit Platten
// oder Redstone. Die Pendelbeile stehen in pendulum.js, der rollende Felsen in boulder.js.
import { BlockVolume, ItemStack, system } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { hand } from "../core/coins.js";
import { alive } from "../core/combat.js";
import { block } from "../core/components.js";
import { everyoneIn } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { later } from "../core/time.js";
import { shake } from "./collapse.js";
import { dropBoulder } from "./boulder.js";
import { DIRS, dart } from "./darts.js";
import { spin } from "../world/places.js";
import { plays } from "./record.js";

const OWN = "kingdomsatwar:", PLATE = `${OWN}trap_plate`, DARTS = `${OWN}dart_wall`, TILE = `${OWN}brittle_tile`, TRAP = `${OWN}boulder_trap`, DOOR = `${OWN}temple_door`, STONE = `${OWN}symbol_stone`, IDOL = `${OWN}golden_idol`;
/** Reichweite einer Platte, eines Rätsels, des Idols (waagerecht; hinab, hinauf). */
const NEAR = 6, PUZZLE = 8, TEMPLE = { side: 40, down: 8, up: 16 };
const CRACK = 7, RESTORE = 200, REARM = 600, DOOR_STEP = 6, ROWS = 4, IDOL_DELAY = 40;
const state = (b, name) => b.permutation.getState(`kaw:${name}`), put = (b, name, value) => b.setPermutation(b.permutation.withState(`kaw:${name}`, value));
const facingOf = b => b.permutation.getState("minecraft:cardinal_direction") ?? "north";
const over = (at, up = 0.5) => ({ x: at.x + 0.5, y: at.y + up, z: at.z + 0.5 });
const place = b => ({ x: b.location.x, y: b.location.y, z: b.location.z });
const key = (dimension, { x, y, z }) => `${dimension.id} ${x} ${y} ${z}`;
/** Löst dieses Wesen etwas aus (und lässt es sich verletzen)? Niemand im Kreativ- oder Zuschauermodus. */
export const springs = entity => !!entity?.isValid && !!entity.getComponent("minecraft:health") && alive(entity) && (entity.typeId !== "minecraft:player" || plays(entity)) && !entity.getComponent("minecraft:type_family")?.hasTypeFamily("inanimate");
/** Alle Blöcke dieser Arten in einem Kasten (in Scheiben: Auf einmal nimmt das Spiel nur 32 768 Blöcke an). */
function* find(dimension, from, to, types) {
  const deep = to.z - from.z + 1, tall = to.y - from.y + 1, step = Math.max(1, Math.floor(32000 / (deep * tall)));
  for (let x = from.x; x <= to.x; x += step) {
    const volume = new BlockVolume({ ...from, x }, { ...to, x: Math.min(to.x, x + step - 1) });
    for (const at of dimension.getBlocks(volume, { includeTypes: types }, true).getBlockLocationIterator()) {
      const b = dimension.getBlock(at);
      if (b) yield b;
    }
  }
}
const around = (dimension, { x, y, z }, side, down, up, types) => find(dimension, { x: x - side, y: y - down, z: z - side }, { x: x + side, y: y + up, z: z + side }, types);

// ------------------------------------------------------------------------------------------------ Fallenplatten
/** Jemand tritt auf eine Platte: Sie klickt, und alle Pfeilwände und Felsenfallen ringsum lösen aus. */
export function press(b, entity) {
  if (state(b, "pressed") || !springs(entity)) return 0;
  const { dimension } = b, at = place(b);
  put(b, "pressed", true);
  sound(dimension, "STONE_PRESSURE_PLATE_CLICK_ON", over(at, 1), { volume: 0.6, pitch: 0.55 });
  later(20, () => lift(dimension, at), "Fallenplatte");
  let fired = 0;
  for (const other of around(dimension, at, NEAR, 3, 4, [DARTS, TRAP])) {
    if (other.typeId === DARTS) volley(other), fired++;
    else if (release(other, 10)) fired++;
  }
  return fired;
}
function lift(dimension, at) {
  const b = dimension.getBlock(at);
  if (b?.typeId !== PLATE || !state(b, "pressed")) return;
  const stands = dimension.getEntities({ location: over(at, 1), maxDistance: 1.4 }).some(e => springs(e) && Math.abs(e.location.x - at.x - 0.5) < 0.8 && Math.abs(e.location.z - at.z - 0.5) < 0.8 && Math.abs(e.location.y - at.y - 1) < 0.3);
  if (stands) return void later(10, () => lift(dimension, at), "Fallenplatte");
  put(b, "pressed", false);
  sound(dimension, "STONE_PRESSURE_PLATE_CLICK_OFF", over(at, 1), { volume: 0.5, pitch: 0.5 });
}
block(`${OWN}trap_plate`, {
  onStepOn: ({ block: b, entity }) => void press(b, entity),
  // (blieb sie unten, weil die Welt geschlossen wurde, kommt sie so wieder hoch)
  onTick: ({ block: b }) => void (state(b, "pressed") && lift(b.dimension, place(b))),
});

// ------------------------------------------------------------------------------------------------ Pfeilwände
/** Zwei Giftpfeile nebeneinander quer über den Gang. */
export function volley(b) {
  const { dimension } = b, at = place(b), { x: fx, z: fz } = DIRS[facingOf(b)];
  for (const [i, side] of [-0.22, 0.22].entries()) {
    const from = { x: at.x + 0.5 + fx * 0.62 - fz * side, y: at.y + 0.45 + i * 0.08, z: at.z + 0.5 + fz * 0.62 + fx * side };
    dart(dimension, from, { x: fx, z: fz }, { speed: 1.9, spread: 2, poison: true });
    particle(dimension, "smoke", from, { count: 2, spread: 0.02, speed: 0.01 });
  }
  sound(dimension, "DISPENSER_LAUNCH", over(at), { volume: 0.7, pitch: 1.5 });
}
const rises = ({ powerLevel, previousPowerLevel }) => powerLevel > 0 && !(previousPowerLevel > 0);
block(`${OWN}dart_wall`, { onRedstoneUpdate: event => void (rises(event) && volley(event.block)) });

// ------------------------------------------------------------------------------------------------ Bröckelplatten
/** Platten, die gerade brechen oder fort sind (nach einem Neustart räumt der Takt des Blocks auf). */
const broken = new Set();
export function crack(b, entity) {
  if (state(b, "stage") !== "intact" || !springs(entity)) return;
  const { dimension } = b, at = place(b), id = key(dimension, at);
  put(b, "stage", "cracking");
  broken.add(id);
  sound(dimension, "DRIPSTONE_BLOCK_BREAK", over(at, 1), { volume: 0.8, pitch: 0.7 });
  particle(dimension, "block", over(at, 1.02), { block: "minecraft:sandstone", count: 8, spread: { x: 0.3, y: 0, z: 0.3 } });
  later(CRACK, () => drop(dimension, at), "Bröckelplatte");
}
function drop(dimension, at) {
  const b = dimension.getBlock(at);
  if (b?.typeId !== TILE) return void broken.delete(key(dimension, at));
  put(b, "stage", "fallen");
  sound(dimension, "STONE_BREAK", over(at), { pitch: 0.6 });
  sound(dimension, "GRAVEL_BREAK", over(at), { volume: 0.8, pitch: 0.5 });
  particle(dimension, "block", over(at), { block: "minecraft:sandstone", count: 40, spread: { x: 0.32, y: 0.3, z: 0.32 }, speed: 0.05 });
  later(RESTORE, () => mend(dimension, at), "Bröckelplatte");
}
/** Sie liegt wieder da, sobald dort niemand steckt. */
function mend(dimension, at) {
  const b = dimension.getBlock(at), id = key(dimension, at);
  if (b?.typeId !== TILE) return void broken.delete(id);
  const inside = dimension.getEntities({ location: over(at), maxDistance: 2.4 }).some(e => e.getComponent("minecraft:health") && Math.abs(e.location.x - at.x - 0.5) < 0.8 && Math.abs(e.location.z - at.z - 0.5) < 0.8 && e.location.y < at.y + 1 && e.location.y > at.y - 1.8);
  if (inside) return void later(40, () => mend(dimension, at), "Bröckelplatte");
  broken.delete(id);
  put(b, "stage", "intact");
  sound(dimension, "STONE_PLACE", over(at), { volume: 0.6, pitch: 0.6 });
}
block(`${OWN}brittle_tile`, {
  onStepOn: ({ block: b, entity }) => crack(b, entity),
  onTick: ({ block: b }) => void (state(b, "stage") !== "intact" && !broken.has(key(b.dimension, b.location)) && mend(b.dimension, place(b))),
});

// ------------------------------------------------------------------------------------------------ Felsenfallen
const primed = new Set();
/** Löst eine Felsenfalle aus: nach `delay` Ticks fällt ihr Felsen. Ist sie leer oder schon ausgelöst, geschieht nichts. */
export function release(b, delay) {
  if (b?.typeId !== TRAP || state(b, "charge") !== "armed") return false;
  const { dimension } = b, at = place(b), id = key(dimension, at);
  put(b, "charge", "primed");
  primed.add(id);
  sound(dimension, "GRINDSTONE_USE", over(at), { volume: 1.2, pitch: 0.4 });
  sound(dimension, "DEEPSLATE_BREAK", over(at), { pitch: 0.5 });
  particle(dimension, "block", over(at, -0.05), { block: "minecraft:sand", count: 20, spread: { x: 0.6, y: 0, z: 0.6 } });
  later(Math.max(1, delay), () => {
    const now = dimension.getBlock(at);
    if (now?.typeId !== TRAP) return void primed.delete(id);
    const falls = dropBoulder(dimension, at, facingOf(now));
    put(now, "charge", falls ? "empty" : "armed");
    if (falls) later(REARM, () => rearm(dimension, at), "Felsenfalle");
    else primed.delete(id);
  }, "Felsenfalle");
  return true;
}
function rearm(dimension, at) {
  primed.delete(key(dimension, at));
  const b = dimension.getBlock(at);
  if (b?.typeId !== TRAP || state(b, "charge") === "armed") return;
  put(b, "charge", "armed");
  sound(dimension, "STONE_PLACE", over(at), { volume: 0.6, pitch: 0.5 });
}
block(`${OWN}boulder_trap`, {
  onRedstoneUpdate: event => void (rises(event) && release(event.block, 6)),
  onTick: ({ block: b }) => void (state(b, "charge") !== "armed" && !primed.has(key(b.dimension, b.location)) && rearm(b.dimension, place(b))),
});

// ------------------------------------------------------------------------------------------------ Tore
/** Tore, die sich gerade bewegen: Mittelstück unten -> auf (true) oder zu */
const moving = new Map();
/** Die Stücke eines Tors: alle, die zusammenhängen und gleich blicken; das erste ist das Mittelstück unten. */
function pieces(b) {
  const facing = facingOf(b), { dimension } = b, seen = new Set([key(dimension, b.location)]), queue = [place(b)], group = [];
  while (queue.length && group.length < 32) {
    const at = queue.shift(), piece = dimension.getBlock(at);
    if (piece?.typeId !== DOOR || facingOf(piece) !== facing) continue;
    group.push(at);
    for (const [dx, dy, dz] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) {
      const next = { x: at.x + dx, y: at.y + dy, z: at.z + dz }, id = key(dimension, next);
      if (!seen.has(id)) seen.add(id), queue.push(next);
    }
  }
  const is = at => state(dimension.getBlock(at), "column") === 1 && state(dimension.getBlock(at), "row") === 0;
  return group.sort((p, q) => is(q) - is(p));
}
/** Setzt ein Tor in Bewegung; bewegt es sich schon so oder steht es schon so, geschieht nichts. */
export function moveDoor(b, open) {
  const { dimension } = b, [driver] = pieces(b);
  if (!driver) return false;
  const stage = state(dimension.getBlock(driver), "stage"), id = key(dimension, driver), before = moving.get(id);
  if (open ? stage >= ROWS : stage <= 0) return false;
  moving.set(id, open);
  if (before === undefined) later(2, () => stepDoor(dimension, driver), "Tempeltor");
  return true;
}
/** Eine Reihe weiter in den Boden (oder heraus), bis es ganz offen (oder zu) ist. */
function stepDoor(dimension, driver) {
  const b = dimension.getBlock(driver), id = key(dimension, driver);
  if (b?.typeId !== DOOR) return void moving.delete(id);
  const open = moving.get(id) ?? true, next = state(b, "stage") + (open ? 1 : -1);
  if (next < 0 || next > ROWS) return void moving.delete(id);
  for (const at of pieces(b)) {
    const piece = dimension.getBlock(at);
    put(piece, "stage", next);
    if (state(piece, "row") === 0) particle(dimension, "block", over(at, 0.1), { block: "minecraft:sandstone", count: 10, spread: { x: 0.5, y: 0.1, z: 0.5 } });
  }
  sound(dimension, "GRINDSTONE_USE", over(driver, 1.5), { volume: 1.2, pitch: 0.35 });
  sound(dimension, open ? "PISTON_CONTRACT" : "PISTON_EXTEND", over(driver, 1.5), { volume: 0.6, pitch: 0.45 });
  if (next === 0 || next === ROWS) {
    moving.delete(id);
    sound(dimension, "DEEPSLATE_BREAK", over(driver, 1.5), { pitch: 0.5 });
  } else later(DOOR_STEP, () => stepDoor(dimension, driver), "Tempeltor");
}
block(`${OWN}temple_door`, {
  // (blieb es auf halbem Weg stehen, weil die Welt geschlossen wurde, geht es weiter auf)
  onTick({ block: b }) {
    if (state(b, "column") !== 1 || state(b, "row") !== 0 || !(state(b, "stage") % ROWS) || moving.has(key(b.dimension, b.location))) return;
    moveDoor(b, true);
  },
});

// ------------------------------------------------------------------------------------------------ Symbolsteine
const GLYPHS = ["sun", "moon", "star", "eye", "serpent", "scarab"];
/** Ein Zug dreht den Stein zum nächsten Zeichen; stimmen bei einer Rätseltür alle, sinkt sie in den Boden. Gibt zurück, ob sich eine öffnet. */
export function turn(b) {
  if (state(b, "fixed")) return false;
  const { dimension } = b, at = place(b);
  put(b, "glyph", GLYPHS[(GLYPHS.indexOf(state(b, "glyph")) + 1) % GLYPHS.length]);
  sound(dimension, "GRINDSTONE_USE", over(at), { volume: 0.55, pitch: 1.35 });
  sound(dimension, "STONE_BUTTON_CLICK_ON", over(at), { volume: 0.5, pitch: 0.6 });
  let opened = false;
  for (const door of [...around(dimension, at, PUZZLE, PUZZLE, PUZZLE, [DOOR])]) {
    if (state(door, "lock") !== "puzzle" || state(door, "column") !== 1 || state(door, "row") !== 0 || !solved(door) || !moveDoor(door, true)) continue;
    sound(dimension, "AMETHYST_BLOCK_CHIME", over(door), { volume: 1.6, pitch: 0.5 });
    sound(dimension, "BELL_RESONATE", over(door), { volume: 0.7, pitch: 0.8 });
    opened = true;
  }
  return opened;
}
/** Zeigen alle drehbaren Steine bei dieser Tür ihr gesuchtes Zeichen (und gibt es überhaupt welche)? */
function solved(door) {
  const stones = [...around(door.dimension, door.location, PUZZLE, PUZZLE, PUZZLE, [STONE])].filter(b => !state(b, "fixed"));
  return stones.length > 0 && stones.every(b => state(b, "glyph") === state(b, "target"));
}
block(`${OWN}symbol_stone`, { onPlayerInteract: ({ block: b }) => void turn(b) });

/** Die drei Zeichen über dem Treppenbogen und die drei Steine vor der Tür, je von links nach rechts (TrapTemple.java: HINTS, STONES; vom Ursprung aus) */
const SIGNS = [-1, 0, 1].map(x => [x, -4, -7]), STONES = [9, 10, 11].map(x => [x, -7, 19]);
/** Diese Lösung steht in jeder Vorlage: Sie sind alle am selben Ort gebaut */
const CARVED = ["sun", "scarab", "star"];
/** So stehen die drei Steine anfangs: Jeder zeigt das Zeichen eines anderen */
const mixed = goal => goal.map((_, i) => goal[(i + 2) % 3]);
/** Drei verschiedene Zeichen, für jeden Tempel andere: dieselbe Rechnung wie TrapTemple.solution, mit 64 Bit. */
export function solutionAt({ x, y, z }) {
  const at = (BigInt(x) & 0x3ffffffn) << 38n | (BigInt(z) & 0x3ffffffn) << 12n | BigInt(y) & 0xfffn, h = (at * 0x9e3779b97f4a7c15n) & 0xffffffffffffffffn, left = [...GLYPHS];
  return [13n, 29n, 41n].map(shift => left.splice(Number((h >> shift) % BigInt(left.length)), 1)[0]);
}
/** Die drei Zeichen und die drei Steine eines Tempels, wie auch immer er gedreht ist; undefined: Einer davon ist nicht geladen oder fort. */
function riddleOf({ x, y, z, dimension }) {
  for (let q = 0; q < 4; q++) {
    const rows = [SIGNS, STONES].map(row => row.map(([a, b, c]) => {
      const [dx, dz] = spin(a, c, q);
      return dimension.getBlock({ x: x + dx, y: y + b, z: z + dz });
    }));
    if (rows.flat().every(b => b?.typeId === STONE)) return rows;
  }
}
/** Gibt einem Tempel seine eigene Lösung, Zeichen und Steine zugleich – aber nur, solange noch alles so steht, wie es gebaut wurde. false: Noch ist nicht alles geladen. */
export function engrave(place) {
  const rows = riddleOf(place);
  if (!rows) return false;
  const [signs, stones] = rows, is = (row, name, wanted) => row.every((b, i) => state(b, name) === wanted[i]), shown = signs.map(b => state(b, "glyph"));
  if (is(signs, "glyph", CARVED) && is(stones, "target", CARVED) && is(stones, "glyph", mixed(CARVED))) {
    const goal = solutionAt(place), first = mixed(goal);
    signs.forEach((b, i) => b.setPermutation(b.permutation.withState("kaw:glyph", goal[i]).withState("kaw:target", goal[i])));
    stones.forEach((b, i) => b.setPermutation(b.permutation.withState("kaw:glyph", first[i]).withState("kaw:target", goal[i])));
  } else if (!is(stones, "target", shown)) stones.forEach((b, i) => put(b, "target", shown[i]));      // (ein Stück wurde neu gesetzt: Es gilt, was über dem Bogen steht)
  return true;
}
const engraving = new Set();
/** Versucht es, bis alles geladen ist. Der Ort merkt sich, ob es noch aussteht („offen“). */
function prepare(place, tries = 60) {
  const done = engrave(place);
  if (!done && tries > 0) return void later(20, () => prepare(place, tries - 1), "Rätsel des Tempels");
  engraving.delete(place.id);
  if (!done) return;
  place.data.riddle = "eigen";
  place.save();
}
/** Ein Tempel ist eben entstanden (`built`), oder jemand betritt ihn: Hat er seine Lösung schon? Wo vor dieser Fassung schon jemand war, bleibt das Rätsel, wie er es kennt. */
export function welcome({ place, first }, built) {
  if (place?.kind !== "trap_temple" || engraving.has(place.id)) return;
  if (!place.data.riddle && (built || first && place.entry.w.length === 1)) place.data.riddle = "offen";
  if (place.data.riddle !== "offen") return;
  place.save();
  engraving.add(place.id);
  prepare(place);
}
on("place_built", data => welcome(data, true));
on("place_entered", data => welcome(data, false));

// ------------------------------------------------------------------------------------------------ Das goldene Idol
/** Der Tempel erwacht: Er bebt, das Tor hinter einem schließt sich, das Fluchttor geht auf, und der Felsen bricht los. */
export function awaken(dimension, at) {
  sound(dimension, "kingdomsatwar:entity.shattered_king.quake", over(at), { volume: 2, pitch: 0.7 });
  sound(dimension, "DEEPSLATE_BREAK", over(at), { volume: 2, pitch: 0.4 });
  for (let i = 0; i < 6; i++) particle(dimension, "block", over(at, 5), { block: "minecraft:sandstone", count: 30, spread: { x: 5, y: 0.3, z: 5 } });
  for (const player of everyoneIn(dimension.id)) {
    const far = Math.hypot(player.location.x - at.x, player.location.y - at.y, player.location.z - at.z);
    if (far >= 36) continue;
    shake(player, 0.7 * (1 - far / 36), 50);
    actionbar(player, "§6", t("temple.kingdomsatwar.awakens"));
  }
  for (const b of [...around(dimension, at, TEMPLE.side, TEMPLE.down, TEMPLE.up, [DOOR, TRAP])]) {
    if (b.typeId === TRAP) release(b, IDOL_DELAY);
    else if (state(b, "column") === 1 && state(b, "row") === 0) moveDoor(b, state(b, "lock") === "exit");
  }
}
/** Jemand nimmt das Idol in die Hand. (Greifen zwei im selben Augenblick zu, bekommt es der Erste: Beim Zweiten ist dort schon Luft.) */
export function take(b, player) {
  if (b?.typeId !== IDOL) return;
  const { dimension } = b, at = place(b), armed = state(b, "armed");
  b.setType("minecraft:air");
  hand(player, new ItemStack(IDOL));
  sound(dimension, "ARMOR_EQUIP_GOLD", over(at), { volume: 0.8, pitch: 0.8 });
  if (!armed) return;
  emit("feat", { player, id: "adventure/golden_idol" });
  awaken(dimension, at);
}
block(`${OWN}golden_idol`, {
  onPlayerInteract: ({ block: b, player }) => void (player && take(b, player)),
  onPlayerBreak: ({ brokenBlockPermutation, dimension, block: b }) => void (brokenBlockPermutation.getState("kaw:armed") && awaken(dimension, place(b))),
});
export const busy = () => ({ moving: moving.size, broken: broken.size, primed: primed.size, now: system.currentTick });
