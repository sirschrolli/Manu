// Das Fischbuch eines Spielers als Daten: jede gefangene Art mit Zahl und Rekord, was er schon gegessen hat, wie viele Schätze.
import { world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { playerBook } from "../core/store.js";
import { find, RARITIES } from "./kinds.js";

const logs = playerBook("kaw:fishlog", () => ({ fish: {}, eaten: {}, treasures: 0, total: 0 }));
export const logOf = player => logs.of(player);
export const has = (player, id) => !!logs.of(player).fish[id];

/** Trägt einen Fang ein: 2 neue Art, 1 neuer Rekord, 0 sonst. */
export function record(player, id, cm) {
  const log = logs.of(player), old = log.fish[id];
  log.fish[id] = old ? [old[0] + 1, Math.max(old[1], cm)] : [1, cm];
  log.total++;
  logs.touch(player);
  const sums = counted.get(player.id);
  if (sums) count(sums, id, cm, !old);
  return !old ? 2 : cm > old[1] ? 1 : 0;
}
export function treasure(player) {
  logs.of(player).treasures++;
  logs.touch(player);
}
export function tasted(player, id) {
  const log = logs.of(player);
  if (log.eaten[id]) return;
  log.eaten[id] = 1;
  logs.touch(player);
}
/** Merkt sich einen gewonnenen Wettbewerb; gibt zurück, in welchen Jahreszeiten er schon gewonnen hat (ein Bit je Jahreszeit). */
export function won(player, season) {
  const log = logs.of(player);
  log.won = (log.won ?? 0) | 1 << season;
  logs.touch(player);
  return log.won;
}

// ------------------------------------------------------------------------------------------- Zahlen für die Fortschritte
/** Spieler -> { species, best, "habitat/lava": 3, "chapter/sea": 9, "water/sea/minecraft:ocean": 2, "rarity/epic": 1 }; einmal ausgezählt, danach zählt jeder Fang mit. */
const counted = new Map();
function count(sums, id, best, fresh) {
  sums.best = Math.max(sums.best, best);
  const fish = fresh && find(id);
  if (!fish) return;
  sums.species++;
  for (const key of [`chapter/${fish.chapter}`, `water/${fish.chapter}/${fish.biome ?? "wide"}`, `rarity/${RARITIES[fish.rarity]}`, ...fish.habitats.map(name => `habitat/${name}`)]) sums[key] = (sums[key] ?? 0) + 1;
}
export function sumsOf(player) {
  let sums = counted.get(player.id);
  if (!sums) {
    counted.set(player.id, (sums = { species: 0, best: 0 }));
    for (const [id, [, best]] of Object.entries(logs.of(player).fish)) count(sums, id, best, true);
  }
  return sums;
}
answer("meter", ({ player, id }) => {
  if (!id.startsWith("fish_")) return undefined;
  const name = id.slice(5), log = logs.of(player);
  return name === "total" ? log.total : name === "treasures" ? log.treasures : sumsOf(player)[name] ?? 0;
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => counted.delete(playerId));
