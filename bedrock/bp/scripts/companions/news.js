// Was andere Themen über Tiere wissen wollen – für alle Arten, auch die von Minecraft: wer aufsitzt („rode“) und was zur Welt kommt („bred“).
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { emit } from "../core/bus.js";
import { every, guard } from "../core/time.js";
import { dist } from "../core/vec.js";
import { ridingOn, stepAside } from "./ride.js";

/** So breit, dass man nach dem Absteigen mitten in ihnen stünde. (Drachen und Greif: ride.js) */
const BROAD = new Set(["mammoth", "giant_turtle", "primeval_elk"].map(name => `kingdomsatwar:${name}`));
const saddles = new Map();                                                   // Spieler -> worauf er sitzt
every(10, () => {
  for (const player of everyone()) {
    const mount = ridingOn(player), before = saddles.get(player.id);
    if (mount?.id === before) continue;
    const left = before === undefined ? undefined : world.getEntity(before);
    if (left?.isValid && BROAD.has(left.typeId)) stepAside(left, player);
    if (!mount) saddles.delete(player.id);
    else {
      saddles.set(player.id, mount.id);
      if (mount.hasComponent("minecraft:health")) emit("rode", { player, entity: mount, id: mount.typeId });
    }
  }
}, "Reiter");
world.afterEvents.playerLeave.subscribe(({ playerId }) => saddles.delete(playerId));

world.afterEvents.entitySpawn.subscribe(guard("Nachwuchs", ({ entity, cause }) => {
  if (cause !== "Born" || !entity.isValid) return;
  const player = entity.dimension.getPlayers({ location: entity.location, maxDistance: 16 }).sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location))[0];
  if (player) emit("bred", { player, entity, id: entity.typeId });
}));
