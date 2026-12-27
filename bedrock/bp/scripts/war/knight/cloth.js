// Schabracken: das Tuch über dem Rossharnisch (Aussehen: tools/kaw/tourney.py). Wer einen Harnisch in der Werkbank mit Farbstoff färbt, sieht es an seinem
// Pferd von selbst; an einem Schlachtross trägt die Eigenschaft kingdomsatwar:cloth die Farbe, hier gesetzt: 1–11 die Reiche, 12 das eigene Heer.
// Im Wasserkessel geht die Farbe wieder heraus – aus dem Harnisch wie aus dem Wimpel der Ritterlanze.
import { world } from "@minecraft/server";
import { BARDINGS } from "../../companions/beasts/horse.js";
import { particle, sound } from "../../core/fx.js";
import { onTap } from "../../core/press.js";
import { struck } from "../../core/ray.js";
import { guard } from "../../core/time.js";
import { pack, unpack } from "../../items/stack.js";

const DYES = ["white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"];
export const ARMY_CLOTH = 12;
export function drape(horse, cloth) {
  if (horse.typeId === "kingdomsatwar:warhorse") horse.setProperty("kingdomsatwar:cloth", cloth);
}
// Die gefärbten Harnische lassen sich anlegen wie die schlichten
if (BARDINGS) for (const [id, clink] of Object.entries({ ...BARDINGS })) for (const dye of DYES) BARDINGS[`${id}_${dye}`] = clink;

const DYED = new RegExp(`^(kingdomsatwar:(?:[a-z]+_barding|knight_lance))_(?:${DYES.join("|")})$`);
function wash(player, stack, block) {
  const plain = block?.typeId === "minecraft:cauldron" && DYED.exec(stack?.typeId ?? "")?.[1], water = plain && block.permutation, level = water && water.getState("fill_level");
  if (!level || water.getState("cauldron_liquid") !== "water") return;
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), held = slot.getItem();
  if (held?.typeId !== stack.typeId) return;
  slot.setItem(unpack(pack(held), plain));
  block.setPermutation(water.withState("fill_level", Math.max(0, level - 2)));
  const at = block.center();
  sound(block.dimension, "cauldron.cleanarmor", at, { volume: 0.8 });
  particle(block.dimension, "splash", { ...at, y: at.y + 0.5 }, { count: 8, spread: { x: 0.25, y: 0.1, z: 0.25 } });
}
onTap(guard("Auswaschen", ({ source, itemStack, block }) => wash(source, itemStack, block)));
// Die Lanze legt man ein, statt mit ihr zu tippen: Da zählt der Kessel, auf den man dabei schaut
world.afterEvents.itemStartUse.subscribe(guard("Auswaschen", ({ source, itemStack }) => {
  if (DYED.test(itemStack.typeId)) wash(source, itemStack, struck(source.dimension, source.getHeadLocation(), source.getViewDirection(), 4.5)?.block);
}));
