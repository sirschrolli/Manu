// Das Fischbuch und der Fischbeutel, wie sie in Java aussehen (client/fishing/FishBookScreen, FishBagScreen): ein aufgeschlagenes Buch mit zehn Lesezeichen – links die Gewässer oder die Fächer
// eines Gewässers, rechts die gewählte Art –, und der Beutel mit seinen Fächern. Gemalt sind sie in tools/kaw/boards_fish.py. Die Listen für Finger und einfache Fenster: book.js, bag.js.
import { board, coins } from "../core/board.js";
import { sound } from "../core/fx.js";
import { join, lines, t } from "../core/text.js";
import { BAG_SPOTS, FISH_SPOTS, LONG_WATERS } from "../data/boards.js";
import { G as SIGNS } from "../data/town_glyphs.js";
import { commas, effectText } from "../craft/names.js";
import { note, picture, starsOf } from "./book.js";
import { whenNext } from "./contest.js";
import { CHAPTERS, COUNT, HABITATS, RARITIES, idOf, species, watersOf } from "./kinds.js";
import { logOf, sumsOf } from "./log.js";
import { HARM, biomeName, fishName, loreOf, rarityColor } from "./stack.js";

const F = (id, ...args) => t(`fishing.kingdomsatwar.${id}`, ...args), B = (id, ...args) => t(`gui.kingdomsatwar.fish_bag.${id}`, ...args);
/** Farben der Seltenheit auf Papier (wie in Java dunkler als am Gegenstand) und der Punkt im Fach. */
const PAPER = ["", "§2", "§t", "§5", "§6"], DOT = ["§f", "§a", "§9", "§d", "§6"];
const LEGEND = RARITIES.length - 1;

/** In der Liste stünden „Abgetragene Tafelberge“ in der Zahl daneben. */
const listed = biome => (biome === "minecraft:eroded_badlands" ? t("kaw.biome.eroded_badlands.short") : biomeName(biome));
/** Die Gewässer eines Kapitels in der Reihenfolge des Buchs: erst „Überall“, dann die Landschaften (die eigenen der Mod zuerst). */
const chapters = new Map();
function watersIn(name) {
  if (!chapters.has(name)) {
    const all = watersOf(name).map(([biome, fish]) => ({ key: biome ?? "wide", name: biome ? listed(biome) : F(name === "legends" ? "book.all_worlds" : "book.everywhere"), fish }));
    chapters.set(name, [...all.filter(water => water.key === "wide"), ...all.filter(water => water.key !== "wide")]);
  }
  return chapters.get(name);
}
const sizeOf = name => watersIn(name).reduce((sum, water) => sum + water.fish.length, 0);
const turn = player => player.playSound("item.book.page_turn");

