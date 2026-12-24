// Was sich ein Spieler im Fenster des Helden einstellt. Unbekanntes und Fehlendes hat hier seinen Standard.
import { onKeyboard, onTouch } from "../core/device.js";
import { join, t } from "../core/text.js";
import { hero, save } from "./state.js";

export const DEFAULTS = {
  /** Heldenleiste: "bar" (neben oder über der Schnellleiste), "line" (eine Textzeile), "off" */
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

/** Was sich nach dem Gerät richtet, solange er nichts anderes gewählt hat. Talentbaum und Zubehör als Listen (`plain`): Auf einem Handy mit großer
 *  Oberfläche wären die gezeichneten Fenster höher als der Bildschirm. */
const ADAPTED = { trigger, plain: player => hero(player).settings.plain ?? onTouch(player) };
export const setting = (player, name) => ADAPTED[name]?.(player) ?? hero(player).settings[name] ?? DEFAULTS[name];
export function set(player, name, value) {
  if (ADAPTED[name]?.(player) === value) return;                                       // nichts umgestellt: Der Standard darf dem Gerät weiter folgen
  if (name === "trigger") name = "press";
  hero(player).settings[name] = value;
  save(player);
}

/** Der erste Knopf jedes gezeichneten Fensters. In der Zeichnung hat er keinen Platz; zu sehen ist er nur als Liste, wenn ein Gerät die Zeichnung nicht kennt
 *  (ein älteres Ressourcenpaket) – dann stellt er auf die einfachen Fenster um. */
export const plainly = (player, again) => ({ text: join(t("kaw.hero.plain"), "\n", t("kaw.hero.plain.why")), run: () => (set(player, "plain", true), again()) });

/** Was andere Themen im Fenster „Einstellungen“ beisteuern: { field(player): ein Feld wie in core/menu.js form, set(player, wert) } */
export const OPTIONS = [];

export const BOOK = "kingdomsatwar:chronicle";
/** Die Zahl (1 bis 9), auf der seine Chronik liegt – oder `undefined`, wenn sie nicht in der Schnellleiste ist. */
export function bookKey(player) {
  const bag = player.getComponent("minecraft:inventory")?.container;
  for (let slot = 0; bag && slot < 9; slot++) if (bag.getItem(slot)?.typeId === BOOK) return slot + 1;
  return undefined;
}
