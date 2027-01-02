// Eigene Wirkungen (Steinhaut, Blutung, Versteinerung …). Bedrock kennt nur seine festen Zustände; hier laufen die der Mod: mit Dauer und Stufe,
// über das Ausloggen hinaus gemerkt, mit den nächstverwandten Zuständen von Minecraft als sichtbarem Zeichen.
//
//   apply(wesen, "strength", 1200, 0)        irgendeine Wirkung, von Minecraft oder eigene (Dauer in Ticks, Stufe ab 0 wie in Java)
//   give(wesen, "bleeding", 90)              eine eigene Wirkung; Kennung mit oder ohne „kingdomsatwar:“
//   level(wesen, "stone_skin")               Stufe (1, 2 …), 0: hat sie nicht
//   left(wesen, "well_rested")               wie viele Ticks sie noch hält
//   clear(wesen, "petrified") / clear(wesen) eine oder alle
//   define("meine", { … })                   ein Thema meldet eine weitere an (Felder siehe unten)
import { InputPermissionCategory, system, world } from "@minecraft/server";
import { reinforce } from "./armor.js";
import { alive } from "./combat.js";
import { afterDamage, onDamage } from "./damage.js";
import { epitaph } from "./epitaph.js";
import { particle } from "./fx.js";
import { setStats, stat } from "./stats.js";
import { read, write } from "./store.js";
import { actionbar, t } from "./text.js";
import { every, guard, report } from "./time.js";

/** Kennung einer Wirkung aus dem Namen, den `beforeEvents.effectAdd` nennt. Das ist nämlich der angezeigte, samt Stufe: „Fatal Poison“, „Instant Health II“ (gemessen auf 1.26.71). */
export const effectId = shown => shown.replace("minecraft:", "").replace(/ [IVXLC]+$/, "").toLowerCase().replaceAll(" ", "_");

/** Name -> { harmful, milk (false: Milch hilft nicht), vanilla: [[Zustand, Stufe => Stufe]], every, tick(wesen, stufe), start, end,
 *  stats: { Wert: je Stufe } – was sie einem Spieler dazu gibt oder nimmt (core/stats.js) } */
const kinds = new Map();
/** Kennung des Wesens -> { entity, effects: Map(Name -> { until, amplifier, next }) } */
const holders = new Map();
const KEY = "kaw:effects";
/** Farben der Teilchen (rot, grün, blau von 0 bis 1), wie in Java. */
export const COLORS = {
  second_life: [1.0, 0.82, 0.29], flight_ban: [0.56, 0.63, 0.78], garlic_breath: [0.91, 0.88, 0.75], deep_breath: [0.25, 0.72, 0.84],
  stone_skin: [0.56, 0.54, 0.5], chaos_frenzy: [0.76, 0.21, 0.56], star_stride: [0.84, 0.8, 1.0], fae_fortune: [0.95, 0.63, 0.91],
  ember_skin: [0.89, 0.35, 0.12], purification: [1.0, 0.71, 0.81], well_rested: [0.95, 0.77, 0.42], petrifying: [0.64, 0.64, 0.59],
  petrified: [0.55, 0.55, 0.5], bleeding: [0.6, 0.08, 0.08], dented_armor: [0.55, 0.48, 0.38], dolphins_grace: [0.53, 0.64, 0.75],
};
const FOREVER = 1e9;

const plain = name => (name.startsWith("kingdomsatwar:") ? name.slice(14) : name);
const isPlayer = entity => entity.typeId === "minecraft:player";

export function define(name, definition = {}) {
  kinds.set(name, definition);
}

/** Zustände, die in Bedrock anders heißen oder fehlen. */
const JAVA = { hero_of_the_village: "village_hero" };
/** Was Läuterung und Verbandszeug vertreiben. */
export const HARMFUL = ["poison", "fatal_poison", "wither", "weakness", "slowness", "mining_fatigue", "nausea", "blindness", "darkness", "hunger", "infested", "oozing", "weaving", "wind_charged"];

function name(kind, amplifier, ticks) {
  const seconds = Math.ceil(ticks / 20);
  const time = ticks >= FOREVER ? "" : ` §7(${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")})`;
  return [kinds.get(kind)?.harmful ? "§c" : "§a", t(`effect.kingdomsatwar.${kind}`), amplifier > 0 ? ` ${["", "II", "III", "IV", "V"][amplifier] ?? amplifier + 1}` : "", time];
}

const shields = [];
/** Ein Thema (Talente) kann eine schädliche eigene Wirkung abwehren: `ward((wesen, name) => true)`. */
export const ward = fn => void shields.push(fn);

