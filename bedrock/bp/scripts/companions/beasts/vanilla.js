// Zahme Tiere, die das Spiel selbst mitbringt (Wolf, Katze, Papagei, Pferd, Esel, Lama, Kamel …): Sie gehorchen, wie man es kennt, stehen aber wie alle
// anderen im Buch der Gefährten, damit ihr Herr sie wiederfindet und rufen kann. Eins ist anders als sonst – wie in der Java-Mod: Ein Wolf braucht
// fünf bis zehn Knochen, und jeder zählt.
import { sound } from "../../core/fx.js";
import { actionbar, t } from "../../core/text.js";
import { randInt } from "../../core/vec.js";
import { feelings, nameOf } from "../bond.js";
import { consume, touch } from "../touch.js";

const WOLF = "minecraft:wolf", NEED = "kaw:bones", GOT = "kaw:bones_fed";
export const BONES = [5, 10];

/** Ein Knochen für einen wilden Wolf; beim letzten ist er zahm. */
export function giveBone(wolf, player) {
  const taming = wolf.getComponent("minecraft:tameable");
  if (!taming) return;
  let need = wolf.getDynamicProperty(NEED);
  if (need === undefined) wolf.setDynamicProperty(NEED, (need = randInt(...BONES)));
  const got = (wolf.getDynamicProperty(GOT) ?? 0) + 1;
  wolf.setDynamicProperty(GOT, got);
  consume(player);
  sound(wolf.dimension, "random.eat", wolf.location, { volume: 0.7, pitch: 1.1 });
  if (got < need) {
    // (nach ein paar Knochen gäben die meisten auf: Dass jeder zählt, muss man lesen können)
    feelings(wolf, false);
    actionbar(player, "§e", t(got * 2 < need ? "kaw.begleiter.wolf.more" : "kaw.begleiter.wolf.soon"));
    return;
  }
  taming.tame(player);                                                       // das Spiel meldet es, das Buch der Gefährten trägt ihn ein
  wolf.setDynamicProperty(NEED, undefined);
  wolf.setDynamicProperty(GOT, undefined);
  feelings(wolf, true);
  actionbar(player, "§a", t("message.kingdomsatwar.companion.tamed", nameOf(wolf)));
}
touch(WOLF, [{
  name: "bone", when: ({ entity, item }) => item?.typeId === "minecraft:bone" && !!entity.getComponent("minecraft:tameable") && !entity.hasComponent("minecraft:is_tamed") && !entity.hasComponent("minecraft:angry"),
  run: ({ entity, player, item }) => item?.typeId === "minecraft:bone" && giveBone(entity, player),
}]);
