import { world, system, DimensionTypes, BlockTypes, EntityTypes, ItemTypes } from "@minecraft/server";
world.afterEvents.worldLoad.subscribe(() => {
  console.warn("[KAW] geladen, Welten: " + DimensionTypes.getAll().map(d => d.typeId).join(","));
  console.warn("[KAW] Blöcke " + BlockTypes.getAll().length + " Wesen " + EntityTypes.getAll().length + " Gegenstände " + ItemTypes.getAll().length);
  system.runTimeout(() => console.warn("[KAW] FERTIG"), 40);
});
