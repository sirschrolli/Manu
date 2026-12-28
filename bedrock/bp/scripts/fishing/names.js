// Wie eine Fischart heißt – für den Namen am Gegenstand: Den übersetzt das Spiel nicht, also muss das Script ihn kennen. Fast jeder deutsche Name besteht aus Beiwort und Art (abyss_hammerhead:
// „Abgrund“ + „hammerhai“), und der englische steht schon in der Kennung (tools/kaw/fish.py, titles). Überall sonst sagt es der Schlüssel fish.kingdomsatwar.<Art>.
import { ENDS, ENGLISH, STARTS, WHOLE } from "../data/fish_names.js";

/** Der Name dieser Art – oder `undefined`, wenn niemand ihn kennt (ein kurzer Bau ohne die Gegenstände). */
export function speciesName(id, german) {
  if (!Object.keys(ENDS).length) return undefined;
  if (!german) return ENGLISH[id] ?? id.split("_").map(word => word.charAt(0).toUpperCase() + word.slice(1)).join(" ");
  if (WHOLE[id]) return WHOLE[id];
  for (let at = id.indexOf("_"); at > 0; at = id.indexOf("_", at + 1)) {
    const start = STARTS[id.slice(0, at)], end = ENDS[id.slice(at + 1)];
    if (start !== undefined && end !== undefined) return start + end;
  }
  return undefined;
}
