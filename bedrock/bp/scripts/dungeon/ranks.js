// Dungeonränge: Punkte für jeden gefallenen Wächter (2) und Endgegner (6, je Stufe Manuels zwei mehr) – sieben Ränge vom Neuling bis zur Dungeonlegende.
// Der Titel steht im Dungeon über dem Kopf.
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { soundTo } from "../core/fx.js";
import { inGerman } from "./words.js";
import { join, t, tell, title } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { nameTitle } from "../hero/names.js";
import { DungeonBane } from "./generated/bane.js";
import { onFallen } from "./lairs.js";
import { onArrive, onGone } from "./passage.js";
import { dungeonOf, plays } from "./record.js";
import { watching } from "./watch.js";

const NOTE = "kaw:dungeon_punkte", GUARDIAN = 2, BOSS = 6, MASTERY = 2;
/** [Punkte, Kennung, Farbe] – die Namen über den Köpfen übersetzt das Spiel nicht, darum stehen sie hier noch einmal */
export const RANKS = [[0, "novice", "§8"], [4, "crypt_walker", "§7", "Gruftgänger", "Crypt Walker"], [12, "deep_delver", "§a", "Tiefenläufer", "Deep Delver"], [25, "warden_slayer", "§b", "Wächterbezwinger", "Warden Slayer"],
  [45, "dungeon_lord", "§6", "Dungeonfürst", "Dungeon Lord"], [75, "lord_of_the_depths", "§d", "Herr der Tiefe", "Lord of the Depths"], [120, "legend", "§c", "Dungeonlegende", "Dungeon Legend"]];
export const points = player => player.getDynamicProperty(NOTE) ?? 0;
export const rankOf = n => RANKS.findLast(([from]) => n >= from);
export const rankName = ([, id, color]) => join(color, t(`dungeon_rank.kingdomsatwar.${id}`));

/** Punkte dazu; ein neuer Rang ist etwas Großes, und alle erfahren davon. */
export function add(player, more) {
  const before = rankOf(points(player));
  player.setDynamicProperty(NOTE, points(player) + more);
  const after = rankOf(points(player));
  tell(player, "§8", t("message.kingdomsatwar.dungeon_rank.points", more, points(player)));
  if (after === before) return;
  title(player, join("§6", t("title.kingdomsatwar.dungeon_rank")), rankName(after), { fadeIn: 10, stay: 70, fadeOut: 25 });
  soundTo(player, "UI_TOAST_CHALLENGE_COMPLETE", { volume: 0.8 });
  for (const other of everyone()) tell(other, "§e", t("message.kingdomsatwar.dungeon_rank.up", player.name, rankName(after)));
  tag(player);
}
onFallen((dungeon, floor, last) => {
  for (const player of dungeon.people) if (plays(player) || watching(player)) add(player, last ? BOSS + MASTERY * dungeon.mastery : GUARDIAN);
});

/** Im Dungeon steht der Titel unter dem Namen über dem Kopf. */
function tag(player) {
  const rank = rankOf(points(player)), dungeon = dungeonOf(player);
  // („Fremde Gesichter“: Dann steht über niemandem etwas)
  if (!dungeon || rank[0] === 0 || dungeon.has(DungeonBane.STRANGE_FACES)) return;
  nameTitle(player, "dungeon", `\n${rank[2]}${inGerman() ? rank[3] : rank[4]}`);
}
const untag = player => player.isValid && nameTitle(player, "dungeon");
onArrive(tag);
onGone(untag);
world.afterEvents.playerSpawn.subscribe(guard("Dungeonrang", ({ player }) => (dungeonOf(player) ? tag(player) : untag(player))));
every(200, () => {
  for (const player of everyone()) if (dungeonOf(player)) tag(player);
}, "Dungeonränge");
