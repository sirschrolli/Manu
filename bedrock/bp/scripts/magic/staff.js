// Der Aetherit-Stab: Was er kann, steht an ihm selbst (Zauber mit Stufen, gewählter Zauber, Meisterschaft). Seine Meisterschaft wächst mit jedem Treffer
// auf einen Mob, mit dessen Tod und mit jedem, den er heilt, und sein Kristall leuchtet in der Farbe des gewählten Zaubers. In Bedrock kann ein Gegenstand sein Aussehen nicht wechseln,
// darum ist jede Fassung ein eigener Gegenstand (sechs Ränge mal sieben Farben, tools/kaw/magic.py); beim Aufstieg und beim Wählen tauscht er sich aus.
//
//   Antippen: zaubern      Halten: aufladen, loslassen: zaubern      Ducken und antippen: Zauberkreis (Fenster)
//   Ducken und auf der Schnellleiste einen Platz weiter: nächster Zauber      Hauptmenü: Zauberkreis
//
// Für andere: isStaff(stack), known(stack) -> { fire: 2, … }, learn(stack, "fire", 3), bestStaff(player), staffLevel(player), withSpells({ … }, xp)
import { ItemStack, system, world } from "@minecraft/server";
import { bossOf } from "../boss/core/define.js";
import { adminEntry } from "../core/admin.js";
import { answer, ask, emit, on } from "../core/bus.js";
import { hand as give } from "../core/coins.js";
import { alive, culprit } from "../core/combat.js";
import { magesOf, staffHit } from "../core/credit.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { onTouch } from "../core/device.js";
import { everyone } from "../core/everyone.js";
import { menuEntry } from "../core/hub.js";
import { loreLines, relore } from "../core/lore.js";
import { lagOf } from "../core/lag.js";
import { owner } from "../core/owner.js";
import { hasMana, mana, spendMana } from "../core/mana.js";
import { drawn, grid, list } from "../core/menu.js";
import { gone, mark } from "../core/screen.js";
import { onJoin, stat } from "../core/stats.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { GLYPHS } from "../data/magic.js";
import { PAGES } from "../data/windows.js";
import { number } from "../hero/format.js";
import { plainly } from "../hero/look.js";
import { pack, unpack } from "../items/stack.js";
import { whileWorn, worn } from "../gear/armor.js";
import { ally, eyes, fx, isPlayer, snd } from "../gear/lib.js";
import { gearItem, holdingSince } from "../gear/use.js";
import { AETHER, charging, echo, helixOf } from "./fx.js";
import { castSpell, coolingTime, manaCost, MOST, numeral, ORDER, SPELLS } from "./spells.js";

const MOD = "kingdomsatwar:", CATEGORY = "kaw_aetherit_staff";
/** Meisterschaft: ab so viel Erfahrung, Kraft, Ticks bis zur vollen Aufladung, Anteil der Ruhezeit */
export const RANKS = [
  { id: "apprentice", item: "aetherit_staff", xp: 0, power: 0.6, charge: 24, rest: 1.25 },
  { id: "adept", item: "aetherit_staff_adept", xp: 1000, power: 0.75, charge: 22, rest: 1.15 },
  { id: "mage", item: "aetherit_staff_mage", xp: 2000, power: 0.9, charge: 19, rest: 1.05 },
  { id: "magister", item: "aetherit_staff_magister", xp: 5000, power: 1.05, charge: 16, rest: 1 },
  { id: "archmage", item: "aetherit_staff_archmage", xp: 10000, power: 1.2, charge: 13, rest: 0.9 },
  { id: "aetherlord", item: "aetherit_staff_aetherlord", xp: 100000, power: 1.5, charge: 10, rest: 0.8 },
];
/** Nur daran lernt ein Stab (Java: StaffMastery): Erfahrung je Treffer auf einen Mob, für dessen Tod und je wirklich Geheiltem. */
export const LEARNS = { hit: 5, kill: 20, heal: 5 };
/** `kaw:xp` (BEFORE): die Erfahrung von vor 1.0.13, als noch jeder Zauber welche gab. Wo sie steht, fängt der Stab von vorn an (`renew`). */
const XP = "kaw:staff_xp", BEFORE = "kaw:xp", LEVELS = "kaw:spells", CHOSEN = "kaw:spell";
const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
const bagOf = player => player.getComponent("minecraft:inventory").container;

