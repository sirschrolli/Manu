// Verwandlung, Blut, Sonne und Nacht. Am Tag ist ein Vampir geschwächt (Faust und Waffe −25 %, 10 % langsamer), und unter freiem Himmel brennt ihn
// die Sonne; nachts ist er stark (+25 %, 12 % schneller) und sieht im Dunkeln. Jedes getötete Wesen gibt Blut: Jeder Punkt hält zwei Minuten und
// stärkt mehr als der vorige.
import { world } from "@minecraft/server";
import { answer, emit } from "../../core/bus.js";
import { gameTime } from "../../core/clock.js";
import { alive, heal } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { level as effectLevel, clear as clearEffect } from "../../core/effects.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { onJoin, setStats } from "../../core/stats.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every, guard, later } from "../../core/time.js";
import { feat, titleFor } from "../frame.js";
import { veil } from "../veil.js";
import { bloodOf, BLOOD_TICKS, GARLIC, inSun, isVampire, MAX_BLOOD, mortal, of, phase, rank, TAG, vampireMode, vampires } from "./state.js";
import { gain, reweigh } from "./path.js";
import { bossOf } from "../../boss/core/define.js";
import { harshly } from "../../boss/core/mettle.js";
import { on } from "../../core/bus.js";

const DAY ={ damage: -0.25, speed: -0.1 }, NIGHT = { damage: 0.25, speed: 0.12 };
export const bloodDamage = p => 0.15 * p + 0.012 * p * p;
export const bloodSpeed = p => 0.004 * p + 0.0003 * p * p;

/** Um welchen Anteil die Tageszeit (mit dem Nachtjäger) Faust und Waffe schwächt oder stärkt. */
export function phaseDamage(player, now = phase(player)) {
  if (now === "none") return 0;
  return (now === "day" ? DAY.damage : NIGHT.damage) + 0.05 * rank(player, "night_hunter");
}

/** Setzt die Werte neu. */
export function update(player) {
  if (!isVampire(player)) return setStats(player, "vampir");
  const now = phase(player), points = bloodOf(player);
  setStats(player, "vampir", {
    speed: (now === "day" ? DAY.speed : now === "night" ? NIGHT.speed : 0) + bloodSpeed(points),
    attack: bloodDamage(points),
  });
}
// Tag und Nacht wirken nur auf Faust und Waffe, nicht auf die Heldenkraft: darum als Allererstes auf den rohen Treffer
onDamage("Vampir: Tageszeit", 1, hit => {
  if (hit.melee && isVampire(hit.attacker)) hit.amount *= 1 + phaseDamage(hit.attacker);
});
answer("phase_damage", ({ player }) => (isVampire(player) ? phaseDamage(player) : undefined));

/** Welchen Teil des Schadens ein Treffer als Leben stillt: 2 % je Blutpunkt, dazu der Blutpfad (auch ohne Blut). */
export const drainShare = player => 0.02 * bloodOf(player) + 0.03 * rank(player, "life_drain");
// Bei jedem Treffer, auch mit Pfeil und Zauber, mit der Heilkraft und ohne Obergrenze (Java: Vampirism.onDamage) – die von einem Herz gilt nur für Zubehör (core/stats.js)
afterDamage("Vampir: Lebensraub", ({ attacker, target, amount }) => {
  if (!isVampire(attacker) || amount <= 0 || target.id === attacker.id || !alive(attacker)) return;
  const share = drainShare(attacker);
  if (share > 0) heal(attacker, amount * share);
});

