// Die Reiche lernen aus ihren Kämpfen (Java: war/WarLessons, seit 2.0): Wer immer mit dem Bogen schießt, trifft beim nächsten Mal auf mehr Schilde und Reiter; wer sich hinter dem Schild
// versteckt, auf Berserker mit Äxten; wer mit Drachen kommt, auf Drachenjäger. Gemerkt wird je Spieler, wie die Krieger der Reiche gefallen sind – mit der Zeit verblasst es wieder.
import { book } from "../../core/store.js";
import { mountBelow } from "../../core/riding.js";
import { hasShield } from "../../mobs/shield.js";
import { kindOf, sideOf } from "../sides.js";
import { deaths } from "./warriors.js";

/** So viel zählt ein neuer Kampf gegen alles Frühere. */
const FORGET = 0.94, KEYS = ["arrows", "blades", "shield", "riding", "dragons", "magic"];
const store = book("kaw:lessons", () => ({}));
export const NONE = Object.freeze({ arrows: 0, blades: 0, shield: 0, riding: 0, dragons: 0, magic: 0 });
/** Wie ein Spieler kämpft: je Art, wie oft zuletzt (Anteile von 0 bis 1). */
export const lessonOf = player => store.data[player] ?? NONE;
export function learn(player, seen) {
  const before = lessonOf(player), after = {};
  for (const key of KEYS) after[key] = Math.round((before[key] * FORGET + (seen[key] ? 1 - FORGET : 0)) * 1000) / 1000;
  store.data[player] = after;
  store.touch();
}
/** Ein Krieger ist gefallen: Woran lag es? */
deaths.push((f, by, killer) => {
  if (by) {
    const cause = f.man?._dying?.cause ?? "entityAttack", arrows = cause === "projectile", blades = cause === "entityAttack", under = mountBelow(by), dragons = !!under && !!kindOf(under).dragon;
    return void learn(by.id, { arrows, blades, shield: hasShield(by), riding: !!under && !dragons, dragons, magic: !arrows && !blades });
  }
  const owner = killer?.isValid && kindOf(killer).dragon && sideOf(killer).lord;
  if (owner) learn(owner, { dragons: true });
});
