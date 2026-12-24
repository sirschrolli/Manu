// Das Fenster des Helden: Stufe und nächstes Ziel, dahinter Talentbaum, Fähigkeiten, Werte und Einstellungen (Zubehör und Rucksack melden ihre
// Einträge selbst an). Zu finden in der Chronik, über `/kingdomsatwar:held` oder über „Held“ in jedem Fenster der Mod.
import { ask } from "../core/bus.js";
import { menuEntry } from "../core/hub.js";
import { maxMana } from "../core/mana.js";
import { form, list } from "../core/menu.js";
import { allStats } from "../core/stats.js";
import { join, lines, t } from "../core/text.js";
import { ABILITIES, CRYSTAL, NODES } from "../data/hero.js";
import { choose, chosen, restTicks, use, waiting } from "./abilities.js";
import { decimal, number } from "./format.js";
import { G, glyphBar } from "./glyphs.js";
import { body as vitals } from "./hud.js";
import { triggerText } from "./learn.js";
import { tone } from "./level.js";
import { OPTIONS, bookKey, set, setting, TRIGGERS } from "./settings.js";
import { has, hero, levelFor, progress, rank, total } from "./state.js";
import { immortalRest } from "./strikes.js";
import { showTree, treeHome } from "./tree_view.js";
import { goalLine } from "./tree_window.js";
import { unspent } from "./tree.js";

const ICONS = "textures/kaw/gui/hero/";
/** Bis zu dieser Stufe steht im Fenster, wofür es Heldenerfahrung gibt. */
const NEWCOMER = 5;
const extra = [];
/** Weitere Einträge im Fenster des Helden: { order, text, info, icon, run, show } (Texte dürfen Funktionen des Spielers sein). */
export function heroEntry(entry) {
  extra.push(entry);
  extra.sort((a, b) => a.order - b.order);
}
const given = (value, player) => (typeof value === "function" ? value(player) : value);

export function openHero(player) {
  const data = hero(player), level = levelFor(data.xp), top = level >= 1000, free = unspent(data);
  const body = [
    ["§6", G.badge, " ", t("gui.kingdomsatwar.character.level.tip", level, 1000)],
    [glyphBar(progress(data.xp), 12), " §e", top ? t("gui.kingdomsatwar.character.experience.max", number(data.xp)) : t("gui.kingdomsatwar.character.experience", number(data.xp), number(total(level + 1)))],
    [free ? "§a" : "§7", t("gui.kingdomsatwar.character.points", free)],
    ["§7", t("gui.kingdomsatwar.character.biomes", data.biomes.length), "   ", G.skull, " ", data.deaths],
    ["§c", t("gui.kingdomsatwar.character.hearts", data.crystals.heart, CRYSTAL.MAX), "   §b", t("gui.kingdomsatwar.character.mana", data.crystals.mana, CRYSTAL.MAX)],
  ];
  if (level < NEWCOMER) body.push(["§e", t("kaw.hero.how")]);
  const goal = goalLine(data);
  if (goal) body.push(goal);
  if (has(player, "immortal")) {
    const rest = immortalRest(player);
    body.push(["§e", rest ? t("gui.kingdomsatwar.character.immortal.rest", Math.ceil(rest / 1200)) : t("gui.kingdomsatwar.character.immortal.ready")]);
  }
  const picked = chosen(player);
  const entries = [
    { order: 10, text: join("§l", t("gui.kingdomsatwar.tree.title")), info: join(free ? "§2" : "§8", t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free)), icon: `${ICONS}emblem`, run: p => showTree(p) },
    { order: 20, text: join("§l", t("gui.kingdomsatwar.character.tab.abilities")), info: join("§8", picked ? t(`hero.kingdomsatwar.ability.${picked}`) : t("kaw.hero.abilities.none")),
      icon: `${ICONS}ability/${picked ?? "none"}`, run: openAbilities },
    { order: 50, text: join("§l", t("gui.kingdomsatwar.character.stats")), icon: "textures/items/iron_chestplate", run: openStats },
    { order: 60, text: join("§l", t("kaw.hero.settings")), icon: "textures/items/comparator", run: openSettings },
    ...extra.filter(entry => !entry.show || entry.show(player)).map(entry => ({ ...entry, text: given(entry.text, player), info: given(entry.info, player) })),
  ].sort((a, b) => a.order - b.order);
  return list(player, { title: t("kaw.hero.menu"), body: lines(...body.map(part => join(...part))), entries });
}

treeHome(openHero);

// ------------------------------------------------------------------------------------------------ Fähigkeiten
export function openAbilities(player) {
  const picked = chosen(player);
  const entries = Object.keys(ABILITIES).map(id => {
    const name = [tone(ABILITIES[id].color), t(`hero.kingdomsatwar.ability.${id}`), "§r"];
    if (!has(player, id)) {
      return { text: join(G.lock, " §8", t(`hero.kingdomsatwar.ability.${id}`)), info: join("§8", t("gui.kingdomsatwar.character.ability.from", NODES[id].l)), icon: `${ICONS}ability/${id}_rest`, run: () => showTree(player, { name: id, back: openAbilities }) };
    }
    const wait = waiting(player, id);
    return {
      text: join(id === picked ? "§e★ " : "", ...name),
      info: wait > 0 ? join("§c", t("gui.kingdomsatwar.character.ability.rest", Math.ceil(wait / 20))) : join("§2", t("gui.kingdomsatwar.character.ability.ready")),
      icon: `${ICONS}ability/${id}${wait > 0 ? "_rest" : ""}`, run: () => openAbility(player, id),
    };
  });
  entries.push({ text: join("§8", t("kaw.hero.back")), icon: `${ICONS}lock`, run: openHero });
  return list(player, { title: t("gui.kingdomsatwar.character.tab.abilities"), body: lines(join("§7", t(Object.keys(ABILITIES).some(id => has(player, id)) ? "kaw.hero.abilities.how" : "kaw.hero.abilities.first")), join("§e", triggerText(player))), entries });
}

