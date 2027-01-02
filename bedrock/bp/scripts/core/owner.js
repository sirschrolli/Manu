// Wem ein Wesen gehört: gezähmt (ein zahmes Wesen verliert „tameable“ und trägt dafür „is_tamed“), die Eigenschaft „kaw:owner“ (Gefährten der
// Mod) oder was ein anderes Thema dazu weiß (`answer("owner", ({ entity }) => Kennung)`: Soldaten, Bürger).
import { world } from "@minecraft/server";
import { ask } from "./bus.js";

/** Kennung des Besitzers oder `undefined`. */
export function ownerId(entity) {
  if (!entity?.isValid) return undefined;
  return entity.getComponent("minecraft:is_tamed")?.tamedToPlayerId ?? entity.getComponent("minecraft:tameable")?.tamedToPlayerId
    ?? entity.getDynamicProperty("kaw:owner") ?? ask("owner", { entity });
}

/** Der Besitzer selbst, wenn er da ist. */
export function owner(entity) {
  const id = ownerId(entity);
  if (!id) return undefined;
  const found = world.getEntity(id);
  return found?.isValid && found.typeId === "minecraft:player" ? found : undefined;
}

export const belongs = (entity, player) => ownerId(entity) === player.id;
