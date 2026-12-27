// Eine Leuchtqualle im Eimer (Bucketable und MobBucketItem der Java-Mod): mit dem Wassereimer antippen fängt sie, ausgegossen schwimmt sie wieder. Gestalt,
// Name und Leben reisen im Eimer mit.
import { ItemStack } from "@minecraft/server";
import { hand as handTo } from "../core/coins.js";
import { health } from "../core/combat.js";
import { item } from "../core/components.js";
import { sound } from "../core/fx.js";
import { guard, later } from "../core/time.js";
import { touch } from "../companions/touch.js";

const JELLY = "kingdomsatwar:glow_jellyfish", FULL = `${JELLY}_bucket`, KEY = "kaw:inside", LOOK = "kingdomsatwar:look";
const SIDES = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], West: [-1, 0, 0], East: [1, 0, 0] };
const SOFT = /(:|_)(air|water|short_grass|tall_grass|fern|seagrass|kelp|snow_layer|fire|dead_bush|vine)$/;
const hand = player => player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand");
const free = player => player.getGameMode() === "Creative";

/** Fängt sie mit dem Wassereimer in der Hand. Gibt zurück, ob es ging. */
export function scoop(player, jelly) {
  const slot = hand(player);
  if (slot.typeId !== "minecraft:water_bucket" || !jelly.isValid) return false;
  const full = new ItemStack(FULL), { currentValue } = health(jelly);
  full.setDynamicProperty(KEY, JSON.stringify({ look: jelly.getProperty(LOOK), name: jelly.nameTag, life: currentValue }));
  if (jelly.nameTag) full.nameTag = jelly.nameTag;
  if (free(player)) handTo(player, full);
  else slot.setItem(full);
  sound(jelly.dimension, "bucket.fill_fish", jelly.location);
  jelly.remove();
  return true;
}
touch(JELLY, [{ name: "bucket", when: ({ item: held }) => held?.typeId === "minecraft:water_bucket", run: ({ entity, player }) => scoop(player, entity) }]);

item("kingdomsatwar:mob_bucket", {
  onUseOn: guard("Leuchtqualle", ({ source: player, block, blockFace, itemStack }, { params } = {}) => {
    const [x, y, z] = SIDES[blockFace], target = SOFT.test(block.typeId) ? block : block.offset({ x, y, z });
    if (!target || !SOFT.test(target.typeId) || hand(player).typeId !== itemStack.typeId) return;          // (hält er im selben Augenblick schon etwas anderes, würde daraus ein leerer Eimer)
    const { dimension } = player, inside = JSON.parse(itemStack.getDynamicProperty(KEY) ?? "{}"), at = target.bottomCenter();
    if (dimension.id === "minecraft:nether") sound(dimension, "random.fizz", at, { volume: 0.5, pitch: 2.4 });
    else target.setType("minecraft:water");
    const jelly = dimension.spawnEntity(params?.entity ?? JELLY, at, { initialPersistence: true });
    // (wer frisch erscheint, bekommt im selben Tick eine Gestalt nach der Gegend – danach gilt wieder ihre alte)
    if (inside.look !== undefined) later(2, () => jelly.isValid && jelly.setProperty(LOOK, inside.look), "Leuchtqualle");
    if (inside.name) jelly.nameTag = inside.name;
    if (inside.life) health(jelly)?.setCurrentValue(inside.life);
    sound(dimension, "bucket.empty_fish", at);
    if (!free(player)) hand(player).setItem(new ItemStack("minecraft:bucket"));
  }),
});
