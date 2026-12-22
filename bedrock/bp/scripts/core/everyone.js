// Alle Spieler der Welt. Viele Themen fragen jeden Tick danach, und jede Frage ans Spiel kostet – hier wird sie nur einmal je Tick gestellt.
// Die Liste gehört allen: nicht verändern (sortieren nur eine Kopie).
import { system, world } from "@minecraft/server";

let players;
// Auch „welcher Tick ist es?“ ist eine Frage ans Spiel (gemessen: zusammen so teuer wie alles andere hier) – darum vergisst die Liste sich selbst
const forget = () => void (players = undefined);
system.runInterval(forget, 1);
for (const event of ["playerJoin", "playerSpawn", "playerLeave"]) world.afterEvents[event].subscribe(forget);

export function everyone() {
  players ??= world.getAllPlayers();
  return players;
}
/** Dieselben in einer Welt („minecraft:overworld“, „kingdomsatwar:the_void“ …). */
export const everyoneIn = dimension => everyone().filter(p => p.isValid && p.dimension.id === dimension);
