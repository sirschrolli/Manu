// Die Feldküche: ein Kessel über dem Feuer. Was man an Essen hineingibt, kocht zu Eintopf – gezählt nach Nährwert, gut fünfzig Mahlzeiten passen
// hinein. Mit einer Schüssel schöpft man sich einen Feldeintopf; Soldaten in der Nähe essen morgens warm statt aus dem Gepäck.
import { ItemStack, system, world } from "@minecraft/server";
import { block } from "../../core/components.js";
import { emit } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { particle, sound } from "../../core/fx.js";
import { book } from "../../core/store.js";
import { actionbar, t } from "../../core/text.js";
import { guard } from "../../core/time.js";
import { nutrition } from "../food.js";
import { MEAL } from "../army/types.js";
import { handOf } from "../touch.js";

const KITCHEN = "kingdomsatwar:field_kitchen", STEW = "kingdomsatwar:field_stew";
export const CAPACITY = 300, RANGE = 24;
/** „Welt|x,y,z“ -> Nährwert im Kessel */
const pots = book("kaw:kitchens", () => ({}));
const keyOf = (dimension, { x, y, z }) => `${dimension.id}|${x},${y},${z}`;

export const stock = (dimension, at) => pots.data[keyOf(dimension, at)] ?? 0;
export function setStock(dimension, at, value) {
  const key = keyOf(dimension, at), b = dimension.getBlock(at);
  pots.data[key] = Math.max(0, Math.min(CAPACITY, value));
  pots.touch();
  if (b?.typeId === KITCHEN) b.setPermutation(b.permutation.withState("kaw:stew", pots.data[key] >= MEAL));
}
/** Gibt bis zu `count` Stück hinein; das letzte darf ihn überlaufen lassen. Wie viele es waren. */
export function add(dimension, at, each, count) {
  const now = stock(dimension, at);
  if (each <= 0 || now >= CAPACITY) return 0;
  const taken = Math.min(count, Math.ceil((CAPACITY - now) / each));
  setStock(dimension, at, now + taken * each);
  return taken;
}
export function takeMeal(dimension, at) {
  const now = stock(dimension, at);
  if (now < MEAL) return false;
  setStock(dimension, at, now - MEAL);
  return true;
}

/** Alle Feldküchen im Umkreis: [{ at, meals }], die nächste zuerst. */
export function kitchensNear(dimension, at, radius = RANGE) {
  const out = [];
  for (const [key, value] of Object.entries(pots.data)) {
    const [world_, place] = key.split("|");
    if (world_ !== dimension.id) continue;
    const [x, y, z] = place.split(",").map(Number), far = Math.hypot(x - at.x, y - at.y, z - at.z);
    if (far <= radius) out.push({ at: { x, y, z }, meals: Math.floor(value / MEAL), far });
  }
  return out.sort((a, b) => a.far - b.far);
}
/** Ein Soldat isst warm; wahr, wenn eine Küche in Reichweite etwas im Kessel hat. */
export function kitchenMeal(dimension, at, f) {
  const kitchen = kitchensNear(dimension, at).find(k => k.meals > 0);
  if (!kitchen || !takeMeal(dimension, kitchen.at)) return false;
  sound(dimension, "random.eat", at, { volume: 0.6 });
  const lord = f?.side.lord && world.getEntity(f.side.lord);
  if (lord) emit("feat", { player: lord, id: "kingdoms/hot_meal" });
  return true;
}

const tell = (player, dimension, at) => {
  const meals = Math.floor(stock(dimension, at) / MEAL);
  actionbar(player, meals ? "§6" : "§c", meals ? t("camp.kingdomsatwar.kitchen.stock", meals) : t("camp.kingdomsatwar.kitchen.empty"));
};
function use({ player, block: b, dimension }) {
  if (!player) return;
  const at = b.location, item = handOf(player), slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), creative = player.getGameMode() === "Creative";
  const less = n => {
    if (creative) return;
    if (slot.amount > n) slot.amount -= n;
    else slot.setItem(undefined);
  };
  if (item?.typeId === "minecraft:bowl") {
    if (!takeMeal(dimension, at)) return tell(player, dimension, at);
    less(1);
    hand(player, new ItemStack(STEW));
    sound(dimension, "bottle.fill", at, { volume: 0.8, pitch: 0.8 });
    return tell(player, dimension, at);
  }
  const each = item && item.typeId !== STEW ? nutrition(item.typeId) : 0;
  if (!each) return tell(player, dimension, at);
  const bowl = /stew$|soup$/.test(item.typeId), taken = add(dimension, at, each, player.isSneaking ? item.amount : 1);
  if (!taken) return void actionbar(player, "§6", t("camp.kingdomsatwar.kitchen.full"));
  less(taken);
  if (bowl && !creative) hand(player, new ItemStack("minecraft:bowl", taken));
  sound(dimension, "random.splash", at, { volume: 0.5, pitch: 1.3 });
  particle(dimension, "splash", { x: at.x + 0.5, y: at.y + 0.75, z: at.z + 0.5 }, { count: 6, spread: 0.15, speed: 0.05 });
  return tell(player, dimension, at);
}
block("kingdomsatwar:field_kitchen", {
  onPlayerInteract: use,
  onPlace: ({ block: b, dimension }) => setStock(dimension, b.location, stock(dimension, b.location)),
  onBreak: ({ block: b, dimension }) => {
    delete pots.data[keyOf(dimension, b.location)];
    pots.touch();
  },
  // Das Feuer knistert, der Eintopf dampft
  onTick: ({ block: b, dimension }) => {
    const { x, y, z } = b.location, key = keyOf(dimension, b.location);
    if (pots.data[key] === undefined) setStock(dimension, b.location, 0);
    particle(dimension, "small_flame", { x: x + 0.5, y: y + 0.2, z: z + 0.5 }, { count: 2, spread: { x: 0.2, y: 0.02, z: 0.2 } });
    if (Math.random() < 0.5) particle(dimension, "smoke", { x: x + 0.5, y: y + 0.4, z: z + 0.5 }, { count: 1, spread: 0.2, speed: 0.02 });
    if (Math.random() < 0.3) sound(dimension, "block.campfire.crackle", b.location, { volume: 0.7, pitch: 0.6 + Math.random() * 0.7 });
    if (b.permutation.getState("kaw:stew")) particle(dimension, "white_smoke", { x: x + 0.5, y: y + 0.8, z: z + 0.5 }, { count: 2, spread: 0.12, speed: 0.02 });
  },
}, { holds: true });
// Geduckt mit Essen in der Hand meldet der Block nichts: Dann geht es über das Ereignis der Welt
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Feldküche", event => {
  const { player, block: b, isFirstEvent } = event;
  if (b.typeId !== KITCHEN || !player.isSneaking || !event.itemStack) return;
  event.cancel = true;
  if (isFirstEvent) system.run(() => player.isValid && use({ player, block: b, dimension: b.dimension }));
}));
