// Flüche: mächtige Stücke mit einem Preis. Die Kraft (Waffe +3 Schaden, Rüstung +2 Punkte und +1 Härte) steht in gear.js, hier der Preis und der
// Priester in der Kapelle, der den Fluch für Gold löst – die Kraft bleibt. Regeln: Java curse/*.
import { EnchantmentType, ItemLockMode } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { canAfford, pay, price as priceText } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { pose } from "../core/body.js";
import { loreLines, relore } from "../core/lore.js";
import { everyone } from "../core/everyone.js";
import { actionbar, entityName, join, t } from "../core/text.js";
import { face } from "../core/mind.js";
import { every, later } from "../core/time.js";
import { pick } from "../core/vec.js";
import { creative, nameOf, stock } from "./bag.js";
import { outfit, refit } from "./gear.js";
import { curseOf, isArmor, isCursed, isWeapon, WORN } from "./pieces.js";
import { talk } from "./talk.js";
import { noSleep } from "../events/sleep.js";
import { onlookers } from "../hero/light.js";
import { refuse, speak, titleOf } from "../town/keepers.js";

/** Fluch -> worauf er liegen kann */
export const CURSES = { blood: "weapon", binding: "armor", hunger: "any", restless: "any", darkness: "any" };
const VIOLET = "§5";

loreLines("Fluch", 10, stack => {
  const curse = curseOf(stack);
  if (!curse) return [];
  const name = t(`curse.kingdomsatwar.${curse.id}`);
  return curse.lifted ? [join("§e", t("tooltip.kingdomsatwar.curse.lifted", name))]
    : [join(VIOLET, t("tooltip.kingdomsatwar.curse", name)), join("§7  ", t(`curse.kingdomsatwar.${curse.id}.effect`)), join("§8§o  ", t("tooltip.kingdomsatwar.curse.priest"))];
});

/** Welche Flüche auf diesem Stück liegen könnten. */
export const choices = stack => (isWeapon(stack) || isArmor(stack) ? Object.keys(CURSES).filter(id => CURSES[id] === "any" || (CURSES[id] === "weapon") === isWeapon(stack)) : []);

export function curse(stack, id = pick(choices(stack))) {
  if (!id) return stack;
  stack.setDynamicProperty("kaw:curse", id);
  stack.setDynamicProperty("kaw:lifted", undefined);
  if (id === "binding") bind(stack, true);
  return relore(stack);
}
/** Bindung: Was man anlegt, lässt sich nicht mehr ablegen – wie der Fluch der Bindung von Minecraft. */
function bind(stack, on) {
  const list = stack.getComponent("minecraft:enchantable");
  try {
    if (on) list?.addEnchantment({ type: new EnchantmentType("binding"), level: 1 });
    else list?.removeEnchantment(new EnchantmentType("binding"));
  } catch {
    stack.lockMode = on ? ItemLockMode.slot : ItemLockMode.none;       // eigene Stücke nehmen den Fluch von Minecraft nicht an
  }
}
export function lift(stack) {
  const now = curseOf(stack);
  if (!now || now.lifted) return stack;
  stack.setDynamicProperty("kaw:lifted", true);
  if (now.id === "binding") {
    bind(stack, false);
    stack.lockMode = ItemLockMode.none;
  }
  return relore(stack);
}
/** Was der Priester verlangt (Bronze): 1 Gold, für Diamant 2, für Netherit 3. */
export const liftPrice = stack => 81 * (stack.typeId.includes("netherite") ? 3 : stack.typeId.includes("diamond") ? 2 : 1);

// ------------------------------------------------------------------------------------------- der Preis
/** Wie viele Stücke mit diesem Fluch gerade auf dem Spieler liegen (Waffe in der Hand, Rüstung am Leib). */
export function weight(player, id) {
  const now = outfit(player);
  if (!now) return 0;
  const has = stack => isCursed(stack) && curseOf(stack).id === id;
  return now.pieces.filter(has).length + (isWeapon(now.main) && has(now.main) ? 1 : 0);
}
const carries = (player, id) => stock(player).some(({ stack }) => isCursed(stack) && (!id || curseOf(stack).id === id)) || !!outfit(player)?.pieces.some(stack => isCursed(stack) && (!id || curseOf(stack).id === id));

