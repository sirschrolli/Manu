// Was der Affe in Fenstern tut: Er drückt am liebsten Knöpfe, die er noch nicht kennt, füllt Formulare mit allerlei Unsinn und schließt auch mal zu.
// „[KAW] AFFE drückt …“ im Protokoll nennt vor jeder Fehlerzeile, was er gerade tat.
import { decides } from "../../core/menu.js";

const WORDS = ["", "Test", "12", "-1", "Burg Süßholz", "§k%s%1$s", "x".repeat(90), "  ", "1e9", "Ätna; DROP"];
const pick = list => list[Math.floor(Math.random() * list.length)];
const plain = text => {
  const parts = [];
  const walk = x => {
    if (typeof x === "string") parts.push(x);
    else if (Array.isArray(x)) x.forEach(walk);
    else if (x && typeof x === "object") walk(x.translate ?? x.text ?? x.rawtext ?? "");
  };
  walk(text);
  return parts.join(" ").replace(/\s+/g, " ").slice(0, 70);
};

/** `seen`: gemeinsames Gedächtnis (Fenster + Knopf → wie oft). `deep`: nach so vielen Fenstern am Stück macht er zu. */
export function monkey(player, seen = new Map(), { deep = 14, never = /$^/ } = {}) {
  let depth = 0;
  decides(player, ({ title, buttons, fields, yes }) => {
    const name = plain(title);
    if (++depth > deep) {
      depth = 0;
      return undefined;
    }
    if (fields) {
      const values = fields.map(f => (f.type === "text" ? pick(WORDS) : f.type === "toggle" ? Math.random() < 0.5
        : f.type === "slider" ? f.min + Math.floor(Math.random() * (Math.floor((f.max - f.min) / (f.step ?? 1)) + 1)) * (f.step ?? 1) : Math.floor(Math.random() * f.options.length)));
      console.warn(`[KAW] AFFE füllt „${name}“ ${JSON.stringify(values).slice(0, 160)}`);
      return Math.random() < 0.1 ? undefined : values;
    }
    if (!buttons) {
      const answer = Math.random() < 0.75;
      console.warn(`[KAW] AFFE sagt ${answer ? "ja" : "nein"} zu „${name}“ (${plain(yes)})`);
      return answer;
    }
    const keys = buttons.map(b => `${name}|${plain(b.text)}`), rank = keys.map((k, i) => (!buttons[i].run || never.test(k) ? 1e9 : (seen.get(k) ?? 0) + Math.random() * 0.9));   // leere Fächer drückt auch ein Spieler vergeblich
    const best = rank.indexOf(Math.min(...rank));
    if (best < 0 || rank[best] >= 1e9) return undefined;
    seen.set(keys[best], (seen.get(keys[best]) ?? 0) + 1);
    console.warn(`[KAW] AFFE drückt „${keys[best]}“`);
    return best;
  });
  return { rest: () => void (depth = 0), seen };
}