/** `state`: chapter, water (das aufgeschlagene Gewässer), fish (Nummer der Art rechts), at (die Seite der Fächer). */
export function showBook(player, state = {}) {
  const log = logOf(player), sums = sumsOf(player), has = number => log.fish[idOf(number)], caught = (name, water) => sums[water ? `water/${name}/${water.key}` : `chapter/${name}`] ?? 0;
  if (!state.chapter) {
    // aufgeschlagen wird das erste Kapitel, in dem schon etwas gefangen wurde
    sound(player.dimension, "item.book.page_turn", player.location, { volume: 0.8, pitch: 1.1 });
    state = { chapter: CHAPTERS.find(name => caught(name)) ?? CHAPTERS[0] };
  }
  const { chapter } = state, waters = watersIn(chapter), water = waters.length === 1 ? waters[0] : state.water, go = (to, quiet = false) => (quiet || turn(player), showBook(player, to));
  const all = water ? water.fish : waters.flatMap(one => one.fish), known = caught(chapter, water) ? all.find(has) : undefined, chosen = state.fish ?? known ?? all[0];
  const full = caught(chapter) >= sizeOf(chapter);
  const slots = {
    arten: `${sums.species} / ${COUNT}`, voll: { bar: ["meer", Math.ceil(100 * sums.species / COUNT) / 100] }, kapitel: F(`chapter.${chapter}`), kapitel_zahl: join(full ? "§6" : "", `${caught(chapter)} / ${sizeOf(chapter)}`),
    summe: F("book.treasures", log.total, log.treasures), summe_tipp: whenNext(),
    ...Object.fromEntries(CHAPTERS.map((name, i) => [`band${i}`, {
      text: lines(join(F(`chapter.${name}`), `§7  ${caught(name)} / ${sizeOf(name)}`), join("§7", F(`chapter.${name}.tip`))), look: name === chapter ? 3 : 0,
      run: name !== chapter ? () => go({ chapter: name }) : state.water && waters.length > 1 ? () => go({ chapter }) : undefined }])),
    ...pageOf(log, species(chosen)),
  };
  const options = { title: t("gui.kingdomsatwar.fish_book.title"), again: () => showBook(player, state), quick: CHAPTERS.map((_, i) => `band${i}`), slots };
  if (!water) {
    waters.forEach((one, i) => {
      const have = caught(chapter, one), done = have >= one.fish.length;
      slots[`wasser${i}`] = { text: join(done ? `${SIGNS.star}§6 ` : have ? "§0" : "", one.name), look: LONG_WATERS.has(one.key) ? 2 : 0, run: () => go({ chapter, water: one }) };
      slots[`wasser${i}_zahl`] = `${done ? "§6" : have ? "§t" : ""}${have}/${one.fish.length}`;
    });
    return board(player, "fischbuch", options);
  }
  const have = caught(chapter, water), done = have >= water.fish.length, last = Math.ceil(water.fish.length / FISH_SPOTS) - 1, at = Math.min(last, state.at ?? Math.floor(water.fish.indexOf(chosen) / FISH_SPOTS));
  slots.gewaesser = { text: join(waters.length > 1 ? "§8◀ §r" : "", done ? "§6" : "", water.name), look: LONG_WATERS.has(water.key) ? 2 : 0 };
  slots.gewaesser_zahl = `${done ? "§6" : ""}${have}/${water.fish.length}`;
  if (waters.length > 1) slots.gewaesser_zu = { run: () => go({ chapter }) };
  if (last > 0) {
    slots.davor = { run: at ? () => go({ chapter, water, fish: chosen, at: at - 1 }) : undefined };
    slots.danach = { run: at < last ? () => go({ chapter, water, fish: chosen, at: at + 1 }) : undefined };
  }
  water.fish.slice(at * FISH_SPOTS, (at + 1) * FISH_SPOTS).forEach((number, i) => {
    const fish = species(number), mine = log.fish[fish.id];
    slots[`fisch${i}`] = {
      icon: picture(fish, mine), look: number === chosen ? 3 : fish.rarity === LEGEND ? 2 : 0, run: number === chosen ? undefined : () => go({ chapter, water, fish: number, at }, true),
      text: join(`${DOT[fish.rarity]}${SIGNS.rare}§r `, mine ? fishName(fish.id) : "? ? ?", "  ", rarityColor(fish.rarity), F(`rarity.${RARITIES[fish.rarity]}`)),
    };
  });
  return board(player, "fischarten", { ...options, quick: [...options.quick, ...water.fish.slice(0, FISH_SPOTS).map((_, i) => `fisch${i}`)] });
}
/** Die rechte Seite: was das Buch über eine Art weiß. */
function pageOf(log, fish) {
  const mine = log.fish[fish.id], where = fish.biome ? biomeName(fish.biome) : commas(fish.habitats.filter(name => HABITATS.includes(name)).map(name => F(`habitat.${name}`)));
  const medium = !fish.biome ? "" : fish.media.includes("L") && !fish.media.includes("W") ? F("medium.lava") : fish.media.includes("V") ? F("medium.void") : "", stars = starsOf(fish);
  const long = mine && fish.id.length > 11, name = mine ? fishName(fish.id) : "? ? ?";                  // (ein langer Name in kleiner Schrift, ein sehr langer dazu nicht fett)
  const effects = [...(fish.special === "none" ? [] : [join("§5", F(`special.${fish.special}`))]), ...fish.effects.map(effect => join(HARM.has(effect[0]) ? "§4" : "§2", effectText(effect)))];
  return {
    bild: { icon: picture(fish, mine) }, ...(long ? { langer_name: fish.id.length > 15 ? name : join("§l", name) } : { name: join("§l", name) }), seltenheit: join(PAPER[fish.rarity], F(`rarity.${RARITIES[fish.rarity]}`)),
    sterne: `${SIGNS.star.repeat(stars)}${SIGNS.star_off.repeat(5 - stars)}`, zahl: mine ? F("count", mine[0]) : F("count.none"),
    ort: join(where, medium), zeit: F(`time.${fish.time}`), wetter: fish.weather !== "any" && F(`weather.${fish.weather}`), groesse: F("size", fish.low, fish.high), rekord: mine && F("record", mine[1]),
    wirkung: !mine ? join("§8", F("eaten.unknown")) : effects.length ? lines(...effects) : join("§8", F("eaten.none")), notiz: join("§o", ...(mine ? note(fish.number) : [F("uncaught")])),
  };
}

