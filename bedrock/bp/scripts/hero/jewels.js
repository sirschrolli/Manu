// Die Kleinode (HeroJewels der Java-Mod): Jedes wirkt von selbst, im passenden Augenblick, mit Licht und Klang. Felsbrecher, Neues Grün und
// Goldene Ernte stehen in craft.js; das Zauberecho ruft die Magie (`stat(player, "echo")`).
import { ItemStack, system, world } from "@minecraft/server";
import { alive, health } from "../core/combat.js";
import { apply, HARMFUL } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { addMana } from "../core/mana.js";
import { isNight } from "../core/sky.js";
import { setStats } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later, soon } from "../core/time.js";
import { norm, sub } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { BRANCHES, JEWEL } from "../data/hero.js";
import { lucky, roll, spark } from "./crowns.js";
import { belongs, fling, foes, is, isMighty, isPlayer, owner } from "./foes.js";
import { beam, body, cloud, dot, dust, orbit, ripple, sound } from "./light.js";
import { forget, lasts, left, ready, rest } from "./rest.js";
import { has } from "./state.js";

const flat = v => norm({ ...v, y: 0 });

// ------------------------------------------------------------------------------------------------ Treffer des Helden
/** Spieler -> Stufen des Jagdfiebers;  Spieler -> gezählte Hiebe für das Runenmal;  Ziel, das gleich betäubt wird */
const fevers = new Map(), hits = new Map(), stunned = new Set();

/** Faktor auf einen Treffer, bevor er zählt: Gegenschlag nach dem Schattentanz, Jagdfieber, Glückstreffer, Ambossschlag. */
export function jewelFactor(player, { target, melee, projectile, cause }) {
  if (!melee && !projectile && cause !== "magic") return 1;
  const { dimension } = player;
  let bonus = 0;
  if (lasts(player, "counter")) {
    forget(player, "counter");
    bonus += JEWEL.COUNTER_BONUS;
    soon(() => {
      cloud(dimension, "sweep_attack", body(target));
      dust(dimension, body(target), 0x3A2A5A, 14, 0.4, 1.3);
      sound(dimension, "entity.player.attack.strong", target.location, { volume: 0.9, pitch: 0.7 });
    }, "Gegenschlag");
  }
  if (lasts(player, "fever") && has(player, "hunting_fever")) bonus += JEWEL.FEVER_BONUS * (fevers.get(player.id) ?? 0);
  let factor = 1 + bonus;
  if ((melee || projectile) && has(player, "lucky_strike") && roll(player, JEWEL.LUCKY_CHANCE)) {
    factor *= isMighty(target) ? JEWEL.LUCKY_BOSS : JEWEL.LUCKY_FACTOR;
    soon(() => luckyLight(dimension, target), "Glückstreffer");
  }
  if (melee && has(player, "anvil_blow") && roll(player, JEWEL.ANVIL_CHANCE)) {
    factor *= JEWEL.ANVIL_FACTOR;
    stunned.add(target.id);
  }
  return factor;
}

function luckyLight(dimension, target) {
  const at = body(target, 0.7);
  cloud(dimension, "wax_on", at, 16, 0.4, 0.5);
  dust(dimension, at, 0xFFD84A, 18, 0.45, 1.3);
  sound(dimension, "block.note_block.bell", at, { volume: 1, pitch: 1.6 });
  sound(dimension, "entity.experience_orb.pickup", at, { volume: 0.6, pitch: 1.4 });
  if (Math.random() < JEWEL.LUCKY_COIN) dimension.spawnItem(new ItemStack("kingdomsatwar:bronze_coin"), at);
}

/** Ein Treffer hat Schaden getan: Ambossschlag betäubt, das Runenmal zählt mit, der Sturmstoß entlädt sich. */
export function jewelsHit(player, { target, melee }) {
  if (stunned.delete(target.id) && alive(target)) stun(player.dimension, target);
  if (!melee) return;
  if (has(player, "rune_mark")) {
    const n = (hits.get(player.id) ?? 0) + 1;
    hits.set(player.id, n % JEWEL.RUNE_EVERY);
    if (n >= JEWEL.RUNE_EVERY) rune(player, target);
  }
  if (has(player, "storm_burst") && player.isSprinting && ready(player, "storm")) {
    rest(player, "storm", JEWEL.STORM_REST);
    storm(player, target);
  }
}

