// Probe: ruft jedes eigene Wesen einmal herbei und meldet, was nicht klappt.
import { LOOKS } from "../data/looks.js";
import { KINDS } from "../data/kinds.js";
import { probe } from "./lib/probe.js";

probe("Wesen", async ({ ok, dimension, at, wait }) => {
  for (const id of KINDS) {
    try {
      const entity = dimension.spawnEntity(id, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
      const name = id.split(":")[1];
      if (LOOKS[name]) entity.setProperty("kingdomsatwar:look", LOOKS[name].length - 1);
      await wait(1);
      if (entity.isValid) entity.remove();
      ok(true);
    } catch (error) {
      ok(false, `${id}: ${error}`);
    }
  }
});
