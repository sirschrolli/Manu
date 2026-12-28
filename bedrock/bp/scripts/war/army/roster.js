// Die Stammrolle: alle Soldaten aller Herren mit allem, was sie ausmacht – im Speicher der Welt, nicht am Wesen. So geht niemand verloren, wenn seine
// Gegend entladen ist, und wer weit weg ist, bekommt bei seinem Herrn einfach einen neuen Körper (men.js); der alte verschwindet, sobald er wieder lädt.
//
//   me = { n, o (Herr), t (Art), name, f (Gesicht), r (Rang), x (Erfahrung), m (Befehl), p (Posten [x, y, z]), d (Welt), at (zuletzt gesehen),
//          e (Kennung des Wesens), h (Anteil Leben 0…1), ra (Rationen), fed (Tag der letzten Mahlzeit), hu (hungert), ca (auf Schlachtzug),
//          w, s (Waffe und Schild vom Spieler: { id, name, ench, all – das ganze Stück, gear.js }), st (Kennung des Rosses), sw (bekommt ein Ross),
//          os (Rösser, die er in entladenem Land zurückließ), lv (Heerbann bis), hm (warm gegessen am),
//          lent: { o: der eigentliche Herr, until } }
import { world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { book } from "../../core/store.js";
import { worldOption } from "../../core/world_options.js";
import { PER_BARRACKS } from "./types.js";
import { barracks } from "../links.js";

const VERSION = 1;
const store = book("kaw:army", () => ({ v: VERSION, next: 1, men: {} }));

/** Schritte von Fassung zu Fassung: UPGRADES[1] macht aus 1 eine 2 … */
const UPGRADES = {};
let checked = false;
export function roster() {
  const all = store.data;
  if (!checked) {
    checked = true;
    for (; all.v < VERSION; all.v++) UPGRADES[all.v]?.(all), store.touch();
  }
  return all.men;
}
export const save = () => store.touch();

export function enlist(fields) {
  const men = roster(), n = store.data.next++;
  men[n] = { n, r: 0, x: 0, m: 0, h: 1, ra: 0, ...fields };
  save();
  return men[n];
}
export function strike(me) {
  if (!me || roster()[me.n] !== me) return;
  delete roster()[me.n];
  save();
}
export const manOf = n => roster()[n];
/** Alle Soldaten eines Herrn (auch geliehene). */
export const menOf = lord => Object.values(roster()).filter(me => me.o === lord);
/** Wie viele zählen zu seinem Heer: Verliehene bei ihrem Herrn, geliehene nicht. */
export const armySize = lord => Object.values(roster()).filter(me => (me.lent ? me.lent.o : me.o) === lord && !me.lv).length;
const most = worldOption("armyLimit", { order: 10, value: 32, choices: [8, 16, 24, 32, 48, 64, 96, 128, 192, 256] });
export const armyLimit = lord => most() + PER_BARRACKS * barracks(lord);
export const room = lord => armySize(lord) < armyLimit(lord);

answer("army", ({ player }) => armySize(player.id));

/** Der wievielte Tag seit Weltbeginn ist? */
export const today = () => Math.floor(world.getAbsoluteTime() / 24000);
