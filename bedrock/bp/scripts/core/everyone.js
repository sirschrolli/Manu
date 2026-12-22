// Alle Spieler der Welt. Viele Themen fragen jeden Tick danach, und jede Frage ans Spiel kostet – hier wird sie nur einmal je Tick gestellt.
// Die Liste gehört allen: nicht verändern (sortieren nur eine Kopie).
import { system, world } from "@minecraft/server";

let asked = -1;
let players = [];

export function everyone() {
  const now = system.currentTick;
  if (now !== asked) {
    asked = now;
    players = world.getAllPlayers();
  }
  return players;
}
/** Dieselben in einer Welt („minecraft:overworld“, „kingdomsatwar:the_void“ …). */
export const everyoneIn = dimension => everyone().filter(p => p.isValid && p.dimension.id === dimension);