/** Kommt die Wirkung, die gerade gegeben wird, von einem Boss? Manche Schutzstücke helfen gegen alles, nur dagegen nicht. */
let mighty = 0;
export const fromBoss = () => mighty > 0;
/** `asBoss(() => apply(…))`: Was darin gegeben wird, kommt von einem Boss. */
export function asBoss(fn) {
  mighty++;
  try {
    return fn();
  } finally {
    mighty--;
  }
}

// ------------------------------------------------------------------------------------------- Zustände abhalten
/** Vorher nennt das Spiel einen Zustand nur beim angezeigten Namen, samt Stufe: „Fatal Poison“, „Poison II“ (gemessen auf 1.26.71). Daraus wird hier die Kennung. */
export const wording = { id: shown => shown.replace("minecraft:", "").replace(/ [IVXLC]+$/, "").toLowerCase().replaceAll(" ", "_") };
const refusals = [], seen = new Map();
let seenAt = -1;
/**
 * `refuse(["poison"], (wesen, id, vomBoss) => …)`: Gibt es wahr zurück, bekommt es diesen Zustand nicht. Auf einem Gerät mit anderer Sprache kann der angezeigte Name ein anderer
 * sein; was wir daran nicht erkennen, nimmt der nächste Augenblick wieder fort.
 */
export const refuse = (ids, fn) => void refusals.push({ ids: new Set(ids), fn });
const refused = (entity, id, boss) => refusals.some(({ ids, fn }) => ids.has(id) && fn(entity, id, boss));
world.beforeEvents.effectAdd.subscribe(guard("Zustände abhalten", event => {
  const now = system.currentTick, { entity } = event, id = wording.id(event.effectType), boss = fromBoss();
  if (now !== seenAt) seen.clear(), (seenAt = now);
  seen.set(`${entity.id}|${id}`, boss);
  if (boss) seen.set(entity.id, true);
  if (refused(entity, id, boss)) event.cancel = true;
}));
world.afterEvents.effectAdd.subscribe(guard("Zustände abhalten", ({ entity, effect }) => {
  if (!effect?.isValid || !entity.isValid) return;                 // (schon wieder vorbei)
  const id = effect.typeId.replace("minecraft:", "");
  if (!seen.has(`${entity.id}|${id}`) && refused(entity, id, seen.get(entity.id) ?? false)) entity.removeEffect(id);
}));

/** Leidet dieses Wesen gerade unter irgendetwas Schädlichem (von Minecraft oder eigenem)? */
export function afflicted(entity) {
  for (const kind of holders.get(entity.id)?.effects.keys() ?? []) if (kinds.get(kind)?.harmful) return true;
  return entity.getEffects().some(effect => HARMFUL.includes(effect.typeId.replace("minecraft:", "")));
}

/** Gibt eine eigene Wirkung. Eine stärkere, die länger hält, bleibt. `quiet`: ohne Zeile über der Schnellleiste. */
export function give(entity, id, ticks, amplifier = 0, { quiet = false } = {}) {
  const kind = plain(id);
  const definition = kinds.get(kind);
  if (!definition || !alive(entity)) return false;
  if (definition.harmful && shields.some(fn => fn(entity, kind))) return false;
  let holder = holders.get(entity.id);
  if (!holder) holders.set(entity.id, (holder = { entity, effects: new Map() }));
  holder.entity = entity;
  const now = system.currentTick;
  const old = holder.effects.get(kind);
  const until = ticks < 0 ? now + FOREVER : now + ticks;
  if (old && old.amplifier >= amplifier && old.until >= until) return false;
  holder.effects.set(kind, { until, amplifier, next: now + (definition.every ?? 20) });
  for (const [vanilla, stage, suits] of definition.vanilla ?? []) {
    if (!suits || suits(entity)) entity.addEffect(vanilla, Math.min(until - now, 1e7), { amplifier: stage ? stage(amplifier) : amplifier, showParticles: false });
  }
  if (definition.stats && isPlayer(entity)) setStats(entity, `wirkung_${kind}`, Object.fromEntries(Object.entries(definition.stats).map(([name, each]) => [name, each * (amplifier + 1)])));
  if (!old) run("start", kind, entity, amplifier);
  if (isPlayer(entity) && !quiet) actionbar(entity, ...name(kind, amplifier, until - now));
  return true;
}

