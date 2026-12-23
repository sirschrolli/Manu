// Handel mit Münzen: ein Fenster für alle Händler – Bürger, Dorfbewohner, Reisende, Wanderer, Meervolk … Ansehen macht billiger, nach sechzehn
// Geschäften schließt ein Laden für drei Stunden (echte Zeit). Preise wie in der Java-Mod: kaufen ×1,5, verkaufen ×0,7, Karten doppelt.
//
//   traderOf(kennung des Wesens, wesen => ({ key: "villager/baker", name, sort, voice, extra(player) }))    meldet eine Art Händler an
//   openTrade(player, wesen)                                                                                öffnet den Laden
import { system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { canAfford, count, give, hand, pay, price, take, total } from "../core/coins.js";
import { sound } from "../core/fx.js";
import { list } from "../core/menu.js";
import { stat } from "../core/stats.js";
import { actionbar, join, lines, t, tell } from "../core/text.js";
import { OFFERS, TRADERS } from "../data/town_trades.js";
import { bagOf, takeFish, upgrade } from "../fishing/bag.js";
import { isMapOffer, mapFor } from "./placemaps.js";
import { addReputation, discount as rankDiscount } from "./reputation.js";
import { GAIN } from "./types.js";
import { itemNameOf, makeWare, wareIcon, wareName } from "./wares.js";

const LIMIT = 16, PAUSE = 180, BUY = 1.5, SELL = 0.7, MAP = 2, RANGE = 8;
const RARITY = ["common", "uncommon", "rare", "epic", "legendary"];
const creative = player => player.getGameMode() === "Creative";

const kinds = new Map();
export const traderOf = (id, describe) => void kinds.set(id, describe);

/** Stand eines Ladens, am Wesen gespeichert: { v: Spielart, n: Geschäfte, until: wieder offen (Uhrzeit in ms) } */
function book(entity) {
  let state;
  try {
    state = JSON.parse(entity.getDynamicProperty("kaw:shop") ?? "{}");
  } catch {
    state = {};
  }
  state.v ??= Math.floor(Math.random() * 1000);
  state.n ??= 0;
  if (state.until && Date.now() >= state.until) state.until = 0, state.n = 0;
  return state;
}
const keep = (entity, state) => entity.setDynamicProperty("kaw:shop", JSON.stringify(state));

/** Alle Angebote eines Händlers: [gibt, Münzen, bekommt, Münzen, Besonderes] */
export function offersOf(entity, trader = kinds.get(entity.typeId)?.(entity)) {
  if (!trader) return [];
  const all = TRADERS[trader.key], state = book(entity);
  keep(entity, state);
  return [...(all ? all[state.v % all.length].map(i => OFFERS[i]) : []), ...(trader.offers ?? [])];
}

/** Nachlass in Prozent: Ansehen, Feilschen, eigenes Marktrecht. */
export const discountFor = (player, trader) => rankDiscount(player) + Math.round((stat(player, "haggle") || 0) * 100) + (trader?.discount?.(player) ?? 0);
export const payFor = (base, percent, factor = BUY) => (base <= 0 ? 0 : Math.max(1, Math.round(base * factor * (100 - percent) / 100)));
export const earnFor = (base, percent) => (base <= 0 ? 0 : Math.max(1, Math.round(base * SELL * (100 + Math.floor(percent / 2)) / 100)));

const fishOf = special => (special?.startsWith("sell_fish_") ? RARITY.indexOf(special.slice(10)) : -1);

/** Ein Angebot mit Preisen für diesen Spieler. */
function priced(player, trader, [gives, coins, gets, earns, special]) {
  const percent = discountFor(player, trader), free = trader.free?.(player);
  if (special === "fish_bag_upgrade") {
    const bag = bagOf(player);
    if (!bag) return undefined;
    return { special, pay: free ? 0 : payFor(bag.price, percent), text: t("trade.kingdomsatwar.fish_bag_upgrade", bag.level + 1, bag.capacity + 32), icon: "textures/kaw/item/fish_bag" };
  }
  const out = { gives, gets, special, pay: free ? 0 : payFor(coins, percent, isMapOffer(special) ? BUY * MAP : BUY), earn: earnFor(earns, percent) };
  const rarity = fishOf(special);
  if (rarity >= 0) return { ...out, rarity, text: join(t(`trade.kingdomsatwar.fish.${RARITY[rarity]}`), gives[1] > 1 ? ` ×${gives[1]}` : ""), icon: wareIcon(gives) };
  if (gets) return { ...out, text: join(wareName(gets), gets[1] > 1 ? ` ×${gets[1]}` : ""), icon: isMapOffer(special) ? "textures/items/map_filled" : wareIcon(gets) };
  return { ...out, text: join(wareName(gives), gives[1] > 1 ? ` ×${gives[1]}` : ""), icon: wareIcon(gives) };
}

/** Warum es gerade nicht geht (Schlüssel) oder undefined. */
function obstacle(player, offer) {
  if (creative(player)) return undefined;
  if (offer.gives && !(offer.rarity >= 0) && count(player, offer.gives[0]) < offer.gives[1]) return "missing_items";
  if (!canAfford(player, offer.pay)) return "missing_coins";
  return undefined;
}

const minutes = ms => Math.ceil(ms / 60000);
const duration = m => (m >= 90 ? t("gui.kingdomsatwar.trade.hours", Math.round(m / 60)) : t("gui.kingdomsatwar.trade.minutes", m));

export async function openTrade(player, entity, page = 0) {
  const trader = kinds.get(entity.typeId)?.(entity);
  if (!trader || !entity.isValid) return undefined;
  trader.serve?.(player);
  const state = book(entity), all = offersOf(entity, trader).map(o => priced(player, trader, o)).filter(Boolean), percent = discountFor(player, trader);
  const title = trader.sort ? join(trader.name, " – ", trader.sort) : trader.name, body = [join(t("gui.kingdomsatwar.town.purse"), " ", price(total(player)))];
  if (trader.free?.(player)) body.push(join("§6", t("gui.kingdomsatwar.trade.free"), "§r"));
  else if (percent) body.push(t("gui.kingdomsatwar.trade.discount", percent));
  if (state.until) {
    body.push("", join("§4", t("gui.kingdomsatwar.trade.closed"), "§r"), t("gui.kingdomsatwar.trade.opens_in", duration(minutes(state.until - Date.now()))));
    return list(player, { title, body: lines(...body, ""), entries: [...extras(player, entity, trader)] });
  }
  body.push(t("gui.kingdomsatwar.trade.left", LIMIT - state.n), "");
  const buying = all.filter(o => !o.earn && !(o.rarity >= 0)), selling = all.filter(o => o.earn || o.rarity >= 0);
  const line = o => {
    const why = obstacle(player, o);
    return {
      text: join(why ? "§8" : "", o.text),
      info: join(o.earn ? "§2+ " : "", o.earn ? price(o.earn) : price(o.pay), why ? join(" §4· ", t(`gui.kingdomsatwar.trade.${why}`)) : "", o.gives && o.pay ? join(" + ", wareName(o.gives)) : ""),
      icon: o.icon,
      run: async () => {
        const result = deal(player, entity, trader, o);
        if (result !== "done") actionbar(player, "§c", t(`message.kingdomsatwar.trade.${result}`));
        return openTrade(player, entity, page);
      },
    };
  };
  return list(player, {
    title,
    body: lines(...body),
    entries: [
      ...extras(player, entity, trader),
      buying.length > 0 && selling.length > 0 && { text: join("§l", t("kaw.town.trade.buy")) },
      ...buying.map(line),
      buying.length > 0 && selling.length > 0 && { text: join("§l", t("kaw.town.trade.sell")) },
      ...selling.map(line),
    ],
  });
}
const extras = (player, entity, trader) => (trader.extra?.(player, entity) ?? []).filter(Boolean);

/** Schließt ein Geschäft ab: „done“ oder der Grund, warum nicht (message.kingdomsatwar.trade.*). */
export function deal(player, entity, trader, offer) {
  if (!entity.isValid || !player.isValid) return "nothing";
  const p = player.location, e = entity.location;
  if (Math.hypot(p.x - e.x, p.y - e.y, p.z - e.z) > RANGE) return "too_far";
  const state = book(entity);
  if (state.until) return "closed";
  const why = obstacle(player, offer);
  if (why) return why;
  let goods;
  if (offer.special === "fish_bag_upgrade") {
    if (!bagOf(player)) return "nothing";
  } else if (isMapOffer(offer.special)) {
    goods = mapFor(offer.special, e, entity.dimension);
    if (!goods) {
      tell(player, "§7", t(`message.kingdomsatwar.trade.${offer.special === "dungeon_map" ? "no_dungeon" : "no_target"}`));
      return "nothing";
    }
  } else if (offer.make) {
    goods = offer.make(player);
    if (!goods) return "nothing";
  } else if (offer.gets) {
    goods = makeWare(offer.gets);
    if (!goods) return "nothing";
  }
  // bezahlen
  if (offer.rarity >= 0) {
    if (!creative(player) && !takeFish(player, offer.rarity, offer.gives[1])) return "missing_items";
  } else if (offer.gives && !creative(player)) take(player, offer.gives[0], offer.gives[1]);
  if (!pay(player, offer.pay, "trade")) return "missing_coins";
  if (offer.special === "fish_bag_upgrade") upgrade(player);
  // bekommen
  if (goods) {
    let left = (offer.gets?.[1] ?? goods.amount) - goods.amount;
    hand(player, goods.clone());
    for (; left > 0; left -= goods.maxAmount) {
      const more = goods.clone();
      more.amount = Math.min(left, goods.maxAmount);
      hand(player, more);
    }
  }
  if (offer.earn) give(player, offer.earn, "trade");
  // jedes Geschäft zählt
  state.n++;
  if (state.n >= LIMIT) state.until = Date.now() + PAUSE * 60000;
  keep(entity, state);
  addReputation(player, GAIN.trade);
  emit("trade", { player, entity, key: trader.key });
  emit("feat", { player, id: "trade" });
  if (trader.voice) sound(entity.dimension, trader.voice, e, { volume: 0.6 });
  sound(player.dimension, "random.orb", p, { volume: 0.4, pitch: 0.7 });
  if (state.until) tell(player, "§6", t("message.kingdomsatwar.trade.closing", trader.name, PAUSE));
  trader.traded?.(player, offer);
  return "done";
}
export { itemNameOf, system };