/** Ambossschlag: Funken wie unter dem Hammer – der Feind ist zwei Sekunden lang wie betäubt, Sterne kreisen über seinem Kopf. */
function stun(dimension, target) {
  apply(target, "slowness", JEWEL.ANVIL_STUN, 3);
  apply(target, "weakness", JEWEL.ANVIL_STUN, 1);
  const at = body(target);
  cloud(dimension, "lava", at, 6, 0.2);
  cloud(dimension, "electric_spark", at, 16, 0.3, 0.25);
  dust(dimension, at, 0xFF8A2A, 12, 0.3, 1.1);
  sound(dimension, "block.anvil.land", at, { volume: 0.5, pitch: 1.35 });
  for (let i = 0; i < JEWEL.ANVIL_STUN; i += 5) {
    later(i + 1, () => {
      if (!alive(target)) return;
      const top = body(target, 1.12);
      for (let k = 0; k < 3; k++) dot(dimension, { x: top.x + Math.cos(i * 0.35 + k * 2.1) * 0.45, y: top.y, z: top.z + Math.sin(i * 0.35 + k * 2.1) * 0.45 }, 0xFFE066, 0.06);
    }, "Betäubt");
  }
}

/** Runenmal: ein Runenkreis unter dem Ziel, der sich füllt – dann zerbirst die Rune. */
function rune(player, target) {
  const { dimension } = player, at = { ...target.location }, value = BRANCHES.runeknight.color;
  ripple(dimension, at, value, JEWEL.RUNE_RADIUS, JEWEL.RUNE_DELAY / 20);
  cloud(dimension, "enchant", { ...at, y: at.y + 1 }, 30, 0.6, 0.6);
  sound(dimension, "entity.illusioner.cast_spell", at, { volume: 0.7, pitch: 1.4 });
  later(JEWEL.RUNE_DELAY, () => {
    dust(dimension, { ...at, y: at.y + 0.6 }, value, 40, 1.4, 1.5);
    cloud(dimension, "end_rod", { ...at, y: at.y + 0.4 }, 20, 0.3, 0.12);
    cloud(dimension, "glow", { ...at, y: at.y + 0.8 }, 12, 0.8, 0.05);
    sound(dimension, "block.amethyst_cluster.break", at, { volume: 1.2, pitch: 0.7 });
    if (!alive(player)) return;
    for (const foe of foes(player, at, JEWEL.RUNE_RADIUS + 0.4, system.currentTick)) spark(foe, JEWEL.RUNE_DAMAGE, player);
    addMana(player, JEWEL.RUNE_MANA);
  }, "Runenmal");
}

/** Sturmstoß: ein Windstoß vom Ziel aus – es und alle Feinde bis drei Blöcke darum fliegen zurück und werden langsam. */
function storm(player, target) {
  const { dimension } = player, at = target.location;
  ripple(dimension, at, 0xBFE6FF, 3.4, 0.5);
  cloud(dimension, "cloud", body(target, 0.25), 14, 0.5, 0.3);
  cloud(dimension, "small_gust", body(target, 0.45), 5, 0.9);
  sound(dimension, "entity.wind_charge.wind_burst", at, { volume: 1, pitch: 1.1 });
  const blown = new Map(foes(player, at, JEWEL.STORM_RADIUS + 0.6, system.currentTick).map(e => [e.id, e]));
  if (alive(target)) blown.set(target.id, target);
  for (const foe of blown.values()) {
    if (foe.id !== target.id) spark(foe, JEWEL.STORM_DAMAGE, player);
    if (!alive(foe)) continue;
    const away = flat(sub(foe.location, player.location));
    later(1, () => fling(foe, away, 1.1, 0.35), "Sturmstoß");
    apply(foe, "slowness", JEWEL.STORM_SLOW, 1);
  }
}