// ------------------------------------------------------------------------------------------- Was am Stab steht
export const isStaff = stack => !!stack && stack.typeId.startsWith("kingdomsatwar:aetherit_staff");
const rankAt = xp => RANKS.reduce((found, rank, i) => (xp >= rank.xp ? i : found), 0);
/** Der Gegenstand eines Rangs mit diesem Zauber: „aetherit_staff“, „aetherit_staff_fire“, „aetherit_staff_mage_ice“ … */
const nameFor = (rank, spell) => RANKS[rank].item + (spell === "aether_bolt" ? "" : `_${spell}`);
/** Kennung -> Rang */
const FORMS = new Map(RANKS.flatMap((_, rank) => ORDER.map(spell => [MOD + nameFor(rank, spell), rank])));
export const staffXp = stack => stack.getDynamicProperty(XP) ?? 0;
export const rankOf = stack => rankAt(staffXp(stack));
/** Stammt er noch aus der Zeit vor 1.0.13? (Ein höherer Rang ohne Erfahrung kam mit einem Befehl in die Welt.) */
const outdated = stack => stack.getDynamicProperty(BEFORE) !== undefined || stack.getDynamicProperty(XP) === undefined && FORMS.get(stack.typeId) > 0;
/** Gelernte Zauber mit ihrer Stufe; den Aether-Blitz kann jeder Stab. */
export function known(stack) {
  const levels = { aether_bolt: 1 };
  for (const part of (stack.getDynamicProperty(LEVELS) ?? "").split(" ")) {
    const [name, level] = part.split(":");
    if (SPELLS[name]) levels[name] = Math.max(1, Math.min(MOST, Number(level) || 1));
  }
  return levels;
}
export function chosen(stack) {
  const name = stack.getDynamicProperty(CHOSEN);
  return known(stack)[name] ? name : "aether_bolt";
}
/** Derselbe Stab in der Fassung, die zu Rang und gewähltem Zauber passt, mit frischer Beschreibung; danach gehört der Stapel zurück ins Inventar. */
function shaped(stack) {
  const id = MOD + nameFor(rankOf(stack), chosen(stack));
  return relore(stack.typeId === id ? stack : unpack(pack(stack), id));
}
function write(stack, name, level) {
  const levels = { ...known(stack), [name]: level };
  stack.setDynamicProperty(LEVELS, ORDER.filter(n => levels[n]).map(n => `${n}:${levels[n]}`).join(" "));
  stack.setDynamicProperty(CHOSEN, name);
}
/** Schreibt einen Zauber in den Stab (und wählt ihn); gibt den neuen Stapel zurück. */
export function learn(stack, name, level) {
  write(stack, name, level);
  return shaped(stack);
}
/** Ein neuer Stab mit diesen Zaubern und so viel Meisterschaft. */
export function withSpells(levels, xp = 0) {
  const stack = new ItemStack(MOD + RANKS[rankAt(xp)].item);
  if (xp) stack.setDynamicProperty(XP, xp);
  for (const [name, level] of Object.entries(levels)) write(stack, name, level);
  return shaped(stack);
}

export const COLOR = { aether_bolt: "§d", fire: "§6", ice: "§b", lightning: "§e", nature: "§a", earth: "§n", water: "§9" };
export const spellName = name => t(`spell.kingdomsatwar.${name}`);
const rankName = i => t(`staff.kingdomsatwar.rank.${RANKS[i].id}`);
/** So viel Mana fasst jemand mit diesem Stab, ohne alles Übrige. */
const holds = rank => 100 + 20 * rank;

loreLines("stab", 5, stack => {
  if (!isStaff(stack)) return [];
  const xp = staffXp(stack), rank = rankAt(xp), next = RANKS[rank + 1], levels = known(stack), own = chosen(stack);
  return [
    join("§7", t("tooltip.kingdomsatwar.staff.level", rank, rankName(rank), Math.round(RANKS[rank].power * 100))),
    ...(next ? [join("§8", t("tooltip.kingdomsatwar.staff.progress", xp, next.xp, rank + 1, rankName(rank + 1))), join("§8", t("tooltip.kingdomsatwar.staff.learns", LEARNS.hit, LEARNS.kill, LEARNS.heal))]
      : [join("§6", t("tooltip.kingdomsatwar.staff.mastered", xp))]),
    join("§9",t("kaw.magie.staff.mana", holds(rank), spellName(own), manaCost(own, levels[own]))),
    join("§7", t("tooltip.kingdomsatwar.staff.spells")),
    ...ORDER.filter(name => levels[name]).map(name => join(name === own ? "§d > " : "   ", name === own ? COLOR[name] : "§7", spellName(name), ` §8${numeral(levels[name])}`)),
    join("§5", t("kaw.magie.staff.menu")),
  ];
});

