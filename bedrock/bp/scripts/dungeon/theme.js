// Die acht Arten der Dungeons: Jede hat ihre eigene Welt, ihre eigenen Steine, Wesen, Fallen und ihren Endgegner.
import { t } from "../core/text.js";

export class DungeonTheme {
  constructor(id, number) {
    this.key = id;
    this.number = number;
    /** Die Welt, in der alle Dungeons dieser Art liegen, jeder 1024 Blöcke vom nächsten. */
    this.world = `kingdomsatwar:dungeon_${id}`;
  }
  id() {
    return this.key;
  }
  getSerializedName() {
    return this.key;
  }
  ordinal() {
    return this.number;
  }
  toString() {
    return this.key;
  }
  get title() {
    return t(`dungeon.kingdomsatwar.theme.${this.key}`);
  }
  static values() {
    return THEMES;
  }
  static byId(id) {
    return THEMES.find(theme => theme.key === id) ?? null;
  }
  /** Die Art, deren Welt das ist – oder null. */
  static of(dimension) {
    return BY_WORLD.get(dimension) ?? null;
  }
}
export const THEMES = ["crypt", "forge", "ice", "sunken", "tomb", "nest", "fungal", "clockwork"].map((id, i) => (DungeonTheme[id.toUpperCase()] = new DungeonTheme(id, i)));
const BY_WORLD = new Map(THEMES.map(theme => [theme.world, theme]));
