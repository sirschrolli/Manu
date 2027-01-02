// Handel unter Vampiren (wie VampireTrades in der Java-Mod): Ein wilder Vampir hat, was er bei sich trägt – Blut, Kerzen, einen Trank – und kauft Gold
// und Edelsteine. Fenster, Preise und Pausen sind die aller Händler (core/trade.js). Was die Handwerker der Vampirdörfer zusätzlich führen, gibt
// `ask("vampire_offers", { profession })` her (für die Siedlung).
import { answer } from "../../core/bus.js";
import { offer, openTrade as openShop } from "../../core/trade.js";
import { t } from "../../core/text.js";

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

const POTIONS = [["invisibility", 30], ["strength", 30], ["healing", 26]];
/** Was ein wilder Vampir bei sich trägt (Zeilen wie in data/town_trades.js); `seed` legt es fest. */
export function wandererOffers(seed) {
  const roll = seed % 4, [kind, price] = POTIONS[roll] ?? [];
  const goods = kind ? [plain("potion"), 1, { l: `potion_${kind}` }] : [plain("ender_pearl"), 1];
  return [
    [null, 32, [own("blood_vial"), 1], 0], [null, 5, [plain(seed & 8 ? "black_candle" : "red_candle"), 2], 0], [null, price ?? 32, goods, 0],
    [[plain("gold_ingot"), 3], 0, null, 10], [[plain("emerald"), 1], 0, null, 6], [[plain("amethyst_shard"), 6], 0, null, 6], ...(seed & 16 ? [[[plain("diamond"), 1], 0, null, 12]] : []),
  ].map(offer);
}
const SEED = "kaw:trade_seed", VOICE = "kaw.entity.vampire.ambient";
/** Handel mit einem wilden Vampir. */
export function openTrade(player, entity, name) {
  if (entity.getDynamicProperty(SEED) === undefined) entity.setDynamicProperty(SEED, Math.floor(Math.random() * 1e6));
  return openShop(player, entity, { kind: "vampire", title: name, job: t("entity.kingdomsatwar.vampire.trader"), remark: t("kaw.events.vampire.trade"), offers: wandererOffers(entity.getDynamicProperty(SEED)), voices: { open: VOICE, yes: VOICE, no: "kaw.entity.vampire.hurt" } });
}
