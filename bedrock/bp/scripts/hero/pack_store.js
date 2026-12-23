// Wo der Inhalt der Rucksäcke liegt. Ein Script kann nicht jeden Gegenstand als Text aufheben (Bannermuster, Bücher, Inhalte von Kisten …), darum hebt
// ihn das Spiel selbst auf: Der Inhalt steckt in einem Wesen mit Fach, und das liegt als Bauwerk in der Welt gespeichert, solange der Rucksack zu ist.
//
// Damit auch ein Absturz nichts verliert und nichts verdoppelt (gemessen mit kill -9): Bauwerke stehen sofort auf der Platte, alles andere – das
// Gepäck des Spielers, Wesen, Blöcke, Eigenschaften der Welt – erst beim nächsten Selbstsichern des Spiels, bis zu einer halben Minute später.
// Nach einem Absturz ist das Gepäck also älter als das neueste Bauwerk. Darum
//   – bekommt jede Änderung eine eigene Fassung („kaw:pack_<Kennung>_<Nummer>“), und die Nummer steht am Rucksack selbst: Sie wird im selben
//     Augenblick gesichert wie das übrige Gepäck, und nach dem Neuladen gilt genau die Fassung, die dazu passt;
//   – bleiben ältere Fassungen (und die eines verbrannten Rucksacks) noch drei Minuten liegen, ehe sie gelöscht werden.
import { StructureSaveMode, system, world } from "@minecraft/server";
import { gameTime } from "../core/clock.js";
import { alive } from "../core/combat.js";
import { book, crashed } from "../core/store.js";
import { every, report } from "../core/time.js";

/** Rucksack -> das Wesen, das offen dasteht, und wie viele Plätze es hat. */
export const KINDS = {
  "kingdomsatwar:backpack": { entity: "kingdomsatwar:open_backpack", size: 27 },
  "kingdomsatwar:large_backpack": { entity: "kingdomsatwar:open_large_backpack", size: 54 },
};
export const OPEN = Object.values(KINDS).map(kind => kind.entity);
/** Eigenschaften am Gegenstand: Kennung, Fassung, belegte Plätze. Das Wesen trägt seine Kennung auch. */
export const ID = "kaw:pack", VERSION = "kaw:pack_version", USED = "kaw:pack_used";
/** So lange bleibt eine überholte Fassung liegen (Ticks): sechsmal so lange, wie das Spiel zum Selbstsichern braucht. */
const KEEP = 3600;
const WHOLE = { includeBlocks: false, includeEntities: true };
const START = "kaw:pack_";
const nameOf = (id, v) => `${START}${id}_${v}`;

// ------------------------------------------------------------------------------------------------ am Gegenstand
export const isPack = stack => !!stack && stack.typeId in KINDS;
export const packId = stack => stack?.getDynamicProperty(ID);
export const usedOf = stack => stack?.getDynamicProperty(USED) ?? 0;
export const stampOf = stack => stack?.getDynamicProperty(VERSION);
/** Gibt einem Rucksack eine Kennung, wenn er noch keine hat oder sein Inhalt längst ausgeschüttet ist (danach zurück an seinen Platz legen). */
export function label(stack) {
  const old = packId(stack);
  if (old && !forgotten(old)) return old;
  const id = `${Date.now().toString(36)}${Math.floor(Math.random() * 1296).toString(36).padStart(2, "0")}`;
  stack.setDynamicProperty(ID, id);
  stack.setDynamicProperty(VERSION, 0);
  stack.setDynamicProperty(USED, undefined);
  return id;
}

// ------------------------------------------------------------------------------------------------ am Wesen
export const idOf = entity => entity.getDynamicProperty(ID);
export const inside = entity => entity.getComponent("minecraft:inventory").container;
export const used = entity => inside(entity).size - inside(entity).emptySlotsCount;

// ------------------------------------------------------------------------------------------------ Fassungen
/** Was dieser Lauf der Welt weiß: Kennung -> { v: die gültige Fassung, top: höchste je vergebene Nummer, kept: [{ v, since }] älteste zuerst } */
const live = new Map();
/** Fassungen, die am Gegenstand nicht nachgetragen werden konnten (er war gerade nirgends zu finden): Kennung -> { v, n: belegte Plätze } */
const loose = book("kaw:packs_loose", () => ({}));
/** Vergessene Rucksäcke, die noch eine Weile liegen: Kennung -> Spielzeit, zu der sie gelöscht werden */
const trash = book("kaw:packs_trash", () => ({}));

