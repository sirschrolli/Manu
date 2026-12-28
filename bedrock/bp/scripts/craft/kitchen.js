// Die Küche: Herd, Backofen und Schneidebrett. Rezepte lernt man aus Rezeptkarten (für die ganze Welt); gekocht wird aus dem Inventar, die Zutaten
// gehen erst, wenn das Gericht gelungen ist. Regeln: Java kitchen/Cooking, KitchenRecipes, KitchenStationBlock, RecipeCardItem. Das Einfache – Steak, Brot, Suppen – steht in home.js.
import { ItemStack, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { wave } from "../core/arm.js";
import { pictured } from "../core/board.js";
import { answer, emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { book } from "../core/store.js";
import { actionbar, decimal, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { pick } from "../core/vec.js";
import { fits, isFish, speciesOf, RARITIES } from "../fishing/kinds.js";
import { consume, countOf, creative, give, nameOf, plan, spend, stock } from "./bag.js";
import { dish, DISHES, dishStack, qualityName, qualityOf, QUALITY, scoreOf } from "./dishes.js";
import { openBook } from "./cookbook.js";
import { GAMES, proud } from "./games.js";
import { ease, forgotten, kindle, served, starts, STATIONS, stationOf } from "./hearth.js";
import { homeBook, homeRows } from "./home.js";
import { mark } from "./marks.js";
import { commas, effectText } from "./names.js";
import { asPicture, play, wipe } from "./play.js";
import { mainhand, station } from "./station.js";

export const WORLDS = ["overworld", "nether", "end", "shadow", "fae", "sea", "abyss", "legend"];
/** Ihr Bild: dieselben Lesezeichen wie im Fischbuch. */
const worldIcon = realm => `textures/kaw/gui/fenster/wasser_${{ overworld: "rivers", legend: "legends" }[realm] ?? realm}`;
const dishName = id => t(`item.kingdomsatwar:${id}`);
const icon = id => `textures/kaw/item/${id}`;

// ------------------------------------------------------------------------------------------- Rezepte
const learned = book("kaw:kitchen", () => ({ known: [] }));
export const knows = id => !!dish.get(id)?.known || learned.data.known.includes(id);
/** Was gelernt ist, kann jeder auf dieser Welt; `false`, wenn man es schon kannte. */
export function learn(id) {
  if (!dish.has(id) || knows(id)) return false;
  learned.data.known.push(id);
  learned.touch();
  return true;
}
answer("meter", ({ id }) => (id === "recipes" ? DISHES.filter(d => knows(d.id)).length : undefined));      // die ganze Welt kennt sie gemeinsam
/** Nur für Proben. */
export const forgetRecipes = () => ((learned.data.known = []), learned.touch());

/** Ein Rezept dieser Welt („any“: irgendeines), das man noch nicht kennt – sonst irgendeines, zum Weitergeben. */
export function pickRecipe(realm) {
  const all = DISHES.filter(d => !d.known && (realm === "any" ? d.world !== "legend" : d.world === realm));
  const fresh = all.filter(d => !knows(d.id));
  return pick(fresh.length ? fresh : all.length ? all : DISHES.filter(d => !d.known)).id;
}

const CARD = "kingdomsatwar:recipe_card", ON_CARD = /^item\.kingdomsatwar:(\w+)$/;
/** Die Rezeptkarte für ein Gericht. */
export function recipeCard(id, count = 1) {
  const stack = new ItemStack(CARD, count), d = dish.get(id);
  stack.setLore([
    join(d.world === "legend" ? "§d" : d.world === "overworld" ? "§f" : "§e", dishName(id)),
    join("§7", t("item.kingdomsatwar.recipe_card.where", t(`kitchen.kingdomsatwar.station.${d.station}`), t(`kitchen.kingdomsatwar.world.${d.world}`))),
    join("§8", t("kaw.card.hint")),
  ]);
  return stack;
}
/** Welches Gericht auf einer Karte steht (oder `undefined`). */
export const dishOnCard = stack => {
  const id = stack?.typeId === CARD ? mark(stack, ON_CARD)?.found[1] : undefined;
  return dish.has(id) ? id : undefined;
};

onUse(guard("Rezeptkarte", ({ source: player, itemStack }) => {
  if (itemStack.typeId !== CARD) return;
  const id = dishOnCard(itemStack);
  if (!id) return;
  if (mainhand(player)?.typeId !== CARD) return;                        // (im selben Augenblick weitergesprungen: Was er jetzt hält, bleibt ihm)
  if (!learn(id)) return actionbar(player, "§7", t("message.kingdomsatwar.recipe.known", dishName(id)));
  spend(player);
  wave(player);
  world.sendMessage(join("§6", t("message.kingdomsatwar.recipe.learned", player.name, dishName(id))));
  sound(player.dimension, "item.book.page_turn", player.location);
  sound(player.dimension, "random.levelup", player.location, { volume: 0.4, pitch: 1.6 });
  particle(player.dimension, "enchant", { ...player.location, y: player.location.y + 2.1 }, { count: 24, spread: 0.4, speed: 0.6 });
  emit("recipe_learned", { player, id });
}));

// ------------------------------------------------------------------------------------------- Zutaten
/** Die Art eines Fischs, je Stapel nur einmal nachgesehen (beim Öffnen der Küche fragt jedes Rezept danach). */
const kinds = new WeakMap();
function fishOf(stack) {
  if (!kinds.has(stack)) kinds.set(stack, speciesOf(stack));
  return kinds.get(stack);
}
const rarity = stack => fishOf(stack)?.rarity ?? 0;
/** Zutaten als Suchauftrag für bag.js; `choice`: je Fischzutat die gewünschte Art, sonst die gewöhnlichste. */
const wanted = (d, choice = []) => {
  let n = 0;
  return d.needs.map(need => {
    if (!need.fish) return need;
    const wish = choice[n++];
    return {
      count: need.count, match: stack => isFish(stack.typeId) && fits(fishOf(stack), need.fish),
      pick: found => found.find(h => fishOf(h.stack).id === wish) ?? found.reduce((a, b) => (rarity(b.stack) < rarity(a.stack) ? b : a)),
    };
  });
};
export const planDish = (player, d, choice, have) => plan(player, wanted(d, choice), have);
export const maker = (player, d) => creative(player) || knows(d.id);
/** Die verschiedenen Fische, die für eine Fischzutat da sind, gewöhnliche zuerst. */
export function fishFor(player, group) {
  const found = new Map();
  for (const { stack } of stock(player)) {
    if (!isFish(stack.typeId)) continue;
    const fish = fishOf(stack);
    if (fits(fish, group)) found.set(fish.id, fish);
  }
  return [...found.values()].sort((a, b) => a.rarity - b.rarity);
}

// ------------------------------------------------------------------------------------------- Kochen
export async function cook(player, block, d, choice = []) {
  if (stationOf(block) !== d.station) return undefined;                          // abgebaut, während das Fenster offen war
  const at = block.location, dimension = block.dimension;
  const refuse = key => void actionbar(player, "§c", t(key));
  if (!maker(player, d)) return refuse("kitchen.kingdomsatwar.unknown");
  if (!planDish(player, d, choice)) return refuse("kitchen.kingdomsatwar.missing");
  kindle(block);
  starts(dimension, at, d.station);
  const scores = [];
  for (const [i, name] of d.games.entries()) {
    const score = await play(player, GAMES[name]({ ease: ease(player), dish: d, step: [i + 1, d.games.length] }), { at, block, keep: true });
    if (score === undefined) return undefined;                          // aufgehört: kostet nichts
    scores.push(score);
  }
  const takes = planDish(player, d, choice);
  if (!takes) {
    wipe(player);
    return refuse("kitchen.kingdomsatwar.missing");
  }
  const fish = takes.filter(take => isFish(take.stack.typeId)).map(take => rarity(take.stack));
  const score = scoreOf(scores, fish.length ? Math.max(...fish) : undefined), quality = qualityOf(score);
  if (!creative(player)) consume(player, takes);
  give(player, dishStack(d.id, quality, d.portions));
  served(dimension, at, d.station, quality);
  emit("cooked", { player, id: d.id, quality, world: d.world });
  if (asPicture(player)) proud(player, block, d, { quality, score, line: [t("kitchen.kingdomsatwar.result", d.portions, dishName(d.id), score)], again: () => showDish(player, block, d, choice) });
  else actionbar(player, QUALITY[quality].color, G.star.repeat(quality), quality ? " " : "", t("kitchen.kingdomsatwar.result", d.portions, dishName(d.id), score), " – ", qualityName(quality));
  return { quality, score, scores };
}

// ------------------------------------------------------------------------------------------- Fenster
// Am Rechner und an der Konsole ist alles ein Fenster, das Kochbuch (cookbook.js); die Listen hier sind für Finger und für einfache Fenster.
const amount = (have, need) => `${have >= need ? "§a" : "§c"}${have}/${need}§r`;

/** Ein Gericht: was hineinkommt, was es tut, welcher Fisch. Ohne `block` nur zum Nachschlagen (Kochbuch). */
export async function showDish(player, block, d, choice = []) {
  if (pictured(player)) return openBook(player, block, { dish: d, choice });
  const ready = maker(player, d) && planDish(player, d, choice);
  let n = 0;
  const fishes = [];
  const needs = d.needs.map(need => {
    const label = need.fish ? t(`kitchen.kingdomsatwar.fish.${need.fish}`) : nameOf(need.items[0]);
    if (!need.fish) return join(amount(countOf(player, stack => need.items.includes(stack.typeId)), need.count), " ", label);
    const found = fishFor(player, need.fish), index = n++, chosen = found.find(f => f.id === choice[index]) ?? found[0];
    fishes.push({ index, found, chosen });
    return join(amount(found.length ? 1 : 0, 1), " ", label, ...(chosen ? [" §7(", t(`fish.kingdomsatwar.${chosen.id}`), ", ", t(`fishing.kingdomsatwar.rarity.${RARITIES[chosen.rarity]}`), ")§r"] : []));
  });
  const choose = ({ index, found, chosen }) => list(player, {
    title: t("kaw.cook.which_fish"), body: t("kitchen.kingdomsatwar.fish_bonus"),
    entries: found.map(fish => ({
      text: join(t(`fish.kingdomsatwar.${fish.id}`), fish.id === chosen.id ? ` ${G.yes}` : ""), info: t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`),
      run: () => {
        const next = [...choice];
        next[index] = fish.id;
        return showDish(player, block, d, next);
      },
    })),
  });
  return list(player, {
    title: dishName(d.id), picture: icon(d.id),
    body: lines(
      ...(block ? [] : [join("§e", t("item.kingdomsatwar.recipe_card.where", t(`kitchen.kingdomsatwar.station.${d.station}`), t(`kitchen.kingdomsatwar.world.${d.world}`)))]),
      join("§7", t(`kitchen.kingdomsatwar.world.${d.world}`), " · ", commas(d.games.map(game => t(`kitchen.kingdomsatwar.game.${game}`)))),
      "", ...needs, "",
      d.effects?.length ? join("§b", commas(d.effects.map(effectText))) : join("§2", t("kitchen.kingdomsatwar.filling")),
      join("§2", t("kitchen.kingdomsatwar.tooltip.food", d.nutrition, decimal(d.nutrition * d.saturation * 2, 1))),
      join("§7", t("kitchen.kingdomsatwar.portions", d.portions)),
      ...(ready ? [] : ["", join("§c", t(maker(player, d) ? "kitchen.kingdomsatwar.missing" : "kitchen.kingdomsatwar.recipe_missing"))]),
    ),
    entries: [
      ready && block && { text: join("§l", t("kitchen.kingdomsatwar.cook")), icon: icon(d.id), run: () => void cook(player, block, d, choice) },
      ...fishes.filter(f => f.found.length > 1).map(f => ({ text: join(t("kaw.cook.other_fish"), ": ", t(`fish.kingdomsatwar.${f.chosen.id}`)), run: () => choose(f) })),
      { text: t("kaw.menu.back"), run: () => (block ? open(player, block) : cookbook(player, d.world)) },
    ],
  });
}

const entry = (player, block, d, info) => ({ text: dishName(d.id), info, icon: icon(d.id), run: () => showDish(player, block, d) });
const gamesOf = d => commas(d.games.map(game => t(`kitchen.kingdomsatwar.game.${game}`)));

/** Alle Gerichte einer Welt an dieser Kochstelle. */
function showWorld(player, block, realm) {
  const mine = DISHES.filter(d => d.station === stationOf(block) && d.world === realm);
  const open_ = mine.filter(d => maker(player, d)), hidden = mine.length - open_.length;
  return list(player, {
    icons: true, title: t(`kitchen.kingdomsatwar.world.${realm}`), body: hidden ? join("§7", t("kaw.cook.hidden", hidden)) : "",
    entries: [...open_.map(d => entry(player, block, d, gamesOf(d))), { text: t("kaw.menu.back"), run: () => open(player, block) }],
  });
}

/** Die Küche einer Kochstelle: zuoberst die einfache Küche, dann die Gerichte mit Rezept – beide Male zuerst, was man jetzt gleich kochen kann. */
export function open(player, block) {
  if (!stationOf(block)) return undefined;                                       // abgebaut, während er in einem Gericht blätterte
  if (pictured(player)) return openBook(player, block);
  const mine = DISHES.filter(d => d.station === stationOf(block));
  const have = stock(player), now = mine.filter(d => maker(player, d) && planDish(player, d, [], have.map(h => ({ ...h }))));
  const simple = homeRows(player, block, () => open(player, block), have), all = now.length + simple.now.length;
  return list(player, {
    title: t(`kitchen.kingdomsatwar.station.${stationOf(block)}`),
    body: all ? t("kaw.cook.now", all) : t("kaw.cook.nothing"),
    entries: [
      { header: t("kitchen.kingdomsatwar.home") }, ...simple.now, simple.all,
      { header: t("kaw.cook.recipes") }, ...now.slice(0, 40).map(d => entry(player, block, d, gamesOf(d))),
      ...WORLDS.map(realm => {
        const all = mine.filter(d => d.world === realm);
        return all.length && { text: t("kaw.cook.world", t(`kitchen.kingdomsatwar.world.${realm}`), all.filter(d => maker(player, d)).length, all.length), icon: worldIcon(realm), run: () => showWorld(player, block, realm) };
      }),
    ],
  });
}

/** Das Kochbuch im Hauptmenü: unterwegs nachsehen, was man kochen kann, was hineinkommt und was davon schon da ist. */
export function cookbook(player, realm) {
  if (pictured(player)) return openBook(player, undefined, { group: realm });
  const known = DISHES.filter(d => maker(player, d) && (!realm || d.world === realm));
  if (realm) {
    return list(player, {
      icons: true, title: t(`kitchen.kingdomsatwar.world.${realm}`), body: "",
      entries: [...known.map(d => entry(player, undefined, d, t(`kitchen.kingdomsatwar.station.${d.station}`))), { text: t("kaw.menu.back"), run: () => cookbook(player) }],
    });
  }
  return list(player, {
    title: t("kaw.cook.book"), body: t("kaw.cook.book.body", known.length, DISHES.length),
    entries: [{ text: t("kitchen.kingdomsatwar.home"), info: t("kaw.cook.home.short"), icon: "textures/items/bread", run: () => homeBook(player, () => cookbook(player)) }, ...WORLDS.map(name => {
      const mine = known.filter(d => d.world === name).length;
      return mine > 0 && { text: t("kaw.cook.world", t(`kitchen.kingdomsatwar.world.${name}`), mine, DISHES.filter(d => d.world === name).length), icon: worldIcon(name), run: () => cookbook(player, name) };
    })],
  });
}
menuEntry({ order: 61, text: t("kaw.cook.book"), icon: icon("recipe_card"), run: player => cookbook(player) });

station(Object.keys(STATIONS), {
  use: ({ player, block }) => soon(() => open(player, block), "Küche"),
  tick: ({ block }) => forgotten(block),
});