/** Hinrichtung: Ein Hieb, der einen Feind unter 15 % brächte, fällt ihn (nie Spieler, Drachen, Erzmagier, Könige). Läuft nach allem, was den Hieb noch mindert. */
export function execute(player, hit) {
  const { target, melee } = hit;
  if (!melee || isPlayer(target) || !has(player, "execution") || isMighty(target)) return;
  const after = hit.health - hit.amount;
  if (after <= 0 || after > (health(target)?.effectiveMax ?? 0) * JEWEL.EXECUTE_SHARE) return;
  // Weltenbosse, Hüter und Mini-Bosse spielen ihren Tod aus (boss/core/health.js, `hit.fell`): Einfach sterben dürfen sie nie, sonst gäbe es weder Szene noch Beute
  if (hit.fell) hit.fell();
  else if (target.matches({ families: ["kaw_boss"] })) return;
  else hit.amount = hit.health + 1;
  const { dimension } = target;
  soon(() => {
    const at = body(target);
    dust(dimension, at, 0xB01020, 14, 0.5, 1.4);
    cloud(dimension, "sweep_attack", at);
    cloud(dimension, "crit", at, 16, 0.3, 0.4);
    sound(dimension, "item.mace.smash_ground_heavy", at, { volume: 0.6, pitch: 1.3 });
    sound(dimension, "entity.player.attack.crit", at, { volume: 1, pitch: 0.6 });
  }, "Hinrichtung");
}

// ------------------------------------------------------------------------------------------------ Treffer gegen den Helden
/** Wie viele Sterne gerade um den Helden kreisen, und wann der nächste wächst: Spieler -> [Sterne, Ticks] */
const wreaths = new Map();
export const starsOf = player => wreaths.get(player.id)?.[0] ?? 0;

/** Waffen, die ein Mitspieler wirft und wieder aufhebt: Sie prallen nicht ab. Zurück flöge ein neues Geschoss, und seine – benannt, verzaubert – wäre fort. */
const KEPT = /trident$|^kingdomsatwar:thrown_/;
/** Bevor ein Hieb oder Geschoss ihn erreicht. Gibt `true` zurück, wenn es ihn gar nicht trifft (Schattentanz, Spiegelbann). */
export function jewelsDefend(player, hit) {
  const { attacker, projectile, cause, melee } = hit;
  if (!attacker || attacker.id === player.id || !melee && !projectile && cause !== "projectile") return false;
  if (has(player, "shadow_dance") && ready(player, "dodge") && roll(player, JEWEL.DODGE_CHANCE)) {
    rest(player, "dodge", JEWEL.DODGE_REST);
    rest(player, "counter", JEWEL.COUNTER_TICKS);
    const from = { ...attacker.location };
    soon(() => dodge(player, from), "Schattentanz");
    return true;
  }
  if (projectile && projectile.typeId !== "minecraft:shulker_bullet" && !(isPlayer(attacker) && KEPT.test(projectile.typeId)) && has(player, "spell_mirror") && roll(player, JEWEL.MIRROR_CHANCE)) {
    const { typeId } = projectile, v = projectile.getVelocity(), speed = Math.max(0.6, Math.hypot(v.x, v.y, v.z));
    soon(() => mirror(player, projectile, typeId, attacker, speed), "Spiegelbann");
    return true;
  }
  if (isPlayer(attacker) || belongs(attacker, player)) return false;
  const now = system.currentTick;
  const wreath = wreaths.get(player.id);
  if (wreath?.[0] > 0 && has(player, "star_wreath")) {
    wreath[0]--;
    later(3, () => strike(player, attacker), "Sternenkranz");
  }
  if (melee && has(player, "pepper_cloud") && ready(player, "pepper") && (player.getComponent("minecraft:player.hunger")?.currentValue ?? 0) >= JEWEL.PEPPER_FULL) {
    rest(player, "pepper", JEWEL.PEPPER_REST);
    soon(() => pepper(player, now), "Pfefferwolke");
  }
  if (melee && has(player, "root_grasp") && ready(player, "root") && roll(player, JEWEL.ROOT_CHANCE)) {
    rest(player, "root", JEWEL.ROOT_REST);
    soon(() => root(attacker), "Wurzelgriff");
  }
  if (has(player, "undertow") && attacker.isInWater && ready(player, "undertow")) {
    rest(player, "undertow", JEWEL.UNDERTOW_REST);
    soon(() => undertow(attacker), "Sog der Tiefe");
  }
  return false;
}

