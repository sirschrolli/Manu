// Rechnet ein Minispiel Tick für Tick – und kann zurück. In Java läuft es auf dem eigenen Gerät: Was man drückt, wirkt im selben Augenblick. Hier kommt jeder Druck ein paar
// Ticks später an (über einen Realm drei bis fünf), und dass jemand hält oder losließ, wissen wir bei der Maus manchmal erst fünf Ticks danach (keys.js). Darum zählt eine
// Eingabe zu dem Augenblick, den der Spieler dabei SAH: Von dort an wird neu gerechnet, und das Bild gleitet dorthin, wo jetzt alles wäre. So schwingen Fangzone und Feuer
// genau wie in Java, gleich, wie weit jemand vom Server weg ist.
//
//   const track = rewind((state, tick, held, presses) => { … });   ändert `state` um einen Tick; `state` hat nur einfache Werte
//   track(state, input, shift);                                    ein Tick weiter; `shift`: so viele Ticks hinkt seine Hand dem Bild nach (play.js: `input.shift`)
import { clamp } from "../core/vec.js";

/** So viele Ticks geht es höchstens zurück. */
const LONG = 24;

export function rewind(run) {
  const saved = [], held = [], presses = [];
  let now = -1, down = false;
  return (state, input, shift = 0) => {
    now++;
    held[now % LONG] = down;
    presses[now % LONG] = 0;
    const oldest = Math.max(0, now - LONG + 1);
    let from = now;
    const spot = ago => {
      const at = clamp(now - ago - shift, oldest, now);
      from = Math.min(from, at);
      return at;
    };
    for (const change of input.changes) for (let i = spot(change.ago); i <= now; i++) held[i % LONG] = change.held;
    for (const ago of input.presses) presses[spot(ago) % LONG]++;
    down = input.held;
    if (from < now) Object.assign(state, saved[from % LONG]);
    for (let i = from; i <= now; i++) {
      saved[i % LONG] = { ...state };
      run(state, i, held[i % LONG], presses[i % LONG]);
    }
  };
}
