// Die Marken im Fach (RuneClient und CurseClient der Java-Mod): Trägt ein Stück in der Schnellleiste eine Rune, steht sie oben links in seinem Fach; liegt ein Fluch darauf, flackert
// oben rechts eine violette Flamme. Gezeichnet in tools/kaw/mitte.py (`marks`). In Truhen und im Gepäck geht das nicht: Das Spiel müsste dafür die Beschreibung jedes Stücks in jedem
// Bild neu zusammensetzen (was das kostet, steht in tools/kaw/leiste.py unter „Der Name des Gegenstands“).
import { GameMode, world } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { single } from "../core/lore.js";
import { mark, marked } from "../core/screen.js";
import { every, guard, soon } from "../core/time.js";
import { isCursed, runeOf } from "./pieces.js";

const NAME = "Marken im Fach", CELLS = 9;
/** Rune -> ihr Bild (in der Reihenfolge von rune/Rune.java) */
const SIGN = { thurisaz: "a", kenaz: "b", isa: "c", ansuz: "d", berkano: "e", uruz: "f", ehwaz: "g", laguz: "h" };
/** Spieler -> je Fach zwei Zeichen: Rune und Fluch */
const bars = new Map();
const signs = stack => (single(stack) ? (SIGN[runeOf(stack)] ?? "0") + (isCursed(stack) ? 1 : 0) : "00");

function show(player, cells) {
  const none = cells.every(cell => cell === "00") || player.getGameMode() === GameMode.Spectator || ask("plain_screen", { player }, false);
  mark(player, "kaw:marken", none ? "" : `m${cells.some(cell => cell[1] === "1") ? 1 : 0}${cells.map(cell => cell[0]).join("")}${cells.map(cell => cell[1]).join("")}`);
}
/** Sieht alle neun Fächer durch: beim Betreten, wenn sich am Stück selbst etwas änderte, und ab und zu, falls ein Wechsel entging. */
function look(player) {
  const bag = player.isValid && player.getComponent("minecraft:inventory")?.container;
  if (!bag) return;
  const cells = Array.from({ length: CELLS }, (_, slot) => signs(bag.getItem(slot)));
  bars.set(player.id, cells);
  show(player, cells);
}
world.afterEvents.playerInventoryItemChange.subscribe(guard(NAME, ({ player, slot, itemStack }) => {
  const cells = slot < CELLS && bars.get(player.id), sign = cells && signs(itemStack);
  if (!cells || cells[slot] === sign) return;
  cells[slot] = sign;
  show(player, cells);
}));
for (const name of ["rune_set", "curse_lifted"]) on(name, ({ player }) => soon(() => look(player), NAME));
every(100, () => everyone().forEach(look), NAME);
// Wird er zum Zuschauer (im Dungeon gefallen), verschwindet die Schnellleiste – und mit ihr die Marken
every(20, () => everyone().forEach(player => marked(player, "kaw:marken") && show(player, bars.get(player.id))), NAME);
world.afterEvents.playerLeave.subscribe(({ playerId }) => bars.delete(playerId));
