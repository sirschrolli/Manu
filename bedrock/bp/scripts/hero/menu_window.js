// Das Fenster des Helden: Stufe und nächstes Ziel, dahinter Talentbaum, Fähigkeiten und Werte (Zubehör und Rucksack melden ihre
// Einträge selbst an). Zu finden in der Chronik, über `/kingdomsatwar:held` oder über „Held“ in jedem Fenster der Mod.
import { ask } from "../core/bus.js";
import { onTouch } from "../core/device.js";
import { entryFor, hubBody, menuEntry } from "../core/hub.js";
import { maxMana } from "../core/mana.js";
import { drawn, list } from "../core/menu.js";
import { allStats } from "../core/stats.js";
import { join, lines, t } from "../core/text.js";
import { ABILITIES, CRYSTAL, NODES } from "../data/hero.js";
import { choose, chosen, restTicks, use, waiting } from "./abilities.js";
import { decimal, number } from "./format.js";
import { G, glyphBar } from "./glyphs.js";
import { body as vitals } from "./hud.js";
import { triggerText } from "./learn.js";
import { tone } from "./level.js";
import { strikeDamage } from "./powers.js";
import { has, hero, levelFor, progress, rank, total } from "./state.js";
import { immortalRest } from "./strikes.js";
import { showTree, treeHome } from "./tree_view.js";
import { goalLine } from "./tree_window.js";
import { unspent } from "./tree.js";

const ICONS = "textures/kaw/gui/hero/";
/** Bis zu dieser Stufe steht im Fenster, wofür es Heldenerfahrung gibt. */
const NEWCOMER = 5;
const extra = [];
/** Weitere Einträge im Fenster des Helden: { order, text, info, tile, icon, run, show } (Texte dürfen Funktionen des Spielers sein; `tile`: kurz, für die Kachel auf
 *  dem Heldenblatt). */
export function heroEntry(entry) {
  extra.push(entry);
  extra.sort((a, b) => a.order - b.order);
}
const given = (value, player) => (typeof value === "function" ? value(player) : value);

export function openHero(player) {
  const data = hero(player), level = levelFor(data.xp), top = level >= 1000, free = unspent(data);
  const body = [
    // (Bildzeichen bekommen Weiß davor: Die Schriftfarbe färbt sie sonst ein. Neben den Kacheln ist die Zeile ohne das Abzeichen gerade lang genug.)
    [drawn(player) ? "§6" : `§f${G.badge} §6`, t("gui.kingdomsatwar.character.level.tip", level, 1000)],
    ["§f", glyphBar(progress(data.xp), drawn(player) ? 7 : 12), drawn(player) ? "\n§e" : " §e", top ? t("gui.kingdomsatwar.character.experience.max", number(data.xp)) : t("gui.kingdomsatwar.character.experience", number(data.xp), number(total(level + 1)))],
    [free ? "§a" : "§7", t("gui.kingdomsatwar.character.points", free)],
    // (die Tode stehen gezeichnet auf ihrer eigenen Kachel; ab zehn Biomen und zehn Toden wäre die Zeile hier zu lang)
    ["§7", t("gui.kingdomsatwar.character.biomes", data.biomes.length), ...(drawn(player) ? [] : ["   §f", G.skull, " §7", data.deaths])],
    ["§c", t("gui.kingdomsatwar.character.hearts", data.crystals.heart, CRYSTAL.MAX), "   §b", t("gui.kingdomsatwar.character.mana", data.crystals.mana, CRYSTAL.MAX)],
  ];
  if (level < NEWCOMER) body.push(["§e", t("kaw.hero.how")]);
  const goal = goalLine(data);
  if (goal) body.push(goal);
  if (has(player, "immortal")) {
    const rest = immortalRest(player);
    body.push(["§e", rest ? t("gui.kingdomsatwar.character.immortal.rest", Math.ceil(rest / 1200)) : t("gui.kingdomsatwar.character.immortal.ready")]);
  }
  const picked = chosen(player), about = lines(...body.map(part => join(...part))), points = join(free ? "§a" : "§7", t(free === 1 ? "kaw.hero.hud.point" : "hud.kingdomsatwar.hero.points", free));
  const more = extra.filter(entry => !entry.show || entry.show(player)), ability = picked ? t(`hero.kingdomsatwar.ability.${picked}`) : t("kaw.hero.abilities.none");
  if (drawn(player)) {
    // das Heldenblatt: er selbst, Kacheln, rechts Stand und Werte (tools/kaw/sheet_ui.py)
    const tiles = [
      { order: 10, text: lines(t("gui.kingdomsatwar.tree.title"), join(free ? "§a" : "§7", t(free === 1 ? "kaw.hero.tree.tile.one" : "kaw.hero.tree.tile", free))), icon: `${ICONS}emblem`, run: p => showTree(p) },
      { order: 20, text: lines(t("gui.kingdomsatwar.character.tab.abilities"), join("§7", picked ? ability : t("kaw.hero.abilities.none.tile"))), icon: `${ICONS}ability/${picked ?? "whirlwind_rest"}`, run: openAbilities },
      ...more.map(entry => ({ order: entry.order, icon: entry.icon, run: entry.run, text: given(entry.tile ?? entry.text, player) })),
    ].sort((a, b) => a.order - b.order);
    return list(player, { title: t("kaw.hero.menu"), sheet: true, middle: lines(player.name, join("§6", t("hud.kingdomsatwar.hero.level", level))),
      body: lines(about, "", join("§6", t("gui.kingdomsatwar.character.stats"), "§r"), ...statLines(player)), entries: [...tiles, ...[120, 22].map(order => entryFor(player, order, openHero))].filter(Boolean) });
  }
  const entries = [
    { order: 10, text: join("§l", t("gui.kingdomsatwar.tree.title")), info: points, icon: `${ICONS}emblem`, run: p => showTree(p) },
    { order: 20, text: join("§l", t("gui.kingdomsatwar.character.tab.abilities")), info: join("§8", ability), icon: `${ICONS}ability/${picked ?? "whirlwind_rest"}`, run: openAbilities },
    { order: 50, text: join("§l", t("gui.kingdomsatwar.character.stats")), icon: "textures/items/iron_chestplate", run: openStats },
    ...more.map(entry => ({ ...entry, text: given(entry.text, player), info: given(entry.info, player) })),
  ].sort((a, b) => a.order - b.order);
  return list(player, { title: t("kaw.hero.menu"), body: about, entries });
}

