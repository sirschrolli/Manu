// Handel unter Vampiren (wie VampireTrades in der Java-Mod): Ein wilder Vampir hat, was er bei sich trägt – Blut, Kerzen, einen Trank – und kauft Gold
// und Edelsteine. Was die Handwerker der Vampirdörfer zusätzlich führen, gibt `ask("vampire_offers", { profession })` her (für die Siedlung).
import { ItemStack, Potions, system } from "@minecraft/server";
import { answer } from "../../core/bus.js";
import { count, give, hand, pay, price, take, total } from "../../core/coins.js";
import { sound } from "../../core/fx.js";
import { list } from "../../core/menu.js";
import { actionbar, join, t } from "../../core/text.js";

const buy = (item, amount, price) => ({ item, amount, price });
const sell = (item, amount, price) => ({ item, amount, price, sell: true });
const own = name => `kingdomsatwar:${name}`, plain = name => `minecraft:${name}`;
/** Was jeder Handwerker für die Nacht dazu hat; der Wirt der Blutschenke führt nur das. */
const CRAFTS = {
  innkeeper: [buy(own("blood_vial"), 1, 24), buy(own("blood_vial"), 3, 66), buy(own("wine"), 1, 7), buy(own("meat_pie"), 2, 8), buy(own("cooked_venison"), 3, 9), buy(own("coffin"), 1, 70),
    sell(plain("glass_bottle"), 9, 8), sell(plain("beef"), 10, 6), sell(plain("porkchop"), 10, 6), sell(plain("sweet_berries"), 24, 5), sell(own("grapes"), 16, 6)],
  mason: [buy(own("coffin"), 1, 60), buy(plain("black_candle"), 3, 6)], herbalist: [buy(own("blood_vial"), 1, 28)], butcher: [buy(own("blood_vial"), 1, 26)],
  merchant: [buy(plain("soul_lantern"), 2, 8), buy(plain("red_candle"), 3, 6)],
};
answer("vampire_offers", ({ profession }) => CRAFTS[profession] ?? []);

const POTIONS = [["Invisibility", 30], ["Strength", 30], ["Healing", 26]];
/** Was ein wilder Vampir bei sich trägt; `seed` legt es fest. */
export function wandererOffers(seed) {
  const roll = seed % 4, offers = [buy(own("blood_vial"), 1, 32), buy(plain(seed & 8 ? "black_candle" : "red_candle"), 2, 5)];
  offers.push(roll < 3 ? { potion: POTIONS[roll][0], amount: 1, price: POTIONS[roll][1] } : buy(plain("ender_pearl"), 1, 32));
  offers.push(sell(plain("gold_ingot"), 3, 10), sell(plain("emerald"), 1, 6), sell(plain("amethyst_shard"), 6, 6));
  if (seed & 16) offers.push(sell(plain("diamond"), 1, 12));
  return offers;
}
function stackOf({ item, potion, amount }) {
  if (!potion) return new ItemStack(item, amount);
  try {
    return Potions.resolve(potion, "Consume");
  } catch {
    return new ItemStack("minecraft:potion", 1);
  }
}
const label = offer => {
  const stack = stackOf(offer);
  return join(offer.amount > 1 ? `${offer.amount}× ` : "", { translate: stack.localizationKey });
};
const KEY = "kaw:trade", LIMIT = 6, PAUSE = 12000;

/** Handel mit einem wilden Vampir: ein paar Geschäfte, dann hat er nichts mehr bei sich und braucht eine Weile. */
export async function openTrade(player, entity, name) {
  const state = JSON.parse(entity.getDynamicProperty(KEY) ?? "null") ?? { seed: Math.floor(Math.random() * 1e6), used: 0, closed: 0 };
  const save = () => entity.isValid && entity.setDynamicProperty(KEY, JSON.stringify(state));
  if (state.closed && system.currentTick >= state.closed) Object.assign(state, { seed: state.seed + 7919, used: 0, closed: 0 });
  save();
  if (state.used >= LIMIT) return actionbar(player, "§7", t("kaw.events.vampire.sold_out", name));
  const offers = wandererOffers(state.seed);
  return list(player, {
    title: join(name), body: t("kaw.events.vampire.trade", price(total(player))),
    entries: offers.map(offer => ({
      text: join(offer.sell ? "§1" : "§0", t(offer.sell ? "kaw.events.vampire.sell" : "kaw.events.vampire.buy", label(offer))),
      info: price(offer.price),
      icon: offer.item?.startsWith("kingdomsatwar:") ? `textures/kaw/item/${offer.item.slice(14)}` : undefined,
      run() {
        if (offer.sell) {
          if (count(player, offer.item) < offer.amount) return actionbar(player, "§7", t("kaw.events.vampire.nothing"));
          take(player, offer.item, offer.amount);
          give(player, offer.price, "vampire");
        } else {
          if (!pay(player, offer.price, "vampire")) return actionbar(player, "§7", t("kaw.events.festival.poor"));
          hand(player, stackOf(offer));
        }
        if (++state.used >= LIMIT) state.closed = system.currentTick + PAUSE;
        save();
        sound(player.dimension, "ARMOR_EQUIP_LEATHER", player.location, { volume: 1, pitch: 1 });
        return openTrade(player, entity, name);
      },
    })),
  });
}
