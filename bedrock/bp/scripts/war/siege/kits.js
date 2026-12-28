// Der Bausatz: auf den Boden tippen, und das Gerät steht da – mit Blick in die Richtung, in die man selbst schaut (Java: siege/SiegeKitItem). Zerlegt man es
// wieder, merkt sich der Bausatz seinen Zustand.
import { item } from "../../core/components.js";
import { particle, sound } from "../../core/fx.js";
import { keepLore, loreLines } from "../../core/lore.js";
import { actionbar, join, t } from "../../core/text.js";
import { later } from "../../core/time.js";
import { consume } from "../touch.js";
import { K, S, condition, engineOf, setShare } from "./engine.js";
import { ENGINES, SIEGE } from "./types.js";

const SOFT = /short_grass|tall_grass|fern|flower|dandelion|poppy|bush|snow_layer|vine|petals|leaf_litter|bluet|allium|orchid|tulip|daisy/;
const open = block => !!block && (block.isAir || SOFT.test(block.typeId));
/** Ist hier Platz? Unter der Mitte fester Boden, darüber der ganze Kasten frei. */
export function roomFor(dimension, at, type) {
  const r = type.wide / 2 - 0.1;
  if (open(dimension.getBlock({ ...at, y: at.y - 0.5 }))) return false;
  for (const x of [-r, 0, r]) for (const z of [-r, 0, r]) for (let y = 0.1; y < type.tall; y++) if (!open(dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z }))) return false;
  return !dimension.getEntities({ location: at, maxDistance: r + 0.6, families: ["inanimate"] }).length;
}
/** Stellt ein Gerät auf; `part`: sein Zustand (0–1). */
export function setUp(dimension, at, type, { yaw = 0, part = 1, owner } = {}) {
  const entity = dimension.spawnEntity(type.entity, at, { initialRotation: yaw, initialPersistence: true });
  entity.setRotation({ x: 0, y: yaw });
  if (owner) entity.setDynamicProperty("kaw:siege_owner", owner);
  if (part < 1) later(2, () => entity.isValid && engineOf(entity) && setShare(engineOf(entity), part), "Zustand");
  sound(dimension, "dig.wood", at, { volume: 1.4, pitch: 0.7 });
  sound(dimension, "block.chain.place", at, { volume: 0.8, pitch: 0.8 });
  particle(dimension, "block", { ...at, y: at.y + 0.6 }, { block: "minecraft:oak_planks", count: 30, spread: { x: type.wide * 0.35, y: 0.4, z: type.wide * 0.35 }, speed: 0.05 });
  particle(dimension, "poof", { ...at, y: at.y + 0.3 }, { count: 12, spread: { x: type.wide * 0.4, y: 0.2, z: type.wide * 0.4 }, speed: 0.02 });
  return entity;
}
item("kingdomsatwar:siege_kit", {
  onUseOn({ source: player, block, blockFace, itemStack }) {
    const type = SIEGE[itemStack.typeId.slice(14)];
    if (player?.typeId !== "minecraft:player" || !type) return;
    const step = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], East: [1, 0, 0], West: [-1, 0, 0] }[blockFace] ?? [0, 1, 0], { location: b, dimension } = block, on = open(block) ? [0, 0, 0] : step;
    const at = { x: b.x + on[0] + 0.5, y: b.y + on[1], z: b.z + on[2] + 0.5 }, name = { translate: `entity.${type.entity}.name` };
    if (!roomFor(dimension, at, type)) return void actionbar(player, "§c", S("no_room", name));
    setUp(dimension, at, type, { yaw: player.getRotation().y, part: condition(itemStack), owner: player.id });
    consume(player);
    actionbar(player, "§6", K("placed", name));
  },
});
loreLines("Bausatz", 20, stack => {
  if (!ENGINES.includes(stack.typeId)) return [];
  const part = Math.round(condition(stack) * 100);
  return part < 100 ? [join(part < 35 ? "§c" : part < 70 ? "§6" : "§a", t("tooltip.kingdomsatwar.siege.condition", Math.max(1, part)))] : [];
});
keepLore(...ENGINES);
