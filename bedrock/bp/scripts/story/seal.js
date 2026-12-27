// Der Siegelkreis (wie `world/SealCircle` in Java): Splitter in die Sockel setzen, Runen leuchten lassen und nach dem sechsten der große
// Bruch – Lichtsäulen, Strahlen, Risse, das Siegel zerspringt, das Schattentor steht offen. Hindurchgehen regeln die Bauwerke (Welten).
import { CameraShakeType, EntityComponentTypes, EquipmentSlot, GameMode, WeatherType, world } from "@minecraft/server";
import { answer, emit } from "../core/bus.js";
import { block } from "../core/components.js";
import { everyone } from "../core/everyone.js";
import { line, particle, sound } from "../core/fx.js";
import { actionbar, t, tell } from "../core/text.js";
import { every } from "../core/time.js";
import { add, dist, flat } from "../core/vec.js";
import { ELEMENTS } from "./chapters.js";
import { once } from "./moments.js";
import { reach, seal } from "./state.js";
import { dragonName, update } from "./track.js";

/** Reihenfolge der Monolithen im Uhrzeigersinn, beginnend im Norden. */
export const RING = ["fire", "lightning", "nature", "ice", "water", "earth"];
const RADIUS = 13, HEIGHT = 11;
export const BREAK_TICKS = 340, SHATTER = 220;
const CRACKS = 130, AUDIENCE = 160, STEP = 2;
const LIGHT = {
  fire: { red: 1, green: 0.42, blue: 0.12 }, ice: { red: 0.6, green: 0.9, blue: 1 }, lightning: { red: 1, green: 0.92, blue: 0.35 },
  nature: { red: 0.4, green: 0.95, blue: 0.35 }, earth: { red: 0.8, green: 0.6, blue: 0.35 }, water: { red: 0.25, green: 0.55, blue: 1 },
};
const PLATE = "kingdomsatwar:seal_plate", PORTAL = "kingdomsatwar:shadow_portal", CRACKED = "kingdomsatwar:cracked_sealstone_bricks";
const SOCKET = "kingdomsatwar:seal_socket";
const MARKS = new Set(["kingdomsatwar:seal_rune", "kingdomsatwar:seal_inlay"]);

// ------------------------------------------------------------------------------------------------------------------ Grundriss
const angle = element => (-90 + 60 * RING.indexOf(element)) * Math.PI / 180;
export function monolith(center, element) {
  const a = angle(element);
  return add(center, { x: Math.round(Math.cos(a) * RADIUS), y: 0, z: Math.round(Math.sin(a) * RADIUS) });
}
/** Die Seite des Monolithen, die zur Mitte zeigt. */
function inward(element) {
  const x = -Math.cos(angle(element)), z = -Math.sin(angle(element));
  return Math.abs(x) > Math.abs(z) + 1e-9 ? { x: Math.sign(x), z: 0 } : { x: 0, z: Math.sign(z) };
}
export function socketOf(center, element) {
  const side = inward(element);
  return add(monolith(center, element), { x: side.x, y: 2, z: side.z });
}
export function centerFrom(socket, element) {
  const offset = socketOf({ x: 0, y: 0, z: 0 }, element);
  return { x: socket.x - offset.x, y: socket.y - offset.y, z: socket.z - offset.z };
}
function inlays(center, element) {
  const a = angle(element);
  return Array.from({ length: RADIUS - 6 }, (_, i) => add(center, { x: Math.round(Math.cos(a) * (i + 5)), y: 0, z: Math.round(Math.sin(a) * (i + 5)) }));
}
export const plates = center => Array.from({ length: 25 }, (_, i) => add(center, { x: i % 5 - 2, y: 0, z: Math.floor(i / 5) - 2 }));

// ------------------------------------------------------------------------------------------------------------------ Splitter einsetzen
const overworld = () => world.getDimension("overworld");
const at = (dimension, place) => {
  try {
    return dimension.getBlock(place);
  } catch {
    return undefined;
  }
};
const state = (found, changes) => {
  let permutation = found.permutation;
  for (const [name, value] of Object.entries(changes)) permutation = permutation.withState(name, value);
  found.setPermutation(permutation);
};