// ------------------------------------------------------------------------------------------- In welchem Inventar steckt der beste Stab?
/** Spieler -> { rank: höchster Rang (−1: keiner), levels: höchste Stufe je Zauber }. Das Mana fragt oft, darum zählen wir nur, wenn sich an einem Stab etwas ändert. */
const seen = new Map();
/** Der Stab in der Hand, sonst der mit der meisten Meisterschaft: { stack, slot } */
export function bestStaff(player, hand = true) {
  const bag = bagOf(player), here = bag.getItem(player.selectedSlotIndex);
  if (hand && isStaff(here)) return { stack: here, slot: player.selectedSlotIndex };
  let found, most = -1;
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!isStaff(stack) || staffXp(stack) <= most) continue;
    found = { stack, slot };
    most = staffXp(stack);
  }
  return found;
}
/** Ein Stab von vor 1.0.13 fängt von vorn an, seine Zauber behält er; wer ihn trägt, erfährt es. */
function renew(player, slot, stack) {
  const before = stack.getDynamicProperty(BEFORE) ?? RANKS[FORMS.get(stack.typeId) ?? 0].xp;
  stack.setDynamicProperty(BEFORE, undefined);
  const next = shaped(stack);
  bagOf(player).setItem(slot, next);
  if (before >= RANKS[1].xp) tell(player, "§d", t("staff.kingdomsatwar.renewed", LEARNS.hit, LEARNS.kill, LEARNS.heal));
  return next;
}
function count(player) {
  const bag = bagOf(player), found = { rank: -1, levels: {} }, raised = holdingSince(player) !== undefined;
  for (let slot = 0; slot < bag.size; slot++) {
    let stack = bag.getItem(slot);
    if (!isStaff(stack)) continue;
    // (holt er gerade damit aus, warten wir: Den Stab in der Hand jetzt zu ändern, bräche es ab)
    if (outdated(stack) && !(raised && slot === player.selectedSlotIndex)) stack = renew(player, slot, stack);
    found.rank = Math.max(found.rank, rankOf(stack));
    for (const [name, level] of Object.entries(known(stack))) found.levels[name] = Math.max(found.levels[name] ?? 0, level);
  }
  seen.set(player.id, found);
}
export const staffLevel = player => Math.max(0, seen.get(player.id)?.rank ?? 0);
export const hasStaff = player => (seen.get(player.id)?.rank ?? -1) >= 0;
/** Zauber, die seine Stäbe können: { fire: 2, … } */
export const spellLevels = player => seen.get(player.id)?.levels ?? {};
answer("staff_level", ({ player }) => staffLevel(player));
// Für die Fortschritte: „staff“ (Rang plus eins, 0 ohne Stab) und „spell/fire“ (Stufe)
answer("meter", ({ player, id }) => (id === "staff" ? (seen.get(player.id)?.rank ?? -1) + 1 : id.startsWith("spell/") ? seen.get(player.id)?.levels[id.slice(6)] ?? 0 : undefined));
const moved = new Set();
world.afterEvents.playerInventoryItemChange.subscribe(({ player, itemStack, beforeItemStack }) => {
  if (!isStaff(itemStack) && !isStaff(beforeItemStack) || moved.has(player.id)) return;
  moved.add(player.id);
  later(2, () => {
    moved.delete(player.id);
    if (player.isValid) count(player);
  }, "Stab");
});
onJoin(player => later(10, () => player.isValid && count(player), "Stab"));
every(400, () => everyone().forEach(guard("Stab", player => player.isValid && count(player))), "Stab");

// ------------------------------------------------------------------------------------------- Ruhezeiten: jeder Zauber hat seine eigene
/** Spieler -> { Zauber: Tick, ab dem er wieder geht } */
const resting = new Map();
export const restOf = (player, name) => Math.max(0, (resting.get(player.id)?.[name] ?? 0) - system.currentTick);
/** Am Stab zeigt das Spiel die Ruhezeit des gewählten Zaubers. */
const showRest = (player, name) => player.startItemCooldown(CATEGORY, restOf(player, name));

