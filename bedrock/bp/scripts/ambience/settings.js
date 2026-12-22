// Was jeder Spieler hören will: der Regler „Biom-Klänge“ (0 = aus) und die Schalter für die Musik der Welten und der Kämpfe – dieselben drei wie
// in den Klangoptionen der Java-Mod. Zu finden im Hauptmenü (Chronik).
import { menuEntry } from "../core/hub.js";
import { form } from "../core/menu.js";
import { playerBook } from "../core/store.js";
import { t } from "../core/text.js";

const book = playerBook("kaw:sounds", () => ({}));
const DEFAULTS = { biomes: 70, world: true, battle: true };

/** biomes: Lautstärke der Biom-Klänge (0 bis 100); world, battle: spielt die Musik der Welten, der Kämpfe? */
export const setting = (player, name) => book.of(player)[name] ?? DEFAULTS[name];

export function set(player, name, value) {
  book.of(player)[name] = value;
  book.touch(player);
}

export async function openSounds(player) {
  const values = await form(player, {
    title: t("kaw.ambience.menu"),
    fields: [
      { type: "slider", label: t("kingdomsatwar.options.biomeAmbience"), min: 0, max: 100, step: 10, value: setting(player, "biomes") },
      { type: "toggle", label: t("kingdomsatwar.options.worldMusic"), value: setting(player, "world") },
      { type: "toggle", label: t("kingdomsatwar.options.battleMusic"), value: setting(player, "battle") },
    ],
  });
  if (!values) return;
  ["biomes", "world", "battle"].forEach((name, i) => set(player, name, values[i]));
}

menuEntry({ order: 95, text: t("kaw.ambience.menu"), icon: "textures/ui/sound_glyph_color_2x", run: openSounds });
