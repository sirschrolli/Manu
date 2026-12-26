// Woran man die Wesen eines Dungeons erkennt (wie in Java).
export const TAG = {
  /** Jeder Gegner eines Dungeons */
  mob: "kaw_dungeon_mob",
  /** Wächter und Endgegner, dazu `kaw_dungeon_floor_<Ebene>` */
  boss: "kaw_dungeon_boss",
  floor: "kaw_dungeon_floor_",
  /** Was nicht zum Dungeon gehört und mit ihm verschwindet (Verfolger, Diebe, Knochenhände …) */
  extra: "kaw_dungeon_extra",
  champion: "kaw_champion",
  phantom: "kaw_phantom",
  priest: "kaw_death_priest",
  mirror: "kaw_dungeon_mirror_",
};
export const DungeonCurses = { PRIEST_TAG: TAG.priest };
export const DungeonHaunts = { PHANTOM_TAG: TAG.phantom };

/** Wen der Wächterbann härter trifft (Java: SpoilsEvents.guardian): Wächter und Endgegner der Dungeons, dazu die vier, die Java `c:bosses` nennt. */
const GREAT = new Set(["kingdomsatwar:shattered_king", "kingdomsatwar:realm_lord", "minecraft:wither", "minecraft:ender_dragon"]);
export const guardian = entity => GREAT.has(entity.typeId) || entity.hasTag(TAG.boss);
