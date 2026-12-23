// Feste Zahlen der Siedlung, wie in der Java-Mod: Stufen, Berufe, Bauten, Ansehen, Steuern, Erlasse, Namen.
import { ICONS, OWN_ICONS } from "../data/town_goods.js";
import { pick } from "../core/vec.js";
import { t } from "../core/text.js";

const V = "textures/items/", K = "textures/kaw/item/", B = "textures/kaw/block/";
/** Bild eines Gegenstands für ein Fenster; Unbekanntes bleibt ohne Bild. */
export const icon = id => {
  const plain = id.slice(id.indexOf(":") + 1);
  return id.startsWith("kingdomsatwar:") ? (!OWN_ICONS[plain] ? `${K}${plain}` : OWN_ICONS[plain].startsWith("textures/") ? OWN_ICONS[plain] : `textures/kaw/${OWN_ICONS[plain]}`) : ICONS[plain] ? `textures/${ICONS[plain]}` : undefined;
};

/** Stufe: Name, Bewohner ab, Umkreis in Blöcken. */
export const TIERS = [["camp", 0, 32], ["hamlet", 4, 44], ["village", 8, 56], ["market_town", 14, 68], ["city", 22, 84]].map(([id, people, radius]) => ({ id, people, radius }));
export const CAMP = 0, HAMLET = 1, VILLAGE = 2, MARKET_TOWN = 3, CITY = 4;
export const tierName = tier => t(`town.kingdomsatwar.tier.${TIERS[tier].id}`);

/** Baustoffe: Nummern wie in data/town_plans.js. */
export const MATERIALS = ["wood", "stone", "metal"];
export const materialName = m => t(`material.kingdomsatwar.${MATERIALS[m]}`);
export const materialIcon = m => [icon("minecraft:oak_planks"), icon("minecraft:cobblestone"), `${V}iron_ingot`][m];

/** Berufe: Preis in Bronze, Werkstatt, handelt er?, Werkzeug (in der Hand und als Bild). */
export const JOBS = {
  builder: { price: 36, tool: "minecraft:iron_shovel", icon: `${V}iron_shovel` },
  farmer: { price: 27, place: "field", tool: "minecraft:iron_hoe", icon: `${V}iron_hoe` },
  lumberjack: { price: 27, place: "lumber_hut", tool: "minecraft:iron_axe", icon: `${V}iron_axe` },
  miner: { price: 45, place: "mine", tool: "minecraft:iron_pickaxe", icon: `${V}iron_pickaxe` },
  smith: { price: 72, place: "smithy", trader: true, tool: "minecraft:mace", icon: "textures/blocks/anvil_top_damaged_0" },
  merchant: { price: 72, place: "market", trader: true, icon: `${K}gold_coin` },
  innkeeper: { price: 54, place: "tavern", trader: true, icon: `${V}bread` },
  cartographer: { price: 81, place: "map_house", trader: true, icon: `${V}map_empty` },
  glassblower: { price: 72, place: "glassworks", trader: true, tool: "kingdomsatwar:glass_pipe", icon: `${K}glass_pipe` },
};
export const JOB_IDS = Object.keys(JOBS);
export const jobName = job => t(`profession.kingdomsatwar.${job}`);

