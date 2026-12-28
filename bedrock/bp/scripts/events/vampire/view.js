// Der Blutpfad, wie er in Java aussieht (client/vampire/BloodPathScreen): Blutstufe und Tropfen, darunter drei Reihen mit fünf Karten; ein Klick auf das Plus (oder die Karte) gibt einen Punkt aus.
// Gemalt in tools/kaw/boards_misc.py; die Liste für Finger und einfache Fenster und die Regeln: path.js.
import { board } from "../../core/board.js";
import { join, lines, t } from "../../core/text.js";
import { openTree } from "../../hero/tree_window.js";
import { MAX_LEVEL, MAX_RANK, SKILLS, levelOf, of, rank, total, unspent } from "./state.js";

const G = (name, ...args) => t(`gui.kingdomsatwar.blood_path.${name}`, ...args), name = skill => t(`vampire.kingdomsatwar.skill.${skill}`);

/** `effect(fähigkeit, rang)`: der Satz zu einem Rang, `canLearn`/`learn`: die Regeln aus path.js. */
export function showPath(player, { effect, canLearn, learn }) {
  const again = () => showPath(player, { effect, canLearn, learn }), level = levelOf(player), { essence } = of(player), free = unspent(player), from = total(level), top = level >= MAX_LEVEL, to = top ? from + 1 : total(level + 1);
  const slots = {
    stufe: G("level", level, MAX_LEVEL), tropfen_balken: { bar: ["blut", top ? 1 : (essence - from) / (to - from)] }, tropfen: top ? G("max") : G("drops", essence - from, to - from),
    punkte: free ? join("§6", free === 1 ? G("point") : G("points", free)) : G("none"), linie1: level >= 5 && " ", linie2: level >= 10 && " ", baum: { run: () => openTree(player) }, fertig: { run: () => undefined },
  };
  [1, 5, 10].forEach((need, i) => void Object.assign(slots, { [`reihe${i}`]: join(level >= need ? "§c" : "§8", ["I", "II", "III"][i]), [`reihe${i}_ab`]: join(level >= need ? "" : "§8", G("tier", need)) }));
  Object.entries(SKILLS).forEach(([skill, need], i) => {
    const r = rank(player, skill), open = level >= need, can = canLearn(player, skill), buy = () => (learn(player, skill), again());
    const tip = lines(join("§c§l", name(skill), `§r§7  ${r}/${MAX_RANK}`), join("§7", t(`vampire.kingdomsatwar.skill.${skill}.desc`)), ...Array.from({ length: MAX_RANK }, (_, n) => join(n < r ? "§f" : n === r ? "§6" : "§8", G("rank", n + 1, effect(skill, n + 1)))),
      !open ? join("§4", G("locked", need)) : can && join("§e", G("learn")));
    Object.assign(slots, { [`kraft${i}`]: { text: tip, look: open ? 0 : 4, run: can ? buy : undefined }, [`name${i}`]: { text: join(open ? "" : "§8", name(skill)), look: r }, [`plus${i}`]: open && r < MAX_RANK && { text: " ", run: can ? buy : undefined } });
  });
  return board(player, "blutpfad", { title: G("title"), again, slots, quick: Object.keys(SKILLS).flatMap((_, i) => [`kraft${i}`, `plus${i}`]) });
}
