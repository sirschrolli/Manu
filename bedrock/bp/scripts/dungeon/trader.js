// Der Goblin-Händler: Am Fuß der Wendeltreppe hat auf der zweiten und der vierten Ebene ein Goblin seinen Stand. Er verkauft, was man da unten braucht –
// teuer, aber er ist eben der Einzige. Er rührt sich nicht von der Stelle, und nichts kann ihm etwas anhaben. Nach einer Pause hat er andere Waren.
import { pose } from "../core/body.js";
import { on } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { t } from "../core/text.js";
import { offer, openTrade, shop } from "../core/trade.js";
import { report } from "../core/time.js";
import { knows, recipeCard } from "../craft/kitchen.js";
import { talk } from "../craft/talk.js";
import { DISHES } from "../data/recipes_kitchen.js";
import { RandomSource, floorMod } from "./java.js";
import { onTrader } from "./mobs.js";

const GOBLIN = "kingdomsatwar:goblin_trader", NOTE = "kaw:goblin";
const NAMES = ["Grimsnik", "Kratzfuß", "Nubbel", "Ratzgold", "Schnorr", "Wizzlok", "Gnarf", "Pfennigbiss", "Zackel", "Mumpitz"];
const VOICES = { open: "kingdomsatwar:entity.goblin.ambient", yes: "kingdomsatwar:entity.goblin.yes", no: "kingdomsatwar:entity.goblin.no" };

onTrader((dungeon, room, mob) => {
  const { floor, seed } = mob.data.trader, entity = dungeon.dimension.spawnEntity(GOBLIN, mob.at, { initialRotation: mob.yaw, initialPersistence: true });
  entity.setDynamicProperty(NOTE, JSON.stringify({ floor, seed, stock: 0 }));
  entity.nameTag = NAMES[floorMod(seed >>> 3, NAMES.length)];
});
const noteOf = entity => JSON.parse(entity.getDynamicProperty(NOTE) ?? "null") ?? { floor: 1, seed: 1, stock: 0 };

const potion = (name, splash) => [splash ? "minecraft:splash_potion" : "minecraft:potion", 1, { l: `${splash ? "splash_" : ""}potion_${name}`, p: name }];
/** Was er auf dieser Ebene verkauft: immer Heiltränke, dazu fünf andere Dinge; ab der vierten auch einen goldenen Apfel (Preise in Bronze). */
export function offers({ floor, seed, stock }) {
  const random = RandomSource.create(Math.imul(seed | 1, 31) + stock), more = n => random.nextInt(n);
  const list = [[potion("healing"), 38 + more(9)]], pool = [[potion("regeneration"), 55 + more(11)], [potion("night_vision"), 30 + more(9)], [potion("fire_resistance"), 40 + more(9)], [potion("healing", true), 52 + more(9)],
    [["minecraft:arrow", 16], 14 + more(5)], [["minecraft:bread", 6], 9 + more(4)], [["minecraft:cooked_beef", 4], 12 + more(5)], [["minecraft:golden_carrot", 3], 18 + more(7)]];
  for (let k = 0; k < 5; k++) list.push(pool.splice(more(pool.length), 1)[0]);
  if (floor >= 3) list.push([["minecraft:golden_apple", 1], 95 + more(21)]);
  const rows = list.map(([get, coins]) => offer([null, coins, get, 0]));
  // aus den Tiefen hat er je ein Rezept des Nethers und des Abgrunds dabei, solange es noch jemand lernen kann
  for (const realm of ["nether", "abyss"]) {
    const dish = DISHES.find(d => d.world === realm && !d.known && !knows(d.id))?.id;
    if (dish) rows.push(offer([null, 90, ["kingdomsatwar:recipe_card", 1, { dish }], 0, `recipe:${dish}`]));
  }
  return rows;
}
/** Sein Laden. */
export async function serve(entity, player) {
  pose(entity, "trade_blend", true);
  try {
    const job = t("entity.kingdomsatwar.goblin_trader.profession");
    await openTrade(player, entity, { kind: "goblin_trader", title: entity.nameTag, job, remark: job, voices: VOICES, offers: () => offers(noteOf(entity)),
      make: ({ offer: { special } }) => recipeCard(special.slice(7)) });
  } finally {
    if (entity.isValid) pose(entity, "trade_blend", false);
  }
}
talk(GOBLIN, (entity, player) => serve(entity, player).catch(error => report("Goblin-Händler", error)));
on("traded", ({ trader }) => {
  if (!trader.isValid || trader.typeId !== GOBLIN || !shop(trader).wait) return;
  const own = noteOf(trader);
  trader.setDynamicProperty(NOTE, JSON.stringify({ ...own, stock: own.stock + 1 }));
});
onDamage("Goblin-Händler", 260, hit => {
  if (hit.target?.typeId === GOBLIN && !["void", "selfDestruct", "override"].includes(hit.cause)) hit.cancel = true;
});
