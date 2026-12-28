import { system } from "@minecraft/server";
import { report } from "./time.js";

/**
 * Worauf ein Wesen gerade sitzt (Pferd, Drache, Stuhl …) oder nichts. Immer hierüber fragen: Ist das, worauf es saß, eben verschwunden, wirft das Spiel
 * beim Nachsehen („Failed to get property 'entityRidingOn'“).
 */
export function mountBelow(entity) {
  try {
    return entity?.getComponent("minecraft:riding")?.entityRidingOn;
  } catch {
    return undefined;
  }
}
/** Der Schwung, den etwas Geworfenes von dem mitbekommt, der es wirft (Java: `shootFromRotation`): seine Bewegung oder die seines Reittiers, auf und ab nur, wenn es nicht auf dem Boden steht.
 *  Ohne ihn fällt ein Trank, den man im Galopp wirft, hinter dem Pferd zu Boden. */
export function momentum(entity) {
  const from = mountBelow(entity) ?? entity, { x, y, z } = from.getVelocity();
  return { x, y: from.isOnGround ? 0 : y, z };
}
/** Absteigen, ehe ein Script ihn in eine andere Welt setzt: Sonst zieht ihn sein Reittier im nächsten Tick an seine alten Koordinaten, nur eben drüben – in den Fels oder über das Nichts
 *  (gemessen: tests/reiter_teleport.js). */
export const dismount = entity => void mountBelow(entity)?.getComponent("minecraft:rideable")?.ejectRider(entity);
/** Wer auf ihm sitzt: In Bedrock reiten zahme Papageien auf der Schulter ihres Herrn. */
const onShoulders = player => player.getComponent("minecraft:rideable")?.getRiders() ?? [];
/**
 * Vor jedem Weg in eine andere Welt: Papageien fliegen von der Schulter und bleiben daheim (Java: `DungeonFollowers.leaveShoulders`). Solange jemand auf ihm sitzt, lässt das Spiel einen
 * Spieler nicht hinüber: `teleport` wirft, auch noch in dem Tick, in dem der andere absteigt – mit einem Papagei auf der Schulter kam bis 1.0.12 niemand durch unsere Tore, in einen
 * Dungeon oder eine Kampfwelt (gemessen: tests/java_elf.js). Wartet nur, wenn jemand absteigen muss; wieder setzen kann der sich erst nach fünf Sekunden.
 */
export async function offShoulders(player) {
  for (let i = 0; i < 5 && player.isValid && onShoulders(player).length; i++) {
    player.getComponent("minecraft:rideable").ejectRiders();
    await system.waitTicks(2);
  }
}
/** Dasselbe, wo niemand warten kann: `go` geschieht sofort – oder zwei Ticks später, wenn erst jemand absteigen muss. */
export function lightly(player, go) {
  if (!onShoulders(player).length) return void go();
  offShoulders(player).then(() => player.isValid && go()).catch(error => report("Papagei auf der Schulter", error));
}
