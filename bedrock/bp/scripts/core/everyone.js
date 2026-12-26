// Alle Spieler der Welt. Viele Themen fragen jeden Tick danach, und jede Frage ans Spiel kostet – hier wird sie nur einmal je Tick gestellt.
// Die Liste gehört allen: nicht verändern (sortieren nur eine Kopie). Wer gerade geht, steht nicht mehr darin.
import { system, world } from "@minecraft/server";

let players;
const leaving = new Set();
// Auch „welcher Tick ist es?“ ist eine Frage ans Spiel (gemessen: zusammen so teuer wie alles andere hier) – darum vergisst die Liste sich selbst
const forget = () => void (players = undefined);
system.runInterval(forget, 1);
for (const event of ["playerJoin", "playerSpawn"]) world.afterEvents[event].subscribe(forget);
// Zwischen dem Gehen und der Meldung davon ist der Spieler schon fort: Wer ihn dann noch in der Liste fände, stolperte („Entity being invalid“)
world.beforeEvents.playerLeave.subscribe(({ player: { id } }) => {
  leaving.add(id);
  forget();
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  leaving.delete(playerId);
  forget();
});

export function everyone() {
  players ??= leaving.size ? world.getAllPlayers().filter(p => p.isValid && !leaving.has(p.id)) : world.getAllPlayers();
  return players;
}
/** Dieselben in einer Welt („minecraft:overworld“, „kingdomsatwar:the_void“ …). */
export const everyoneIn = dimension => everyone().filter(p => p.isValid && p.dimension.id === dimension);
