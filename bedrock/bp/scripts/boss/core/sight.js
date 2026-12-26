// Die Warnanzeige der Himmelswacht (SkyWardHud in Java): Nimmt ein Boss den Spieler ins Visier, ziehen sich vier Winkel um das Fadenkreuz zusammen, darunter
// steht „IM VISIER – Jetzt landen!“, und vom Bildrand glimmt die Farbe des Bosses. Jagt der Bannpfeil heran, zeigt ein Pfeil, woher er kommt, und darunter
// steht die Entfernung. Gemalt wird das in rp/ui/kaw_bosse.json (tools/kaw/skyward.py); es reist auf eigenen Stellen mit den Bossleisten (gauge.js).
//
//   aimed(player, "§6", 0.4)        so weit ist das Siegel geladen (0 bis 1)
//   hunted(player, "§6", at)        der Bannpfeil ist gerade bei `at`
//
// Beides alle paar Ticks wiederholen – bleibt es aus, verschwindet die Anzeige von selbst.
import { nudge } from "../../core/screen.js";
import { every } from "../../core/time.js";
import { LETTERS, NO_SIGHT } from "../../data/bars.js";

const STEPS = 16, FAREWELL = 3;
/** Spieler -> { player, text: seine Stellen, left: so viele Prüfungen lang bleibt sie noch, farewell: so oft wird danach noch „nichts“ geschickt } */
const shown = new Map();

function show(player, color, step, arrow, far) {
  const text = `f${color[1]}${LETTERS[step]}${arrow === undefined ? "o" : LETTERS[arrow]}m${String(Math.min(999, far)).padStart(3, "0")}`;
  if (shown.get(player.id)?.text !== text) nudge(player);
  shown.set(player.id, { player, text, left: 2, farewell: FAREWELL });
}

export const aimed = (player, color, share) => show(player, color, Math.max(0, Math.min(STEPS - 1, Math.round(share * (STEPS - 1)))), undefined, 0);

export function hunted(player, color, at) {
  const eye = player.getHeadLocation(), d = { x: at.x - eye.x, y: at.y - eye.y, z: at.z - eye.z };
  show(player, color, STEPS - 1, bearing(player.getViewDirection(), d), Math.round(Math.hypot(d.x, d.y, d.z)));
}

/** Seine Stellen der Nachricht; undefined: Es gibt nichts zu sagen. `sending`: Sie geht gerade hinaus. */
export function sight(player, sending = false) {
  const own = shown.get(player.id);
  if (!own) return undefined;
  if (sending && !own.text && --own.farewell <= 0) shown.delete(player.id);
  return own.text ?? NO_SIGHT;
}
/** Was er sieht (für Proben): undefined, „Winkel“ oder „Pfeil“. */
export const sighted = player => {
  const text = shown.get(player.id)?.text;
  return text && (text[3] === "o" ? "Winkel" : "Pfeil");
};

/** Woher etwas kommt, vom Blick aus, in Sechzehnteln: 0 oben (oder genau voraus), 4 rechts, 8 unten (hinter einem), 12 links. */
export function bearing(view, d) {
  const flat = Math.hypot(view.x, view.z) || 1e-3, right = { x: -view.z / flat, z: view.x / flat };
  const x = d.x * right.x + d.z * right.z, ahead = d.x * view.x + d.y * view.y + d.z * view.z;
  const y = d.y * flat - view.y * (d.x * view.x + d.z * view.z) / flat;
  if (ahead > 0 && x * x + y * y < ahead * ahead * 0.004) return 0;
  return (Math.round(Math.atan2(x, ahead >= 0 ? y : -Math.hypot(y, ahead)) / (Math.PI / 8)) + 16) % 16;
}

/** Räumt die Anzeige ab. */
export function clearSight(player) {
  const own = shown.get(player.id);
  if (own?.text === undefined) return;
  own.text = undefined;
  if (player.isValid) nudge(player);
}
every(10, () => {
  for (const [id, own] of shown) {
    if (!own.player.isValid) shown.delete(id);
    else if (own.text === undefined) nudge(own.player);
    else if (--own.left < 0) clearSight(own.player);
  }
}, "Visier");
