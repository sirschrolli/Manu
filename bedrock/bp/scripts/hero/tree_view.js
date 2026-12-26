// Der Talentbaum als gezeichnetes Fenster: ein Weg auf einen Blick, Stamm unten, Äste nach oben; links die acht Wege, rechts, worüber die Maus gerade steht.
// Gezeichnet wird in rp/ui/kaw_gitter.json und kaw_baum.json (tools/kaw/hero_ui.py); hier steht, was auf welchem Platz liegt. Ein Klick lernt sofort einen
// Punkt und lässt den Knoten gewählt: Dann stehen rechts seine Angaben und Knöpfe für mehr. Mit dem Finger wählt der erste Tipp nur aus.
// Wer die einfachen Fenster eingestellt hat, bekommt die Listen aus tree_window.js.
import { ask } from "../core/bus.js";
import { price } from "../core/coins.js";
import { onGamepad, onTouch } from "../core/device.js";
import { menuEntry, openHub } from "../core/hub.js";
import { drawn, grid } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { ARMS, BRANCHES, NODES } from "../data/hero.js";
import { FIRST_NODE, LEVELS, ORDER, SEGMENTS, shapeOf } from "../data/tree_order.js";
import { PAGES } from "../data/windows.js";
import { learn } from "./learn.js";
import { tone } from "./level.js";
import { plainly } from "./look.js";
import { hero, levelFor } from "./state.js";
import { branchName, branchTone, nodeLines, skillName } from "./texts.js";
import { goalLine, openNode, openReset, openTree, room } from "./tree_window.js";
import { blocked, branchFull, CROWNS, IN_BRANCH, inArm, inBranch, isCrown, JEWELS, LEGEND, earned, points, resetCost, revealed, spent, standing, suggest, unspent } from "./tree.js";

const FRAME = "textures/kaw/gui/baum/", PLUS = "textures/kaw/gui/fenster/plus";
/** Feste Plätze im Fenster (dieselben wie in tools/kaw/hero_ui.py). */
const PLAIN = 0, WAYS = 1, WHOLE = 9, RESET = 10, LEARN = 11, HEAD = 14, ROOT = 15, BACK = 16;
/** Statt eines Wegs: der ganze Stern */
const STAR = "star";
const NAMES = Object.keys(ARMS), armOf = name => (name === LEGEND ? undefined : BRANCHES[NODES[name].b].arm);
const placeOf = (name, arm) => (name === LEGEND ? ROOT : FIRST_NODE + ORDER[arm].indexOf(name));
/** Spieler -> der Weg, den er zuletzt ansah */
const last = new Map();

/** Wohin „Zurück“ führt (setzt das Fenster des Helden). */
let home;
export const treeHome = fn => void (home = fn);

/** Der Weg, der sich zuerst zeigt: der zuletzt gesehene, sonst der, in dem am meisten steckt. */
const favourite = (player, data) => last.get(player.id) ?? NAMES.reduce((best, arm) => (inArm(data, arm) > inArm(data, best) ? arm : best), "combat");

/** Ist er schon zu erkennen? Alles, was offen ist, und dazu, was gleich dahinter liegt: So sieht man, wofür sich der nächste Punkt lohnt. Weiter hinten bleibt
 *  es ein Geheimnis. (In Java zeigt sich ein Knoten erst, wenn der vor ihm genug Punkte hat.) */
const known = (data, name) => revealed(data, name) || revealed(data, NODES[name].p);

/** Bild eines Knotens: verborgen, noch zu, offen, lernbar, wie weit er gefüllt ist, voll. */
export function face(data, name, chosen, now) {
  const have = points(data, name), { m: most } = NODES[name], why = blocked(data, name, now);
  let state = "x";
  if (known(data, name)) {
    const part = have ? Math.max(1, Math.min(7, Math.floor(have / most * 8))) : 0;
    state = have >= most ? "v" : !have && ["locked", "level", "branch"].includes(why) ? "z" : `${why ? "o" : "f"}${part}`;
  }
  return `${FRAME}${have ? "an" : "aus"}/${shapeOf(name)}_${state}${chosen && state !== "x" ? "w" : ""}`;
}

