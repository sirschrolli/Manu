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