/** Lässt Runen, Deckstein und Bodenzeichen eines Elements leuchten (oder erlöschen). */
export function light(center, element, lit = true) {
  const dimension = overworld();
  const foot = monolith(center, element);
  const places = [...inlays(center, element)];
  for (let y = 1; y <= HEIGHT; y++) for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) places.push(add(foot, { x, y, z }));
  for (const place of places) {
    const found = at(dimension, place);
    if (found && MARKS.has(found.typeId) && found.permutation.getState("kaw:lit") !== lit) state(found, { "kaw:lit": lit });
  }
  const socket = at(dimension, socketOf(center, element));
  if (socket?.typeId === SOCKET && socket.permutation.getState("kaw:filled") !== lit) state(socket, { "kaw:filled": lit });
}

const audience = (center, range = AUDIENCE) => overworld().getPlayers().filter(player => dist(player.location, center) < range);

/** Steckt den Splitter in den Sockel; falsch, wenn dort schon einer sitzt. */
export function insert(socket, element, player) {
  if (seal.data.inserted.includes(element)) return false;
  const center = centerFrom(socket, element);
  seal.data.center = center;
  seal.data.inserted.push(element);
  light(center, element);
  awaken(center, socket, element);
  const count = seal.data.inserted.length;
  for (const p of audience(center)) tell(p, "§6", t("message.kingdomsatwar.seal.inserted", dragonName(element), count));
  if (count >= ELEMENTS.length && !seal.data.broken && seal.data.breaking < 0) seal.data.breaking = 0;
  seal.touch();
  if (player) {
    reach(player, "found_circle");
    if (!seal.data.broken) once(player, "first_shard");
    update(player);
  }
  return true;
}

function awaken(center, socket, element) {
  const dimension = overworld();
  const middle = { x: 0.5, y: 0.5, z: 0.5 };
  const top = add(add(monolith(center, element), { x: 0, y: HEIGHT, z: 0 }), middle);
  line(dimension, "minecraft:endrod", top, add(top, { x: 0, y: 30, z: 0 }), 1);
  line(dimension, "kingdomsatwar:effect", add(socket, middle), add(add(center, middle), { x: 0, y: 1, z: 0 }), 0.6, { color: LIGHT[element] });
  sound(dimension, "beacon.activate", socket, { volume: 2, pitch: 0.6 });
  sound(dimension, "resonate.amethyst_block", socket, { volume: 2, pitch: 0.5 });
  sound(dimension, "respawn_anchor.charge", socket, { volume: 1.5, pitch: 0.7 });
}

block("kingdomsatwar:seal_socket", {
  onPlayerInteract({ block: found, player }) {
    if (!player) return;
    const element = found.permutation.getState("kaw:element");
    const slot = player.getComponent(EntityComponentTypes.Equippable).getEquipmentSlot(EquipmentSlot.Mainhand);
    const held = slot.hasItem() ? slot.typeId : "";
    const filled = found.permutation.getState("kaw:filled");
    if (filled || !held.endsWith("_seal_shard")) return actionbar(player, filled ? "§6" : "§7", t(`block.kingdomsatwar.seal_socket.${filled ? "filled" : "empty"}`, dragonName(element)));
    if (held !== `kingdomsatwar:${element}_seal_shard`) return actionbar(player, "§7", t("block.kingdomsatwar.seal_socket.wrong_shard", dragonName(element)));
    if (found.dimension.id !== "minecraft:overworld" || !insert(found.location, element, player)) return;
    if (player.getGameMode() !== GameMode.Creative) {
      if (slot.amount > 1) slot.amount -= 1;
      else slot.setItem(undefined);
    }
  },
  onTick({ block: found }) {
    // ein leises Glimmen: Der Sockel wartet auf seinen Splitter
    const element = found.permutation.getState("kaw:element");
    particle(found.dimension, "kingdomsatwar:effect", add(found.location, { x: 0.5, y: 0.5, z: 0.5 }), { color: LIGHT[element] });
  },
});

// ------------------------------------------------------------------------------------------------------------------ Der Siegelbruch
const shake = (center, strength, ticks) => {
  for (const player of audience(center, 96)) player.camera.addShake({ intensity: Math.min(4, strength * 0.6), duration: ticks / 20, type: CameraShakeType.Rotational });
};

