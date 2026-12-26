// Was ein Reiter gerade drückt: Springen, Ducken, Laufrichtung – auf Tastatur, Controller und Handy dasselbe. Simulierte Spieler haben keine
// Tasten; Proben geben die Eingabe mit `pretend` vor.
import { ButtonState, InputButton, InputMode, world } from "@minecraft/server";

const pretended = new Map();
/** `pretend(player, { jump: true })` – nur für Proben; ohne zweites Argument gilt wieder die echte Eingabe. */
export const pretend = (player, keys) => void (keys ? pretended.set(player.id, keys) : pretended.delete(player.id));

const held = (info, button) => info.getButtonState(button) === ButtonState.Pressed;

/** { jump, sneak, forward (−1 … 1), strafe (−1 … 1) } */
export function keys(player) {
  const fake = pretended.get(player.id);
  if (fake) return { jump: false, sneak: false, forward: 0, strafe: 0, ...fake };
  try {
    const info = player.inputInfo, move = info.getMovementVector();
    return { jump: held(info, InputButton.Jump), sneak: held(info, InputButton.Sneak), forward: move.y, strafe: move.x };
  } catch {
    return { jump: false, sneak: false, forward: 0, strafe: 0 };          // lädt noch
  }
}

/** Spielt er gerade auf einem Bildschirm zum Antippen? Dort gibt es keinen Knopf fürs Zuschlagen, solange man reitet. */
export function touches(player) {
  const fake = pretended.get(player.id);
  try {
    return fake ? !!fake.touch : player.inputInfo.lastInputModeUsed === InputMode.Touch;
  } catch {
    return false;
  }
}

const listeners = [];
/** `fn(player, "jump" | "sneak")` bei jedem Drücken. */
export const onPress = fn => void listeners.push(fn);
export const press = (player, name) => listeners.forEach(fn => fn(player, name));
world.afterEvents.playerButtonInput.subscribe(({ player, button, newButtonState }) => {
  if (newButtonState === ButtonState.Pressed && player.isValid) press(player, button === InputButton.Jump ? "jump" : "sneak");
});
world.afterEvents.playerLeave.subscribe(event => pretended.delete(event.playerId));
