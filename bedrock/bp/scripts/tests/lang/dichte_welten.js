// Wie oft steht etwas in den eigenen Welten? Ihr Land weiß es, bevor es entsteht (worlds/sites.js): Hier wird für viele Felder nur gefragt, nichts gebaut. Vergleichszahlen aus
// Java: tools/kaw/dichte.json.      TESTS=dichte_welten … 1200
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { CELL } from "../../world/places.js";
import { REALMS } from "../../worlds/realms.js";
import { N } from "../../worlds/piece.js";
import { rawOf } from "../../worlds/settle.js";
import { siteOf } from "../../worlds/sites.js";

const say = text => console.warn(`[KAW] MESS ${text}`), KANTE = 24, SECONDS = 210;
probe("Dichte in den eigenen Welten", async ({ ok }) => {
  for (const realm of REALMS) {
    const found = new Map(), tries = new Map(), start = Date.now(), list = map => [...map].sort((a, b) => b[1] - a[1]).map(([k, m]) => `${k}=${m}`).join(" ");
    watchBuilding(text => {
      const [, kind, how, where] = /^(\w+) (passt(?: hier nicht)?) (\w+)$/.exec(text) ?? [];
      if (where !== realm.name) return;
      const sum = tries.get(kind) ?? [0, 0];
      sum[how === "passt" ? 0 : 1]++;
      tries.set(kind, sum);
    });
    let n = 0, built = 0;
    for (let i = 0; i < KANTE * KANTE && Date.now() - start < SECONDS * 1000; i += 8) {
      const cells = Array.from({ length: 8 }, (_, k) => [20 + ((i + k) % KANTE), 20 + Math.floor((i + k) / KANTE)]);
      for (const place of await Promise.all(cells.map(([cx, cz]) => siteOf(realm, cx, cz, rawOf)))) {
        n++;
        if (!place) continue;
        built++;
        found.set(place.kind, (found.get(place.kind) ?? 0) + 1);
      }
    }
    watchBuilding(undefined);
    // (wie viel von dieser Welt ist welche Gegend? tools/kaw/dichte.json: „gegenden“)
    const lands = new Map();
    for (let i = 0; i < 1600 && Date.now() - start < SECONDS * 1300; i += 16) {
      await Promise.all(Array.from({ length: 16 }, async (_, k) => {
        const p = await rawOf(realm, 80 + ((i + k) % 40) * 5, 80 + Math.floor((i + k) / 40) * 5), land = p && realm.lands[p.land[(N >> 1) * N + (N >> 1)]];
        if (land) lands.set(land, (lands.get(land) ?? 0) + 1);
      }));
    }
    say(`${realm.name} Gegenden: ${list(lands)}`);
    const area = n * (CELL / 1000) ** 2;
    say(`${realm.name}: ${n} Felder, ${area.toFixed(1)} km2, bebaut ${built} (${(built / n).toFixed(3)} je Feld, ${(built / area).toFixed(2)} je km2), ${Math.round((Date.now() - start) / 1000)} s`);
    say(`${realm.name}: ${list(found)}`);
    say(`${realm.name} Platzsuche (passt/passt nicht): ${[...tries].map(([k, [a, b]]) => `${k} ${a}/${b}`).join(", ")}`);
    ok(built > 5, `${realm.name}: ${built} von ${n} Feldern bebaut`);
  }
  world.sendMessage("fertig");
}, { seconds: 1500 });
