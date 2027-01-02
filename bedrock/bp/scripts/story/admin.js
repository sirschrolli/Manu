// Für Spielleiter (core/admin.js): ein Kapitel aufschlagen – mit allem, was bis dahin geschehen sein muss – und alle Orte dieser Welt in die
// eigene Chronik eintragen.
import { system } from "@minecraft/server";
import { adminEntry, openAdmin } from "../core/admin.js";
import { everyone } from "../core/everyone.js";
import { confirm, list } from "../core/menu.js";
import { join, t, tell } from "../core/text.js";
import { eagerly } from "../world/climate.js";
import { SITES, worldOf } from "../world/places.js";
import { nearest } from "../world/plan.js";
import { CHAPTERS, chapter, ELEMENTS } from "./chapters.js";
import { whereabouts } from "./locate.js";
import { chapterLabel, chapterName, silence } from "./narrator.js";
import { enlist } from "./places.js";
import { light, openGate, restore } from "./seal.js";
import { current, DEFEATED, own, reach, resetPlayer, resetWorld, seal, setLair, win } from "./state.js";
import { skipQuiet, update } from "./track.js";

/** Ziel -> das Kapitel, ab dem es erreicht sein muss */
const NEEDS = [["town_founded", "chronicle"], ["recruited", "chronicle"], ["found_circle", "dragon_1"], ["entered_shadow", "nyxar"], ["nyxar_defeated", "crown"], ["crowned", "void"],
  ["entered_void", "abyss"], ["king_defeated", "abyss"], ["entered_abyss", "creator"], ["eater_defeated", "creator"], ["creator_defeated", "end"]];
const GREAT = new Set(["nyxar_defeated", "king_defeated", "eater_defeated", "creator_defeated"]);

/** Schlägt ein Kapitel auf: Ziele des Spielers und der Stand der Welt (freie Drachen, Splitter, Siegel, große Siege) passen danach dazu. */
export function setChapter(player, id) {
  const wanted = chapter(id), first = chapter("dragon_1").index, broken = wanted.index >= chapter("seal").index;
  const free = Math.max(0, Math.min(ELEMENTS.length, broken ? ELEMENTS.length : wanted.index - first));
  resetPlayer(player);
  resetWorld();
  silence(player);
  for (const [flag, from] of NEEDS) if (wanted.index >= chapter(from).index) GREAT.has(flag) ? win(flag) : reach(player, flag);
  for (const element of ELEMENTS.slice(0, free)) setLair(element, { phase: DEFEATED });
  Object.assign(seal.data, { inserted: ELEMENTS.slice(0, free), broken });
  seal.touch();
  const { center } = seal.data;
  if (center) {
    restore(center);
    for (const element of seal.data.inserted) light(center, element);
    if (broken) openGate(center);
  }
  own.of(player).card = wanted.index - 1;
  own.touch(player);
  skipQuiet(player);
  for (const other of everyone()) update(other);
}

const back = { text: t("kaw.story.back"), run: openAdmin };
const choose = async (player, found) => {
  const sure = await confirm(player, { title: join(chapterLabel(found), " – ", chapterName(found)), body: t("kaw.story.admin.chapter.sure"), yes: t("kaw.story.admin.chapter.yes"), no: t("kaw.story.back") });
  if (!sure) return openChapters(player);
  setChapter(player, found.id);
  return tell(player, "§a", t("kaw.story.admin.chapter.done", chapterLabel(found)));
};
const openChapters = player => list(player, {
  title: t("kaw.story.admin.chapter"),
  body: t("kaw.story.admin.chapter.body", chapterLabel(current(player))),
  entries: [...CHAPTERS.filter(found => found.id !== "prolog").map(found => ({ text: join(chapterLabel(found), " – ", chapterName(found)), run: p => choose(p, found) })), back],
});
adminEntry({ order: 50, text: t("kaw.story.admin.chapter"), icon: "textures/kaw/item/chronicle", run: openChapters });

const searching = new Set();
/** Sucht zu jeder Art von Bauwerk dieser Welt das nächste und trägt es ein; steht dort noch keines, entsteht es, sobald jemand hinkommt. */
export async function revealPlaces(player) {
  if (searching.has(player.id)) return 0;
  searching.add(player.id);
  let count = 0;
  try {
    const { dimension } = player, here = worldOf(dimension);
    tell(player, "§7", t("kaw.story.admin.places.search"));
    for (const kind of Object.keys(SITES).filter(name => (SITES[name].world ?? "overworld") === here)) {
      if (!player.isValid || player.dimension.id !== dimension.id) break;
      const place = whereabouts(kind, player.location, dimension) ?? await eagerly(nearest(kind, dimension, player.location));
      if (place && enlist(player, kind, place)) count++;
      await system.waitTicks(1);
    }
    if (player.isValid) tell(player, "§a", t("kaw.story.admin.places.done", count));
  } finally {
    searching.delete(player.id);
  }
  return count;
}
adminEntry({ order: 60, text: t("kaw.story.admin.places"), icon: "textures/kaw/item/waystone_compass_16", run: revealPlaces });
