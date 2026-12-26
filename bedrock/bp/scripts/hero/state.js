// Was über einen Helden gespeichert ist, und die Stufenkurve (dieselbe wie in der Java-Mod: HeroLevel). Reine Rechnerei – Feiern, Wirkungen und
// Fenster stehen in den anderen Dateien.
import { LEVEL, NODES } from "../data/hero.js";
import { playerBook } from "../core/store.js";

/** Fassung der gespeicherten Helden (Bedrock beginnt bei 1; die Knoten stehen mit Namen darin, nicht mit Nummern). */
const VERSION = 1;

const fresh = () => ({
  v: VERSION,
  xp: 0,
  /** Knoten -> Punkte (nur, wo welche stecken) */
  skills: {},
  /** Talentpunkte, die ein Spielleiter dazugab */
  gift: 0,
  /** entdeckte Biome */
  biomes: [],
  /** aufgenommene Kristalle */
  crystals: { heart: 0, mana: 0 },
  /** gewählte Fähigkeit und wann jede wieder bereit ist (Spielzeit) */
  ability: { chosen: "", ready: {} },
  /** Spielzeit, zu der das Licht der Unsterblichkeit zuletzt half (−1: noch nie) */
  light: -1,
  deaths: 0,
  /** bis dahin (Spielzeit) sind die Schläge nach einem Tod schwächer (−1: gerade gestorben) */
  weak: 0,
  /** in einer Hardcore-Welt gestorben: sieht nur noch zu */
  fallen: false,
  /** Einstellungen des Spielers, siehe settings.js */
  settings: {},
});
export const heroes = playerBook("kaw:hero", fresh);
export const newHero = fresh;

/** Ergänzt, was einem Helden aus einer älteren Fassung fehlt; Punkte in Knoten, die es nicht mehr gibt, kommen zurück. */
export function complete(player) {
  const data = heroes.of(player);
  for (const [key, value] of Object.entries(fresh())) data[key] ??= value;
  for (const name of Object.keys(data.skills)) if (!NODES[name]) delete data.skills[name];
  data.v = VERSION;
  return data;
}

export const hero = player => heroes.of(player);
export const save = player => heroes.touch(player);
/** Sofort – wo ein Gegenstand gegen einen Eintrag getauscht wird (ein Kristall gegen ein Herz, Münzen gegen einen leeren Baum), siehe core/store.js. */
export const saveNow = player => heroes.now(player);

// ------------------------------------------------------------------------------------------------ die Kurve
const early = level => (level <= 1 ? 0 : Math.round(LEVEL.CURVE * (level - 1) ** LEVEL.CURVE_POWER));

/** Die Kurve bis 3.7 der Java-Mod (Stufe 1 bis 500), auch zwischen den Stufen. */
function legacy(level) {
  if (level <= 1) return 0;
  if (level <= LEVEL.LEGEND_LEVEL) return LEVEL.CURVE * (level - 1) ** LEVEL.CURVE_POWER;
  const n = level - LEVEL.LEGEND_LEVEL;
  const step = early(LEVEL.LEGEND_LEVEL) - early(LEVEL.LEGEND_LEVEL - 1);
  return early(LEVEL.LEGEND_LEVEL) + n * step + (LEVEL.LATE_GROWTH * n * (n + 1)) / 2;
}

/** Erfahrung für jede Stufe: Stufe n braucht so viel wie die (n + 1)-te der alten Zählung, die bei 1 begann. */
const TOTALS = Array.from({ length: LEVEL.MAX_LEVEL + 1 }, (_, level) => {
  if (!level) return 0;
  const before = Math.round(legacy(1 + (level * (LEVEL.LEGACY_MAX_LEVEL - 1)) / (LEVEL.MAX_LEVEL - 1)));
  return Math.round(LEVEL.STEEPER * (before + LEVEL.STEP_BASE * level));
});

/** So viel Heldenerfahrung braucht diese Stufe insgesamt (Stufe 1: 170, Stufe 1000: rund 31,5 Millionen). */
export const total = level => TOTALS[Math.max(0, Math.min(LEVEL.MAX_LEVEL, Math.floor(level)))];

export function levelFor(xp) {
  let low = 0, high = LEVEL.MAX_LEVEL;
  while (low < high) {
    const middle = (low + high + 1) >> 1;
    if (xp >= TOTALS[middle]) low = middle;
    else high = middle - 1;
  }
  return low;
}

/** Wie weit der Weg zur nächsten Stufe gegangen ist (0 bis 1). */
export function progress(xp) {
  const level = levelFor(xp);
  return level >= LEVEL.MAX_LEVEL ? 1 : Math.max(0, Math.min(1, (xp - TOTALS[level]) / (TOTALS[level + 1] - TOTALS[level])));
}

export const levelOf = player => levelFor(hero(player).xp);

/** Punkte in einem Knoten. */
export const rank = (player, node) => hero(player).skills[node] ?? 0;
export const has = (player, node) => rank(player, node) > 0;

// ------------------------------------------------------------------------------------------------ alte Talente
const TIERS = {};
for (const [name, node] of Object.entries(NODES)) if (node.t && (node.tier ?? 0) <= 2) (TIERS[node.t] ??= [])[node.tier ?? 0] = name;

/** Punkte eines alten Talents: Grundknoten, Meisterschaft und Großmeisterschaft zusammen (0 bis 80). */
export const talentPoints = (data, talent) => TIERS[talent].reduce((sum, node) => sum + (data.skills[node] ?? 0), 0);

/** So viele Punkte der Meisterschaft sind `points` wert: 21 bis 40 ganz, die der Großmeisterschaft halb. */
export const mastered = points => Math.max(0, Math.min(points, LEVEL.GRAND) - LEVEL.MASTERY) + LEVEL.GRAND_SHARE * Math.max(0, points - LEVEL.GRAND);
/** … und wenn jeder gleich zählt (die der Großmeisterschaft halb). */
export const counted = points => Math.min(points, LEVEL.GRAND) + LEVEL.GRAND_SHARE * Math.max(0, points - LEVEL.GRAND);
