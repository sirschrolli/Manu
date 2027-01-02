// Zahlen für Texte: Komma und Tausenderpunkt setzt die Sprache des Spielers (das Script kennt sie nicht, darum als Bausteine).
import { t } from "../core/text.js";

/** 1234567 -> „1.234.567“ (deutsch) oder „1,234,567“ (englisch). */
export function number(value) {
  const n = Math.round(value);
  if (Math.abs(n) < 1000) return String(n);
  return t("kaw.hero.thousands", number(Math.trunc(n / 1000)), String(Math.abs(n % 1000)).padStart(3, "0"));
}

/** Höchstens `digits` Nachkommastellen: 2.5 -> „2,5“ oder „2.5“. */
export function decimal(value, digits = 1) {
  const f = 10 ** digits, n = Math.round(Math.abs(value) * f + 1e-6), whole = Math.floor(n / f);
  const rest = String(n % f).padStart(digits, "0").replace(/0+$/, "");
  const sign = value < 0 && n ? "-" : "";
  return rest ? t("accessory.kingdomsatwar.decimal", sign + whole, rest) : sign + whole;
}

/** Ticks als „2:05“ (ab einer Minute) oder „34 s“. */
export function clockText(ticks) {
  const seconds = Math.ceil(ticks / 20);
  return seconds < 60 ? `${seconds} s` : `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
}
