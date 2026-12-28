// Vergeben: Was jemand tut, landet hier – als Ereignis (`happened`), als Zahl (`gauge`) oder als Meldung eines anderen Themas (`grant`).
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { join, t } from "../core/text.js";
import { catalogue, find, OLDER, tabOf, title, waiting } from "./catalogue.js";
import { asked, value } from "./meters.js";
import { add, clearSteps, count, done, has, mark, onCount, step, steps } from "./store.js";
import { toast } from "./toast.js";

const ANNOUNCE_GAP = 100;
/** Heldenerfahrung bringen (wie in Java) nur die älteren Reiter – die große Sammlung ist zum Sammeln da, sonst machte sie jeden zur Legende – und auch dort nicht,
 *  was ein Thema selbst verleiht: Das feiert, was schon Erfahrung gebracht hat. */
const OWN = new Set(["a", "f", "F"]);
const RANK = { "": "task", g: "goal", c: "challenge" };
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
  emit("achievement", { player, id: entry.id, frame: RANK[entry.frame], xp: OLDER.has(entry.tab) && !OWN.has(entry.kind) });
  const tab = tabOf(entry.tab);
  const { group } = entry;
  // die volle Gruppe erreicht ihren Kopf, alle Köpfe zusammen den ganzen Reiter
  if (group && entry !== group.head && group.entries.every(other => has(player, other))) give(player, group.head);
  if (group && entry === group.head && tab.groups.every(other => !other.counts || has(player, other.head))) give(player, tab.complete);
  return true;
}

/** Im Chat erfahren es alle, wie in Java: aus den älteren Reitern jeden Fortschritt (nur nicht, was einfach und geheim ist), aus der großen Sammlung bloß volle Gruppen und
 *  ganze Reiter, und davon nicht mehr als eine Meldung alle fünf Sekunden. */
function announce(player, entry) {
  if (OLDER.has(entry.tab)) {
    if (entry.hidden && !entry.frame) return;
  } else {
    const now = system.currentTick;
    if (!["g", "c"].includes(entry.kind) || now - (announced.get(player.id) ?? -Infinity) < ANNOUNCE_GAP) return;
    announced.set(player.id, now);
  }
  // („[47] Dev“, wie auf seinem Namensschild: hero/names.js)
  const name = player.nameTag.startsWith("§6[") ? `${player.nameTag.split("\n")[0]}§r` : player.name, color = entry.frame === "c" ? "§5" : "§a";
  world.sendMessage(t(`kaw.progress.told.${RANK[entry.frame]}`, name, join(`${color}[`, title(entry), `${color}]§r`)));
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => announced.delete(playerId));

/** Ein Teil von mehreren (ein Sternbild von allen): Sind alle da, ist der Fortschritt erreicht. */
export function part(player, entry, name) {
  if (!entry || has(player, entry)) return false;
  const fresh = step(player, entry, name);
  if (entry.list.every(wanted => steps(player, entry).includes(wanted))) give(player, entry);
  return fresh;
}

/** Etwas ist geschehen: `kind` wie in tools/kaw/progress.py (s gesehen, h besessen, p betreten …), `id` ist die Kennung dazu. */
export function happened(player, kind, id) {
  if (!player?.isValid) return;                          // er ging eben: Das Spiel meldet noch, was dabei aus seinem Gepäck kam
  for (const entry of waiting(kind, id)) {
    if (has(player, entry)) continue;
    if (entry.kind === kind) give(player, entry);
    else part(player, entry, id);
  }
}

/** Etwas ist noch einmal geschehen und wird gezählt (k besiegt, u gegessen, m abgebaut). */
export function counted(player, kind, id, amount = 1) {
  if (!player?.isValid) return;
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
}

/** Vergleicht eine Zahl mit den Fortschritten, die auf sie warten. */
export function gauge(player, name) {
  const open = (catalogue().meters.get(name) ?? []).filter(entry => !has(player, entry));
  if (!open.length) return;
  const now = value(player, name);
  for (const entry of open) if (now >= entry.amount) give(player, entry);
}
/** Dasselbe mit allen Zahlen, zu denen `test(name)` passt. */
export const gaugeAll = (player, test = () => true) => [...catalogue().meters.keys()].filter(test).forEach(name => gauge(player, name));

// Eigene Zähler: Jeder kennt seine nächste Marke; erst wenn er sie erreicht, wird nachgesehen
const marks = new Map();       // Spieler -> Map(Zähler -> nächste Marke)
onCount((player, name, now) => {
  if (name === undefined) return void marks.delete(player.id);
  const entries = catalogue().meters.get(name);
  if (!entries) return;
  let mine = marks.get(player.id);
  if (!mine) marks.set(player.id, (mine = new Map()));
  let next = mine.get(name);
  if (next === undefined) mine.set(name, (next = entries.reduce((low, entry) => (has(player, entry) ? low : Math.min(low, entry.amount)), Infinity)));
  if (now < next) return;
  mine.delete(name);
  gauge(player, name);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => marks.delete(playerId));

// Was andere Themen führen, wird reihum erfragt: bei jedem Aufruf ein Stück, nach `ROUND` Aufrufen war alles einmal dran
const ROUND = 12;
let names;
export function survey(player, turn) {
  names ??= [...catalogue().meters.keys()].filter(asked);
  for (let i = turn % ROUND; i < names.length; i += ROUND) gauge(player, names[i]);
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
