// Flüche: mächtige Stücke mit einem Preis. Die Kraft (Waffe +3 Schaden, Rüstung +2 Punkte und +1 Härte) steht in gear.js, hier der Preis und der
// Priester in der Kapelle, der den Fluch für Gold löst – die Kraft bleibt. Regeln: Java curse/*.
import { EnchantmentType, ItemLockMode, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { canAfford, pay, price as priceText } from "../core/coins.js";
import { particle, sound } from "../core/fx.js";
import { pose } from "../core/body.js";
import { loreLines, relore } from "../core/lore.js";
import { everyone } from "../core/everyone.js";
import { actionbar, entityName, join, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { pick } from "../core/vec.js";
import { creative, nameOf, stock } from "./bag.js";
import { outfit, refit } from "./gear.js";
import { curseOf, isArmor, isCursed, isWeapon, WORN } from "./pieces.js";
import { talk } from "./talk.js";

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

every(20, () => {
  for (const player of everyone()) {
    const now = outfit(player);
    if (!now?.cursed) continue;
    if (isWeapon(now.main) && isCursed(now.main)) {                      // ein violetter Hauch um die Waffe
      const view = player.getViewDirection(), head = player.getHeadLocation();
      particle(player.dimension, "dust", { x: head.x + view.x * 0.7 - view.z * 0.35, y: head.y - 0.55, z: head.z + view.z * 0.7 + view.x * 0.35 }, { color: 0x9b3fd8, size: 0.6, count: 3, spread: { x: 0.08, y: 0.14, z: 0.08 }, motion: { x: 0, y: 0.02, z: 0 } });
    }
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

/** Ruhelos: Solange er es bei sich hat, findet er keinen Schlaf. */
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Ruhelos", event => {
  if (!event.isFirstEvent || !/(^|_)bed$/.test(event.block.typeId.replace(/^\w+:/, "")) || !carries(event.player, "restless")) return;
  event.cancel = true;
  const { player } = event;
  actionbarSoon(player, VIOLET, t("message.kingdomsatwar.curse.restless"));
}));
const actionbarSoon = (player, ...parts) => void Promise.resolve().then(() => player.isValid && actionbar(player, ...parts));

// ------------------------------------------------------------------------------------------- der Priester
function visit(priest, player) {
  const who = entityName(priest.typeId), say = (color, key, ...more) => actionbar(player, color, t(`message.kingdomsatwar.priest.${key}`, who, ...more));
  if (player.hasTag("kaw_vampire")) return say("§4", "vampire");
  const worn = player.getComponent("minecraft:equippable");
  const slot = ["Mainhand", ...Object.values(WORN)].map(name => worn.getEquipmentSlot(name)).find(s => s.hasItem() && isCursed(s.getItem()));
  if (!slot) return carries(player) ? say("§d", "sense") : say("§6", curseOf(worn.getEquipment("Mainhand")) ? "clean" : "greet");
  const stack = slot.getItem(), price = liftPrice(stack);
  if (!canAfford(player, price)) {
    return say("§6", "price", priceText(price));
  }
  pay(player, price, "priest");
  slot.setItem(lift(stack));
  refit(player);
  pose(priest, "blessing", true);
  later(50, () => priest.isValid && pose(priest, "blessing", false), "Segen");
  const at = player.location, dimension = player.dimension;
  sound(dimension, "block.bell.hit", priest.location, { volume: 0.8, pitch: 1.2 });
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
