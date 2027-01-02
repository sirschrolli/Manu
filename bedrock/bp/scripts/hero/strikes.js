// Wie hart ein Treffer ist, und was er bewirkt (HeroSkills der Java-Mod). Reihenfolge wie dort: Vollstrecker, Drachentöter, Berserker, Arkane
// Klinge (nur Hiebe) – dann Lage, Flammenklinge und Blutspur zusammen (Hiebe, Pfeile, Zauber) – Kleinode – zuletzt der Wuchtschlag. Die festen
// Werte (Stärke, Legende, Zauberkraft …) sind da schon eingerechnet (powers.js über core/stats.js).
import { reinforce } from "../core/armor.js";
import { on } from "../core/bus.js";
import { alive, heal, health } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { clear, level as effectLevel, refuse, ward } from "../core/effects.js";
import { addMana, mana, manaShare, maxMana, setMana } from "../core/mana.js";
import { soon } from "../core/time.js";
import { CROWN, LEVEL, PER } from "../data/hero.js";
import { gameTime } from "../core/clock.js";
import { scene } from "../core/screen.js";
import { t, tell, title, join } from "../core/text.js";
import { crownsHit, crownsHurt, dropAgain, monsterFell, roll } from "./crowns.js";
import { fighting, is, isMighty, isPlayer, owner } from "./foes.js";
import { execute, inseparable, jewelFactor, jewelsDefend, jewelsHit, jewelsKill, softLanding, unshaken } from "./jewels.js";
import { body, burst, cloud, dust, ripple, sound, sparks } from "./light.js";
import { reveal } from "./marks.js";
import { situationsOf } from "./powers.js";
import { situational } from "./situations.js";
import { has, hero, levelOf, rank, save } from "./state.js";
import { lasts, rest } from "./rest.js";
import { ItemStack } from "@minecraft/server";

const SPELL = "magic";
/** Dagegen hilft nichts: die Leere, ein Befehl. */
const FATAL = new Set(["void", "override", "selfDestruct", "none"]);

// ------------------------------------------------------------------------------------------------ Angriff
/** Rudelstärke und Rudelführer: um welchen Anteil die Eigenen härter treffen; Treue Gefährten: um welchen sie weniger nehmen. */
export const packDamage = player => PER.PACK_DAMAGE_BONUS * rank(player, "pack_damage") + (has(player, "pack_leader") ? CROWN.PACK_DAMAGE : 0);
export const packArmor = player => Math.min(0.6, PER.PACK_ARMOR_SHARE * rank(player, "pack_armor") + (has(player, "pack_leader") ? CROWN.PACK_ARMOR : 0));

onDamage("Held: Angriff", 40, hit => {
  const { attacker: player, target, melee } = hit;
  if (!player || target.id === player.id) return;
  if (!isPlayer(player)) {
    const master = owner(player);
    if (master && target.id !== master.id) hit.amount *= 1 + packDamage(master);
    return;
  }
  const h = health(target);
  if (melee && h) {
    if (hit.health < h.effectiveMax * PER.EXECUTION_THRESHOLD) hit.amount *= 1 + PER.EXECUTION_BONUS * rank(player, "executioner");
    if (isMighty(target)) hit.amount *= 1 + PER.DRAGONSLAYER_BONUS * rank(player, "dragonslayer");
    const own = health(player);
    if (own.currentValue < own.effectiveMax * PER.BERSERKER_THRESHOLD) hit.amount *= 1 + PER.BERSERKER_BONUS * rank(player, "berserker");
    if (has(player, "arcane_blade")) reinforce(hit, maxMana(player) * CROWN.ARCANE_SHARE);
  }
  let bonus = situational(situationsOf(player), hit);
  if (has(player, "flame_blade") && target.getComponent("minecraft:onfire")) bonus += CROWN.FLAME_BONUS;
  if (has(player, "blood_trail") && effectLevel(target, "bleeding")) bonus += CROWN.BLOOD_BONUS;
  hit.amount *= 1 + bonus;
  if (hit.quiet) return;
  hit.amount *= jewelFactor(player, hit);
  // zuletzt der Wuchtschlag: mitunter trifft ein Hieb anderthalbfach
  const chance = melee ? PER.CRIT_CHANCE * rank(player, "critical") : 0;
  if (chance <= 0 || !roll(player, chance)) return;
  hit.amount *= PER.CRIT_FACTOR;
  soon(() => {
    const at = body(target);
    cloud(player.dimension, "enchanted_hit", at, 14, 0.35, 0.25);
    cloud(player.dimension, "crit", at, 10, 0.3, 0.4);
    sound(player.dimension, "entity.player.attack.crit", at, { volume: 1, pitch: 0.75 });
    sound(player.dimension, "item.mace.smash_ground", at, { volume: 0.35, pitch: 1.4 });
  }, "Wuchtschlag");
});
onDamage("Held: Hinrichtung", 211, hit => {
  if (isPlayer(hit.attacker) && !hit.quiet && hit.target.id !== hit.attacker.id) execute(hit.attacker, hit);
});

