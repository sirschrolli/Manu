/**
 * Macht aus der Liste eines Ereignisses eine, mit der man rechnen kann: `entityItemDrop.items` und `entityItemPickup.items` sind zwar Listen, ihnen
 * fehlt aber der Durchlauf – `for … of` und `[...items]` brechen mit „value is not iterable“ ab (gemessen auf 1.26.71.1).
 */
export function several(value) {
  if (value === undefined || value === null) return [];
  if (typeof value[Symbol.iterator] === "function") return [...value];
  if (typeof value.length === "number") return Array.from({ length: value.length }, (_, i) => value[i]);
  return [value];
}
