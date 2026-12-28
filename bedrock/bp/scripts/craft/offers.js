// Was andere Themen vom Handwerk haben können, ohne diesen Ordner zu importieren (Händler, Beute, Aufträge): Sie fragen über core/bus.js und
// bekommen fertige Gegenstände – oder nichts, wenn es das nicht gibt.
//
//   ask("recipe_card", { dish: "goulash" })  oder  { realm: "nether" } („any“: irgendeine Welt)      eine Rezeptkarte
//   ask("tome", { id: "owl_eye", level: 1 })  oder  { group: "realm" }                                ein Buch mit einer Verzauberung der Mod
//   ask("curse_item", { item, id })      derselbe Gegenstand, verflucht (ohne `id` irgendwie)     ask("forge_item", { item, grade }) mit Schmiedegüte
//   ask("dish", { id, quality, count, player })  (`player`: in seiner Sprache steht der Name)     ask("drink", { id, stars, count })  ask("fish", { id, count })
//   ask("fish_bag", { player })          sein Fischbeutel: { level, capacity, total, price } (`price`: nächste Erweiterung in Bronze)
//   ask("upgrade_fish_bag", { player })  erweitert ihn      ask("take_fish", { player, rarity, count })  nimmt so viele dieser Seltenheit (0 bis 4)
import { answer } from "../core/bus.js";
import { bagOf, takeFish, upgrade } from "../fishing/bag.js";
import { find } from "../fishing/kinds.js";
import { fishStack } from "../fishing/stack.js";
import { brewStack } from "./brewery.js";
import { choices, curse } from "./curses.js";
import { dish, dishStack } from "./dishes.js";
import { BOOKS, MAGIC, randomTome, tome } from "./enchant.js";
import { pickRecipe, recipeCard, WORLDS } from "./kitchen.js";
import { forgeable, setGrade } from "./smith.js";

const own = id => String(id).replace("kingdomsatwar:", "");
answer("recipe_card", ({ dish: id, realm = "any", count = 1 }) => (id === undefined ? (realm === "any" || WORLDS.includes(realm)) && recipeCard(pickRecipe(realm), count) : dish.has(own(id)) && recipeCard(own(id), count)) || undefined);
answer("tome", ({ id, level = 1, group }) => (id === undefined ? BOOKS[group] && randomTome(group) : MAGIC[own(id)] && tome(own(id), level)) || undefined);
answer("curse_item", ({ item, id }) => (choices(item).length ? curse(item, id) : undefined));
answer("forge_item", ({ item, grade }) => (forgeable(item) ? setGrade(item, grade) : undefined));
answer("dish", ({ id, quality = 0, count = 1, player }) => (dish.has(own(id)) ? dishStack(own(id), quality, count, player) : undefined));
answer("drink", ({ id, stars = 3, count = 1 }) => brewStack(`kingdomsatwar:${own(id)}`, stars, count));
answer("fish", ({ id, count = 1 }) => (find(own(id)) ? fishStack(own(id), count) : undefined));
answer("fish_bag", ({ player }) => bagOf(player));
answer("upgrade_fish_bag", ({ player }) => upgrade(player));
answer("take_fish", ({ player, rarity, count }) => takeFish(player, rarity, count));
