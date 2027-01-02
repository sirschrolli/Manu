// Alle Einstellungen an einem Ort: Hauptmenü → Einstellungen. Jedes Thema meldet seine hier an:
//   option({ group: "controls", order: 10, field: player => ({ type: "toggle", label, value }), set: (player, value) => … })
//   option({ group: "sound", field: player => ({ type: "choice", label, options, value: Nummer }), set: (player, nummer) => … })      ebenso "slider" mit min, max, step
//   option({ group: "world", field: player => ({ type: "numbers", label, values: [8, 16, 32], value: 16, usual: 32 }), set: (player, zahl) => … })      eine Zahl (`usual`: die Vorgabe)
//   option({ group: "help", text, icon, run: player => … })            etwas zum Öffnen (Intro ansehen, Ruckel-Test); `show(player)`: nur für manche
//   optionNote("sound", player => t("…"))                              eine Zeile daneben (welches Stück gerade läuft)
// Gibt `field` nichts zurück, gibt es die Einstellung für ihn gerade nicht. Ein Klick stellt sofort um, und dasselbe Fenster steht wieder da. Mit `tip` (einer Erklärung)
// öffnet er stattdessen eine Seite, auf der sie und alle Möglichkeiten stehen: so bei allem, was für die ganze Welt gilt (core/world_options.js).
import { menuEntry } from "./hub.js";
import { list } from "./menu.js";
import { join, lines, t } from "./text.js";
import { report } from "./time.js";

const ART = "textures/kaw/gui/fenster/";
/** Die Seiten und ihr Bild. Auf „help“ liegt nur, was man bei Ärger braucht; es steht gleich vorn. */
const GROUPS = { view: `${ART}wahl_big`, controls: `${ART}steuerung`, sound: "textures/ui/sound_glyph_color", games: "textures/items/fishing_rod_uncast", story: "textures/kaw/item/chronicle",
  world: "textures/ui/World" };
const FRONT = "help";
/** Mehr Möglichkeiten stehen auf einer eigenen Seite; bis hierher schaltet ein Klick zur nächsten weiter. */
const FEW = 4;

const options = [], notes = [];
export function option(entry) {
  options.push({ group: "games", order: 50, ...entry });
  options.sort((a, b) => a.order - b.order);
}
export const optionNote = (group, fn) => void notes.push({ group, fn });

const given = (value, player) => (typeof value === "function" ? value(player) : value);
const back = to => ({ text: t("gui.back"), run: to });

/** Die Möglichkeiten eines Reglers wie bei einer Auswahl: [Werte, Namen, Nummer der jetzigen]. */
function choices({ type, options: names, value, values: numbers, usual, min = 0, max, step = 1 }) {
  if (type === "choice") return [names.map((_, i) => i), names, value];
  const named = (one, name) => (one === usual ? join(name, " §7", t("kaw.options.usual")) : name);
  if (type === "toggle") return [[true, false], [named(true, t("kaw.options.on")), named(false, t("kaw.options.off"))], value ? 0 : 1];
  if (type === "numbers") {
    const all = [...new Set([...numbers, value])].sort((a, b) => a - b);
    return [all, all.map(n => named(n, String(n))), all.indexOf(value)];
  }
  const values = Array.from({ length: Math.floor((max - min) / step) + 1 }, (_, i) => min + i * step);
  return [values, values.map(v => (v ? `${v} %` : t("kaw.options.off"))), values.reduce((best, v, i) => (Math.abs(v - value) < Math.abs(values[best] - value) ? i : best), 0)];
}

function row(player, entry, again) {
  if (!entry.field) return entry.show?.(player) === false ? undefined : { text: given(entry.text, player), info: given(entry.info, player), icon: entry.icon, run: entry.run };
  const field = entry.field(player);
  if (!field) return undefined;
  const change = value => () => (entry.set(player, value), again(entry)), { label, short = label, value, tip } = field, toggle = field.type === "toggle";
  const icon = entry.icon ?? (toggle ? `${ART}schalter_${value ? "an" : "aus"}` : `${ART}weiter`);
  if (toggle && !tip) return { text: label, icon, run: change(!value) };
  const [values, names, now] = choices(field), text = join(short), info = toggle ? undefined : join("§e", names[now]);
  if (values.length <= FEW && !tip) return { text, info, icon, run: change(values[(now + 1) % values.length]) };
  return { text, info, icon, run: () => list(player, {
    title: short, body: tip ?? (label === short ? undefined : label),
    entries: [...names.map((name, i) => ({ text: i === now ? join("§a", name) : name, icon: i === now ? `${ART}gewaehlt` : undefined, focus: i === now, run: change(values[i]) })), back(() => again(entry))],
  }) };
}

function rows(player, group, again, last) {
  return options.filter(entry => entry.group === group).flatMap(entry => {
    try {
      const made = row(player, entry, again);
      return made ? [{ ...made, focus: entry === last }] : [];
    } catch (error) {
      report("Einstellungen", error);
      return [];
    }
  });
}

/** Eine Seite; `last`: was er gerade umgestellt hat. */
export function openOptionGroup(player, group, last) {
  const more = notes.filter(note => note.group === group).flatMap(note => note.fn(player) ?? []);
  return list(player, {
    title: t(`kaw.options.${group}`), body: lines(t(`kaw.options.${group}.body`), ...more.flatMap(note => ["", note])),
    rows: true, entries: [...rows(player, group, entry => openOptionGroup(player, group, entry), last), back(openOptions)],
  });
}

export function openOptions(player) {
  const pages = Object.keys(GROUPS).filter(group => rows(player, group).length);
  return list(player, {
    title: t("kaw.options.title"), body: t("kaw.options.body"),
    entries: [...pages.map(group => ({ text: join("§l", t(`kaw.options.${group}`), "§r"), info: join("§8", t(`kaw.options.${group}.info`)), icon: GROUPS[group], run: () => openOptionGroup(player, group) })),
      ...rows(player, FRONT, () => openOptions(player))],
  });
}
menuEntry({ order: 95, text: t("kaw.options.title"), icon: `${ART}zahnrad`, run: openOptions });
