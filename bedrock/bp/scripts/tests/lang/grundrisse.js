// Jede Spielart von Labyrinth, Tiefem Kerker und Fallentempel: Setzt der Weltgenerator sie, wo sie vorhergesagt ist, meldet sich ihr Anker, und steht sie ganz?
//   TESTS=grundrisse SAMEN=4711 … 1200
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly } from "../../world/climate.js";
import { SITES } from "../../world/generated/sites.js";
import { seek } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces } from "../../world/places.js";
import { marksOf, missing, stands } from "../../world/torn.js";

const say = text => console.warn(`[KAW] MESS ${text}`), KINDS = ["labyrinth", "deep_dungeon", "trap_temple"];
probe("Grundrisse", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), start = Date.now(), seen = {};
  for (const kind of KINDS) {
    const left = new Set(SITES[kind].variants.keys());
    seen[kind] = [];
    // (Labyrinth und Fallentempel sind selten: Nicht jede Spielart kommt in der Nähe vor; Tempel stehen nur in der Wüste, etwa einer je zehn Quadratkilometer davon)
    while (left.size && Date.now() - start < 1000000) {
      const told = await eagerly(work(seek(dimension, kind, { x: 0, z: 0 }, kind === "trap_temple" ? 20000 : 9000, found => left.has(found.variant)), "Suche"));
      if (!told) break;
      left.delete(told.variant);
      const b = told.box, find = () => [...cellPlaces("overworld", told.cx, told.cz)].find(place => place.kind === kind && place.standing);
      await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
        for (let i = 0; i < 60 && !(find() && !find().entry.f); i++) await wait(10);
        const place = find(), title = `${kind}/${told.variant} bei ${told.x},${told.z}`;
        if (!ok(place?.entry.v === told.variant, `${title}: eingetragen (${place?.entry.v})`)) return;
        const marks = await work(marksOf(place), "Spuren"), gaps = [...marks].filter(([, list]) => missing(stands(dimension, list) ?? 0, list)).map(([key]) => key);
        ok(marks.size > 3 && !gaps.length, `${title}: steht ganz (es fehlt in ${gaps.join(" ")} von ${marks.size})`);
        seen[kind].push(told.variant);
      }, "probe");
    }
    say(`${kind}: ${seen[kind].length} von ${SITES[kind].variants.length} Spielarten gesehen (${seen[kind].join(" ")}); ${Math.round((Date.now() - start) / 1000)} s`);
  }
  ok(KINDS.every(kind => seen[kind].length >= 2) && seen.deep_dungeon.length >= 5, "jede Art hat mehrere Grundrisse");
}, { seconds: 1150 });
