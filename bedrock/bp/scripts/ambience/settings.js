// Was jeder Spieler hören und sehen will: der Regler „Biom-Klänge“ (0 = aus), die Schalter für die Musik der Welten und der Kämpfe – dieselben drei wie in den
// Klangoptionen der Java-Mod – und wie viele Teilchen (fürs Handy). Zu finden im Hauptmenü (Chronik).
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { particleWish } from "../core/fx.js";
import { menuEntry } from "../core/hub.js";
import { form } from "../core/menu.js";
import { playerBook } from "../core/store.js";
import { t } from "../core/text.js";
import { guard } from "../core/time.js";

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

const apply = player => particleWish(player, SHARES[setting(player, "particles")] ?? 1);

export function set(player, name, value) {
  book.of(player)[name] = value;
  book.touch(player);
  if (name === "particles") apply(player);
}

export async function openSounds(player) {
  const values = await form(player, {
    title: t("kaw.ambience.menu"),
    fields: [
      { type: "slider", label: t("kingdomsatwar.options.biomeAmbience"), min: 0, max: 100, step: 10, value: setting(player, "biomes") },
      { type: "toggle", label: t("kingdomsatwar.options.worldMusic"), value: setting(player, "world") },
      { type: "toggle", label: t("kingdomsatwar.options.battleMusic"), value: setting(player, "battle") },
      { type: "choice", label: t("kaw.ambience.particles"), options: NAMES.map(name => t(`kaw.ambience.particles.${name}`)), value: NAMES.indexOf(setting(player, "particles")) },
    ],
  });
  if (!values) return;
  ["biomes", "world", "battle"].forEach((name, i) => set(player, name, values[i]));
  set(player, "particles", NAMES[values[3]] ?? "many");
}

menuEntry({ order: 95, text: t("kaw.ambience.menu"), icon: "textures/ui/sound_glyph_color_2x", run: openSounds });
world.afterEvents.playerSpawn.subscribe(guard("Teilchen", ({ player, initialSpawn }) => {
  if (initialSpawn) apply(player);
}));
world.afterEvents.worldLoad.subscribe(guard("Teilchen", () => everyone().forEach(apply)));
