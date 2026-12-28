// Fischbeutel: Wer ihn bei sich trägt, dem wandert jeder Fang hinein. Er fasst 64 Fische, je Erweiterung (beim Fischer) 32 mehr.
//
// Für die Siedlung (Fischer): bagOf(player) -> { level, capacity, total } oder undefined, upgradePrice(level) in Bronze, upgrade(player) -> wahr/falsch,
// takeFish(player, rarity, count) -> wahr, wenn so viele Fische dieser Seltenheit aus Beutel und Inventar genommen wurden.
import { fishName, fishStack, refresh } from "./stack.js";
import { price, stash } from "../core/coins.js";
import { loreLines, relore } from "../core/lore.js";
import { sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { buyPrice, discount } from "../core/trade.js";
import { rand } from "../core/vec.js";
import { slots } from "../craft/bag.js";
import { find, isFish, numberOf, RARITIES, speciesOf } from "./kinds.js";
import { pictured } from "../core/board.js";
import { showBag } from "./board.js";
import { bookMenu, picture } from "./book.js";

export const BAG = "kingdomsatwar:fish_bag", KEY = "kaw:bag";
export const capacity = level => 64 + 32 * Math.max(0, level);
export const upgradePrice = level => Math.min(1000000, Math.round(12 * 1.16 ** Math.max(0, level)));
export const contents = stack => JSON.parse(stack?.getDynamicProperty(KEY) ?? '{"level":0,"fish":{}}');
export const totalOf = bag => Object.values(bag.fish).reduce((sum, n) => sum + n, 0);
const COLORS = ["§f", "§a", "§b", "§d", "§6"];

loreLines("Fischbeutel", 30, stack => {
  if (stack.typeId !== BAG) return [];
  const bag = contents(stack), all = sorted(bag);
  return [
    join("§7", t("item.kingdomsatwar.fish_bag.level", bag.level + 1)), join("§e", t("item.kingdomsatwar.fish_bag.fill", totalOf(bag), capacity(bag.level))),
    ...all.slice(0, 5).map(({ fish, count }) => join(COLORS[fish.rarity], fishName(fish.id), `§7 ×${count}`)),
    ...(all.length > 5 ? [join("§8", t("item.kingdomsatwar.fish_bag.more", all.length - 5))] : []),
  ];
});
const sorted = bag => Object.entries(bag.fish).map(([id, count]) => ({ fish: find(id), count })).filter(e => e.fish).sort((a, b) => b.fish.rarity - a.fish.rarity || numberOf(a.fish.id) - numberOf(b.fish.id));

const bagSlots = player => slots(player).filter(slot => slot.hasItem() && slot.typeId === BAG);
function save(slot, bag) {
  const stack = slot.getItem();
  stack.setDynamicProperty(KEY, JSON.stringify(bag));
  slot.setItem(relore(stack));
}

/** Legt Fische in die Beutel des Spielers und gibt zurück, wie viele hineinpassten; `undefined`: Er hat keinen. */
export function deposit(player, id, count = 1) {
  const bags = bagSlots(player);
  if (!bags.length) return undefined;
  let left = count;
  for (const slot of bags) {
    const bag = contents(slot.getItem()), put = Math.min(left, capacity(bag.level) - totalOf(bag));
    if (put <= 0) continue;
    bag.fish[id] = (bag.fish[id] ?? 0) + put;
    save(slot, bag);
    left -= put;
    if (!left) break;
  }
  return count - left;
}

/** Der Beutel raschelt wie Minecrafts Bündel. */
export const rustle = (player, what, volume = 1, pitch = 1) => sound(player.dimension, `bundle.${what}`, player.location, { volume, pitch });

/** Nimmt höchstens `count` einer Art heraus ins Inventar. */
function withdraw(player, slot, id, count) {
  const bag = contents(slot.getItem()), want = Math.min(count, bag.fish[id] ?? 0), bagOfPlayer = player.getComponent("minecraft:inventory").container;
  let moved = 0;
  refresh(bagOfPlayer);
  while (moved < want) {
    const stack = fishStack(id, Math.min(want - moved, 64)), rest = stash(bagOfPlayer, stack);
    moved += stack.amount - (rest?.amount ?? 0);
    if (rest) break;
  }
  if (moved) {
    if (bag.fish[id] > moved) bag.fish[id] -= moved;
    else delete bag.fish[id];
    save(slot, bag);
    rustle(player, "remove_one", 0.8, rand(0.9, 1.2));
  }
  if (moved < want) actionbar(player, "§7", t("message.kingdomsatwar.fish_bag.inventory_full"));
  return moved;
}

/** Alle losen Fische aus dem Inventar in den Beutel; gibt zurück, wie viele hineinpassten. */
export function stow(player) {
  let moved = 0;
  for (const slot of slots(player)) {
    const stack = slot.hasItem() && isFish(slot.typeId) ? slot.getItem() : undefined, fish = stack && speciesOf(stack);
    if (!fish) continue;
    const put = deposit(player, fish.id, stack.amount) ?? 0;
    if (put >= stack.amount) slot.setItem(undefined);
    else if (put) slot.amount = stack.amount - put;
    moved += put;
    if (put < stack.amount) break;                                      // voll
  }
  rustle(player, moved ? "insert" : "insert_fail", 0.8, rand(0.8, 1.2));
  return moved;
}

/** Eine Art im Beutel: einen, einen Stapel oder alle herausnehmen. */
function openFish(player, id) {
  const slot = bagSlots(player)[0], count = slot && contents(slot.getItem()).fish[id], fish = find(id);
  if (!count) return open(player);
  const take = n => () => (withdraw(player, slot, id, n), openFish(player, id));
  return list(player, {
    title: fishName(id), body: lines(join(COLORS[fish.rarity], t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`)), `×${count}`), picture: picture(fish, true),
    entries: [
      { text: t("kaw.bag.one"), icon: picture(fish, true), run: take(1) }, count > 1 && { text: t("kaw.bag.stack", Math.min(64, count)), icon: picture(fish, true), run: take(64) },
      count > 64 && { text: t("kaw.bag.all", count), icon: picture(fish, true), run: take(count) }, { text: t("kaw.menu.back"), run: () => open(player) },
    ],
  });
}

/** Mit Maus oder Controller: der Beutel mit seinen Fächern wie in Java (board.js). Nach jedem Griff bleibt er offen. */
function pictureOf(player, slot, bag, all, loose, portion) {
  const again = (n = portion) => open(player, n);
  return showBag(player, { level: bag.level, total: totalOf(bag), capacity: capacity(bag.level), next: { room: capacity(bag.level + 1), price: buyPrice(upgradePrice(bag.level), discount(player, player)) }, fish: all, loose }, {
    again, book: () => bookMenu(player), take: (id, n) => (withdraw(player, slot, id, n), again()),
    all: () => {
      for (const { fish, count } of all) if (withdraw(player, slot, fish.id, count) < count) break;
      return again();
    },
    stow: () => {
      if (stow(player) < loose) actionbar(player, "§7", t("message.kingdomsatwar.fish_bag.full"));
      return again();
    },
  }, portion);
}
function open(player, portion) {
  const slot = bagSlots(player)[0];
  if (!slot) return undefined;
  const bag = contents(slot.getItem()), all = sorted(bag), loose = slots(player).filter(s => s.hasItem() && isFish(s.typeId)).reduce((sum, s) => sum + s.amount, 0);
  if (pictured(player)) return pictureOf(player, slot, bag, all, loose, portion);
  return list(player, {
    icons: true, title: t("gui.kingdomsatwar.fish_bag.title"),
    body: lines(join(t("gui.kingdomsatwar.fish_bag.level", bag.level + 1), "  ", t("gui.kingdomsatwar.fish_bag.fill", totalOf(bag), capacity(bag.level))),
      join("§7", t(all.length ? "kaw.bag.hint" : "gui.kingdomsatwar.fish_bag.empty")), join("§8", t("gui.kingdomsatwar.fish_bag.next", capacity(bag.level + 1)), " ", price(buyPrice(upgradePrice(bag.level), discount(player, player))))),       // (ohne Händler: Ansehen und Feilschen)
    entries: [
      { text: t("gui.kingdomsatwar.fish_bag.book"), icon: "textures/kaw/item/chronicle", run: () => bookMenu(player) },
      all.length > 0 && { text: t("gui.kingdomsatwar.fish_bag.take_all"), run: () => {
        for (const { fish, count } of all) if (withdraw(player, slot, fish.id, count) < count) break;
        return undefined;
      } },
      loose > 0 && { text: t("kaw.bag.stow", loose), icon: "textures/kaw/item/fish_bag", run: () => {
        if (stow(player) < loose) actionbar(player, "§7", t("message.kingdomsatwar.fish_bag.full"));
        return open(player);
      } },
      ...all.slice(0, 80).map(({ fish, count }) => ({
        text: join(fishName(fish.id), ` ×${count}`), icon: picture(fish, true), info: t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), run: () => openFish(player, fish.id),
      })),
      all.length > 80 && { text: join("§7", t("item.kingdomsatwar.fish_bag.more", all.length - 80)) },
    ],
  });
}
onUse(guard("Fischbeutel", ({ source, itemStack }) => {
  if (itemStack.typeId === BAG) soon(() => {
    if (source.isValid) rustle(source, "drop_contents", 0.7);
    return open(source);
  }, "Fischbeutel");
}));

export const openBag = open;

// ------------------------------------------------------------------------------------------- für den Fischer
export function bagOf(player) {
  const slot = bagSlots(player)[0];
  if (!slot) return undefined;
  const bag = contents(slot.getItem());
  return { level: bag.level, capacity: capacity(bag.level), total: totalOf(bag), price: upgradePrice(bag.level) };
}
export function upgrade(player) {
  const slot = bagSlots(player)[0];
  if (!slot) return false;
  const bag = contents(slot.getItem());
  bag.level++;
  save(slot, bag);
  return true;
}
const ofRarity = rarity => id => find(id)?.rarity === rarity;
const looseFish = (player, rarity) => slots(player).filter(slot => slot.hasItem() && isFish(slot.typeId) && speciesOf(slot.getItem())?.rarity === rarity);
/** Wie viele Fische dieser Seltenheit jemand bei sich hat – im Beutel und lose. */
export function fishCount(player, rarity) {
  const fits = ofRarity(rarity);
  return looseFish(player, rarity).reduce((sum, slot) => sum + slot.amount, 0)
    + bagSlots(player).reduce((sum, slot) => sum + Object.entries(contents(slot.getItem()).fish).reduce((n, [id, c]) => n + (fits(id) ? c : 0), 0), 0);
}
/** Fische einer Seltenheit (0 bis 4) verkaufen: erst lose aus dem Inventar, dann aus den Beuteln – dort zuerst die Art, von der er am meisten hat (Einzelstücke bleiben ihm am längsten). */
export function takeFish(player, rarity, count) {
  if (fishCount(player, rarity) < count) return false;
  const fits = ofRarity(rarity);
  let left = count;
  for (const slot of looseFish(player, rarity)) {
    if (!left) return true;
    const some = Math.min(left, slot.amount);
    left -= some;
    if (some === slot.amount) slot.setItem(undefined);
    else slot.amount -= some;
  }
  for (const slot of bagSlots(player)) {
    if (!left) return true;
    const bag = contents(slot.getItem());
    for (const [id, own] of Object.entries(bag.fish).filter(([id]) => fits(id)).sort((a, b) => b[1] - a[1])) {
      if (!left) break;
      const some = Math.min(left, own);
      left -= some;
      if (own > some) bag.fish[id] = own - some;
      else delete bag.fish[id];
    }
    save(slot, bag);
  }
  return true;
}
