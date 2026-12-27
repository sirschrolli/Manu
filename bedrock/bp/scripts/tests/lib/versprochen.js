// Hält die Welt, was Kompass und Chronik versprechen? Zu jeder Art fragt die Probe wie sie nach dem nächsten Platz, schickt jemanden hin und wartet, bis dort wirklich eines steht
// (was der Bauhof setzt, entsteht erst, wenn jemand kommt; passt es dort doch nicht hin, zieht es ein Feld weiter – dann geht er hinterher).
// Benutzt von lang/versprochen.js und lang/versprochen_2.js.
import { world } from "@minecraft/server";
import { NotNow, watchBuilding, withLoaded } from "../../world/load.js";
import { placesNear } from "../../world/places.js";
import { nearest } from "../../world/plan.js";

const say = text => console.warn(`[KAW] VERSPROCHEN ${text}`), PATIENCE = 200;
export const visits = kinds => async ({ ok, player, wait }) => {
  const dimension = world.getDimension("overworld"), lost = [], { me } = await player({ name: "Pfadfinder", mode: "Creative" });
  for (const kind of kinds) {
    const steps = [], start = Date.now(), seconds = () => Math.round((Date.now() - start) / 1000);
    watchBuilding(text => text.includes(kind) && steps.push(`${seconds()} ${text}`));
    let place, last;
    while (!place && seconds() < PATIENCE) {
      const goal = await nearest(kind, dimension, last ?? { x: 0, y: 0, z: 0 }, { within: 9000 });
      if (!goal) break;
      last = { x: goal.x, y: 0, z: goal.z };
      steps.push(`${seconds()} gesagt: ${goal.x} ${goal.z}${goal.standing ? " (steht)" : ""}`);
      try {
        await withLoaded(dimension, { x0: goal.x - 40, z0: goal.z - 40, x1: goal.x + 40, z1: goal.z + 40 }, async () => {
          me.teleport({ x: goal.x + 0.5, y: 200, z: goal.z + 0.5 });
          for (let i = 0; i < 40 && !place; i++) {
            await wait(20);
            place = placesNear(dimension, { x: goal.x, y: 0, z: goal.z }, 400, kind).find(one => one.standing);
          }
        }, "probe_versprochen");
      } catch (error) {
        if (!(error instanceof NotNow)) throw error;
      }
    }
    say(`${kind}: ${place ? `steht bei ${place.x} ${place.z} nach ${seconds()} s` : `steht auch nach ${seconds()} s nicht`} | ${steps.slice(0, 14).join(" | ")}`);
    if (!place) lost.push(kind);
  }
  ok(!lost.length, `versprochen, aber nicht da: ${lost.join(" ")}`);
};
