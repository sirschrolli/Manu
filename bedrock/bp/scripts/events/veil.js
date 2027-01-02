// Dunst und Schleier: Nebel (rp/fogs/ereignis_*.json) und die Tönung des ganzen Bilds (rp/ui/kaw_ereignisse.json), je Spieler. Mehrere Ereignisse
// dürfen sich überlagern; der Nebel mit der höchsten Zahl gewinnt, die Tönung ebenso.
//
//   fog(player, "sturm", "sandstorm_3", 50)      dieser Nebel gilt für ihn („sturm“ ist nur der Name der Quelle)
//   fog(player, "sturm")                         keiner mehr aus dieser Quelle
//   veil(player, "mond", "rot", 10)              Tönung „rot“;  veil(player, "mond") nimmt sie fort
//   shake(player, 0.4, 1.5)                      die Erde bebt (Stärke, Sekunden)
import { world } from "@minecraft/server";
import { mark } from "../core/screen.js";
import { guard } from "../core/time.js";

/** Spieler -> { fogs: Map(Quelle -> { id, order }), veils: Map(…), fog, veil } */
const views = new Map();
const view = player => {
  let found = views.get(player.id);
  if (!found) views.set(player.id, (found = { fogs: new Map(), veils: new Map(), fog: "", veil: "" }));
  return found;
};
const TAG = "kaw_ereignis";
const best = map => {
  let top;
  for (const entry of map.values()) if (!top || entry.order > top.order) top = entry;
  return top?.id ?? "";
};

export function fog(player, source, id, order = 10) {
  const own = view(player);
  if (id) own.fogs.set(source, { id, order });
  else own.fogs.delete(source);
  const wanted = best(own.fogs);
  if (wanted === own.fog) return;
  own.fog = wanted;
  try {
    player.fogSettings.remove(TAG);
    if (wanted) player.fogSettings.push(`kingdomsatwar:event_${wanted}`, TAG);
  } catch {
    own.fog = "";
  }
}
/** Welcher Nebel gerade gilt („“: keiner). */
export const fogOf = player => view(player).fog;

export function veil(player, source, id, order = 10) {
  const own = view(player);
  if (id) own.veils.set(source, { id, order });
  else own.veils.delete(source);
  const wanted = best(own.veils);
  if (wanted === own.veil) return;
  own.veil = wanted;
  mark(player, "kaw:evS", wanted || "aus");
}
export const veilOf = player => view(player).veil;

export function shake(player, strength, seconds = 1) {
  try {
    player.camera.addShake({ intensity: Math.max(0.02, Math.min(4, strength)), duration: seconds, type: "Rotational" });
  } catch {
    // ohne Kamera (simulierte Spieler)
  }
}

/** Blendet das Bild kurz zu: Farbe { red, green, blue }, Sekunden für Zu, Halten, Auf. */
export function blink(player, fadeColor, fadeInTime = 0.5, holdTime = 0.2, fadeOutTime = 0.8) {
  try {
    player.camera.fade({ fadeColor, fadeTime: { fadeInTime, holdTime, fadeOutTime } });
  } catch {
    // ohne Kamera
  }
}

world.afterEvents.playerLeave.subscribe(event => views.delete(event.playerId));
// Nebel und Tönung überstehen Tod und Weltwechsel nicht sicher: danach neu setzen
world.afterEvents.playerSpawn.subscribe(guard("Dunst", ({ player, initialSpawn }) => {
  // (Der Stapel übersteht das Verlassen der Welt, unsere Liste nicht: Wer mitten im Sandsturm ging, stünde beim nächsten Mal bei klarem Himmel weiter darin)
  if (initialSpawn) player.fogSettings.remove(TAG);
  const own = views.get(player.id);
  if (!own) return;
  own.fog = own.veil = "";
  for (const [source, { id, order }] of own.fogs) fog(player, source, id, order);
  for (const [source, { id, order }] of own.veils) veil(player, source, id, order);
}));