/** Schattentanz: Der Held gleitet zur Seite, wo er stand, bleibt ein Schatten aus Rauch und Tinte zurück. */
function dodge(player, from) {
  const { dimension } = player, at = { ...player.location }, to = flat(sub(from, at)), side = Math.random() < 0.5 ? -1 : 1;
  fling(player, { x: -to.z * side, z: to.x * side }, 0.55, 0.12);
  dust(dimension, { ...at, y: at.y + 1 }, 0x2A1F44, 34, { x: 0.18, y: 0.55, z: 0.18 }, 1.8);
  cloud(dimension, "large_smoke", { ...at, y: at.y + 1 }, 8, { x: 0.25, y: 0.5, z: 0.25 }, 0.01);
  cloud(dimension, "squid_ink", { ...at, y: at.y + 1 }, 8, { x: 0.25, y: 0.5, z: 0.25 }, 0.02);
  sound(dimension, "entity.breeze.jump", at, { volume: 0.6, pitch: 1.6 });
  sound(dimension, "entity.enderman.teleport", at, { volume: 0.25, pitch: 1.8 });
}

/** Spiegelbann: Das Geschoss prallt ab und fliegt zu seinem Schützen zurück. */
function mirror(player, old, typeId, shooter, speed) {
  if (!alive(player)) return;
  if (old.isValid) old.remove();
  const head = player.getHeadLocation(), goal = alive(shooter) ? body(shooter, 0.8) : undefined;
  const dir = goal ? norm({ ...sub(goal, head), y: goal.y - head.y + Math.hypot(goal.x - head.x, goal.z - head.z) * 0.06 }) : player.getViewDirection();
  const from = { x: head.x + dir.x * 0.8, y: head.y - 0.2 + dir.y * 0.8, z: head.z + dir.z * 0.8 };
  const back = player.dimension.spawnEntity(typeId, from), flight = back.getComponent("minecraft:projectile");
  if (flight) {
    flight.owner = player;
    flight.shoot({ x: dir.x * speed, y: dir.y * speed, z: dir.z * speed });
  } else back.applyImpulse({ x: dir.x * speed, y: dir.y * speed, z: dir.z * speed });
  cloud(player.dimension, "enchanted_hit", from, 12, 0.2, 0.3);
  dust(player.dimension, from, BRANCHES.enchanter.color, 10, 0.25);
  sound(player.dimension, "item.shield.block", from, { volume: 0.8, pitch: 1.4 });
  sound(player.dimension, "block.amethyst_block.hit", from, { volume: 1, pitch: 1.6 });
}

/** Sternenkranz: Ein Stern fährt vom Helden auf den Angreifer nieder. */
function strike(player, attacker) {
  if (!alive(attacker) || !alive(player) || attacker.dimension.id !== player.dimension.id) return;
  const to = body(attacker);
  beam(player.dimension, body(player, 1.1), to, 0xFFF0B0);
  cloud(player.dimension, "firework", to, 24, 0.2, 0.12);
  sound(player.dimension, "entity.firework_rocket.twinkle", to, { volume: 0.9, pitch: 1.3 });
  spark(attacker, JEWEL.WREATH_DAMAGE, player);
}

/** Pfefferwolke: Alle Feinde ringsum müssen niesen. */
function pepper(player, now) {
  const { dimension } = player, at = body(player, 0.55);
  dust(dimension, at, 0xB5651D, 40, { x: 1.6, y: 0.6, z: 1.6 }, 1.6);
  dust(dimension, at, 0xD9442B, 24, { x: 1.4, y: 0.5, z: 1.4 });
  sound(dimension, "block.sand.break", at, { volume: 1, pitch: 0.7 });
  for (const foe of foes(player, player.location, JEWEL.PEPPER_RADIUS, now)) {
    apply(foe, "blindness", JEWEL.PEPPER_TICKS, 0);
    apply(foe, "slowness", JEWEL.PEPPER_TICKS, 1);
    apply(foe, "weakness", JEWEL.PEPPER_TICKS, 0);
    cloud(dimension, "sneeze", body(foe, 0.85), 8, 0.2, 0.05);
    sound(dimension, "entity.panda.sneeze", foe.location, { volume: 0.8, pitch: 0.85 + Math.random() * 0.5 });
  }
}

