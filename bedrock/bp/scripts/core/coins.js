// Münzen: 9 Bronze sind ein Silber, 9 Silber ein Gold; alle Preise in Bronze. Bezahlt wird mit allen Münzen im Inventar – erst Bronze, dann
// Silber, zuletzt Gold; reicht es nicht genau, wird gewechselt. Wer im Kreativmodus spielt, bezahlt nichts.
import { GameMode, ItemStack } from "@minecraft/server";
import { emit } from "./bus.js";
import { join, t } from "./text.js";

export const COINS = [
  { id: "bronze", item: "kingdomsatwar:bronze_coin", value: 1, color: "§6" },
  { id: "silver", item: "kingdomsatwar:silver_coin", value: 9, color: "§7" },
  { id: "gold", item: "kingdomsatwar:gold_coin", value: 81, color: "§e" },
];

const free = player => player.getGameMode() === GameMode.Creative;

/** Alle Plätze, die zählen: Inventar und zweite Hand. */
function* places(player) {
  const bag = player.getComponent("minecraft:inventory").container;
  for (let i = 0; i < bag.size; i++) yield bag.getSlot(i);
  const hand = player.getComponent("minecraft:equippable")?.getEquipmentSlot("Offhand");
  if (hand) yield hand;
}

export function count(player, id) {
  let n = 0;
  for (const slot of places(player)) if (slot.hasItem() && slot.typeId === id) n += slot.amount;
  return n;
}

/** Nimmt höchstens `n` Stück und gibt zurück, wie viele es waren. */
export function take(player, id, n) {
  let rest = n;
  for (const slot of places(player)) {
    if (rest <= 0) break;
    if (!slot.hasItem() || slot.typeId !== id) continue;
    const some = Math.min(rest, slot.amount);
    if (some === slot.amount) slot.setItem(undefined);
    else slot.amount -= some;
    rest -= some;
  }
  return n - rest;
}

/** Im Kreativmodus hebt man auch mit vollen Taschen alles auf, was vor den Füßen liegt, und dann ist es fort: Dort liegt es zwei Schritte weiter. */
function apart(player) {
  const { x, y, z } = player.location, look = player.getViewDirection(), flat = Math.hypot(look.x, look.z) || 1;
  return { x: x + look.x / flat * 2.5, y: y + 0.5, z: z + look.z / flat * 2.5 };
}
/**
 * Räumt ein wie Java: erst angefangene Stapel auffüllen, dann der erste freie Platz. (`container.addItem` nimmt, was zuerst kommt – vor einem
 * Stapel weiter hinten also den leeren Platz davor.) Gibt zurück, was nicht hineinpasst; `stack` bleibt, wie er war.
 */
export function stash(container, stack) {
  let rest = stack;
  if (stack.maxAmount > 1) for (let i = 0; i < container.size; i++) {
    const slot = container.getSlot(i), room = slot.hasItem() && slot.typeId === stack.typeId ? stack.maxAmount - slot.amount : 0;
    if (room <= 0 || !slot.isStackableWith(stack)) continue;
    const some = Math.min(room, rest.amount), left = rest.amount - some;
    slot.amount += some;
    if (!left) return undefined;
    rest = stack.clone();
    rest.amount = left;
  }
  return container.addItem(rest);
}
/** Legt Gegenstände ins Inventar; was nicht passt, fällt vor die Füße. */
export function hand(player, stack) {
  const rest = stash(player.getComponent("minecraft:inventory").container, stack);
  if (rest) player.dimension.spawnItem(rest, free(player) ? apart(player) : player.location);
}

export const total = player => COINS.reduce((sum, coin) => sum + count(player, coin.item) * coin.value, 0);

export const canAfford = (player, price) => price <= 0 || free(player) || total(player) >= price;

/** Bezahlt `price` Bronze (mit Wechselgeld). `false`, und nichts fehlt, wenn das Geld nicht reicht. */
export function pay(player, price, reason) {
  if (price <= 0 || free(player)) return true;
  const have = COINS.map(coin => count(player, coin.item));
  if (COINS.reduce((sum, coin, i) => sum + have[i] * coin.value, 0) < price) return false;
  let rest = price;
  const use = COINS.map((coin, i) => {
    const n = Math.min(have[i], Math.ceil(Math.max(rest, 0) / coin.value));
    rest -= n * coin.value;
    return n;
  });
  COINS.forEach((coin, i) => take(player, coin.item, use[i]));
  if (rest < 0) put(player, -rest);
  emit("coins", { player, amount: -price, reason });
  return true;
}

/** Ein Betrag in Münzen, die größten zuerst: [{ coin, n }] */
export const split = amount => {
  let rest = Math.max(0, Math.floor(amount));
  return [...COINS].reverse().map(coin => {
    const n = Math.floor(rest / coin.value);
    rest -= n * coin.value;
    return { coin, n };
  });
};

/** Ein Betrag als Stapel, größte Münzen zuerst. */
export function stacks(amount) {
  const out = [];
  for (const { coin, n } of split(amount)) for (let left = n; left > 0; left -= 64) out.push(new ItemStack(coin.item, Math.min(64, left)));
  return out;
}

const put = (player, amount) => stacks(amount).forEach(stack => hand(player, stack));

/** Gibt `amount` Bronze in möglichst großen Münzen. */
export function give(player, amount, reason) {
  if (amount <= 0) return;
  put(player, amount);
  emit("coins", { player, amount, reason });
}

/** „1 Gold 4 Silber 5 Bronze“, jede Münze in ihrer Farbe; „0 Bronze“ für nichts. */
export function price(amount, color) {
  const parts = split(amount).filter(({ n }) => n);
  if (!parts.length) return join(color ?? "§6", t("coin.kingdomsatwar.bronze", 0), "§r");
  return join(...parts.flatMap(({ coin, n }, i) => [i ? " " : "", color ?? coin.color, t(`coin.kingdomsatwar.${coin.id}`, n), "§r"]));
}
/** Was etwas kostet, auf einem Knopf: wie `price`, nur heißt nichts hier „umsonst“. */
export const charge = (amount, color) => (amount ? price(amount, color) : join("§2", t("kaw.coins.free"), "§r"));
