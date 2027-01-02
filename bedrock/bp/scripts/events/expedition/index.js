// Die verschollene Expedition (wie ExpeditionTrails und ExpeditionNoteItem in der Java-Mod): In der Truhe des Basislagers liegt Aldrics Kartenblatt. Wer es
// entziffert, hat eine Karte zum nächsten Lager – 170 bis 230 Blöcke weiter, ungefähr in dieselbe Richtung, nie im Wasser. Dort liegen das nächste
// Blatt und die nächsten Seiten seines Tagebuchs; im letzten, dem vierten Lager, sein Fund.
//
// Ein Addon kann keine Karte mit einem Kreuz zeichnen. Darum zeigt das entzifferte Blatt, solange man es in der Hand hält, wo es langgeht: als Stern auf der
// Ortungsleiste und mit Richtung und Entfernung über der Schnellleiste.
import { BlockTypes, BlockVolume, ItemStack, LocationWaypoint, WaypointTexture, world } from "@minecraft/server";
import { on } from "../../core/bus.js";
import { everyone } from "../../core/everyone.js";
import { sound } from "../../core/fx.js";
import { loreLines, relore } from "../../core/lore.js";
import { onUse } from "../../core/press.js";
import { book } from "../../core/store.js";
import { actionbar, join, t } from "../../core/text.js";
import { every, guard, report, soon } from "../../core/time.js";
import { rand, randInt } from "../../core/vec.js";
import { work } from "../../world/build.js";
import { clearTrees, level, Relief } from "../../world/ground.js";
import { vacant } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { CELL } from "../../world/places.js";
import { feat, overworldPlayers } from "../frame.js";
import { overworld, whereTo } from "../land.js";
import { spoken } from "../words.js";
import { CAMPS, RADIUS } from "./camps.js";
import { Site } from "./site.js";

export const NOTE = "kingdomsatwar:expedition_note";
/** So weit ist es zum nächsten Lager; wo sich nichts findet, eine kürzere Etappe (ab SHORT). */
const NEAR = 170, FAR = 230, SHORT = 130, LAST = 4, PAGES = { 2: 2, 3: 2, 4: 3 };
/** Spuren: „x,y,z“ des Basislagers -> { heading, camps: [{ x, y, z }, …] } (das erste ist das Basislager; die anderen kommen nach und nach dazu) */
const trails = book("kaw:expeditions", () => ({}));
const keyOf = ({ x, y, z }) => `${x},${y},${z}`;
export function trailOf(origin) {
  const key = keyOf(origin);
  if (!trails.data[key]) {
    trails.data[key] = { heading: rand(0, Math.PI * 2), camps: [{ x: origin.x, y: origin.y, z: origin.z }] };
    trails.touch();
  }
  return key;
}

// ------------------------------------------------------------------------------------------- Kartenblatt und Tagebuch
loreLines("Kartenblatt", 20, stack => {
  const leg = stack.typeId === NOTE && stack.getDynamicProperty("kaw:leg");
  return leg ? [join("§6", t(`item.kingdomsatwar.expedition_note.leg.${leg}`)), join("§8", t("item.kingdomsatwar.expedition_note.use"))] : [];
});
/** Das Blatt, das von Lager `leg` (1–3) zum nächsten führt. */
export function note(key, leg) {
  const stack = new ItemStack(NOTE);
  stack.setDynamicProperties({ "kaw:trail": key, "kaw:leg": leg });
  return relore(stack);
}
/** Die Seiten seines Tagebuchs aus Lager `n`. */
export function diary(n, player) {
  const stack = new ItemStack("minecraft:writable_book"), title = spoken(`book.kingdomsatwar.expedition.${n}.title`, player);
  const pages = stack.getComponent("minecraft:book");
  pages.setContents(Array.from({ length: PAGES[n] }, (_, i) => t(`book.kingdomsatwar.expedition.${n}.page${i + 1}`)));
  // auf dem Einband haben nur 16 Zeichen Platz; wie das Buch wirklich heißt, steht im Namen des Gegenstands
  pages.signBook(spoken("book.kingdomsatwar.expedition.1.title", player).slice(0, 16), "Aldric Weißdorn");
  stack.nameTag = `§r§f${title}`;
  return stack;
}
function loot(name) {
  try {
    const manager = world.getLootTableManager(), table = manager.getLootTable(`chests/site/${name}`);
    return (table && manager.generateLootFromTable(table)) ?? [];
  } catch (error) {
    report("Beute der Expedition", error);
    return [];
  }
}

