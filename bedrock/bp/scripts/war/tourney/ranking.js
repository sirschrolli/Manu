// Die Rangliste der Turnierritter (Java: tourney/Ranking): je zwei Ritter aus jedem großen Reich, je einer aus höchstens acht kleineren, die jemand kennt, und
// die Spieler, die in den Schranken geritten sind. Ruhm ist eine Wertungszahl wie beim Schach: Wer einen Stärkeren schlägt, gewinnt viel. Die Ritter der
// Reiche reiten auch ohne Spieler jeden Tag zwei Tjoste gegeneinander – die Liste bleibt in Bewegung.
//
// Ein Eintrag: { n: Name, r: Reich ("" bei Spielern), f: Frau, m: Ruhm, b: Tjoste, w: gewonnen, t: Turniersiege }
import { world } from "@minecraft/server";
import { book } from "../../core/store.js";
import { t } from "../../core/text.js";
import { chance, pick, rand, randInt } from "../../core/vec.js";
import { randomName } from "../army/names.js";
import { colored, greatRealms, has, realmOf, shortName } from "../realm/realms.js";

export const START = 1000, K = 32, K_DAILY = 20;
const MAX_LESSER = 8, DAILY_BOUTS = 2;

export const store = book("kaw:tourney", () => ({ riders: {}, last: {}, running: {} }));
export const save = () => store.touch();
export const today = () => Math.floor(world.getAbsoluteTime() / 24000);
export const riderOf = key => store.data.riders[key];
export const isPlayer = entry => !entry.r;
export const knightKey = (realm, n) => `${realm.id}#${n}`;

/** Wie viel Ruhm ein Ritter anfangs hat: die großen Reiche mehr, ihr erster Ritter noch mehr; ein Reich von Reitern hilft. */
function startRating(realm, n) {
  return (realm.great ? 1120 : 1000) + (n ? 0 : 60) + randInt(-60, 60) + (has(realm, "cavalry") ? 80 : has(realm, "stalwart") ? 30 : 0) - (has(realm, "undermanned") ? 30 : has(realm, "quarrelsome") ? 20 : 0);
}
function addKnight(realm, n) {
  const key = knightKey(realm, n), female = chance(1 / 7);
  store.data.riders[key] ??= { n: randomName(female), r: realm.id, f: female, m: startRating(realm, n), b: 0, w: 0, t: 0 };
}
/** Die Ritter der großen Reiche und der kleineren aus `seen` (Kennungen) stehen auf der Liste. */
export function ensureRoster(seen = []) {
  const { riders } = store.data;
  for (const realm of greatRealms()) for (const n of [0, 1]) if (!riders[knightKey(realm, n)]) addKnight(realm, n);
  let lesser = Object.values(riders).filter(entry => entry.r && !realmOf(entry.r)?.great).length;
  for (const id of seen) {
    const realm = realmOf(id);
    if (lesser >= MAX_LESSER) break;
    if (!realm || realm.great || riders[knightKey(realm, 0)]) continue;
    addKnight(realm, 0);
    lesser++;
  }
  save();
}
/** Der Eintrag eines Spielers; sein Name wird aufgefrischt. */
export function playerEntry(player) {
  const entry = store.data.riders[player.id] ??= { n: player.name, r: "", m: START, b: 0, w: 0, t: 0 };
  entry.n = player.name;
  save();
  return entry;
}
/** „Konrad von Eisenmark“ (das Reich in seiner Farbe), bei Spielern der Name. `after`: die Farbe, die danach weitergilt. */
export function nameOf(entry, after = "§r") {
  const realm = entry?.r && realmOf(entry.r);
  return realm ? t("tourney.kingdomsatwar.knight_name", entry.n, colored(realm, shortName(realm), after)) : { text: entry?.n ?? "?" };
}
/** Wie geübt er in den Schranken ist: 0 (bei 800 Ruhm) bis 1 (bei 1600) – danach trifft er und hält er sich im Sattel. */
export const skillOf = entry => (entry ? Math.min(1, Math.max(0, (entry.m - 800) / 800)) : 0.5);
/** Alle nach Ruhm: [[Kennung, Eintrag], …] */
export const sorted = () => Object.entries(store.data.riders).filter(([, e]) => !e.r || realmOf(e.r)).sort(([a, x], [b, y]) => y.m - x.m || y.t - x.t || y.w - x.w || (a < b ? -1 : 1));
export const rankOf = key => sorted().findIndex(([id]) => id === key) + 1;

/** Wie sicher einer mit Ruhm `a` gegen einen mit `b` gewinnt. */
export const expected = (a, b) => 1 / (1 + 10 ** ((b - a) / 400));
export function bout(winner, loser, k = K) {
  const delta = Math.max(1, Math.round(k * (1 - expected(winner.m, loser.m))));
  winner.m += delta;
  loser.m -= delta;
  winner.b++;
  winner.w++;
  loser.b++;
  save();
}
/** Ein neuer Tag: Die Ritter reiten untereinander. */
export function newDay(day = today()) {
  const own = store.data, first = own.day === undefined;
  if (own.day === day) return;
  own.day = day;
  save();
  const knights = Object.values(own.riders).filter(entry => entry.r);
  if (first || knights.length < 2) return;
  for (let i = 0; i < DAILY_BOUTS; i++) {
    const a = pick(knights), b = pick(knights);
    if (a === b) continue;
    if (rand(0, 1) < expected(a.m, b.m)) bout(a, b, K_DAILY);
    else bout(b, a, K_DAILY);
  }
}
export const mayRide = (player, day = today()) => (store.data.last[player.id] ?? -1) < day;
export const rode = (player, day = today()) => void ((store.data.last[player.id] = day), save());
export const forgetDay = player => void (delete store.data.last[player.id], save());
