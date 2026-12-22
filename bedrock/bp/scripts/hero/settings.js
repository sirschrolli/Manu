// Was sich ein Spieler im Fenster des Helden einstellt. Unbekanntes und Fehlendes hat hier seinen Standard.
import { hero, save } from "./state.js";

export const DEFAULTS = {
  /** Heldenleiste: "bar" (neben oder über der Schnellleiste), "line" (eine Textzeile), "off" */
  hud: "bar",
  /** Herzen und Rüstung in Schichten, wenn es sonst zu viele Reihen würden */
  hearts: true,
  /** Womit man die gewählte Fähigkeit einsetzt: "sneak2" (zweimal ducken), "sneak_jump" (geduckt springen), "menu" (nur aus dem Fenster) */
  trigger: "sneak2",
  /** Aura der Kronen */
  aura: true,
  /** geduckt mit leerer Hand auf ein Tier tippen: streicheln */
  pat: true,
};

export const setting = (player, name) => hero(player).settings[name] ?? DEFAULTS[name];
export function set(player, name, value) {
  hero(player).settings[name] = value;
  save(player);
}
