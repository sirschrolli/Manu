// Geplante Kriege (Java: war/WarPlans, WarState, seit 2.0) – was alle Teile brauchen: das Buch der Kriege, wen ein Krieg angeht, Plätze ringsum.
//
// Ein Krieg: { id: "war1", player, town, name, banner: [x, y, z], allies: [Reiche, das erste führt], stage: council | scouts | camp | assault | regroup, since, due (Spielzeit),
//   total (so viele Krieger hat das Heer), left (warten noch), fallen, before (waren beim Beginn dieses Angriffs schon gefallen), attempt, wave, waveAt,
//   sides: [Grad, 0 = Osten, 90 = Süden], scouted (0 bis 100), scoutsOut, known (HEARD, LETTER), quiet (Ticks ohne Verteidiger), king, kingOut, men: [Kennungen im Feld],
//   camp: [x, y, z], supplies: [[x, y, z], …], building, disturbed, heard }
import { world } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { everyone } from "../../core/everyone.js";
import { particle } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { join, t, tell } from "../../core/text.js";
import { ground } from "../../story/ambush.js";
import { towards } from "../compass.js";
import { allTowns, townRules } from "../links.js";
import { throneOf } from "../reich/dynasty.js";
import { realmOf, shortName } from "../realm/realms.js";
import { isConquered, isLordless, wars as warsOf } from "../realm/state.js";

export const OVER = "minecraft:overworld", DAY = 24000;
/** So nah am Banner muss der Spieler sein, damit Späher, Heer und Angriff kommen. / So weit sieht man die Leiste. */
export const PRESENT = 128, BAR_RANGE = 176;
/** Was der Spieler weiß: Er hat den Rat der Herrscher belauscht. / Er hat den Brief eines Spähers. */
export const HEARD = 1, LETTER = 2;
const store = book("kaw:wars", () => ({ wars: [], bounty: {}, hunted: {}, quiet: {}, next: 1 }));
/** { wars, bounty: { Spieler: bis }, hunted: { Spieler: zuletzt }, quiet: { Spieler: bis }, next } */
export const book$ = () => store.data;
export const wars = () => store.data.wars;
export const save = () => store.touch();
export const W = (key, ...args) => t(`war.kingdomsatwar.${key}`, ...args);

export const overworld = () => world.getDimension(OVER);
export const mod = (n, m) => (n % m + m) % m;
export const clock = () => world.getTimeOfDay();
/** So viele Ticks sind es bis zur nächsten Tageszeit `hour` (0 = Sonnenaufgang). */
export const until = hour => mod(hour - clock(), DAY);
export const middle = ([x, y, z]) => ({ x: x + 0.5, y: y + 0.5, z: z + 0.5 });
export const block = p => [Math.floor(p.x), Math.floor(p.y), Math.floor(p.z)];
export const apart = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z);
export const loaded = ([x, y, z]) => overworld().isChunkLoaded({ x, y, z });
export const townOfWar = war => allTowns().find(town => town.id === war.town);
export const leader = war => realmOf(war.allies[0]);

/** Die Reiche, die mit dem Spieler im Krieg liegen und noch einen Herrscher auf dem Thron haben. */
export const hostileTo = player => warsOf(player).filter(id => !isConquered(id) && !isLordless(id) && throneOf(id).fate !== "captive").map(realmOf).filter(Boolean);

// ------------------------------------------------------------------------------------------------ Wen es angeht
const here = p => p.dimension.id === OVER;
export const near = (at, range) => everyone().filter(p => here(p) && apart(p.location, at) < range);
/** Der Spieler (oder wer mit ihm regiert), wenn er bei seiner Siedlung ist. */
export function present(war, range) {
  const town = townOfWar(war);
  return near(middle(war.banner), range).find(p => alive(p) && p.getGameMode() !== "Spectator" && (p.id === war.player || town && townRules(town, p.id)));
}
/** Den Spieler, wer mit ihm regiert, und wer in der Nähe ist. */
export function audience(war) {
  const town = townOfWar(war), at = middle(war.banner);
  return everyone().filter(p => p.id === war.player || town && townRules(town, p.id) || here(p) && apart(p.location, at) < BAR_RANGE);
}
export const say = (war, color, ...parts) => audience(war).forEach(p => tell(p, color, ...parts));

const listed = parts => join(...parts.flatMap((part, i) => [i > 0 && (i === parts.length - 1 ? W("and") : ", "), part]));
/** „Eisenmark, Rabenstein und Dornfels“ */
export const names = ids => listed(ids.map(id => shortName(realmOf(id))));
/** Was der Plan verrät: wie viele, woher, wann. */
export const details = war => W("details", war.total, listed(war.sides.map(side => towards(Math.cos(side * Math.PI / 180) * 100, Math.sin(side * Math.PI / 180) * 100))));

// ------------------------------------------------------------------------------------------------ Plätze
const around = ([x, , z], angle, distance) => [Math.round(x + Math.cos(angle * Math.PI / 180) * distance), Math.round(z + Math.sin(angle * Math.PI / 180) * distance)];
/** Fester Boden in dieser Richtung (Grad) und Entfernung vom Banner – nichts, wenn dort Wasser ist oder das Land nicht geladen. */
export const ring = (center, angle, distance) => ground(overworld(), ...around(center, angle, distance));
export function ringSpot(center, angle, distance) {
  const [x, z] = around(center, angle, distance);
  return ground(overworld(), x, z) ?? { x, y: center[1], z };
}
export const puff = at => particle(overworld(), "poof", { ...at, y: at.y + 1 }, { count: 12, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
