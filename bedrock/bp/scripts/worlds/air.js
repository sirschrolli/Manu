// Der Dunst der Gegenden: Jede eigene Welt hat auf Bedrock nur ein Biom, aber Moor, Wald und Ödland sollen verschieden aussehen. Darum bekommt jeder
// Spieler den Dunst der Gegend, in der er steht (tools/kaw/worlds.py) – und er endet immer vor dem, was noch entsteht, Land oder Bauwerk: Wer ankommt, steht im
// Nebel, der sich lichtet. Auf schwachen Geräten sieht man nicht so weit.
//
//   mist(player, realm, x, z)      gleich jetzt, im Dunkeln vor der Ankunft
//   ask("sight", { player }, 144)  so viele Blöcke weit sieht er gerade
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, later } from "../core/time.js";
import { realmOf } from "./realms.js";
import { clearing, landAt, weak } from "./settle.js";

const TAG = "kaw_gegend", shown = new Map();
/** So oft hintereinander muss eine andere Gegend gelten, ehe ihr Dunst kommt: Wer auf einer Grenze steht oder an ihr auf und ab geht, sieht nichts flackern. */
const SURE = 3;
/** Sichtweiten, die es gibt (tools/kaw/worlds.py: FAR, NEAR_FAR, MISTS) -> Endung */
const LEVELS = [[144, ""], [92, "_nah"], [68, "_68"], [48, "_48"], [32, "_32"], [20, "_20"]];

function show(player, fog) {
  const before = shown.get(player.id)?.fog;
  if (fog === before) return;
  if (before) player.fogSettings.remove(TAG);
  if (fog) player.fogSettings.push(fog, TAG);
}
/** Die Stufe, die gerade passt. Lichten tut er sich Stufe für Stufe, zuziehen auf einmal. */
function level(free, player, last) {
  const most = weak(player) ? 1 : 0, now = LEVELS.findIndex(([far]) => far <= free), wanted = Math.max(most, now < 0 ? LEVELS.length - 1 : now);
  return last === undefined || wanted >= last ? wanted : last - 1;
}
export function mist(player, realm, x, z, y) {
  const land = landAt(realm, x, z, y) ?? realm.lands[0], step = level(clearing(realm, x, z, LEVELS[0][0]), player), fog = `kingdomsatwar:land_${land}${LEVELS[step][1]}`;
  show(player, fog);
  shown.set(player.id, { fog, step, land, next: land, times: 0, realm: realm.name });
}

/** So viele Ticks nach einem Weltwechsel bekommt das Gerät seinen Dunst noch einmal gesagt (auf der PS5 dauert der Wechsel fünf Sekunden). */
const AGAIN = [60, 160, 320], WAKE = "kaw_weck";
/**
 * Der Stapel liegt am Server, und wer ankommt, hat seinen Dunst schon: `mist` legt ihn VOR der Reise auf. Das Gerät baut beim Wechsel alles neu, und im Film vom 26.12. lag über
 * den Bleichen Öden der violette Dunst des Bioms statt ihr grauer. Darum liegt das oberste Blatt kurz doppelt: Jede Änderung schickt den ganzen Stapel noch einmal.
 */
function remind(player) {
  if (!player.isValid) return;
  const top = player.fogSettings.getStack().at(-1);                        // (der zuletzt aufgelegte steht hinten)
  if (!top) return;
  player.fogSettings.push(top, WAKE);
  later(4, () => player.isValid && player.fogSettings.remove(WAKE), "Dunst");
}
/** Spieler -> die Welt, in der er zuletzt stand */
const where = new Map();
function arrived(player) {
  const { id } = player.dimension;
  if (where.get(player.id) === id) return;
  where.set(player.id, id);
  for (const ticks of AGAIN) later(ticks, () => remind(player), "Dunst nach dem Weltwechsel");
}

answer("sight", ({ player }) => LEVELS[shown.get(player.id)?.step]?.[0]);

every(10, () => {
  for (const player of everyone()) {
    if (!player.isValid) continue;
    arrived(player);
    const realm = realmOf(player.dimension), before = shown.get(player.id);
    if (!realm) {
      if (before) show(player, undefined), shown.delete(player.id);
      continue;
    }
    const { x, y, z } = player.location, here = landAt(realm, x, z, y), last = before?.realm === realm.name ? before : undefined;
    // (solange unbekannt ist, wo er steht, bleibt es, wie es ist)
    if (!here) continue;
    const times = !last || here === last.land ? 0 : here === last.next ? last.times + 1 : 1, land = times > 0 && times < SURE ? last.land : here;
    const step = level(clearing(realm, x, z, LEVELS[0][0]), player, last?.step), fog = `kingdomsatwar:land_${land}${LEVELS[step][1]}`;
    show(player, fog);
    shown.set(player.id, { fog, step, land, next: here, times: land === here ? 0 : times, realm: realm.name });
  }
}, "Dunst der Gegenden");
world.afterEvents.playerSpawn.subscribe(({ player, initialSpawn }) => {
  // der Stapel übersteht das Verlassen der Welt, unsere Liste nicht
  if (initialSpawn && !shown.has(player.id)) player.fogSettings.remove(TAG);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => void (shown.delete(playerId), where.delete(playerId)));
