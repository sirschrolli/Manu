// Die große Karte eines Bosses über der Bildmitte: sein Name in Zierschrift, darunter der Beiname (tools/kaw/bosscard.py). Sie ersetzt den gewöhnlichen Titel, wenn
// er erwacht oder eine neue Gestalt zeigt, und reist auf eigenen Stellen mit den Bossleisten (gauge.js).
//
//   title(player, name, beiname, { fadeIn, stay, fadeOut, draw: bossCard("anni2") })      wo sie nicht geht, erscheint der Titel
import { ask } from "../../core/bus.js";
import { nudge } from "../../core/screen.js";
import { every, now } from "../../core/time.js";
import { BARS, NO_CARD } from "../../data/bars.js";

/** Vorab lädt das Gerät ihr Bild; dann kommt sie, steht und geht (Ticks; Auftritt und Abgang so lang wie die Bewegungen in bosscard.py). */
const AHEAD = 10, ENTER = 14, LEAVE = 11, FAREWELL = 3;
/** Spieler -> { player, number, born, until: dann geht sie, sent: letzter Schritt, der hinausging, farewell } */
const shown = new Map();

const step = (own, t) => (t < own.born + AHEAD ? "v" : t < own.born + AHEAD + ENTER ? "i" : t < own.until ? "s" : t < own.until + LEAVE ? "x" : "o");

export const bossCard = bar => (player, ticks) => {
  const entry = BARS[bar];
  if (!entry || ask("plain_screen", { player }, false)) return false;
  const born = now();
  shown.set(player.id, { player, number: `b${String(entry.id).padStart(2, "0")}`, born, until: born + AHEAD + Math.max(ENTER + 20, ticks - LEAVE), farewell: FAREWELL });
  nudge(player);
  return true;
};

/** Seine Stellen der Nachricht; undefined: Es gibt nichts zu sagen. `sending`: Sie geht gerade hinaus. */
export function cardOf(player, t, sending = false) {
  const own = shown.get(player.id);
  if (!own) return undefined;
  const at = step(own, t);
  if (sending) {
    own.sent = at;
    if (at === "o" && --own.farewell <= 0) shown.delete(player.id);
  }
  return at === "o" ? NO_CARD : own.number + at;
}

every(2, () => {
  const t = now();
  for (const [id, own] of shown) {
    if (!own.player.isValid) shown.delete(id);
    else if (step(own, t) !== own.sent || own.sent === "o") nudge(own.player);
  }
}, "Bosskarte");
