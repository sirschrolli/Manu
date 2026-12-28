// Was der Markt nimmt und was er zahlt (data/town_goods.js, MARKET): Marktstand und Karawane rechnen damit. Ein Posten sind so viele Stück für so viel
// Bronze; wie beim Handel mit den Dörfern gibt es 70 % davon. Getränke bringen je Stern ein Drittel ihres Preises. Eine Auslage ist eine Liste von Fächern
// { id, n, s: Sterne, l: Beschreibung } – was darin liegt, lässt sich speichern und kommt als derselbe Gegenstand wieder heraus.
import { ItemStack } from "@minecraft/server";
import { plainlyNamed, starsOf, titled } from "../craft/dishes.js";
import { MARKET } from "../data/town_goods.js";

/** So viel vom Preis der Tabelle zahlt der Markt (wie die Händler, core/trade.js). */
const SELL = 0.7;

/** Warengruppen, in der Reihenfolge der Tabelle. */
export const GROUPS = ["grain", "produce", "meat", "fish", "drink", "cloth", "building", "pantry"];
/** [Stück, Bronze, Warengruppe] oder nichts: Das nimmt der Markt nicht. */
export const lotOf = id => MARKET[id];
export const groupOf = id => GROUPS[MARKET[id]?.[2]];
/** Was `n` Stück bringen (Bronze, mit Bruchteilen). */
export const worth = ({ id, n, s }) => (MARKET[id] ? MARKET[id][1] / MARKET[id][0] * n * (s === undefined ? 1 : Math.max(1, s) / 3) * SELL : 0);

/** Das Fach zu einem Stapel aus dem Inventar – nichts, wenn der Markt ihn nicht nimmt (oder etwas Besonderes daran ist, das verloren ginge). */
export function shelfOf(stack) {
  if (!stack || !MARKET[stack.typeId] || !plainlyNamed(stack) || stack.getComponent("minecraft:durability")?.damage || stack.getComponent("minecraft:enchantable")?.getEnchantments().length) return undefined;
  const l = stack.getRawLore(), s = l.length && groupOf(stack.typeId) === "drink" ? starsOf(stack) : undefined;
  return { id: stack.typeId, n: stack.amount, ...(s ? { s } : {}), ...(l.length ? { l } : {}) };
}
export function stackOf({ id, l }, n) {
  const stack = new ItemStack(id, n);
  if (l) stack.setLore(l);
  return titled(stack);                                                             // ein gelungenes Gericht trägt seinen Namen in Farbe
}
export const alike = (a, b) => a.id === b.id && JSON.stringify(a.l) === JSON.stringify(b.l);
const most = id => new ItemStack(id).maxAmount;

/** Alles Verkäufliche, das ein Spieler bei sich hat, gleiche Waren zusammen. */
export function wares(player) {
  const bag = player.getComponent("minecraft:inventory").container, found = [];
  for (let i = 0; i < bag.size; i++) {
    const shelf = shelfOf(bag.getItem(i));
    if (!shelf) continue;
    const known = found.find(one => alike(one, shelf));
    if (known) known.n += shelf.n;
    else found.push(shelf);
  }
  return found;
}
/** Wie viele Stück davon noch in die Auslage mit `size` Fächern passen. */
export const room = (shelves, ware, size) => shelves.reduce((sum, one) => sum + (alike(one, ware) ? most(ware.id) - one.n : 0), 0) + (size - shelves.length) * most(ware.id);
/** Legt `n` Stück einer Ware in die Fächer. */
function fill(shelves, ware, n) {
  const max = most(ware.id);
  for (let rest = n; rest > 0;) {
    let shelf = shelves.find(one => alike(one, ware) && one.n < max);
    if (!shelf) shelves.push((shelf = { ...ware, n: 0 }));
    const some = Math.min(rest, max - shelf.n);
    shelf.n += some;
    rest -= some;
  }
}
/** Ein Trichter reicht ein Stück herein; false: Der Markt nimmt es nicht, oder es ist kein Platz. */
export function restock(shelves, stack, size) {
  const ware = shelfOf(stack);
  if (!ware || room(shelves, ware, size) < 1) return false;
  fill(shelves, ware, 1);
  return true;
}
/** Legt `n` Stück aus dem Inventar in die Auslage; gibt zurück, wie viele es wurden. */
export function layOut(player, shelves, ware, n, size) {
  const bag = player.getComponent("minecraft:inventory").container;
  let left = Math.min(n, room(shelves, ware, size)), moved = 0;
  for (let i = 0; i < bag.size && left > 0; i++) {
    const stack = bag.getItem(i), found = shelfOf(stack);
    if (!found || !alike(found, ware)) continue;
    const some = Math.min(left, stack.amount);
    if (some === stack.amount) bag.setItem(i);
    else {
      stack.amount -= some;
      bag.setItem(i, stack);
    }
    left -= some;
    moved += some;
  }
  fill(shelves, ware, moved);
  return moved;
}
