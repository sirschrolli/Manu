// Namen zum Anzeigen: Wirkungen, Zeiten, römische Zahlen.
import { join, t } from "../core/text.js";

const VANILLA = {
  absorption: "absorption", blindness: "blindness", conduit_power: "conduitPower", nausea: "confusion", strength: "damageBoost", mining_fatigue: "digSlowDown", haste: "digSpeed",
  fire_resistance: "fireResistance", instant_health: "heal", health_boost: "healthBoost", hunger: "hunger", infested: "infested", invisibility: "invisibility", jump_boost: "jump",
  levitation: "levitation", slowness: "moveSlowdown", slow_falling: "slowFalling", speed: "moveSpeed", night_vision: "nightVision", oozing: "oozing", poison: "poison",
  regeneration: "regeneration", resistance: "resistance", saturation: "saturation", water_breathing: "waterBreathing", weakness: "weakness", weaving: "weaving",
  wind_charged: "windCharged", wither: "wither", dolphins_grace: "conduitPower",
};
const ROMAN = ["", "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"];
export const roman = n => ROMAN[n] ?? String(n);

export function effectName(id) {
  const plain = id.replace(/^(minecraft|kingdomsatwar):/, "");
  return VANILLA[plain] ? t(`potion.${VANILLA[plain]}`) : plain === "darkness" ? t("effect.darkness") : t(`effect.kingdomsatwar.${plain}`);
}

export const clock = ticks => `${Math.floor(ticks / 1200)}:${String(Math.floor(ticks / 20) % 60).padStart(2, "0")}`;

/** „Stärke II (1:00)“ */
export const effectText = ([id, ticks, amplifier = 0]) => join(effectName(id), amplifier ? ` ${roman(amplifier + 1)}` : "", ticks > 1 ? ` (${clock(ticks)})` : "");

/** Eine Aufzählung mit Kommas aus mehreren Textstücken. */
export const commas = parts => join(...parts.flatMap((part, i) => (i ? [", ", part] : [part])));
