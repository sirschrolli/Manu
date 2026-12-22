// Zugang zum Verzeichnis der Bauwerke (world/places.js). Gibt es das (noch) nicht, gibt es eben keine Orte: Vulkane, Geisterdorf und Vampirdörfer
// schweigen dann, alles andere läuft.
import { placeAt, placesNear } from "../world/places.js";
import { report } from "../core/time.js";

const ask = (fn, args, none) => {
  if (typeof fn !== "function") return none;
  try {
    return fn(...args) ?? none;
  } catch (error) {
    report("Orte", error);
    return none;
  }
};
/** Alle Bauwerke einer Art im Umkreis, die schon stehen – das nächste zuerst. */
export const near = (dimension, at, radius, kind) => ask(placesNear, [dimension, at, radius, kind], []);
/** In welchem Bauwerk liegt dieser Ort? */
export const inside = (dimension, at, margin = 4) => ask(placeAt, [dimension, at, margin], undefined);