function stored(id) {
  return world.structureManager.getWorldStructureIds().filter(name => name.startsWith(`${START}${id}_`)).map(name => Number(name.slice(START.length + id.length + 1))).sort((a, b) => a - b);
}
const remove = (id, v) => v > 0 && world.structureManager.delete(nameOf(id, v));

/** Die Fassung, die zu einem Gegenstand mit dieser Nummer gehört. Im selben Lauf wissen wir es besser als er. */
function known(id, stamp) {
  let own = live.get(id);
  if (own) return own;
  const all = stored(id), wanted = Math.max(stamp ?? -1, loose.data[id]?.v ?? -1);
  // Fehlt genau diese, dann die nächste neuere, sonst die neueste, die es gibt. (0: noch nie etwas hineingelegt, −1: keine Nummer)
  const v = wanted === 0 || all.includes(wanted) ? wanted : (wanted > 0 ? all.find(n => n > wanted) : undefined) ?? all.at(-1) ?? 0;
  if (wanted > 0 && v !== wanted) report("Rucksack", `Fassung ${wanted} von ${id} fehlt, es gilt ${v}`);
  own = { v, top: Math.max(0, wanted, ...all), kept: [{ v, since: -Infinity }], others: all.filter(n => n !== v) };
  live.set(id, own);
  return own;
}
export const current = id => live.get(id)?.v;
/** Nur für Proben: als hätte die Welt neu geladen – was wir im Kopf hatten, ist fort. */
export const restart = () => live.clear();
/** Nur für Proben: welche Fassungen es von ihm gibt. */
export const versions = stored;

/** Löscht, was lange genug überholt ist. */
function prune(id, own) {
  const limit = system.currentTick - KEEP;
  while (own.kept.length > 1 && own.kept[1].since < limit) remove(id, own.kept.shift().v);
}

// ------------------------------------------------------------------------------------------------ sichern
const block = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
const middle = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.1, z: z + 0.5 });
const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;

/** Ein Block, in den niemand sonst auch nur hineinragt – sonst käme er mit ins Bauwerk und später ein zweites Mal heraus (auch ein Gegenstand, der
 *  gerade vorbeifliegt). Spieler nimmt das Spiel nie mit. */
function lonely(entity) {
  const { dimension, location } = entity, here = block(location), { max } = dimension.heightRange;
  const reaches = (other, { x, y, z }) => {
    const { center, extent } = other.getAABB(), touches = (a, b, half) => Math.abs(a - b - 0.5) < half + 0.75;
    return touches(center.x, x, extent.x) && touches(center.y, y, extent.y) && touches(center.z, z, extent.z);
  };
  const crowded = spot => dimension.getEntities({ location: middle(spot), maxDistance: 16, excludeTypes: ["minecraft:player"] }).some(other => other.id !== entity.id && reaches(other, spot));
  if (!crowded(here)) return here;
  for (let y = max - 2; y > here.y; y--) if (!crowded({ ...here, y })) return { ...here, y };
  return here;
}

/** Sichert den Inhalt dieses Wesens als neue Fassung. `false`: Es ging nicht (nicht geladen) – alles bleibt, wie es ist. */
export function store(entity) {
  const id = idOf(entity), own = known(id), v = own.top + 1;
  const home = { ...entity.location }, spot = lonely(entity), moved = !same(spot, block(home));
  try {
    if (moved) entity.teleport(middle(spot));
    world.structureManager.createFromWorld(nameOf(id, v), entity.dimension, spot, spot, { ...WHOLE, saveMode: StructureSaveMode.World });
  } catch (error) {
    report("Rucksack sichern", error);
    return false;
  } finally {
    if (moved && entity.isValid) entity.teleport(home);
  }
  own.top = own.v = v;
  own.kept.push({ v, since: system.currentTick });
  prune(id, own);
  return true;
}

