// Was die Geschichte sich merkt: je Welt der Stand des Siegels, der Nester und der großen Siege, je Spieler seine Ziele und was er schon
// gehört hat (wie `SealState`, `LairRecords`, `StoryProgress` in Java).
import { GameMode } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { book, playerBook } from "../core/store.js";
import { chapterOf, ELEMENTS } from "./chapters.js";

export const DORMANT = 0, AWAKE = 1, DEFEATED = 2;
/** Ziele, die der ganzen Welt gehören: Wer später dazukommt, steigt dort ein, wo sie gerade steht. */
const SHARED = new Set(["nyxar_defeated", "king_defeated", "eater_defeated", "creator_defeated"]);

export const seal = book("kaw:seal", () => ({
  v: 1,
  inserted: [],          // Elemente, deren Splitter im Monolithen stecken
  broken: false,
  breaking: -1,          // Fortschritt des Siegelbruchs in Ticks (-1: läuft nicht)
  center: null,          // Mitte des Siegelkreises, sobald sie bekannt ist
  won: [],               // große Siege (Ziele aus SHARED)
  lairs: {},             // Element -> { phase, center }
  bosses: {},            // Kennung -> wie oft in dieser Welt besiegt
  ordered: true,         // die Geschichte geht der Reihe nach (abschaltbar)
}));

export const own = playerBook("kaw:story", () => ({ v: 1, flags: [], found: [], places: [], card: -1, told: [], quiet: 0, moments: true, guide: null }));

/** Setzt oder liest ein Ziel eines Spielers. */
export const has = (player, flag) => (SHARED.has(flag) ? seal.data.won.includes(flag) : own.of(player).flags.includes(flag));

/** Setzt ein Ziel; wahr, wenn es neu ist. */
export function reach(player, flag) {
  if (SHARED.has(flag)) return win(flag);
  const mine = own.of(player);
  if (mine.flags.includes(flag)) return false;
  mine.flags.push(flag);
  own.touch(player);
  return true;
}

export function win(flag) {
  if (seal.data.won.includes(flag)) return false;
  seal.data.won.push(flag);
  seal.touch();
  return true;
}

export const lair = element => seal.data.lairs[element] ?? { phase: DORMANT, center: null };
/** Ein besiegtes Nest bleibt besiegt. */
export function setLair(element, change) {
  const old = lair(element);
  seal.data.lairs[element] = { ...old, ...change, phase: old.phase === DEFEATED ? DEFEATED : change.phase ?? old.phase };
  seal.touch();
}
export const defeated = () => ELEMENTS.filter(element => lair(element).phase === DEFEATED).length;

/** Der Stand der Geschichte für einen Spieler (siehe chapters.js). */
export const stateOf = player => ({
  has: flag => has(player, flag),
  broken: seal.data.broken,
  inserted: seal.data.inserted.length,
  defeated: defeated(),
  card: own.of(player).card,
});

export const current = player => chapterOf(stateOf(player));

/** Nichts ist verschlossen: im Kreativmodus, für Zuschauer und wenn der Gastgeber die Reihenfolge abgeschaltet hat. */
export const unbound = player => !seal.data.ordered || [GameMode.Creative, GameMode.Spectator].includes(player.getGameMode());

/** Merkt sich, dass der Erzähler diesen Augenblick erzählt hat; falsch, wenn er es schon tat. */
export function tellOnce(player, moment) {
  const mine = own.of(player);
  if (mine.told.includes(moment)) return false;
  mine.told.push(moment);
  own.touch(player);
  return true;
}

/** Zurück auf Anfang (Befehl und Proben). */
export function resetPlayer(player) {
  const given = has(player, "chronicle_given");
  Object.assign(own.of(player), { flags: given ? ["chronicle_given"] : [], found: [], places: [], card: -1, told: [], quiet: 0, guide: null, step: undefined });
  own.touch(player);
}
export function resetWorld() {
  Object.assign(seal.data, { inserted: [], broken: false, breaking: -1, won: [], lairs: {}, bosses: {} });
  seal.touch();
}

/** Ein neues Kapitel hat begonnen: Die anderen Themen erfahren es (Musik, Fortschritte). */
export const announce = (player, chapter) => emit("story", { player, chapter: chapter.id, index: chapter.index });
