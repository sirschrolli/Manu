// Das Gerüst für alles, was eine Waffe oder ein Werkzeug über den Hieb hinaus kann.
//
//   gearItem("morning_star", {
//     bonus(hit, ctx) { hit.amount *= 1.5; },     vor dem Treffer: mehr Schaden (nur bei echten Hieben, nicht bei Fähigkeiten)
//     hit(ctx) { … },                             nach jedem Treffer, der ankam: ctx.target, ctx.amount, ctx.falling (Sprungschlag)
//     kill(ctx) { … },                            wenn ein Hieb (oder die Fähigkeit) es niederstreckte
//     use(ctx) { …; return 160; },                Antippen; die Zahl ist die Abklingzeit in Ticks (nichts: keine)
//     on(ctx, { block, face }) { … },             Antippen eines Blocks; `false`: damit ist nichts zu machen, dann gilt `use`
//     hold: { ready: 16, tick(ctx, held), release(ctx, held) },     Halten und loslassen; `release` gibt wie `use` die Abklingzeit zurück
//                                   am Handy löst es sich von selbst, wenn es drei Sekunden länger gehalten wird als nötig (`most`: eigene Zahl)
//     held(player, stack, slot) { … },            zehnmal in fünf Sekunden, solange er es in einer Hand hält
//   });
//
// ctx: { player, stack, dimension, sneaking, target, amount, falling, sharp (Stufe Schärfe), wear(n) }.
// Die Abklingzeit zeigt das Spiel am Gegenstand selbst: Jedes Stück hat in seinem JSON eine eigene Gruppe „kaw_<name>“ (bp/items/ausruestung.patch.json).
// Schwere Waffen mit einer Fähigkeit haben darum keine Pause zwischen den Hieben mehr im JSON; wie in Java zählt ein übereilter Hieb weniger (`power`).
import { EquipmentSlot, InputMode, system, world } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { on } from "../core/bus.js";
import { alive, passed } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { deaf, onBlock, onTap, onUse } from "../core/press.js";
import { actionbar, decimal, free, t } from "../core/text.js";
import { every, guard, later, report } from "../core/time.js";
import { GEAR } from "../data/gear.js";
import { SLOW, WEAPONS } from "../data/magic.js";
import { whileWorn } from "./armor.js";
import { ability, baseDamage, creative, enchantment, falling, inHand, isPlayer, ready, short, spectator, wear } from "./lib.js";

const items = new Map();
export function gearItem(names, definition) {
  for (const name of [names].flat()) items.set(name, { ...items.get(name), ...definition });
}
export const definitionOf = stack => (stack?.typeId.startsWith("kingdomsatwar:") ? items.get(short(stack.typeId)) : undefined);
/** Alle Gegenstände mit eigener Wirkung (für die Proben). */
export const allGear = () => items;

/** Gruppe der Abklingzeit; die sechs Ränge des Aetherit-Stabs teilen sich eine (`category`). */
export const category = stack => items.get(short(stack.typeId))?.category ?? `kaw_${short(stack.typeId)}`;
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

/** Eine Kunst, aus der nichts wird, sagt warum (in Java steht man dann ratlos da): „target“ kein Ziel, „room“ kein Platz, „ground“ nicht auf festem Boden, „far“ zu weit weg. */
export const miss = (player, why, ...args) => void actionbar(player, "§7", t(`kaw.ausruestung.miss.${why}`, ...args));

function use(player, stack) {
  const definition = definitionOf(stack);
  if (!definition?.use || !alive(player) || spectator(player)) return;
  if (definition.on && onBlock(player)) return;          // (der Klick galt einem Block: Das kommt gleich, siehe tapBlock)
  const now = system.currentTick;
  if (now - (last.get(player.id) ?? -10) < 4 || cooling(player, stack) > 0) return;
  last.set(player.id, now);
  worked(player, stack, run(stack.typeId, "use", definition.use, context(player, stack)));
}
/** Wer Ticks zurückgibt, hat etwas bewirkt: So lange ruht es, und der Arm holt aus. */
function worked(player, stack, ticks) {
  if (typeof ticks !== "number" || !player.isValid) return;
  cool(player, stack, ticks);
  wave(player);
}
// (`target`: Das Fadenkreuz liegt auf einem Wesen, und das Spiel sagte nichts dazu, siehe core/press.js)
onUse(guard("Antippen", ({ source, itemStack, target }) => void (target && definitionOf(itemStack)?.hold ? tap(source, itemStack) : use(source, itemStack))));

