// Die Welt-Einstellungen der Java-Mod (ModServerConfig): Was für alle gilt, stellt um, wer die Welt leitet – oder wer allein in ihr spielt.
// Hauptmenü → Einstellungen → Welt. Ein Klick öffnet eine Seite mit der Erklärung aus Java und den Möglichkeiten.
//
//   const limit = worldOption("armyLimit", { order: 10, value: 32, choices: [8, 16, 32, 64] });          limit() -> 32 (`value`: die Vorgabe wie in Java)
//   worldOption("siegeBlockDamage", { order: 40, value: true, read: () => rules().blocks, write: setBlocks });      wer seinen Wert schon selbst speichert
//
// `name`: Name und Erklärung stehen unter `kingdomsatwar.configuration.<name>` und `….tooltip` (bei anderen `label` und `tip`).
import { leads } from "./admin.js";
import { everyone } from "./everyone.js";
import { option } from "./options.js";
import { book } from "./store.js";
import { t } from "./text.js";

/** Name -> was jemand umgestellt hat. Steht hier nichts, gilt die Vorgabe. */
const store = book("kaw:world_options", () => ({}));
/** Wer die Welt leitet oder allein darin spielt. */
export const mayRule = player => leads(player) || everyone().length < 2;

/** (Welche davon ins Paket kommen, steht in rp/texts/core.keys: Nicht alle Einstellungen der Java-Mod gibt es hier.) */
const NAMED = "kingdomsatwar.configuration.";
export function worldOption(name, { order = 50, value, choices, read, write, label = t(`${NAMED}${name}`), tip = t(`${NAMED}${name}.tooltip`) }) {
  const now = read ?? (() => store.data[name] ?? value), set = write ?? (chosen => {
    if (chosen === value) delete store.data[name];
    else store.data[name] = chosen;
    store.touch();
  });
  option({
    group: "world", order, set: (player, chosen) => mayRule(player) && set(chosen),
    field: player => (mayRule(player) ? { type: choices ? "numbers" : "toggle", label, tip, value: now(), values: choices, usual: value } : undefined),
  });
  return now;
}
