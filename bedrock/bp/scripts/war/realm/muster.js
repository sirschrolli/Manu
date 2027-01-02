// Wen ein Reich schickt und wer seine Burg bewacht (Java: war/Muster, seit 2.0): Jedes Reich hat seine Lieblingstruppen, die Reichen schicken Ritter, die Armen Fußvolk – und alle
// lernen aus früheren Kämpfen (lessons.js): gegen Bogenschützen Schilde und Reiter, gegen Schilde Äxte und Feuer, gegen Drachen Netze, gegen Reiter Spieße.
import { hash } from "../../dungeon/java.js";
import { has } from "./realms.js";
import { ROLES } from "./roles.js";

const TASTES = ["pikeman", "halberdier", "greatsword", "berserker", "longbowman", "pavisier", "firepot", "lancer", "horse_archer", "battlemage", "assassin"];
const OWN = { eisenmark: ["pikeman", "halberdier", "pavisier"], rabenstein: ["berserker", "assassin", "firepot"], dornfels: ["lancer", "horse_archer", "battlemage"], silberau: ["longbowman", "greatsword", "dragonhunter"] };
const mod = (n, m) => (n % m + m) % m;

/** Die Lieblingstruppen eines Reichs. */
export function favourites(realm) {
  if (OWN[realm.id]) return OWN[realm.id];
  if (has(realm, "cavalry")) return ["lancer", "horse_archer"];
  const h = Math.imul(hash(realm.id), 0x9E3779B9), one = has(realm, "marksmen") ? "longbowman" : TASTES[mod(h >>> 5, TASTES.length)], two = TASTES[mod((h >>> 13) + 3, TASTES.length)];
  return one === two ? [one, "halberdier"] : [one, two];
}
/** Wie gern jede Rolle mitgeschickt wird, wenn das Reich so ernst macht (`might`: 1 beim ersten Heerhaufen, dann immer mehr). */
export function weights(realm, might, lesson) {
  const out = { footman: 30, archer: 13, crossbowman: 9, pikeman: 9, halberdier: 6 }, more = (role, by) => (out[role] = (out[role] ?? 0) + by), scale = (by, ...roles) => roles.forEach(role => role in out && (out[role] *= by));
  if (might >= 2) Object.assign(out, { hound: 6, knight: 9, longbowman: 6, pavisier: 4, greatsword: 5, berserker: 5, firepot: 3 });
  if (might >= 3) Object.assign(out, { lancer: 5, horse_archer: 4, battlemage: 2.5, assassin: 2.5 });
  if (realm) {
    for (const role of favourites(realm)) more(role, 18);
    if (has(realm, "cavalry")) more("lancer", 9), more("knight", 9);
    if (has(realm, "marksmen")) scale(1.8, "archer", "longbowman", "crossbowman", "pavisier");
    if (has(realm, "poor_aim")) scale(0.5, "archer", "longbowman", "crossbowman", "pavisier");
    if (has(realm, "rich")) scale(1.6, "knight", "lancer", "battlemage", "greatsword");
    if (has(realm, "poor")) scale(0.5, "knight", "lancer", "battlemage"), scale(1.4, "footman");
    if (has(realm, "stalwart")) scale(1.4, "halberdier", "pikeman", "knight");
  }
  const { arrows = 0, blades = 0, shield = 0, riding = 0, dragons = 0 } = lesson ?? {};
  for (const [role, by] of [["footman", 14 * arrows], ["pavisier", 9 * arrows], ["assassin", 5 * arrows], ["lancer", 6 * arrows], ["berserker", 12 * shield], ["firepot", 8 * shield], ["pikeman", 12 * riding + 6 * blades],
    ["halberdier", 10 * riding], ["dragonhunter", 16 * dragons], ["longbowman", 9 * dragons + 7 * blades], ["crossbowman", 9 * blades]]) if (by > 0) more(role, by);
  return Object.fromEntries(Object.entries(out).filter(([role, weight]) => weight > 0 && ROLES[role]));
}
/**
 * Ein Trupp aus `size` Leuten: vorneweg ein Hauptmann (bei großen Trupps je sechzehn Mann einer), ab acht Leuten ein Bannerträger, ab zehn ein Trommler und ein Heiler, der Rest nach
 * dem Geschmack des Reichs.
 */
