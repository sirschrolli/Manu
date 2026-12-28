// Die einfache Küche (Java: kitchen/HomeCooking, HomeDish, Cooking.serve; dort seit 1.1): Steak, Brot, Kekse, Suppen, der goldene Apfel … – alles Essen, das es bis 1.0.12 aus Werkbank, Ofen,
// Räucherofen und Lagerfeuer gab, kommt jetzt von Küchenherd, Backofen und Schneidebrett. Gleiche Zutaten, gleiches Ergebnis, so viele Ladungen auf einmal, wie man will (Suppen 16, sonst 64), und
// für die ganze Ladung ein einziges kurzes Minispiel. Die Liste baut tools/kaw/homecooking.py aus den Rezepten selbst (data/recipes_home.js); dort steht auch, wie die alten Rezepte verschwinden.
//
// Zutaten gehen erst, wenn das Spiel gespielt ist – zusammen mit dem, was herauskommt, im selben Augenblick. Wer aufhört, weggeht, stirbt oder das Spiel verlässt, behält alles.
import { ItemStack, system, world } from "@minecraft/server";
import { G } from "../data/craft_glyphs.js";
import { HOME, HOME_ICONS } from "../data/recipes_home.js";
import { COOK, PAGES } from "../data/windows.js";
import { emit } from "../core/bus.js";
import { iconOf } from "../core/icons.js";
import { drawn, form, grid, list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard } from "../core/time.js";
import { clamp } from "../core/vec.js";
import { isFish, speciesOf } from "../fishing/kinds.js";
import { consume, creative, give, nameOf, plan, stock } from "./bag.js";
import { QUALITY, qualityOf } from "./dishes.js";
import { GAMES, plate } from "./games.js";
import { grills, lay } from "./grill.js";
import { ease, kindle, served, starts, stationOf } from "./hearth.js";
import { finale, play, tag, wipe } from "./play.js";
import { mainhand } from "./station.js";

export const homeDish = new Map(HOME.map(d => [d.id, d]));
export const homeAt = station => HOME.filter(d => d.station === station);
/** „Seltsamer Eintopf (Mohn)“, sonst der Name dessen, was herauskommt. */
export const homeName = d => (d.with ? t("kitchen.kingdomsatwar.home.with", nameOf(d.item), nameOf(d.with)) : nameOf(d.item));
/** Das Bild eines Dings – die von Minecraft stehen in der Tabelle. */
const picture = id => (id.startsWith("minecraft:") && HOME_ICONS[id.slice(10)] ? `textures/${HOME_ICONS[id.slice(10)]}` : iconOf(id));
/** In Listen: Zehn Eintöpfe sähen gleich aus, dort steht ihre Blume. */
const sign = d => picture(d.with ?? d.item);

// ------------------------------------------------------------------------------------------- Zutaten
const ours = id => id.startsWith("kingdomsatwar:") && isFish(id);
/** Passt der Stapel für diese Zutat? */
export const suits = (need, stack) => need.items.includes(stack.typeId) || (need.fish ? ours(stack.typeId) : !!need.tag && stack.hasTag(need.tag));
/** Von den Fischen zuerst die gewöhnlichen: Ein legendärer soll nicht aus Versehen als Filet enden. */
const plainest = found => found.reduce((a, b) => ((speciesOf(b.stack)?.rarity ?? 0) < (speciesOf(a.stack)?.rarity ?? 0) ? b : a));
/** Was `loads` Ladungen aus dem Gepäck nähmen ([{ slot, stack, count }]) – oder `undefined`, wenn etwas fehlt. */
export const planHome = (player, d, loads = 1, have = stock(player)) => plan(player, d.needs.map(need => ({ count: need.count * loads, match: stack => suits(need, stack), pick: need.fish && plainest })), have.map(h => ({ ...h })));
/** So viele Ladungen geben die Zutaten her (0: nicht einmal eine, höchstens d.most). */
export function most(player, d, have = stock(player)) {
  let low = 0, high = d.most;
  while (low < high) {
    const middle = (low + high + 1) >> 1;
    if (planHome(player, d, middle, have)) low = middle;
    else high = middle - 1;
  }
  return low;
}
/** Was aus `full` Stück wird: Misslingt es, geht ein Teil verloren (höchstens ein Viertel, ein einzelnes nie); gelingt es meisterhaft, kommt eins von acht dazu – außer bei
 *  Goldenem, das wäre geschenktes Gold. */
