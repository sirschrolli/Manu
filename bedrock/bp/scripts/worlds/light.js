// Ewiges Abendlicht: Im Feenreich und hinter den Spiegeln steht in Java die Zeit still, es ist dort immer gleich hell. Bedrock lässt in jeder eigenen Welt die Tageszeit der Oberwelt
// laufen – die halbe Zeit läge das Feenreich in schwarzer Nacht. Darum bekommt, wer dort unter freiem Himmel ist, von der Dämmerung bis zum Morgen Nachtsicht: Sie zieht Land, Dunst und
// Himmel auf ihre volle Helligkeit (core/dark.js), und beide Welten sehen nachts aus wie am Tag. Sie beginnt, solange es noch hell ist, darum sieht man keinen Wechsel; in Höhlen
// und Häusern bleibt es dunkel, wie es sich gehört. Nur diese beiden Welten: Der fast schwarze Himmel von Schattenwelt, Leere und Abgrund würde dabei grellbunt.
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";

const EVER = new Set(["kingdomsatwar:fae_realm", "kingdomsatwar:mirror_realm"]);
/** Von wann bis wann (Tageszeit): Um 12200 steht das Himmelslicht noch bei 14, um 23800 wieder */
const FROM = 12200, UNTIL = 23800;
/** So lange (Ticks) reicht ein Stück; erneuert wird es lange, bevor es zu flackern beginnt (unter 200) */
const PIECE = 320, RENEW = 260;
/** Wem wir sie gegeben haben -> wie oft hintereinander kein Himmel über ihm war (an einer Tür soll nichts flackern) */
const lit = new Map();

/** Himmelslicht am Kopf: nachts im Freien 4, unter einem Dach oder im Berg weniger. undefined: nicht geladen */
function sky(player) {
  try {
    return player.dimension.getSkyLightLevel(player.getHeadLocation());
  } catch {
    return undefined;
  }
}
function off(player) {
  lit.delete(player.id);
  // (eine längere kommt von anderswoher, aus einem Trank etwa: Die bleibt)
  if ((player.getEffect("night_vision")?.duration ?? 999) <= PIECE) player.removeEffect("night_vision");
}
/** Auch für Proben: ein Rundgang */
export function shine(player, time = world.getTimeOfDay()) {
  const had = lit.has(player.id);
  if (!EVER.has(player.dimension.id) || time < FROM || time >= UNTIL) return void (had && off(player));
  const light = sky(player);
  if (light === undefined) return undefined;
  if (light < 3) {
    if (!had) return undefined;
    const times = lit.get(player.id) + 1;
    return times > 1 ? off(player) : void lit.set(player.id, times);
  }
  lit.set(player.id, 0);
  if ((player.getEffect("night_vision")?.duration ?? 0) < RENEW) player.addEffect("night_vision", PIECE, { showParticles: false });
  return true;
}
every(20, () => {
  for (const player of everyone()) if (player.isValid) shine(player);
}, "Ewiges Abendlicht");
world.afterEvents.playerLeave.subscribe(({ playerId }) => lit.delete(playerId));