/** Wurzelgriff: Ranken halten den Angreifer fest. */
function root(attacker) {
  if (!alive(attacker)) return;
  const { dimension } = attacker, at = attacker.location;
  apply(attacker, "slowness", JEWEL.ROOT_TICKS, 6);
  attacker.clearVelocity();
  for (let k = 0; k < 3; k++) {
    const a = k * 2.1 + Math.random(), foot = { x: at.x + Math.cos(a) * 0.6, y: at.y, z: at.z + Math.sin(a) * 0.6 };
    for (let i = 0; i < 6; i++) dust(dimension, { x: foot.x - Math.cos(a) * i * 0.06, y: foot.y + i * 0.22, z: foot.z - Math.sin(a) * i * 0.06 }, i % 2 ? 0x4E7A2C : 0x6B4A2A, 3, 0.05, 1.1);
  }
  cloud(dimension, "block", { ...at, y: at.y + 0.2 }, 20, 0.4, 0.05, { block: "minecraft:rooted_dirt" });
  cloud(dimension, "composter", { ...at, y: at.y + 0.5 }, 8, 0.3);
  sound(dimension, "block.rooted_dirt.break", at, { volume: 1, pitch: 0.6 });
}

/** Sog der Tiefe: Eine Strömung zieht den Angreifer drei Sekunden lang hinab. */
function undertow(attacker) {
  if (!alive(attacker)) return;
  const { dimension } = attacker;
  sound(dimension, "block.bubble_column.whirlpool_inside", attacker.location, { volume: 1, pitch: 0.8 });
  for (let i = 0; i < JEWEL.UNDERTOW_TICKS; i += 2) {
    later(i + 1, () => {
      if (!alive(attacker) || !attacker.isInWater) return;
      const v = attacker.getVelocity();
      attacker.applyImpulse({ x: -v.x * 0.7, y: -0.25 - v.y, z: -v.z * 0.7 });
      if (i % 4) return;
      cloud(dimension, "bubble", body(attacker, 0.5), 5, 0.4, 0.02);
      cloud(dimension, "current_down", body(attacker, 1), 3, 0.6);
    }, "Sog der Tiefe");
  }
}

/** Unerschütterlich: Ein riesiger Treffer prallt zur Hälfte ab; danach wirft den Helden eine Weile nichts zurück. */
export function unshaken(player, hit) {
  if (!has(player, "unshaken") || hit.amount <= health(player).effectiveMax * JEWEL.UNSHAKEN_SHARE || !ready(player, "unshaken")) return;
  rest(player, "unshaken", JEWEL.UNSHAKEN_REST);
  rest(player, "steady", JEWEL.UNSHAKEN_TICKS);
  hit.amount *= 1 - JEWEL.UNSHAKEN_BLOCK;
  soon(() => {
    const { dimension } = player;
    setStats(player, "unerschuetterlich", { knockback: 1 });
    later(JEWEL.UNSHAKEN_TICKS, () => player.isValid && setStats(player, "unerschuetterlich"), "Unerschütterlich");
    cloud(dimension, "electric_spark", body(player), 24, 0.4, 0.3);
    ripple(dimension, player.location, 0xC8D4E0, 3, 0.5);
    sound(dimension, "item.shield.block", player.location, { volume: 1, pitch: 0.8 });
    sound(dimension, "block.anvil.land", player.location, { volume: 0.3, pitch: 1.7 });
  }, "Unerschütterlich");
}