// ------------------------------------------------------------------------------------------- Verwandlung
/** Macht ihn zum Vampir, für immer. `fresh`: Er ist gerade gestorben und sieht den Titel erst beim Aufwachen. */
export function turn(player, fresh = false) {
  Object.assign(of(player), { vampire: true, fresh, blood: [] });
  vampires.touch(player);
  player.addTag(TAG);
  if (!fresh) awaken(player);
}
/** Nur für Befehle: wieder ein Mensch. */
export function cure(player) {
  Object.assign(of(player), { vampire: false, fresh: false, blood: [] });
  vampires.touch(player);
  player.removeTag(TAG);
  veil(player, "vampire");
  update(player);
}
function awaken(player) {
  of(player).fresh = false;
  vampires.touch(player);
  titleFor(player, ["§4", t("vampire.kingdomsatwar.turned")], ["§7", t("vampire.kingdomsatwar.turned.sub")], { fadeIn: 10, stay: 70, fadeOut: 30 });
  const { dimension, location: at } = player;
  sound(dimension, "WITHER_SPAWN", at, { volume: 0.5, pitch: 1.6 });
  sound(dimension, "BAT_TAKEOFF", at, { volume: 1.2, pitch: 0.7 });
  particle(dimension, "dust", { ...at, y: at.y + 1 }, { count: 50, spread: { x: 0.6, y: 0.9, z: 0.6 }, color: 0x7a0c1c, size: 1.4 });
  particle(dimension, "squid_ink", { ...at, y: at.y + 1.1 }, { count: 24, spread: { x: 0.5, y: 0.6, z: 0.5 }, speed: 0.02 });
  tell(player, "§4", t("kaw.events.vampire.bat_hint"));
  feat(player, "hero/vampire");
  emit("vampire_turned", { player });
  update(player);
}

// ------------------------------------------------------------------------------------------- Blut
/** Gibt ihm Blutpunkte; die ältesten fallen weg, wenn es zu viele sind. */
export function feed(player, points) {
  if (!isVampire(player) || points <= 0) return;
  const now = gameTime(), own = of(player), until = now + BLOOD_TICKS + 600 * rank(player, "bloodthirst");
  own.blood = [...own.blood.filter(end => end > now), ...Array(points).fill(until)].sort((a, b) => a - b).slice(-MAX_BLOOD);
  vampires.touch(player);
  gain(player, points);
  update(player);
  if (own.blood.length >= MAX_BLOOD) feat(player, "hero/bloodlust");
}
/** Zieht Blutpunkte ab, die frischesten zuerst; falsch (und nichts abgezogen), wenn er so viele nicht hat. */
export function spend(player, points) {
  const now = gameTime(), own = of(player), blood = own.blood.filter(end => end > now);
  if (!own.vampire || blood.length < points) return false;
  own.blood = blood.slice(0, blood.length - points);
  vampires.touch(player);
  update(player);
  return true;
}
/** So viele Blutpunkte bringt dieses Opfer: fünf, wer in Java als Boss gilt (Hardness.isBoss: Drachen, Erzmagier, Könige und Herrscher, Wither, Enderdrache, Mini-Bosse). */
export function bloodFor(victim) {
  const family = victim.getComponent("minecraft:type_family"), is = name => !!family?.hasTypeFamily(name);
  if (harshly(victim)) return 5;
  if (victim.typeId === "minecraft:player" || is("villager") || is("kaw_villager") || is("kaw_people") || is("kaw_soldier") || is("wandering_trader")) return 2;
  return 1;
}
/** Ein Vampir hat getötet: Blut für ihn und ein Herz. */
function drink(killer, victim) {
  if (!killer?.isValid || killer.id === victim.id || !isVampire(killer) || victim.getComponent("minecraft:type_family")?.hasTypeFamily("inanimate")) return;
  const at = victim.location;
  feed(killer, bloodFor(victim));
  heal(killer, 2);
  particle(victim.dimension, "dust", { ...at, y: at.y + 0.9 }, { count: 14, spread: { x: 0.3, y: 0.4, z: 0.3 }, color: 0x8a0a1a, size: 1 });
}
// Ein Boss stirbt nicht wie andere: Sein Gerüst nimmt ihn nach dem letzten Auftritt fort und sagt nur an, wer ihn fällte
on("boss_defeated", ({ boss, killer }) => void (bossOf(boss) && drink(killer, boss)));