treeHome(openHero);

// ------------------------------------------------------------------------------------------------ Fähigkeiten
/** Gezeichnet ein Rad wie in Java: Ein Klick legt sie auf die Taste, noch einer zeigt, was man sonst mit ihr tun kann. */
function abilityWheel(player, picked) {
  const spokes = Object.keys(ABILITIES).map(id => {
    const known = has(player, id), wait = known ? waiting(player, id) : 0, name = t(`hero.kingdomsatwar.ability.${id}`);
    const state = !known ? join("§c", t("gui.kingdomsatwar.character.ability.from", NODES[id].l)) : wait > 0 ? join("§c", t("gui.kingdomsatwar.character.ability.rest", Math.ceil(wait / 20))) : join("§a", t("gui.kingdomsatwar.character.ability.ready"));
    return {
      text: join(known ? tone(ABILITIES[id].color) : "§7", "§l", name, "§r"), icon: `${ICONS}ability/${id}${known && !wait ? "" : "_rest"}`, focus: id === picked, closed: !known,
      info: lines("", t(`hero.kingdomsatwar.ability.${id}.desc`), "", join("§7", t("gui.kingdomsatwar.character.ability.cooldown", decimal(restTicks(id, Math.max(1, rank(player, id))) / 20))), state),
      run: () => (!known ? showTree(player, { name: id, back: openAbilities }) : id === picked ? openAbility(player, id) : (choose(player, id), openAbilities(player))),
    };
  });
  return list(player, { title: t("gui.kingdomsatwar.character.tab.abilities"), wheel: true, middle: picked ? join(tone(ABILITIES[picked].color), t(`hero.kingdomsatwar.ability.${picked}`)) : join("§7", t("kaw.hero.abilities.none")),
    body: lines(join("§7", t(spokes.some(({ closed }) => !closed) ? "kaw.hero.abilities.wheel" : "kaw.hero.abilities.first")), "", join("§e", triggerText(player))), entries: [...spokes, { text: t("kaw.hero.back"), run: openHero }] });
}
export function openAbilities(player) {
  const picked = chosen(player);
  if (drawn(player) && !onTouch(player)) return abilityWheel(player, picked);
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
  return list(player, { title: t(`hero.kingdomsatwar.ability.${id}`), entries, picture: `${ICONS}ability/${id}`,
    body: lines(join("§f", t(`hero.kingdomsatwar.ability.${id}.desc`)), "", join("§7", t("gui.kingdomsatwar.character.ability.cooldown", decimal(restTicks(id, rank(player, id)) / 20))),
      join("§7", t("gui.kingdomsatwar.character.ability.rank", rank(player, id), NODES[id].m))) });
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
/** Was gerade für ihn gilt, eine Zeile je Wert. */
function statLines(player) {
  const { now, max, armor, toughness } = vitals(player), sum = allStats(player);
  const row = (key, value) => join("§7", t(`kaw.hero.stat.${key}`), ": §f", value);
  const main = [
    row("health", join(decimal(now / 2), " / ", decimal(max / 2))), row("armor", decimal(armor)), ...(toughness ? [row("toughness", decimal(toughness, 2))] : []),
    row("mana", String(Math.round(maxMana(player)))), join("§7", t("gui.kingdomsatwar.character.stat.damage"), ": §f", decimal(strikeDamage(player))), "",
  ];
  const rest = Object.entries(SHOWN).filter(([key]) => Math.abs(sum[key] ?? 0) > 1e-4)
    .map(([key, kind]) => row(key, join(sum[key] > 0 ? "+" : "", decimal(kind === "p" ? sum[key] * 100 : sum[key], kind === "p" ? 1 : 2), kind === "p" ? " %" : "")));
  return [...main, ...rest];
}
export const openStats = player => list(player, { title: t("gui.kingdomsatwar.character.stats"), body: lines(join("§8", t("gui.kingdomsatwar.character.stats.hint")), "", ...statLines(player)),
  entries: [{ text: join("§8", t("kaw.hero.back")), icon: `${ICONS}lock`, run: openHero }] });

// Neben den Kacheln des Hauptmenüs: worauf er als Nächstes hinlernt
hubBody(player => {
  const goal = ask("waiting", { player }, false) ? undefined : goalLine(hero(player));
  return goal ? [join(...goal)] : [];
}, { order: 20, tiles: true });
menuEntry({
  order: 10, icon: `${ICONS}badge`, run: openHero, show: player => !ask("waiting", { player }, false),
  text: player => join("§l", t("kaw.hero.menu"), "§r §8", t("hud.kingdomsatwar.hero.level", levelFor(hero(player).xp))),
  tile: player => lines(t("kaw.hero.menu"), join("§e", t("hud.kingdomsatwar.hero.level", levelFor(hero(player).xp)))),
});
