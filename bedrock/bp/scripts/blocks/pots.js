// Blumentöpfe mit unseren Pflanzen, wie sie in Bauwerken stehen: Antippen nimmt die Pflanze heraus, der Topf bleibt.
import { ItemStack } from "@minecraft/server";
import { block } from "../core/components.js";
import { sound } from "../core/fx.js";
import { short } from "./ground.js";

block("kingdomsatwar:pot", {
  onPlayerInteract({ block: b, player }) {
    if (!player?.isValid) return;
    const plant = new ItemStack(`kingdomsatwar:${short(b.typeId).replace(/^potted_/, "")}`);
    b.setType("minecraft:flower_pot");
    const rest = player.getComponent("minecraft:inventory").container.addItem(plant);
    if (rest) b.dimension.spawnItem(rest, b.center());
    sound(b.dimension, "ITEM_PICKUP", b.center(), { volume: 0.4 });
  },
});