export const yieldOf = (d, full, score) => (score < 45 ? full - Math.floor(full * (45 - Math.max(0, score)) / 180) : score >= 90 && !d.gold ? full + Math.floor(full / 8) : full);

/** Was mehrerlei sein darf und einen gemeinsamen Namen hat. */
const KINDS = [["fish", need => need.fish], ["slab", need => need.tag], ["egg", need => need.items.includes("minecraft:egg")], ["tulip", need => need.items.length > 2 && need.items.every(id => id.endsWith("_tulip"))],
  ["mushroom", need => need.items.length > 2 && need.items.some(id => id.endsWith("_mushroom"))]];
const labelOf = need => {
  const kind = KINDS.find(([, is]) => is(need))?.[0];
  return kind ? t(`kaw.cook.any.${kind}`) : join(...need.items.flatMap((id, i) => (i ? [" / ", nameOf(id)] : [nameOf(id)])));
};
/** Das Bild einer Zutat: was er davon dabeihat, sonst das erste. */
const pictureOf = (need, have) => {
  const own = have.find(h => suits(need, h.stack))?.stack.typeId;
  return own?.startsWith("kingdomsatwar:") || own && HOME_ICONS[own.slice(10)] ? picture(own) : need.fish ? "textures/kaw/item/fish/river_perch" : picture(need.items[0]);
};
const held = (need, have) => have.reduce((sum, h) => sum + (suits(need, h.stack) ? h.stack.amount : 0), 0);

// ------------------------------------------------------------------------------------------- Kochen
/** Gibt, was herauskam: im Gepäck, und was dort keinen Platz hat, liegt vor seinen Füßen (core/coins.js, hand). */
function hand(player, d, count) {
  if (d.stew === undefined) return give(player, d.item, count);
  // Welche Wirkung ein seltsamer Eintopf hat, kann ein Script nicht einstellen, eine Beutetabelle schon
  const tables = world.getLootTableManager(), table = tables.getLootTable(`kingdomsatwar/kitchen/stew_${d.stew}`);
  for (let i = 0; i < count; i++) give(player, (table && tables.generateLootFromTable(table)?.[0]) ?? new ItemStack(d.item));
  return undefined;
}

/** Wer welches Spiel schon kennt (seit er da ist): Beim ersten Mal wartet die Anleitung, danach geht es von selbst los. */
const seen = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => seen.delete(playerId));
const SOON = 18;

/** Kocht `amount` Ladungen; gibt { score, count } zurück oder nichts, wenn nichts daraus wurde (dann kostet es auch nichts). */
export async function cookHome(player, block, d, amount = 1) {
  if (stationOf(block) !== d.station) return undefined;                  // abgebaut, während das Fenster offen war
  const at = block.location, dimension = block.dimension, loads = clamp(Math.floor(amount), 1, d.most);
  const refuse = key => void actionbar(player, "§c", t(key));
  if (!planHome(player, d, loads)) return refuse("kitchen.kingdomsatwar.missing");
  kindle(block);
  starts(dimension, at, d.station);
  const known = seen.get(player.id) ?? new Set();
  const score = await play(player, { ...GAMES[d.game]({ ease: ease(player), dish: d, quick: true }), soon: known.has(d.game) ? SOON : undefined }, { at, block, keep: true });
  if (score === undefined) return undefined;                             // aufgehört: kostet nichts
  seen.set(player.id, known.add(d.game));
  return serveHome(player, dimension, at, d, loads, score);
}

