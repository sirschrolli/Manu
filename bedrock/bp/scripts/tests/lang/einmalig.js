// Liegen die einmaligen Orte dort, wo die Java-Mod sie bei demselben Startwert hinlegt? Und was kostet die Suche?      SAMEN=2 TESTS=einmalig … 600
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { tally } from "../../world/climate.js";
import { RULES } from "../../world/generated/rules.js";
import { SITES } from "../../world/generated/sites.js";
import { watchBuilding } from "../../world/load.js";
import { placesNear, WORLDS } from "../../world/places.js";
import { prepareUnique } from "../../world/plan.js";

/** Java, gezählt am 26. Dezember 2026 (StructureSpacing-Lauf): Startwert -> Chunk je Art */
const JAVA = {
  1: { fire: [72, 20], ice: [-74, -76], lightning: [-149, -16], nature: [65, 65], earth: [-119, 74], water: [-48, 12], seal: [1, -76], sunken: [-27, -9] },
  2: { fire: [220, 49], ice: [69, -15], lightning: [-64, -55], nature: [-59, 9], earth: [-205, 38], water: [-12, 48], seal: [-17, -10], sunken: [-45, 31] },
  3: { fire: [-43, -80], ice: [108, 48], lightning: [-119, 29], nature: [-33, 29], earth: [82, -142], water: [0, 118], seal: [43, 36], sunken: [15, -24] },
  4: { fire: [-87, 142], ice: [-9, -62], lightning: [250, 6], nature: [-73, 33], earth: [-106, -135], water: [99, -112], seal: [-31, -18], sunken: [9, 110] },
  4711: { fire: [-137, 81], ice: [-112, -94], lightning: [32, 147], nature: [41, -16], earth: [52, 22], water: [-5, 50], seal: [53, -45], sunken: [-2, -43] },
  20261222: { fire: [11, -181], ice: [165, -162], lightning: [97, 118], nature: [-17, -53], earth: [-31, 47], water: [88, -52], seal: [64, -6], sunken: [-6, 34] },
};
const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Das Einmalige", async ({ ok, wait }) => {
  const { asked, hits, ms } = tally, java = JAVA[String(world.seed)] ?? {};
  let before = { ...tally };
  watchBuilding(text => {
    if (!/^einmalig|^Stammburg/.test(text)) return;
    say(`${text}: ${tally.asked - before.asked} Fragen, ${tally.hits - before.hits} Treffer, ${tally.ms - before.ms} ms`);
    before = { ...tally };
  });
  await prepareUnique();
  watchBuilding(undefined);
  say(`Startwert ${world.seed}: ${tally.asked - asked} Fragen, ${tally.hits - hits} Treffer, ${tally.ms - ms} ms`);
  const all = Object.keys(RULES.alone).filter(kind => SITES[kind] && kind !== "realm_castle");
  for (let i = 0; i < 200 && !all.every(kind => placesNear(WORLDS[SITES[kind].world], { x: 0, z: 0 }, 12000, kind, true).length); i++) await wait(20);
  for (const kind of all) {
    const [place, more] = placesNear(WORLDS[SITES[kind].world], { x: 0, z: 0 }, 12000, kind, true), [low, high] = RULES.alone[kind], own = java[kind.split("_")[0]];
    ok(place && !more, `${kind} gibt es genau einmal`);
    if (!place) continue;
    say(`${kind}: ${Math.round(place.x)} ${Math.round(place.z)}, ${Math.round(Math.hypot(place.x, place.z))} vom Ursprung (Java sucht ab ${low} bis ${high})${own ? `, in Java ${own[0] * 16 + 8} ${own[1] * 16 + 8}, dazwischen ${Math.round(Math.hypot(place.x - own[0] * 16 - 8, place.z - own[1] * 16 - 8))}` : ""}`);
  }
}, { seconds: 560 });
