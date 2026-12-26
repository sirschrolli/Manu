// An der Stelle eines alten Dorfs eines von uns: In altem Land baut der Bauhof von selbst nichts mehr. Hier tut er es, weil ein Spielleiter es will
// (admin/oldworld.js) – und nur dort, wo niemand gebaut hat.
//
//   const place = await instead(dimension, { x, z });          // der neue Ort; „built“: dort steht etwas von Spielern; „none“: kein guter Platz
import { emit } from "../core/bus.js";
import { grounds, raise, RIM } from "./build.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { Relief } from "./ground.js";
import { breath } from "./heal.js";
import { withLoaded } from "./load.js";
import { someoneBuilt } from "./oldworld.js";
import { work } from "./pace.js";
import { BUILDING, CELL, enter, entryAt, placesNear, STANDING } from "./places.js";
import { Dice } from "./random.js";
import { findSpot, reach } from "./spot.js";

const KINDS = ["village_timber", "village_nordic", "village_clay", "village_stilt"], LINE = "ruine", FAR = 108;
/** Ein Weiler wäre zu wenig: Hier stand ein ganzes Dorf */
const SMALL = new Set(["weiler", "uferdorf"]);
/** Weiter darf kein Haus vom Ursprung weg stehen: So weit über den Rand seines Feldes findet places.js ein Bauwerk noch. */
const REACH = 78;
const cell = v => Math.floor(v / CELL);

/** Welche Bauweise gehört in diese Landschaft? */
function styleOf(dimension, { x, z }) {
  let biome;
  try {
    biome = dimension.getBiome({ x, y: 64, z })?.id;
  } catch {
    biome = undefined;
  }
  return KINDS.find(kind => RULES.homes[kind]?.some(home => home === biome || home.replace("kingdomsatwar:mc_", "minecraft:") === biome)) ?? KINDS[0];
}

/** So oft weicht der Platz aus, wenn dort etwas im Weg steht */
const TRIES = 6;
export async function instead(dimension, { x, z }) {
  [x, z] = [Math.round(x), Math.round(z)];
  const dice = new Dice(0x1a5d, x, z), around = (r, at = { x, z }) => ({ x0: at.x - r, z0: at.z - r, x1: at.x + r, z1: at.z + r });
  return withLoaded(dimension, around(FAR), async narrow => {
    const kind = styleOf(dimension, { x, z }), variants = SITES[kind].variants, fine = variants.map((_, i) => [i, dice.next()]).filter(([i]) => !SMALL.has(variants[i].info?.layout) && !variants[i].info?.vampire && reach(kind, [i]) <= REACH);
    const list = fine.sort((a, b) => a[1] - b[1]).slice(0, 5).map(([i]) => i);
    const relief = new Relief(dimension), area = around(Math.min(FAR - 8, reach(kind, list) + 40));
    // Unsere eigenen Bauwerke, die Siedlung (das prüft schon die Platzsuche) und alles, was jemand gebaut hat, bleiben unberührt: Steht etwas im Weg, rückt das
    // Dorf ein Stück zur Seite
    const wide = ({ x0, z0, x1, z1 }) => ({ x0: x0 - RIM, z0: z0 - RIM, x1: x1 + RIM, z1: z1 + RIM });
    const taken = placesNear(dimension, { x, z }, 400, undefined, true).filter(place => !(place.kind in RULES.depths)).map(place => wide(place.box));
    const search = must => work(findSpot(kind, { dimension, relief, area, x, z, dice, must, list, taken }), "Platzsuche");
    let spot, met = false;
    for (let i = 0; i < TRIES && !spot; i++) {
      spot = (await search(0)) ?? (await search(1));
      if (!spot) return met ? "built" : "none";
      const hit = await work(someoneBuilt(dimension, { ...grounds(kind, spot), y0: spot.y - 4, y1: spot.y + 40 }, breath(2)), "Nachsehen");
      if (!hit) break;
      met = true;
      taken.push(wide(hit));
      spot = undefined;
    }
    if (!spot) return "built";
    // (steht im selben Feld schon etwas, bekommt das Dorf einen zweiten Eintrag daneben)
    const cx = cell(spot.x), cz = cell(spot.z), extra = ["", "b"].find(e => !entryAt("overworld", cx, cz, e)), entry = { k: kind, v: spot.variant, p: [spot.x, spot.y, spot.z], s: BUILDING };
    if (extra === undefined) return "none";
    await narrow(grounds(kind, spot));
    enter("overworld", cx, cz, entry, extra);
    const { lifts } = await raise(kind, { dimension, x: spot.x, y: spot.y, z: spot.z, variant: spot.variant, relief: new Relief(dimension), spread: spot.spread ?? 0 });
    if (lifts) entry.h = lifts;
    entry.s = STANDING;
    const place = enter("overworld", cx, cz, entry, extra);
    // (mit Herberge: town/villageinn.js)
    place.data.first = 1;
    place.save();
    emit("place_built", { place });
    return place;
  }, LINE);
}