/** Alles über einen Knoten: Name, Art, Punkte, was er bringt, was der nächste Punkt bringt, was noch fehlt. */
function about(data, name, how, now) {
  const node = NODES[name];
  if (!known(data, name)) return lines(join("§d§l", t("kaw.hero.tree.veiled"), "§r"), join("§7", t("kaw.hero.tree.veiled.deep")));
  const rows = [join(isCrown(name) || name === LEGEND ? "§6" : branchTone(node.b), "§l", skillName(name), "§r"), ...nodeLines(data, name, true).map(part => join(...part))];
  if (how && !blocked(data, name, now)) rows.push(join("§7", t(how)));
  return lines(...rows);
}

/** Wie hell ein Ast im ganzen Stern leuchtet: 0 dunkel bis LEVELS, dann ist er voll. */
function light(data, branch) {
  const have = inBranch(data, branch), most = IN_BRANCH[branch].reduce((sum, name) => sum + NODES[name].m, 0);
  return branchFull(data, branch) ? LEVELS : have ? Math.max(1, Math.min(LEVELS - 1, Math.ceil(have / most * LEVELS))) : 0;
}

/** Ein Weg in Worten: Name, was er bringt, Punkte, was offen ist. */
function way(data, arm, now) {
  const open = ORDER[arm].filter(name => !blocked(data, name, now)).length;
  const text = lines(join(tone(ARMS[arm].color), "§l", t(`hero.kingdomsatwar.arm.${arm}`), "§r"), join("§f", t(`kaw.hero.arm.${arm}`)), join("§7", t("gui.kingdomsatwar.tree.arm_points", inArm(data, arm))),
    ...(open ? [join("§a", t("kaw.hero.tree.open", open))] : []));
  return { text, icon: open ? PLUS : undefined };
}

/** Seine Klasse: der Ast, in dem am meisten steckt (`undefined`, solange er noch im Stamm lernt). */
function calling(data) {
  let best, most = 0;
  for (const branch of SEGMENTS) {
    const n = BRANCHES[branch].trunk ? 0 : inBranch(data, branch);
    if (n > most) [best, most] = [branch, n];
  }
  return best;
}

/** Was rechts steht, solange kein Knoten gewählt ist. */
function summary(data, arm) {
  const goal = goalLine(data), next = suggest(data);
  if (arm === STAR) {
    const won = list => list.filter(name => points(data, name)).length;
    return lines(join("§f", t("gui.kingdomsatwar.tree.level_spent", levelFor(data.xp), spent(data), earned(data))), "",
      join("§6", t("gui.kingdomsatwar.tree.crowns", won(CROWNS), CROWNS.length)), join("§b", t("gui.kingdomsatwar.tree.jewels", won(JEWELS), JEWELS.length)), "",
      ...(goal ? [join(...goal), ""] : []), join("§7", t("kaw.hero.tree.star")));
  }
  const where = name => t(name === LEGEND ? "gui.kingdomsatwar.tree.title" : `hero.kingdomsatwar.arm.${armOf(name)}`);
  const more = next.length ? [join("§a", t("kaw.hero.tree.suggest"), ":"), ...next.map(name => join("§f", skillName(name), "§7 (", where(name), ")"))] : goal ? [join(...goal)] : [];
  return lines(join("§f", t(`kaw.hero.arm.${arm}`)), join("§7", t("gui.kingdomsatwar.tree.arm_points", inArm(data, arm))), "", ...more);
}