// ------------------------------------------------------------------------------------------- Zaubern
/** Erfahrung, die noch nicht am Stab steht: Was ein Zauber auf einmal trifft, kommt zusammen daran. */
const pending = new Map();
/** Der Stab in seiner Hand hat etwas gelernt. */
function award(player, amount) {
  if (!isStaff(bagOf(player).getItem(player.selectedSlotIndex))) return;
  if (!pending.has(player.id)) soon(() => player.isValid && settle(player), "Stab lernt");
  pending.set(player.id, (pending.get(player.id) ?? 0) + amount);
}
/** Schreibt es an den Stab und legt ihn zurück (aufgestiegen: als den des nächsten Rangs). Holt er gerade aus, warten wir: Den Stab in der Hand jetzt zu ändern, bräche es ab. */
function settle(player) {
  if (!pending.has(player.id) || holdingSince(player) !== undefined) return;
  const bag = bagOf(player), slot = player.selectedSlotIndex, stack = bag.getItem(slot);
  if (!isStaff(stack) || outdated(stack)) return;
  const xp = staffXp(stack), next = xp + pending.get(player.id), before = rankAt(xp), after = rankAt(next);
  pending.delete(player.id);
  stack.setDynamicProperty(XP, next);
  bag.setItem(slot, shaped(stack));
  if (after === before) return;
  const { dimension } = player, at = { ...player.location };
  count(player);
  tell(player, "§6", t("staff.kingdomsatwar.rank_up", after, join("§d", rankName(after), "§6")));
  actionbar(player, "§d", t("staff.kingdomsatwar.rank_up.overlay", after, rankName(after)));
  snd(dimension, "PLAYER_LEVELUP", at, 0.8, 1.4);
  snd(dimension, "AMETHYST_BLOCK_RESONATE", at, 1.2, 0.8);
  helixOf(dimension, "glow", up(at, 0.1), { height: 2.2, r0: 1.2, r1: 1.2, turns: 2, spin: 200, n: 40, size: 0.2, ticks: 26, color: AETHER, glow: true });
  fx(dimension, "END_ROD", up(at, 1), 30, { x: 0.6, y: 0.8, z: 0.6 }, 0.08);
}

/** Zaubert mit dem Stab in der Hand. `charge`: Aufladung 0 bis 1. */
export function castStaff(player, stack, charge) {
  const name = chosen(stack), level = known(stack)[name], rank = RANKS[rankOf(stack)], { dimension } = player;
  if (restOf(player, name) > 0) return false;
  let cost = Math.max(1, Math.round(manaCost(name, level, charge) * (1 - Math.min(0.9, stat(player, "mana_cost")))));
  if (!hasMana(player, cost)) {
    snd(dimension, "BEACON_DEACTIVATE", player.location, 0.6, 1.8);
    fx(dimension, "SMOKE", up(player.location, 1), 6, 0.3, 0.01);
    actionbar(player, "§9", t("message.kingdomsatwar.mana.empty", cost, Math.floor(mana(player))));
    return false;
  }
  const power = rank.power * (1 + 0.5 * charge), healed = n => award(player, LEARNS.heal * n);
  if (!castSpell(player, name, level, power, { healed })) return false;
  // Zauberecho (Kleinod): Er hallt nach, ohne Mana zu kosten
  if (Math.random() < stat(player, "echo")) {
    later(12, () => {
      if (!player.isValid || !alive(player) || !castSpell(player, name, level, power, { healed })) return;
      echo(player.dimension, up(player.location, 0.05), 4, 20, 0xb08cff);
      fx(player.dimension, "SOUL", up(player.location, 1), 10, { x: 0.4, y: 0.5, z: 0.4 }, 0.02);
      snd(player.dimension, "AMETHYST_BLOCK_RESONATE", player.location, 0.9, 0.7);
    }, "Zauberecho");
  }
  if (Math.random() < stat(player, "mana_free")) {
    cost = 0;
    fx(dimension, "GLOW", up(player.location, 1.1), 10, { x: 0.35, y: 0.45, z: 0.35 }, 0.02);
    snd(dimension, "AMETHYST_BLOCK_CHIME", player.location, 0.7, 1.6);
  }
  spendMana(player, cost);
  const ticks = Math.max(1, Math.round(coolingTime(name, level) * rank.rest));
  resting.set(player.id, { ...resting.get(player.id), [name]: system.currentTick + ticks });
  showRest(player, name);
  emit("spell_cast", { player, spell: name, level, charge });
  return true;
}
const chargeOf = (stack, held) => Math.max(0, Math.min(1, (held - 2) / RANKS[rankOf(stack)].charge));

