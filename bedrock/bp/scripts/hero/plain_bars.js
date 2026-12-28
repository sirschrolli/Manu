// Schlichte Leisten oben in der Mitte, wie Minecrafts eigene (ServerBossEvent in Java): Heerhaufen, Turnier, Angelwettbewerb. Bosse haben ihre gemalten (boss/core/gauge.js);
// steht so eine da, rutschen diese darunter. Gezeichnet werden sie von ui/kaw_mitte.json (tools/kaw/mitte.py, Fach „kaw:leiste“).
//
//   emit("plain_bar", { player, source: "wettbewerb", content: ["§b", t("…")], color: "blue", share: 0.4, notches: 10, order: 5 })
//   emit("plain_bar", { player, source: "wettbewerb" })                 nimmt sie wieder weg
//
// `color`: pink, blue, red, green, yellow, purple oder white; `notches`: 0, 6, 10, 12 oder 20 Teile; kleine `order` steht oben. Zwei haben Platz.
import { world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { gone, large, mark } from "../core/screen.js";
import { actionbar, join } from "../core/text.js";
import { every } from "../core/time.js";

const FIELD = "kaw:leiste", ROOM = 2, NONE = "0a01000";
/** Buchstabe je Farbe, Ziffer je Zahl der Kerben: dieselbe Reihenfolge wie TINTS und NOTCHES in tools/kaw/mitte.py. */
const TINTS = ["pink", "blue", "red", "green", "yellow", "purple", "white"], NOTCHES = [0, 6, 10, 12, 20];
/** Feiner als einen Bildpunkt braucht sie es nicht: So ändert sich nicht bei jeder Meldung etwas. */
const FINE = 182;

/** Spieler -> Map(Quelle -> { row: ihre Stellen, content, order }) */
const shown = new Map();
const letter = color => String.fromCharCode(97 + Math.max(0, TINTS.indexOf(color)));

function draw(player) {
  const bars = [...shown.get(player.id)?.values() ?? []].sort((a, b) => a.order - b.order).slice(0, ROOM);
  if (!bars.length || ask("plain_screen", { player }, false)) return mark(player, FIELD, "");
  mark(player, FIELD, [`l${large(player) ? 1 : 0}${Array.from({ length: ROOM }, (_, i) => bars[i]?.row ?? NONE).join("")}`, ...bars.flatMap(({ content }, i) => [i ? "\n§r" : "§r", content])]);
}

on("plain_bar", ({ player, source, content, color = "white", share = 1, notches = 0, order = 50 }) => {
  if (!player?.isValid) return;
  const own = shown.get(player.id) ?? new Map();
  if (content === undefined) {
    if (own.delete(source)) draw(player);
    return;
  }
  own.set(source, { row: `1${letter(color)}${Math.max(0, NOTCHES.indexOf(notches))}${gone(Math.round(share * FINE) / FINE)}`, content: Array.isArray(content) ? join(...content) : content, order });
  shown.set(player.id, own);
  draw(player);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => shown.delete(playerId));

// Nach einem Neuaufbau seines Bildschirms wiederholt core/screen.js alles von selbst. Wer die einfache Zeile gewählt hat, liest die oberste dort
every(40, () => {
  for (const id of shown.keys()) {
    const player = world.getEntity(id), bars = [...shown.get(id).values()];
    if (player && bars.length && ask("plain_screen", { player }, false)) actionbar(player, bars.sort((a, b) => a.order - b.order)[0].content);
  }
}, "Schlichte Leisten");
