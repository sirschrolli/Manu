// Das Gerüst für alles, was eine Waffe oder ein Werkzeug über den Hieb hinaus kann.
//
//   gearItem("morning_star", {
//     bonus(hit, ctx) { hit.amount *= 1.5; },     vor dem Treffer: mehr Schaden (nur bei echten Hieben, nicht bei Fähigkeiten)
//     hit(ctx) { … },                             nach jedem Treffer, der ankam: ctx.target, ctx.amount, ctx.falling (Sprungschlag)
//     kill(ctx) { … },                            wenn ein Hieb (oder die Fähigkeit) es niederstreckte
//     use(ctx) { …; return 160; },                Antippen; die Zahl ist die Abklingzeit in Ticks (nichts: keine)
//     on(ctx, { block, face }) { … },             Antippen eines Blocks; `false`: damit ist nichts zu machen, dann gilt `use`
//     hold: { ready: 16, tick(ctx, held), release(ctx, held) },     Halten und loslassen; `release` gibt wie `use` die Abklingzeit zurück
//     held(player, stack, slot) { … },            zehnmal in fünf Sekunden, solange er es in einer Hand hält
//   });
//
// ctx: { player, stack, dimension, sneaking, target, amount, falling, sharp (Stufe Schärfe), wear(n) }.
// Die Abklingzeit zeigt das Spiel am Gegenstand selbst: Jedes Stück hat in seinem JSON eine eigene Gruppe „kaw_<name>“ (bp/items/ausruestung.patch.json).
// Schwere Waffen mit einer Fähigkeit haben darum keine Pause zwischen den Hieben mehr im JSON; wie in Java zählt ein übereilter Hieb weniger (`power`).
import { EquipmentSlot, system, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { every, guard, later, report } from "../core/time.js";
import { GEAR } from "../data/gear.js";
import { SLOW, WEAPONS } from "../data/magic.js";
import { whileWorn } from "./armor.js";
import { ability, baseDamage, creative, enchantment, falling, inHand, isPlayer, short, spectator, wear } from "./lib.js";

const items = new Map();
export function gearItem(names, definition) {
  for (const name of [names].flat()) items.set(name, { ...items.get(name), ...definition });
}
export const definitionOf = stack => (stack?.typeId.startsWith("kingdomsatwar:") ? items.get(short(stack.typeId)) : undefined);
/** Alle Gegenstände mit eigener Wirkung (für die Proben). */
export const allGear = () => items;

export const category = stack => `kaw_${short(stack.typeId)}`;
export const cooling = (player, stack) => player.getItemCooldown(category(stack));
export const cool = (player, stack, ticks) => ticks > 0 && player.startItemCooldown(category(stack), Math.min(32767, Math.round(ticks)));

function context(player, stack, more) {
  return {
    player, stack, dimension: player.dimension, sneaking: player.isSneaking, falling: false,
    get sharp() {
      return enchantment(stack, "sharpness");
    },
    /** Schaden einer Fähigkeit gegen dieses Ziel, mit den Verzauberungen der Waffe. */
    power: (target, amount) => ability(stack, target, amount),
    wear: (n = 1) => wear(player, n),
    ...more,
  };
}

function run(name, what, fn, ...args) {
  try {
    return fn(...args);
  } catch (error) {
    report(`${name}.${what}`, error);
    return undefined;
  }
}

// ------------------------------------------------------------------------------------------- Antippen
/** Wann jeder zuletzt etwas benutzt hat – das Spiel meldet ein Antippen mit Blick auf einen Block manchmal doppelt. */
const last = new Map();

function use(player, stack) {
  const definition = definitionOf(stack);
  if (!definition?.use || !alive(player) || spectator(player)) return;
  const now = system.currentTick;
  if (now - (last.get(player.id) ?? -10) < 4 || cooling(player, stack) > 0) return;
  last.set(player.id, now);
  const ticks = run(stack.typeId, "use", definition.use, context(player, stack));
  if (typeof ticks === "number") cool(player, stack, ticks);
}
world.afterEvents.itemUse.subscribe(guard("Antippen", ({ source, itemStack }) => use(source, itemStack)));

/** Blöcke, die sich selbst angesprochen fühlen: Dort gilt das Antippen ihnen, nicht der Waffe. */
const TALKS = /chest|barrel|shulker|door|gate|button|lever|table|furnace|smoker|anvil|enchant|brewing|beacon|hopper|dispenser|dropper|loom|grindstone|stonecutter|lectern|bed$|bell|jukebox|noteblock|repeater|comparator|daylight|sign|cauldron|composter|pot$|campfire|anchor|crafter|bookshelf|frame|cake|dragon_egg/;
const PLAIN = /stone|brick|plank|log$|wood$|leaves|slab|stairs|wall$|_ore|sand|dirt|grass|moss|tile|shale|block$|pillar|glass/;
const talks = id => (id.startsWith("kingdomsatwar:") ? !PLAIN.test(id) || TALKS.test(id) : TALKS.test(id));
// `playerInteractWithBlock` meldet nur Blöcke, die selbst etwas tun; dieses hier kommt bei jedem Block
world.afterEvents.itemStartUseOn.subscribe(guard("Antippen am Block", ({ source: player, itemStack: stack, block, blockFace: face }) => {
  const definition = definitionOf(stack);
  if (!definition?.use && !definition?.on || !player.isSneaking && talks(block.typeId)) return;
  const instead = () => definition.use && later(1, () => use(player, stack), "Antippen am Block");
  if (!definition.on) return void instead();
  if (!alive(player) || spectator(player) || system.currentTick - (last.get(player.id) ?? -10) < 4 || cooling(player, stack) > 0) return;
  const result = run(stack.typeId, "on", definition.on, context(player, stack), { block, face });
  if (result === false) return void instead();
  last.set(player.id, system.currentTick);
  if (typeof result === "number") cool(player, stack, result);
}));

// ------------------------------------------------------------------------------------------- Halten und loslassen
/** Spieler -> { stack, since, definition } */
const holding = new Map();
export const holdingSince = player => holding.get(player.id)?.since;

world.afterEvents.itemStartUse.subscribe(guard("Halten", ({ source: player, itemStack: stack }) => {
  const definition = definitionOf(stack);
  // Beim Ausholen startet das Spiel die Abklingzeit aus dem JSON selbst (zwei Ticks); eine von uns ließe das Ausholen gar nicht erst zu
  if (!definition?.hold || cooling(player, stack) > 3) return;
  holding.set(player.id, { player, stack, since: system.currentTick, definition });
  if (definition.hold.start) run(stack.typeId, "start", definition.hold.start, context(player, stack));
}));
world.afterEvents.itemReleaseUse.subscribe(guard("Loslassen", ({ source: player }) => {
  const held = holding.get(player.id);
  if (!held) return;
  holding.delete(player.id);
  const { stack, since, definition } = held, ticks = system.currentTick - since;
  if (ticks < (definition.hold.ready ?? 0) || inHand(player)?.typeId !== stack.typeId) return void run(stack.typeId, "stop", definition.hold.stop ?? (() => {}), context(player, stack), ticks);
  const rest = run(stack.typeId, "release", definition.hold.release, context(player, inHand(player)), ticks);
  if (typeof rest === "number") cool(player, stack, rest);
}));
world.afterEvents.itemStopUse.subscribe(guard("Abgebrochen", ({ source: player }) => {
  later(1, () => {
    const held = holding.get(player.id);
    if (!held) return;
    holding.delete(player.id);
    if (held.definition.hold.stop) run(held.stack.typeId, "stop", held.definition.hold.stop, context(player, held.stack), system.currentTick - held.since);
  }, "Abgebrochen");
}));
every(1, () => {
  for (const [id, held] of holding) {
    if (!held.player.isValid || !alive(held.player) || inHand(held.player)?.typeId !== held.stack.typeId) {
      holding.delete(id);
      if (held.player.isValid && held.definition.hold.stop) run(held.stack.typeId, "stop", held.definition.hold.stop, context(held.player, held.stack), 0);
      continue;
    }
    if (held.definition.hold.tick) run(held.stack.typeId, "tick", held.definition.hold.tick, context(held.player, held.stack), system.currentTick - held.since);
  }
}, "Halten");

// ------------------------------------------------------------------------------------------- Zuschlagen
/** Wann jeder zuletzt ausgeholt hat, und womit. */
const swings = new Map();
world.afterEvents.playerSwingStart.subscribe(guard("Ausholen", ({ player, swingSource }) => {
  if (swingSource === "Attack" || swingSource === "Mine") swings.set(player.id, system.currentTick);
}));

/** Wie weit er ausgeholt hat, 0 bis 1 (Java: getAttackStrengthScale). Nur schwere Waffen mit einer Fähigkeit brauchen das; allen anderen gibt ihr JSON eine Pause. */
export function strength(player, stack) {
  const interval = SLOW[short(stack?.typeId)];
  if (!interval) return 1;
  return Math.min(1, (system.currentTick - (swings.get(player.id) ?? -100) + 0.5) / interval);
}

/** Treffer dieses Ticks: Was vor dem Schaden galt (Sprungschlag, Wucht), braucht man danach noch. */
const struck = new Map();

onDamage("Waffen", 10, hit => {
  if (!hit.melee || hit.scripted || !isPlayer(hit.attacker)) return;
  const player = hit.attacker, stack = hit.weapon;
  if (!stack?.typeId.startsWith("kingdomsatwar:")) return;
  const name = short(stack.typeId), definition = items.get(name), base = baseDamage(stack);
  // Was das Spiel schon abgezogen hat (Rüstung, Widerstand), gilt auch für jeden festen Zuschlag
  const share = base > 0 ? Math.min(1, hit.amount / base) : 1;
  const extra = points => void (hit.amount += points * share);
  const fix = GEAR[name]?.fix;
  if (fix) extra(fix);
  const full = strength(player, stack);
  const now = { falling: falling(player), full, tick: hit.now, player };
  struck.set(hit.target.id, now);
  // Schärfe auf Waffen, die stärker sind als ein Diamantschwert, wirkt im selben Verhältnis wie dort (WeaponPower.melee)
  const sharp = enchantment(stack, "sharpness");
  if (sharp && base > 8) extra(Math.max(0, (base * (0.5 * sharp + 0.5)) / 7 - 1.25 * sharp));
  if (definition?.bonus) run(name, "bonus", definition.bonus, hit, context(player, stack, { target: hit.target, amount: hit.amount, falling: now.falling, extra, share }));
  if (full < 1) hit.amount *= 0.2 + full * full * 0.8;
});

afterDamage("Waffen", hit => {
  if (!hit.melee || hit.scripted || !isPlayer(hit.attacker)) return;
  const stack = hit.weapon, definition = definitionOf(stack);
  const before = struck.get(hit.target.id);
  struck.delete(hit.target.id);
  const blow = GEAR[short(stack?.typeId)]?.knockback;
  if (blow && hit.target.isValid) knock(hit.attacker, hit.target, blow);
  if (!definition?.hit) return;
  run(stack.typeId, "hit", definition.hit, context(hit.attacker, stack, { target: hit.target, amount: hit.amount, falling: before?.falling ?? false, full: (before?.full ?? 1) > 0.9 }));
});
every(100, () => {
  for (const [id, { tick }] of struck) if (system.currentTick - tick > 40) struck.delete(id);
}, "Treffer vergessen");

/** Mehr Rückstoß (Trollkeule, Bannhammer), je Punkt ein halber Block je Tick wie in Java. */
function knock(player, target, points) {
  const look = player.getViewDirection(), long = Math.hypot(look.x, look.z) || 1;
  try {
    target.applyImpulse({ x: (look.x / long) * points * 0.5, y: 0.1, z: (look.z / long) * points * 0.5 });
  } catch {
    // reitet gerade
  }
}

on("enemy_killed", ({ player, entity, weapon, cause }) => {
  const definition = definitionOf(weapon);
  if (definition?.kill && cause === "entityAttack") run(weapon.typeId, "kill", definition.kill, context(player, weapon, { target: entity }));
});

// ------------------------------------------------------------------------------------------- In der Hand
whileWorn("In der Hand", 10, own => !!(items.get(own.main)?.held || items.get(own.off)?.held), player => {
  if (!alive(player) || spectator(player)) return;
  for (const slot of [EquipmentSlot.Mainhand, EquipmentSlot.Offhand]) {
    const stack = inHand(player, slot), definition = definitionOf(stack);
    if (definition?.held) run(stack.typeId, "held", definition.held, player, stack, slot);
  }
});

world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  for (const map of [last, holding, swings]) map.delete(playerId);
});

export const isWeapon = stack => short(stack?.typeId) in WEAPONS;
export { creative };