/** Wer gerade auflädt: Kennung -> { spell, need } (im Schleichen öffnet sich statt dessen der Zauberkreis) */
const loading = new Map();
gearItem([...FORMS.keys()].map(id => id.slice(MOD.length)), {
  category: CATEGORY,
  hold: {
    ready: 0,
    most: stack => RANKS[rankOf(stack)].charge + 42,
    start({ player, stack, dimension, sneaking }) {
      if (sneaking) return void later(2, () => player.isValid && openSpells(player), "Zauberkreis");
      loading.set(player.id, { spell: chosen(stack), need: RANKS[rankOf(stack)].charge });
      snd(dimension, "AMETHYST_BLOCK_RESONATE", player.location, 0.6, 1.6);
    },
    tick({ player, dimension }, held) {
      const own = loading.get(player.id);
      if (!own) return;
      const { color } = SPELLS[own.spell], charge = Math.max(0, Math.min(1, (held - 2) / own.need)), at = player.location;
      if (held === own.need + 2) {
        snd(dimension, "AMETHYST_BLOCK_CHIME", at, 1.2, 1.4);
        snd(dimension, "BEACON_POWER_SELECT", at, 0.5, 1.8);
      }
      if (held > 2 && held % 4 === 0) charging(dimension, up(at, 0.05), charge, held * (3 + 6 * charge), color, 6);
      if (held % 2 || Math.random() > 0.5 + charge * 0.5) return;
      const look = player.getViewDirection(), from = eyes(player), a = Math.random() * Math.PI * 2, r = 0.8 + Math.random() * 0.5;
      fx(dimension, "dust", { x: from.x + look.x * 0.9 + Math.cos(a) * r, y: from.y + look.y * 0.9 - 0.4 + (Math.random() - 0.3) * r, z: from.z + look.z * 0.9 + Math.sin(a) * r }, 1, 0, 0, { color, size: 0.6 + charge * 0.5 });
    },
    release({ player, stack }, held) {
      if (loading.delete(player.id)) castStaff(player, stack, chargeOf(stack, held));
    },
    stop: ({ player }) => void loading.delete(player.id),
  },
});

// ------------------------------------------------------------------------------------------- Woran er lernt
/** So lange (Ticks) nach dem letzten Treffer des Stabs zählt ein Tod ohne Täter – Flammen, Frost, ein Sturz – noch für ihn. */
const AFTERMATH = 100;
/** Wesen -> { by: Spieler, der es zuletzt mit dem Stab traf, at: Tick } */
const struck = new Map();
/** Kam dieser Treffer (oder Sieg) aus dem Stab, von einem Zauber oder einem Schlag mit ihm? (Die Waffe erst ansehen, wenn es darauf ankommt.) */
const byStaff = hit => hit.cause === "magic" || hit.cause === "entityAttack" && isStaff(hit.weapon);
/** Nur Mobs zählen, und nicht seine eigenen Tiere, Drachen und Soldaten. Auch ein Belagerungsgerät hat in Bedrock Leben, ist aber keiner: Am eigenen Rammbock lernte der Stab sonst, so oft man
 *  ihn schlägt und wieder flickt. */
const lifeless = entity => entity.typeId === "minecraft:armor_stand" || !entity.hasComponent("minecraft:health") || !!entity.getComponent("minecraft:type_family")?.hasTypeFamily("inanimate");
const counts = (player, entity) => !isPlayer(entity) && !lifeless(entity) && !ally(player, entity);
afterDamage("Stab lernt", hit => {
  const { attacker: player, target } = hit;
  if (!isPlayer(player) || !(hit.amount > 0) || !byStaff(hit) || !counts(player, target)) return;
  struck.set(target.id, { by: player.id, at: hit.now });
  staffHit(target, player);
  award(player, LEARNS.hit);
});
/** Wer dieses Wesen eben noch mit dem Stab traf (und im Spiel ist): Ihm gilt ein Tod, an dem gerade niemand schuld ist. */
function lately(entity) {
  const last = struck.get(entity.id), player = last && system.currentTick - last.at <= AFTERMATH ? world.getEntity(last.by) : undefined;
  return player?.isValid ? player : undefined;
}
// Den letzten Treffer an einem Boss fängt sein Gerüst ab (boss/core/health.js: `hit.fell`), er stirbt dann erst nach und nach – und den Sieg meldet es jedem, der mitkämpfte. Hier zählt, wer ihn fällte.
/** Bosse, deren Tod schon angerechnet ist */
const felled = new Set();
/** Wen das Gerüst als Sieger einträgt: den Spieler selbst oder den Herrn des Soldaten */
const slayerOf = attacker => (!attacker?.isValid ? undefined : isPlayer(attacker) ? attacker.id : owner(attacker)?.id);
onDamage("Stab: ein Boss fällt", 205, hit => {
  const { target, attacker } = hit, boss = bossOf(target);
  if (!boss || boss.state === "dying") return;
  const direct = isPlayer(attacker) && byStaff(hit), { id } = target;
  // Setzt ein anderer den letzten Schlag, zählt er jedem, der ihn davor mit dem Stab traf (Java: StaffMastery.onDeath, seit 1.1.2)
  const others = attacker ? magesOf(target).filter(player => player.id !== attacker.id) : [lately(target)].filter(Boolean);
  if (!direct && !others.length) return;
  later(4, () => {
    if (boss.state !== "dying" || boss.slayer !== slayerOf(attacker) || felled.has(id)) return;
    felled.add(id);
    if (direct && attacker.isValid) award(attacker, LEARNS.kill + LEARNS.hit);
    for (const player of others) if (player.isValid) award(player, LEARNS.kill);
  }, "Stab: ein Boss fällt");
});
on("enemy_killed", won => {
  if (!won.boss && !won.solo && byStaff(won) && counts(won.player, won.entity)) award(won.player, LEARNS.kill);
});
// Niemand ist schuld: Er starb gleich nach dem Treffer an den Flammen, am Frost oder am Sturz. Oder ein anderer setzte den letzten Schlag, eine Wache, ein Soldat, ein Mitspieler: Dann zählt es
// seit 1.1.2 jedem, der ihn mit dem Stab traf (wer ihn am Ende selbst mit etwas anderem erschlägt, dessen Stab lernt nichts daraus).
world.afterEvents.entityDie.subscribe(guard("Stab: ein anderer Tod", ({ deadEntity: dead, damageSource }) => {
  if (!dead.isValid || isPlayer(dead) || bossOf(dead)) return;
  const killer = culprit(damageSource), players = damageSource.damagingEntity ? magesOf(dead).filter(player => player.id !== killer?.id) : [lately(dead)];
  for (const player of players) if (player && counts(player, dead)) award(player, LEARNS.kill);
}));
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => (felled.delete(removedEntityId), struck.delete(removedEntityId)));