/** Die Siegelplatten werden zum Schattentor (nur, was geladen ist); wahr, wenn es jetzt steht. */
export function openGate(center) {
  const dimension = overworld();
  let open = 0;
  for (const place of plates(center)) {
    const found = at(dimension, place);
    if (!found) continue;
    if ([PLATE, CRACKED, "minecraft:air"].includes(found.typeId)) found.setType(PORTAL);
    if (found.typeId === PORTAL) open++;
  }
  return open === 25;
}

function tickBreak(center, t0) {
  const dimension = overworld();
  const heart = add(center, { x: 0.5, y: 9.5, z: 0.5 });
  const tops = RING.map(element => [element, add(monolith(center, element), { x: 0.5, y: HEIGHT + 1, z: 0.5 })]);
  const now = tick => t0 <= tick && tick < t0 + STEP;
  const each = n => t0 % n < STEP;
  if (now(0)) {
    for (const element of ELEMENTS) light(center, element);
    sound(dimension, "conduit.activate", center, { volume: 4, pitch: 0.5 });
    sound(dimension, "ambient.cave", center, { volume: 4, pitch: 0.6 });
    shake(center, 0.25, 60);
    for (const player of audience(center)) tell(player, "§5", t("message.kingdomsatwar.seal.trembles"));
  }
  if (t0 < 130 && each(6)) {
    // Lichtsäulen aus den Decksteinen, sie wachsen in den Himmel
    const height = Math.min(48, 4 + t0 * 0.8);
    for (const [element, top] of tops) line(dimension, "kingdomsatwar:effect", top, add(top, { x: 0, y: height, z: 0 }), 1.5, { color: LIGHT[element] });
  }
  for (const tick of [40, 70, 100]) if (now(tick)) sound(dimension, "respawn_anchor.charge", center, { volume: 3, pitch: 0.5 + tick / 400 });
  if (now(80)) sound(dimension, "beacon.power", center, { volume: 4, pitch: 0.5 });
  if (t0 >= 80 && t0 < SHATTER && each(6)) {
    // Strahlen von den Monolithen zur Mitte, darüber wächst eine Kugel aus Licht
    const grow = Math.min(1, (t0 - 80) / 30);
    for (const [element, top] of tops) {
      const to = { x: top.x + (heart.x - top.x) * grow, y: top.y + (heart.y - top.y) * grow, z: top.z + (heart.z - top.z) * grow };
      line(dimension, "kingdomsatwar:effect", top, to, 0.9, { color: LIGHT[element] });
    }
    const size = Math.min(1, (t0 - 80) / 120) * 2.5;
    for (let i = 0; i < 14; i++) {
      const a = Math.random() * Math.PI * 2, b = Math.acos(2 * Math.random() - 1);
      particle(dimension, "minecraft:endrod", add(heart, { x: Math.cos(a) * Math.sin(b) * size, y: Math.cos(b) * size, z: Math.sin(a) * Math.sin(b) * size }));
    }
  }
  if (t0 >= CRACKS && t0 < SHATTER) {
    // Das Siegel bekommt Risse: Platte um Platte wird brüchig
    const broken = Math.round((t0 - CRACKS) / (SHATTER - CRACKS) * 24);
    const places = plates(center).map((place, i) => [(i * 7) % 25, place]).sort((a, b) => a[0] - b[0]);
    for (const [, place] of places.slice(0, broken)) {
      const found = at(dimension, place);
      if (found?.typeId !== PLATE) continue;
      found.setType(CRACKED);
      sound(dimension, "dig.deepslate_bricks", place, { volume: 2, pitch: 0.5 + Math.random() * 0.3 });
      particle(dimension, "minecraft:critical_hit_emitter", add(place, { x: 0.5, y: 1.1, z: 0.5 }));
    }
    if (each(20)) shake(center, 0.2 + (t0 - CRACKS) / 300, 25);
    if (each(4)) line(dimension, "minecraft:endrod", heart, add(center, { x: 0.5, y: 1.1, z: 0.5 }), 1.2);
  }
  if (now(SHATTER)) {
    openGate(center);
    const middle = add(center, { x: 0.5, y: 1.5, z: 0.5 });
    for (let i = 0; i < 3; i++) particle(dimension, "minecraft:huge_explosion_emitter", add(middle, { x: i - 1, y: i / 2, z: 1 - i }));
    for (let i = 0; i < 60; i++) particle(dimension, "minecraft:endrod", add(middle, { x: (Math.random() - 0.5) * 6, y: Math.random() * 4, z: (Math.random() - 0.5) * 6 }));
    // Druckwelle aus Licht über den Boden
    for (let r = 3; r <= 18; r += 3) for (let i = 0; i < r * 3; i++) {
      const a = i / (r * 3) * Math.PI * 2;
      particle(dimension, "kingdomsatwar:effect", add(middle, { x: Math.cos(a) * r, y: 0.2, z: Math.sin(a) * r }), { color: { red: 0.75, green: 0.55, blue: 1 } });
    }
    for (const [id, volume, pitch] of [["block.end_portal.spawn", 5, 0.7], ["random.explode", 4, 0.5], ["mob.wither.spawn", 3, 0.6], ["ambient.weather.thunder", 4, 0.8]]) sound(dimension, id, center, { volume, pitch });
    for (const player of audience(center, 96)) player.camera.fade({ fadeColor: { red: 0.95, green: 0.9, blue: 1 }, fadeTime: { fadeInTime: 0.05, holdTime: 0.1, fadeOutTime: 0.9 } });
    shake(center, 1.6, 50);
    dimension.setWeather(WeatherType.Thunder, 6000);
  }
  if (t0 > SHATTER && each(4)) {
    // Schatten quellen aus dem Tor
    for (let i = 0; i < 6; i++) particle(dimension, i % 2 ? "minecraft:large_explosion" : "kingdomsatwar:effect", add(center, { x: 0.5 + (Math.random() - 0.5) * 4.4, y: 1 + Math.random() * 2, z: 0.5 + (Math.random() - 0.5) * 4.4 }), { color: { red: 0.23, green: 0.08, blue: 0.38 } });
  }
  if (t0 > SHATTER && each(40)) sound(dimension, "mob.elderguardian.curse", center, { volume: 2, pitch: 0.5 });
  if (now(SHATTER + 40)) for (const player of audience(center)) tell(player, "§d", t("message.kingdomsatwar.seal.broken"));
}

