// Regeln des Talentbaums (HeroLevel.Hero, HeroLevel.blocked/spend/reset der Java-Mod): was offen ist, was sich zeigt, was ein Punkt kostet, was
// als Nächstes sinnvoll ist. Rechnet mit den gespeicherten Daten (`data`), damit man es auch ohne Spieler prüfen kann.
import { t } from "../core/text.js";
import { BRANCHES, LEVEL, NODES, PER, SITUATIONS, STATS } from "../data/hero.js";
import { levelFor } from "./state.js";

export const NAMES = Object.keys(NODES);
/** Sein Bild: ein eigenes, sonst das des Werts, den er hebt, oder der Lage, in der er wirkt. */
export const iconOf = name => NODES[name].i ?? STATS[NODES[name].stat]?.icon ?? SITUATIONS[NODES[name].when]?.icon;
/** Knoten -> die Knoten, die er öffnet */
export const CHILDREN = Object.fromEntries(NAMES.map(name => [name, []]));
/** Ast -> seine Knoten von innen nach außen */
export const IN_BRANCH = Object.fromEntries(Object.keys(BRANCHES).map(name => [name, []]));
for (const name of NAMES) {
  const node = NODES[name];
  if (node.p) CHILDREN[node.p].push(name);
  if (node.tier !== 5) IN_BRANCH[node.b].push(name);
}
for (const list of Object.values(IN_BRANCH)) list.sort((a, b) => NODES[a].d - NODES[b].d || NODES[a].x - NODES[b].x);

export const LEGEND = "legend";
export const isCrown = name => NODES[name].tier === 3;
export const isJewel = name => NODES[name].tier === 4;
export const CROWNS = NAMES.filter(isCrown);
export const JEWELS = NAMES.filter(isJewel);
export const crownOf = branch => IN_BRANCH[branch].find(isCrown);
export const jewelOf = branch => IN_BRANCH[branch].find(isJewel);

export const points = (data, name) => data.skills[name] ?? 0;
export const spent = data => Object.values(data.skills).reduce((sum, n) => sum + n, 0);
/** Einen je Stufe, dazu, was ein Spielleiter schenkte. */
export const earned = data => Math.min(levelFor(data.xp), LEVEL.MAX_LEVEL) + (data.gift ?? 0);
export const unspent = data => Math.max(0, earned(data) - spent(data));

/** Punkte in einem Ast; `arm`: in einem ganzen Weg (die Legende zählt nirgends mit). */
export const inBranch = (data, branch) => IN_BRANCH[branch].reduce((sum, name) => sum + points(data, name), 0);
export const inArm = (data, arm) => Object.keys(BRANCHES).filter(b => BRANCHES[b].arm === arm).reduce((sum, b) => sum + inBranch(data, b), 0);

/** So viele Punkte fasst die Legende auf dieser Heldenstufe: ab 800 mit jeder Stufe einen mehr. */
export const legendRoom = level => Math.max(0, Math.min(NODES.legend.m, level - NODES.legend.l + 1));

/** Hat der Vorgänger genug Punkte (die Stufe außer Acht gelassen)? */
export const reached = (data, name) => !NODES[name].p || points(data, NODES[name].p) >= NODES[name].n;
/** Eine Krone braucht dazu 40 Punkte in ihrem Ast. */
export const filled = (data, name) => !isCrown(name) || inBranch(data, NODES[name].b) - points(data, name) >= PER.CROWN_POINTS;
export const unlocked = (data, name) => reached(data, name) && levelFor(data.xp) >= NODES[name].l && filled(data, name);
/** Sieht er den Knoten schon? Was hinter einem unerforschten liegt, bleibt verborgen. */
export const revealed = (data, name) => reached(data, name) || points(data, name) > 0;

/** Stufe und freie Punkte. Wer viele Knoten auf einmal prüft, rechnet sie einmal aus und reicht sie an `blocked` weiter. */
export const standing = data => ({ level: levelFor(data.xp), free: unspent(data) });