// ------------------------------------------------------------------------------------------------ Abwehr
onDamage("Held: Ausweichen", 8, hit => {
  if (isPlayer(hit.target) && !hit.quiet && jewelsDefend(hit.target, hit)) hit.cancel = true;
});
onDamage("Held: Abwehr", 118, hit => {
  const { target, attacker, cause } = hit;
  if (!isPlayer(target)) {
    const master = owner(target);
    if (master && attacker?.id !== master.id) hit.amount *= 1 - packArmor(master);
    if (cause === "fall" && softLanding(target)) hit.cancel = true;
    return;
  }
  let less = 0;
  // Runenwacht: solange das Mana mindestens halb voll ist
  if (maxMana(target) > 0 && manaShare(target) >= 0.5) less += PER.RUNE_GUARD_SHARE * rank(target, "rune_guard");
  if (cause === SPELL) less += PER.SPELL_WARD_SHARE * rank(target, "spell_ward");
  if (cause === "lightning") less += PER.LIGHTNING_ROD_WARD * rank(target, "lightning_rod");
  hit.amount *= Math.max(0, 1 - less);
  if (cause === "fall" && (lasts(target, "skyfall") || lasts(target, "landed"))) hit.cancel = true;            // auch wenn der Fall erst nach der Landung zählt
});
// Manaschild: Einen Teil jedes Treffers zahlt das Mana – vier je Lebenspunkt, solange es reicht
onDamage("Held: Manaschild", 130, hit => {
  const { target } = hit, points = isPlayer(target) ? rank(target, "mana_shield") : 0;
  if (!points || hit.amount <= 0 || FATAL.has(hit.cause)) return;
  const taken = Math.min(hit.amount * PER.MANA_SHIELD_SHARE * points, mana(target) / PER.MANA_SHIELD_COST);
  if (taken <= 0.01) return;
  setMana(target, mana(target) - taken * PER.MANA_SHIELD_COST);
  hit.amount -= taken;
  soon(() => cloud(target.dimension, "enchant", body(target, 0.8), 6 + points, 0.4, 0.6), "Manaschild");
});
onDamage("Held: Unerschütterlich", 215, hit => {
  if (isPlayer(hit.target) && !FATAL.has(hit.cause)) unshaken(hit.target, hit);
});

/** Letztes Gefecht: Niemand sinkt unter ein halbes Herz (gegen Befehle und die Leere hilft es nicht). */
onDamage("Held: Letztes Gefecht", 295, hit => {
  if (!isPlayer(hit.target) || FATAL.has(hit.cause) || !lasts(hit.target, "last_stand")) return;
  hit.amount = Math.min(hit.amount, Math.max(0, hit.health - 1));
});

// ------------------------------------------------------------------------------------------------ Licht der Unsterblichkeit
export const immortalMinutes = player => LEVEL.IMMORTAL_MINUTES - PER.IMMORTAL_STEP * Math.max(0, rank(player, "immortal") - 1);
/** Wie viele Ticks das Licht noch ruht (0: bereit). */
export function immortalRest(player) {
  const last = hero(player).light;
  return last < 0 ? 0 : Math.max(0, Math.min(immortalMinutes(player) * 1200, last + immortalMinutes(player) * 1200 - gameTime()));
}
const holdsTotem = player => ["Mainhand", "Offhand"].some(slot => player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId === "minecraft:totem_of_undying");

onDamage("Held: Licht der Unsterblichkeit", 296, hit => {
  const { target: player } = hit;
  if (!isPlayer(player) || FATAL.has(hit.cause)) return;
  if (lasts(player, "light")) return void (hit.cancel = true);
  if (hit.amount < hit.health || !has(player, "immortal") || holdsTotem(player) || immortalRest(player) > 0) return;
  hit.cancel = true;
  hero(player).light = gameTime();
  save(player);
  rest(player, "light", 20);
  soon(() => rise(player), "Licht der Unsterblichkeit");
});

