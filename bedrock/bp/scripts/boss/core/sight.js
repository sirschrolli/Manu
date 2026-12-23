// Die Warnanzeige der Himmelswacht (SkyWardHud in Java): Nimmt ein Boss den Spieler ins Visier, ziehen sich vier Winkel um das Fadenkreuz zusammen, darunter
// steht „IM VISIER – Jetzt landen!“, und vom Bildrand glimmt die Farbe des Bosses. Jagt der Bannpfeil heran, zeigt ein Pfeil, woher er kommt, und darunter
// steht die Entfernung. Gezeichnet wird das in rp/ui/kaw_bosse.json (tools/kaw/skyward.py).
//
//   aimed(player, "§6", 0.4)        so weit ist das Siegel geladen (0 bis 1)
//   hunted(player, "§6", at)        der Bannpfeil ist gerade bei `at`
//
// Beides alle paar Ticks wiederholen – bleibt es aus, verschwindet die Anzeige von selbst.
import { mark, unmark } from "../../core/screen.js";
import { t } from "../../core/text.js";
import { every } from "../../core/time.js";

/** Winkel oben links, oben rechts, unten links, unten rechts; acht Pfeile im Uhrzeigersinn; ein Zeichen, das man nicht sieht (font/glyph_E4.png). */
const CORNERS = "\ue400\ue401\ue402\ue403", ARROWS = "\ue410\ue411\ue412\ue413\ue414\ue415\ue416\ue417", BLANK = "\ue4ff";
/** Zeilen und Leerzeichen zwischen den Winkeln: So ziehen sie sich zu. */
const CLOSING = [[8, 16], [8, 16], [7, 14], [6, 11], [5, 9], [4, 6], [3, 4]];
/** Spieler -> { player, left: so viele Prüfungen lang bleibt die Anzeige noch } */
const shown = new Map();

function show(player, color, corners, arrow, ...words) {
  if (!shown.has(player.id)) mark(player, "kaw:bossE", color[1]);
  shown.set(player.id, { player, left: 2 });
  const [rows, gap] = CLOSING[corners], space = " ".repeat(gap);
  mark(player, "kaw:bossV", `${color}${CORNERS[0]}${space}${CORNERS[1]}${"\n".repeat(rows - 1)}${color}${CORNERS[2]}${space}${CORNERS[3]}`);
  mark(player, "kaw:bossP", arrow);
  mark(player, "kaw:bossW", words);
}

export const aimed = (player, color, share) =>
  show(player, color, Math.min(CLOSING.length - 1, Math.round(share * share * (CLOSING.length - 1))), "", color, t("hud.kingdomsatwar.sky_ward.locked"), "\n§f", t("hud.kingdomsatwar.sky_ward.land"));

export function hunted(player, color, at) {
  const eye = player.getHeadLocation(), d = { x: at.x - eye.x, y: at.y - eye.y, z: at.z - eye.z }, distance = Math.round(Math.hypot(d.x, d.y, d.z));
  show(player, color, CLOSING.length - 1, pointer(octant(player.getViewDirection(), d), color), color, t("hud.kingdomsatwar.sky_ward.incoming"), "\n§f", t("hud.kingdomsatwar.sky_ward.distance", distance));
}

/** Woher etwas kommt, vom Blick aus: 0 oben (oder genau voraus), 2 rechts, 4 unten (hinter einem), 6 links. */
export function octant(view, d) {
  const flat = Math.hypot(view.x, view.z) || 1e-3, right = { x: -view.z / flat, z: view.x / flat };
  const x = d.x * right.x + d.z * right.z, ahead = d.x * view.x + d.y * view.y + d.z * view.z;
  const y = d.y * flat - view.y * (d.x * view.x + d.z * view.z) / flat;
  if (ahead > 0 && x * x + y * y < ahead * ahead * 0.004) return 0;
  return (Math.round(Math.atan2(x, ahead >= 0 ? y : -Math.hypot(y, ahead)) / (Math.PI / 4)) + 8) % 8;
}
/** Der Pfeil an seinem Platz im Ring um das Fadenkreuz: drei Zeilen, mit Leerzeichen nach links oder rechts gerückt. */
function pointer(i, color) {
  const row = i === 0 || i === 1 || i === 7 ? 0 : i === 2 || i === 6 ? 1 : 2, gap = " ".repeat(row === 1 ? 5 : 3), sign = color + ARROWS[i];
  const line = i % 4 === 0 ? sign : i < 4 ? BLANK + gap + sign : sign + gap + BLANK;
  return [0, 1, 2].map(n => (n === row ? line : " ")).join("\n");
}

/** Räumt die Anzeige ab. */
export function clearSight(player) {
  if (!shown.delete(player.id) || !player.isValid) return;
  for (const [name, content] of [["kaw:bossE", "aus"], ["kaw:bossV", ""], ["kaw:bossP", ""], ["kaw:bossW", ""]]) {
    unmark(player, name);
    mark(player, name, content, { once: true, first: true });
  }
}
every(10, () => {
  for (const [id, own] of shown) {
    if (!own.player.isValid) shown.delete(id);
    else if (--own.left < 0) clearSight(own.player);
  }
}, "Visier");
