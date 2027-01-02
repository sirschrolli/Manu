// Wie oft steht etwas im Nether und im Ende? Dort setzt der Bauhof die Bauwerke; ob das Los eines Felds Platz findet, zeigt nur der Versuch. Felder weit auseinander, damit keins
// dem anderen im Weg steht. Vergleichszahlen aus Java: tools/kaw/dichte.json.      TESTS=dichte_bauhof … 1700
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { CELL, cellPlaces, WORLDS } from "../../world/places.js";
import { settleCell } from "../../world/plan.js";

const say = text => console.warn(`[KAW] MESS ${text}`), SECONDS = 780;
probe("Dichte im Nether und im Ende", async ({ ok }) => {
  for (const [name, x0, z0] of [["end", 12, -30], ["nether", -30, 12]]) {
    const dimension = world.getDimension(WORLDS[name]), found = new Map(), lands = new Map(), start = Date.now(), kinds = new Map();
    let n = 0, tried = 0;
    watchBuilding(text => {
      const [, kind, how] = /^(\w+) (passt(?: hier nicht)?)/.exec(text) ?? [];
      if (!kind) return;
      const sum = kinds.get(kind) ?? [0, 0];
      sum[how === "passt" ? 0 : 1]++;
      kinds.set(kind, sum);
    });
    for (let i = 0; i < 400 && Date.now() - start < SECONDS * 1000; i++) {
      const cx = x0 + 2 * (i % 20), cz = z0 + 2 * Math.floor(i / 20);
      await settleCell(name, cx, cz);
      n++;
      const standing = [...cellPlaces(name, cx, cz)].filter(place => place.standing);
      if (standing.length) tried++;
      for (const { kind } of standing) found.set(kind, (found.get(kind) ?? 0) + 1);
    }
    watchBuilding(undefined);
    const area = n * (CELL / 1000) ** 2, list = map => [...map].sort((a, b) => b[1] - a[1]).map(([k, m]) => `${k}=${m}`).join(" ");
    say(`${name}: ${n} Felder, ${area.toFixed(1)} km2, bebaut ${tried} (${(tried / n).toFixed(3)} je Feld, ${(tried / area).toFixed(2)} je km2), ${Math.round((Date.now() - start) / 1000)} s`);
    say(`${name}: ${list(found)}`);
    say(`${name} Platzsuche (passt/passt nicht): ${[...kinds].map(([k, [a, b]]) => `${k} ${a}/${b}`).join(", ")}`);
    ok(tried > 5, `${name}: ${tried} von ${n} Feldern bebaut`);
  }
}, { seconds: 1650 });
