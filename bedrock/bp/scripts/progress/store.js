// Was ein Spieler schon geschafft hat und wie weit er ist. `done`: erreichte Fortschritte (je sechs Zeichen, siehe catalogue.js); `count`:
// Zähler – „k minecraft:zombie“ besiegt, „u …“ gegessen, „m …“ abgebaut, „#kingdoms/forge“ von anderen Themen gemeldet, sonst eigene
// Zahlen (walked, jump …); `steps`: Teile, die schon da sind; `last`: die zuletzt erreichten.
import { world } from "@minecraft/server";
import { playerBook } from "../core/store.js";

const book = playerBook("kaw:progress", () => ({ v: 1, done: "", count: {}, steps: {}, last: [] }));
const sets = new Map();

export function done(player) {
  let found = sets.get(player.id);
  if (!found) sets.set(player.id, (found = new Set(book.of(player).done.match(/.{6}/g) ?? [])));
  return found;
}
export const has = (player, entry) => done(player).has(entry.mark);

export function mark(player, entry) {
  const mine = book.of(player);
  done(player).add(entry.mark);
  mine.done += entry.mark;
  mine.last = [entry.mark, ...mine.last].slice(0, 12);
  book.touch(player);
}
export const last = player => book.of(player).last;

let tellCount = () => {};
/** `fn(player, zähler, stand)` läuft nach jedem Zählen (engine.js wartet dort auf die nächste Marke); ohne Zähler: Alles beginnt von vorn. */
export const onCount = fn => void (tellCount = fn);

export const count = (player, key) => book.of(player).count[key] ?? 0;
export function add(player, key, amount = 1) {
  const counts = book.of(player).count;
  const now = (counts[key] = Math.round(((counts[key] ?? 0) + amount) * 10) / 10);
  book.touch(player);
  tellCount(player, key, now);
  return now;
}
export function set(player, key, value) {
  book.of(player).count[key] = value;
  book.touch(player);
}

export const steps = (player, entry) => book.of(player).steps[entry.mark] ?? [];
/** Ein Teil ist geschafft; wahr, wenn er neu ist. */
export function step(player, entry, name) {
  const all = book.of(player).steps;
  const mine = (all[entry.mark] ??= []);
  if (mine.includes(name)) return false;
  mine.push(name);
  book.touch(player);
  return true;
}
export function clearSteps(player, entry) {
  delete book.of(player).steps[entry.mark];
}

/** Alles zurück auf Anfang (Proben, Befehl). */
export function reset(player) {
  Object.assign(book.of(player), { done: "", count: {}, steps: {}, last: [] });
  sets.delete(player.id);
  book.touch(player);
  tellCount(player);
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => sets.delete(playerId));
