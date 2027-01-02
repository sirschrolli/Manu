// Zustände ohne Kringel: Bedrock malt die Teilchen eines Zustands beim Spieler selbst dicht vor die Kamera, handgroß und bunt – mit einem halben Dutzend
// Wirkungen aus Speisen, Rüstung und Talenten sieht er vor lauter Wirbeln die Welt nicht mehr (Film von der PS5, 24.12.2026). Was dieses Addon einem Spieler
// gibt, bleibt darum still, solange niemand ausdrücklich `showParticles: true` verlangt; welche Wirkung er hat, zeigen die Zeichen am Rand.
// Seit 1.0.11 gilt das auch für Tränke, Leuchtfeuer und Befehle: Kommt eine Wirkung nicht von hier, wird sie im selben Augenblick gegen dieselbe ohne Teilchen getauscht (Bild von der
// PS5, 27.12.2026: ein oranger Ring quer über den Bildschirm). Die Zustände von Monstern sind davon nicht berührt.
import { Player, system, world } from "@minecraft/server";

const give = Player.prototype.addEffect;
const plain = effect => (typeof effect === "string" ? effect : effect.getName()).replace("minecraft:", "").toLowerCase();
/** „Spieler|Wirkung“ -> in welchem Tick wir sie zuletzt still gegeben haben */
const ours = new Map();
Player.prototype.addEffect = function (effect, ticks, options) {
  ours.set(`${this.id}|${plain(effect)}`, system.currentTick);
  return give.call(this, effect, ticks, { showParticles: false, ...options });
};

/** Wird gerade nur getauscht? Dann rechnet niemand an Dauer oder Stufe herum (hero/rules/hardness.js: Flaschen wirken kürzer) */
export const swap = { on: false };
/** Was sich gefahrlos tauschen lässt. (Extraherzen nicht: Fallen sie einen Augenblick fort, ist das Leben darin verloren. Omen und Dorfheld gehören zu Überfällen.) */
const SWAPS = new Set(("speed slowness haste mining_fatigue strength jump_boost nausea regeneration resistance fire_resistance water_breathing invisibility blindness night_vision hunger weakness poison "
  + "wither absorption fatal_poison conduit_power slow_falling levitation darkness").split(" ")), LONGEST = 2e7, AGAIN = 120;
/** „Spieler|Wirkung“ -> { tick, amplifier }: Ein Leuchtfeuer erneuert seine alle vier Sekunden, die bleibt nach dem ersten Mal in Ruhe */
const seen = new Map();
world.afterEvents.effectAdd.subscribe(({ entity, effect }) => {
  if (!entity?.isValid || entity.typeId !== "minecraft:player" || !effect?.isValid) return;
  const id = plain(effect.typeId), key = `${entity.id}|${id}`, now = system.currentTick;
  if (!SWAPS.has(id) || now - (ours.get(key) ?? -9) < 3) return;
  const { duration, amplifier } = effect, before = seen.get(key);
  seen.set(key, { tick: now, amplifier });
  if (before?.amplifier === amplifier && now - before.tick < AGAIN) return;
  swap.on = true;
  try {
    entity.removeEffect(id);
    // (ohne Ende heißt im Befehl −1; das nimmt `addEffect` nicht, elf Tage Spielzeit schon)
    entity.addEffect(id, duration < 0 ? LONGEST : Math.max(1, duration), { amplifier });
  } catch {
    // (fort, ehe er sie hatte)
  } finally {
    swap.on = false;
  }
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  for (const known of [ours, seen]) for (const key of known.keys()) if (key.startsWith(`${playerId}|`)) known.delete(key);
});