function openAbility(player, id) {
  const entries = [
    { text: join("§2§l", t("kaw.hero.abilities.use")), icon: `${ICONS}ability/${id}`, run: () => use(player, id) },
    ...(chosen(player) === id ? [] : [{ text: join("§l", t("kaw.hero.abilities.choose")), icon: `${ICONS}badge`, run: () => (choose(player, id), openAbilities(player)) }]),
    { text: join("§l", t("kaw.hero.abilities.node")), icon: `${ICONS}emblem`, run: () => showTree(player, { name: id, back: openAbilities }) },
    { text: join("§8", t("kaw.hero.back")), icon: `${ICONS}lock`, run: openAbilities },
  ];
  return list(player, { title: t(`hero.kingdomsatwar.ability.${id}`), entries,
    body: lines(join("§f", t(`hero.kingdomsatwar.ability.${id}.desc`)), "", join("§7", t("gui.kingdomsatwar.character.ability.cooldown", decimal(restTicks(id, rank(player, id)) / 20)))) });
}

// ------------------------------------------------------------------------------------------------ Werte
/** Reihenfolge und Darstellung: Name -> "n" Zahl, "p" Prozent, "h" halbe Herzen */
const SHOWN = {
  attack: "n", melee: "p", damage: "p", bow: "p", magic: "p", crit: "p", lifesteal: "p", sweep: "p", thorns: "p", reach: "n", push: "p",
  protection: "p", protection_melee: "p", protection_projectile: "p", protection_magic: "p", protection_fire: "p", protection_fall: "p", protection_explosion: "p",
  knockback: "p", blast: "p", burn: "p", safe_fall: "n", heal: "p", regen: "n",
  speed: "p", sneak: "p", jump: "n", swim: "p", oxygen: "p", surefoot: "p", mining: "p", efficiency: "n", submerged: "p", magnet: "n", build: "n",
  luck: "n", mana_regen: "p", mana_cost: "p", mana_free: "p", xp: "p", bow_save: "p", haggle: "p",
};
export function openStats(player) {
  const { now, max, armor, toughness } = vitals(player), sum = allStats(player);
  const row = (key, value) => join("§7", t(`kaw.hero.stat.${key}`), ": §f", value);
  const main = [
    row("health", join(decimal(now / 2), " / ", decimal(max / 2))), row("armor", decimal(armor)), ...(toughness ? [row("toughness", decimal(toughness, 2))] : []),
    row("mana", String(Math.round(maxMana(player)))), "",
  ];
  const rest = Object.entries(SHOWN).filter(([key]) => Math.abs(sum[key] ?? 0) > 1e-4)
    .map(([key, kind]) => row(key, join(sum[key] > 0 ? "+" : "", decimal(kind === "p" ? sum[key] * 100 : sum[key], kind === "p" ? 1 : 2), kind === "p" ? " %" : "")));
  return list(player, { title: t("gui.kingdomsatwar.character.stats"), body: lines(join("§8", t("gui.kingdomsatwar.character.stats.hint")), "", ...main, ...rest),
    entries: [{ text: join("§8", t("kaw.hero.back")), icon: `${ICONS}lock`, run: openHero }] });
}

// ------------------------------------------------------------------------------------------------ Einstellungen
const HUD = ["bar", "line", "off"];
export async function openSettings(player) {
  const key = bookKey(player), ways = TRIGGERS.map(name => (name === "book" && key ? t("kaw.hero.trigger.book_at", key) : t(`kaw.hero.trigger.${name}`)));
  const values = await form(player, {
    title: t("kaw.hero.settings"),
    fields: [
      { type: "choice", label: t("kaw.hero.settings.hud"), options: HUD.map(name => t(`kaw.hero.settings.hud.${name}`)), value: HUD.indexOf(setting(player, "hud")) },
      { type: "toggle", label: t("kaw.hero.settings.hearts"), value: setting(player, "hearts") },
      { type: "toggle", label: key ? t("kaw.hero.settings.book_key_at", key) : t("kaw.hero.settings.book_key"), value: setting(player, "book_key") },
      { type: "choice", label: t("kaw.hero.settings.trigger"), options: ways, value: TRIGGERS.indexOf(setting(player, "trigger")) },
      { type: "toggle", label: t("kaw.hero.settings.emote"), value: setting(player, "emote") },
      { type: "toggle", label: t("kaw.hero.settings.plain"), value: setting(player, "plain") },
      { type: "toggle", label: t("kaw.hero.settings.aura"), value: setting(player, "aura") },
      { type: "toggle", label: t("kaw.hero.settings.pat"), value: setting(player, "pat") },
      ...OPTIONS.map(option => option.field(player)),
    ],
    submit: t("kaw.hero.settings.save"),
  });
  if (!values) return undefined;
  const [hud, hearts, book_key, trigger, emote, plain, aura, pat, ...others] = values;
  Object.entries({ hud: HUD[hud], hearts, book_key, trigger: TRIGGERS[trigger], emote, plain, aura, pat }).forEach(([name, value]) => set(player, name, value));
  others.forEach((value, i) => value !== undefined && OPTIONS[i].set(player, value));
  return openHero(player);
}

menuEntry({ order: 10, text: player => join("§l", t("kaw.hero.menu"), "§r §8", t("hud.kingdomsatwar.hero.level", levelFor(hero(player).xp))), icon: `${ICONS}badge`, run: openHero, show: player => !ask("waiting", { player }, false) });
