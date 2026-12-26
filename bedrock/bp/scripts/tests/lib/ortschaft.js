// Für Messungen: ein Dorf oder eine Burg sofort bauen lassen, hinreisen, warten, bis alle da sind und der Bauhof ruht.
import { withLoaded } from "../../world/load.js";
import { nearest, realize } from "../../world/plan.js";
import { PEOPLED } from "../../world/places.js";
import { quiet, resting } from "./messung.js";

/** Lässt es bauen, reist hin und ruft `look(place)`, sobald es bewohnt ist und nirgends mehr gebaut wird; gibt den Ort zurück (oder nichts). */
export async function stay(kind, people, wait, look) {
  const { dimension } = people[0], goal = await nearest(kind, dimension, people[0].location), place = goal && (await realize(goal));
  if (!place?.standing) return undefined;
  const { x0, z0, x1, z1 } = place.box;
  return withLoaded(dimension, { x0: x0 - 16, z0: z0 - 16, x1: x1 + 16, z1: z1 + 16 }, async () => {
    for (const me of people) me.teleport({ x: place.x + 0.5, y: place.y + 60, z: place.z + 0.5 });
    for (let i = 0; i < 160 && place.entry.s !== PEOPLED; i++) await wait(10);
    quiet(place.x, place.z);
    console.warn(`[KAW] ${kind} steht bei ${place.x}/${place.y}/${place.z}, bewohnt ${place.entry.s === PEOPLED}, Bauhof fertig nach ${await resting(wait)} s`);
    gather(people, place.x + 0.5, place.y + 1, place.z + 0.5);
    await wait(300);
    await look(place);
    return place;
  }, "town_probe");
}

/** Stellt alle im Kreis um diesen Ort auf den Boden. */
export const gather = (people, x, y, z) => people.forEach((me, i) => {
  const at = { x: x + 5 * Math.cos(i * 2.1), z: z + 5 * Math.sin(i * 2.1) };
  let top;
  try {
    top = me.dimension.getTopmostBlock(at);
  } catch {
    // noch nicht geladen
  }
  me.teleport({ ...at, y: top ? top.y + 1 : y });
});
