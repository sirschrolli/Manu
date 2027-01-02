// Das Kochbuch einer Kochstelle in einem einzigen Fenster, wie in Java (client/kitchen/KitchenScreen): links alle Gerichte – die einfache Küche, dann Welt für Welt; ein grüner Punkt: geht
// jetzt gleich, ein Schloss: das Rezept fehlt noch –, rechts das gewählte mit Bild, Kochspiel, Zutaten, Wirkung und Menge, darunter „Kochen!“. Gemalt ist es in tools/kaw/boards_kitchen.py.
// Wer mit den Fingern spielt oder die einfachen Fenster hat, bekommt dasselbe als Listen (kitchen.js, home.js); gekocht wird immer dort.
//
//   openBook(player, block, { dish, amount, choice, from })      ohne `block` nur zum Nachschlagen; `choice`: welcher Fisch hineinkommt, `from`: Hier beginnt die Liste
import { world } from "@minecraft/server";
import { ART, BOOK_NEEDS, BOOK_ROWS, BOOK_SHOWN } from "../data/boards.js";
import { HOME } from "../data/recipes_home.js";
import { board, pictured } from "../core/board.js";
import { iconOf } from "../core/icons.js";
import { form } from "../core/menu.js";
import { decimal, join, lines, t } from "../core/text.js";
import { clamp } from "../core/vec.js";
import { picture as fishPicture } from "../fishing/book.js";
import { COUNT, fits, RARITIES, species } from "../fishing/kinds.js";
import { countOf, nameOf, stock } from "./bag.js";
import { DISHES } from "./dishes.js";
import { stationOf } from "./hearth.js";
import * as H from "./home.js";
import * as K from "./kitchen.js";
import { effectText } from "./names.js";

const T = (id, ...args) => t(`kitchen.kingdomsatwar.${id}`, ...args);
/** Seltenheit eines Fischs -> Farbe seines Namens (fishing/FishRarity) */
const RARE = ["§f", "§a", "§b", "§d", "§6"];

// ------------------------------------------------------------------------------------------- Die Liste
const books = new Map();
/** Alle Zeilen einer Kochstelle (ohne Namen: aller): Überschriften { group } und Gerichte { d, home }. */
function rowsOf(name) {
  let rows = books.get(name);
  if (!rows) {
    const order = ["stove", "oven", "board"], home = name ? H.homeAt(name) : [...HOME].sort((a, b) => order.indexOf(a.station) - order.indexOf(b.station)), big = DISHES.filter(d => !name || d.station === name);
    rows = [{ group: "home" }, ...home.map(d => ({ d, home: true })), ...K.WORLDS.flatMap(world => {
      const mine = big.filter(d => d.world === world);
      return mine.length ? [{ group: world }, ...mine.map(d => ({ d }))] : [];
    })];
    books.set(name, rows);
  }
  return rows;
}
const groupName = group => (group === "home" ? T("home") : T(`world.${group}`));
const groupIcon = (group, small = "") => `${ART}kueche_${group}${small}`;
/** Ein Beispiel für eine Fischzutat, die er nicht hat: die erste Art, die passt. */
const samples = new Map();
function sampleOf(group) {
  if (!samples.has(group)) {
    let n = 0;
    while (n < COUNT && !fits(species(n), group)) n++;
    samples.set(group, n < COUNT ? fishPicture(species(n), true) : "");
  }
  return samples.get(group);
}
/** Kennt diese Welt das Rezept? (Die einfache Küche kann jeder.) */
const known = (player, row) => row.home || K.maker(player, row.d);
const ready = (player, row, have) => known(player, row) && !!(row.home ? H.planHome(player, row.d, 1, have) : K.planDish(player, row.d, [], have.map(h => ({ ...h }))));

/** Spieler -> { Kochstelle: das Gericht, das er dort zuletzt aufgeschlagen hatte }: Es liegt beim nächsten Mal wieder da. */
const opened = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => void opened.delete(playerId));

