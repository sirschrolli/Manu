// Champions: In manchem Raum ist ein Gegner größer als die anderen – doppelt so zäh und mehr, mit goldenem Namen, einem Leuchten in der Farbe seiner Art
// und Beute wie aus einer Truhe. Je tiefer, desto öfter.
import { translatable } from "./java.js";
import { TAG } from "./tags.js";

export const DungeonChampions = {
  roll: (random, floor) => random.nextFloat() < Math.min(0.2, 0.1 + 0.02 * floor),
  /** Macht aus der Beschreibung eines Gegners die eines Champions; die Beute bekommt er beim Fallen (mobs.js). */
  crown(mob, theme, floor) {
    mob.addTag(TAG.champion);
    mob.change("max_health", 1.5);
    mob.change("attack_damage", 0.5);
    mob.armor += 4;
    mob.data.champion = { theme: theme.id(), floor };
    mob.setCustomName(translatable("entity.kingdomsatwar.champion", { translate: `entity.${mob.type.replace("minecraft:", "")}.name` }));
  },
};
