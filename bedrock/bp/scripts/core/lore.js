// Beschreibungszeilen an Einzelstücken (Waffen, Rüstungen, Werkzeuge). Bedrock kennt keine berechneten Beschreibungen: Was ein Stück Besonderes
// kann, muss als Zeile daranstehen. Damit sich die Themen nicht gegenseitig überschreiben, melden sie ihre Zeilen hier an:
//
//   loreLines("schmiede", 20, stack => stack.getDynamicProperty("kaw:forge") ? [t("…")] : [])     kleine Zahl steht oben
//   relore(stack)                                  schreibt alle Zeilen neu (nach jeder Änderung am Stück; danach zurück ins Inventar legen)
//
// Zeilen, die jemand anderes daran geschrieben hat (Beute, Befehle), bleiben unten stehen. Nur für Stücke, die nicht stapeln: Alle anderen
// können sich nichts merken – dort gehört, was sie unterscheidet, als Übersetzungsschlüssel in die Beschreibung (craft/marks.js).
import { raw } from "./text.js";
import { report } from "./time.js";

const COUNT = "kaw:lore";
const sources = [];

export function loreLines(name, order, fn) {
  sources.push({ name, order, fn });
  sources.sort((a, b) => a.order - b.order);
}

/** Kann sich dieses Stück etwas merken? */
export const single = stack => !!stack && stack.maxAmount === 1;

export function relore(stack) {
  if (!single(stack)) return stack;
  const lines = [];
  for (const { name, fn } of sources) {
    try {
      lines.push(...(fn(stack) ?? []).map(raw));
    } catch (error) {
      report(`Beschreibung ${name}`, error);
    }
  }
  const foreign = stack.getRawLore().slice(stack.getDynamicProperty(COUNT) ?? 0);
  if (!lines.length && !foreign.length && !stack.getRawLore().length) return stack;
  stack.setLore([...lines, ...foreign].slice(0, 100));
  stack.setDynamicProperty(COUNT, lines.length || undefined);
  return stack;
}