export function troop(realm, size, might, lesson, random = Math.random) {
  const out = [], add = (role, n) => {
    for (let i = 0; i < n; i++) out.push(role);
  };
  add("captain", Math.max(1, Math.round(size / 16)));
  add("bannerman", Math.floor(size / 16) + (size % 16 >= 8 ? 1 : 0));
  for (let i = 0; i < Math.floor(size / 18) + (size % 18 >= 10 ? 1 : 0); i++) out.push("healer", "drummer");
  const table = Object.entries(weights(realm, might, lesson)), sum = table.reduce((n, [, weight]) => n + weight, 0);
  while (out.length < size) {
    let roll = random() * sum;
    for (const [role, weight] of table) if ((roll -= weight) <= 0) {
      out.push(role);
      break;
    }
  }
  const men = out.slice(0, Math.max(1, size)), lone = men.indexOf("hound"), footman = men.lastIndexOf("footman");
  // Hunde jagen zu zweit: Ist einer allein, bleibt dafür ein Fußknecht daheim
  if (lone >= 0 && lone === men.lastIndexOf("hound") && footman >= 0) men[footman] = "hound";
  // Streitwagen: Reiche mit viel Reiterei schicken auf zwanzig Mann einen, die anderen nur in großen Haufen und nicht immer
  if (realm && ROLES.chariot && might >= 3 && size >= 12) {
    const riders = has(realm, "cavalry") || favourites(realm).includes("lancer"), wagons = riders ? Math.floor((size + 8) / 20) : size >= 24 && random() < 1 / 3 ? 1 : 0;
    for (let i = 0; i < wagons; i++) {
      const spare = men.lastIndexOf("footman");
      if (spare >= 0) men[spare] = "chariot";
    }
  }
  return men;
}
/** Wer einen Posten der Burg wirklich besetzt: auch die Lieblingstruppen des Reichs, ein Heiler, ein Trommler; im Thronsaal hält die Leibgarde Wache. `roll`: 0 bis 99. */
export function post(realm, role, roll = Math.floor(Math.random() * 100)) {
  const liked = favourites(realm), pick = liked[Math.floor(Math.random() * liked.length)];
  if (role === "footman") {
    if (roll < 36) return "footman";
    if (roll < 71) return ROLES[pick].ranged || ROLES[pick].mounted || pick === "assassin" ? "halberdier" : pick;
    return roll < 81 ? "pikeman" : roll < 87 ? "halberdier" : roll < 90 ? "healer" : roll < 92 ? "drummer" : roll < 94 ? "bannerman" : ROLES.hound ? "hound" : "halberdier";
  }
  if (role === "archer") return roll < 58 && !liked.includes("longbowman") ? "archer" : roll < 88 ? "longbowman" : liked.includes("firepot") ? "firepot" : "archer";
  if (role === "crossbowman") return roll < 80 ? "crossbowman" : liked.includes("battlemage") ? "battlemage" : "dragonhunter";
  if (role === "knight") return roll < 45 ? "knight" : "guard";
  return role;
}
/** Wie viele Leute ein Heerhaufen hat: sieben beim ersten, dann immer mehr; große Siedlungen locken mehr an. */
export function bandSize(realm, number, tier, most) {
  const host = realm && has(realm, "host") ? 3 : 0, bonus = realm ? ({ keep: -2, castle: -1 }[realm.seat] ?? 0) + host : 0;
  return Math.max(5, Math.min(most + host, 6 + number + tier + bonus));
}
