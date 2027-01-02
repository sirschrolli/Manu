// Für Spielleiter (core/admin.js): jedes Ereignis gleich hier und jetzt starten, die Jahreszeit setzen, jemanden zum Vampir machen – und einstellen, wie
// lang die Jahreszeiten sind. Was der Uhr folgt (Blutmond, Finsternis, Sternschnuppen, Fest), beginnt sofort: Die Uhr wird auf seine Stunde gestellt. Den
// Angelwettbewerb startet craft/admin.js.
import { world } from "@minecraft/server";
import { CONSTELLATIONS } from "../data/events.js";
import { adminEntry, openAdmin } from "../core/admin.js";
import { form, list } from "../core/menu.js";
import { lines, t, tell } from "../core/text.js";
import { worldOption } from "../core/world_options.js";
import { callBloodMoon, isBloodMoon, RISE } from "./bloodmoon.js";
import { days, LENGTH, SEASONS, setLength } from "./calendar.js";
import { DAY, day, time } from "./clock.js";
import { callEclipse, isEclipse, TOTAL_START } from "./eclipse.js";
import { callFestival } from "./festival.js";
import { checkNow, running } from "./frame.js";
import { startHunt } from "./hunt/index.js";
import { overworld } from "./land.js";
import { callMeteors, fallNear } from "./meteors.js";
import { jumpTo, todayLine } from "./seasons.js";
import { forceStars } from "./stars.js";
import { callStorm } from "./storms.js";
import { cure, turn } from "./vampire/blood.js";
import { isVampire } from "./vampire/state.js";
import { callEruption, nearestCrater } from "./volcano.js";
import { callHeatStorm, callWildfire } from "./wildfire.js";

const key = (name, ...args) => t(`kaw.events.admin.${name}`, ...args);
/** Stellt die Uhr auf diese Stunde – heute, oder morgen, wenn sie schon vorbei ist. */
function at(hour, until = hour) {
  const now = time();
  if (now >= hour && now < until) return;
  world.setAbsoluteTime((day() + (now >= until ? 1 : 0)) * DAY + hour);
}
/** Ein Ereignis, das der Uhr folgt: rufen und die Uhr auf seine Stunde stellen; läuft es schon, endet es. */
const timed = (on, call, hour, until) => () => {
  if (on()) {
    call(false);
    checkNow();
    return "ended";
  }
  at(hour, until);
  call(true);
  checkNow();
  return undefined;
};
/** Name -> [Bild (aus textures/kaw oder von Minecraft), was geschieht (gibt einen Schlüssel zurück, wenn es anders kam)] */
const EVENTS = {
  blood_moon: ["item/blood_moon_shard", timed(isBloodMoon, callBloodMoon, RISE, 22000)],
  eclipse: ["item/moonstone", timed(isEclipse, callEclipse, TOTAL_START - 200, TOTAL_START)],
  stars: ["item/star_chart", () => {
    at(15000, 20000);
    overworld().setWeather("Clear", 12000);
    forceStars([...CONSTELLATIONS].sort(() => Math.random() - 0.5).slice(0, 2).map(c => c.id));
  }],
  meteors: ["item/meteoric_iron_ingot", timed(() => running("meteor"), callMeteors, 13500, 20000)],
  meteor: ["item/raw_meteoric_iron", player => (fallNear(player, 24, 90) ? undefined : "no_place")],
  hunt: ["item/dragon_horn", player => {
    at(14000, 22000);
    return startHunt(player) ? undefined : "no_place";
  }],
  festival: ["item/may_punch", timed(() => running("festival"), callFestival, 1000, 16000)],
  sandstorm: ["textures/blocks/sand", () => callStorm("sand")],
  snowstorm: ["item/frost_flower", () => callStorm("snow")],
  volcano: ["item/volcanic_ash", player => {
    const crater = nearestCrater(player.location);
    if (!crater) return "no_volcano";
    callEruption(crater);
    return undefined;
  }],
  wildfire: ["item/ember_scale", player => (callWildfire(player.location) ? undefined : "no_forest")],
  heat: ["item/ember_fang", () => callHeatStorm()],
};

export function openEvents(player) {
  return list(player, {
    title: key("title"), body: key("body"),
    entries: [
      ...Object.entries(EVENTS).map(([name, [icon, run]]) => ({
        text: key(name), icon: icon.startsWith("textures/") ? icon : `textures/kaw/${icon}`,
        run() {
          const answer = run(player);
          tell(player, answer && answer !== "ended" ? "§c" : "§a", key(answer ?? "started", key(name)));
        },
      })),
      ...SEASONS.map(name => ({ text: key("season", t(`season.kingdomsatwar.${name}`)), icon: `textures/kaw/gui/season/${name}`, run: () => void jumpTo(name) })),
      { text: key(isVampire(player) ? "human" : "vampire"), icon: "textures/kaw/gui/vampire/emblem", run: () => (isVampire(player) ? cure(player) : turn(player)) },
      { text: t("kaw.admin.back"), run: openAdmin },
    ],
  });
}
adminEntry({ order: 45, text: key("title"), icon: "textures/kaw/item/star_chart", show: player => player.dimension.id === "minecraft:overworld", run: openEvents });

/** Wie lang eine Jahreszeit dauert (`seasonDays` der Java-Mod). */
const length = more => t(`kingdomsatwar.configuration.seasonDays${more ?? ""}`);
export async function openLength(player) {
  const values = await form(player, { title: length(), fields: [{ type: "slider", label: lines(length(".tooltip"), "", length()), min: LENGTH.min, max: LENGTH.max, value: days() }] });
  if (!values) return;
  setLength(values[0]);
  tell(player, "§a", todayLine());
}
adminEntry({ order: 46, text: length(), icon: "textures/kaw/gui/season/autumn", run: openLength });
worldOption("seasonDays", { order: 100, value: LENGTH.usual, choices: [4, 8, 12, 16, 24, 32, 48, 64, 96, 120], read: days, write: setLength });
