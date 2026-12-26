// Das Schaf (FarmSheep): drei Rassen, jede in sechzehn Wollfarben. Scheren und Nachwachsen beim Grasen macht das Spiel (tools/kaw/minds/sheep.json); die
// Farbe steht zweimal am Tier: als Eigenschaft für das Bild und als Farbe des Spiels, nach der sich die Wolle in der Beute richtet.
import { sound } from "../../core/fx.js";
import { later } from "../../core/time.js";
import { chance, dist } from "../../core/vec.js";
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";
import { consume, touch } from "../touch.js";

const SHEEP = "minecraft:sheep", WOOL = "kingdomsatwar:wool";
export const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"];
const dyeOf = item => DYES.indexOf(item?.typeId.replace(/^minecraft:(\w+)_dye$/, "$1") ?? "");
export const woolOf = sheep => sheep.getProperty(WOOL) ?? 0;

export function dye(sheep, color) {
  sheep.setProperty(WOOL, color);
  const own = sheep.getComponent("minecraft:color");
  if (own) own.value = color;
}

/** Was zwei Farbstoffe in der Werkbank ergeben. */
const MIX = { "orange": "red yellow", "pink": "red white", "light_blue": "blue white", "cyan": "blue green", "purple": "blue red", "magenta": "pink purple", "lime": "green white", "gray": "black white", "light_gray": "gray white" };
const mixed = new Map(Object.entries(MIX).map(([color, pair]) => [pair, DYES.indexOf(color)]));
/** Die Farbe eines Lamms: gemischt, wenn es dafür ein Rezept gibt, sonst die eines Elternteils. */
export const lambColor = (a, b) => mixed.get([DYES[a], DYES[b]].sort().join(" ")) ?? (chance(0.5) ? a : b);

touch(SHEEP, [{
  name: "dye", when: ({ entity, item }) => dyeOf(item) >= 0 && !entity.hasComponent("minecraft:is_sheared") && dyeOf(item) !== woolOf(entity),
  run({ entity, player, item }) {
    const color = dyeOf(item);
    if (color < 0) return;
    consume(player);
    dye(entity, color);
    sound(entity.dimension, "SoundEvents.DYE_USE", entity.location, { volume: 1 });
  },
}]);
creature(SHEEP, {
  load: ({ pet: sheep }) => dye(sheep, woolOf(sheep)),
  spawn({ pet: sheep }, cause) {
    later(2, () => {
      if (!sheep.isValid) return;
      if (cause !== "Born") return dye(sheep, woolOf(sheep));
      const parents = sheep.dimension.getEntities({ type: SHEEP, location: sheep.location, maxDistance: 5 }).filter(e => e.id !== sheep.id && !isYoung(e))
        .sort((a, b) => dist(a.location, sheep.location) - dist(b.location, sheep.location));
      return dye(sheep, parents.length > 1 ? lambColor(woolOf(parents[0]), woolOf(parents[1])) : woolOf(parents[0] ?? sheep));
    }, "Wollfarbe");
  },
});
