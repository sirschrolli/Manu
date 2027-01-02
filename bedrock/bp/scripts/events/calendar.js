// Der Kalender (season/SeasonCalendar und Seasons der Java-Mod): Ein Jahr hat vier Jahreszeiten, von Haus aus zu je 32 Tagen; es beginnt mit dem Frühling
// am ersten Tag einer Welt. Wie lang sie sind, stellen Spielleiter ein (events/admin.js). Damit dabei nichts springt, geht der Kalender der Uhr der Welt um
// einige Tage voraus: Die laufende Jahreszeit bleibt, und von ihr ist so viel vorbei wie zuvor (Tag 3 von 8 wird Tag 12 von 32).
// Nur Rechnung – was die Jahreszeiten bewirken, steht in seasons.js.
import { book } from "../core/store.js";
import { trail } from "../core/time.js";
import { day } from "./clock.js";

/** So viele Tage hat ein Mond, von Vollmond zu Vollmond. In diesem Takt kommen Feste und Angelwettbewerbe, gleich wie lang die Jahreszeiten sind. */
export const MOON = 8;
/** So viele Tage kann eine Jahreszeit haben (`seasonDays` der Java-Mod). */
export const LENGTH = { usual: 32, min: 4, max: 120 };
export const SEASONS = ["spring", "summer", "autumn", "winter"];
/** Farbe im Text und Zeichen im Kalender. */
export const SEASON_COLOR = { spring: "§a", summer: "§e", autumn: "§6", winter: "§b" };

const mod = (a, n) => ((a % n) + n) % n;
const nth = ({ days: length, ahead }, d) => mod(Math.floor((d + ahead) / length), SEASONS.length);
const dayOf = ({ days: length, ahead }, d) => mod(d + ahead, length);

/**
 * Der Kalender `from` ({ days: so viele Tage hat eine Jahreszeit, ahead: um so viele geht er der Uhr voraus }) mit `length` Tagen je Jahreszeit, in dem
 * am Tag `today` alles weitergeht, wo es war. Am allerersten Tag beginnt das Jahr.
 */
export function stretch(from, length, today) {
  if (length === from.days) return from;
  const at = today + from.ahead <= 0 ? 0 : Math.max(0, Math.floor((dayOf(from, today) + 1) * length / from.days) - 1);
  return { days: length, ahead: mod(nth(from, today) * length + at - today, SEASONS.length * length) };
}

/** Bis 1.0.12 hatte jede Jahreszeit acht Tage: Welten von damals haben noch keinen Kalender und bekommen ihren beim ersten Nachsehen. (Neue auch: Ihr erster Tag ist und bleibt der erste.) */
const saved = book("kaw:calendar", () => ({ days: 0, ahead: 0 }));
const calendar = () => (saved.data.days ? saved.data : arrange(LENGTH.usual));
function arrange(length) {
  const today = day(), before = saved.data.days ? { ...saved.data } : { days: MOON, ahead: 0 };
  Object.assign(saved.data, stretch(before, length, today));
  saved.now();
  const say = known => `${SEASONS[nth(known, today)]}, Tag ${dayOf(known, today) + 1} von ${known.days}`;
  if (today > 0) trail.note?.(`Kalender am Tag ${today + 1} der Welt: aus ${say(before)} wird ${say(saved.data)}`);
  return saved.data;
}
/** Nur für Proben: stellt diesen Kalender ein (ohne Angabe: noch keinen, wie in einer Welt von 1.0.12) und gibt den bisherigen zurück. */
export function pretendCalendar(known = { days: 0, ahead: 0 }) {
  const before = { ...saved.data };
  Object.assign(saved.data, known);
  return before;
}
/** Von jetzt an dauert jede Jahreszeit so viele Tage; die laufende geht an derselben Stelle weiter. */
export function setLength(length) {
  const wanted = Math.round(Math.max(LENGTH.min, Math.min(LENGTH.max, length)));
  if (wanted !== days()) arrange(wanted);
}

/** So viele Tage dauert in dieser Welt eine Jahreszeit. */
export const days = () => calendar().days;
export const seasonOf = d => SEASONS[nth(calendar(), d)];
/** Der wievielte Tag der Jahreszeit (ab 0). */
export const dayInSeason = d => dayOf(calendar(), d);
export const season = () => seasonOf(day());
/** In so vielen Tagen färbt sich das Laub um. */
export const turnDays = () => Math.max(1, Math.min(6, Math.floor(days() * 3 / 8)));
/** Der Tag, an dem die nächste solche Jahreszeit beginnt. */
export function nextStart(name, from = day()) {
  let d = from - dayInSeason(from);
  do d += days(); while (seasonOf(d) !== name);
  return d;
}
/**
 * Kehrt dieser Tag einmal in jedem Mond wieder, als der `at`-te nach Vollmond? Sind die Jahreszeiten kürzer als ein Mond, zählt stattdessen der Tag der
 * Jahreszeit – sonst fiele manches Fest nie.
 */
export const monthly = (d, at) => (days() < MOON ? dayInSeason(d) === Math.floor(at * days() / MOON) : mod(d, MOON) === at);
/** In wie vielen Tagen der nächste solche ist (0: heute). */
export function untilMonthly(at, from = day()) {
  let d = from;
  while (!monthly(d, at)) d++;
  return d - from;
}