/** Bauten: ab welcher Stufe, Preis, Betten für Bewohner, Arbeitsplätze, Seite im Fenster (1: Burg und Garten), Bild. */
export const BUILDINGS = {
  house: { tier: CAMP, price: 54, beds: 2, jobs: 0, icon: `${V}door_wood` },
  field: { tier: CAMP, price: 27, beds: 0, jobs: 1, icon: `${V}wheat` },
  lumber_hut: { tier: CAMP, price: 45, beds: 1, jobs: 1, icon: "textures/blocks/log_oak" },
  storehouse: { tier: CAMP, price: 27, beds: 0, jobs: 0, icon: "textures/blocks/chest_front", free: true },
  well: { tier: HAMLET, price: 36, beds: 0, jobs: 0, icon: `${V}bucket_water` },
  smithy: { tier: HAMLET, price: 108, beds: 1, jobs: 1, icon: "textures/blocks/anvil_top_damaged_0" },
  mine: { tier: VILLAGE, price: 108, beds: 0, jobs: 2, icon: `${V}iron_pickaxe` },
  market: { tier: VILLAGE, price: 135, beds: 0, jobs: 2, icon: "textures/blocks/barrel_side" },
  tavern: { tier: VILLAGE, price: 135, beds: 2, jobs: 1, icon: `${K}feast` },
  jail: { tier: VILLAGE, price: 135, beds: 0, jobs: 0, icon: "textures/blocks/iron_bars" },
  inn: { tier: VILLAGE, price: 162, beds: 0, jobs: 0, icon: `${B}inn_register_cover` },
  glassworks: { tier: VILLAGE, price: 135, beds: 1, jobs: 1, icon: `${K}glass_pipe` },
  townhouse: { tier: MARKET_TOWN, price: 135, beds: 4, jobs: 0, icon: `${B}timber_frame` },
  barracks: { tier: MARKET_TOWN, price: 243, beds: 0, jobs: 0, icon: `${V}iron_sword` },
  map_house: { tier: MARKET_TOWN, price: 189, beds: 1, jobs: 1, icon: "textures/blocks/cartography_table_top" },
  throne_hall: { tier: CITY, price: 567, beds: 0, jobs: 0, icon: `${K}gemstone_crown` },
  castle: { tier: VILLAGE, price: 81, beds: 0, jobs: 0, page: 1, icon: `${B}medieval_stone` },
  herb_garden: { tier: HAMLET, price: 27, beds: 0, jobs: 0, page: 1, icon: "textures/blocks/fern" },
  rose_garden: { tier: VILLAGE, price: 54, beds: 0, jobs: 0, page: 1, icon: "textures/blocks/double_plant_rose_top" },
  hedge_garden: { tier: MARKET_TOWN, price: 81, beds: 0, jobs: 0, page: 1, icon: "textures/blocks/azalea_leaves" },
};
export const BUILDING_IDS = Object.keys(BUILDINGS);
export const GARDENS = ["herb_garden", "rose_garden", "hedge_garden"];

/** Ansehen: Punkte ab, Nachlass bei Bürgern in Prozent. */
export const RANKS = [["stranger", 0, 0], ["known", 50, 5], ["respected", 150, 10], ["honored", 350, 15], ["celebrated", 650, 20], ["legendary", 1000, 30]];
export const GAIN = { hire: 5, building: 15, trade: 1, defend: 2, dragon: 120, crown: 250, murder: -60 };

/** Steuern: Bronze je Bürger und Tag, Stimmung am Tag. */
export const TAXES = { none: [0, 3], low: [1, 1], fair: [2, 0], high: [3, -3], crushing: [4, -6] };
/** Erlasse: Stimmung am Tag. */
export const DECREES = { none: 0, market: -1, corvee: -2, conscription: -2, harsh_law: -3, feast: 5 };

/** Die Zeiten des Tages (0 = sechs Uhr morgens). */
export const DAY = { length: 24000, breakfast: 0, work: 500, end: 9000, builderEnd: 11500, home: 11500, sleep: 12500, wake: 23500, late: 14500 };

const FIRST = "Eichen Linden Eschen Falken Wolfs Rosen Adler Bären Silber Kron Mühl Brunnen Weiden Hirsch Schwanen Löwen Sonnen Buchen Birken Tannen Ahorn Wald Berg Fels Gold Hafer Rotten".split(" ");
const LAST = "furt au stein horst heim burg wald bach thal berg fels feld hausen hof dorf brück eck hain rode wiesen".split(" ");
const MEN = ("Hans Konrad Heinrich Ulrich Friedrich Albrecht Gottfried Wilhelm Otto Dietrich Bernhard Leopold Matthis Jakob Lorenz Veit Kaspar Balthasar Ruprecht Eberhard Gerhard Arnold"
  + " Wolfram Hartmann Benedikt Florian Martin Nikolaus").split(" ");
const WOMEN = ("Agnes Gertrud Mechthild Adelheid Hildegard Kunigunde Elisabeth Margarete Katharina Barbara Irmgard Walburga Ursula Anna Clara Sophia Brigitte Gisela Hedwig Liesel Marthe"
  + " Veronika Odilia Wiltrud").split(" ");

export function newTownName() {
  const first = pick(FIRST), last = pick(LAST);
  return first + (first.toLowerCase().endsWith(last) ? "heim" : last);
}
/** Von drei Gestalten je Beruf ist die letzte eine Frau. */
export const newName = (look, taken = []) => {
  const names = look === 2 ? WOMEN : MEN;
  const free = names.filter(name => !taken.includes(name));
  return pick(free.length ? free : names);
};
