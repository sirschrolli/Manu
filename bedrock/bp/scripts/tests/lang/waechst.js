// Horcht mit (TESTS=waechst,dauerlauf …): schreibt jede halbe Minute auf, wovon es immer mehr werden könnte – Wesen, Ladegebiete, gespeicherte Zeichen der Welt und
// der Spieler, Punktestände – und alle fünf Minuten, welche Bücher (Eigenschaften) am größten sind. tools/waechst.py liest daraus, was nur gewachsen ist.
import { DimensionTypes, system, world } from "@minecraft/server";

const start = Date.now(), minutes = () => ((Date.now() - start) / 60000).toFixed(1);
const top = (map, n) => [...map].sort((a, b) => b[1] - a[1]).slice(0, n).map(([key, value]) => `${key}=${value}`).join(" ");
/** Nur, was der Prüfserver heil ins Protokoll schreibt */
const say = text => console.warn(`[KAW] ZAEHLT ${minutes()} ${text}`.replace(/[^ -~]/g, "?"));
/** „kaw:town|12,3“ -> „kaw:town“: Bücher, die sich auf viele Eigenschaften verteilen, zählen zusammen */
const family = id => id.replace(/[|/#].*$/, "").replace(/[:_.]?-?\d.*$/, "");
const weigh = holder => {
  const books = new Map();
  for (const id of holder.getDynamicPropertyIds()) {
    const value = holder.getDynamicProperty(id), size = id.length + (typeof value === "string" ? value.length : 8);
    books.set(family(id), (books.get(family(id)) ?? 0) + size);
  }
  return books;
};

let turn = 0;
system.runInterval(() => {
  try {
    const kinds = new Map(), worlds = new Map();
    for (const { typeId } of DimensionTypes.getAll()) {
      const all = world.getDimension(typeId).getEntities();
      if (all.length) worlds.set(typeId.split(":")[1], all.length);
      for (const e of all) if (e.isValid) kinds.set(e.typeId.replace("minecraft:", "~").replace("kingdomsatwar:", ""), (kinds.get(e.typeId.replace("minecraft:", "~").replace("kingdomsatwar:", "")) ?? 0) + 1);
    }
    const areas = world.tickingAreaManager.getAllTickingAreas(), people = world.getAllPlayers().filter(p => p.isValid);
    const sum = [...worlds.values()].reduce((a, b) => a + b, 0);
    say(`Wesen ${sum} Gebiete ${areas.length} Chunks ${world.tickingAreaManager.chunkCount} Welt ${world.getDynamicPropertyTotalByteCount()} Spieler ${people.reduce((n, p) => n + p.getDynamicPropertyTotalByteCount(), 0)} Leute ${people.length}`);
    say(`WESEN ${top(worlds, 9)} | ${top(kinds, 14)}`);
    if (areas.length) say(`GEBIETE ${areas.map(a => a.identifier).slice(0, 24).join(" ")}`);
    if (turn++ % 10 === 0) {
      say(`BUECHER Welt ${top(weigh(world), 18)}`);
      for (const p of people.slice(0, 2)) say(`BUECHER ${p.name} ${top(weigh(p), 12)}`);
    }
  } catch (error) {
    console.error(`[KAW] waechst: ${error}\n${error?.stack ?? ""}`);
  }
}, 600);
