// Was über einen Knoten zu sagen ist: Name, Art, Beschreibung, was er jetzt bringt und mit dem nächsten Punkt, was ihn öffnet.
import { para, t } from "../core/text.js";
import { ABILITIES, BRANCHES, EFFECT, LEVEL, NODES, PER, SITUATIONS, STATS, TALENTS } from "../data/hero.js";
import { decimal, number } from "./format.js";
import { G } from "./glyphs.js";
import { restTicks } from "./abilities.js";
import { tone } from "./level.js";
import { levelFor, mastered, talentPoints, total } from "./state.js";
import { blocked, CHILDREN, inBranch, legendRoom, points, reached, revealed, unlocked } from "./tree.js";

const skill = name => `hero.kingdomsatwar.skill.${name}`;
export const skillName = name => t(skill(name));
export const branchName = branch => t(BRANCHES[branch].trunk ? `hero.kingdomsatwar.arm.${BRANCHES[branch].arm}` : `hero.kingdomsatwar.branch.${branch}`);
export const branchTone = branch => tone(BRANCHES[branch].color);

/** Knoten und Werte, die in Bedrock anders wirken als in Java und darum eigene Texte haben. */
const OWN = new Set(["frenzy", "leap", "sure_foot", "builder"]);
const OWN_STATS = new Set(["attack_speed"]);
const describe = name => {
  const node = NODES[name];
  if (OWN.has(name)) return t(`kaw.hero.skill.${name}.desc`);
  if (OWN_STATS.has(node.stat)) return t(`kaw.hero.stat_node.${node.stat}.desc`);
  return para(node.t && !node.tier ? `hero.kingdomsatwar.talent.${node.t}.desc` : `${skill(name)}.desc`);
};

/** Was ein altes Talent mit so vielen Punkten bringt. */
function talentEffect(talent, n) {
  const { per, mastery } = TALENTS[talent], deep = mastered(n);
  let first = per * Math.min(n, LEVEL.MASTERY) + mastery * deep;
  if (talent === "fishing") first = Math.min(first, LEVEL.FISHING_HASTE_CAP * 100);
  if (talent === "farming") first = Math.min(first, 100);
  const second = {
    archery: LEVEL.ARCHERY_SAVE * deep * 100, mining: LEVEL.MINING_DOUBLE * deep * 100, woodcutting: LEVEL.WOOD_EXTRA * deep * 100,
    farming: Math.min(100, LEVEL.FARM_REPLANT * deep * 100), fishing: LEVEL.FISHING_LUCK * deep, toughness: LEVEL.MASTERY_TOUGHNESS * deep,
  }[talent];
  const key = `hero.kingdomsatwar.talent.${talent}.effect`;
  return deep > 0 && second !== undefined ? t(`${key}_mastery`, decimal(first), decimal(second)) : t(key, decimal(first));
}
const statValue = (stat, n) => {
  const value = n * STATS[stat].per;
  if (stat === "health") return decimal(value / 2);
  if (stat === "damage" || stat === "armor") return decimal(value);
  if (stat === "toughness" || stat === "luck") return decimal(value, 2);
  return stat === "mana" ? String(Math.round(value)) : decimal(value * 100);
};

/** Was `n` Punkte in diesem Knoten bringen – `undefined`, wo es nichts zu zählen gibt (Kronen, Kleinode, Nachtauge). */
export function effectOf(name, n) {
  const node = NODES[name];
  if (ABILITIES[name]) return t("gui.kingdomsatwar.tree.ability_effect", decimal(restTicks(name, n) / 20));
  if (name === "frenzy") return t("kaw.hero.stat_node.attack_speed.effect", decimal(n * PER.FRENZY_SPEED * 100));
  if (name === "leap") return t(n >= 5 ? "kaw.hero.skill.leap.effect_high" : "kaw.hero.skill.leap.effect", decimal(0.2 * n));
  if (name === "sure_foot") return t("kaw.hero.skill.sure_foot.effect", 10 * n);
  if (name === "builder") return t("kaw.hero.skill.builder.effect", decimal(0.3 * n));
  if (node.stat) return t(OWN_STATS.has(node.stat) ? `kaw.hero.stat_node.${node.stat}.effect` : `${skill(name)}.effect`, statValue(node.stat, n));
  if (node.when) return t(`${skill(name)}.effect`, decimal(n * SITUATIONS[node.when].per * 100));
  const values = EFFECT[name]?.(n);
  return values && t(`${skill(name)}.effect`, ...values.map(([value, digits]) => decimal(value, digits)));
}
/** … und zwar mit allem, was er schon hat (`more` Punkte mehr). */
function effectNow(data, name, more = 0) {
  const { t: talent } = NODES[name];
  const n = (talent ? talentPoints(data, talent) : points(data, name)) + more;
  return n > 0 ? (talent ? talentEffect(talent, n) : effectOf(name, n)) : undefined;
}