/** Blöcke, die sich selbst angesprochen fühlen: Dort gilt das Antippen ihnen, nicht der Waffe. */
const TALKS = /chest|barrel|shulker|door|gate|button|lever|table|furnace|smoker|anvil|enchant|brewing|beacon|hopper|dispenser|dropper|loom|grindstone|stonecutter|lectern|bed$|bell|jukebox|noteblock|repeater|comparator|daylight|sign|cauldron|composter|pot$|campfire|anchor|crafter|bookshelf|frame|cake|dragon_egg/;
const PLAIN = /stone|brick|plank|log$|wood$|leaves|slab|stairs|wall$|_ore|sand|dirt|grass|moss|tile|shale|block$|pillar|glass/;
const talks = id => (id.startsWith("kingdomsatwar:") ? !PLAIN.test(id) || TALKS.test(id) : TALKS.test(id));
/** Spieler -> { spot, at }: Derselbe Block noch einmal, dicht auf das vorige Mal: Er hält die Taste noch. (Der Vermessungsstab setzte sonst beide Ecken auf denselben Stein.) */
const pressed = new Map();
function holdsOn(player, { x, y, z }) {
  const now = system.currentTick, spot = `${x},${y},${z}`, own = pressed.get(player.id);
  pressed.set(player.id, { spot, at: now });
  return own?.spot === spot && now - own.at <= 8;
}
/** Jemand tippt mit einem Stück auf einen Block (Proben rufen es selbst auf: Einen echten Klick auf einen Block meldet ein simulierter Spieler nur zum Teil). */
export function tapBlock(player, stack, block, face) {
  const definition = definitionOf(stack);
  if (!player.isSneaking && talks(block.typeId)) return;
  // Wer am Handy auf einen Block tippt, statt den Knopf zu drücken: Kommt danach kein „Halten“, war es ein kurzes Antippen
  if (definition?.hold) return void later(3, () => tap(player, stack), "Antippen am Block");
  if (!definition?.use && !definition?.on) return;
  const instead = () => definition.use && later(definition.on ? 2 : 1, () => use(player, stack), "Antippen am Block");
  if (!definition.on) return void instead();
  if (holdsOn(player, block)) return;
  if (!alive(player) || spectator(player) || system.currentTick - (last.get(player.id) ?? -10) < 4 || cooling(player, stack) > 0) return;
  const result = run(stack.typeId, "on", definition.on, context(player, stack), { block, face });
  if (result === false) return void instead();
  last.set(player.id, system.currentTick);
  worked(player, stack, result);
}
// (`ours`: Das Spiel sagte nichts dazu. Dann zählt es nur für das, was an Blöcken etwas tut – alles andere meldet es als `itemUse`)
onTap(guard("Antippen am Block", ({ source, itemStack, block, blockFace, ours }) => void (ours && !definitionOf(itemStack)?.on || tapBlock(source, itemStack, block, blockFace))));

// ------------------------------------------------------------------------------------------- Halten und loslassen
/** Spieler -> { stack, since, definition } */
const holding = new Map();
/** Wann jeder zuletzt ausgeholt hat. */
const started = new Map();
export const holdingSince = player => holding.get(player.id)?.since;

function begin(player, stack) {
  const definition = definitionOf(stack);
  // Beim Ausholen startet das Spiel die Abklingzeit aus dem JSON selbst (zwei Ticks); eine von uns ließe das Ausholen gar nicht erst zu
  if (!definition?.hold || cooling(player, stack) > 3 || !alive(player) || spectator(player)) return false;
  started.set(player.id, system.currentTick);
  holding.set(player.id, { player, stack, since: system.currentTick, definition });
  if (definition.hold.start) run(stack.typeId, "start", definition.hold.start, context(player, stack));
  return true;
}
function finish(player) {
  const held = holding.get(player.id);
  if (!held) return;
  holding.delete(player.id);
  const { stack, since, definition } = held, ticks = system.currentTick - since;
  if (ticks < (definition.hold.ready ?? 0) || inHand(player)?.typeId !== stack.typeId) return void run(stack.typeId, "stop", definition.hold.stop ?? (() => {}), context(player, stack), ticks);
  const rest = run(stack.typeId, "release", definition.hold.release, context(player, inHand(player)), ticks);
  if (typeof rest !== "number") return;
  cool(player, stack, rest);
  if (definition.hold.waves) wave(player);
}
/** Nur angetippt: gleich wieder losgelassen. */
const brief = (player, stack) => player.isValid && !holding.has(player.id) && inHand(player)?.typeId === stack.typeId && begin(player, stack) && finish(player);
/** Nur der Druck kam an: War kein „Halten“ dabei, war es ein kurzes Antippen. */
const tap = (player, stack) => system.currentTick - (started.get(player.id) ?? -100) > 5 && brief(player, stack);