// ------------------------------------------------------------------------------------------- Zauber wählen
/** Wählt einen Zauber und sagt, welcher es nun ist. */
export function choose(player, name, slot = player.selectedSlotIndex) {
  const bag = bagOf(player), stack = bag.getItem(slot);
  if (!isStaff(stack) || !known(stack)[name]) return false;
  if (chosen(stack) !== name) {
    stack.setDynamicProperty(CHOSEN, name);
    bag.setItem(slot, shaped(stack));
  }
  showRest(player, name);
  snd(player.dimension, "AMETHYST_BLOCK_HIT", player.location, 0.6, 1.2 + ORDER.indexOf(name) * 0.08);
  announce(player, name, known(stack)[name]);
  return true;
}
/** Wie in Java: Beim Wechsel steht der Name des Zaubers zweieinhalb Sekunden lang über der Schnellleiste, in seiner Farbe. */
const NAMED = 50;
const announce = (player, name, level) => emit("hud_line", { player, source: "stab", order: 40, ticks: ask("hero_bar", { player }) ? NAMED : undefined, content: [COLOR[name], spellName(name), ` ${numeral(level)}`] });

/** Bild einer Fassung auf der Scheibe (tools/kaw/spell_ui.py): z noch nicht gelernt, s gelernt, w gewählt, n lässt sich einschreiben, a ist dafür ausgesucht –
 *  dahinter die Stufe und, solange der Zauber ruht, wie viele Viertel seiner Ruhezeit noch bleiben. */
export const gem = (state, level = "", rest = 0) => `textures/kaw/gui/zauber/${state}${level}${rest ? `_${rest}` : ""}`;
/** Rang und Weg zum nächsten – steht über oder unter jedem Fenster des Stabs (`short`: So, dass es unter die Scheibe passt). */
function career(stack, short) {
  const rank = rankOf(stack), xp = staffXp(stack), next = RANKS[rank + 1], n = short ? number : String;
  const way = !next ? t("tooltip.kingdomsatwar.staff.mastered", n(xp)) : short ? t("kaw.magie.next", n(xp), n(next.xp), rankName(rank + 1))
    : t("tooltip.kingdomsatwar.staff.progress", xp, next.xp, rank + 1, rankName(rank + 1));
  return [t("tooltip.kingdomsatwar.staff.level", rank, rankName(rank), Math.round(RANKS[rank].power * 100)), way];
}

/** Der Zauberkreis: alle sieben Zauber; was der Stab noch nicht kann, sagt dort, woher man es bekommt. Ein Finger bekommt die Liste: Unter ihm steht keine Auskunft. */
export function openSpells(player) {
  const { stack, slot } = bestStaff(player) ?? {};
  if (!stack) return void actionbar(player, "§7", t("kaw.magie.no_staff"));
  return (drawn(player) && !onTouch(player) ? wheel : spellList)(player, stack, slot);
}

