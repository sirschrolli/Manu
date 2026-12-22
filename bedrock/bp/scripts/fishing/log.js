// Das Fischbuch eines Spielers als Daten: jede gefangene Art mit Zahl und Rekord, was er schon gegessen hat, wie viele Schätze.
import { playerBook } from "../core/store.js";

const logs = playerBook("kaw:fishlog", () => ({ fish: {}, eaten: {}, treasures: 0, total: 0 }));
export const logOf = player => logs.of(player);
export const has = (player, id) => !!logs.of(player).fish[id];

/** Trägt einen Fang ein: 2 neue Art, 1 neuer Rekord, 0 sonst. */
export function record(player, id, cm) {
  const log = logs.of(player), old = log.fish[id];
  log.fish[id] = old ? [old[0] + 1, Math.max(old[1], cm)] : [1, cm];
  log.total++;
  logs.touch(player);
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
