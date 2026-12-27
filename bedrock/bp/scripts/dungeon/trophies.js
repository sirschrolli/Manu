// Was ein Wächter hergibt, wenn er fällt (Java: dungeon/spoils/SpoilsEvents.onDrops): jeder einen Gewölbeschlüssel – der öffnet eine der verschlossenen
// Schatztruhen –, der Endgegner der untersten Ebene dazu seine Trophäe.
import { ItemStack, world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { guard, soon } from "../core/time.js";
import { onFallen } from "./lairs.js";
import { dungeonOf } from "./record.js";
import { TAG } from "./tags.js";

const OWN = "kingdomsatwar:";
/** Endgegner mit eigener Trophäe: kingdomsatwar:<name>_trophy */
const TROPHIES = new Set(["crypt_king", "rune_warden", "troll_father", "ghost_captain", "sand_pharaoh", "spider_queen", "mycelium_mother", "clockmaker"]);

/** „<Nummer>/<Ebene>“ -> wo ihr Wächter fiel */
const falls = new Map();
on("boss_defeated", ({ lair, at }) => {
  if (at && typeof lair === "string" && lair.startsWith("dungeon/")) falls.set(lair.slice(8), at);
});
world.afterEvents.entityDie.subscribe(guard("wo der Wächter fiel", ({ deadEntity }) => {
  if (!deadEntity.isValid || !deadEntity.hasTag(TAG.boss)) return;
  const dungeon = dungeonOf(deadEntity), tag = deadEntity.getTags().find(t => t.startsWith(TAG.floor));
  if (dungeon && tag) falls.set(`${dungeon.index}/${tag.slice(TAG.floor.length)}`, deadEntity.location);
}));

export function spoils(dungeon, floor, last) {
  const { type, at } = dungeon.data.guards[floor] ?? {}, key = `${dungeon.index}/${floor}`, fell = falls.get(key) ?? at;
  falls.delete(key);
  // („Verschlossene Treppe“: Es zählt erst der letzte Gegner der Ebene, und der fällt vielleicht weit fort von der Halle – dann liegt es bei dem, der ihn schlug)
  const spot = fell && dungeon.dimension.isChunkLoaded(fell) ? fell : dungeon.party[0]?.location;
  if (!spot) return;
  const name = type?.replace(OWN, "");
  for (const id of ["vault_key", last && TROPHIES.has(name) && `${name}_trophy`]) if (id) dungeon.dimension.spawnItem(new ItemStack(OWN + id), { x: spot.x, y: spot.y + 0.5, z: spot.z });
}
// (einen Tick später: Dann weiß jeder Zuhörer, wo es war)
onFallen((dungeon, floor, last) => soon(() => spoils(dungeon, floor, last), "Beute des Wächters"));
