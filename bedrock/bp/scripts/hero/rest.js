// Was ruht und was gerade anhält – nur im Speicher, bis zum Neuladen (was darüber hinaus ruhen soll, steht mit `gameTime()` beim Helden).
//   rest(player, "chain", 30)      ab jetzt 30 Ticks      ready(player, "chain")  vorbei?      lasts(player, "counter")  hält noch an?
import { system } from "@minecraft/server";
import { every } from "../core/time.js";

const until = new Map();
const key = (who, what) => `${typeof who === "string" ? who : who.id}|${what}`;
export const rest = (who, what, ticks) => void until.set(key(who, what), system.currentTick + ticks);
/** Wie lange noch (Ticks); fast immer 0, und dann ohne eine Frage ans Spiel. */
export const left = (who, what) => {
  const end = until.get(key(who, what));
  return end === undefined ? 0 : Math.max(0, end - system.currentTick);
};
export const ready = (who, what) => left(who, what) <= 0;
export const lasts = (who, what) => left(who, what) > 0;
export const forget = (who, what) => void until.delete(key(who, what));
every(1200, () => {
  for (const [name, tick] of until) if (tick < system.currentTick) until.delete(name);
}, "Ruhezeiten");