// (`deaf`: Der Klick galt dem Soldaten vor ihm, nicht dem Stab in seiner Hand)
world.afterEvents.itemStartUse.subscribe(guard("Halten", ({ source, itemStack }) => void (deaf(source) || begin(source, itemStack))));
world.afterEvents.itemReleaseUse.subscribe(guard("Loslassen", ({ source }) => finish(source)));
world.afterEvents.itemStopUse.subscribe(guard("Abgebrochen", ({ source: player }) => {
  later(1, () => {
    const held = holding.get(player.id);
    if (!held) return;
    holding.delete(player.id);
    if (held.definition.hold.stop) run(held.stack.typeId, "stop", held.definition.hold.stop, context(player, held.stack), system.currentTick - held.since);
  }, "Abgebrochen");
}));
const touch = player => player.inputInfo.lastInputModeUsed === InputMode.Touch;
every(1, () => {
  for (const [id, held] of holding) {
    const { player, stack, since, definition: { hold } } = held;
    if (!player.isValid || !alive(player) || inHand(player)?.typeId !== stack.typeId) {
      holding.delete(id);
      if (player.isValid && hold.stop) run(stack.typeId, "stop", hold.stop, context(player, stack), 0);
      continue;
    }
    const ticks = system.currentTick - since;
    if (hold.tick) run(stack.typeId, "tick", hold.tick, context(player, stack), ticks);
    // Manche Handys melden das Loslassen des Knopfs nicht: Dort schlägt es irgendwann von selbst zu
    if (ticks > (hold.most?.(stack) ?? (hold.ready ?? 0) + 60) && touch(player)) finish(player);
  }
}, "Halten");

// ------------------------------------------------------------------------------------------- Zuschlagen
/** Wann jeder zuletzt ausgeholt hat, und wann davor. */
const swings = new Map();
world.afterEvents.playerSwingStart.subscribe(guard("Ausholen", ({ player, swingSource }) => {
  // (wie in Java: Wer einen Block trifft – hohes Gras, die Wand hinter dem Gegner –, hat damit nicht ausgeholt; sonst träfe der nächste Hieb nur mit einem Viertel)
  if (swingSource === "Attack") swings.set(player.id, [system.currentTick, swings.get(player.id)?.[0]]);
}));

/** Wie weit er ausgeholt hat, 0 bis 1 (Java: getAttackStrengthScale). Nur schwere Waffen mit einer Fähigkeit brauchen das; allen anderen gibt ihr JSON eine Pause.
 *  `at`: Der Hieb fiel schon in diesem Tick und wird jetzt erst weitergereicht – dann ist der Schwung, der ihn führte, schon gemeldet und zählt nicht. */
export function strength(player, stack, at) {
  const interval = SLOW[short(stack?.typeId)];
  if (!interval) return 1;
  // (kommt der Schwung über die Leitung einen Tick vor seinem Hieb an, ist es dessen eigener: Er zählt nicht)
  const now = at ?? system.currentTick, [last = -100, before = -100] = swings.get(player.id) ?? [], since = now - (last >= now - (at === undefined ? 1 : 0) ? before : last);
  return Math.min(1, (since + 0.5) / interval);
}
/** Spieler -> übereilte Hiebe hintereinander. In Java zeigt ein Balken am Fadenkreuz, wie weit man ausgeholt hat; hier gibt es ihn nicht, und wer klickt, so schnell er kann, wundert sich,
 *  dass der Morgenstern kaum kratzt. Beim dritten Mal erfährt er es, je Waffe einmal in der Sitzung. */
const hurried = new Map(), HASTY = 0.7;
function hasty(player, stack, full) {
  const n = full < HASTY ? (hurried.get(player.id) ?? 0) + 1 : 0, name = short(stack.typeId);
  hurried.set(player.id, n);
  if (n >= 3 && free(player) && ready(player, `hasty_${name}`, 72000)) actionbar(player, "§e", t("kaw.ausruestung.hasty", t(`item.kingdomsatwar:${name}`), decimal(SLOW[name] / 20, 1)));
}

/** Der letzte Hieb jedes Spielers: Was vor dem Schaden galt (Sprungschlag, Wucht), braucht man danach noch. */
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
  const now = { falling: falling(player), full: strength(player, stack, passed(hit.target)?.at), tick: hit.now };
  struck.set(player.id, now);
  if (definition?.bonus) run(name, "bonus", definition.bonus, hit, context(player, stack, { target: hit.target, amount: hit.amount, falling: now.falling, extra, share }));
});
// Wer nicht ganz ausgeholt hat, trifft schwächer – auch mit dem, was Verzauberungen, Runen und Schmiedegüte dazugeben (craft/gear.js, Reihenfolge 15)
onDamage("Waffen: nicht ausgeholt", 16, hit => {
  const now = hit.melee && !hit.scripted ? struck.get(hit.attacker.id) : undefined;
  if (now?.tick !== hit.now) return;
  if (now.full < 1) hit.amount *= 0.2 + now.full * now.full * 0.8;
});
afterDamage("Waffen", hit => {
  if (!hit.melee || hit.scripted || !isPlayer(hit.attacker)) return;
  const stack = hit.weapon, definition = definitionOf(stack);
  const note = struck.get(hit.attacker.id), before = note && hit.now - note.tick <= 3 ? note : undefined;       // (ein weitergereichter Hieb kommt einen Tick später an)
  const blow = GEAR[short(stack?.typeId)]?.knockback;
  if (blow && hit.target.isValid) knock(hit.attacker, hit.target, blow);
  if (before && short(stack?.typeId) in SLOW) hasty(hit.attacker, stack, before.full);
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
  for (const map of [last, holding, started, swings, hurried]) map.delete(playerId);
});

export const isWeapon = stack => short(stack?.typeId) in WEAPONS;
export { creative };