/** Jede Wirkung, wie Java sie nennt – von Minecraft oder eine eigene. */
export function apply(entity, id, ticks, amplifier = 0, options) {
  const kind = plain(id.replace("minecraft:", ""));
  if (kinds.has(kind)) return give(entity, kind, ticks, amplifier, options);
  if (!alive(entity)) return false;
  try {
    return !!entity.addEffect(JAVA[kind] ?? kind, Math.max(1, ticks), { amplifier });
  } catch (error) {
    report(`Wirkung ${id}`, error);
    return false;
  }
}

export const level = (entity, id) => {
  const found = holders.get(entity?.id)?.effects.get(plain(id));
  return found && found.until > system.currentTick ? found.amplifier + 1 : 0;
};

export const left = (entity, id) => Math.max(0, (holders.get(entity?.id)?.effects.get(plain(id))?.until ?? 0) - system.currentTick);
/** Alle eigenen Wirkungen eines Wesens und wie viele Ticks sie noch halten: [["bleeding", 90], …] (für die Zeichen am Bildschirm, hero/hud.js). */
export const lasting = entity => [...(holders.get(entity?.id)?.effects ?? [])].map(([kind, { until }]) => [kind, until - system.currentTick]);

function run(step, kind, entity, amplifier) {
  try {
    kinds.get(kind)?.[step]?.(entity, amplifier + 1);
  } catch (error) {
    report(`Wirkung ${kind}.${step}`, error);
  }
}

function end(holder, kind) {
  const found = holder.effects.get(kind);
  if (!found) return false;
  holder.effects.delete(kind);
  if (holder.entity.isValid) {
    for (const [vanilla] of kinds.get(kind)?.vanilla ?? []) holder.entity.removeEffect(vanilla);
    if (kinds.get(kind)?.stats && isPlayer(holder.entity)) setStats(holder.entity, `wirkung_${kind}`);
    run("end", kind, holder.entity, found.amplifier);
  }
  if (!holder.effects.size) {
    holders.delete(holder.entity.id);
    if (holder.entity.isValid && isPlayer(holder.entity)) write(holder.entity, KEY, undefined);
  }
  return true;
}

/** Nimmt eine eigene Wirkung – ohne Namen alle, auf die `filter(Beschreibung, Name)` passt. */
export function clear(entity, id, filter) {
  const holder = holders.get(entity?.id);
  if (!holder) return false;
  if (id) return end(holder, plain(id));
  for (const kind of [...holder.effects.keys()]) if (!filter || filter(kinds.get(kind) ?? {}, kind)) end(holder, kind);
  return true;
}

/** Vertreibt einen schädlichen Zustand (von Minecraft oder einen eigenen); wahr, wenn es einen gab. */
export function cleanse(entity) {
  const own = [...(holders.get(entity.id)?.effects.keys() ?? [])].find(kind => kinds.get(kind)?.harmful && kinds.get(kind)?.milk !== false);
  if (own) return clear(entity, own);
  const found = entity.getEffects().find(effect => HARMFUL.includes(effect.typeId.replace("minecraft:", "")));
  return !!found && entity.removeEffect(found.typeId);
}

// ------------------------------------------------------------------------------------------- Lauf der Zeit
function save(holder) {
  if (!holder.entity.isValid || !isPlayer(holder.entity)) return;
  const now = system.currentTick;
  write(holder.entity, KEY, Object.fromEntries([...holder.effects].map(([kind, { until, amplifier }]) => [kind, [until - now, amplifier]])));
}

let turn = 0;
every(10, () => {
  const now = system.currentTick;
  turn++;
  for (const [id, holder] of holders) {
    const { entity, effects } = holder;
    if (!entity.isValid) {
      holders.delete(id);
      continue;
    }
    for (const [kind, state] of [...effects]) {
      if (now >= state.until) {
        end(holder, kind);
        continue;
      }
      const definition = kinds.get(kind);
      if (definition?.tick && now >= state.next) {
        state.next = now + (definition.every ?? 20);
        run("tick", kind, entity, state.amplifier);
      }
      if (!entity.isValid) break;
      if (turn % 3 === 0 && COLORS[kind]) {
        const [red, green, blue] = COLORS[kind], { x, y, z } = entity.location;
        particle(entity.dimension, "kingdomsatwar:effect", { x: x + Math.random() - 0.5, y: y + 0.4 + Math.random() * 1.2, z: z + Math.random() - 0.5 }, { "variable.color": { red, green, blue } });
      }
    }
    if (turn % 20 === 0 && effects.size) save(holder);
  }
}, "Wirkungen");