/** Warum ein Punkt nicht passt: "locked", "level", "branch", "full", "room", "no_points" – oder `undefined`, wenn er passt. */
export function blocked(data, name, { level, free } = standing(data)) {
  const node = NODES[name];
  if (!reached(data, name)) return "locked";
  if (level < node.l) return "level";
  if (!filled(data, name)) return "branch";
  if (points(data, name) >= node.m) return "full";
  if (name === LEGEND && points(data, name) >= legendRoom(level)) return "room";
  if (free <= 0) return "no_points";
  return undefined;
}

/** Steckt so viele Punkte wie möglich, höchstens `count`, und gibt zurück, wie viele es waren und welche Knoten sich dadurch zeigen. */
export function spend(data, name, count = 1) {
  const before = CHILDREN[name].filter(child => !reached(data, child));
  let n = 0;
  while (n < count && !blocked(data, name)) {
    data.skills[name] = points(data, name) + 1;
    n++;
  }
  return { spent: n, opened: before.filter(child => reached(data, child)) };
}

export const branchFull = (data, branch) => IN_BRANCH[branch].every(name => points(data, name) >= NODES[name].m);

/** Stehen alle Punkte in offenen Knoten, und sind es nicht mehr, als die Stufe hergibt? */
export function valid(data) {
  if (spent(data) > earned(data)) return false;
  for (const [name, n] of Object.entries(data.skills)) {
    if (!NODES[name] || n < 0 || n > NODES[name].m || (n > 0 && !unlocked(data, name))) return false;
  }
  return points(data, LEGEND) <= legendRoom(levelFor(data.xp));
}

export const resetCost = data => spent(data) * LEVEL.RESET_PER_POINT;

// ------------------------------------------------------------------------------------------------ Ziele und Vorschläge
/** Stufen, ab denen sich Knoten öffnen (aufsteigend, ohne die von Anfang an offenen). */
export const GATES = [...new Set(NAMES.map(name => NODES[name].l))].filter(l => l > 1).sort((a, b) => a - b);

/** Das nächste Ziel über der Stufe des Helden: { level, count, known: [Knoten, die er schon sieht] } – oder `undefined`. */
export function nextGoal(data, skip = 0) {
  const level = levelFor(data.xp);
  const gate = GATES.filter(l => l > level)[skip];
  if (gate === undefined) return undefined;
  const there = NAMES.filter(name => NODES[name].l === gate);
  return { level: gate, count: there.length, known: there.filter(name => reached(data, name)) };
}
/** Was es dort gibt: der Knoten, den er schon sieht, sonst nur, wie viele es sind. */
export const goalName = ({ known, count }) => (known.length ? t(`hero.kingdomsatwar.skill.${known[0]}`) : t(count === 1 ? "hero.kingdomsatwar.goal.talent" : "hero.kingdomsatwar.goal.talents", count));

/**
 * Was als Nächstes sinnvoll ist (steht im Fenster ganz oben): zuerst eine offene Krone oder ein Kleinod, dann Fähigkeiten, dann der Knoten, mit
 * dem im begonnenen Ast das Nächste aufgeht, zuletzt ein beliebiger offener. Wer noch gar nichts hat, beginnt mit dem Kampf.
 */
export function suggest(data, limit = 3) {
  const now = standing(data);
  if (now.free <= 0) return [];
  const open = NAMES.filter(name => !blocked(data, name, now));
  const score = name => {
    const node = NODES[name], have = points(data, name);
    if (node.tier === 3) return 1000;
    if (node.tier === 4) return 900;
    if (name === LEGEND) return 50;
    let value = 0;
    if (!have && node.m === 5 && !node.when && !node.stat) value += 260;                       // eine Fähigkeit (oder etwas Besonderes) mit dem ersten Punkt
    const waiting = CHILDREN[name].filter(child => !reached(data, child) && now.level >= NODES[child].l);
    if (waiting.length) value += 200 - 6 * (Math.min(...waiting.map(child => NODES[child].n)) - have);
    value += 3 * Math.min(40, inBranch(data, node.b));                                           // wo er schon Punkte hat, geht es weiter
    value += node.stat ? 0 : 25;
    value -= node.d;
    if (!spent(data)) value += node.b === "trunk_combat" ? 100 : 0;
    return value;
  };
  return open.map(name => ({ name, value: score(name) })).sort((a, b) => b.value - a.value).slice(0, limit).map(o => o.name);
}
