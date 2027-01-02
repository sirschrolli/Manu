// Findet die Suche jede Art Bauwerk der Oberwelt, und wie weit ist es zum nächsten? (Kompasse, Chronik, Karten und Aufträge fragen sie genau so.)
//   tools/lange_proben.sh, Zeile „NAME SAMEN 1200 suche_alle“
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly } from "../../world/climate.js";
import { SITES } from "../../world/generated/sites.js";
import { seek } from "../../world/grid.js";
import { work } from "../../world/pace.js";

const FAR = 9000;
probe("Suche: jede Art", async ({ ok, note }) => {
  const dimension = world.getDimension("overworld"), none = [], line = [];
  for (const [kind, site] of Object.entries(SITES)) {
    if (site.world !== "overworld") continue;
    const start = Date.now(), found = [];
    for (const [x, z] of [[0, 0], [14000, -9000]]) {
      const told = await eagerly(work(seek(dimension, kind, { x, z }, FAR), "Suche"));
      found.push(told ? Math.round(told.d) : undefined);
    }
    line.push(`${kind} ${found.map(d => d ?? "–").join("/")} (${Math.round((Date.now() - start) / 100) / 10} s)`);
    if (found.every(d => d === undefined)) none.push(kind);
  }
  for (let i = 0; i < line.length; i += 6) console.warn(`[KAW] MESS Suche: ${line.slice(i, i + 6).join(", ")}`);
  ok(!none.length, `an zwei Stellen im Umkreis von ${FAR} Blöcken nicht zu finden: ${none.join(" ")}`);
  note?.(`${line.length} Arten gesucht`);
}, { seconds: 1100 });
