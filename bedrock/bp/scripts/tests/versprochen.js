// Eine Karte weist auf ein Bauwerk, das der Weltgenerator setzt: Wer hingeht, findet genau eins – und der Bauhof stellt kein zweites daneben. TESTS=versprochen
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { awake } from "./lib/wach.js";
import { watchBuilding } from "../world/load.js";
import { placesNear } from "../world/places.js";
import { nearest } from "../world/plan.js";

probe("Versprochen und vom Generator gesetzt", async ({ ok, equal, player, wait }) => {
  const dimension = world.getDimension("overworld"), { me } = await player({ mode: "Creative" }), steps = [], go = awake(me);
  watchBuilding(text => steps.push(text));
  for (const [kind, x, z] of [["graveyard", -9000, 3000], ["crypt", 9000, -7000]]) {
    const place = await nearest(kind, dimension, { x, y: 64, z }, { within: 0 });
    if (!ok(place?.entry.g, `${kind}: vorhergesagt`)) continue;
    // erst weit weg (der Bauhof denkt über das Feld nach), dann Schritt für Schritt näher, zuletzt mitten hinein
    for (const far of [420, 260, 120, 70, 35, 12]) {
      await go({ x: place.x + far, y: 220, z: place.z });
      await wait(60);
    }
    for (let i = 0; i < 40 && !placesNear(dimension, place, 60, kind).length; i++) await wait(10);
    steps.length = 0;
    await wait(300);
    const near = placesNear(dimension, place, 300, kind);
    equal(near.length, 1, `${kind}: genau eins (${near.map(p => `${p.x},${p.z}`)})`);
    equal(near[0]?.id, place.id, `${kind}: das versprochene`);
    // (ein Grenzturm ein Feld weiter darf in dieser Zeit entstehen)
    const beside = step => {
      const [, what, x, z] = /^(?:baue|setze) (\S+) \S+ (-?\d+) -?\d+ (-?\d+)/.exec(step) ?? [];
      return what && (what === kind || Math.hypot(x - place.x, z - place.z) < 60);
    };
    ok(!steps.some(step => /nicht vom Generator/.test(step) || beside(step)), `${kind}: der Bauhof hält still (${steps.slice(0, 4).join("; ")})`);
  }
  go.end();
  watchBuilding(undefined);
}, { seconds: 240 });