/** Der Baum im gezeichneten Fenster. `at.arm`: welcher Weg (oder STAR), `at.name`: welcher Knoten gewählt ist, `at.back`: wohin „Zurück“ führt. */
export function showTree(player, { arm, name, back } = {}) {
  if (!drawn(player)) return name ? openNode(player, name, back) : openTree(player);
  const data = hero(player);
  arm ??= (name && armOf(name)) ?? favourite(player, data);
  last.set(player.id, arm);
  const again = more => showTree(player, { arm, back, ...more }), go = to => () => showTree(player, { arm: to, back });
  const touch = onTouch(player), how = touch ? undefined : onGamepad(player) ? "kaw.hero.tree.press" : "kaw.hero.tree.click", now = standing(data), whole = arm === STAR, cells = [];
  const teach = (which, n) => () => (learn(player, which, n), again({ name: which }));
  const node = which => ({
    text: about(data, which, how, now), icon: face(data, which, which === name, now),
    run: touch || blocked(data, which, now) ? () => again({ name: which }) : teach(which, 1),
  });
  cells[PLAIN] = plainly(player, () => showTree(player, { arm, name, back }));
  cells[BACK] = { text: join("§e", t("kaw.hero.back")), run: () => (back ?? home ?? openTree)(player) };
  NAMES.forEach((one, i) => void (cells[WAYS + i] = { ...way(data, one, now), run: go(one) }));
  cells[WHOLE] = { text: lines(join("§6§l", t("gui.kingdomsatwar.tree.whole"), "§r"), join("§f", t("gui.kingdomsatwar.tree.subtitle"))), run: go(STAR) };
  if (spent(data)) {
    cells[RESET] = { text: lines(join("§c§l", t("gui.kingdomsatwar.character.reset"), "§r"), join("§f", t("gui.kingdomsatwar.tree.reset", price(resetCost(data))))), run: () => openReset(player, again) };
  }
  const type = calling(data);
  cells[HEAD] = { text: lines(join("§7", t("kaw.hero.tree.level", now.level), ...(type ? [" · ", branchTone(type), branchName(type), "§r"] : [])), join(now.free ? "§a" : "§7", t(now.free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", now.free))) };
  cells[ROOT] = node(LEGEND);
  if (whole) {
    NAMES.forEach((one, i) => void (cells[FIRST_NODE + i] = { text: cells[WAYS + i].text, run: go(one) }));
    SEGMENTS.forEach((branch, i) => {
      const level = light(data, branch);
      cells[FIRST_NODE + NAMES.length + i] = { icon: level ? `${FRAME}stern_${level}` : undefined };
    });
  } else {
    ORDER[arm].forEach((which, i) => void (cells[FIRST_NODE + i] = node(which)));
  }
  if (name) {
    const most = room(data, name);
    [...new Set([1, Math.min(5, most), most])].filter(n => n >= 1 && n <= most).forEach((n, i) => {
      cells[LEARN + i] = { text: n === most && n > 1 ? t("kaw.hero.tree.all", n) : `+${n}`, run: teach(name, n) };
    });
  }
  return grid(player, {
    page: `${PAGES.tree}§${whole ? NAMES.length : NAMES.indexOf(arm)}`, cells, body: name ? about(data, name) : summary(data, arm),
    // Mit dem Controller geht es dort weiter, wo man zuletzt war; auf demselben Knoten zählt auch ein schneller zweiter Klick: noch ein Punkt
    focus: name ? placeOf(name, arm) : WAYS + NAMES.indexOf(arm), quick: name && !touch ? placeOf(name, arm) : undefined,
    title: join("§6§l", t("gui.kingdomsatwar.tree.title"), "§r\n", whole ? "§f" : tone(ARMS[arm].color), t(whole ? "gui.kingdomsatwar.tree.whole" : `hero.kingdomsatwar.arm.${arm}`)),
  });
}

/** „3 Punkte frei“, wenn welche da sind – auf der Kachel nur „3 Punkte“. */
function spare(player, lead, short) {
  const free = unspent(hero(player));
  return free ? [lead, short ? t(free === 1 ? "kaw.hero.tree.tile.one" : "kaw.hero.tree.tile", free) : t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free)] : [];
}
// Vom Hauptmenü mit einem Klick hierher; „Zurück“ führt dann auch wieder dorthin
menuEntry({
  order: 11, icon: "textures/kaw/gui/hero/emblem", show: player => !ask("waiting", { player }, false), run: player => showTree(player, { back: openHub }),
  text: player => join("§l", t("gui.kingdomsatwar.tree.title"), "§r", ...spare(player, " §2")),
  tile: player => join(t("gui.kingdomsatwar.tree.title"), ...spare(player, "\n§a", true)),
});
