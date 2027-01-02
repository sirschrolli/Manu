// Das Huhn (FarmChicken): Die Henne gibt ihre Rasse weiter, jedes fünfte Küken wird ein Hahn. Eier legen sie im Verhalten (minds/chicken.json) – je Rasse
// weiße, braune oder blaue, der Hahn keine.
import { later } from "../../core/time.js";
import { chance, dist, pick } from "../../core/vec.js";
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";

const CHICKEN = "minecraft:chicken", LOOK = "kingdomsatwar:look", ROOSTER = 4;
/** Rasse eines Kükens: `hens` sind die Rassen der Eltern, die Hennen sind; ohne Henne nichts (dann entscheidet die Gegend). */
export const chickBreed = hens => (chance(0.2) ? ROOSTER : hens.length ? pick(hens) : undefined);

creature(CHICKEN, {
  spawn({ pet: chick }, cause) {
    if (cause !== "Born") return;
    later(2, () => {
      if (!chick.isValid) return;
      const hens = chick.dimension.getEntities({ type: CHICKEN, location: chick.location, maxDistance: 4 }).filter(e => e.id !== chick.id && !isYoung(e))
        .sort((a, b) => dist(a.location, chick.location) - dist(b.location, chick.location)).slice(0, 2).map(e => e.getProperty(LOOK)).filter(look => look !== ROOSTER);
      const breed = chickBreed(hens);
      if (breed !== undefined) chick.setProperty(LOOK, breed);
      else chick.triggerEvent("kaw:breed_here");
    }, "Küken");
  },
});