world.beforeEvents.playerLeave.subscribe(guard("Wirkungen sichern", event => {
  const holder = holders.get(event.player.id);
  if (holder) save(holder);
}));
world.afterEvents.playerLeave.subscribe(event => holders.delete(event.playerId));
world.afterEvents.playerSpawn.subscribe(guard("Wirkungen laden", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  // (War sie beim Gehen eben vorbei, aber noch nicht aufgeräumt, stehen da Ticks unter null, und die hießen „für immer“: So endet sie gleich, mit allem, was dazugehört – auch bei dem, der
  //  seit der 1.0.10 so dasteht, denn für immer schadet mit Absicht nichts)
  for (const [kind, [ticks, amplifier]] of Object.entries(read(player, KEY, {}))) give(player, kind, kinds.get(kind)?.harmful && ticks > FOREVER / 2 ? 1 : Math.max(1, ticks), amplifier, { quiet: true });
}));
world.afterEvents.entityDie.subscribe(guard("Wirkungen beim Tod", ({ deadEntity }) => {
  const holder = holders.get(deadEntity.id);
  if (holder) for (const kind of [...holder.effects.keys()]) end(holder, kind);
}));
world.afterEvents.itemCompleteUse.subscribe(guard("Milch", ({ source, itemStack }) => {
  if (itemStack?.typeId === "minecraft:milk_bucket") clear(source, undefined, definition => definition.milk !== false);
}));

// ------------------------------------------------------------------------------------------- Glück
const sources = [];
/** Ein Thema (Talente, Zubehör) meldet an, wie viel Glück ein Spieler durch es hat. */
export const addLuck = fn => sources.push(fn);
/** Das Glück eines Spielers wie das Attribut in Java: Wirkung Glück 1 je Stufe, Feenglück anderthalb, dazu `luck` aus core/stats.js und die Themen. */
export const luck = player => level(player, "luck") + 1.5 * level(player, "fae_fortune") + stat(player, "luck") + sources.reduce((sum, fn) => sum + (fn(player) || 0), 0);

// ------------------------------------------------------------------------------------------- Angriff
export const steps = (entity, id) => (entity.getEffect(id)?.amplifier ?? -1) + 1;
/** Was ein Spieler zum Schaden seiner Waffe dazugibt, wie das Attribut in Java: `attack` aus core/stats.js, Stärke 3 je Stufe, Schwäche −4.
 *  Für Hiebe, die ein Script austeilt (Nebentreffer, Fähigkeiten) – beim echten Hieb rechnet das Spiel die Tränke selbst dazu. */
export const might = player => stat(player, "attack") + 3 * steps(player, "strength") - 4 * steps(player, "weakness");

// ------------------------------------------------------------------------------------------- Die Wirkungen der Mod
const BLOODLESS = new Set(["skeleton", "stray", "bogged", "parched", "wither_skeleton", "wither", "iron_golem", "snow_golem", "copper_golem", "blaze", "slime", "magma_cube", "sulfur_cube", "vex", "ghast",
  "happy_ghast", "breeze", "creaking", "phantom", "skeleton_horse", "zombie_horse", "armor_stand", "shulker", "allay"].map(id => `minecraft:${id}`)
  .concat(["slag_golem", "coral_golem", "brass_sentinel"].map(id => `kingdomsatwar:${id}`)));

/** Blutet dieses Wesen? Untote und Wesen ohne Blut nicht. */
export const bleeds = entity => !BLOODLESS.has(entity.typeId) && !["undead", "kaw_bloodless", "construct"].some(family => entity.getComponent("minecraft:type_family")?.hasTypeFamily(family));