/** Stellt den Rucksack mit dem Inhalt an diesen Ort, der zu seiner Nummer gehört. */
export function bring(id, stamp, type, dimension, at) {
  const own = known(id, stamp);
  let entity;
  if (own.v > 0) {
    const around = () => dimension.getEntities({ location: at, maxDistance: 12, excludeTypes: ["minecraft:player"] }), before = new Set(around().map(found => found.id));
    world.structureManager.place(nameOf(id, own.v), dimension, block(at), WHOLE);
    for (const found of around()) {
      if (before.has(found.id)) continue;
      if (!entity && OPEN.includes(found.typeId) && idOf(found) === id) entity = found;
      else found.remove();                                   // geriet beim Sichern mit hinein: Es gibt es längst
    }
    if (!entity) throw new Error(`Rucksack ${id} (Fassung ${own.v}) kam nicht heraus`);
    if (entity.typeId !== type) entity = larger(entity, type);
    entity.teleport(at);
  } else {
    entity = dimension.spawnEntity(type, at);
    entity.setDynamicProperty(ID, id);
  }
  // Er steht da: Fassungen aus einem früheren Lauf, die zu keinem Gepäck mehr gehören, können weg
  for (const v of own.others.splice(0)) remove(id, v);
  return entity;
}

/** Der Rucksack ist inzwischen ein großer (oder umgekehrt): alles umpacken, Stück für Stück und ohne es anzufassen. */
function larger(old, type) {
  const entity = old.dimension.spawnEntity(type, old.location), from = inside(old), to = inside(entity);
  entity.setDynamicProperty(ID, idOf(old));
  for (let slot = 0; slot < from.size; slot++) {
    if (!from.getItem(slot)) continue;
    if (slot < to.size) from.moveItem(slot, slot, to);
    else if (from.transferItem(slot, to)) old.dimension.spawnItem(from.getItem(slot), old.location);
  }
  old.remove();
  return entity;
}

/** Merkt sich, dass der Gegenstand seine Nummer (noch) nicht bekam – oder, ohne `v`, dass er sie jetzt hat. */
export function owe(id, v, n) {
  if (!v && !loose.data[id]) return;
  if (v) loose.data[id] = { v, n };
  else delete loose.data[id];
  loose.touch();
  loose.save();
}
export const owed = id => loose.data[id];

// ------------------------------------------------------------------------------------------------ vergessen
/** Vergisst einen Rucksack samt Inhalt – erst nach einer Weile wirklich: Stürzt das Spiel gleich ab, gibt es ihn noch. */
export function forgetPack(id) {
  live.delete(id);
  owe(id);
  gone.add(id);
  trash.data[id] = gameTime() + KEEP;
  trash.touch();
}
/** In diesem Lauf vergessen */
const gone = new Set();
/** Ist sein Inhalt ausgeschüttet? Nach einem Absturz gilt das nicht mehr: Dann ist der Gegenstand vielleicht älter als sein Ende. */
export const forgotten = id => gone.has(id) || !crashed() && id in trash.data;
every(1200, () => {
  const now = gameTime();
  for (const [id, until] of Object.entries(trash.data)) {
    if (until > now) continue;
    if (!live.has(id)) for (const v of stored(id)) remove(id, v);
    delete trash.data[id];
    trash.touch();
  }
  for (const [id, own] of live) prune(id, own);
}, "Alte Rucksäcke");

/** Schüttet alles aus, was darin ist: Der Rucksack selbst ist verbrannt. Gibt zurück, wie viele Plätze belegt waren. */
export function spill(id, stamp, dimension, at) {
  const entity = bring(id, stamp, OPEN[1], dimension, at), bag = inside(entity);
  let n = 0;
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!stack) continue;
    dimension.spawnItem(stack, at);                 // eine Kopie behält alles, auch den Inhalt einer Kiste und die Seiten eines Buchs (gemessen)
    n++;
  }
  entity.remove();
  forgetPack(id);
  return n;
}

/** Ein Wesen, das niemand offen hat (nach einem Absturz oder wenn die Welt zuging, während er offen stand): Alles darin steht längst in einer
 *  Fassung. Nur wenn es gar keine gibt, retten wir den Inhalt. Gibt zurück, ob das Wesen weg kann. */
export function stray(entity) {
  const id = idOf(entity);
  if (!id || !alive(entity) || forgotten(id) || live.has(id) || stored(id).length || !used(entity)) return true;
  if (!store(entity)) return false;
  owe(id, current(id), used(entity));
  return true;
}