/** Als Scheibe wie in Java: Die Zauber liegen im Kreis, in der Mitte steht der gewählte – und unter der Maus der, auf den sie zeigt. */
function wheel(player, stack, slot) {
  const levels = known(stack), own = chosen(stack);
  const about = name => {
    const level = levels[name], rest = Math.ceil(restOf(player, name) / 20);
    if (!level) return join("§7§l", spellName(name), "§r\n§7", t("gui.kingdomsatwar.spell_wheel.locked"), "\n", t("gui.kingdomsatwar.spell_wheel.learn_short"));
    return join(COLOR[name], "§l", spellName(name), "§r\n§6", t("gui.kingdomsatwar.spell_wheel.level", numeral(level)), "§r\n§f", t(`spell.kingdomsatwar.${name}.short`), "\n§9", t("kaw.magie.cost", manaCost(name, level)),
      "§r\n", rest ? "§e" : "§a§l", rest ? t("gui.kingdomsatwar.spell_wheel.cooldown", rest) : t("gui.kingdomsatwar.spell_wheel.ready"));
  };
  const quarters = name => Math.ceil(4 * Math.min(1, restOf(player, name) / coolingTime(name, levels[name])));
  const cells = [plainly(player, () => openSpells(player)), ...ORDER.map(name => (levels[name]
    ? { text: about(name), icon: gem(name === own ? "w" : "s", levels[name], quarters(name)), run: () => choose(player, name, slot) }
    : { text: about(name), icon: gem("z") }))];
  const [rank, way] = career(stack, true);
  cells.push({ text: join("§e", rank, "§r\n§7", way, "§r\n§9", t("kaw.magie.mana", Math.floor(mana(player)))) });
  return grid(player, { page: PAGES.spells, title: t("gui.kingdomsatwar.spell_wheel"), body: about(own), cells, focus: 1 + ORDER.indexOf(own) });
}

/** Als Liste, für alle, die einfache Fenster haben. */
function spellList(player, stack, slot) {
  const levels = known(stack), own = chosen(stack), [rank, way] = career(stack);
  const head = join(rank, "\n", way, "\n§9", t("kaw.magie.mana", Math.floor(mana(player))), "§r");
  const entries = ORDER.filter(name => levels[name]).map(name => {
    const level = levels[name], rest = restOf(player, name);
    return {
      text: join(name === own ? "§l" : "", spellName(name), ` ${numeral(level)}`, name === own ? " <" : ""), icon: `textures/kaw/gui/magic/${name}`,
      info: join(t(`spell.kingdomsatwar.${name}.short`), " · ", t("kaw.magie.cost", manaCost(name, level)), ...(rest ? [" · ", t("gui.kingdomsatwar.spell_wheel.cooldown", Math.ceil(rest / 20))] : [])),
      run: () => choose(player, name, slot),
    };
  });
  const missing = ORDER.filter(name => !levels[name]);
  if (missing.length) {
    entries.push({ header: t("gui.kingdomsatwar.spell_wheel.locked") }, { text: t("gui.kingdomsatwar.spell_wheel.learn") });
    for (const name of missing) entries.push({ text: join("§8", GLYPHS.lock, " §7", spellName(name), "§r: ", t(`spell.kingdomsatwar.${name}.short`)) });
  }
  return list(player, { title: t("gui.kingdomsatwar.spell_wheel"), body: head, entries });
}
menuEntry({ order: 120, text: t("gui.kingdomsatwar.spell_wheel"), icon: "textures/kaw/item/aetherit_staff_icon", show: hasStaff, run: openSpells });