define("second_life");
define("garlic_breath");
define("well_rested", { milk: false });
define("luck");
define("fae_fortune");
define("glowing", {
  every: 10,
  tick: entity => particle(entity.dimension, "kingdomsatwar:effect", { ...entity.location, y: entity.location.y + 2.1 }, { "variable.color": { red: 0.9, green: 0.95, blue: 1 } }),
});
define("flight_ban", { harmful: true, milk: false });
// Gunst des Delfins: Den Zustand gibt es in Bedrock nicht – hier schwimmt er damit genauso schnell wie mit den Schuppen des Wasserdrachen
define("dolphins_grace", { start: entity => isPlayer(entity) && setStats(entity, "delfin", { swim: 1 }), end: entity => isPlayer(entity) && setStats(entity, "delfin") });
// Diese drei sind in Java Attribute: Spieler bekommen genau deren Werte (core/attributes.js). Andere Wesen haben hier keine – ihnen gibt es, was dem am nächsten kommt.
const beast = entity => !isPlayer(entity);
// (dreifacher Atem, unter Wasser abbauen wie an Land; im Wasser ein Drittel wie Wasserläufer und alles noch ein Viertel schneller: zusammen gut die Hälfte)
define("deep_breath", { vanilla: [["water_breathing", () => 0, beast]], stats: { oxygen: 2, submerged: 0.8, swim: 0.54 } });
define("stone_skin", { vanilla: [["resistance", undefined, beast]], stats: { armor: 4, toughness: 2, knockback: 0.25, speed: -0.08 } });
// (Angriffstempo ist hier überall Schaden, siehe hero/powers.js; Eile lässt den Arm sichtbar schneller schwingen)
define("chaos_frenzy", {
  vanilla: [["haste"]], stats: { melee: 0.25 },
  tick(entity, stage) {
    const tired = entity.getComponent("minecraft:player.exhaustion");
    if (tired) tired.setCurrentValue(Math.min(tired.effectiveMax, tired.currentValue + 0.6 * stage));
  },
});
define("star_stride", { vanilla: [["speed", () => 0, beast]], stats: { speed: 0.12, step: 0.5, safe_fall: 3 } });
define("ember_skin", { vanilla: [["fire_resistance", () => 0]], start: entity => entity.extinguishFire(false) });
define("purification", { tick: (entity, stage) => (stage > 1 || system.currentTick % 40 < 20) && cleanse(entity) });
define("bleeding", {
  harmful: true,
  tick(entity, stage) {
    entity.applyDamage(stage, { cause: "magic" });
    epitaph(entity, "bleeding");
    for (let i = 0; i < 5; i++) {
      particle(entity.dimension, "kingdomsatwar:effect", { x: entity.location.x + Math.random() * 0.6 - 0.3, y: entity.location.y + 0.7 + Math.random() * 0.4, z: entity.location.z + Math.random() * 0.6 - 0.3 },
        { "variable.color": { red: 0.5, green: 0.02, blue: 0.02 } });
    }
  },
});
define("dented_armor", { harmful: true });
define("petrifying", { harmful: true, milk: false, vanilla: [["slowness"]], stats: { melee: -0.12 } });
const MOVES = [InputPermissionCategory.Movement, InputPermissionCategory.Jump, InputPermissionCategory.Mount];
const allow = (player, free) => isPlayer(player) && MOVES.forEach(move => player.inputPermissions.setPermissionCategory(move, free));
define("petrified", { harmful: true, milk: false, vanilla: [["slowness", () => 9], ["mining_fatigue", () => 4]], start: entity => allow(entity, false), end: entity => allow(entity, true) });
// Schließt sich die Welt, meldet das Spiel nicht mehr, dass jemand geht (gemessen: tests/lang/weltende.js): Dann wird hier gesichert, sonst wäre der eben getrunkene Trank danach fort.
system.beforeEvents.shutdown.subscribe(guard("Wirkungen sichern", () => holders.forEach(holder => save(holder))));
// Stand nichts im Spielstand, die gesperrten Tasten merkt sich das Spiel selbst: Wer versteinert war, käme nie mehr vom Fleck. Wer es beim Betreten nicht (mehr) ist, darf also gehen.
world.afterEvents.playerSpawn.subscribe(guard("Versteinerung lösen", ({ player, initialSpawn }) => initialSpawn && !level(player, "petrified") && allow(player, true)));

onDamage("Wirkungen: Angreifer", 20, hit => {
  if (!hit.attacker) return;
  if (level(hit.attacker, "petrified")) hit.cancel = true;
  else if (hit.melee) reinforce(hit, 1.5 * level(hit.attacker, "chaos_frenzy"));
});

onDamage("Wirkungen: Ziel", 120, hit => {
  if (!holders.has(hit.target.id)) return;
  if (hit.cause === "fall") {
    if (beast(hit.target)) hit.amount -= 3 * level(hit.target, "star_stride");       // (bei Spielern: `safe_fall`)
    if (level(hit.target, "flight_ban")) hit.amount *= 0.4;
    if (hit.amount <= 0) hit.cancel = true;
  }
  if (level(hit.target, "petrified")) hit.amount *= 0.75;
  const dents = level(hit.target, "dented_armor");
  if (dents) hit.dents = dents;                                             // je Stufe vier Punkte Rüstung und einer Härte weniger (`dented` in core/armor.js: wer die Rüstung rechnet)
});
afterDamage("Gluthaut", hit => {
  const stage = level(hit.target, "ember_skin");
  if (stage && hit.melee && hit.attacker.id !== hit.target.id) hit.attacker.setOnFire(1 + 2 * stage, true);
});