/** Das Spiel ist gespielt: Zutaten fort und Essen her, beides jetzt. Fehlt inzwischen etwas (verschenkt, hineingeworfen, gestorben), wird nichts daraus, und nichts ist fort. */
export function serveHome(player, dimension, at, d, loads, score) {
  const takes = planHome(player, d, loads);
  if (!takes) {
    wipe(player);
    return void actionbar(player, "§c", t("kitchen.kingdomsatwar.missing"));
  }
  const full = d.count * loads, count = yieldOf(d, full, score), quality = qualityOf(score);
  if (!creative(player)) consume(player, takes);
  hand(player, d, count);
  const above = served(dimension, at, d.station, quality);
  gain(player, above, (d.xp ?? 0) * loads);
  const off = Math.abs(count - full), lost = count < full;
  // Als Bild: das fertige Gericht mit Sternen und Punkten, darüber, wie viel es wurde – so kurz, dass auch „Gebratenes Schweinefleisch“ in eine Zeile passt (§r: Was mit einer
  // Ziffer beginnt, zeigt das Gerät dort nicht). Wer die Spiele als Zeile spielt, liest den ganzen Satz aus Java.
  const short = ["K§r", `${count}× `, nameOf(d.item), ...(!off ? [] : lost ? [" §c", t("kitchen.kingdomsatwar.home.lost", off)] : [` §a+${off}`])];
  if (!finale(player, `E${tag("q", quality)}${tag("c", Math.min(100, score), 3)}${plate(d)}`, 50, short)) {
    const told = !off ? [] : [lost ? " §c" : " §a", t(`kitchen.kingdomsatwar.home.${lost ? "lost" : "more"}`, off)];
    actionbar(player, lost ? "§e" : QUALITY[quality].color, t("kitchen.kingdomsatwar.home.done", count, homeName(d)), ...told, "\n§7", t("kaw.cook.points", score));
  }
  emit("crafted", { player, id: d.item, count });
  return { score, count };
}

/** Die Erfahrung, die es dafür vorher am Ofen gab; ein Rest entscheidet das Los. Viele Kugeln auf einmal bekommt er gleich gutgeschrieben. */
function gain(player, at, experience) {
  const orbs = Math.floor(experience) + (Math.random() < experience % 1 ? 1 : 0);
  if (orbs > 8) return void player.addExperience(orbs);
  try {
    for (let i = 0; i < orbs; i++) player.dimension.spawnEntity("minecraft:xp_orb", at);
  } catch {
    player.addExperience(orbs);
  }
}

// ------------------------------------------------------------------------------------------- Fenster
const gameName = d => t(`kitchen.kingdomsatwar.game.${d.game}`);
const where = d => t(`kitchen.kingdomsatwar.station.${d.station}`);
/** Eine Zeile für eine Zutat: Haken oder Kreuz, wie viel, was – und fehlt etwas, wie viel da ist. */
const needLine = (need, loads, have) => {
  const own = held(need, have), wanted = need.count * loads;
  return own >= wanted ? join(`${G.yes} §r${wanted}× `, labelOf(need)) : join(`${G.no} §c${wanted}× `, labelOf(need), `§r §7(${own})`);
};
/** Was für eine Ladung fehlt, als Aufzählung. */
const lacking = (d, have) => join(...d.needs.filter(need => held(need, have) < need.count).flatMap((need, i) => [i ? ", " : "", `${need.count - held(need, have)}× `, labelOf(need)]));

/**
 * Ein Gericht der einfachen Küche: was hineinkommt, wie viel auf einmal, und los. `back`: was „Zurück“ tut; `amount`: so viele Ladungen, `pressed`: Diesen Platz drückte er eben (den darf er
 * auch gleich noch einmal drücken). Ohne `block` nur zum Nachschlagen (Kochbuch).
 */
