// Wann niemand schläft: unter dem Blutmond, in der Sonnenfinsternis, und wer selbst Vampir ist, nie im Bett. Ein Thema meldet seinen Grund an:
//   noSleep(player => text oder nichts)
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { actionbar } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";

const reasons = [];
export const noSleep = fn => void reasons.push(fn);

export function sleepless(player) {
  for (const fn of reasons) {
    const text = fn(player);
    if (text) return text;
  }
  return undefined;
}

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Schlaf", event => {
  if (event.block.typeId !== "minecraft:bed" || event.player.isSneaking) return;
  const text = sleepless(event.player);
  if (!text) return;
  event.cancel = true;
  if (event.isFirstEvent) soon(() => event.player.isValid && actionbar(event.player, ...[text].flat()));
}));

// Wer trotzdem liegt (schon eingeschlafen war, ein Bett aus einem anderen Paket benutzt), steht wieder auf.
every(10, () => {
  for (const player of everyone()) {
    if (!player.isSleeping) continue;
    const text = sleepless(player);
    if (!text) continue;
    player.teleport(player.location);
    actionbar(player, ...[text].flat());
  }
}, "Schlaf");
