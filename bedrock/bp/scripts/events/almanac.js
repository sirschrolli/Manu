// Der Kalender in der Chronik: welche Jahreszeit ist, wann die nächste und das nächste Fest kommen, der Mond, was heute Nacht am Himmel steht.
import { world } from "@minecraft/server";
import { count } from "../core/coins.js";
import { hubBody, menuEntry } from "../core/hub.js";
import { list } from "../core/menu.js";
import { ask } from "../core/bus.js";
import { join, lines, t } from "../core/text.js";
import { dayInSeason, days, MOON, season, SEASON_COLOR, SEASONS } from "./calendar.js";
import { day } from "./clock.js";
import { daysUntil, festivalIn, festivalOf, nameOf as feastName } from "./festival.js";
import { todayLine } from "./seasons.js";
import { openChart, skyLine } from "./stars.js";

const key = (name, ...args) => t(`kaw.events.almanac.${name}`, ...args);
const seasonName = name => t(`season.kingdomsatwar.${name}`);
/** „heute“, „morgen“, „in 5 Tagen“ */
export const inDays = n => (n === 0 ? key("today") : n === 1 ? key("tomorrow") : key("days", n));

export function openAlmanac(player) {
  const now = season(), next = SEASONS[(SEASONS.indexOf(now) + 1) % SEASONS.length], left = days() - dayInSeason(day()), until = daysUntil(), feast = festivalOf(day() + until).id;
  const card = ask("tarot", { player }), chart = count(player, "kingdomsatwar:star_chart") > 0;
  return list(player, {
    title: key("title"),
    body: lines(
      join(SEASON_COLOR[now], "§l", todayLine()), join("§7", key(`season.${now}`)), "",
      key("next", join(SEASON_COLOR[next], seasonName(next), "§r"), inDays(left)),
      key("next", join("§e", feastName(feast), "§r"), inDays(until)), ask("contest_when"), "",
      key("moon", key(`moon.${world.getMoonPhase()}`)), skyLine(player),
      ...(card ? ["", key("card", t(`tarot.kingdomsatwar.${card}`), t(`tarot.kingdomsatwar.${card}.effect`))] : []),
    ),
    entries: [
      ...(chart ? [{ text: t("gui.kingdomsatwar.star_chart.title"), icon: "textures/kaw/item/star_chart", run: () => openChart(player) }] : []),
      ...SEASONS.map(name => ({ text: join(SEASON_COLOR[name] === "§e" ? "§6" : SEASON_COLOR[name], seasonName(name)), icon: `textures/kaw/gui/season/${name}`, run: () => openSeason(player, name) })),
    ],
  });
}
/** Was eine Jahreszeit bringt. */
const openSeason = (player, name) => list(player, {
  title: seasonName(name), body: lines(t(`title.kingdomsatwar.season.${name}`), "", key(`season.${name}`), "", key("feast", Math.min(MOON, days()), feastName(festivalIn(name).id))), picture: `textures/kaw/gui/season/${name}`,
  entries: [{ text: t("gui.back"), icon: `textures/kaw/gui/season/${name}`, run: () => openAlmanac(player) }],
});

// Neben den Kacheln des Hauptmenüs: der Tag und das nächste Fest
hubBody(() => {
  const until = daysUntil();
  return [join(SEASON_COLOR[season()], todayLine()), join("§7", key("next", feastName(festivalOf(day() + until).id), inDays(until)))];
}, { order: 40, tiles: true });
menuEntry({
  order: 64, get icon() { return `textures/kaw/gui/season/${season()}`; }, run: openAlmanac,
  text: () => join(key("menu"), "§r §8", seasonName(season())), tile: () => lines(key("menu"), join("§7", seasonName(season()))),
});
