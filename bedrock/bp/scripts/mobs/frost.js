// Kälte: Java zählt mit, wie durchgefroren jemand ist. Bedrock verrät diesen Zähler nicht, darum läuft hier ein eigener – wer friert, wird langsamer, und wer
// durchgefroren ist, verliert dazu alle zwei Sekunden ein halbes Herz, bis er sich aufgewärmt hat. Leder, Werwolfspelz und Eisschuppen halten warm.
import { system, world } from "@minecraft/server";
import { effect } from "../core/combat.js";
import { every } from "../core/time.js";
import { sparks } from "./fx.js";

const LIMIT = 140, EVERY = 10;
/** Kennung -> { entity, cold, burns: brennt er schon?, own: welche Stufe „Langsam“ von hier ist, other: { level, until } die eines anderen } */
const cold = new Map();
const burning = entity => !!entity.getComponent("minecraft:onfire");

const warm = entity => ["Head", "Chest", "Legs", "Feet"].some(slot => /leather_|werewolf|ice_dragon_scale/.test(entity.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId ?? ""));

/** Wem Kälte nichts anhaben kann (Java: canFreeze; gegen Pulverschnee feit sie der Generator, tools/kaw/entity_minds.py). */
const HARDY = /:(?:yeti|snow_leopard|mammoth|ice_spider|frost_tortoise|frost_spirit|rime_wolf|glaciara|nyxar|shattered_king|crypt_king|bear|polar_bear|stray|snow_golem|wither)$/;
/** Kühlt jemanden um so viele Ticks aus; `over`: So weit über das Durchgefrorene hinaus geht es höchstens. */
export function chill(entity, ticks, over = 100) {
  if (!entity?.isValid || HARDY.test(entity.typeId) || (entity.typeId === "minecraft:player" && warm(entity))) return;
  const entry = cold.get(entity.id) ?? { entity, cold: 0, burns: burning(entity) };
  entry.cold = Math.max(entry.cold, Math.min(LIMIT + over, entry.cold + ticks));
  cold.set(entity.id, entry);
}
export const coldness = entity => (cold.get(entity?.id)?.cold ?? 0) / LIMIT;
/** Wie nach Javas `setTicksFrozen`: durchgefroren und so viele Ticks darüber hinaus (die taut er zuerst ab, zwei je Tick). */
export const freeze = (entity, over) => chill(entity, LIMIT + over, over);

const STEP = 0.15, WALK = 0.1;
/** So viel Tempo (Blöcke je Tick) nimmt die Kälte dem, der durchgefroren ist – einem Spieler die Hälfte, wer schneller ist, merkt weniger. */
const SLOWS = 0.05;
/** So lange hält die Stufe von hier; sie wird alle `EVERY` Ticks erneuert. */
const HOLDS = EVERY + 4;
/** Beides zusammen, Kälte und ein „Langsam“ von anderswo, als eine Stufe: Bedrock kennt je Wesen nur eine, und die höhere verdrängt die andere. */
function hobble(entity, entry) {
  const now = system.currentTick, seen = entity.getEffect("slowness");
  if (!seen) entry.other = undefined;
  else if (seen.amplifier + 1 !== entry.own || seen.duration > HOLDS) entry.other = { level: seen.amplifier + 1, until: now + seen.duration };
  const { other } = entry, legs = entity.typeId === "minecraft:player" ? WALK : entity.getComponent("minecraft:movement")?.defaultValue || 0.25;
  const from = other && other.until > now ? other.level : 0, share = SLOWS / legs * Math.min(1, entry.cold / LIMIT);
  const level = entry.cold > 0 ? Math.round((1 - (1 - Math.min(0.9, share)) * (1 - STEP * Math.min(6, from))) / STEP) : from;
  if (seen && seen.amplifier + 1 === entry.own && level < entry.own) entity.removeEffect("slowness");       // (eine schwächere nimmt das Spiel sonst nicht an)
  entry.own = level;
  if (level > 0) effect(entity, "slowness", entry.cold > 0 ? HOLDS : Math.max(1, other.until - now), level - 1, false);
}

every(EVERY, () => {
  for (const [id, entry] of cold) {
    const { entity } = entry;
    entry.cold -= 2 * EVERY;
    if (entity.isValid) {
      // Wer Feuer fängt, ist aufgetaut (Java: igniteForTicks)
      const burns = burning(entity);
      if (burns && !entry.burns) entry.cold = 0;
      entry.burns = burns;
      hobble(entity, entry);
    }
    if (!entity.isValid || entry.cold <= 0) {
      cold.delete(id);
      continue;
    }
    if (entry.cold < LIMIT) continue;
    const at = entity.location;
    sparks(entity.dimension, { ...at, y: at.y + 1 }, 0xdaf2ff, { count: 5, wide: 0.35, high: 0.6, life: 0.8 });
    if (system.currentTick % 40 < EVERY) entity.applyDamage(1, { cause: "freezing" });
  }
}, "Kälte");
// Wer stirbt, kommt mit warmen Gliedern wieder
world.afterEvents.entityDie.subscribe(({ deadEntity }) => cold.delete(deadEntity.id));
