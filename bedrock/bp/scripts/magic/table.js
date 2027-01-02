// Der Magietisch: schreibt Zaubertafeln (und die alten Elementrunen) in den Aetherit-Stab ein – jeder Zauber hat drei Stufen, jede kostet eine
// Tafel, Aetherit und Erfahrungsstufen; ohne Tafel wird der Aether-Blitz stärker. In Bedrock gibt es keine eigenen Fenster mit Fächern, darum
// bleibt alles im Inventar: Der Tisch nimmt sich, was er braucht. Gezeichnet ist sein Fenster wie in Java (tools/kaw/spell_ui.py): die Scheibe mit den
// sieben Zaubern, in ihrer Mitte der Stab, daneben, was das Einschreiben bringt und kostet.
import { system } from "@minecraft/server";
import { block } from "../core/components.js";
import { everyoneIn } from "../core/everyone.js";
import { confirm, drawn, grid, list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { every, later, stop } from "../core/time.js";
import { GLYPHS } from "../data/magic.js";
import { PAGES } from "../data/windows.js";
import { creative, fx, snd } from "../gear/lib.js";
import { decimal } from "../hero/format.js";
import { plainly } from "../hero/look.js";
import { charging, circle, pillar } from "./fx.js";
import { bestStaff, chosen, choose, COLOR, gem, known, learn, rankOf, RANKS, spellLevels, spellName } from "./staff.js";
import { coolingTime, manaCost, MOST, numeral, ORDER, SPELLS, strengthOf } from "./spells.js";

const TABLE = "kingdomsatwar:magic_table", FLOATING = "kingdomsatwar:table_fx", AETHERIT = "kingdomsatwar:aetherit";
/** Erfahrungsstufen und Aetherit für Stufe I, II, III – mit Tafel, und für den Aether-Blitz ohne */
const COST = { tablet: { xp: [3, 6, 9], gems: [1, 2, 3] }, aether: { xp: [0, 4, 8], gems: [0, 3, 6] } };
/** Zauber -> was ihn lehrt (die Tafel des Erzmagiers, die alte Rune) */
const TEACHERS = Object.fromEntries(ORDER.slice(1).map(name => [name, [`kingdomsatwar:${name}_spell_tablet`, `kingdomsatwar:${name}_rune`]]));
const bagOf = player => player.getComponent("minecraft:inventory").container;

function stock(player) {
  const bag = bagOf(player), have = new Map();
  for (let i = 0; i < bag.size; i++) {
    const stack = bag.getItem(i);
    if (stack) have.set(stack.typeId, (have.get(stack.typeId) ?? 0) + stack.amount);
  }
  return have;
}
function take(player, id, amount) {
  const bag = bagOf(player);
  for (let i = 0; i < bag.size && amount > 0; i++) {
    const slot = bag.getSlot(i);
    if (!slot.hasItem() || slot.typeId !== id) continue;
    const n = Math.min(amount, slot.amount);
    amount -= n;
    if (n === slot.amount) slot.setItem(undefined);
    else slot.amount -= n;
  }
}

/** Was sich in diesen Stab schreiben lässt: [{ name, from, to, xp, gems, tablet, lacks: "xp" | "gems" | undefined }] */
export function inscriptions(player, stack, have = stock(player)) {
  const levels = known(stack), free = creative(player);
  return ORDER.flatMap(name => {
    const from = levels[name] ?? 0, tablet = TEACHERS[name]?.find(id => have.has(id)), cost = name === "aether_bolt" ? COST.aether : COST.tablet;
    if (from >= MOST || name !== "aether_bolt" && !tablet) return [];
    const xp = cost.xp[from], gems = cost.gems[from];
    return [{ name, from, to: from + 1, xp, gems, tablet, lacks: free ? undefined : (have.get(AETHERIT) ?? 0) < gems ? "gems" : player.level < xp ? "xp" : undefined }];
  });
}

/** Schreibt ein – wenn noch alles da ist (das Fenster kann lange offen gewesen sein). */
export function inscribe(player, name, at) {
  const { stack, slot } = bestStaff(player) ?? {};
  const plan = stack && inscriptions(player, stack).find(p => p.name === name);
  if (!plan || plan.lacks) return false;
  const before = look(stack);
  if (!creative(player)) {
    take(player, AETHERIT, plan.gems);
    player.addLevels(-plan.xp);
  }
  if (plan.tablet) take(player, plan.tablet, 1);
  bagOf(player).setItem(slot, learn(stack, name, plan.to));
  choose(player, name, slot);
  if (at) ritual(player.dimension, at, name, before);
  return true;
}

/** Was der Spieler sieht, während sich der Zauber in den Stab brennt: Kreis und Lichtsäule; die Zeichen über dem Tisch ziehen sich zusammen, der Stab wirbelt hoch. */
function ritual(dimension, at, name, staff) {
  const { color } = SPELLS[name], top = { x: at.x + 0.5, y: at.y + 0.86, z: at.z + 0.5 }, over = { ...top, y: at.y + 1.4 };
  snd(dimension, "ENCHANTMENT_TABLE_USE", top, 1, 0.8);
  snd(dimension, "AMETHYST_BLOCK_RESONATE", top, 1.4, 0.6);
  snd(dimension, "EVOKER_CAST_SPELL", top, 0.8, 1.3);
  fx(dimension, "ENCHANT", over, 40, { x: 0.6, y: 0.5, z: 0.6 }, 0.8);
  fx(dimension, "dust", over, 30, { x: 0.35, y: 0.45, z: 0.35 }, 0.02, { color, size: 1.2 });
  fx(dimension, "END_ROD", over, 6, { x: 0.2, y: 0.3, z: 0.2 }, 0.03);
  pillar(dimension, top, 0.35, 1.6, 40, color);
  circle(dimension, { ...top, y: at.y + 0.84 }, 0.9, 44, color);
  for (let i = 0; i < 4; i++) later(1 + i * 10, () => charging(dimension, { ...top, y: at.y + 0.85 }, 0.2 + i * 0.25, i * 40, color, 11), "Einschreiben");
  const float = above(dimension, at);
  if (!float) return;
  float.until = Math.max(float.until, system.currentTick + RITUAL);
  tell(float, "ritual", 1 + ORDER.indexOf(name));
  tell(float, "staff", 1 + staff);
  // auf der Höhe des Wirbels nimmt der Kristall die Farbe des neuen Zaubers an
  later(RITUAL / 2, () => tell(float, "staff", 1 + staff - staff % ORDER.length + ORDER.indexOf(name)), "Einschreiben");
  later(RITUAL, () => (tell(float, "ritual", 0), tell(float, "staff", 0)), "Einschreiben");
}

// ------------------------------------------------------------------------------------------- Was über dem Tisch schwebt
/** Dauer des Einschreibens (MagicTableBlockEntity.RITUAL_TICKS); so weit sieht man die Zeichen kreisen, so nah wachen sie auf. */
const RITUAL = 46, SEEN = 12, NEAR = 4;
/** Ort -> das Wesen darüber (kingdomsatwar:table_fx, tools/kaw/spells.py), was es zuletzt erfahren hat und wie lange es noch bleibt. */
const floating = new Map();
const spotOf = (dimension, at) => `${dimension.id}|${at.x}|${at.y}|${at.z}`;
/** Bild des Stabs: sechs Ränge mal sieben Zauber. */
const look = stack => rankOf(stack) * ORDER.length + ORDER.indexOf(chosen(stack));
function tell(float, name, value) {
  if (float.told[name] === value || !float.entity.isValid) return;
  float.told[name] = value;
  float.entity.setProperty(`kingdomsatwar:${name}`, value);
}
/** Das Wesen über diesem Tisch; ist noch keines da, kommt eines. Nichts, wenn das Land nicht geladen ist. */
function above(dimension, at) {
  const spot = spotOf(dimension, at), old = floating.get(spot);
  if (old?.entity.isValid) return old;
  const middle = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  try {
    for (const left of dimension.getEntities({ type: FLOATING, location: middle, maxDistance: 0.6 })) left.remove();                        // von vor einem Neuladen der Scripts
    const float = { entity: dimension.spawnEntity(FLOATING, middle), dimension, at: { x: at.x, y: at.y, z: at.z }, middle, told: {}, until: system.currentTick + 60 };
    floating.set(spot, float);
    watch ??= every(10, tend, "Magietisch");
    return float;
  } catch {
    return undefined;
  }
}
let watch;
function stands(dimension, at) {
  try {
    return dimension.getBlock(at)?.typeId === TABLE;
  } catch {
    return false;                       // nicht mehr geladen
  }
}
/** Alle halbe Sekunde, solange irgendwo jemand an einem Tisch ist: Was kann der Stab des Nächsten, und steht er nah davor? */
function tend() {
  for (const [spot, float] of floating) {
    const { entity, dimension, at, middle, until } = float;
    if (!entity.isValid || system.currentTick > until || !stands(dimension, at)) {
      floating.delete(spot);
      if (entity.isValid) entity.remove();
      continue;
    }
    const guest = nearestTo(dimension, middle);
    if (!guest) continue;
    const levels = spellLevels(guest.player);
    tell(float, "lit", ORDER.reduce((sum, name, i) => sum + (levels[name] ? 2 ** i : 0), 0));
    tell(float, "near", guest.d <= NEAR);
  }
  if (floating.size || watch === undefined) return;
  stop(watch);
  watch = undefined;
}
/** Wer am nächsten steht: { player, d } */
function nearestTo(dimension, { x, y, z }) {
  let best;
  for (const player of everyoneIn(dimension.id)) {
    const { location: l } = player, d = Math.hypot(l.x - x, l.y - y, l.z - z);
    if (d <= SEEN && d < (best?.d ?? Infinity)) best = { player, d };
  }
  return best;
}
/** Solange sein Fenster offen ist, schwebt sein Stab über dem Tisch (in Java liegt er darin). */
async function laidDown(player, at, stack, window) {
  const float = above(player.dimension, at);
  if (float && !float.told.ritual) tell(float, "staff", 1 + look(stack));
  try {
    return await window;
  } finally {
    if (float && !float.told.ritual) tell(float, "staff", 0);
  }
}

const costs = ({ xp, gems, tablet, lacks }, short) => join(
  ...(xp ? [lacks === "xp" ? "§c" : "", t(xp === 1 ? "kaw.magie.table.level" : "kaw.magie.table.levels", xp), "§r · "] : []),
  lacks === "gems" ? "§c" : "", t("kaw.magie.table.gems", gems), "§r", ...(tablet && !short ? [" · ", t(`item.${tablet}`)] : []));
const gain = ({ name, to }) => t(to === 1 ? `spell.kingdomsatwar.${name}.short` : `spell.kingdomsatwar.${name}.level${to}`);

const rankName = stack => t(`staff.kingdomsatwar.rank.${RANKS[rankOf(stack)].id}`);
/** Schreibt ein, wenn er noch am Tisch steht (das Fenster kann lange offen gewesen sein). */
const write = (player, name, at) => {
  const there = stands(player.dimension, at) && Math.hypot(player.location.x - at.x, player.location.z - at.z) < 10;
  return there && inscribe(player, name, at);
};
function refuse(player, plan) {
  snd(player.dimension, "BEACON_DEACTIVATE", player.location, 0.5, 1.6);
  actionbar(player, "§c", t(`gui.kingdomsatwar.magic_table.status.need_${plan.lacks === "xp" ? "experience" : "aetherit"}`));
}

export function openTable(player, at) {
  const { stack } = bestStaff(player) ?? {};
  if (!stack) return list(player, { title: t("container.kingdomsatwar.magic_table"), body: t("kaw.magie.table.no_staff"), entries: [] });
  return laidDown(player, at, stack, (drawn(player) ? tableView : tableList)(player, at));
}

/** Die Scheibe: Ein Klick auf einen Zauber, der sich einschreiben lässt, sucht ihn aus; der Knopf rechts schreibt ihn ein. */
function tableView(player, at, wish) {
  const { stack } = bestStaff(player) ?? {};
  if (!stack) return undefined;
  const have = stock(player), plans = inscriptions(player, stack, have), levels = known(stack), plan = plans.find(p => p.name === wish) ?? plans.find(p => !p.lacks) ?? plans[0];
  const gems = have.get(AETHERIT) ?? 0;
  const step = p => join(COLOR[p.name], "§l", spellName(p.name), "§r  §6", ...(p.from ? [numeral(p.from), " > "] : []), numeral(p.to));
  const price = (glyph, enough, ...parts) => join("§r", glyph, enough ? " §a" : " §c", ...parts, "§r");
  /** Kraft, Mana und Ruhezeit dieser Stufe, davor die der jetzigen. */
  const change = (p, of) => [...(p.from ? [of(p.from), " > "] : []), of(p.to)];
  const about = p => lines(step(p), ...(p.to === 1 ? [join("§f", t("gui.kingdomsatwar.magic_table.learn"))] : []), join(p.to === 1 ? "§7" : "§f", gain(p)), "",
    ...(p.tablet ? [price(GLYPHS.slate, true, t(`item.${p.tablet}`))] : []),
    price(GLYPHS.gem, p.lacks === undefined || gems >= p.gems, t("kaw.magie.table.gems", p.gems)),
    ...(p.xp ? [price(GLYPHS.xp, p.lacks === undefined || player.level >= p.xp, t(p.xp === 1 ? "kaw.magie.table.level" : "kaw.magie.table.levels", p.xp))] : []), "",
    join("§r", GLYPHS.might, " §7", t("kaw.magie.table.power", join(...change(p, level => String(Math.round(strengthOf(level) * 100)))))),
    join("§r", GLYPHS.drop, " §7", t("kaw.magie.cost", join(...change(p, level => String(manaCost(p.name, level)))))),
    join("§r", GLYPHS.clock, " §7", t("kaw.magie.table.rest", join(...change(p, level => decimal(coolingTime(p.name, level) / 20))))));
  const told = name => (levels[name]
    ? join(COLOR[name], "§l", spellName(name), "§r  §6", numeral(levels[name]), "§r\n§f", t(`spell.kingdomsatwar.${name}.description`), ...(levels[name] === MOST ? ["\n\n§7", t("gui.kingdomsatwar.magic_table.status.max_level")] : []))
    : join("§7§l", spellName(name), "§r\n§f", t(`spell.kingdomsatwar.${name}.description`), "\n\n§7", t("gui.kingdomsatwar.spell_wheel.learn")));
  const again = () => tableView(player, at, wish);
  const cells = [plainly(player, () => openTable(player, at)), ...ORDER.map(name => {
    const own = plans.find(p => p.name === name);
    if (own) return { text: about(own), icon: gem(own === plan ? "a" : "n", own.from), run: () => tableView(player, at, name) };
    return { text: told(name), icon: levels[name] ? gem("s", levels[name]) : gem("z") };
  }),
  { text: join("§7", t("kaw.magie.table.staff", rankName(stack)), "\n§r", GLYPHS.gem, ` §f${gems}   §r`, GLYPHS.xp, ` §f${player.level}`) },
  { icon: `textures/kaw/item/aetherit_staff_${RANKS[rankOf(stack)].id}${chosen(stack) === "aether_bolt" ? "" : `_${chosen(stack)}`}_icon`, text: rankName(stack) },
  plan && !plan.lacks ? { text: t("gui.kingdomsatwar.magic_table.inscribe"), run: () => write(player, plan.name, at) } : undefined,
  plan?.lacks ? { text: join("§c", t(`gui.kingdomsatwar.magic_table.status.need_${plan.lacks === "xp" ? "experience" : "aetherit"}`)), run: () => (refuse(player, plan), again()) } : undefined];
  const nothing = ORDER.every(name => levels[name] === MOST) ? "kaw.magie.table.done" : "kaw.magie.table.tablets";
  return grid(player, { page: PAGES.inscribe, title: join("§6§l", t("container.kingdomsatwar.magic_table"), "§r"), body: plan ? about(plan) : join("§f", t(nothing)), cells, focus: plan && 1 + ORDER.indexOf(plan.name) });
}

/** Als Liste mit Nachfrage, für alle, die einfache Fenster haben. */
function tableList(player, at) {
  const { stack } = bestStaff(player), title = t("container.kingdomsatwar.magic_table");
  const have = stock(player), plans = inscriptions(player, stack, have), levels = known(stack);
  const learned = ORDER.filter(name => levels[name]).flatMap((name, i) => [i ? "§r, " : "", spellName(name), ` ${numeral(levels[name])}`]);
  const body = join(t("kaw.magie.table.staff", rankName(stack)), "\n§7", ...learned, "\n§r", t("kaw.magie.table.have", have.get(AETHERIT) ?? 0, player.level), "\n");
  const entries = plans.map(plan => ({
    text: join(spellName(plan.name), ` ${numeral(plan.to)}`), icon: `textures/kaw/gui/magic/${plan.name}`, info: costs(plan, true),
    run: async () => {
      if (plan.lacks) return refuse(player, plan);
      const sure = await confirm(player, { title: join(spellName(plan.name), ` ${numeral(plan.to)}`), body: join(gain(plan), "\n\n", costs(plan)), yes: t("gui.kingdomsatwar.magic_table.inscribe"), no: t("kaw.magie.table.no") });
      return sure && player.isValid && write(player, plan.name, at);
    },
  }));
  if (!plans.some(plan => plan.tablet)) entries.push({ text: t("kaw.magie.table.tablets") });
  if (ORDER.every(name => levels[name] === MOST)) entries.push({ text: t("kaw.magie.table.done") });
  return list(player, { title, body, entries });
}

block("kingdomsatwar:magic_table", {
  onPlayerInteract: ({ player, block: b }) => void (player && openTable(player, { ...b.location })),
  onTick({ block: b, dimension }) {
    const { x, y, z } = b.location;
    if (!nearestTo(dimension, { x: x + 0.5, y, z: z + 0.5 })) return;
    const float = above(dimension, b.location);
    if (float) float.until = Math.max(float.until, system.currentTick + 60);
    fx(dimension, "ENCHANT", { x: x + 0.5, y: y + 1.5, z: z + 0.5 }, 5, { x: 0.7, y: 0.3, z: 0.7 }, 0.5);
    if (Math.random() < 0.5) fx(dimension, "END_ROD", { x: x + 0.5 + (Math.random() - 0.5) * 0.8, y: y + 0.85, z: z + 0.5 + (Math.random() - 0.5) * 0.8 }, 1, 0, 0.01);
  },
});
