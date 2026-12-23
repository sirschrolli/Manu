// Schabracken: das Tuch über dem Rossharnisch (Aussehen: tools/kaw/tourney.py). Wer einen Harnisch in der Werkbank mit Farbstoff färbt, sieht es an seinem
// Pferd von selbst; an einem Schlachtross trägt die Eigenschaft kingdomsatwar:cloth die Farbe, hier gesetzt: 1–11 die Reiche, 12 das eigene Heer.
import { BARDINGS } from "../../companions/beasts/horse.js";

const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"];
export const ARMY_CLOTH = 12;
export function drape(horse, cloth) {
  if (horse.typeId === "kingdomsatwar:warhorse") horse.setProperty("kingdomsatwar:cloth", cloth);
}
// Die gefärbten Harnische lassen sich anlegen wie die schlichten
if (BARDINGS) for (const [id, clink] of Object.entries({ ...BARDINGS })) for (const dye of DYES) BARDINGS[`${id}_${dye}`] = clink;
