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
/** Papageien fliegen von der Schulter und bleiben daheim (Java: `DungeonFollowers.leaveShoulders`): In Bedrock reiten sie auf ihrem Herrn, und wer in einen Dungeon oder eine Kampfwelt
 *  gezogen wird, nähme sie mit – oder verlöre sie auf dem Weg. */
export const offShoulders = player => void player.getComponent("minecraft:rideable")?.ejectRiders();