export async function showHome(player, block, d, back, amount = 1, pressed = undefined) {
  if (!player.isValid) return undefined;
  const have = stock(player), can = most(player, d, have), loads = clamp(amount, 1, Math.max(1, can));
  const again = (next, place) => () => showHome(player, block, d, back, next, place);
  const cook = block && can > 0 ? () => void cookHome(player, block, d, loads) : undefined;
  const choose = async () => {
    const wanted = await form(player, { title: homeName(d), fields: [{ type: "slider", label: t("kitchen.kingdomsatwar.home.amount"), min: 1, max: can, value: loads }], submit: t("kaw.cook.home.take") });
    return showHome(player, block, d, back, wanted ? Math.round(wanted[0]) : loads);
  };
  const made = t("kitchen.kingdomsatwar.portions", d.count * loads), all = join(t("kitchen.kingdomsatwar.home.all"), ` (${can})`);
  const hint = d.gold ? t("kaw.cook.home.gold") : t("kaw.cook.home.hint");
  if (!drawn(player)) {
    // Mojangs Listen (am Handy von Haus aus): so wenige Knöpfe wie möglich, der Regler in einem eigenen Fenster
    return list(player, {
      title: homeName(d), picture: picture(d.item),
      body: lines(join("§7", block ? t("kitchen.kingdomsatwar.home") : where(d), " · ", gameName(d)), "", ...d.needs.map(need => needLine(need, loads, have)), "", join("§7", made), ...(cook ? [join("§7", hint)] : [])),
      entries: [
        cook && { text: join("§l", t("kitchen.kingdomsatwar.cook"), "§r ", `${d.count * loads}× `, homeName(d)), icon: picture(d.item), run: cook },
        cook && loads < can && { text: join(t("kitchen.kingdomsatwar.cook"), " ", all), run: () => void cookHome(player, block, d, can) },
        can > 1 && { text: join(t("kitchen.kingdomsatwar.home.amount"), `: ${loads}`), run: choose },
        { text: t("kaw.menu.back"), run: back },
      ],
    });
  }
  const step = (name, by) => {
    const next = clamp(loads + by, 1, Math.max(1, can));
    return next === loads ? undefined : { text: by > 0 ? `+${by}` : `${by}`, run: again(next, COOK[name]) };
  };
  const cells = [];
  cells[COOK.dish] = { icon: picture(d.item), text: join("§f", homeName(d), "\n§7", t("kitchen.kingdomsatwar.home")) };
  cells[COOK.game] = { icon: `textures/kaw/gui/spiel/zeichen_${Object.keys(GAMES).indexOf(d.game)}`, text: gameName(d) };
  d.needs.forEach((need, i) => void (cells[COOK.needs + i] = { icon: pictureOf(need, have), text: needLine(need, loads, have) }));
  cells[COOK.less10] = step("less10", -10);
  cells[COOK.less] = step("less", -1);
  cells[COOK.more] = step("more", 1);
  cells[COOK.more10] = step("more10", 10);
  cells[COOK.number] = can > 1 ? { text: `${loads}`, run: choose } : { text: `${loads}` };
  if (loads < can) cells[COOK.all] = { text: all, run: again(can, COOK.all) };
  cells[COOK.made] = { text: made };
  if (cook) cells[COOK.start] = { text: join("§l", t("kitchen.kingdomsatwar.cook")), run: cook };
  else cells[COOK.shut] = { text: block ? t("kitchen.kingdomsatwar.missing") : t("kaw.cook.home.where", where(d)) };
  cells.length = COOK.count;
  // (wo Einer- und Zehnerschritte lange brauchen, steht dabei, dass man die Zahl drücken kann)
  const more = can > 10 ? ["\n", t("kitchen.kingdomsatwar.home.amount_hint")] : [];
  return grid(player, { page: PAGES.cook, title: where(d), body: cook ? join("§7", hint, ...more) : "", cells, way: { text: t("kaw.menu.back"), run: back }, focus: pressed ?? (cook ? COOK.start : 0), quick: pressed });
}