// ------------------------------------------------------------------------------------------- Das gewählte Gericht
const enough = (own, wanted) => (own >= wanted ? "" : "§c");
/** Was hineinkommt: [{ icon, text, tip, ok, fish: { index, found, chosen } }] */
function needsOf(player, { d, home }, loads, choice, have) {
  let n = 0;
  return d.needs.map(need => {
    const wanted = need.count * loads;
    if (home) {
      const own = H.held(need, have);
      return { icon: H.pictureOf(need, have), text: join(`${enough(own, wanted)}${wanted}× `, H.labelOf(need)), ok: own >= wanted, tip: lines(...need.items.slice(0, 8).map(id => nameOf(id)), join("§7", T("have", own, wanted))) };
    }
    if (!need.fish) {
      const own = countOf(player, stack => need.items.includes(stack.typeId));
      return { icon: H.picture(need.items[0]), text: join(`${enough(own, wanted)}${wanted}× `, nameOf(need.items[0])), ok: own >= wanted, tip: lines(...need.items.slice(0, 8).map(id => nameOf(id)), join("§7", T("have", own, wanted))) };
    }
    const found = K.fishFor(player, need.fish), index = n++, chosen = found.find(fish => fish.id === choice[index]) ?? found[0], tip = lines(join("§6", T(`fish.${need.fish}`)), join("§7", T("fish_hint")), join("§3", T("fish_bonus")));
    if (!chosen) return { icon: sampleOf(need.fish), text: join("§c", T(`fish.${need.fish}`)), ok: false, tip };
    return { icon: fishPicture(chosen, true), text: join(RARE[chosen.rarity] ?? "", t(`fish.kingdomsatwar.${chosen.id}`)), ok: true, tip: lines(t(`fishing.kingdomsatwar.rarity.${RARITIES[chosen.rarity]}`), tip), fish: { index, found, chosen } };
  });
}

/** Was unter der Maus steht, wenn sie auf dem großen Bild ruht: das Gericht mit allem, was es bewirkt. */
const about = ({ d, home }) => (home
  ? lines(H.homeName(d), join("§7", T("portions", d.count)))
  : lines(t(`item.kingdomsatwar:${d.id}`), ...d.effects.map(effect => join("§9", effectText(effect))), join("§2", T("tooltip.food", d.nutrition, decimal(d.nutrition * d.saturation * 2, 1)))));

