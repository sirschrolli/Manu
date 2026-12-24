// Legt tools/bds.sh (STRECKE) zu dem Paket, das gemessen wird: meldet jedes Ladegebiet des Addons an die
// Messstrecke und überspringt den Anfang der Geschichte, denn die simulierten Spieler sollen nur laufen.
import { system, TickingAreaManager, world } from "@minecraft/server";
import { skipStart } from "./story/start.js";

const create = TickingAreaManager.prototype.createTickingArea;
TickingAreaManager.prototype.createTickingArea = function (id, options) {
  const { from, to, dimension } = options;
  if (dimension.id === "minecraft:overworld") {
    system.run(() => system.sendScriptEvent("kawstrecke:land", JSON.stringify({ id, x0: Math.floor(from.x), z0: Math.floor(from.z), x1: Math.floor(to.x), z1: Math.floor(to.z) })));
  }
  return create.call(this, id, options);
};
system.afterEvents.scriptEventReceive.subscribe(({ id, message }) => {
  if (id !== "kawstrecke:bereit") return;
  try {
    const me = world.getEntity(JSON.parse(message).id);
    skipStart(me);
    me.runCommand("gamemode survival @s");
  } catch (error) {
    console.warn(`[KAW] Zähler: ${error}`);
  }
}, { namespaces: ["kawstrecke"] });