// Das erste Blatt: in die Truhe des Basislagers, sobald es steht
function stock(place) {
  if (place.kind !== "expedition" || place.data.note) return;
  const { x0, y0, z0, x1, y1, z1 } = place.box;
  const found = place.dimension.getBlocks(new BlockVolume({ x: x0, y: y0, z: z0 }, { x: x1, y: y1, z: z1 }), { includeTypes: ["minecraft:chest"] }, true);
  for (const at of found.getBlockLocationIterator()) {
    const chest = place.dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
    if (!chest?.addItem || chest.addItem(note(trailOf({ x: place.x, y: place.y, z: place.z }), 1))) continue;
    place.data.note = true;
    place.save();
    return;
  }
}
on("place_built", ({ place }) => stock(place));
on("place_entered", ({ place }) => place && stock(place));

// ------------------------------------------------------------------------------------------- Wo das nächste Lager liegt
/**
 * Stellen in der richtigen Entfernung, die nächstliegende Richtung zuerst, auf den Rändern der Felder von 256 Blöcken: Dort stehen am seltensten Bauwerke
 * (ob dort eins steht oder noch entsteht, weiß world/grid.js: `vacant`).
 */
export function spots(from, heading) {
  const found = [];
  const add = (x, z) => {
    const dx = x - from.x, dz = z - from.z, far = Math.hypot(dx, dz), corner = v => Math.abs(v - Math.round(v / CELL) * CELL);
    // auf den Ecken der Felder stehen Wachtürme
    if (far < SHORT || far > FAR || (corner(x) < 44 && corner(z) < 44)) return;
    const turn = Math.atan2(dz, dx) - heading;
    found.push({ x, z, cost: Math.abs(Math.atan2(Math.sin(turn), Math.cos(turn))) + rand(0, 0.25) + (far < NEAR ? 1 : 0) });
  };
  for (let line = Math.ceil((from.x - FAR) / CELL) * CELL; line <= from.x + FAR; line += CELL) for (let z = -FAR; z <= FAR; z += 12) add(line, Math.round(from.z) + z);
  for (let line = Math.ceil((from.z - FAR) / CELL) * CELL; line <= from.z + FAR; line += CELL) for (let x = -FAR; x <= FAR; x += 12) add(Math.round(from.x) + x, line);
  const best = [];
  for (const spot of found.sort((a, b) => a.cost - b.cost)) {
    // nicht zweimal fast dieselbe Stelle ansehen
    if (!best.some(other => Math.hypot(other.x - spot.x, other.z - spot.z) < 30)) best.push(spot);
    if (best.length >= 14) break;
  }
  return best;
}
/** Eine Scheibe als Grundriss für `level`. */
function disc(r) {
  const rows = [-r];
  for (let z = -r; z <= r; z++) {
    const half = Math.floor(Math.sqrt((r + 0.5) ** 2 - z * z));
    rows.push(-half, half);
  }
  return rows;
}
const NATURAL_TOP = /grass_block|podzol|mycelium|dirt|moss|mud/;
/** Baut Lager `n` um diese Stelle; das Gebiet ist geladen. Gibt seinen Ort zurück – oder nichts, wo es nicht hinpasst. */
export async function pitch(dimension, spot, n, key, { strict = true } = {}) {
  const r = RADIUS[n], relief = new Relief(dimension), land = relief.survey(spot.x - r, spot.z - r, spot.x + r, spot.z + r, 3);
  if (!land.n || land.none || land.water > (strict ? 0 : 0.3) || land.built > (strict ? 0.04 : 0.3) || land.spread > (strict ? 5 : 14)) return undefined;
  const floor = land.middle, origin = { x: spot.x, y: floor + 1, z: spot.z };
  await work(clearTrees(dimension, spot.x - r - 2, floor - 1, spot.z - r - 2, spot.x + r + 2, floor + 30, spot.z + r + 2, id => !!BlockTypes.get(id)), "Expedition: Roden");
  await work(level(relief, disc(r), spot.x, spot.z, floor, { margin: 5, clear: 8 }), "Expedition: Ebnen");
  const site = new Site(dimension, origin, randInt(0, 3)), soft = NATURAL_TOP.test(relief.at(spot.x, spot.z)?.id ?? "");
  await work(CAMPS[n](site, soft, chest => {
    if (!chest) return;
    if (n < LAST) chest.setItem(13, note(key, n));
    chest.setItem(11, diary(n, everyone()[0]));
    const free = [...Array(27).keys()].filter(slot => slot !== 11 && slot !== 13);
    for (const stack of loot(n === LAST ? "expedition_last" : "expedition")) chest.setItem(free.splice(randInt(0, free.length - 1), 1)[0], stack);
  }), "Expedition: Lager");
  return origin;
}