/** Er steht wieder auf: die Hälfte seiner Herzen, Regeneration, Absorption und Feuerschutz, ein Lichtring, eine Säule, ein Klang. */
function rise(player) {
  const { dimension, location: at } = player, minutes = immortalMinutes(player), h = health(player);
  h.setCurrentValue(Math.max(1, h.effectiveMax * 0.5));
  for (const effect of player.getEffects()) if (effect.duration < 20 * 60 * 60) player.removeEffect(effect.typeId);
  clear(player, undefined, kind => kind.harmful);                          // auch Blutung und Versteinerung
  player.extinguishFire(false);
  player.addEffect("regeneration", 900, { amplifier: 1 });
  player.addEffect("absorption", 200, { amplifier: 3 });
  player.addEffect("fire_resistance", 800);
  ripple(dimension, at, 0xFFF0B0, 7, 1.2);
  ripple(dimension, at, 0xFFE58A, 4, 0.9);
  cloud(dimension, "end_rod", { ...at, y: at.y + 0.8 }, 28, { x: 0.25, y: 0.8, z: 0.25 }, 0.12);
  dust(dimension, body(player, 0.6), 0xFFE58A, 40, { x: 0.6, y: 1, z: 0.6 }, 1.4);
  dust(dimension, body(player, 0.7), 0xA8E4FF, 20, { x: 0.8, y: 1.1, z: 0.8 });
  sparks(dimension, at);
  burst(dimension, body(player, 1.2), 0xFFE58A, 24, 1);
  sound(dimension, "item.totem.use", at, { volume: 0.6, pitch: 1.3 });
  sound(dimension, "block.beacon.activate", at, { volume: 1, pitch: 1.4 });
  sound(dimension, "block.amethyst_block.resonate", at, { volume: 1, pitch: 0.8 });
  const main = t("hero.kingdomsatwar.immortal.title"), sub = t("hero.kingdomsatwar.immortal.subtitle", minutes);
  title(player, join("§6", main), join("§e", sub), { fadeIn: 5, stay: 60, fadeOut: 20, urgent: true,
    draw: () => scene(player, "unsterblich", 88, { "kaw:stufe": ["§r", String(levelOf(player)), "\n§r", main, "\n§r", sub] }) });
  tell(player, "§6", t("hero.kingdomsatwar.immortal.saved", minutes));
}

onDamage("Held: Unzertrennlich", 297, hit => {
  if (!isPlayer(hit.target) && inseparable(hit.target, hit)) hit.cancel = true;
});

// ------------------------------------------------------------------------------------------------ nach dem Treffer
afterDamage("Held", hit => {
  const { target, attacker: player, melee, projectile, quiet, amount } = hit;
  if (isPlayer(player) && target.id !== player.id) {
    fighting(player, target, hit.now);
    if (!quiet && amount > 0 && alive(player)) {
      if (melee) addMana(player, PER.MANA_STRIKE_MANA * rank(player, "mana_strike"));
      const track = rank(player, "hunt_track");
      if (track && (melee || projectile) && alive(target)) reveal(player, target, PER.HUNT_TRACK_TICKS * track, 0xE0702A);
      crownsHit(player, hit);
      jewelsHit(player, hit);
    }
  }
  if (isPlayer(target)) {
    if (player) fighting(target, player, hit.now);
    if (!quiet && amount > 0) crownsHurt(target, hit);
  }
});

on("enemy_killed", ({ player, entity, weapon, drops }) => {
  if (isPlayer(entity) || !alive(player)) return;
  const enemy = is(entity, "E");
  const thirst = rank(player, "bloodlust"), h = health(player);
  if (enemy && thirst && h.currentValue < h.effectiveMax) {
    heal(player, PER.BLOODLUST_HEAL * thirst);
    dust(player.dimension, body(player, 0.55), 0xC8202A, 6 + thirst * 2, { x: 0.3, y: 0.4, z: 0.3 }, 1);
  }
  // Schatzsucher: meist Bronze, jede vierte Silber
  if (enemy && roll(player, PER.TREASURE_COIN * rank(player, "treasure_hunter")) && has(player, "treasure_hunter")) {
    const silver = Math.random() < 0.25;
    entity.dimension.spawnItem(new ItemStack(silver ? "kingdomsatwar:silver_coin" : "kingdomsatwar:bronze_coin", silver ? 1 : 1 + Math.floor(Math.random() * 3)), body(entity, 0.5));
  }
  // Ertrag des Viehs
  if (is(entity, "T") && !owner(entity) && has(player, "animal_yield") && roll(player, PER.ANIMAL_YIELD_CHANCE * rank(player, "animal_yield"))) dropAgain(entity, weapon);
  monsterFell(player, entity, weapon, drops);
  jewelsKill(player, entity);
});

// Giftfest: Gift, Verdorren, Blutung und Hunger wirken mitunter gar nicht
const resists = (entity, id) => isPlayer(entity) && has(entity, "poison_ward") && ["poison", "fatal_poison", "wither", "hunger", "bleeding"].includes(id)
  && Math.random() < PER.POISON_WARD_CHANCE * rank(entity, "poison_ward");
ward(resists);
refuse(["poison", "fatal_poison", "wither", "hunger"], resists);