/** Das Fenster. Jeder Klick darin bringt es neu, mit derselben Stelle der Liste. */
export function openBook(player, block, { dish, amount = 1, choice = [], from, group, pressed } = {}) {
  if (!player.isValid) return undefined;
  const name = block && stationOf(block);
  if (block && !name) return undefined;                                  // abgebaut, während er blätterte
  if (!pictured(player)) return block ? K.open(player, block) : K.cookbook(player);          // (eben auf die einfachen Fenster umgestellt)
  const rows = rowsOf(name), have = stock(player), mine = opened.get(player.id) ?? {}, wanted = dish ?? mine[name ?? "all"];
  let at = rows.findIndex(row => row.d && row.d === wanted);
  if (at < 0) at = Math.max(1, rows.findIndex(row => row.d && ready(player, row, have)));
  const chosen = rows[at], { d, home } = chosen, end = Math.max(0, rows.length - BOOK_SHOWN);
  opened.set(player.id, { ...mine, [name ?? "all"]: d });
  const start = clamp(from ?? (group ? rows.findIndex(row => row.group === group) : at - 2), 0, end);
  const can = home ? H.most(player, d, have) : 0, loads = home ? clamp(amount, 1, Math.max(1, can)) : 1;
  const again = next => () => openBook(player, block, { dish: d, amount: loads, choice, from: start, ...next });
  const slots = {};

  // links: die Gerichte ab `start`
  rows.slice(start, start + BOOK_ROWS).forEach((row, i) => {
    if (row.group) return void (slots[`gericht${i}`] = { text: join("§6", groupName(row.group)), icon: groupIcon(row.group, "_kopf"), look: 5 });
    const knows = known(player, row), now = ready(player, row, have), text = join(now ? "" : knows ? "§7" : "§7§o", row.home ? H.homeName(row.d) : t(`item.kingdomsatwar:${row.d.id}`)), icon = row.home ? H.sign(row.d) : iconOf(`kingdomsatwar:${row.d.id}`);
    if (row === chosen) return void (slots[`gericht${i}`] = { text, icon, look: now ? 6 : knows ? 3 : 7 });
    // (hat er weit hinuntergerollt, beginnt die Liste danach kurz vor dem, was er wählte)
    slots[`gericht${i}`] = { text, icon, look: now ? 2 : knows ? 0 : 4, run: again({ dish: row.d, amount: 1, choice: [], from: i < BOOK_SHOWN ? start : start + i - 2 }) };
    return undefined;
  });
  const groups = rows.map((row, i) => ({ ...row, i })).filter(row => row.group), here = groups.findLast(({ i }) => i <= start);
  groups.forEach((one, n) => {
    const all = rows.slice(one.i + 1, groups[n + 1]?.i), count = all.filter(row => known(player, row)).length;
    slots[`marke${n}`] = { text: one.group === "home" ? lines(T("home"), join("§7", t("kaw.cook.home.short"))) : t("kaw.cook.world", groupName(one.group), count, all.length), icon: groupIcon(one.group), look: one === here ? 3 : 0, run: again({ from: one.i }) };
  });
  if (start > 0) slots.hoch = { text: t("kaw.cook.up"), icon: `${ART}kueche_hoch`, run: again({ from: start - BOOK_SHOWN + 2 }) };
  if (start < end) slots.runter = { text: t("kaw.cook.down"), icon: `${ART}kueche_runter`, run: again({ from: start + BOOK_SHOWN - 2 }) };

  // rechts: das Gericht
  const needs = needsOf(player, chosen, loads, choice, have), knows = known(player, chosen), cooks = knows && (home ? can > 0 : ready(player, chosen, have));
  Object.assign(slots, {
    bild: { icon: home ? H.picture(d.item) : iconOf(`kingdomsatwar:${d.id}`) }, bild_tipp: about(chosen),
    name: lines(home ? H.homeName(d) : t(`item.kingdomsatwar:${d.id}`), join("§7", groupName(home ? "home" : d.world))),
  });
  (home ? [d.game] : d.games).forEach((game, i) => void (slots[`spiel${i}`] = { text: T(`game.${game}`), icon: H.gameSign(game) }));
  const tight = needs.length > BOOK_NEEDS;
  needs.forEach(({ icon, text, tip, ok, fish }, i) => {
    const place = `${tight ? "eng" : "zutat"}${i}`, more = fish?.found.length > 1;
    Object.assign(slots, { [place]: { icon, text }, [`${place}_tipp`]: { text: tip, icon: more ? "" : `${ART}kueche_${ok ? "haken" : "kreuz"}` } });
    if (!more) return;
    const turn = by => {
      const next = [...choice], { found, chosen: now, index } = fish;
      next[index] = found[(found.indexOf(now) + by + found.length) % found.length].id;
      return again({ choice: next, pressed: `fisch${i}_${by < 0 ? "links" : "rechts"}` });
    };
    slots[`fisch${i}_links`] = { text: T("fish_hint"), run: turn(-1) };
    slots[`fisch${i}_rechts`] = { text: T("fish_hint"), run: turn(1) };
  });
  if (!home) slots[`wirkung${clamp(needs.length, 2, BOOK_NEEDS)}`] = d.effects.length ? lines(...d.effects.slice(0, 2).map((effect, i) => join(effectText(effect), i && d.effects.length > 2 ? " …" : ""))) : join("§a", T("filling"));

  if (home && can > 1) {
    const step = (place, by) => {
      // (wie in Java verschwindet, was nichts mehr bewirkt)
      const next = clamp(loads + by, 1, can);
      if (next !== loads && (Math.abs(by) === 1 || can > 10)) slots[place] = { text: by > 0 ? `+${by}` : `${by}`, run: again({ amount: next, pressed: place }) };
    };
    step("weniger10", -10);
    step("weniger", -1);
    step("mehr", 1);
    step("mehr10", 10);
    slots.menge = T("home.amount");
    slots.zahl_wort = `${loads}`;
    slots.zahl = { text: T("home.amount_hint"), run: async () => {
      const said = await form(player, { title: H.homeName(d), fields: [{ type: "slider", label: T("home.amount"), min: 1, max: can, value: loads }], submit: t("kaw.cook.home.take") });
      return again({ amount: said ? Math.round(said[0]) : loads })();
    } };
    slots.alles = { text: join(loads < can ? "" : "§7", T("home.all"), ` (${can})`), run: loads < can ? again({ amount: can, pressed: "alles" }) : undefined };
  }
  if (knows) slots.ergibt = T("portions", home ? d.count * loads : d.portions);
  else Object.assign(slots, { schloss: { icon: `${ART}kueche_schloss` }, fehlt: T("recipe_missing") });
  if (block) {
    const hint = !knows ? T("unknown") : !cooks ? T("missing") : home ? t(d.gold ? "kaw.cook.home.gold" : "kaw.cook.home.hint") : T("fish_bonus");
    slots.kochen = { text: cooks && !home && !needs.some(need => need.fish) ? " " : hint, run: cooks ? () => void (home ? H.cookHome(player, block, d, loads, again({ from: undefined })) : K.cook(player, block, d, choice)) : undefined };
  } else slots.wo = T(`station.${d.station}`);
  return board(player, "kochbuch", { title: name ? T(`station.${name}`) : t("kaw.cook.book"), slots, focus: pressed ?? (cooks ? "kochen" : undefined), again: again({}), quick: pressed ? [pressed] : [] });
}
