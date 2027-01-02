// Schlafen: im Feenreich, in der Schattenwelt, in Leere, Abgrund und Spiegelreich, in Dungeons und Kampfwelten findet niemand Schlaf (Java: BedRule).
// In den beiden ersten merkt sich das Bett trotzdem, wo man erwacht. Wer ohne ein solches Bett dort stirbt, erwacht daheim.
import { system, world } from "@minecraft/server";
import { t } from "../core/text.js";
import { guard } from "../core/time.js";
import { ARENAS } from "../data/arenas.js";
import { noSleep } from "../events/sleep.js";
import { homeward } from "./arrive.js";
import { realmOf } from "./realms.js";

const OWN = "kingdomsatwar:", KEEPS = new Set(["fae_realm", "shadow_world"]), RESTLESS = new Set([...KEEPS, "the_void", "the_abyss", "mirror_realm", "arcane_sphere"]);
function whyNot(dimension) {
  if (!dimension.id.startsWith(OWN)) return undefined;
  const name = dimension.id.slice(OWN.length);
  return RESTLESS.has(name) ? name : name.startsWith("dungeon_") ? "dungeon" : name in ARENAS ? "boss_arena" : undefined;
}
noSleep(player => {
  const why = whyNot(player.dimension);
  return why && ["§7", t(`block.kingdomsatwar.bed.${why}`)];
});
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Bett merkt sich den Ort", ({ player, block, isFirstEvent }) => {
  if (!isFirstEvent || block.typeId !== "minecraft:bed" || player.isSneaking || !KEEPS.has(whyNot(player.dimension))) return;
  const spot = { dimension: block.dimension, ...block.location };
  system.run(guard("Bett merkt sich den Ort", () => player.isValid && player.setSpawnPoint(spot)));
}));
world.afterEvents.playerSpawn.subscribe(guard("Erwachen nach dem Tod", ({ player, initialSpawn }) => {
  const { dimension } = player;
  if (initialSpawn || !(realmOf(dimension) || dimension.id === `${OWN}mirror_realm`) || player.getSpawnPoint()?.dimension.id === dimension.id) return undefined;
  return homeward(player);
}));
