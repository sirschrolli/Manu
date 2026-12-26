// Champions leuchten in der Farbe ihrer Art, lassen Beute wie aus einer Truhe fallen und Gold (dreimal so viel Erfahrung: curses/group.js).
import { ItemStack, world } from "@minecraft/server";
import { steady } from "../core/attributes.js";
import { culprit } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { luck } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { actionbar } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { THEMES } from "./theme.js";
import { contents, mark } from "./loot.js";
import { noteOf } from "./mobs.js";
import { dungeonOf, visited } from "./record.js";
import { TAG } from "./tags.js";
import { word } from "./words.js";

const SPARK = { crypt: "soul_fire_flame", forge: "flame", ice: "snowflake", sunken: "glow", tomb: "wax_on", nest: "item_cobweb", fungal: "spore_blossom_air", clockwork: "electric_spark" };
/** Ab dieser Ebene (0 ist die oberste) stammt die Beute aus den Schatzkammern. */
const TREASURE = 2;

/** Er lässt sich nur halb so weit zurückstoßen. */
afterDamage("Champion", ({ target, attacker }) => {
  if (attacker && target.isValid && target.typeId !== "minecraft:player" && target.hasTag(TAG.champion)) steady(target, attacker.location, 0.5);
});

let turn = 0;
every(6, () => {
  turn += 2.1;
  for (const dungeon of visited()) {
    for (const entity of dungeon.dimension.getEntities({ tags: [TAG.champion] })) {
      if (!dungeon.contains(entity)) continue;
      const { x, y, z } = entity.location, height = entity.getHeadLocation().y - y + 0.3;
      for (let k = 0; k < 2; k++) {
        const a = turn + k * Math.PI;
        particle(dungeon.dimension, SPARK[dungeon.theme.id()], { x: x + Math.cos(a) * 0.7, y: y + 0.1 + Math.random() * height, z: z + Math.sin(a) * 0.7 });
      }
    }
  }
}, "Champions");

world.afterEvents.entityDie.subscribe(guard("Champion fällt", ({ deadEntity, damageSource }) => {
  if (!deadEntity.isValid || !deadEntity.hasTag(TAG.champion)) return;
  const note = noteOf(deadEntity), { location: at, dimension } = deadEntity, middle = { ...at, y: at.y + 1 };
  sound(dimension, "PLAYER_LEVELUP", at, { volume: 1, pitch: 0.6 });
  particle(dimension, "totem_of_undying", middle, { count: 30, spread: { x: 0.4, y: 0.6, z: 0.4 }, speed: 0.3 });
  const killer = culprit(damageSource);
  if (killer?.typeId !== "minecraft:player") return;
  const dungeon = dungeonOf(deadEntity), { theme, floor } = note?.champion ?? { theme: dungeon?.theme.id() ?? THEMES[0].id(), floor: 0 };
  for (const stack of contents({ theme, mastery: dungeon?.mastery ?? 0 }, floor >= TREASURE ? "dungeon_treasure" : "dungeon_room", floor, luck(killer))) dimension.spawnItem(stack, middle);
  dimension.spawnItem(mark(new ItemStack("kingdomsatwar:gold_coin", 2 + Math.floor(Math.random() * 4))), middle);
  actionbar(killer, "§6", word("champion_slain", { translate: deadEntity.localizationKey }));
}));
