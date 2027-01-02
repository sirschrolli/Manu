// Die acht Fähigkeiten des Helden (HeroAbilities der Java-Mod). Ausgelöst wird mit Umschalt und der Zahl der Chronik (am PC der Standard, book_key.js),
// mit zweimal Ducken, geduckt springend – oder nur aus dem Fenster (stellt jeder selbst ein, settings.js). Welche gewählt ist, bleibt gespeichert,
// ebenso, wann jede wieder bereit ist (Spielzeit).
import { EquipmentSlot, GameMode, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { alive, heal, health, hurt } from "../core/combat.js";
import { apply, clear, HARMFUL, might } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { share, stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { norm, sub } from "../core/vec.js";
import { ABILITIES, NODES, PER, POWER } from "../data/hero.js";
import { belongs, fling, foes } from "./foes.js";
import { hudLine, showAbility } from "./hud.js";
import { tone } from "./level.js";
import { body, burst, cloud, dust, ripple, sound } from "./light.js";
import { reveal } from "./marks.js";
import { weaponDamage } from "./powers.js";
import { forget, lasts, rest } from "./rest.js";
import { setting } from "./settings.js";
import { has, hero, rank, save } from "./state.js";

export const LIST = Object.keys(ABILITIES);
export const known = player => LIST.filter(id => has(player, id));
/** So lange ruht sie mit `points` Punkten (Ticks): jeder nach dem ersten ein Zehntel kürzer. */
export const restTicks = (id, points) => Math.max(20, Math.round(ABILITIES[id].rest * 20 * (1 - PER.ABILITY_HASTE * Math.max(0, points - 1))));
export const waiting = (player, id) => Math.max(0, (hero(player).ability.ready[id] ?? 0) - gameTime());

/** Die gewählte – oder die erste, die er kann. */
export function chosen(player) {
  const { chosen: id } = hero(player).ability;
  return id && has(player, id) ? id : known(player)[0];
}
export function choose(player, id) {
  if (!has(player, id)) return false;
  hero(player).ability.chosen = id;
  save(player);
  hudLine(player, "kunst", [tone(ABILITIES[id].color), t(`hero.kingdomsatwar.ability.${id}`)], 35, 50);      // wie in Java steht ihr Name kurz über der Schnellleiste
  return true;
}
showAbility(player => {
  const id = chosen(player);
  return id && { id, left: waiting(player, id) };
});

/** Ein Hieb mit der Waffe in der Hand samt der Stärke des Helden, mal `factor`, plus `more`. */
function blow(player, foe, factor, more = 0) {
  const hand = player.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Mainhand);
  return hurt(foe, Math.max(0.5, (weaponDamage(hand) + might(player)) * share(player, "blow_share") * factor + more), player);
}
const away = (foe, player) => norm({ ...sub(foe.location, player.location), y: 0 });
const enemies = (player, radius) => foes(player, player.location, radius, system.currentTick);

const PERFORM = {
  sprint(player, { dimension, location: at }) {
    player.addEffect("speed", POWER.SPRINT_TICKS, { amplifier: 1 });
    player.addEffect("jump_boost", POWER.SPRINT_TICKS, { amplifier: 0 });
    cloud(dimension, "gust", { ...at, y: at.y + 0.6 });
    cloud(dimension, "cloud", { ...at, y: at.y + 0.2 }, 18, { x: 0.5, y: 0.1, z: 0.5 }, 0.06);
    sound(dimension, "entity.breeze.wind_burst", at, { volume: 0.8, pitch: 1.4 });
  },
  war_cry(player, { dimension, location: at }, tint) {
    for (const foe of enemies(player, POWER.WAR_CRY_RADIUS)) {
      apply(foe, "weakness", POWER.WAR_CRY_TICKS, 0);
      apply(foe, "slowness", POWER.WAR_CRY_TICKS, 0);
      cloud(dimension, "angry_villager", body(foe, 1.1), 2, 0.2);
    }
    for (const ally of dimension.getEntities({ location: at, maxDistance: POWER.WAR_CRY_ALLIES, excludeTypes: ["minecraft:item", "minecraft:xp_orb", "minecraft:player"] })) {
      if (!alive(ally) || !health(ally) || !belongs(ally, player)) continue;
      apply(ally, "strength", 200, 0);
      dust(dimension, body(ally, 1), tint, 6, 0.3);
    }
    ripple(dimension, at, tint, POWER.WAR_CRY_RADIUS, 0.7);
    sound(dimension, "event.raid.horn", at, { volume: 1.6, pitch: 1.25 });
  },
  iron_skin(player, { dimension, location: at }, tint) {
    player.addEffect("resistance", POWER.IRON_SKIN_TICKS, { amplifier: 1 });
    cloud(dimension, "wax_on", body(player, 0.55), 24, { x: 0.4, y: 0.6, z: 0.4 });
    dust(dimension, body(player, 0.55), tint, 16, { x: 0.4, y: 0.6, z: 0.4 });
    sound(dimension, "block.anvil.place", at, { volume: 0.5, pitch: 1.6 });
  },
  second_wind(player, { dimension, location: at }) {
    heal(player, health(player).effectiveMax * POWER.SECOND_WIND_HEAL);
    for (const id of HARMFUL) if (player.getEffect(id)) player.removeEffect(id);
    clear(player, undefined, kind => kind.harmful);
    cloud(dimension, "heart", body(player, 0.9), 6, { x: 0.5, y: 0.4, z: 0.5 });
    cloud(dimension, "happy_villager", body(player, 0.55), 14, { x: 0.5, y: 0.6, z: 0.5 });
    sound(dimension, "block.amethyst_block.chime", at, { volume: 1.2, pitch: 0.9 });
    sound(dimension, "entity.player.breath", at);
  },
  whirlwind(player, { dimension, location: at }) {
    for (const foe of enemies(player, POWER.WHIRLWIND_RADIUS)) {
      if (!blow(player, foe, POWER.WHIRLWIND_FACTOR)) continue;
      const dir = away(foe, player);
      later(1, () => fling(foe, dir, 0.8, 0.3), "Wirbelschlag");
    }
    for (let i = 0; i < 8; i++) {
      const a = (i / 8) * Math.PI * 2;
      cloud(dimension, "sweep_attack", { x: at.x + Math.cos(a) * 2.2, y: at.y + 1, z: at.z + Math.sin(a) * 2.2 });
    }
    cloud(dimension, "small_gust", { ...at, y: at.y + 0.8 }, 6, { x: 1.2, y: 0.3, z: 1.2 });
    sound(dimension, "entity.player.attack.sweep", at, { volume: 1.2, pitch: 0.8 });
    sound(dimension, "entity.wind_charge.wind_burst", at, { volume: 0.6, pitch: 1.2 });
  },
  eagle_eye(player, { dimension, location: at }, tint) {
    for (const foe of enemies(player, POWER.EAGLE_EYE_RADIUS)) reveal(player, foe, POWER.EAGLE_EYE_TICKS, tint);
    dust(dimension, player.getHeadLocation(), tint, 20, { x: 0.6, y: 0.3, z: 0.6 });
    sound(dimension, "item.spyglass.use", at, { volume: 1.2, pitch: 0.8 });
    sound(dimension, "entity.phantom.flap", at, { volume: 0.8, pitch: 1.4 });
  },
  skyfall(player, { dimension, location: at }) {
    const look = player.getViewDirection(), dir = Math.hypot(look.x, look.z) < 1e-2 ? { x: 0, z: 0 } : norm({ ...look, y: 0 });
    fling(player, dir, 1.3, 1.05);
    rest(player, "skyfall", 200);
    rest(player, "leaping", 5);
    cloud(dimension, "gust", { ...at, y: at.y + 0.2 });
    cloud(dimension, "cloud", { ...at, y: at.y + 0.1 }, 20, { x: 0.6, y: 0.05, z: 0.6 }, 0.04);
    sound(dimension, "entity.wind_charge.wind_burst", at, { volume: 1, pitch: 0.8 });
  },
  last_stand(player, { dimension, location: at }, tint) {
    rest(player, "last_stand", POWER.LAST_STAND_TICKS);
    dust(dimension, body(player, 0.55), tint, 30, { x: 0.5, y: 0.8, z: 0.5 });
    cloud(dimension, "flame", { ...at, y: at.y + 0.2 }, 24, { x: 0.6, y: 0.1, z: 0.6 }, 0.02);
    sound(dimension, "entity.robber_knight.horn", at, { volume: 0.5, pitch: 1.1 });
    sound(dimension, "item.totem.use", at, { volume: 0.4, pitch: 0.7 });
    later(POWER.LAST_STAND_TICKS, () => {
      if (!alive(player)) return;
      apply(player, "slowness", POWER.EXHAUSTED_TICKS, 1);
      apply(player, "weakness", POWER.EXHAUSTED_TICKS, 0);
      actionbar(player, "§7", t("hero.kingdomsatwar.ability.last_stand.over"));
    }, "Letztes Gefecht");
  },
};

/** Setzt eine Fähigkeit ein, wenn er sie kann und sie bereit ist. */
export function use(player, id = chosen(player)) {
  if (!alive(player) || player.getGameMode() === GameMode.Spectator) return false;
  if (ask("no_ability", { player }, false)) return false;                        // etwa als Fledermaus (die sagt selbst, warum)
  if (!id) {
    actionbar(player, "§7", t("hero.kingdomsatwar.ability.none", Math.min(...LIST.map(name => NODES[name].l))));
    return false;
  }
  const name = t(`hero.kingdomsatwar.ability.${id}`);
  if (!has(player, id)) {
    actionbar(player, "§7", t("hero.kingdomsatwar.ability.locked", name, NODES[id].l));
    return false;
  }
  const wait = waiting(player, id);
  if (wait > 0) {
    actionbar(player, "§7", t("hero.kingdomsatwar.ability.resting", name, Math.ceil(wait / 20)));
    return false;
  }
  PERFORM[id](player, player, ABILITIES[id].color);
  hero(player).ability.ready[id] = gameTime() + restTicks(id, rank(player, id));
  save(player);
  return true;
}
/** Alle sofort wieder bereit (Befehle, Proben). */
export function refreshAll(player) {
  hero(player).ability.ready = {};
  save(player);
}

// ------------------------------------------------------------------------------------------------ Himmelssturz: die Landung
/** Eine Schockwelle, die Feinde ringsum trifft und hochwirft. */
export function land(player) {
  if (!lasts(player, "skyfall")) return;
  forget(player, "skyfall");
  rest(player, "landed", 5);
  const { dimension, location: at } = player;
  for (const foe of enemies(player, POWER.SKYFALL_RADIUS)) {
    if (!blow(player, foe, POWER.SKYFALL_FACTOR, POWER.SKYFALL_DAMAGE)) continue;
    const dir = away(foe, player);
    later(1, () => fling(foe, dir, 0.6, 0.7), "Himmelssturz");
  }
  cloud(dimension, "explosion", { ...at, y: at.y + 0.2 }, 3, { x: 1, y: 0.1, z: 1 });
  ripple(dimension, at, ABILITIES.skyfall.color, 3, 0.5);
  ripple(dimension, at, 0xFFFFFF, POWER.SKYFALL_RADIUS, 0.7);
  burst(dimension, { ...at, y: at.y + 0.3 }, ABILITIES.skyfall.color, 20, 1.5);
  cloud(dimension, "cloud", { ...at, y: at.y + 0.1 }, 30, { x: 2, y: 0.05, z: 2 }, 0.05);
  sound(dimension, "item.mace.smash_ground_heavy", at, { volume: 1.4, pitch: 0.8 });
}
every(2, () => {
  for (const player of everyone()) {
    if (lasts(player, "skyfall") && !lasts(player, "leaping") && (player.isOnGround || player.isInWater)) guard("Himmelssturz", land)(player);
    else if (lasts(player, "skyfall")) cloud(player.dimension, "cloud", body(player, 0.17), 1, 0.1);                  // unterwegs zieht er Wolken hinter sich her
    if (lasts(player, "last_stand") && system.currentTick % 4 < 2) dust(player.dimension, body(player, 0.55), ABILITIES.last_stand.color, 3, { x: 0.35, y: 0.6, z: 0.35 }, 1);
  }
}, "Himmelssturz");

// ------------------------------------------------------------------------------------------------ Auslöser
/** Zweimal ducken: So schnell muss das zweite Mal kommen (Ticks). */
const DOUBLE = 10;
const ducked = new Map();
world.afterEvents.entityStartSneaking.subscribe(guard("Fähigkeit", ({ entity: player }) => {
  if (player.typeId !== "minecraft:player" || setting(player, "trigger") !== "sneak2") return;
  const now = system.currentTick, last = ducked.get(player.id) ?? -100;
  ducked.set(player.id, now);
  if (now - last > DOUBLE || !known(player).length) return;
  ducked.delete(player.id);
  use(player);
}));
world.afterEvents.playerButtonInput.subscribe(guard("Fähigkeit", ({ player, button, newButtonState }) => {
  if (button === "Jump" && newButtonState === "Pressed" && player.isSneaking && setting(player, "trigger") === "sneak_jump" && known(player).length) use(player);
}));
world.afterEvents.playerLeave.subscribe(event => ducked.delete(event.playerId));
