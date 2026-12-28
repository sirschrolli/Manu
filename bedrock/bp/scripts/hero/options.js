// Die Einstellungen des Helden: wie Fenster und Anzeigen aussehen, womit man Fähigkeiten und das Menü öffnet, was andere von ihm sehen.
import { onGamepad, onTouch } from "../core/device.js";
import { openOptionGroup, option, optionNote } from "../core/options.js";
import { join, t } from "../core/text.js";
import { chooseLook } from "./look.js";
import { bookKey, set, setting, TRIGGERS } from "./settings.js";

const HUD = ["bar", "always", "line", "off"];
const toggle = (group, order, name, label = () => t(`kaw.hero.settings.${name}`)) => option({
  group, order, field: player => ({ type: "toggle", label: label(player), value: setting(player, name) }), set: (player, value) => set(player, name, value),
});

const windows = {
  group: "view", order: 10, icon: "textures/kaw/gui/fenster/wahl_big", text: t("kaw.hero.windows"), info: player => join("§e", t(`kaw.hero.windows.${setting(player, "windows")}`)),
  run: player => chooseLook(player, () => openOptionGroup(player, "view", windows)),
};
option(windows);
option({
  group: "view", order: 20, field: player => ({ type: "choice", label: t("kaw.hero.settings.hud"), options: HUD.map(name => t(`kaw.hero.settings.hud.${name}`)), value: HUD.indexOf(setting(player, "hud")) }),
  set: (player, choice) => set(player, "hud", HUD[choice]),
});
const HEARTS = "kingdomsatwar.configuration.heroHearts";
toggle("view", 30, "hearts", () => t(HEARTS));
optionNote("view", () => join("§6", t(HEARTS), "§r: ", t(`${HEARTS}.tooltip`)));
toggle("view", 60, "aura");

option({
  group: "controls", order: 10, set: (player, choice) => set(player, "trigger", TRIGGERS[choice]),
  field(player) {
    const key = bookKey(player);
    return { type: "choice", label: t("kaw.hero.settings.trigger"), value: TRIGGERS.indexOf(setting(player, "trigger")),
      options: TRIGGERS.map(name => (name === "book" && key ? t("kaw.hero.trigger.book_at", key) : t(`kaw.hero.trigger.${name}`))) };
  },
});
// Finger und Controller haben keine Zahlen: Dort gibt es die Buch-Taste nicht
option({
  group: "controls", order: 20, set: (player, value) => set(player, "book_key", value),
  field(player) {
    if (onTouch(player) || onGamepad(player)) return undefined;
    const key = bookKey(player);
    return { type: "toggle", label: key ? t("kaw.hero.settings.book_key_at", key) : t("kaw.hero.settings.book_key"), value: setting(player, "book_key") };
  },
});
toggle("controls", 30, "emote", player => t(onTouch(player) || onGamepad(player) ? "kaw.hero.settings.emote.any" : "kaw.hero.settings.emote"));
toggle("controls", 40, "pat");
