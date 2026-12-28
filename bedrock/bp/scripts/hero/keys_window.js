// „Tasten und Griffe“: alles, was man drücken und antippen kann, auf einer Seite – passend zu dem Gerät, mit dem er gerade spielt, und zu dem, was er
// eingestellt hat. Zu finden als Kachel im Hauptmenü und unter Einstellungen → Steuerung.
import { ask } from "../core/bus.js";
import { onGamepad, onKeyboard, onTouch } from "../core/device.js";
import { menuEntry, numbersOf } from "../core/hub.js";
import { drawn, list } from "../core/menu.js";
import { openOptionGroup, option } from "../core/options.js";
import { join, lines, t } from "../core/text.js";
import { bookKey, setting } from "./settings.js";

const K = (name, ...args) => t(`kaw.hero.keys.${name}`, ...args);
const row = (key, what) => join("§e", key, "§r – ", what), part = (name, rows) => (rows.length ? ["", join("§6", K(name), "§r"), ...rows] : []);
/** Was die Zahlen im Hauptmenü öffnen (`order` wie in core/hub.js): Wofür Java eine eigene Taste hat, genügen hier zwei Griffe – erst die Zahl der Chronik, dann diese. */
const TILES = [[10, "kaw.hero.menu"], [11, "gui.kingdomsatwar.tree.title"], [11.5, "gui.kingdomsatwar.accessories.title"], [12, "kaw.hero.backpack.open"], [0, "kaw.story.menu"], [5, "kaw.quest.book"],
  [70, "gui.kingdomsatwar.group.title"], [22, "kaw.events.vampire.menu"], [63, "kaw.progress.title"], [20, "kaw.town.menu"]];
/** … und wo das Fischbuch liegt (in Java die Taste H): Es hat dort keine Zahl. */
function tiles(player, at) {
  return [...TILES.filter(([order]) => at.has(order)).flatMap(([order, name], i) => [i ? "§7 · " : "", `§e${at.get(order)}§r `, t(name)]),
    "§7 · §r", K("inside", t("gui.kingdomsatwar.fish_book.title"), t("kaw.hub.books"))];
}
/** Was bei „Fähigkeit einsetzen“ steht. Das Fähigkeitenrad (in Java dieselbe Taste, gehalten) ist im Fenster des Helden immer die zweite Kachel (hero/menu_window.js). */
const ability = (number, at) => (at?.has(10) ? join(t("kaw.hero.settings.trigger"), "; ", K("wheel", `${number}, ${at.get(10)}, 2`)) : t("kaw.hero.settings.trigger"));

/** `back`: wohin „Zurück“ führt; ohne das ins Hauptmenü, wenn er von dort kommt. */
export function openKeys(player, back) {
  const keyboard = onKeyboard(player), number = keyboard ? bookKey(player) : undefined, trigger = setting(player, "trigger"), quick = number && setting(player, "book_key"), at = quick && drawn(player) ? numbersOf(player) : undefined;
  const world = [
    row(quick ? K("number_or_use", number) : K("use_book"), K("menu_opens")),
    at && row(K("then", number), join(...tiles(player, at))),
    trigger !== "menu" && row(trigger === "book" && number ? t("kaw.hero.trigger.book_at", number) : t(`kaw.hero.trigger.${trigger}`), ability(number, at)),
    setting(player, "emote") && row(K(keyboard ? "emote_key" : "emote"), K("menu_opens")),
    row(K("use_jewel"), K("jewel")),
    row(K("use_pack"), K("pack")),
    row(K("use_staff"), K("staff")),
    setting(player, "pat") && row(K("tap_pet"), K("pet")),
    row(K("dragon"), t(`kaw.begleiter.dragon.ride_hint${onTouch(player) ? "_touch" : ""}`)),
    ask("vampire", { player }) && row(K("air_jump"), t("key.kingdomsatwar.bat_form")),
    row(K("fallen"), K("help_up")),
  ].filter(Boolean);
  const windows = !drawn(player) ? [] : keyboard ? [row("1–9", K("numbers")), row("Q", K("back")), row(K("escape"), K("close"))] : onGamepad(player) ? [row(K("shoulders"), K("turn")), row(K("pad_close"), K("close"))] : [];
  return list(player, {
    title: K("title"), entries: back ? [{ text: t("gui.back"), run: back }] : [],
    body: lines(join("§6", K("world"), "§r"), ...world, ...part("windows", windows), ...part("games", [row(K("jump"), K("strike")), row(K("sneak"), K("stop"))])),
  });
}
option({ group: "controls", order: 5, text: K("title"), icon: "textures/kaw/gui/fenster/steuerung", run: player => openKeys(player, () => openOptionGroup(player, "controls")) });
menuEntry({ order: 94, filler: true, text: K("title"), tile: K("tile"), icon: "textures/kaw/gui/fenster/steuerung", run: player => openKeys(player) });
