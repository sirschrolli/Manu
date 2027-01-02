// Wer in Siedlungen und Dörfern handelt. Das Fenster ist für alle Händler der Mod dasselbe (core/trade.js); hier steht, wer was führt, was erst beim
// Handel entsteht (Karten, Rezepte), was Fische und der Fischbeutel kosten und dass jemand nach seiner Pause andere Waren hat.
//
//   traderOf("kingdomsatwar:villager", wesen => ({ kind: "villager/baker", name, sort, woman, … }))      meldet eine Art Händler an (undefined: er handelt nicht)
//   openShop(player, wesen)                                                                           öffnet seinen Laden
//
// Was er noch sagen darf: offers (weitere Angebote, Zeilen wie in data/town_trades.js), first(player) (eigene besondere Angebote, vor allen anderen:
// { special, get, pay, earn: 0, name, icon }), extra(player) (Einträge ganz oben), voices, free(player), make({ player, entity, offer }) für die besonderen.

import { answer, on } from "../core/bus.js";
import { bodyOf } from "../core/mind.js";
import { join, lines, t, actionbar } from "../core/text.js";
import { offer, openTrade, shop } from "../core/trade.js";
import { recipeCard } from "../craft/kitchen.js";
import { chart } from "../finds/maps.js";
import { bagOf, capacity, fishCount, takeFish, upgrade, upgradePrice } from "../fishing/bag.js";
import { freshStock } from "./fresh.js";
import { welcome } from "./people.js";

const kinds = new Map();
export const traderOf = (id, describe) => void kinds.set(id, describe);
export const describe = entity => kinds.get(entity.typeId)?.(entity);

const MAPS = { seal_map: "seal_circle", nest_map: "nest", realm_map: "realm", village_map: "village", tower_map: "mage_tower", dig_map: "dig_site", dungeon_map: "dungeon" };
const RARITY = ["common", "uncommon", "rare", "epic", "legendary"];
const fishOf = special => (special?.startsWith("sell_fish_") ? RARITY.indexOf(special.slice(10)) : -1);

/** Aus welchem Zufall seine Waren gerade stammen (fresh.js): Nach jeder Pause sind es andere. */
function variantOf(entity) {
  let own;
  try {
    own = JSON.parse(entity.getDynamicProperty("kaw:stock") ?? "null");
  } catch {
    own = undefined;
  }
  const { wait, n } = shop(entity);
  if (!own || own.closed && !wait) {
    own = { v: Math.floor(Math.random() * 0x7fffffff), closed: false };
    entity.setDynamicProperty("kaw:stock", JSON.stringify(own));
  }
  return { v: own.v, wait, n };
}
on("traded", ({ trader }) => {
  if (!trader.isValid || !kinds.has(trader.typeId) || !shop(trader).wait) return;
  const own = JSON.parse(trader.getDynamicProperty("kaw:stock") ?? "{}");
  trader.setDynamicProperty("kaw:stock", JSON.stringify({ ...own, closed: true }));
});

/** Seine Angebote für diesen Spieler. */
export function offersFor(player, entity, trader = describe(entity)) {
  const { v } = variantOf(entity), all = [...(trader.first?.(player) ?? []), ...freshStock(trader.kind, v), ...(trader.offers ?? []).map(offer)];
  return all.map(found => {
    if (found.special === "fish_bag_upgrade") {
      const bag = bagOf(player), level = bag?.level ?? 0;                   // (die Stufen zählen ab eins: Aus dem neuen Beutel wird Stufe 2)
      return { ...found, pay: upgradePrice(level), name: t("trade.kingdomsatwar.fish_bag_upgrade", level + 2, capacity(level + 1)), note: t("item.kingdomsatwar.fish_bag.upgrade_hint"), icon: "textures/kaw/item/fish_bag",
        lack: bag ? undefined : t("gui.kingdomsatwar.trade.missing_bag") };
    }
    const rarity = fishOf(found.special);
    return rarity < 0 ? found : { ...found, rarity, special: undefined, name: t(`trade.kingdomsatwar.fish.${RARITY[rarity]}`), hint: anyFish() };
  }).filter(Boolean);
}
const anyFish = () => lines(t("trade.kingdomsatwar.fish.any"), join("§8", t("trade.kingdomsatwar.fish.from")));

/** Was erst beim Handel entsteht. */
async function make({ player, trader: entity, offer: found }, own) {
  const { special } = found;
  if (MAPS[special]) {
    if (entity.dimension.id !== "minecraft:overworld") return { no: t("message.kingdomsatwar.trade.no_target") };
    actionbar(player, "§7", t("kaw.town.trade.drawing"));
    return await chart(MAPS[special], { from: entity.location }) ?? { no: t(`message.kingdomsatwar.trade.${special === "dungeon_map" ? "no_dungeon" : "no_target"}`) };
  }
  if (special === "fish_bag_upgrade") return bagOf(player) ? upgrade(player) !== false : { no: t("gui.kingdomsatwar.trade.missing_bag") };
  if (special.startsWith("recipe:")) return recipeCard(special.slice(7));
  return own?.({ player, entity, offer: found });
}

export function openShop(player, entity) {
  const trader = describe(entity);
  if (!trader) return undefined;
  const fishy = freshStock(trader.kind, variantOf(entity).v).some(({ special }) => fishOf(special) >= 0);
  return openTrade(player, entity, {
    kind: trader.kind, woman: trader.woman, voices: trader.voices, about: trader.about, remark: fishy ? anyFish() : undefined, title: trader.sort ? join(trader.name, " – ", trader.sort) : trader.name, who: trader.name, job: trader.sort,
    offers() {
      const body = bodyOf(entity);
      if (body) welcome(body, player);                                     // solange er bedient, geht er nicht weg
      return offersFor(player, entity, trader);
    },
    extra: () => (trader.extra?.(player) ?? []).filter(Boolean),
    stock: (_, found) => (found.rarity === undefined ? undefined : fishCount(player, found.rarity)),
    take: (_, found, n) => takeFish(player, found.rarity, n),
    make: order => make(order, trader.make),
  });
}
answer("trade_free", ({ player, trader }) => (kinds.has(trader.typeId) ? describe(trader)?.free?.(player) || undefined : undefined));
