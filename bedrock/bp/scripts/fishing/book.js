// Das Fischbuch: zehn Kapitel, darin die Gewässer (jedes Biom hat eigene Arten), darin die Fische – wer noch nicht am Haken hing, ist nur ein Schatten:
// Wo, wann und bei welchem Wetter er beißt, verrät das Buch trotzdem. Regeln: Java client/fishing/FishBookScreen.
import { COUNT, CHAPTERS, HABITATS, RARITIES, rarityOf, species, watersOf } from "./kinds.js";
import { NOTES } from "./notes.js";
import { G } from "../data/craft_glyphs.js";
import { sound, soundTo } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { iconOf } from "../core/icons.js";
import { list } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { commas, effectText } from "../craft/names.js";
import { pictured } from "../core/board.js";
import { showBook } from "./board.js";
import { whenNext } from "./contest.js";
import { logOf, sumsOf } from "./log.js";
import { waterAt } from "./places.js";
import { biomeName, fishName, rarityColor } from "./stack.js";

const notes = typeof NOTES === "string" ? NOTES.split("\n") : [];
/** Was das Buch über eine Art erzählt. */
export const note = number => (notes[number] ?? "").split(".").filter(Boolean).flatMap((n, i) => (i ? [" ", t(`angeln.note.${parseInt(n, 36)}`)] : [t(`angeln.note.${parseInt(n, 36)}`)]));

/** Die Arten eines Kapitels nach Gewässern: [{ key, name, fish: [Nummern] }], zuerst die, die überall leben. */
const groups = new Map();
export function waters(name) {
  if (!groups.has(name)) {
    const all = watersOf(name).map(([biome, fish]) => ({ key: biome ?? "wide", name: biome ? biomeName(biome) : t(name === "legends" ? "fishing.kingdomsatwar.book.all_worlds" : "fishing.kingdomsatwar.book.everywhere"), fish }));
    groups.set(name, all.sort((a, b) => (b.key === "wide") - (a.key === "wide") || (a.key < b.key ? -1 : 1)));
  }
  return groups.get(name);
}
/** Wie viele Arten er in einem Kapitel oder Gewässer schon hat – gezählt wird beim Fangen (log.js), hier steht es nur noch da. */
const caught = (player, name, water) => sumsOf(player)[water ? `water/${name}/${water.key}` : `chapter/${name}`] ?? 0;
const total = name => waters(name).reduce((sum, water) => sum + water.fish.length, 0);

/** Wie schwer er am Haken zu halten ist, in ein bis fünf Sternen. */
export const starsOf = fish => Math.max(1, Math.min(5, 1 + Math.floor(fish.difficulty * 4.6)));
/** Fische von Minecraft -> eigene Gestalt mit ähnlichem Schatten (ihre Bilder liegen nicht im Paket). */
const STAND_IN = { "minecraft:cod": "winterwood_haddock", "minecraft:salmon": "brook_trout", "minecraft:tropical_fish": "garden_clownfish", "minecraft:pufferfish": "bolt_puffer" };
/** Das Bild einer Art – wer sie noch nicht gefangen hat, sieht nur ihren Schatten. */
export const picture = (fish, known) => (known ? iconOf(fish.item) : `textures/kaw/gui/fish_shadow/${STAND_IN[fish.item] ?? iconOf(fish.item).split("/").at(-1)}`);
/** „3 / 12“; was vollständig ist, steht golden da und trägt einen Stern. */
const tally = (have, all) => (have >= all ? join("§6", G.star, `${have} / ${all}`) : `${have} / ${all}`);

export function bookMenu(player) {
  if (pictured(player)) return showBook(player);
  const log = logOf(player), kinds = sumsOf(player).species;
  sound(player.dimension, "BOOK_PAGE_TURN", player.location, { volume: 0.8, pitch: 1.1 });
  return list(player, {
    title: t("gui.kingdomsatwar.fish_book.title"),
    body: lines(t("fishing.kingdomsatwar.book.treasures", log.total, log.treasures), join("§7", t("kaw.book.kinds", kinds, COUNT)), "", join("§b", whenNext())),
    entries: CHAPTERS.map(name => ({ text: t(`fishing.kingdomsatwar.chapter.${name}`), info: tally(caught(player, name), total(name)), icon: `textures/kaw/gui/fenster/wasser_${name}`, run: () => chapterMenu(player, name) })),
  });
}
const back = run => ({ text: t("kaw.menu.back"), run });

