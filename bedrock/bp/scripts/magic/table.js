// Der Magietisch: schreibt Zaubertafeln (und die alten Elementrunen) in den Aetherit-Stab ein – jeder Zauber hat drei Stufen, jede kostet eine
// Tafel, Aetherit und Erfahrungsstufen; ohne Tafel wird der Aether-Blitz stärker. In Bedrock gibt es keine eigenen Fenster mit Fächern, darum
// bleibt alles im Inventar: Der Tisch nimmt sich, was er braucht.
import { TextPrimitive, system, world } from "@minecraft/server";
import { block } from "../core/components.js";
import { everyoneIn } from "../core/everyone.js";
import { rgb } from "../core/fx.js";
import { confirm, list } from "../core/menu.js";
import { actionbar, join, t } from "../core/text.js";
import { later, report } from "../core/time.js";
import { GLYPHS } from "../data/magic.js";
import { creative, fx, snd } from "../gear/lib.js";
import { charging, circle, pillar, ringOf } from "./fx.js";
import { bestStaff, choose, known, learn, rankOf, spellLevels, spellName } from "./staff.js";
import { MOST, numeral, ORDER, SPELLS } from "./spells.js";

const TABLE = "kingdomsatwar:magic_table", AETHERIT = "kingdomsatwar:aetherit";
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
  if (!creative(player)) {
    take(player, AETHERIT, plan.gems);
    player.addLevels(-plan.xp);
  }
  if (plan.tablet) take(player, plan.tablet, 1);
  bagOf(player).setItem(slot, learn(stack, name, plan.to));
  choose(player, name, slot);
  if (at) ritual(player.dimension, at, name);
  return true;
}

/** Was der Spieler sieht, während sich die Rune in den Stab brennt: Kreis, Licht und das Zeichen des Zaubers, das aufsteigt. */
function ritual(dimension, at, name) {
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
  rise(dimension, over, GLYPHS[name], color, 46);
}
function rise(dimension, at, glyph, color, ticks) {
  try {
    const shape = new TextPrimitive(at, glyph);
    shape.color = { ...rgb(color), alpha: 1 };
    shape.backgroundColorOverride = { red: 0, green: 0, blue: 0, alpha: 0 };
    shape.scale = 2.4;
    shape.timeLeft = ticks / 20;
    shape.maximumRenderDistance = 32;
    world.primitiveShapesManager.addText(shape, dimension);
    const step = t => {
      if (t >= ticks - 2) return;
      shape.setLocation({ x: at.x, y: at.y + (t / ticks) * 0.7, z: at.z });
      later(2, () => step(t + 2), "Einschreiben");
    };
    step(0);
  } catch (error) {
    report("Einschreiben", error);
  }
}

const costs = ({ xp, gems, tablet, lacks }, short) => join(
  ...(xp ? [lacks === "xp" ? "§c" : "", t(xp === 1 ? "kaw.magie.table.level" : "kaw.magie.table.levels", xp), "§r · "] : []),
  lacks === "gems" ? "§c" : "", t("kaw.magie.table.gems", gems), "§r", ...(tablet && !short ? [" · ", t(`item.${tablet}`)] : []));
const gain = ({ name, to }) => t(to === 1 ? `spell.kingdomsatwar.${name}.short` : `spell.kingdomsatwar.${name}.level${to}`);

export async function openTable(player, at) {
  const { stack } = bestStaff(player) ?? {}, title = t("container.kingdomsatwar.magic_table");
  if (!stack) return list(player, { title, body: t("kaw.magie.table.no_staff"), entries: [] });
  const have = stock(player), plans = inscriptions(player, stack, have), levels = known(stack);
  const learned = ORDER.filter(name => levels[name]).flatMap((name, i) => [i ? "§r, " : "", spellName(name), ` ${numeral(levels[name])}`]);
  const body = join(t("kaw.magie.table.staff", t(`staff.kingdomsatwar.rank.${["apprentice", "adept", "mage", "magister", "archmage", "aetherlord"][rankOf(stack)]}`)), "\n§7", ...learned, "\n§r",
    t("kaw.magie.table.have", have.get(AETHERIT) ?? 0, player.level), "\n");
  const entries = plans.map(plan => ({
    text: join(spellName(plan.name), ` ${numeral(plan.to)}`), icon: `textures/kaw/gui/magic/${plan.name}`, info: costs(plan, true),
    run: async () => {
      if (plan.lacks) {
        snd(player.dimension, "BEACON_DEACTIVATE", player.location, 0.5, 1.6);
        actionbar(player, "§c", t(`gui.kingdomsatwar.magic_table.status.need_${plan.lacks === "xp" ? "experience" : "aetherit"}`));
        return undefined;
      }
      const sure = await confirm(player, { title: join(spellName(plan.name), ` ${numeral(plan.to)}`), body: join(gain(plan), "\n\n", costs(plan)), yes: t("gui.kingdomsatwar.magic_table.inscribe"), no: t("kaw.magie.table.no") });
      if (!sure || !player.isValid) return undefined;
      const there = player.dimension.getBlock(at)?.typeId === TABLE && Math.hypot(player.location.x - at.x, player.location.z - at.z) < 10;
      return there && inscribe(player, plan.name, at);
    },
  }));
  if (!plans.some(plan => plan.tablet)) entries.push({ text: t("kaw.magie.table.tablets") });
  if (ORDER.every(name => levels[name] === MOST)) entries.push({ text: t("kaw.magie.table.done") });
  return list(player, { title, body, entries });
}

block("kingdomsatwar:magic_table", {
  onPlayerInteract: ({ player, block: b }) => void (player && openTable(player, { ...b.location })),
  // Sieben Lichter kreisen um die Platte, solange jemand in der Nähe ist – je eines für jeden Zauber; die sein Stab schon kann, leuchten in ihrer Farbe
  onTick({ block: b, dimension }) {
    const { x, y, z } = b.location, guest = everyoneIn(dimension.id).find(p => Math.abs(p.location.x - x) < 12 && Math.abs(p.location.z - z) < 12 && Math.abs(p.location.y - y) < 8);
    if (!guest) return;
    const levels = spellLevels(guest);
    fx(dimension, "ENCHANT", { x: x + 0.5, y: y + 1.5, z: z + 0.5 }, 5, { x: 0.7, y: 0.3, z: 0.7 }, 0.5);
    ORDER.forEach((name, i) => ringOf(dimension, "glow", { x: x + 0.5, y: y + 1.12, z: z + 0.5 }, 0.66, {
      n: 1, spin: 40, ticks: 40, size: levels[name] ? 0.12 : 0.07, a0: (system.currentTick + i * 360 / ORDER.length) % 360, color: levels[name] ? SPELLS[name].color : 0x9a7acc, glow: true }));
    if (Math.random() < 0.5) fx(dimension, "END_ROD", { x: x + 0.5 + (Math.random() - 0.5) * 0.8, y: y + 0.85, z: z + 0.5 + (Math.random() - 0.5) * 0.8 }, 1, 0, 0.01);
  },
});