/** Ein violetter Hauch steigt von der Hand auf, die eine verfluchte Waffe führt – nur für die anderen: Vor den eigenen Augen stünden die Funken groß im Bild (CurseClient der Java-Mod). */
function wisp(player) {
  const viewers = player.isValid ? onlookers(player, 32) : [];
  if (!viewers.length || player.getEffect("invisibility")) return;
  const yaw = player.getRotation().y * Math.PI / 180, sin = Math.sin(yaw), cos = Math.cos(yaw), { x, y, z } = player.location;
  const at = { x: x - cos * 0.38 - sin * 0.15, y: y + (player.isSneaking ? 0.5 : 0.72) + Math.random() * 0.6, z: z - sin * 0.38 + cos * 0.15 };
  const look = Math.random() < 0.2 ? ["witch", at] : ["dust", at, { color: 0x9b3fd8, size: 0.6, count: 1, spread: { x: 0.09, y: 0, z: 0.09 }, motion: { x: 0, y: 0.02, z: 0 } }];
  for (const viewer of viewers) particle(viewer, ...look);
}

every(20, () => {
  for (const player of everyone()) {
    const now = outfit(player);
    if (!now?.cursed) continue;
    if (isWeapon(now.main) && isCursed(now.main)) for (let i = 1; i < 20; i += 4) later(i, () => wisp(player), "Flüche");
    if (creative(player)) continue;
    const hungry = weight(player, "hunger"), tired = player.getComponent("minecraft:player.exhaustion");
    if (hungry && tired) tired.setCurrentValue(Math.min(tired.effectiveMax, tired.currentValue + 0.1 * hungry));
    const dark = weight(player, "darkness");
    if (dark && Math.random() < 1 - (1 - 1 / 45) ** dark && !player.getEffect("darkness")) {
      player.addEffect("darkness", 110, { showParticles: false });
      sound(player.dimension, "ambient.cave", player.location, { volume: 0.6, pitch: 0.7 });
    }
  }
}, "Flüche");

/** Ruhelos: Solange er es bei sich hat, findet er keinen Schlaf – weder im Bett noch im Zelt. */
noSleep(player => (carries(player, "restless") ? [VIOLET, t("message.kingdomsatwar.curse.restless")] : undefined));

// ------------------------------------------------------------------------------------------- der Priester
/** So lange hebt er die Hände (Ticks); über ihnen funkelt es. */
const BLESSING = 50;
function glint(priest) {
  const { x, y, z } = priest.location, yaw = priest.getRotation().y * Math.PI / 180, side = Math.random() < 0.5 ? 0.38 : -0.38;
  particle(priest.dimension, "wax_off", { x: x - Math.sin(yaw) * 0.3 - Math.cos(yaw) * side, y: y + 2.05 + Math.random() * 0.3, z: z + Math.cos(yaw) * 0.3 - Math.sin(yaw) * side });
}
function visit(priest, player) {
  const who = titleOf(priest) || entityName(priest.typeId), say = (color, key, ...more) => actionbar(player, color, t(`message.kingdomsatwar.priest.${key}`, who, ...more));
  face(priest, player.location);
  if (player.hasTag("kaw_vampire")) {
    refuse(priest, player);
    return say("§4", "vampire");
  }
  const worn = player.getComponent("minecraft:equippable");
  const slot = ["Mainhand", ...Object.values(WORN)].map(name => worn.getEquipmentSlot(name)).find(s => s.hasItem() && isCursed(s.getItem()));
  if (!slot) {
    speak(priest, "ambient", 0.6);
    return carries(player) ? say("§d", "sense") : say("§6", curseOf(worn.getEquipment("Mainhand")) ? "clean" : "greet");
  }
  const stack = slot.getItem(), price = liftPrice(stack);
  if (!canAfford(player, price) || !pay(player, price, "priest")) {
    refuse(priest, player);
    return say("§6", "price", priceText(price));
  }
  slot.setItem(lift(stack));
  refit(player);
  pose(priest, "blessing", true);
  later(BLESSING, () => priest.isValid && pose(priest, "blessing", false), "Segen");
  for (let i = 2; i < BLESSING; i += 4) later(i, () => priest.isValid && glint(priest), "Segen");
  const at = player.location, dimension = player.dimension;
  sound(dimension, "block.bell.hit", priest.location, { volume: 0.8, pitch: 1.2 });
  sound(dimension, "particle.soul_escape", at, { volume: 1.2, pitch: 0.8 });
  sound(dimension, "chime.amethyst_block", at, { pitch: 1.3 });
  // der Fluch entweicht als Seelen und violetter Dunst, dann glitzert es ringsum
  particle(dimension, "soul", { ...at, y: at.y + 1 }, { count: 8, spread: { x: 0.3, y: 0.5, z: 0.3 }, speed: 0.04 });
  particle(dimension, "witch", { ...at, y: at.y + 1.2 }, { count: 10, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.1 });
  particle(dimension, "wax_off", { ...at, y: at.y + 1 }, { count: 20, spread: { x: 0.5, y: 0.7, z: 0.5 } });
  say("§6", "lifted", nameOf(stack.typeId));
  emit("curse_lifted", { player, id: stack.typeId });
  return undefined;
}
talk("kingdomsatwar:priest", visit);