// Ducken und einen Platz weiter auf der Schnellleiste: blättert, und der Stab bleibt in der Hand. Wer weiter springt, will wirklich etwas anderes.
//
// Die Hand stellen wir zurück, aber auf seinem Bild steht sie erst nach dem ganzen Weg wieder auf dem Stab. Dreht er das Rad inzwischen weiter, zählt sein Gerät von dort, wo er sie noch
// sieht (`shown`): Zwei Rasten in einer Fünftelsekunde sahen über einen Realm wie ein Sprung über zwei Plätze aus, und er hielt plötzlich etwas anderes in der Hand.
/** Spieler -> { slot: Platz des Stabs, shown: wo seine Hand auf seinem Bild noch steht, at: Tick, in dem wir sie zurückstellten, steps: noch nicht geblätterte Schritte } */
const turning = new Map();
/** So lange (Ticks) nach dem letzten Blättern dreht er noch am Rad: Dann ist auch der Schritt auf die Chronik einer und nicht die Taste für die Fähigkeit (hero/book_key.js). */
const SPINNING = 20;
/** Schritte im Kreis der neun Plätze: von 0 nach 8 ist einer zurück. */
const around9 = d => ((d % 9) + 13) % 9 - 4;
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(guard("Zauber blättern", ({ player, previousSlotSelected: from, newSlotSelected: to }) => {
  const now = system.currentTick, last = turning.get(player.id);
  if (last?.slot === to && now - last.at < 3 || !player.isSneaking) return;                // (das waren wir selbst)
  const late = last !== undefined && now - last.at <= lagOf(player) && (from === last.slot || from === last.shown), slot = late ? last.slot : from;
  const step = around9(to - (late ? last.shown : from)), stack = Math.abs(step) <= (late ? 2 : 1) && bagOf(player).getItem(slot);
  if (!stack || !isStaff(stack)) return;
  const own = ORDER.filter(name => known(stack)[name]);
  if (own.length < 2 || !(now - (last?.at ?? -SPINNING) < SPINNING) && ask("ability_key", { player, slot: to }, false)) return;
  player.selectedSlotIndex = slot;
  if (last?.at === now) return void Object.assign(last, { shown: to, steps: last.steps + step });          // (zwei Rasten im selben Tick: Das erste „gleich“ nimmt beide mit)
  const turn = { slot, shown: to, at: now, steps: step };
  turning.set(player.id, turn);
  soon(() => {
    const here = player.isValid && bagOf(player).getItem(slot);
    if (here && isStaff(here)) choose(player, own[(((own.indexOf(chosen(here)) + turn.steps) % own.length) + own.length) % own.length], slot);
  }, "Zauber blättern");
}));

// ------------------------------------------------------------------------------------------- Solange er ihn hält
const held = own => own.main.startsWith("aetherit_staff");
/** Spieler -> { name, full }: so lange ruht dieser Zauber insgesamt (Ticks) */
const shades = new Map();
whileWorn("Stab", 10, held, player => {
  settle(player);                                                      // (was kam, während er ausholte)
  const bag = bagOf(player), slot = player.selectedSlotIndex, stack = bag.getItem(slot);
  if (!isStaff(stack)) return;
  // Ein frisch gebauter Stab bekommt seine Beschreibung, wenn ihn jemand das erste Mal hält
  if (stack.getDynamicProperty("kaw:lore") === undefined && holdingSince(player) === undefined) bag.setItem(slot, shaped(stack));
  const name = chosen(stack), level = known(stack)[name], ticks = restOf(player, name), rest = Math.ceil(ticks / 20);
  // sein Bild steht in goldener Fassung rechts neben der Schnellleiste (tools/kaw/leiste.py): Der Schatten darüber läuft in Sechzehnteln ab
  const last = shades.get(player.id), full = last?.name === name && last.full >= ticks ? last.full : ticks;
  shades.set(player.id, { name, full });
  if (ask("hero_bar", { player })) return mark(player, "kaw:zauber", `z1s${gone(ticks > 0 ? Math.ceil((16 * ticks) / full) / 16 : 0)}${name.padEnd(11, ".")}${level}`);
  // (wer die gezeichneten Anzeigen ausgestellt hat, liest es als Zeile)
  mark(player, "kaw:zauber", "");
  emit("hud_line", { player, source: "stab", order: 40, content: [GLYPHS[name], " ", COLOR[name], spellName(name), ` §7${numeral(level)}  `, rest > 1 ? `§8${rest} s` : `§9${manaCost(name, level)}`] });
}, player => {
  loading.delete(player.id);
  shades.delete(player.id);
  mark(player, "kaw:zauber", "");
  emit("hud_line", { player, source: "stab" });
});
// Beim ersten Mal in jeder Sitzung sagen wir, wie man wählt
const told = new Set();
whileWorn("Stabhinweis", 60, held, player => {
  if (told.has(player.id) || holdingSince(player) !== undefined) return;
  told.add(player.id);
  actionbar(player, "§7", t("kaw.magie.hint"));
});
/** Mit dem Stab in der Hand ist die Manaleiste immer zu sehen – und darin, was der gewählte Zauber kostet. */
answer("wants_mana", ({ player }) => held(worn(player)) || undefined);
answer("spell_cost", ({ player }) => {
  const stack = bagOf(player).getItem(player.selectedSlotIndex);
  return isStaff(stack) ? manaCost(chosen(stack), known(stack)[chosen(stack)]) : undefined;
});

world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  shades.delete(playerId);
  for (const map of [seen, resting, pending, loading, turning, moved, told]) map.delete(playerId);
});

adminEntry({ order: 60, text: t("kaw.magie.admin"), icon: "textures/kaw/item/aetherit_staff_icon", run: player => give(player, withSpells(Object.fromEntries(ORDER.map(name => [name, MOST])), RANKS.at(-1).xp)) });