world.afterEvents.entityDie.subscribe(guard("Vampir: Tod", ({ deadEntity: victim, damageSource }) => {
  if (!victim.isValid) return;
  const killer = damageSource.damagingEntity?.isValid ? damageSource.damagingEntity : undefined;
  drink(killer, victim);
  if (victim.typeId !== "minecraft:player") return;
  // wen ein Vampir tötet, der wird selbst einer (nur im Vampir-Modus)
  if (killer && vampireMode() && !isVampire(victim) && (killer.typeId === "kingdomsatwar:vampire" || isVampire(killer))) turn(victim, true);
  if (burned.get(victim.id) > gameTime() - 30) for (const player of everyone()) tell(player, "§7", t("death.attack.kingdomsatwar.sunlight", victim.name));
}));
onJoin(player => {
  if (!isVampire(player)) return void player.removeTag(TAG);
  player.addTag(TAG);
  reweigh(player);
  update(player);
  if (of(player).fresh) later(20, () => player.isValid && awaken(player), "Verwandlung");
});
world.afterEvents.playerDimensionChange.subscribe(guard("Vampir", ({ player }) => update(player)));

// ------------------------------------------------------------------------------------------- Jede Sekunde
/** Wann ihn die Sonne zuletzt brannte (Spielzeit). */
const burned = new Map();
every(20, () => {
  for (const player of everyone()) {
    if (effectLevel(player, "garlic_breath")) {
      if (player.addTag(GARLIC)) emit("garlic", { player });
    } else if (player.hasTag(GARLIC)) player.removeTag(GARLIC);
    if (isVampire(player)) second(player);
  }
}, "Vampire");

export function second(player) {
  const own = of(player), now = gameTime();
  if (own.blood.length && own.blood[0] <= now) {
    own.blood = own.blood.filter(end => end > now);
    vampires.touch(player);
  }
  update(player);
  if (!alive(player)) return;
  if (phase(player) === "night" && (player.getEffect("night_vision")?.duration ?? 0) < 220) player.addEffect("night_vision", 260, { showParticles: false });
  const burning = mortal(player) && !player.isSleeping && !own.resting && inSun(player);
  veil(player, "vampire", burning ? "brennen" : undefined, 30);
  if (!burning) return;
  burned.set(player.id, now);
  player.applyDamage(1 - 0.25 * rank(player, "sunskin"), { cause: "magic" });
  const at = player.location;
  particle(player.dimension, "smoke", { ...at, y: at.y + 1.4 }, { count: 6, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.01 });
  if (Math.random() < 0.34) sound(player.dimension, "FIRE_EXTINGUISH", at, { volume: 0.35, pitch: 1.6 });
}

// ------------------------------------------------------------------------------------------- Knoblauch und Blutphiole
const GARLIC_FOOD = new Set(["kingdomsatwar:garlic", "kingdomsatwar:garlic_bread", "kingdomsatwar:pickled_garlic"]);
/** Knoblauch: Einem Vampir wird davon speiübel, und Knoblauchatem hilft ihm nicht. */
export function garlicSick(player) {
  clearEffect(player, "garlic_breath");
  player.addEffect("nausea", 240);
  player.addEffect("weakness", 600);
  player.addEffect("hunger", 400, { amplifier: 1 });
  actionbar(player, "§2", t("message.kingdomsatwar.vampire.garlic"));
}
/** Eine Blutphiole: drei Blutpunkte und zwei Herzen für den Vampir, Übelkeit und Hunger für jeden anderen. */
export function drinkVial(player) {
  if (isVampire(player)) {
    feed(player, 3);
    heal(player, 4);
    sound(player.dimension, "WITCH_DRINK", player.location, { volume: 0.8, pitch: 0.6 });
  } else {
    player.addEffect("nausea", 200);
    player.addEffect("hunger", 300, { amplifier: 1 });
  }
}
world.afterEvents.itemCompleteUse.subscribe(guard("Vampir: Essen", ({ itemStack, source }) => {
  if (itemStack?.typeId === "kingdomsatwar:blood_vial") drinkVial(source);
  else if (GARLIC_FOOD.has(itemStack?.typeId) && isVampire(source)) later(1, () => source.isValid && garlicSick(source), "Knoblauch");
}));