// ------------------------------------------------------------------------------------------------ Fischbeutel
/** Wie viele ein Klick herausnimmt: ein Stapel wie in Java; die kleinen Knöpfe unter den Fächern stellen auf einen einzelnen oder alle um (dort: Rechtsklick und Umschalt). */
const PORTIONS = [1, 64, Infinity];
/** `bag`: level, total, capacity, next (Platz und Preis der nächsten Stufe), fish: [{ fish, count }], loose (lose Fische im Inventar); `does`: take(id, n), all(), stow(), book(), again(portion). */
export function showBag(player, bag, does, portion = 64) {
  const full = bag.total >= bag.capacity, shown = bag.fish.length > BAG_SPOTS ? bag.fish.slice(0, BAG_SPOTS - 1) : bag.fish;
  const slots = {
    stufe: B("level", bag.level + 1), fuellung: join(full ? "§4" : "", B("fill", bag.total, bag.capacity)), fuellung_balken: bag.total > 0 && { bar: [full ? "voll" : "beutel", bag.total / Math.max(1, bag.capacity)] },
    leer: !bag.fish.length && B("empty"), hinweis: bag.fish.length > 0 && B("hint"), alles: { run: bag.fish.length ? does.all : undefined }, buch: { run: does.book },
    naechste: join(B("next", bag.next.room), "  ", coins(bag.next.price)), einpacken: bag.loose > 0 && { text: t("kaw.bag.stow", bag.loose), run: does.stow },
  };
  shown.forEach(({ fish, count }, i) => {
    slots[`fisch${i}`] = { icon: picture(fish, true), look: fish.rarity === LEGEND ? 2 : 0, text: join(`${String(Math.min(count, 9999)).padStart(4)}× `, lines(...loreOf(fish))), run: () => does.take(fish.id, Math.min(portion, count)) };
  });
  if (shown.length < bag.fish.length) slots[`fisch${BAG_SPOTS - 1}`] = { text: join("    ", t("item.kingdomsatwar.fish_bag.more", bag.fish.length - shown.length)) };
  if (bag.fish.length) PORTIONS.forEach((n, i) => {
    slots[`menge${i}`] = { text: n === Infinity ? t("kaw.bag.portion.all") : String(n), look: n === portion ? 3 : 0 };
    slots[`menge${i}_tipp`] = { text: t(`kaw.bag.portion.${i}`), run: n === portion ? undefined : () => does.again(n) };
  });
  return board(player, "beutel", { title: B("title"), again: () => does.again(portion), slots, quick: [...shown.map((_, i) => `fisch${i}`), "menge0_tipp", "menge1_tipp", "menge2_tipp"] });
}