/** Die Zeilen der einfachen Küche für das Fenster einer Kochstelle: zuerst, was jetzt gleich geht (`now`), dann der Weg zu allen. */
export function homeRows(player, block, back, have = stock(player)) {
  const mine = homeAt(stationOf(block)), row = d => {
    const can = most(player, d, have);
    return can > 0 && { text: homeName(d), info: join(gameName(d), " · ", t("kaw.cook.home.upto", d.count * can)), icon: sign(d), run: () => showHome(player, block, d, back) };
  };
  return { now: mine.map(row).filter(Boolean), all: { text: t("kaw.cook.home.everything", mine.length), icon: `textures/${HOME_ICONS.bread}`, run: () => showAll(player, block, stationOf(block), back) } };
}

/** Alle einfachen Gerichte einer Kochstelle: oben, was jetzt geht, darunter, wofür noch etwas fehlt. */
export function showAll(player, block, name, back) {
  const have = stock(player), mine = homeAt(name).map(d => ({ d, can: most(player, d, have) })), again = () => showAll(player, block, name, back);
  const row = ({ d, can }) => ({ text: homeName(d), icon: sign(d), info: can ? join(gameName(d), " · ", t("kaw.cook.home.upto", d.count * can)) : t("kaw.cook.home.lacks", lacking(d, have)), run: () => showHome(player, block, d, again) });
  const ready = mine.filter(({ can }) => can), rest = mine.filter(({ can }) => !can);
  return list(player, {
    title: join(t(`kitchen.kingdomsatwar.station.${name}`), ": ", t("kitchen.kingdomsatwar.home")), body: "",
    entries: [...ready.map(row), ready.length > 0 && rest.length > 0 && { header: t("kaw.cook.home.not_yet") }, ...rest.map(row), { text: t("kaw.menu.back"), run: back }],
  });
}

/** Im Kochbuch der Chronik: die drei Kochstellen und was es dort Einfaches gibt. */
export const homeBook = (player, back) => list(player, {
  title: t("kitchen.kingdomsatwar.home"), body: t("kaw.cook.home.book"),
  entries: [...["stove", "oven", "board"].map(name => ({
    text: t(`kitchen.kingdomsatwar.station.${name}`), info: t("kaw.cook.home.dishes", homeAt(name).length), icon: `textures/kaw/item/${{ stove: "kitchen_stove", oven: "bake_oven", board: "cutting_board" }[name]}`,
    run: () => showAll(player, undefined, name, () => homeBook(player, back)),
  })), { text: t("kaw.menu.back"), run: back }],
});

// ------------------------------------------------------------------------------------------- Am alten Platz
/** Roh -> Gericht: was man früher in den Ofen oder aufs Lagerfeuer legte */
const ROASTS = HOME.filter(d => d.xp && d.needs.length === 1);
export const roast = stack => stack && ROASTS.find(d => suits(d.needs[0], stack));
const OLD = /^minecraft:((lit_)?(furnace|smoker)|(soul_)?campfire)$/;
/** Wer rohes Essen an einen Ofen, Räucherofen oder ein Lagerfeuer trägt, erfährt, wo es jetzt gar wird (in Java dieselbe Zeile). Das Spiel selbst täte wortlos nichts. Gart das Lagerfeuer in dieser
 *  Welt (grill.js), liegt das Stück dort – und er beißt nicht hinein, wenn er die Taste hält. */
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Kochen am alten Platz", event => {
  const { player, block, itemStack, isFirstEvent } = event;
  if (!itemStack || player.isSneaking || !OLD.test(block.typeId)) return;
  const d = roast(itemStack), grill = d?.fire && block.typeId.endsWith("campfire") && grills();
  if (grill) event.cancel = true;
  if (d && isFirstEvent) system.run(guard("Hinweis zur Küche", () => {
    if (!player.isValid) return;
    if (!grill) actionbar(player, "§6", t("kitchen.kingdomsatwar.home.elsewhere", where(d)));
    else if (roast(mainhand(player)) === d) lay(player, block, d);
  }));
}));
