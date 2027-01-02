// Der Arm schwingt auch beim Benutzen. In Java holt er aus, sobald man ein Horn bläst, einen Kristall zerdrückt oder die Kunst einer Waffe auslöst; Bedrock
// schwingt ihn nur beim Schlagen und Abbauen – die Peitsche knallte, ohne dass sich die Hand rührte. Deshalb spielt ihn ein Script ab, sobald die Wirkung da
// ist (die Bewegung rechnet tools/kaw/swing.py, `used`). Wer gerade ohnehin ausholt, schwingt nicht doppelt.
import { system, world } from "@minecraft/server";
import { guard } from "./time.js";

const PAUSE = 6;                                                          // so lange dauert ein Schwung (Ticks)
/** Spieler -> Tick, in dem sein Arm zuletzt ausholte. */
const swung = new Map();
world.afterEvents.playerSwingStart.subscribe(guard("Schwung", ({ player }) => void swung.set(player.id, system.currentTick)));
world.afterEvents.playerLeave.subscribe(({ playerId }) => swung.delete(playerId));

/** Lässt ihn einmal ausholen; gibt zurück, ob er es jetzt tut. */
export function wave(player) {
  if (!player?.isValid || system.currentTick - (swung.get(player.id) ?? -PAUSE) < PAUSE) return false;
  swung.set(player.id, system.currentTick);
  player.playAnimation("animation.kaw.arms.use", { controller: "kaw_arm_use", blendOutTime: 0 });
  return true;
}
/** Vor wie vielen Ticks er zuletzt ausholte (für die Proben). */
export const sinceWave = player => system.currentTick - (swung.get(player.id) ?? -Infinity);
