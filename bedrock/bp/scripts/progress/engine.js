// Vergeben: Was jemand tut, landet hier – als Ereignis (`happened`), als Zahl (`gauge`) oder als Meldung eines anderen Themas (`grant`).
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { t } from "../core/text.js";
import { catalogue, find, tabOf, title, waiting } from "./catalogue.js";
import { value } from "./meters.js";
import { add, clearSteps, count, done, has, mark, step, steps } from "./store.js";
import { toast } from "./toast.js";

const ANNOUNCE_GAP = 100;
const announced = new Map();

/** Vergibt einen Fortschritt; wahr, wenn er neu ist. */
export function give(player, entry) {
  if (!entry || has(player, entry)) return false;
  mark(player, entry);
  clearSteps(player, entry);
  if (entry.kind !== "a") {
    toast(player, entry);
    announce(player, entry);
  }
  emit("achievement", { player, id: entry.id, frame: entry.frame });
  const tab = tabOf(entry.tab);
  const { group } = entry;
  // die volle Gruppe erreicht ihren Kopf, alle Köpfe zusammen den ganzen Reiter
  if (group && entry !== group.head && group.entries.every(other => has(player, other))) give(player, group.head);
  if (group && entry === group.head && tab.groups.every(other => !other.counts || has(player, other.head))) give(player, tab.complete);
  return true;
}

/** Gruppen, ganze Reiter und Herausforderungen erfahren alle in der Welt (nicht mehr als eine Meldung alle fünf Sekunden). */
function announce(player, entry) {
  if (!["g", "c"].includes(entry.kind) && entry.frame !== "c") return;
  const now = world.getAbsoluteTime();
  if (Math.abs(now - (announced.get(player.id) ?? -Infinity)) < ANNOUNCE_GAP) return;
  announced.set(player.id, now);
  world.sendMessage(t(entry.frame === "c" ? "kaw.progress.told.challenge" : "kaw.progress.told.goal", player.name, { rawtext: [{ text: "§e[" }, title(entry), { text: "]§r" }] }));
}

/** Ein Teil von mehreren (ein Sternbild von allen): Sind alle da, ist der Fortschritt erreicht. */
export function part(player, entry, name) {
  if (!entry || has(player, entry)) return false;
  const fresh = step(player, entry, name);
  if (entry.list.every(wanted => steps(player, entry).includes(wanted))) give(player, entry);
  return fresh;
}

/** Etwas ist geschehen: `kind` wie in tools/kaw/progress.py (s gesehen, h besessen, p betreten …), `id` ist die Kennung dazu. */
export function happened(player, kind, id) {
  for (const entry of waiting(kind, id)) {
    if (has(player, entry)) continue;
    if (entry.kind === kind) give(player, entry);
    else part(player, entry, id);
  }
}

/** Etwas ist noch einmal geschehen und wird gezählt (k besiegt, u gegessen, m abgebaut). */
export function counted(player, kind, id, amount = 1) {
  add(player, `${kind} ${id}`, amount);
  for (const entry of waiting(kind, id)) {
    if (has(player, entry)) continue;
    if (entry.kind !== kind) part(player, entry, id);
    else if (total(player, entry) >= entry.amount) give(player, entry);
  }
}
const total = (player, entry) => entry.list.reduce((sum, id) => sum + count(player, `${entry.kind} ${id}`), 0);

/** Von einem anderen Thema gemeldet: zählt auf der Strichliste und verleiht den Fortschritt dieses Namens (oder einen Schritt davon). */
export function grant(player, id, { amount = 1, step: name } = {}) {
  const entry = find(id);
  if (name !== undefined) return void part(player, entry, name);
  if (amount > 0) add(player, `#${id}`, amount);
  give(player, entry);
  gauge(player, `#${id}`);
}

/** Vergleicht eine Zahl (oder alle) mit den Fortschritten, die auf sie warten. */
export function gauge(player, only) {
  const { meters } = catalogue();
  for (const [name, entries] of only ? [[only, meters.get(only) ?? []]] : meters) {
    const open = entries.filter(entry => !has(player, entry));
    if (!open.length) continue;
    const now = value(player, name);
    for (const entry of open) if (now >= entry.amount) give(player, entry);
  }
}

/** Wie weit ein Fortschritt ist: { now, of } – oder nichts, wenn es nur ganz oder gar nicht gibt. */
export function progress(player, entry) {
  if (has(player, entry)) return { now: 1, of: 1 };
  switch (entry.kind) {
    case "n": return { now: Math.min(entry.amount, Math.floor(value(player, entry.meter))), of: entry.amount };
    case "k": case "u": case "m": return entry.amount > 1 ? { now: Math.min(entry.amount, total(player, entry)), of: entry.amount } : undefined;
    case "g": return { now: entry.group.entries.filter(other => has(player, other)).length, of: entry.group.entries.length };
    case "c": {
      const heads = tabOf(entry.tab).groups.filter(group => group.counts);
      return { now: heads.filter(group => has(player, group.head)).length, of: heads.length };
    }
    case "K": case "T": case "H": case "U": case "P": case "L": case "F": return { now: steps(player, entry).length, of: entry.list.length };
    default: return undefined;
  }
}

/** Was beim ersten Betreten schon gilt (die Wurzeln der Reiter). */
export function begin(player) {
  for (const tab of catalogue().tabs) for (const entry of tab.entries) if (entry.kind === "a") give(player, entry);
}
export { done };
