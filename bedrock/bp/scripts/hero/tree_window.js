// Der Talentbaum als einfache Listen, für alle, die in den Einstellungen „einfache Fenster“ gewählt haben (das gezeichnete Fenster: tree_view.js). Hier geht es
// über Weg, Ast und Knoten hinein, und ganz oben steht, was als Nächstes sinnvoll ist. Was hinter einem unerforschten Knoten liegt, bleibt verborgen.
import { price } from "../core/coins.js";
import { confirm, list } from "../core/menu.js";
import { join, lines, para, t, tell } from "../core/text.js";
import { ARMS, BRANCHES, NODES } from "../data/hero.js";
import { G } from "./glyphs.js";
import { learn, reset } from "./learn.js";
import { tone } from "./level.js";
import { hero, levelFor, total } from "./state.js";
import { branchName, branchTone, effectOf, hint, nodeLines, sign, skillName } from "./texts.js";
import { blocked, branchFull, CROWNS, crownOf, earned, IN_BRANCH, inArm, inBranch, isCrown, JEWELS, jewelOf, LEGEND, nextGoal, points, resetCost, revealed, spent, suggest, unspent } from "./tree.js";

const ICONS = "textures/kaw/gui/hero/";
const back = (text, run) => ({ text: join("§8", text), icon: `${ICONS}lock`, run });
const branchesOf = arm => Object.keys(BRANCHES).filter(name => BRANCHES[name].arm === arm && !BRANCHES[name].trunk);
const trunkOf = arm => Object.keys(BRANCHES).find(name => BRANCHES[name].arm === arm && BRANCHES[name].trunk);
const openIn = (data, names) => names.filter(name => !blocked(data, name)).length;

/** Freie Punkte – steht über jedem Fenster des Baums. */
const head = data => {
  const free = unspent(data);
  if (free) return ["§a", t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free), "§r"];
  return ["§7", t(earned(data) ? "gui.kingdomsatwar.character.points.none" : "kaw.hero.tree.first"), "§r"];
};

/** Ein Knoten als Knopf: Zeichen, Name in der Farbe seines Asts, Punkte – darunter, was er bringt oder was ihn öffnet. */
function nodeButton(data, name, run) {
  const node = NODES[name], tint = isCrown(name) || name === LEGEND ? "§6" : branchTone(node.b);
  return {
    text: join(sign(data, name), " ", tint, skillName(name), "§r §7", `${points(data, name)}/${node.m}`),
    info: join(...hint(data, name)),
    icon: node.i,
    run,
  };
}