/** Sucht den Platz für das nächste Lager und schlägt es auf. Läuft schon eine Suche für diese Spur, wartet niemand doppelt. */
const searching = new Map();
export function advance(key, leg) {
  const trail = trails.data[key];
  if (!trail || trail.camps[leg]) return Promise.resolve(trail?.camps[leg]);
  if (!searching.has(key)) searching.set(key, search(key, trail, leg).catch(error => report("Expedition", error)).finally(() => searching.delete(key)));
  return searching.get(key);
}
async function search(key, trail, leg) {
  const from = trail.camps[leg - 1], dimension = overworld(), n = leg + 1;
  if (!from) return undefined;
  const heading = trail.heading + rand(-Math.PI / 6, Math.PI / 6), all = spots(from, heading);
  for (const strict of [true, false]) {
    for (const spot of strict ? all : all.slice(0, 5)) {
      const box = { x0: spot.x - 16, z0: spot.z - 16, x1: spot.x + 16, z1: spot.z + 16 };
      if (!(await work(vacant(dimension, box), "Expedition: Umgebung"))) continue;
      const at = await withLoaded(dimension, box, () => pitch(dimension, spot, n, key, { strict }), "expedition");
      if (!at) continue;
      trail.camps[leg] = at;
      trail.heading = Math.atan2(at.z - from.z, at.x - from.x);
      trails.touch();
      return at;
    }
  }
  return undefined;
}

// ------------------------------------------------------------------------------------------- Entziffern und danach gehen
const held = player => {
  const slot = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Mainhand");
  return slot?.hasItem() && slot.typeId === NOTE ? slot : undefined;
};
/** Er entziffert das Blatt in seiner Hand: Ab jetzt ist es eine Karte. */
export function decipher(player) {
  const slot = held(player), key = slot?.getDynamicProperty("kaw:trail"), leg = slot?.getDynamicProperty("kaw:leg");
  if (!key || !trails.data[key] || player.dimension.id !== "minecraft:overworld") return void actionbar(player, "§7", t("message.kingdomsatwar.expedition.faded"));
  if (!slot.getDynamicProperty("kaw:read")) {
    slot.setDynamicProperty("kaw:read", true);
    slot.nameTag = `§r§6${spoken(`item.kingdomsatwar.map.expedition.${leg + 1}`, player)}`;
    sound(player.dimension, "BOOK_PAGE_TURN", player.location, { volume: 1, pitch: 1 });
    actionbar(player, "§6", t("message.kingdomsatwar.expedition.deciphered"));
    quiet.set(player.id, 6);
  }
  return advance(key, leg);
}
onUse(guard("Kartenblatt", ({ itemStack, source }) => {
  if (itemStack.typeId === NOTE && source.typeId === "minecraft:player") soon(() => source.isValid && decipher(source), "Kartenblatt");
}));

/** Spieler -> der Stern auf seiner Ortungsleiste; Spieler -> so oft schweigt die Zeile noch */
const stars = new Map(), quiet = new Map();
function point(player, camp) {
  const now = stars.get(player.id);
  if (now?.key === (camp && keyOf(camp))) return;
  if (now?.star.isValid) player.locatorBar.removeWaypoint(now.star);
  stars.delete(player.id);
  if (!camp || player.locatorBar.count >= player.locatorBar.maxCount) return;
  const star = new LocationWaypoint({ dimension: overworld(), x: camp.x + 0.5, y: camp.y, z: camp.z + 0.5 }, { textureBoundsList: [{ texture: WaypointTexture.SmallStar, lowerBound: 0 }] }, { red: 0.85, green: 0.25, blue: 0.2 });
  player.locatorBar.addWaypoint(star);
  stars.set(player.id, { key: keyOf(camp), star });
}
every(20, () => {
  if (!Object.keys(trails.data).length) return;
  for (const player of overworldPlayers()) {
    const slot = held(player), leg = slot?.getDynamicProperty("kaw:read") ? slot.getDynamicProperty("kaw:leg") : undefined;
    if (!leg) {
      if (stars.has(player.id)) point(player);
      continue;
    }
    const key = slot.getDynamicProperty("kaw:trail"), camp = trails.data[key]?.camps[leg];
    if (!camp) advance(key, leg);
    point(player, camp);
    const wait = (quiet.get(player.id) ?? 0) - 1;
    quiet.set(player.id, wait);
    if (wait <= 0 && camp) actionbar(player, "§6", t(`item.kingdomsatwar.map.expedition.${leg + 1}`), " §7– ", whereTo(player.location, camp));
  }
  // wer am letzten Lager steht, hat Aldrics letztes Tagebuch gefunden
  for (const { camps } of Object.values(trails.data)) {
    const end = camps[LAST - 1];
    if (end) for (const player of overworldPlayers()) if (Math.hypot(player.location.x - end.x, player.location.z - end.z) < 8 && Math.abs(player.location.y - end.y) < 8) feat(player, "adventure/last_diary");
  }
}, "Expedition");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  stars.delete(playerId);
  quiet.delete(playerId);
});
/** Nur für Proben: vergisst eine Spur. */
export function forgetTrail(key) {
  delete trails.data[key];
  trails.touch();
}
export const trail = key => trails.data[key];
