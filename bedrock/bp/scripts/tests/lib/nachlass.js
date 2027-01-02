// Der Umzug einer Welt aus einer früheren Fassung: Ein echter Spieler kommt nach dem Update mit derselben Kennung, seinem Gepäck und seinen Eigenschaften
// wieder. Ein simulierter wird vom Server nicht gespeichert und bekommt nach jedem Start eine neue Kennung. Diese Datei gleicht das aus: Die alte Fassung hat
// Gepäck und Eigenschaften in die Welt gelegt (tools/strecke/nachlass/hinterlassen.js); wo in den Daten die alte Kennung steht, liest das Addon hier von Anfang
// an die neue – sie wird vorher ausgerechnet, und das Hilfspaket holt den Spieler genau mit ihr. Beim ersten Blick auf ihn hat er schon alles wieder bei sich.
import { ContainerSlot, Entity, ItemStack, Player, World, world } from "@minecraft/server";

const OWN = "kaw:nachlass", SESSION = 2 ** 32, GAP = 3000;
const fromWorld = World.prototype.getDynamicProperty, fromEntity = Entity.prototype.getDynamicProperty;

/** Eine Eigenschaft der Welt, wie sie wirklich dort steht (große liegen in Stücken). */
export function bare(key) {
  let text, piece;
  for (let i = 0; typeof (piece = fromWorld.call(world, i ? `${key}#${i}` : key)) === "string"; i++) text = (text ?? "") + piece;
  return text;
}
export const left = name => JSON.parse(bare(`${OWN}_${name}`) ?? "null");

let heirs;
/** (Bis der Nächste kommt, verbraucht die Welt selbst Kennungen – für jedes Wesen eine: Darum liegen die der Spieler weit auseinander.)
 *  Wer schon hier gespielt hat: Name -> { old: Kennung damals, id: Kennung jetzt, props, words, tags, barrels } */
export function people() {
  if (heirs) return heirs;
  heirs = {};
  Object.entries(left("spieler") ?? {}).forEach(([name, p], i) => {
    heirs[name] = { ...p, old: p.id, id: String((Math.floor(Number(p.id) / SESSION) - 1) * SESSION + GAP * (i + 1)) };
  });
  return heirs;
}
/** Die alten Kennungen gegen die neuen getauscht. */
export function swap(value) {
  if (typeof value !== "string") return value;
  for (const { old, id } of Object.values(people())) if (value.includes(old)) value = value.split(old).join(id);
  return value;
}

const GEAR = ["Head", "Chest", "Legs", "Feet", "Offhand"];
/** Beschreibt einen Gegenstand wie hinterlassen.js. */
export const word = stack => stack && `${stack.typeId.replace("kingdomsatwar:", "").replace("minecraft:", "~")}*${stack.amount}${stack.nameTag ? `"${stack.nameTag}"` : ""}`;
export const carried = player => {
  const box = player.getComponent("minecraft:inventory").container, gear = player.getComponent("minecraft:equippable"), out = {};
  for (let i = 0; i < box.size; i++) if (box.getItem(i)) out[i] = word(box.getItem(i));
  for (const slot of GEAR) if (gear.getEquipment(slot)) out[slot] = word(gear.getEquipment(slot));
  return out;
};
/** Er bekommt alles zurück, wie es das Spiel mit einem echten Spieler tut. */
function restore(player, heir) {
  heir.back = true;
  for (const [key, value] of Object.entries(heir.props)) player.setDynamicProperty(key, swap(value));
  for (const tag of heir.tags) player.addTag(tag);
  const boxes = heir.barrels.map(at => world.getDimension("overworld").getBlock(at)?.getComponent("minecraft:inventory")?.container);
  const box = player.getComponent("minecraft:inventory").container, gear = player.getComponent("minecraft:equippable");
  for (const key of Object.keys(heir.words)) {
    const n = GEAR.indexOf(key), slot = Number(key), from = n >= 0 || slot >= 27 ? boxes[1] : boxes[0], place = n >= 0 ? 15 + n : slot % 27, stack = from?.getItem(place);
    if (!stack) (heir.lost ??= []).push(`${key} ${heir.words[key]}`);
    else if (n >= 0) gear.setEquipment(key, stack);
    else box.setItem(slot, stack);
    from?.setItem(place);
  }
  heir.found = carried(player);
}

World.prototype.getDynamicProperty = function (key) {
  const value = fromWorld.call(this, key);
  return key.startsWith(OWN) ? value : swap(value);
};
Entity.prototype.getDynamicProperty = function (key) {
  if (this instanceof Player) {
    const heir = people()[this.name];
    if (heir && !heir.back && this.id === heir.id) restore(this, heir);
  }
  return swap(fromEntity.call(this, key));
};
for (const kind of [ItemStack, ContainerSlot]) {
  const plain = kind.prototype.getDynamicProperty;
  kind.prototype.getDynamicProperty = function (key) {
    return swap(plain.call(this, key));
  };
}

/** Was von `before` in `after` fehlt oder anders ist: ruft `lost(pfad, wert)` und `changed(pfad, vorher, nachher)`. */
export function compare(before, after, { lost, changed }, path = "") {
  if (before === null || typeof before !== "object") {
    if (after === undefined) lost(path, before);
    else if (JSON.stringify(before) !== JSON.stringify(after)) changed(path, before, after);
    return;
  }
  if (after === null || typeof after !== "object") return void lost(path, before);
  for (const key of Object.keys(before)) compare(before[key], after[key], { lost, changed }, path ? `${path}.${key}` : key);
}
