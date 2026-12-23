// Gesuchte Banden (war/bounty) auf der Karte des Kartentischs und in den Gesprächen der Herberge. Diese Datei wird als letzte geladen: Das Kopfgeld kennt
// seinerseits die Siedlung, und beide sollen einander fertig vorfinden – alle anderen Dateien hier fragen darum über core/bus.js.
import { answer } from "../core/bus.js";
import { CAMPED, CLOSED, WAITING, gangName, gangs } from "../war/bounty/gangs.js";

const far = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const near = (from, radius) => gangs().filter(gang => far(gang, from) <= radius).sort((a, b) => far(a, from) - far(b, from));
/** Der nächste gesuchte Hauptmann, der noch mit seiner Bande lagert. */
answer("wanted", ({ from, radius }) => {
  const gang = near(from, radius).find(({ s }) => s === WAITING || s === CAMPED);
  return gang && { name: gangName(gang), reward: gang.reward, x: gang.x, z: gang.z };
});
/** Alle Lager ringsum, solange das Kopfgeld nicht ausgezahlt ist. */
answer("camps", ({ from, radius }) => near(from, radius).filter(({ s }) => s !== CLOSED).map(gang => ({ name: gangName(gang), x: gang.x, z: gang.z, reward: gang.reward, state: ["waiting", "camped", "broken"][gang.s] ?? "captured" })));
