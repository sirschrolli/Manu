// Was jeder Spieler hören und sehen will: der Regler „Biom-Klänge“ (0 = aus), die Schalter für die Musik der Welten und der Kämpfe – dieselben drei wie in den
// Klangoptionen der Java-Mod – und wie viele Teilchen (fürs Handy). Zu finden im Hauptmenü unter Einstellungen. Dort steht auch, welches Stück gerade läuft.
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { particleWish } from "../core/fx.js";
import { option, optionNote } from "../core/options.js";
import { playerBook } from "../core/store.js";
import { join, t } from "../core/text.js";
import { guard } from "../core/time.js";
import { PIECES } from "../data/music.js";
import { playing } from "./music.js";

const book = playerBook("kaw:sounds", () => ({}));
const DEFAULTS = { biomes: 70, world: true, battle: true };
/** Teilchen: viele, wenige, keine -> Anteil */
const SHARES = { many: 1, few: 0.35, none: 0 };
const NAMES = Object.keys(SHARES);

/** Ein Handy mit wenig Speicher (bis 4 GB) beginnt mit wenigen Teilchen. */
function usual(player) {
  try {
    const { platformType, memoryTier } = player.clientSystemInfo;
    return platformType === "Mobile" && memoryTier <= 2 ? "few" : "many";
  } catch {
    return "many";
  }
}

/** biomes: Lautstärke der Biom-Klänge (0 bis 100); world, battle: spielt die Musik der Welten, der Kämpfe?; particles: „many“, „few“, „none“. */
export const setting = (player, name) => book.of(player)[name] ?? (name === "particles" ? usual(player) : DEFAULTS[name]);

/** So viele Teilchen zugleich verträgt sein Gerät (core/fx.js dünnt aus, was darüber hinausginge); wer wenige will, bekommt auch im wilden Kampf nicht viele. */
function most(player, share) {
  let device;
  try {
    device = player.clientSystemInfo.platformType;
  } catch {
    // simuliert oder eben gegangen
  }
  return ({ Mobile: 420, Desktop: 800 }[device] ?? 600) * (share < 1 ? 0.5 : 1);
}
function apply(player) {
  const share = SHARES[setting(player, "particles")] ?? 1;
  particleWish(player, share, most(player, share));
}

export function set(player, name, value) {
  book.of(player)[name] = value;
  book.touch(player);
  if (name === "particles") apply(player);
}

/** Titel des eigenen Stücks, das er gerade hört: „kingdomsatwar.music.fae_realm“ (Der Glimmerwald). */
export function titleOf(player) {
  const piece = playing(player);
  return piece.startsWith("music.") && piece in PIECES ? `kingdomsatwar.${piece}` : undefined;
}

const own = (order, name, field) => option({ group: "sound", order, field: player => ({ ...field, value: setting(player, name) }), set: (player, value) => set(player, name, value) });
own(10, "biomes", { type: "slider", label: t("kingdomsatwar.options.biomeAmbience"), min: 0, max: 100, step: 10 });
own(20, "world", { type: "toggle", label: t("kingdomsatwar.options.worldMusic") });
own(30, "battle", { type: "toggle", label: t("kingdomsatwar.options.battleMusic") });
option({
  group: "sound", order: 40, icon: "textures/items/glowstone_dust", field: player => ({ type: "choice", label: t("kaw.ambience.particles"), options: NAMES.map(name => t(`kaw.ambience.particles.${name}`)), value: NAMES.indexOf(setting(player, "particles")) }),
  set: (player, choice) => set(player, "particles", NAMES[choice] ?? "many"),
});
optionNote("sound", player => {
  const title = titleOf(player);
  return title && join("§7", t("kaw.ambience.now", t(title)));
});
optionNote("sound", () => ["biomeAmbience", "worldMusic", "battleMusic"].map(name => join("§6", t(`kingdomsatwar.options.${name}`), "§r: ", t(`kingdomsatwar.options.${name}.tooltip`))));

world.afterEvents.playerSpawn.subscribe(guard("Teilchen", ({ player, initialSpawn }) => {
  if (initialSpawn) apply(player);
}));
world.afterEvents.worldLoad.subscribe(guard("Teilchen", () => everyone().forEach(apply)));
