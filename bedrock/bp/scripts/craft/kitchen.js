// Die Küche: Herd, Backofen und Schneidebrett. Rezepte lernt man aus Rezeptkarten (für die ganze Welt); gekocht wird aus dem Inventar, die Zutaten
// gehen erst, wenn das Gericht gelungen ist. Regeln: Java kitchen/Cooking, KitchenRecipes, KitchenStationBlock, RecipeCardItem.
import { ItemStack, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { wave } from "../core/arm.js";
import { answer, emit } from "../core/bus.js";
import { particle, sound } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { onUse } from "../core/press.js";
import { stat } from "../core/stats.js";
import { book } from "../core/store.js";
import { actionbar, decimal, join, lines, t } from "../core/text.js";
import { every, guard, soon } from "../core/time.js";
import { pick, rand } from "../core/vec.js";
import { fits, isFish, speciesOf, RARITIES } from "../fishing/kinds.js";
import { consume, countOf, creative, give, nameOf, plan, spend, stock } from "./bag.js";
import { dish, DISHES, dishStack, qualityName, qualityOf, QUALITY, scoreOf } from "./dishes.js";
import { between, GAMES, plate, titleOf } from "./games.js";
import { mark } from "./marks.js";
import { commas, effectText } from "./names.js";
import { busy, finale, play, tag, wipe } from "./play.js";
import { front, loaded, mainhand, setState, station } from "./station.js";

export const WORLDS = ["overworld", "nether", "end", "shadow", "fae", "sea", "abyss", "legend"];
/** Ihr Bild: dieselben Lesezeichen wie im Fischbuch. */
const worldIcon = realm => `textures/kaw/gui/fenster/wasser_${{ overworld: "rivers", legend: "legends" }[realm] ?? realm}`;
const STATIONS = { kitchen_stove: "stove", bake_oven: "oven", cutting_board: "board" };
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
const maker = (player, d) => creative(player) || knows(d.id);
/** Die verschiedenen Fische, die für eine Fischzutat da sind, gewöhnliche zuerst. */
function fishFor(player, group) {
  const found = new Map();
  for (const { stack } of stock(player)) {
    if (!isFish(stack.typeId)) continue;
    const fish = fishOf(stack);
    if (fits(fish, group)) found.set(fish.id, fish);
  }
  return [...found.values()].sort((a, b) => a.rarity - b.rarity);
}

// ------------------------------------------------------------------------------------------- Feuer
/** Kochstellen, die brennen: Ort -> bis wann (Ticks) */
const fires = new Map();
const placeKey = (dimension, at) => `${dimension.id}|${at.x},${at.y},${at.z}`;
const BURN = 600;
let clock = 0;

export function kindle(block) {
  if (block.permutation.getState("kaw:lit") === undefined || block.typeId === "kingdomsatwar:cutting_board") return;
  if (!block.permutation.getState("kaw:lit")) {
    setState(block, "kaw:lit", true);
    sound(block.dimension, "fire.ignite", block.center(), { volume: 0.5, pitch: 1.3 });
  }
  fires.set(placeKey(block.dimension, block.location), { dimension: block.dimension.id, at: block.location, type: block.typeId, until: clock + BURN });
}

/** Was man sieht: Flamme in der Feuertür, Dampf aus dem Topf, Rauch aus dem Kamin. */
function burn(fire, block) {
  const at = block.bottomCenter(), f = front(block), side = { x: -f.z, z: f.x }, dimension = block.dimension;
  if (Math.random() < 0.3) sound(dimension, "block.furnace.lit", at, { volume: 0.6 });
  if (fire.type.endsWith("stove")) {
    particle(dimension, "small_flame", { x: at.x + f.x * 0.53 + side.x * rand(-0.15, 0.15), y: at.y + 0.25, z: at.z + f.z * 0.53 + side.z * rand(-0.15, 0.15) });
    particle(dimension, "white_smoke", { x: at.x - f.x * 0.22 + side.x * 0.22 + rand(-0.1, 0.1), y: at.y + 1.22, z: at.z - f.z * 0.22 + side.z * 0.22 + rand(-0.1, 0.1) }, { motion: { x: 0, y: 0.02, z: 0 } });
  } else {
    particle(dimension, "flame", { x: at.x + f.x * 0.4 + side.x * rand(-0.12, 0.12), y: at.y + 0.33, z: at.z + f.z * 0.4 + side.z * rand(-0.12, 0.12) });
    particle(dimension, "smoke", { x: at.x - f.x * 0.2 + side.x * 0.2, y: at.y + 1.3, z: at.z - f.z * 0.2 + side.z * 0.2 }, { motion: { x: 0, y: 0.04, z: 0 } });
  }
}
every(10, () => {
  clock += 10;
  for (const [key, fire] of fires) {
    const block = loaded(fire.dimension, fire.at);
    if (!block) continue;
    if (block.typeId !== fire.type) fires.delete(key);
    else if (clock >= fire.until && !busy(block.dimension, fire.at)) {
      fires.delete(key);
      setState(block, "kaw:lit", false);
    } else burn(fire, block);
  }
}, "Kochfeuer");

// ------------------------------------------------------------------------------------------- Kochen
/** Wie viel gnädiger die Spiele durch Kochkunst werden. */
const ease = player => 1 + stat(player, "cooking_leeway");

export async function cook(player, block, d, choice = []) {
  if (STATIONS[block.typeId.slice(14)] !== d.station) return undefined;          // abgebaut, während das Fenster offen war
  const at = block.location, dimension = block.dimension;
  const refuse = key => void actionbar(player, "§c", t(key));
  if (!maker(player, d)) return refuse("kitchen.kingdomsatwar.unknown");
  if (!planDish(player, d, choice)) return refuse("kitchen.kingdomsatwar.missing");
  kindle(block);
  sound(dimension, d.station === "board" ? "dig.wood" : d.station === "oven" ? "block.furnace.lit" : "fire.ignite", at, { volume: 0.6, pitch: 1.1 });
  const scores = [];
  for (const [i, name] of d.games.entries()) {
    const step = d.games.length > 1 ? [i + 1, d.games.length] : undefined;
    const score = await play(player, GAMES[name]({ ease: ease(player), dish: d, step }), { at, block, keep: true });
    if (score === undefined) return undefined;                          // aufgehört: kostet nichts
    scores.push(score);
    if (i + 1 < d.games.length && !(await play(player, between(d, name, score, step), { at, block, keep: true }))) return undefined;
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
  celebrate(player, dimension, at, d, quality, score);
  return { quality, score, scores };
}

function celebrate(player, dimension, at, d, quality, score) {
  const above = { x: at.x + 0.5, y: at.y + 1.1, z: at.z + 0.5 };
  sound(dimension, d.station === "board" ? "block.itemframe.add_item" : "block.furnace.lit", above, { volume: 0.8, pitch: 1.2 });
  particle(dimension, "white_smoke", above, { count: 6, spread: { x: 0.2, y: 0.1, z: 0.2 }, speed: 0.01 });
  if (quality >= 2) {
    particle(dimension, "happy_villager", { ...above, y: above.y + 0.1 }, { count: 8 + quality * 4, spread: { x: 0.35, y: 0.2, z: 0.35 } });
    sound(dimension, "random.levelup", above, { volume: 0.4, pitch: 1.4 });
  }
  // als Bild: das fertige Gericht mit Sternen und Punkten; sonst eine Zeile
  if (!finale(player, `E${tag("q", quality)}${tag("c", Math.min(120, score), 3)}${plate(d)}`, 50, titleOf(d))) actionbar(player, QUALITY[quality].color, G.star.repeat(quality), quality ? " " : "", t("kitchen.kingdomsatwar.done", d.portions, dishName(d.id), qualityName(quality)), "\n§7", t("kaw.cook.points", score));
  emit("cooked", { player, id: d.id, quality, world: d.world });
}

// ------------------------------------------------------------------------------------------- Fenster
const amount = (have, need) => `${have >= need ? "§a" : "§c"}${have}/${need}§r`;

/** Ein Gericht: was hineinkommt, was es tut, welcher Fisch. Ohne `block` nur zum Nachschlagen (Kochbuch). */
export async function showDish(player, block, d, choice = []) {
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
  const mine = DISHES.filter(d => d.station === STATIONS[block.typeId.slice(14)] && d.world === realm);
  const open_ = mine.filter(d => maker(player, d)), hidden = mine.length - open_.length;
  return list(player, {
    icons: true, title: t(`kitchen.kingdomsatwar.world.${realm}`), body: hidden ? join("§7", t("kaw.cook.hidden", hidden)) : "",
    entries: [...open_.map(d => entry(player, block, d, gamesOf(d))), { text: t("kaw.menu.back"), run: () => open(player, block) }],
  });
}

/** Die Küche einer Kochstelle: zuerst, was man jetzt gleich kochen kann. */
export function open(player, block) {
  const mine = DISHES.filter(d => d.station === STATIONS[block.typeId.slice(14)]);
  const have = stock(player), now = mine.filter(d => maker(player, d) && planDish(player, d, [], have.map(h => ({ ...h }))));
  return list(player, {
    title: t(`kitchen.kingdomsatwar.station.${STATIONS[block.typeId.slice(14)]}`),
    body: now.length ? t("kaw.cook.now", now.length) : t("kaw.cook.nothing"),
    entries: [
      ...now.slice(0, 40).map(d => entry(player, block, d, gamesOf(d))),
      ...WORLDS.map(realm => {
        const all = mine.filter(d => d.world === realm);
        return all.length && { text: t("kaw.cook.world", t(`kitchen.kingdomsatwar.world.${realm}`), all.filter(d => maker(player, d)).length, all.length), icon: worldIcon(realm), run: () => showWorld(player, block, realm) };
      }),
    ],
  });
}

/** Das Kochbuch im Hauptmenü: unterwegs nachsehen, was man kochen kann, was hineinkommt und was davon schon da ist. */
export function cookbook(player, realm) {
  const known = DISHES.filter(d => maker(player, d) && (!realm || d.world === realm));
  if (realm) {
    return list(player, {
      icons: true, title: t(`kitchen.kingdomsatwar.world.${realm}`), body: "",
      entries: [...known.map(d => entry(player, undefined, d, t(`kitchen.kingdomsatwar.station.${d.station}`))), { text: t("kaw.menu.back"), run: () => cookbook(player) }],
    });
  }
  return list(player, {
    title: t("kaw.cook.book"), body: t("kaw.cook.book.body", known.length, DISHES.length),
    entries: WORLDS.map(name => {
      const mine = known.filter(d => d.world === name).length;
      return mine > 0 && { text: t("kaw.cook.world", t(`kitchen.kingdomsatwar.world.${name}`), mine, DISHES.filter(d => d.world === name).length), icon: worldIcon(name), run: () => cookbook(player, name) };
    }),
  });
}
menuEntry({ order: 61, text: t("kaw.cook.book"), icon: icon("recipe_card"), run: player => cookbook(player) });

station(Object.keys(STATIONS), {
  use: ({ player, block }) => soon(() => open(player, block), "Küche"),
  /** Nur nach dem Laden der Welt nötig: Ein Feuer, von dem keiner mehr weiß, geht aus. */
  tick({ block }) {
    if (block.permutation.getState("kaw:lit") && !fires.has(placeKey(block.dimension, block.location))) setState(block, "kaw:lit", false);
  },
});