// ------------------------------------------------------------------------------------------------ Tod: Unzertrennlich, Unheilswolke, Jagdfieber
/** Unzertrennlich: Ein eigenes Tier oder ein Drache, der fallen würde, bleibt mit zwei Herzen stehen. Gibt `true` zurück, wenn es hält. */
export function inseparable(pet, hit) {
  const h = health(pet);
  if (!h || hit.amount < hit.health || hit.cause === "void" || hit.cause === "override" || hit.cause === "selfDestruct") return false;
  const master = owner(pet);
  if (!master || !has(master, "inseparable") || !ready(pet, "bond")) return false;
  rest(pet, "bond", JEWEL.BOND_REST);
  soon(() => {
    if (!pet.isValid) return;
    const { dimension } = pet;
    h.setCurrentValue(Math.min(h.effectiveMax, JEWEL.BOND_HEALTH));
    pet.extinguishFire(false);
    for (const effect of pet.getEffects()) if (HARMFUL.includes(effect.typeId.replace("minecraft:", ""))) pet.removeEffect(effect.typeId);
    apply(pet, "resistance", JEWEL.BOND_WARD, 2);
    apply(pet, "regeneration", 100, 1);
    cloud(dimension, "heart", body(pet, 0.9), 10, 0.4, 0.1);
    cloud(dimension, "totem_of_undying", body(pet), 30, 0.4, 0.3);
    sound(dimension, "item.totem.use", pet.location, { volume: 0.5, pitch: 1.4 });
    actionbar(master, "§d", t("hero.kingdomsatwar.jewel.bond", pet.nameTag || { translate: pet.localizationKey }));
  }, "Unzertrennlich");
  return true;
}

/** Wen der Held erlegt: Unheilswolke und Jagdfieber. */
export function jewelsKill(player, dead) {
  if (has(player, "bane_cloud")) {
    const bane = dead.getEffects().filter(e => HARMFUL.includes(e.typeId.replace("minecraft:", "")))
      .map(e => [e.typeId, Math.min(JEWEL.BANE_EFFECT, Math.max(40, e.duration)), e.amplifier]);
    if (bane.length) baneCloud(player, { ...dead.location }, bane);
  }
  if (has(player, "hunting_fever") && (is(dead, "E") || is(dead, "T") && !owner(dead))) fever(player);
}

const TINTS = { poison: 0x4E9331, wither: 0x352A27, weakness: 0x484D48, slowness: 0x5A6C81, blindness: 0x1F1F23, hunger: 0x587653, nausea: 0x551D4A, mining_fatigue: 0x4A4217 };
/** Unheilswolke: Über dem Gefallenen schwebt eine Wolke in den Farben seiner Wirkungen und steckt Feinde an. */
function baneCloud(player, at, effects) {
  const { dimension } = player, tints = effects.map(([id]) => TINTS[id.replace("minecraft:", "")] ?? 0x6A3A7A);
  sound(dimension, "entity.splash_potion.break", at, { volume: 0.9, pitch: 0.8 });
  for (let i = 0; i < JEWEL.BANE_TICKS; i += 10) {
    later(i + 1, () => {
      for (const tint of tints) dust(dimension, { ...at, y: at.y + 0.5 }, tint, Math.ceil(16 / tints.length), { x: 1.5, y: 0.35, z: 1.5 }, 1.5);
      if (alive(player)) for (const foe of foes(player, at, JEWEL.BANE_RADIUS, system.currentTick)) for (const effect of effects) apply(foe, ...effect);
    }, "Unheilswolke");
  }
}

/** Jagdfieber: schneller und stärker, bis dreifach – das Herz schlägt hörbar, ein roter Wirbel. */
function fever(player) {
  const stacks = lasts(player, "fever") ? Math.min(JEWEL.FEVER_MAX, (fevers.get(player.id) ?? 0) + 1) : 1;
  fevers.set(player.id, stacks);
  rest(player, "fever", JEWEL.FEVER_TICKS);
  player.addEffect("speed", JEWEL.FEVER_TICKS, { amplifier: stacks - 1, showParticles: false });
  dust(player.dimension, body(player, 0.5), 0xFF3A1A, 8 * stacks, { x: 0.6, y: 0.7, z: 0.6 });
  cloud(player.dimension, "flame", body(player, 0.5), 4, 0.3, 0.01);
  sound(player.dimension, "entity.warden.heartbeat", player.location, { volume: 0.7, pitch: 1.3 + 0.15 * stacks });
}
export const feverStacks = player => (lasts(player, "fever") ? fevers.get(player.id) ?? 0 : 0);

