// Das Verzeichnis der Fortschritte: liest die kompakten Zeilen aus data/progress.js (Aufbau: tools/kaw/progress.py) – erst, wenn zum ersten
// Mal jemand danach fragt – und ordnet sie so, dass jedes Ereignis sofort weiß, wen es angeht.
import { BlockTypes, ItemTypes } from "@minecraft/server";
import { PROGRESS } from "../data/progress.js";
import { entityName, itemName, t } from "../core/text.js";

const full = id => (id.startsWith("~") ? `minecraft:${id.slice(1)}` : `kingdomsatwar:${id}`);

/** Sechs Zeichen, an denen ein Fortschritt im Spielstand wiedererkannt wird (aus seiner Kennung gerechnet, also in jeder Fassung gleich). */
export function mark(id) {
  let hash = 0x811c9dc5;
  for (let i = 0; i < id.length; i++) hash = Math.imul(hash ^ id.charCodeAt(i), 0x01000193) >>> 0;
  return (hash % 2176782336).toString(36).padStart(6, "0");
}

/** Buchstaben, deren Werte Kennungen von Wesen, Gegenständen oder Blöcken sind (sonst Bauwerke, Welten, Schritte …). */
const IDS = new Set([..."skKtTbrhHwuUm"]);

function entry(tab, row) {
  const [name, flags, icon, goal, title, description] = row.split("|");
  const kind = goal[0];
  const found = { id: `${tab.id}/${name}`, tab: tab.id, name, frame: flags.replace("h", ""), hidden: flags.includes("h"), icon: `textures/${PROGRESS.icons[icon]}`, kind, amount: 1, list: [], words: [title, description] };
  found.mark = mark(found.id);
  if (kind === "n") {
    const cut = goal.lastIndexOf(":");
    found.meter = goal.slice(2, cut);
    found.amount = Number(goal.slice(cut + 1));
  } else if (goal.length > 1) {
    const [, list, amount] = goal.split(":");
    found.list = list.split(",").map(id => (IDS.has(kind) ? full(id) : id.replace("~", "minecraft:")));
    found.amount = Number(amount ?? 1);
  }
  return found;
}

function build() {
  const index = { all: [], byId: new Map(), byMark: new Map(), tabs: [], on: new Map(), meters: new Map(), wears: [] };
  // „s minecraft:zombie“ -> alle Fortschritte, die das angeht
  const listen = (key, found) => {
    if (!index.on.has(key)) index.on.set(key, []);
    index.on.get(key).push(found);
  };
  for (const source of PROGRESS.tabs ?? []) {
    const tab = { id: source.id, icon: `textures/${PROGRESS.icons[source.icon]}`, groups: [], entries: [] };
    for (const text of source.rows) {
      const entries = text.split("\n").map(row => entry(tab, row));
      for (const found of entries) {
        index.all.push(found);
        index.byId.set(found.id, found);
        index.byMark.set(found.mark, found);
        tab.entries.push(found);
        if (found.kind === "n") {
          if (!index.meters.has(found.meter)) index.meters.set(found.meter, []);
          index.meters.get(found.meter).push(found);
        } else if (found.kind === "w") index.wears.push(found);
        else for (const value of found.list) listen(`${found.kind.toLowerCase()} ${value}`, found);
      }
      if (entries[0].kind === "g") {
        const group = { head: entries[0], entries: entries.slice(1), counts: source.alone.includes(entries[0].name) };
        for (const found of entries) found.group = group;
        tab.groups.push(group);
      }
    }
    tab.root = tab.entries.find(found => found.name === "root");
    tab.complete = tab.entries.find(found => found.kind === "c");
    index.tabs.push(tab);
  }
  return index;
}

let built;
export const catalogue = () => (built ??= build());
export const find = id => catalogue().byId.get(id);
/** Alle Fortschritte, die auf dieses Ereignis warten: `waiting("s", "minecraft:zombie")`. */
export const waiting = (kind, value) => catalogue().on.get(`${kind} ${value}`) ?? [];
export const tabOf = id => catalogue().tabs.find(tab => tab.id === id);

// ------------------------------------------------------------------------------------------------------------------ Texte
/** Gegenstände von Minecraft übersetzt das Spiel selbst, wir kennen nur ihren Schlüssel. */
export function thingName(id) {
  if (!id.startsWith("minecraft:")) return itemName(id);
  const key = ItemTypes.get(id)?.localizationKey ?? BlockTypes.get(id)?.localizationKey;
  return key ? t(key) : id.slice(10);
}
export const creatureName = id => (id.startsWith("minecraft:") ? t(`entity.${id.slice(10)}.name`) : entityName(id));

const argument = text => {
  const value = text.slice(2);
  switch (text[1] === ":" ? text[0] : "") {
    case "e": return creatureName(full(value));
    case "i": return thingName(full(value));
    case "b": return t(`kaw.a.biome.${value}`);
    case "w": return t(`kaw.a.where.${value}`);
    case "t": return t(value);
    default: return text;
  }
};
function sentence(found, part) {
  const words = found.words[part];
  if (!words) return t(`kaw.a.${found.id}${part ? ".d" : ""}`);
  const [pattern, ...args] = words.split(" ");
  return t(`kaw.a.${pattern}`, ...args.map(argument));
}
export const title = found => sentence(found, 0);
export const description = found => sentence(found, 1);
