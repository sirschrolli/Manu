// Was zwischen den Reichen und den Spielern geschehen ist – im Speicher der Welt, je Reich ein Eintrag (nur, wenn es etwas zu merken gibt):
//
//   { castle: Kennung des Bauwerks, lordless: Herrscher gefallen, by: Eroberer, since: wann, enemies: [Spieler], lost: gefallene Wachen, tribute, relief (letzter Nachschub),
//     pacts: { Spieler: { treaty: "trade"|"alliance", since, tributary, from, peace, refuse, aid, faithless, intel, rumour } }, prisoners: { Spieler: [Soldaten] },
//     envoy: wann der Gesandte fiel, sabotaged: bis wann }
//
// Zeiten sind Spielzeit (core/clock.js). Hier stehen nur Lesen und Schreiben; was daraus folgt, sagt diplomacy.js.
import { gameTime } from "../../core/clock.js";
import { book } from "../../core/store.js";

const store = book("kaw:realms", () => ({}));
export const save = () => store.touch();
/** Nachsehen, ohne etwas anzulegen. */
export const peek = id => store.data[id];
export const entry = id => (store.data[id] ??= {});
export const knownRealms = () => Object.keys(store.data);

export const conqueror = id => peek(id)?.by;
export const isConquered = id => !!peek(id)?.by;
export const isLordless = id => !!peek(id)?.lordless;
export const atWar = (id, player) => !!peek(id)?.enemies?.includes(player);
/** Alle Reiche, mit denen dieser Spieler im Krieg liegt. */
export const wars = player => knownRealms().filter(id => atWar(id, player));
export function makeEnemy(id, player) {
  const e = entry(id);
  if (e.by !== player && !e.enemies?.includes(player)) (e.enemies ??= []).push(player);
  save();
}
export function makePeace(id, player) {
  const e = entry(id);
  if (e.enemies) e.enemies = e.enemies.filter(p => p !== player);
  save();
}
export const pact = (id, player) => ((entry(id).pacts ??= {})[player] ??= {});
export const pactIf = (id, player) => peek(id)?.pacts?.[player];
export const prisoners = (id, player) => ((entry(id).prisoners ??= {})[player] ??= []);
export const prisonersIf = (id, player) => peek(id)?.prisoners?.[player] ?? [];
export const sabotaged = (id, now = gameTime()) => (peek(id)?.sabotaged ?? 0) > now;
/** So schwach schlagen die Krieger eines Reichs zu, in dem Spione am Werk waren. */
export const WEAKNESS = 0.8;

export function conquer(id, player, now = gameTime()) {
  const e = entry(id);
  Object.assign(e, { by: player, since: now, tribute: now, lordless: true });
  makePeace(id, player);
}
/** Eine Wache der Burg ist gefallen (oder ergab sich); `n` < 0: eine ist nachgerückt. */
export function losses(id, n) {
  const e = entry(id);
  e.lost = Math.max(0, (e.lost ?? 0) + n);
  save();
}
const alarms = new Map();
/** Höchstens einmal je Minute läuten die Glocken einer Burg. */
export function alarm(id, now = gameTime()) {
  if (now - (alarms.get(id) ?? -1200) < 1200) return false;
  alarms.set(id, now);
  return true;
}
/** Alles auf Anfang (für Spielleiter und Proben). */
export function reset(id) {
  const { castle } = peek(id) ?? {};
  if (castle) store.data[id] = { castle };
  else delete store.data[id];
  save();
}