/** Das Gewässer der Gegend, in der er steht, kommt gleich nach „Überall“. */
function nearFirst(player, all) {
  const here = waterAt(player.dimension, player.location), rank = water => (water.key === "wide" ? 0 : water.key === here ? 1 : 2);
  return [...all].sort((a, b) => rank(a) - rank(b));
}

function chapterMenu(player, name) {
  soundTo(player, "BOOK_PAGE_TURN");
  return list(player, {
    title: t(`fishing.kingdomsatwar.chapter.${name}`), body: t(`fishing.kingdomsatwar.chapter.${name}.tip`),
    entries: [...nearFirst(player, waters(name)).map(group => ({ text: group.name, info: tally(caught(player, name, group), group.fish.length), icon: `textures/kaw/gui/fenster/wasser_${name}`, run: () => waterMenu(player, name, group) })), back(() => bookMenu(player))],
  });
}

/** Zuerst, was schon einmal am Haken hing, dann die Schatten; beides vom Gewöhnlichen zum Seltenen. */
const order = (log, fish) => {
  const mine = new Set(fish.filter(number => log.fish[species(number).id]));
  return [...fish].sort((a, b) => mine.has(b) - mine.has(a) || rarityOf(a) - rarityOf(b) || a - b);
};

function waterMenu(player, name, group) {
  const log = logOf(player);
  soundTo(player, "BOOK_PAGE_TURN");
  return list(player, {
    icons: true, title: group.name, body: lines(t(`fishing.kingdomsatwar.chapter.${name}`), join("§7", tally(caught(player, name, group), group.fish.length))),
    entries: [
      ...order(log, group.fish).map(number => {
        const fish = species(number), known = log.fish[fish.id];
        return {
          text: known ? fishName(fish.id) : "???", icon: picture(fish, known), info: join(t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), known ? ` · ${known[1]} cm · ×${known[0]}` : ""),
          about: known && (() => lines(join("§l", fishName(fish.id), "§r"), describe(log, fish))), run: () => fishPage(player, name, group, fish),
        };
      }), back(() => chapterMenu(player, name)),
    ],
  });
}

/** Alles, was das Buch über eine Art weiß. */
export function describe(log, fish) {
  const known = log.fish[fish.id], where = fish.biome ? biomeName(fish.biome) : commas(fish.habitats.filter(h => HABITATS.includes(h)).map(h => t(`fishing.kingdomsatwar.habitat.${h}`)));
  const medium = fish.media.includes("L") && !fish.media.includes("W") ? t("fishing.kingdomsatwar.medium.lava") : fish.media.includes("V") && !fish.media.includes("W") ? t("fishing.kingdomsatwar.medium.void") : "";
  const stars = starsOf(fish), bites = [t(`fishing.kingdomsatwar.time.${fish.time}`), ...(fish.weather === "any" ? [] : [t(`fishing.kingdomsatwar.weather.${fish.weather}`)])];
  const first = [
    join(rarityColor(fish.rarity), t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), "§r · ", where, medium), join("§6", G.star.repeat(stars), G.star_empty.repeat(5 - stars)),
    join("§7", commas(bites)), join("§7", t("fishing.kingdomsatwar.size", fish.low, fish.high)), "",
  ];
  if (!known) return lines(...first, t("fishing.kingdomsatwar.count.none"), join("§b", t("fishing.kingdomsatwar.eaten"), " ", t("fishing.kingdomsatwar.eaten.unknown")), "", join("§7", t("fishing.kingdomsatwar.uncaught")));
  const eaten = !log.eaten[fish.id] ? t("fishing.kingdomsatwar.eaten.unknown")
    : fish.effects.length || fish.special !== "none" ? commas([...fish.effects.map(effectText), ...(fish.special === "none" ? [] : [t(`fishing.kingdomsatwar.special.${fish.special}`)])]) : t("fishing.kingdomsatwar.eaten.none");
  return lines(
    ...first, join(t("fishing.kingdomsatwar.count", known[0]), " · ", t("fishing.kingdomsatwar.record", known[1])),
    join("§b", t("fishing.kingdomsatwar.eaten"), " ", eaten), "", join("§o", ...note(fish.number)),
  );
}
const fishPage = (player, name, group, fish) => list(player, {
  title: logOf(player).fish[fish.id] ? fishName(fish.id) : "???", body: describe(logOf(player), fish), picture: picture(fish, logOf(player).fish[fish.id]), entries: [back(() => waterMenu(player, name, group))],
});

menuEntry({ order: 60, text: t("gui.kingdomsatwar.fish_book.title"), icon: "textures/kaw/item/fish_bag", run: bookMenu });
