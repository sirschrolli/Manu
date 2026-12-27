// Hält die Welt, was Kompass und Chronik versprechen? Zu jeder Art fragt die Probe wie sie nach dem nächsten Platz, lädt ihn und wartet, bis dort wirklich eines steht.
//   tools/lange_proben.sh, Zeile „NAME SAMEN 1300 versprochen“
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { withLoaded } from "../../world/load.js";
import { placesNear } from "../../world/places.js";
import { nearest } from "../../world/plan.js";

const say = text => console.warn(`[KAW] VERSPROCHEN ${text}`);
const KINDS = "village_vampire ghost_village volcano village_clay village_nordic village_stilt village_timber witch_tree graveyard bandit_camp caravanserai dungeon crypt troll_den barrow mirror fallen_star trial_arena".split(" ");
probe("Versprochene Plätze", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), lost = [];
  for (const kind of KINDS) {
    const start = Date.now(), goal = await nearest(kind, dimension, { x: 0, y: 0, z: 0 }, { within: 9000 });
    if (!goal) {
      say(`${kind}: keiner im Umkreis`);
      continue;
    }
    const asked = Date.now() - start;
    let place, seconds = 0;
    try {
      await withLoaded(dimension, { x0: goal.x - 40, z0: goal.z - 40, x1: goal.x + 40, z1: goal.z + 40 }, async () => {
        for (; seconds < 60 && !place; seconds++) {
          await wait(20);
          place = placesNear(dimension, { x: goal.x, y: 0, z: goal.z }, 400, kind).find(one => one.standing !== false);
        }
      }, "probe_versprochen");
    } catch (error) {
      say(`${kind}: ${error}`);
    }
    say(`${kind}: versprochen ${goal.x} ${goal.z} (${asked} ms), ${place ? `steht bei ${place.x} ${place.z} nach ${seconds} s` : "steht nicht"}; Antwort ${JSON.stringify({ kind: goal.kind, sure: goal.sure, standing: goal.standing, natural: goal.natural })}`);
    if (!place) lost.push(kind);
  }
  ok(!lost.length, `versprochen, aber nicht da: ${lost.join(" ")}`);
}, { seconds: 1200 });
