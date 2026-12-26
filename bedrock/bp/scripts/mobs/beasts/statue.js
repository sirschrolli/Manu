// Die Steinbilder in der Zisterne des Basilisken: Wer ihm begegnete und nicht mehr fortkam, jeder in der Haltung, in der ihn der Stein fand (StoneStatue der
// Java-Mod). Der Hieb eines Spielers lässt eines zu Schutt zerfallen, sonst kann ihm nichts etwas anhaben.
import { ItemStack } from "@minecraft/server";
import { onDamage } from "../../core/damage.js";
import { sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { soon } from "../../core/time.js";
import { chance, randInt } from "../../core/vec.js";
import { placeAt } from "../../world/places.js";
import { rubble } from "../stone.js";

const STATUE = "kingdomsatwar:stone_statue";
/** Wer im Brunnen wo steht, in der Reihenfolge des Bauplans (BasiliskWell.statues): [wer es war, Haltung] */
const CROWD = [[0, 0], [1, 2], [2, 4], [4, 3], [3, 2], [1, 0], [0, 1]];

/** Gibt einem Steinbild sein Gesicht und seine Haltung – auch einem, das schon lange dasteht. */
export function dress(statue) {
  const { dimension, location: at } = statue, spots = placeAt(dimension, at)?.people().filter(({ id }) => id === STATUE) ?? [];
  const far = ({ x, y, z }) => Math.hypot(x - at.x, y - at.y, z - at.z), near = spots.length ? spots.reduce((a, b) => (far(b) < far(a) ? b : a)) : undefined;
  const [look, stance] = CROWD[near && far(near) < 3 ? spots.indexOf(near) % CROWD.length : randInt(0, CROWD.length - 1)];
  statue.setProperty("kingdomsatwar:look", look);
  statue.setProperty("kingdomsatwar:stance", stance);
  statue.setDynamicProperty("kaw:dressed", true);
}
const first = statue => void (statue.getDynamicProperty("kaw:dressed") || soon(() => statue.isValid && dress(statue), "Steinbild"));
kind(STATUE, { spawn: first, load: first });

/** Zerfällt zu Schutt. */
export function crumble(statue, drops = true) {
  const { dimension, location: at } = statue;
  sound(dimension, "entity.basilisk.crumble", at, { pitch: 1.1 });
  rubble(statue, 50);
  if (drops) {
    dimension.spawnItem(new ItemStack("minecraft:cobblestone", randInt(1, 2)), at);
    if (chance(1 / 3)) dimension.spawnItem(new ItemStack("minecraft:gravel"), at);
  }
  statue.remove();
}
onDamage("Steinbild", 3, hit => {
  const { target, attacker } = hit;
  if (target?.typeId !== STATUE) return;
  hit.cancel = true;
  if (hit.melee && attacker?.typeId === "minecraft:player") soon(() => target.isValid && crumble(target, attacker.isValid && attacker.getGameMode() !== "Creative"), "Steinbild");
});
