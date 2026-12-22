// Das Fischbuch: zehn Kapitel, darin die Gewässer (jedes Biom hat eigene Arten), darin die Fische – wer noch nicht am Haken hing, bleibt ein Rätsel.
import { COUNT, CHAPTERS, chapter, HABITATS, RARITIES, species } from "./kinds.js";
import { NOTES } from "./notes.js";
import { menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { join, lines, t } from "../core/text.js";
import { commas, effectText } from "../craft/names.js";
import { logOf } from "./log.js";
import { fishName, rarityColor } from "./stack.js";

const notes = typeof NOTES === "string" ? NOTES.split("\n") : [];
/** Was das Buch über eine Art erzählt. */
export const note = number => (notes[number] ?? "").split(".").filter(Boolean).flatMap((n, i) => (i ? [" ", t(`angeln.note.${parseInt(n, 36)}`)] : [t(`angeln.note.${parseInt(n, 36)}`)]));
export const biomeName = biome => t(biome.startsWith("kingdomsatwar:") ? `biome.kingdomsatwar.${biome.slice(14)}` : `kaw.biome.${biome.replace("minecraft:", "")}`);

/** Die Arten eines Kapitels nach Gewässern: [{ key, name, fish: [Nummern] }], zuerst die, die überall leben. */
const groups = new Map();
export function waters(name) {
  if (groups.has(name)) return groups.get(name);
  const found = new Map();
  for (const number of chapter(name)) {
    const fish = species(number), key = fish.biome ?? "wide";
    if (!found.has(key)) found.set(key, { key, name: fish.biome ? biomeName(fish.biome) : t("fishing.kingdomsatwar.book.everywhere"), fish: [] });
    found.get(key).fish.push([fish.rarity, number]);
  }
  const all = [...found.values()].sort((a, b) => (b.key === "wide") - (a.key === "wide") || (a.key < b.key ? -1 : 1));
  for (const group of all) group.fish = group.fish.sort((a, b) => a[0] - b[0] || a[1] - b[1]).map(([, number]) => number);
  groups.set(name, all);
  return all;
}
const caught = (log, numbers) => numbers.reduce((sum, number) => sum + (log.fish[species(number).id] ? 1 : 0), 0);

export function bookMenu(player) {
  const log = logOf(player), kinds = Object.keys(log.fish).length;
  return list(player, {
    title: t("gui.kingdomsatwar.fish_book.title"), body: lines(t("fishing.kingdomsatwar.book.treasures", log.total, log.treasures), join("§7", t("kaw.book.kinds", kinds, COUNT))),
    entries: CHAPTERS.map(name => ({ text: t(`fishing.kingdomsatwar.chapter.${name}`), info: `${caught(log, chapter(name))} / ${chapter(name).length}`, run: () => chapterMenu(player, name) })),
  });
}
const back = run => ({ text: t("kaw.menu.back"), run });

function chapterMenu(player, name) {
  const log = logOf(player);
  return list(player, {
    title: t(`fishing.kingdomsatwar.chapter.${name}`), body: t(`fishing.kingdomsatwar.chapter.${name}.tip`),
    entries: [...waters(name).map(group => ({ text: group.name, info: `${caught(log, group.fish)} / ${group.fish.length}`, run: () => waterMenu(player, name, group) })), back(() => bookMenu(player))],
  });
}

function waterMenu(player, name, group) {
  const log = logOf(player);
  return list(player, {
    title: group.name, body: t(`fishing.kingdomsatwar.chapter.${name}`),
    entries: [
      ...group.fish.map(number => {
        const fish = species(number), known = log.fish[fish.id];
        return {
          text: known ? fishName(fish.id) : "???", info: join(t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), known ? ` · ${known[1]} cm · ×${known[0]}` : ""),
          run: () => fishPage(player, name, group, fish),
        };
      }), back(() => chapterMenu(player, name)),
    ],
  });
}

/** Alles, was das Buch über eine Art weiß. */
export function describe(log, fish) {
  const known = log.fish[fish.id], where = fish.biome ? biomeName(fish.biome) : commas(fish.habitats.filter(h => HABITATS.includes(h)).map(h => t(`fishing.kingdomsatwar.habitat.${h}`)));
  const medium = fish.media.includes("L") && !fish.media.includes("W") ? t("fishing.kingdomsatwar.medium.lava") : fish.media.includes("V") && !fish.media.includes("W") ? t("fishing.kingdomsatwar.medium.void") : "";
  const first = [join(rarityColor(fish.rarity), t(`fishing.kingdomsatwar.rarity.${RARITIES[fish.rarity]}`), "§r · ", where, medium)];
  if (!known) return lines(...first, "", join("§7", t("fishing.kingdomsatwar.uncaught")));
  const bites = [t(`fishing.kingdomsatwar.time.${fish.time}`), ...(fish.weather === "any" ? [] : [t(`fishing.kingdomsatwar.weather.${fish.weather}`)])];
  const eaten = !log.eaten[fish.id] ? t("fishing.kingdomsatwar.eaten.unknown")
    : fish.effects.length || fish.special !== "none" ? commas([...fish.effects.map(effectText), ...(fish.special === "none" ? [] : [t(`fishing.kingdomsatwar.special.${fish.special}`)])]) : t("fishing.kingdomsatwar.eaten.none");
  return lines(
    ...first, join("§7", commas(bites)), "", join(t("fishing.kingdomsatwar.count", known[0]), " · ", t("fishing.kingdomsatwar.record", known[1])),
    join("§7", t("fishing.kingdomsatwar.size", fish.low, fish.high)), "", join("§b", t("fishing.kingdomsatwar.eaten"), " ", eaten), "", join("§o", ...note(fish.number)),
  );
}
const fishPage = (player, name, group, fish) => list(player, {
  title: logOf(player).fish[fish.id] ? fishName(fish.id) : "???", body: describe(logOf(player), fish), entries: [back(() => waterMenu(player, name, group))],
});

menuEntry({ order: 60, text: t("gui.kingdomsatwar.fish_book.title"), icon: "textures/kaw/item/fish_bag", run: bookMenu });
