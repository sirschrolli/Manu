// Zustände ohne Kringel: Bedrock malt die Teilchen eines Zustands beim Spieler selbst dicht vor die Kamera, handgroß und bunt – mit einem halben Dutzend
// Wirkungen aus Speisen, Rüstung und Talenten sieht er vor lauter Wirbeln die Welt nicht mehr (Film von der PS5, 24.12.2026). Was dieses Addon einem Spieler
// gibt, bleibt darum still, solange niemand ausdrücklich `showParticles: true` verlangt; welche Wirkung er hat, zeigen die Zeichen am Rand. Tränke von
// Minecraft und die Zustände von Monstern sind davon nicht berührt.
import { Player } from "@minecraft/server";

const give = Player.prototype.addEffect;
Player.prototype.addEffect = function (effect, ticks, options) {
  return give.call(this, effect, ticks, { showParticles: false, ...options });
};
