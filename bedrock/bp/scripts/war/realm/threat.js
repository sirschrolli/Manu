// Wie sehr die Reiche einen Spieler fürchten (Java: war/Threat, seit 2.0): seine Siedlung, sein Heer, seine Drachen, seine Heldenstufe, die Burgen, die er schon nahm. Solange er klein
// ist, streitet jedes Reich für sich; wird er mächtig, leihen sie einander Truppen, sperren den Handel, setzen ein Kopfgeld aus – und zuletzt setzen sich ihre Herrscher an einen Tisch.
import { levelOf } from "../../hero/state.js";
import { armySize } from "../army/roster.js";
import { dragonsNear, townTier } from "../links.js";
import { conqueror, knownRealms } from "./state.js";
import { realmOf } from "./realms.js";

/** Ab hier schicken befreundete Reiche einem Heerhaufen ein paar Leute mit. / … sperren sie den Handel und setzen ein Kopfgeld aus. / … beraten die Herrscher einen gemeinsamen Krieg.
 *  / … zieht der Herrscher selbst mit in den Krieg. */
export const LEND = 35, BOUNTY = 55, COUNCIL = 70, KING = 120;

/** Die Bedrohung in Punkten (0: niemand kennt ihn; über 100: ein Großkönig). */
export function threatOf(player, town) {
  let points = (townTier(town) ?? 0) * 11 + Math.min(12, (town.people?.length ?? 0) * 0.5) + (town.crowned ? 12 : 0);
  points += Math.min(36, armySize(player.id) * 1.2) + Math.min(24, dragonsNear(player) * 8) + Math.min(24, levelOf(player) * 0.5);
  for (const id of knownRealms()) if (conqueror(id) === player.id) points += realmOf(id)?.great ? 18 : 9;
  return Math.round(points);
}