const kindOf = name => ({ 1: "mastery", 2: "grand", 3: "crown", 4: "jewel" })[NODES[name].tier] ?? (ABILITIES[name] ? "ability" : NODES[name].when ? "situation" : undefined);

/** Das Zeichen vor dem Namen: voll, offen oder noch zu. */
export function sign(data, name) {
  if (NODES[name].tier === 3) return points(data, name) ? G.crown : unlocked(data, name) ? G.dot_open : G.lock;
  if (NODES[name].tier === 4) return points(data, name) ? G.jewel : unlocked(data, name) ? G.dot_open : G.lock;
  return points(data, name) >= NODES[name].m ? G.dot_full : unlocked(data, name) ? G.dot_open : G.dot_locked;
}

/** Warum es hier nicht weitergeht (eine Zeile) – oder was der nächste Punkt bringt. */
export function hint(data, name) {
  const node = NODES[name], why = blocked(data, name);
  if (why === "locked") return ["§c", t(node.n === 1 ? "gui.kingdomsatwar.tree.locked_one" : "gui.kingdomsatwar.tree.locked", node.n, skillName(node.p), points(data, node.p), node.n)];
  if (why === "level") return ["§6", t("kaw.hero.tree.from_level", node.l)];
  if (why === "branch") return ["§6", t("gui.kingdomsatwar.tree.crown_points", PER.CROWN_POINTS, Math.min(PER.CROWN_POINTS, inBranch(data, node.b)), PER.CROWN_POINTS)];
  const now = effectNow(data, name), next = effectNow(data, name, 1);
  if (why === "full") return now ? ["§8", now] : ["§6", t(node.tier === 3 ? "gui.kingdomsatwar.tree.crown_worn" : node.tier === 4 ? "gui.kingdomsatwar.tree.jewel_worn" : "kaw.hero.tree.full")];
  return next ? [points(data, name) ? "§2" : "§8", next] : ["§8", t("kaw.hero.tree.power")];
}

/** Alle Zeilen über einen Knoten. `brief`: für die Tafel neben dem Baum – nur das Nächste, was er öffnet. */
export function nodeLines(data, name, brief) {
  const node = NODES[name], level = levelFor(data.xp), have = points(data, name), kind = kindOf(name), out = [];
  const tint = name === "legend" ? "§6" : branchTone(node.b);
  const place = name === "legend" ? [t("gui.kingdomsatwar.tree.legend_place")] : [branchName(node.b), ...(kind ? [" · ", t(`gui.kingdomsatwar.tree.${kind}`)] : [])];
  out.push([tint, ...place, "§r   ", "§e", `${have}/${node.m}`], ["§f", brief && name === "legend" ? t("kaw.hero.skill.legend.brief") : describe(name)], [""]);
  const now = effectNow(data, name), next = have < node.m ? effectNow(data, name, 1) : undefined;
  if (now) out.push(["§e", t("gui.kingdomsatwar.character.talent.now", now)]);
  if (next) out.push(["§a", t("gui.kingdomsatwar.tree.next", next)]);
  if (node.tier === 3 && !have) {
    const inside = inBranch(data, node.b);
    out.push([inside >= PER.CROWN_POINTS ? "§a" : "§6", t("gui.kingdomsatwar.tree.crown_points", PER.CROWN_POINTS, Math.min(inside, PER.CROWN_POINTS), PER.CROWN_POINTS)]);
  }
  if (!reached(data, name)) {
    out.push(["§c", t(node.n === 1 ? "gui.kingdomsatwar.tree.locked_one" : "gui.kingdomsatwar.tree.locked", node.n, skillName(node.p), points(data, node.p), node.n)]);
    return out;
  }
  if (level < node.l) {
    out.push(["§6", t("gui.kingdomsatwar.tree.sealed", node.l, level)], ["§7", t("gui.kingdomsatwar.character.goal.experience", number(total(node.l) - data.xp))]);
    return out;
  }
  const needs = [...new Set(CHILDREN[name].filter(child => !revealed(data, child)).map(child => NODES[child].n))].sort((a, b) => a - b);
  for (const need of brief ? needs.slice(0, 1) : needs) {
    out.push(["§3", need === 1 ? t("kaw.hero.tree.opens_one") : t("gui.kingdomsatwar.tree.opens_hidden", need, have)]);
  }
  const why = blocked(data, name);
  if (why === "full") out.push(["§6", t(name === "legend" ? "gui.kingdomsatwar.tree.legend_full" : node.tier === 3 ? "gui.kingdomsatwar.tree.crown_worn" : node.tier === 4 ? "gui.kingdomsatwar.tree.jewel_worn" : "gui.kingdomsatwar.tree.full")]);
  else if (why === "room") out.push(["§6", t("gui.kingdomsatwar.tree.legend_room", level, legendRoom(level))]);
  else if (why === "no_points") out.push(["§7", t("gui.kingdomsatwar.character.talent.no_points")]);
  return out;
}
