// Wo der Inhalt der Rucksäcke liegt. Ein Script kann nicht jeden Gegenstand als Text aufheben (Bannermuster, Bücher, Inhalte von Kisten …), darum hebt
// ihn das Spiel selbst auf: Der Inhalt steckt in einem Wesen mit Fach, und das liegt als Bauwerk in der Welt gespeichert („kaw:pack_<Kennung>_0/1“),
// solange der Rucksack zu ist. Am Gegenstand steht nur die Kennung.
//
// Verlust und Verdopplung sind ausgeschlossen, solange zwei Regeln gelten: Es wird immer erst neu gesichert und danach das Alte gelöscht (darum zwei
// Namen im Wechsel), und jede Fassung trägt eine Nummer – taucht nach einem Absturz ein vergessenes Wesen auf, gilt nur die neuere Fassung.
import { StructureSaveMode, world } from "@minecraft/server";
import { book } from "../core/store.js";
import { report } from "../core/time.js";

/** Rucksack -> das Wesen, das offen dasteht, und wie viele Plätze es hat. */
export const KINDS = {
  "kingdomsatwar:backpack": { entity: "kingdomsatwar:open_backpack", size: 27 },
  "kingdomsatwar:large_backpack": { entity: "kingdomsatwar:open_large_backpack", size: 54 },
};
export const OPEN = Object.values(KINDS).map(kind => kind.entity);
const ID = "kaw:pack", VERSION = "kaw:pack_version";
const WHOLE = { includeBlocks: false, includeEntities: true };

/** Kennung -> { v: Nummer der Fassung, f: Name des Bauwerks (nichts: leer), n: belegte Plätze } */
const packs = book("kaw:packs", () => ({}));
const entry = id => (packs.data[id] ??= { v: 0, n: 0 });
/** Sofort sichern, nicht erst beim nächsten Rundgang. */
function keep() {
  packs.touch();
  packs.save();
}

export const packId = stack => stack?.getDynamicProperty(ID);
export const isPack = stack => !!stack && stack.typeId in KINDS;
/** Gibt einem Rucksack eine Kennung, wenn er noch keine hat (danach zurück an seinen Platz legen). */
export function label(stack, given) {
  const id = given ?? packId(stack) ?? `${Date.now().toString(36)}${Math.floor(Math.random() * 1296).toString(36).padStart(2, "0")}`;
  stack.setDynamicProperty(ID, id);
  return id;
}
export const idOf = entity => entity.getDynamicProperty(ID);
export const inside = entity => entity.getComponent("minecraft:inventory").container;
export const used = entity => inside(entity).size - inside(entity).emptySlotsCount;
export const usedOf = id => packs.data[id]?.n ?? 0;
export const known = id => !!packs.data[id];

/** Ist dieses Wesen mindestens so neu wie das, was gespeichert ist? */
export const newest = entity => (entity.getDynamicProperty(VERSION) ?? 0) >= (packs.data[idOf(entity)]?.v ?? 0);

const block = ({ x, y, z }) => ({ x: Math.floor(x), y: Math.floor(y), z: Math.floor(z) });
const middle = ({ x, y, z }) => ({ x: x + 0.5, y: y + 0.1, z: z + 0.5 });
const same = (a, b) => a.x === b.x && a.y === b.y && a.z === b.z;

/** Ein Block, in dem niemand sonst steht – sonst käme er mit ins Bauwerk (und später ein zweites Mal heraus). */
function lonely(entity) {
  const { dimension, location } = entity, here = block(location), { max } = dimension.heightRange;
  const crowded = spot => dimension.getEntities({ location: middle(spot), maxDistance: 3 }).some(other => other.id !== entity.id && same(block(other.location), spot));
  if (!crowded(here)) return here;
  for (let y = max - 2; y > here.y; y--) if (!crowded({ ...here, y })) return { ...here, y };
  return here;
}

/** Sichert den Inhalt dieses Wesens. `false`: Es ging nicht (nicht geladen) – dann bleibt das Wesen, wie es ist, und trägt die neueste Fassung. */
export function store(entity) {
  const id = idOf(entity), own = entry(id), { structureManager } = world, before = own.f, n = used(entity);
  own.v += 1;
  entity.setDynamicProperty(VERSION, own.v);
  try {
    if (n) {
      const home = { ...entity.location }, spot = lonely(entity), moved = !same(spot, block(home)), name = `kaw:pack_${id}_${own.v % 2}`;
      if (structureManager.get(name)) structureManager.delete(name);
      if (moved) entity.teleport(middle(spot));
      structureManager.createFromWorld(name, entity.dimension, spot, spot, { ...WHOLE, saveMode: StructureSaveMode.World });
      if (moved) entity.teleport(home);
      own.f = name;
    } else delete own.f;
    own.n = n;
    if (before && before !== own.f) structureManager.delete(before);
    keep();
    return true;
  } catch (error) {
    report("Rucksack sichern", error);
    keep();
    return false;
  }
}

/** Stellt den Rucksack mit seinem Inhalt an diesen Ort. Von jetzt an ist das Wesen die neueste Fassung. */
export function bring(id, type, dimension, at) {
  const own = entry(id), { structureManager } = world;
  let entity;
  if (own.f && structureManager.get(own.f)) {
    const near = () => dimension.getEntities({ location: at, maxDistance: 4, families: ["backpack"] }).filter(found => idOf(found) === id);
    const before = near().map(found => found.id);
    structureManager.place(own.f, dimension, block(at), WHOLE);
    entity = near().find(found => !before.includes(found.id));
    if (!entity) throw new Error(`Rucksack ${id} kam nicht heraus`);
    if (entity.typeId !== type) entity = larger(entity, type);
  } else {
    if (own.f) report("Rucksack", `Das Bauwerk ${own.f} fehlt`);
    entity = dimension.spawnEntity(type, at);
    entity.setDynamicProperty(ID, id);
  }
  own.v += 1;
  entity.setDynamicProperty(VERSION, own.v);
  entity.teleport(at);
  keep();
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

/** Vergisst einen Rucksack samt Inhalt. */
export function forgetPack(id) {
  const own = packs.data[id];
  if (!own) return;
  delete packs.data[id];
  if (own.f) world.structureManager.delete(own.f);
  keep();
}

/** Schüttet alles aus, was darin ist: Der Rucksack selbst ist verbrannt. Gibt zurück, wie viele Plätze belegt waren. */
export function spill(id, dimension, at) {
  if (!usedOf(id)) return void forgetPack(id);
  const entity = bring(id, OPEN[1], dimension, at), bag = inside(entity);
  let n = 0;
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!stack) continue;
    dimension.spawnItem(stack, at);
    n++;
  }
  entity.remove();
  forgetPack(id);
  return n;
}