every(STEP, () => {
  if (seal.data.breaking < 0) return;
  const { center } = seal.data;
  const near = center && at(overworld(), center);
  if (near) tickBreak(center, seal.data.breaking);
  // niemand in der Nähe: Das Siegel bricht still; das Tor steht, sobald jemand hinkommt (siehe unten)
  seal.data.breaking = near ? seal.data.breaking + STEP : BREAK_TICKS;
  if (seal.data.breaking >= BREAK_TICKS) finishBreak();
  seal.touch();
}, "Siegelbruch");

export function finishBreak() {
  Object.assign(seal.data, { breaking: -1, broken: true });
  seal.touch();
  if (seal.data.center) openGate(seal.data.center);
  emit("seal_broken", { center: seal.data.center });
  for (const player of everyone()) update(player);
}

// Brach das Siegel, während niemand dort war, öffnet sich das Tor, wenn jemand in die Nähe kommt
every(60, () => {
  const { broken, center } = seal.data;
  if (!broken || !center) return;
  if (!everyone().some(player => player.dimension.id === "minecraft:overworld" && flat(player.location, center) < 64)) return;
  const found = at(overworld(), center);
  // (auch, wenn beim ersten Mal erst ein Teil der Platten geladen war)
  if (found && (found.typeId !== PORTAL || plates(center).some(place => [PLATE, CRACKED].includes(at(overworld(), place)?.typeId)))) openGate(center);
}, "Schattentor");

// wohin das Schattentor zurückführt (worlds/gates.js)
answer("seal_center", () => seal.data.center ?? undefined);

/** Alles zurück auf Anfang (Befehl, Proben): Runen dunkel, das Siegel wieder ganz. */
export function restore(center) {
  for (const element of ELEMENTS) light(center, element, false);
  for (const [i, place] of plates(center).entries()) {
    const found = at(overworld(), place);
    if (!found) continue;
    found.setType(PLATE);
    state(found, { "kaw:x": i % 5, "kaw:z": Math.floor(i / 5) });
  }
}
