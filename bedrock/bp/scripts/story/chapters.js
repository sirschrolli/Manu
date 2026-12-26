// Die Kapitel der Geschichte „Das Siegel“ als reine Rechnung: welches Kapitel zu welchem Stand gehört, was schon offen ist und was der
// Erzähler dazu sagt (wie `Story`, `StoryGate` in Java). Nichts hier fasst die Welt an.
//
// Ein Stand: { has(ziel) → boolean, broken (Siegel gebrochen), inserted (Splitter im Kreis), defeated (freie Drachen), card (zuletzt
// gesehenes Kapitel) }. Ziele: chronicle_given, chronicle_read, table_placed, recruited, found_circle, entered_shadow, crowned, town_founded,
// nyxar_defeated, entered_void, king_defeated, entered_abyss, eater_defeated, creator_defeated, saw_circle.
import { STORY } from "../data/story.js";

/** Die sechs Drachenarten in der Reihenfolge der Java-Mod; die Ringfolge der Monolithen steht in seal.js. */
export const ELEMENTS = ["fire", "ice", "lightning", "nature", "earth", "water"];

export const CHAPTERS = (STORY.chapters ?? []).map(([id, numeral], index) => ({ id, numeral, index, dragon: id.startsWith("dragon_") }));
const byId = new Map(CHAPTERS.map(chapter => [chapter.id, chapter]));
export const chapter = id => (typeof id === "number" ? CHAPTERS[Math.max(0, Math.min(CHAPTERS.length - 1, id))] : byId.get(id));

/** Steht das Königreich (Kapitel I)? Eine Siedlung und der erste Getreue – oder die Welt ist schon weiter. */
export const kingdom = ({ has, inserted, defeated }) => (has("recruited") && has("town_founded")) || defeated > 0 || inserted > 0;

/** Das Kapitel zu einem Stand. Hinter dem Tor zählt immer das Weiteste. */
export function chapterOf(state) {
  const { has, broken, inserted, defeated } = state;
  if (!broken) {
    if (has("found_circle") || inserted > 0) return chapter(`dragon_${Math.max(0, Math.min(5, defeated)) + 1}`);
    return chapter(kingdom(state) ? "chronicle" : "kingdom");
  }
  if (has("creator_defeated")) return chapter("end");
  if (has("eater_defeated")) return chapter("creator");
  if (has("king_defeated") || has("entered_abyss")) return chapter("abyss");
  if (has("entered_void")) return chapter("void");
  if (has("nyxar_defeated")) return chapter(has("crowned") ? "void" : "crown");
  return chapter(has("entered_shadow") ? "nyxar" : "seal");
}

/** Ist dieser Abschnitt offen? `dragons`: die Drachen lassen sich wecken, `shadow`: das Tor, `void`: das Herz öffnet einen Riss, `abyss`, `creator`. */
export function open(step, { has, broken, inserted, defeated }) {
  const any = (...flags) => flags.some(has);
  switch (step) {
    case "dragons": return has("found_circle") || broken || inserted > 0 || defeated > 0;
    case "shadow": return broken;
    case "void": return any("crowned", "entered_void", "entered_abyss", "king_defeated", "eater_defeated", "creator_defeated");
    case "abyss": return any("king_defeated", "entered_abyss", "eater_defeated", "creator_defeated");
    case "creator": return any("eater_defeated", "creator_defeated");
    default: return true;
  }
}

/** Was der Erzähler zu einem Kapitel sagt (Zeilen); `fallen`: das Element des eben befreiten Drachen. */
export function narration(id, fallen, { has, defeated = 0, card = -1 }) {
  const found = chapter(id);
  if (found.dragon) {
    const done = Math.max(Math.min(6, defeated), found.index - chapter("dragon_1").index);
    const parts = fallen ? [`fallen_${fallen}`] : [];
    parts.push(done >= 6 ? "all_fallen" : done === 0 ? "dragon_1" : `remaining_${6 - done}`);
    return parts;
  }
  switch (id) {
    case "kingdom": case "chronicle": case "seal": case "end": return [id];
    case "nyxar": return ["shadow"];
    case "crown": return ["nyxar", "crown"];
    // Wer schon gekrönt war, als Nyxar fiel, hört beides hintereinander; wer durch den Riss eines anderen trat, hört vom Ort statt vom Sieg
    case "void": return has("entered_void") ? ["void"] : card < chapter("crown").index ? ["nyxar", "crowned"] : ["crowned"];
    case "abyss": return [has("king_defeated") ? "king_fallen" : "abyss"];
    case "creator": return ["eater_fallen", "creator"];
    default: return [];
  }
}

/** Die Abschnitte der Chronik (die Drachen-Kapitel stehen gemeinsam). */
export const PARTS = [
  { id: "prolog", first: "prolog" }, { id: "kingdom", first: "kingdom" }, { id: "chronicle", first: "chronicle" },
  { id: "dragons", first: "dragon_1", last: "dragon_6", numeral: "III–VIII" }, { id: "seal", first: "seal" }, { id: "nyxar", first: "nyxar" },
  { id: "crown", first: "crown" }, { id: "void", first: "void" }, { id: "abyss", first: "abyss" }, { id: "creator", first: "creator" }, { id: "end", first: "end" },
].filter(part => chapter(part.first)).map(({ id, first, last = first, numeral }) => ({ id, first: chapter(first), last: chapter(last), numeral: numeral ?? chapter(first).numeral }));

export const partOf = found => PARTS.find(part => found.index >= part.first.index && found.index <= part.last.index) ?? PARTS[0];

/** Himmelsrichtung (n, ne, e …) und Entfernung von einem Ort zu einem anderen; `here`: ganz nah. */
const ROSE = ["n", "ne", "e", "se", "s", "sw", "w", "nw"];
export function bearing(from, to, near = 48) {
  const dx = to.x + 0.5 - from.x, dz = to.z + 0.5 - from.z;
  const distance = Math.round(Math.hypot(dx, dz));
  const turn = Math.round(Math.atan2(dx, -dz) / (Math.PI / 4));
  return { distance, here: distance < near, direction: ROSE[((turn % 8) + 8) % 8] };
}
export const roundish = distance => Math.max(10, Math.round(distance / 10) * 10);
