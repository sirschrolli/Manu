// Flüche und Segen für Magie, Tränke, Zubehör, Erfahrung und Zeit.
import { ItemComponentTypes, system, world } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { heal, hurt } from "../../core/combat.js";
import { apply } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { guard, later } from "../../core/time.js";
import { bane, under, visitOf } from "../banes.js";
import { DungeonBane } from "../generated/bane.js";
import { MASTERY, dungeonOf, plays } from "../record.js";
import { hint } from "../words.js";

// ------------------------------------------------------------------------------------------------ Was die anderen Themen fragen
/** Tote Magie: Verzauberungen schweigen (mit dem Talisman wirken sie halb); Verblasste Runen: Sie wirken halb. */
answer("enchant_power", ({ player }) => {
  if (!visitOf(player)) return undefined;
  if (under(player, DungeonBane.FADED_RUNES)) return 0.5;
  return under(player, DungeonBane.DEAD_MAGIC) ? (visitOf(player).weak ? 0.5 : 0) : undefined;
});
/** Verfluchte Ringe: Zubehör wirkt nicht. */
answer("jewels_silent", ({ player }) => (under(player, DungeonBane.CURSED_RINGS) ? true : undefined));
/** Versiegtes Mana kehrt nicht von selbst zurück (mit dem Talisman nur halb so schnell). */
answer("no_mana_regen", ({ player }) => (under(player, DungeonBane.DRIED_MANA) && !(visitOf(player).weak && Math.floor(system.currentTick / 20) % 2) ? true : undefined));
/** Je Stufe Manuels mehr Heldenerfahrung (Weisheit verdoppelt nur die Kugeln: group.js). */
answer("hero_xp_factor", ({ player }) => {
  const dungeon = player?.isValid && plays(player) ? dungeonOf(player) : undefined;
  return dungeon ? MASTERY.xp[dungeon.mastery] : undefined;
});
/** Kameradenhilfe: doppelte Zeit am Boden, und ein Gefährte hilft dreimal so schnell auf. */
answer("helping_hand", ({ player }) => (under(player, DungeonBane.COMRADES_AID) ? true : undefined));

// ------------------------------------------------------------------------------------------------ Tränke
const SOUR = ["slowness", "weakness", "nausea", "blindness", "poison", "hunger", "levitation", "speed", "strength", "regeneration", "jump_boost", "fire_resistance", "invisibility", "night_vision", "water_breathing", "glowing"];
const HARM = new Set(SOUR.slice(0, 7)), plain = id => id.replace("minecraft:", "");
const isPotion = stack => stack?.typeId === "minecraft:potion" || /potion$/.test(stack?.typeId ?? "") || !!stack?.getComponent(ItemComponentTypes.Potion);
/** Was er trank, hat gerade gewirkt: `before` sind die Wirkungen davor (Name -> Dauer). */
export function drank(player, before) {
  const visit = visitOf(player);
  if (!visit) return;
  const fresh = player.getEffects().filter(e => (before.get(plain(e.typeId)) ?? 0) < e.duration - 5);
  // Saure Tränke: Jeder zweite tut etwas anderes, als auf der Flasche steht
  if (under(player, DungeonBane.SOUR_POTIONS) && Math.random() < (visit.weak ? 0.25 : 0.5)) {
    for (const { typeId, duration } of fresh) {
      const old = plain(typeId);
      player.removeEffect(typeId);
      let other = SOUR[Math.floor(Math.random() * SOUR.length)];
      if (other === old) other = SOUR[(SOUR.indexOf(other) + 1) % SOUR.length];
      // (was schadet, schadet nicht lange – ein saurer Trank soll ärgern, nicht töten)
      apply(player, other, Math.max(60, HARM.has(other) ? Math.min(duration, 200) : duration), 0);
    }
    const life = player.getComponent("minecraft:health");
    if (!fresh.length && visit.memo.life !== undefined && life.currentValue > visit.memo.life) hurt(player, Math.min(8, life.currentValue - visit.memo.life + 4), undefined, "magic");
    else if (!fresh.length) heal(player, 4);
    sound(player.dimension, "WITCH_DRINK", player.location, { volume: 0.8, pitch: 0.6 });
    hint(player, "§2", "sour_potion");
    return;
  }
  // Schale Tränke: halb so stark, halb so lang
  if (under(player, DungeonBane.SPOILED_POTIONS)) {
    for (const { typeId, duration, amplifier } of fresh) {
      if (HARM.has(plain(typeId)) || duration < 20) continue;
      player.removeEffect(typeId);
      player.addEffect(typeId, Math.max(20, duration >> 1), { amplifier: Math.max(0, amplifier - 1) });
    }
  }
}
world.afterEvents.itemStartUse.subscribe(guard("Trank", ({ source: player, itemStack }) => {
  const visit = visitOf(player);
  if (!visit || !isPotion(itemStack)) return;
  visit.memo.potion = new Map(player.getEffects().map(e => [plain(e.typeId), e.duration]));
  visit.memo.life = player.getComponent("minecraft:health").currentValue;
}));
world.afterEvents.itemCompleteUse.subscribe(guard("Getrunken", ({ source: player, itemStack }) => {
  const before = visitOf(player)?.memo.potion;
  if (!before || !isPotion(itemStack)) return;
  delete visitOf(player).memo.potion;
  later(2, () => player.isValid && drank(player, before), "Getrunken");
}));

// ------------------------------------------------------------------------------------------------ Stumme Glocken
const BELLS = /soul_chime$|dragon_horn$|tide_horn$|goat_horn$|war_horn$/;
function mute(player, stack) {
  if (!stack || !BELLS.test(stack.typeId) || !under(player, DungeonBane.MUTE_BELLS)) return undefined;
  system.run(() => {
    if (!player.isValid) return;
    sound(player.dimension, "STONE_HIT", player.location, { volume: 0.8, pitch: 0.5 });
    hint(player, "§7", "mute_bells");
  });
  return true;
}
world.beforeEvents.itemUse.subscribe(guard("Fluch: Benutzen", event => {
  if (mute(event.source, event.itemStack)) event.cancel = true;
}));
answer("no_use", ({ player, stack }) => mute(player, stack));

// ------------------------------------------------------------------------------------------------ Zeit
/** So oft springt die Zeit zurück, und so viele Sekunden weit. */
const LOOP = 2400, BACK = 20;
/** Merkt sich je Sekunde, wo jemand stand; gibt die Stelle von vor zwanzig Sekunden zurück, wenn es so weit ist. */
export function trace(memo, player) {
  const now = system.currentTick, trail = (memo.loop ??= []);
  if (now - (memo.looped ?? -20) < 20) return;
  memo.looped = now;
  trail.push(player.location);
  if (trail.length > BACK + 1) trail.shift();
}
export function rewind(player, memo, key) {
  const [to] = memo.loop ?? [];
  if (!to || memo.loop.length < BACK) return false;
  particle(player.dimension, "reverse_portal", { ...player.location, y: player.location.y + 1 }, { count: 40, spread: { x: 0.3, y: 0.8, z: 0.3 }, speed: 0.1 });
  player.teleport(to, { keepVelocity: false });
  sound(player.dimension, "ENDERMAN_TELEPORT", to, { volume: 0.8, pitch: 0.5 });
  hint(player, "§d", key);
  memo.loop = [];
  return true;
}
bane("TIME_LOOP", { tick({ player, memo, since }) {
  trace(memo, player);
  memo.leaps ??= since + LOOP;
  if (system.currentTick < memo.leaps || !player.isOnGround) return;
  if (rewind(player, memo, "time_loop")) memo.leaps = system.currentTick + LOOP;
} });