// ------------------------------------------------------------------------------------------------ Zeit: Sternenkranz und Sturmritt
/** Sternenkranz: nachts bis zu drei Sterne, die um den Helden kreisen; jeder verbrauchte wächst nach einer Weile nach. */
function wreath(player) {
  if (!has(player, "star_wreath") || !isNight(player) && !lucky.has(player.id)) return void wreaths.delete(player.id);
  if (!wreaths.has(player.id)) wreaths.set(player.id, [JEWEL.WREATH_STARS, JEWEL.WREATH_GROW]);
  const own = wreaths.get(player.id);
  if (own[0] < JEWEL.WREATH_STARS && (own[1] -= 4) <= 0) {
    own[0]++;
    own[1] = JEWEL.WREATH_GROW;
    sound(player.dimension, "block.amethyst_block.chime", player.location, { volume: 0.5, pitch: 1.8 });
  }
  if (own[0] > 0) orbit(player, "wreath", { dots: own[0], colors: [0xFFF0B0], radius: 1.15, high: 0.7, wave: 0.12, pace: 0.15, size: 0.1 });
}

/** Spieler -> wo sein Reittier vor zwei Ticks war */
const mounts = new Map();
/** Sturmritt: Galoppiert das Reittier, rennt es Feinde vor sich um. Gibt zurück, wie viele es trifft. */
export function trample(player, mount, motion) {
  const speed = Math.hypot(motion.x, motion.z);
  if (speed < JEWEL.TRAMPLE_SPEED || speed > 3) return 0;
  const dir = flat(motion), at = mount.location, front = { x: at.x + dir.x * 0.9, y: at.y + 0.5, z: at.z + dir.z * 0.9 };
  let n = 0;
  for (const foe of foes(player, front, 1.9, system.currentTick)) {
    if (foe.id === mount.id || !ready(foe, "trampled")) continue;
    rest(foe, "trampled", JEWEL.TRAMPLE_REST);
    n++;
    spark(foe, JEWEL.TRAMPLE_DAMAGE, player, "entityAttack");
    later(1, () => fling(foe, dir, 1.2, 0.4), "Sturmritt");
    cloud(player.dimension, "crit", body(foe), 8, 0.3, 0.3);
    sound(player.dimension, "entity.player.attack.knockback", foe.location, { volume: 1, pitch: 0.8 });
  }
  return n;
}
function ride(player) {
  const mount = has(player, "trample") ? mountBelow(player) : undefined;
  if (!alive(mount)) return void mounts.delete(player.id);
  const at = { ...mount.location }, last = mounts.get(player.id);
  mounts.set(player.id, at);
  if (last) trample(player, mount, { x: (at.x - last.x) / 2, y: 0, z: (at.z - last.z) / 2 });
}
/** Das Reittier eines Helden mit dem Sturmritt fällt sanft. */
export const softLanding = mount => !!mount.getComponent("minecraft:rideable")?.getRiders().some(rider => isPlayer(rider) && has(rider, "trample"));

every(2, () => everyone().forEach(guard("Sturmritt", ride)), "Sturmritt");
const circle = guard("Sternenkranz", wreath);
every(4, () => {
  for (const player of everyone()) {
    const steady = left(player, "steady") > 0, feverish = feverStacks(player) > 0;
    if (has(player, "star_wreath") && alive(player)) circle(player);
    else if (wreaths.size) wreaths.delete(player.id);
    if (!steady && !feverish || !alive(player)) continue;
    if (steady) ripple(player.dimension, player.location, 0xB8C4D0, 0.9, 0.35);
    if (feverish && system.currentTick % 8 < 4) dust(player.dimension, body(player, 0.4), 0xFF4A2A, 2, 0.3, 0.9);
  }
}, "Kleinode");
world.afterEvents.playerLeave.subscribe(({ playerId }) => [fevers, hits, wreaths, mounts].forEach(map => map.delete(playerId)));

