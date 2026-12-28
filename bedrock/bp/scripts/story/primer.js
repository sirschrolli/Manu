// „Was hier anders ist“: ein paar kurze Seiten für alle, die Minecraft kennen, aber diese Welt nicht. Sie stehen im Hauptmenü bei den Büchern und, solange das
// erste Kapitel läuft, auch in der Chronik. Jede Seite sagt nur, was man wissen muss, ehe man es am eigenen Leib erfährt; alles andere erklärt das Spiel dort,
// wo es vorkommt.
import { menuEntry, openHub } from "../core/hub.js";
import { list } from "../core/menu.js";
import { lines, t } from "../core/text.js";

const KAW = name => `textures/kaw/item/${name}`, OWN = name => `textures/items/${name}`;
/** Seite -> [Bild, Absätze (Schlüssel)]; wo ein anderes Fenster dasselbe schon sagt, gilt dessen Text. */
const PAGES = {
  fight: [OWN("iron_sword"), ["kaw.help.fight.1", "kaw.help.fight.2", "kaw.help.fight.3", "kaw.help.fight.4"]],
  hero: ["textures/kaw/gui/hero/badge", ["gui.kingdomsatwar.character.sources.title", "gui.kingdomsatwar.character.sources", "kaw.help.hero.1", "kaw.help.hero.2"]],
  village: [KAW("gold_coin"), ["kaw.help.village.1", "kaw.help.village.2", "kaw.help.village.3"]],
  realms: [KAW("steel_sword"), ["kaw.help.realms.1", "kaw.war.discover.envoy", "kaw.help.realms.2"]],
  animals: [OWN("bone"), ["kaw.help.animals.1", "kaw.help.animals.2"]],
  town: [KAW("blueprint"), ["kaw.step.town.how", "kaw.help.town.1", "kaw.help.town.2"]],
  craft: [KAW("recipe_card"), ["kaw.help.craft.1", "kaw.help.craft.4", "kaw.help.craft.3", "kaw.help.craft.2"]],
  sky: [OWN("clock_item"), ["kaw.help.sky.1", "kaw.help.sky.2"]],
};

const openPage = (player, id, from) => list(player, {
  title: t(`kaw.help.${id}`), picture: PAGES[id][0], body: lines(...PAGES[id][1].flatMap((key, i) => [...(i ? [""] : []), t(key)])), entries: [{ text: t("kaw.story.back"), run: p => openPrimer(p, from) }],
});
export function openPrimer(player, from = openHub) {
  return list(player, {
    title: t("kaw.help.title"), body: t("kaw.help.body"),
    entries: [...Object.entries(PAGES).map(([id, [icon]]) => ({ text: t(`kaw.help.${id}`), icon, run: p => openPage(p, id, from) })), { text: t("kaw.story.back"), run: from }],
  });
}
menuEntry({ order: 59.5, text: t("kaw.help.title"), icon: KAW("chronicle"), run: player => openPrimer(player) });
