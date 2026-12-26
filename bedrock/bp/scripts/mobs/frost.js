// Kälte: Java zählt mit, wie durchgefroren jemand ist. Bedrock verrät diesen Zähler nicht, darum läuft hier ein eigener – wer genug davon
// abbekommt, friert: alle zwei Sekunden ein Herz weniger, bis er sich aufgewärmt hat. Leder, Werwolfspelz und Eisschuppen halten warm.
import { system } from "@minecraft/server";
import { effect } from "../core/combat.js";
import { every } from "../core/time.js";
import { sparks } from "./fx.js";

const LIMIT = 140;
/** Kennung -> { entity, cold, at } */
const cold = new Map();

const warm = entity => ["Head", "Chest", "Legs", "Feet"].some(slot => /leather_|werewolf|ice_dragon_scale/.test(entity.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId ?? ""));

/** Wem Kälte nichts anhaben kann (Java: canFreeze; gegen Pulverschnee feit sie der Generator, tools/kaw/entity_minds.py). */
const HARDY = /:(?:yeti|snow_leopard|mammoth|ice_spider|frost_tortoise|frost_spirit|rime_wolf|glaciara|nyxar|shattered_king|crypt_king|bear|polar_bear|stray|snow_golem|wither)$/;
/** Kühlt jemanden um so viele Ticks aus; `over`: So weit über das Durchgefrorene hinaus geht es höchstens. */
export function chill(entity, ticks, over = 100) {
  if (!entity?.isValid || HARDY.test(entity.typeId) || (entity.typeId === "minecraft:player" && warm(entity))) return;
  const entry = cold.get(entity.id) ?? { entity, cold: 0 };
  entry.cold = Math.max(entry.cold, Math.min(LIMIT + over, entry.cold + ticks));
  cold.set(entity.id, entry);
}
export const coldness = entity => (cold.get(entity?.id)?.cold ?? 0) / LIMIT;

every(10, () => {
  for (const [id, entry] of cold) {
    const { entity } = entry;
    entry.cold -= 20;
    if (!entity.isValid || entry.cold <= 0) {
      cold.delete(id);
      continue;
    }
    if (entry.cold < LIMIT) continue;
    const at = entity.location;
    sparks(entity.dimension, { ...at, y: at.y + 1 }, 0xdaf2ff, { count: 5, wide: 0.35, high: 0.6, life: 0.8 });
    effect(entity, "slowness", 30, 0, false);
    if (system.currentTick % 40 < 10) entity.applyDamage(1, { cause: "freezing" });
  }
}, "Kälte");
