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
/** Absteigen, ehe ein Script ihn in eine andere Welt setzt: Sonst zieht ihn sein Reittier im nächsten Tick an seine alten Koordinaten, nur eben drüben – in den Fels oder über das Nichts
 *  (gemessen: tests/reiter_teleport.js). */
export const dismount = entity => void mountBelow(entity)?.getComponent("minecraft:rideable")?.ejectRider(entity);
