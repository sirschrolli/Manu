// Womit jemand gerade spielt: Tastatur und Maus, Finger oder Controller. Simulierte Spieler haben kein Gerät; Proben geben es mit `pretendDevice` vor.
import { InputMode } from "@minecraft/server";

const pretended = new Map();
/** `pretendDevice(player, "KeyboardAndMouse")` – nur für Proben; ohne zweites Argument gilt wieder das echte Gerät. */
export const pretendDevice = (player, mode) => void (mode ? pretended.set(player.id, mode) : pretended.delete(player.id));
export const pretends = player => pretended.has(player.id);

function mode(player) {
  try {
    return pretended.get(player.id) ?? player.inputInfo.lastInputModeUsed;
  } catch {
    return undefined;                                                                 // lädt noch
  }
}
export const onKeyboard = player => mode(player) === InputMode.KeyboardAndMouse;
export const onTouch = player => mode(player) === InputMode.Touch;
export const onGamepad = player => mode(player) === InputMode.Gamepad;
