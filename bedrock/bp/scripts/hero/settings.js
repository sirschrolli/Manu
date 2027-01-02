// Was sich ein Spieler rund um seinen Helden einstellt (Hauptmenü → Einstellungen, siehe options.js). Unbekanntes und Fehlendes hat hier seinen Standard.
import { answer } from "../core/bus.js";
import { onKeyboard, onTouch } from "../core/device.js";
import { option } from "../core/options.js";
import { hero, save } from "./state.js";

export const DEFAULTS = {
  /** Heldenanzeige: "bar" (wie in Java: oben links, sobald Erfahrung dazukommt), "always" (dort steht sie immer), "line" (eine Textzeile), "off" */
  hud: "bar",
  /** Herzen und Rüstung in Schichten, wenn es sonst zu viele Reihen würden */
  hearts: true,
  /** Die Zahl des Platzes, auf dem die Chronik liegt, öffnet das Hauptmenü (nur Tastatur, book_key.js) */
  book_key: true,
  /** Ein Emote öffnet das Hauptmenü */
  emote: false,
  /** Aura der Kronen */
  aura: true,
  /** geduckt mit leerer Hand auf ein Tier tippen: streicheln */
  pat: true,
};

/** Womit man die gewählte Fähigkeit einsetzt: "book" (Umschalt + Zahl der Chronik), "sneak2" (zweimal ducken), "sneak_jump" (geduckt springen), "menu". */
export const TRIGGERS = ["book", "sneak2", "sneak_jump", "menu"];
/**
 * Seine Wahl steht in `press`. Bis 1.0.2 hieß das Feld `trigger`, und das Fenster schrieb beim Speichern auch den Standard hinein: „sneak2“ ist dort also
 * keine Wahl. Wer nie etwas umgestellt hat, bekommt, was zu seinem Gerät passt – auf der Tastatur Tasten, die man sonst nicht braucht.
 */
function trigger(player) {
  const { press, trigger: old } = hero(player).settings;
  if (TRIGGERS.includes(press)) return press;
  if (old === "sneak_jump" || old === "menu") return old;
  return onKeyboard(player) ? "book" : "sneak2";
}

/** Die Fenster: "normal", "big", "huge" (gezeichnet, siehe look.js) oder "plain" (graue Listen). Bis 1.0.3 hieß es `plain` und war nur ja oder nein. */
export const WINDOWS = ["normal", "big", "huge", "plain"];
function windows(player) {
  const { windows: chosen, plain } = hero(player).settings;
  if (WINDOWS.includes(chosen)) return chosen;
  return plain ?? onTouch(player) ? "plain" : "normal";
}
answer("window_size", ({ player }) => hero(player).settings.windows);

/** Was sich nach dem Gerät richtet, solange er nichts anderes gewählt hat. */
const ADAPTED = { trigger, windows };
export const setting = (player, name) => ADAPTED[name]?.(player) ?? hero(player).settings[name] ?? DEFAULTS[name];
export function set(player, name, value) {
  if (name !== "windows" && ADAPTED[name]?.(player) === value) return;                 // nichts umgestellt: Der Standard darf dem Gerät weiter folgen
  if (name === "trigger") name = "press";
  hero(player).settings[name] = value;
  save(player);
}

/** Was andere Themen beisteuern: { field(player): ein Feld wie in core/menu.js form, set(player, wert) }. Es steht bei den Einstellungen unter „Minispiele“. */
export const OPTIONS = { push: entry => option(entry) };

export const BOOK = "kingdomsatwar:chronicle";
/** Die Zahl (1 bis 9), auf der seine Chronik liegt – oder `undefined`, wenn sie nicht in der Schnellleiste ist. */
export function bookKey(player) {
  const bag = player.getComponent("minecraft:inventory")?.container;
  for (let slot = 0; bag && slot < 9; slot++) if (bag.getItem(slot)?.typeId === BOOK) return slot + 1;
  return undefined;
}