/** „Nächstes Ziel: … ab Stufe …“ – oder `undefined`, wenn er alles erreicht hat. Vor der ersten Stufe: wie weit es bis zum ersten Talent ist. */
export function goalLine(data) {
  if (!levelFor(data.xp)) return ["§7", t("kaw.hero.goal.first", total(1) - Math.floor(data.xp))];
  const goal = nextGoal(data);
  if (!goal) return undefined;
  const what = goal.known.length ? skillName(goal.known[0]) : t(goal.count === 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", goal.count);
  return ["§7", t("hero.kingdomsatwar.level_up.goal", what, goal.level)];
}

/** Der ganze Baum: Vorschläge, die acht Wege, die Legende in der Mitte. */
export function openTree(player) {
  const data = hero(player), level = levelFor(data.xp), goal = goalLine(data);
  const crowns = CROWNS.filter(name => points(data, name)).length, jewels = JEWELS.filter(name => points(data, name)).length;
  const body = [
    ["§f", t("gui.kingdomsatwar.tree.level_spent", level, spent(data), earned(data))],
    head(data),
    ["§6", G.crown, " ", t("gui.kingdomsatwar.tree.crowns", crowns, CROWNS.length), "§r  §b", G.jewel, " ", t("gui.kingdomsatwar.tree.jewels", jewels, JEWELS.length)],
  ];
  if (goal) body.push(goal);
  const next = suggest(data), entries = [];
  if (next.length) entries.push({ header: join("§a", t("kaw.hero.tree.suggest")) }, ...next.map(name => nodeButton(data, name, () => openNode(player, name, openTree))), { divider: true });
  entries.push({ header: t("kaw.hero.tree.arms") });
  for (const [arm, { color, icon }] of Object.entries(ARMS)) {
    const open = openIn(data, [trunkOf(arm), ...branchesOf(arm)].flatMap(branch => IN_BRANCH[branch])), n = inArm(data, arm);
    entries.push({
      text: join(tone(color), "§l", t(`hero.kingdomsatwar.arm.${arm}`)),
      info: join("§8", t("gui.kingdomsatwar.character.tree.arm_points", n), ...(open ? ["  §2", t("kaw.hero.tree.open", open)] : [])),
      icon, run: () => openArm(player, arm),
    });
  }
  entries.push({ divider: true }, nodeButton(data, LEGEND, () => openNode(player, LEGEND, openTree)));
  if (spent(data)) entries.push({ text: join("§c", t("gui.kingdomsatwar.character.reset")), info: price(resetCost(data)), icon: `${ICONS}rose`, run: () => openReset(player) });
  return list(player, { title: t("gui.kingdomsatwar.tree.title"), body: lines(...body.map(part => join(...part))), entries });
}

/** Ein Weg: sein Stamm und seine Äste. */
function openArm(player, arm) {
  const data = hero(player), trunk = trunkOf(arm);
  const entries = [{ header: t(`hero.kingdomsatwar.branch.${trunk}`) }, ...visible(player, data, trunk, () => openArm(player, arm)), { divider: true }, { header: t("kaw.hero.tree.branches") }];
  for (const branch of branchesOf(arm)) {
    const open = openIn(data, IN_BRANCH[branch]), n = inBranch(data, branch), crown = crownOf(branch);
    entries.push({
      text: join(branchFull(data, branch) ? "§6§l" : `${branchTone(branch)}§l`, branchName(branch), "§r"),
      info: join("§8", t("gui.kingdomsatwar.character.tree.arm_points", n), ...(open ? ["  §2", t("kaw.hero.tree.open", open)] : []), ...(points(data, crown) ? ["  §6", G.crown] : [])),
      icon: BRANCHES[branch].icon, run: () => openBranch(player, branch),
    });
  }
  entries.push(back(t("kaw.hero.back"), () => openTree(player)));
  return list(player, { title: t(`hero.kingdomsatwar.arm.${arm}`), body: lines(join("§7", t(`kaw.hero.arm.${arm}`)), join(...head(data))), entries });
}

/** Die Knoten eines Asts, die er schon sieht, von innen nach außen – und wie viele noch verborgen sind. */
function visible(player, data, branch, again) {
  const known = IN_BRANCH[branch].filter(name => revealed(data, name)), hidden = IN_BRANCH[branch].length - known.length;
  const entries = known.map(name => nodeButton(data, name, () => openNode(player, name, again)));
  if (hidden) entries.push({ text: join("§8", G.lock, " ", t(hidden === 1 ? "kaw.hero.tree.hidden_one" : "kaw.hero.tree.hidden", hidden)) });
  return entries;
}

function openBranch(player, branch) {
  const data = hero(player), crown = crownOf(branch), jewel = jewelOf(branch);
  const special = (name, won, hidden) => [points(data, name) ? "§6" : "§7", t(revealed(data, name) || points(data, name) ? won : hidden, skillName(name))];
  const body = [
    ["§7", para(`hero.kingdomsatwar.branch.${branch}.desc`)], [""],
    head(data), ["§f", t("gui.kingdomsatwar.tree.branch_points", inBranch(data, branch))],
    ...(branchFull(data, branch) ? [["§6", t("gui.kingdomsatwar.tree.full_branch")]]
      : [special(crown, "gui.kingdomsatwar.tree.crown_of", "gui.kingdomsatwar.tree.crown_hidden"), special(jewel, "gui.kingdomsatwar.tree.jewel_of", "gui.kingdomsatwar.tree.jewel_hidden")]),
  ];
  const entries = [...visible(player, data, branch, () => openBranch(player, branch)), back(t("kaw.hero.back"), () => openArm(player, BRANCHES[branch].arm))];
  return list(player, { title: branchName(branch), body: lines(...body.map(part => join(...part))), entries });
}

/** So viele Punkte passen gerade noch in den Knoten. */
export function room(data, name) {
  const copy = { ...data, skills: { ...data.skills } };
  let n = 0;
  while (n < 1000 && !blocked(copy, name)) {
    copy.skills[name] = points(copy, name) + 1;
    n++;
  }
  return n;
}

/** Ein Knoten: alles, was es über ihn zu wissen gibt, und die Knöpfe zum Lernen. */
export function openNode(player, name, again = openTree) {
  const data = hero(player), most = room(data, name), entries = [];
  const teach = n => async () => {
    const { spent: used } = learn(player, name, n);
    // bleibt noch etwas zu tun, geht es hier weiter; sonst zurück dorthin, woher er kam
    return used && unspent(hero(player)) && room(hero(player), name) ? openNode(player, name, again) : again(player);
  };
  if (most) {
    const steps = [...new Set([1, 5, 10, most])].filter(n => n <= most).sort((a, b) => a - b);
    for (const n of steps) {
      const gives = NODES[name].t ? undefined : effectOf(name, points(data, name) + n);
      entries.push({ text: join("§2§l", t(n === 1 ? "kaw.hero.tree.learn_one" : n === most ? "kaw.hero.tree.learn_all" : "kaw.hero.tree.learn", n)), info: gives && join("§8", gives), icon: NODES[name].i, run: teach(n) });
    }
  }
  entries.push(back(t("kaw.hero.back"), () => again(player)));
  const title = join(isCrown(name) ? "§6" : "", skillName(name));
  return list(player, { title, body: lines(...nodeLines(data, name).map(part => join(...part)), join(...head(data))), entries });
}

/** Alles neu verteilen – mit Nachfrage; danach geht es mit `again` weiter. */
export async function openReset(player, again = () => openTree(player)) {
  const cost = resetCost(hero(player));
  const sure = await confirm(player, { title: t("gui.kingdomsatwar.character.reset"), body: t("gui.kingdomsatwar.tree.reset", price(cost)), yes: t("kaw.hero.tree.reset_yes"), no: t("kaw.hero.back") });
  if (sure && !reset(player)) tell(player, "§c", t("kaw.hero.tree.reset_poor", price(cost)));
  return again();
}
