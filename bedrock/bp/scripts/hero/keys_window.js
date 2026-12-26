// „Tasten und Griffe“: alles, was man drücken und antippen kann, auf einer Seite – passend zu dem Gerät, mit dem er gerade spielt, und zu dem, was er
// eingestellt hat. Zu finden als Kachel im Hauptmenü und unter Einstellungen → Steuerung.
import { onGamepad, onKeyboard } from "../core/device.js";
import { menuEntry } from "../core/hub.js";
import { drawn, list } from "../core/menu.js";
import { openOptionGroup, option } from "../core/options.js";
import { join, lines, t } from "../core/text.js";
import { bookKey, setting } from "./settings.js";

const K = (name, ...args) => t(`kaw.hero.keys.${name}`, ...args);
const row = (key, what) => join("§e", key, "§r – ", what), part = (name, rows) => (rows.length ? ["", join("§6", K(name), "§r"), ...rows] : []);

/** `back`: wohin „Zurück“ führt; ohne das ins Hauptmenü, wenn er von dort kommt. */
export function openKeys(player, back) {
  const keyboard = onKeyboard(player), number = keyboard ? bookKey(player) : undefined, trigger = setting(player, "trigger");
  const world = [
    row(number && setting(player, "book_key") ? K("number_or_use", number) : K("use_book"), K("menu_opens")),
    trigger !== "menu" && row(trigger === "book" && number ? t("kaw.hero.trigger.book_at", number) : t(`kaw.hero.trigger.${trigger}`), t("kaw.hero.settings.trigger")),
    setting(player, "emote") && row(K(keyboard ? "emote_key" : "emote"), K("menu_opens")),
    row(K("use_jewel"), K("jewel")),
    row(K("use_pack"), K("pack")),
    row(K("use_staff"), K("staff")),
    setting(player, "pat") && row(K("tap_pet"), K("pet")),
  ].filter(Boolean);
  const windows = !drawn(player) ? [] : keyboard ? [row("1–9", K("numbers")), row("Q", K("back")), row(K("escape"), K("close"))] : onGamepad(player) ? [row(K("shoulders"), K("turn")), row(K("pad_close"), K("close"))] : [];
  return list(player, {
    title: K("title"), entries: back ? [{ text: t("gui.back"), run: back }] : [],
    body: lines(join("§6", K("world"), "§r"), ...world, ...part("windows", windows), ...part("games", [row(K("jump"), K("strike")), row(K("sneak"), K("stop"))])),
  });
}
option({ group: "controls", order: 5, text: K("title"), icon: "textures/kaw/gui/fenster/steuerung", run: player => openKeys(player, () => openOptionGroup(player, "controls")) });
menuEntry({ order: 94, filler: true, text: K("title"), tile: K("tile"), icon: "textures/kaw/gui/fenster/steuerung", run: player => openKeys(player) });
