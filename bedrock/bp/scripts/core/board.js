// Fenster mit eigenem Aufbau, so wie sie in Java aussehen: die Siedlung mit ihren Reitern, der Handel, … Gemalt werden sie von tools/kaw/board_ui.py (was wo sitzt: boards.py), hier füllt ein
// Script ihre Plätze nach Namen:
//
//   if (pictured(player)) return board(player, "siedlung", { title: town.name, again: () => openTown(player, town), slots: {
//     stufe: join("§l", tierName(stage)),                                 nur ein Text
//     stufe_balken: { bar: ["gruen", 0.4] },                              ein Balken: Farbe, wie voll
//     stimmung: { text: t("…"), icon: `${ART}stimmung_calm` },            Text und Bild
//     heuern0: { run: () => hire(player, town, "builder") },              ein Knopf (ohne `run` ist er stumpf, mit look: 3 der gewählte)
//     tipp0: { text: lines(…), run: … } } });                             der Hinweis unter der Maus, auf Wunsch mit Klick
//
// Wer mit den Fingern spielt, hat keine Maus, die über etwas stehen könnte, und wer die einfachen Fenster eingestellt hat, sieht keine Zeichnung: Für beide bleiben die Listen (`pictured`: nein).
import { ART, BOARDS } from "../data/boards.js";
import { G as SIGNS } from "../data/town_glyphs.js";
import { lookKeys, short } from "./body.js";
import { split } from "./coins.js";
import { onGamepad, onKeyboard, pretends } from "./device.js";
import { ink } from "./ink.js";
import { drawn, grid, homeOf, rehearsed } from "./menu.js";
import { join, suited } from "./text.js";

export { ART };
/** Sieht dieser Spieler die Fenster mit eigenem Aufbau? (Eine Probe, die mit Textstücken antwortet, bekommt die Listen, solange sie kein Gerät vorgibt: Ein simulierter Spieler hat dem Spiel
 *  nach eine Tastatur.) */
export const pictured = player => !!drawn(player) && (onKeyboard(player) || onGamepad(player)) && (pretends(player) || !rehearsed(player));

/** Der erste Knopf jedes Fensters: Zu sehen ist er nur, wenn ein Gerät die Zeichnung nicht kennt; dann stellt er auf die Listen um (hero/look.js trägt ihn ein). */
let plainly;
export const plainWay = make => void (plainly = make);

/** Ein Text – oder ein Platz mit Text, Bild, Balken und Klick? */
const cellOf = value => (value === null || typeof value !== "object" || value.translate !== undefined || value.rawtext || Array.isArray(value) ? { text: value } : value);

/**
 * Zeigt das Fenster `name` und tut, was gewählt wurde. `slots`: Platz -> Text oder { text, icon, bar, look, run, night }; was `undefined`, `false` oder 0 ist, bleibt leer; `night`: Dieser Text steht
 * ausnahmsweise auf dunklem Grund (welche es immer tun, weiß data/boards.js). `focus`: Hier steht mit dem Controller die Auswahl. `again`: zeigt dasselbe noch einmal (nach dem Umstellen auf Listen). `quick`: Namen der Plätze, die ein schneller zweiter Klick drücken darf (Reiter, Blättern).
 */
export function board(player, name, { title, slots, focus, again, quick = [] }) {
  const { mark, at, night, count } = BOARDS[name], dark = new Set(night), cells = new Array(count);
  const way = homeOf(player, title);
  if (way && at.zurueck) slots = { zurueck: { text: way.text, run: way.run }, ...slots };
  for (const [place, value] of Object.entries(slots)) {
    if (!value) continue;
    const i = at[place];
    if (i === undefined) throw new Error(`Fenster ${name}: Den Platz ${place} gibt es nicht`);
    const { text, icon, bar, look, run, night: own } = cellOf(value);
    if (bar) cells[i] = { place, icon: `${ART}balken_${bar[0]}`, ready: `k${1000 - Math.round(1000 * Math.max(0, Math.min(1, bar[1])))}` };
    else {
      const signs = `${run ? "§a" : "§c"}§${look ?? (place === focus && onGamepad(player) ? 1 : 0)}§r`;
      cells[i] = { place, text, icon, run, ready: { rawtext: [{ text: signs }, ...ink(suited(player, Array.isArray(text) ? join(...text) : text ?? ""), own || dark.has(i) ? "dark" : "light").rawtext] } };
    }
  }
  cells[0] = plainly?.(player, again ?? (() => undefined));
  return grid(player, { page: mark, title: join("§l", title), cells, quick: new Set(quick.map(place => at[place])) });
}

/** Ein Betrag wie in Java: kleine Münzen, dahinter die Zahl. `color` färbt die Zahlen (rot, wenn das Geld nicht reicht). */
export function coins(amount, color = "") {
  const parts = split(amount).filter(({ n }) => n), shown = parts.length ? parts : [{ coin: { id: "bronze" }, n: 0 }];
  return join(...shown.flatMap(({ coin, n }, i) => [`${i ? " " : ""}§f${SIGNS[coin.id]}§r${color}${n}`]), color ? "§r" : "");
}
/** Ein Haken oder ein Kreuz. */
export const tick = yes => (yes ? "§2✔§r" : "§4✘§r");
/** Der Pfad zum Gesicht eines Bürgers, Dorfbewohners, Reisenden oder Soldaten: `face("citizen", "builder", 0)` (gibt es das Bild nicht, bleibt der Platz leer). */
const FOLDER = { citizen: "", villager: "dorf_", traveler: "reise_", soldier: "soldat_" };
export const face = (kind, who, look = 0) => `${ART}gesicht/${FOLDER[kind]}${who}_${look + 1}`;
/** Das Gesicht dessen, der vor einem steht (Händler, Auftraggeber); undefined: Von ihm gibt es keins. Die Gestalten zählen ab null, die vierte trägt die Haut der dritten. */
export function portrait(entity) {
  const kind = short(entity), [who = "", look] = (lookKeys(entity)[0] ?? "").split("/");
  if (kind === "wandering_trader") return face("villager", "traveler", entity.getDynamicProperty("kaw:look") ?? 0);
  if (kind === "mermaid") return `${ART}gesicht/meer_${look}`;
  if (kind === "dungeon_trader" || kind === "archaeologist") return face("villager", kind, Number(who));
  if (kind === "guild_herald") return face("villager", "herald", Number(who));
  if (FOLDER[kind] !== undefined) return who ? face(kind, who, Math.min(2, Number(look))) : undefined;
  return { goblin_trader: `${ART}gesicht/goblin`, vampire: `${ART}gesicht/vampir` }[kind];
}
