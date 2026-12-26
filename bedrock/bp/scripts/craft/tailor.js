// Schneidertisch: gibt Kapuze, Wappenrock und Umhang ihre Farbe. Ein Banner ist nur die Vorlage und bleibt; ohne Banner kostet es einen Farbstoff.
// Das Muster eines Banners kann Bedrock auf Kleidung nicht zeigen (Java: das ganze Wappen). Wie die Kleider am Körper aussehen: items/outfit.js.
import { emit } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { iconOf } from "../core/icons.js";
import { loreLines, relore } from "../core/lore.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { greatRealms, realmsAround, shortName } from "../war/realm/realms.js";
import { consume, countOf, creative, nameOf, plan } from "./bag.js";
import { BANNERS, colorName, dyeItem, DYES, rgb } from "./dyes.js";
import { commas } from "./names.js";
import { pieces } from "./runes.js";
import { station } from "./station.js";

const HOOD = "kingdomsatwar:hood";
export const GARMENTS = [HOOD, "kingdomsatwar:tabard", "kingdomsatwar:cloak"];
loreLines("Kleidung", 50, stack => {
  const color = GARMENTS.includes(stack.typeId) ? stack.getDynamicProperty("kaw:color") : undefined, arms = !!stack.getDynamicProperty("kaw:arms");
  if (!color) return [];
  // nach dem Banner eines Reichs gefärbt, halten einen dessen Krieger für einen der Ihren (war/realm/disguise.js) – die Kapuze zählt nicht
  return [join("§7", t(arms ? "kaw.tailor.arms" : "kaw.tailor.color", colorName(color))), ...(arms && stack.typeId !== HOOD ? [join("§7", t("item.kingdomsatwar.garment.disguise"))] : [])];
});
/** Wessen Farbe das ist: die Reiche ringsum und die vier großen – so weiß man, womit man sich verkleidet. */
function realmsOf(block) {
  const found = block.dimension.id === "minecraft:overworld" ? [...realmsAround(block.x, block.z), ...greatRealms()] : [], names = new Map();
  for (const realm of new Map(found.map(realm => [realm.id, realm])).values()) {
    if (!names.has(realm.dye)) names.set(realm.dye, []);
    if (names.get(realm.dye).length < 3) names.get(realm.dye).push(shortName(realm));
  }
  return names;
}

/** Färbt ein Kleidungsstück; `banner`: nach der Vorlage eines Banners (wer die Farben eines Reichs trägt, soll es daran erkennen können). */
export function dye(stack, color, banner = false) {
  const cloth = stack.getComponent("minecraft:dyeable");
  if (cloth) cloth.color = rgb(color);
  stack.setDynamicProperty("kaw:color", color);
  if (banner || stack.getDynamicProperty("kaw:arms")) stack.setDynamicProperty("kaw:arms", banner || undefined);
  return relore(stack);
}

/** Die Farben der Banner, die er dabeihat. */
export const bannerColors = player => (countOf(player, stack => stack.typeId === "minecraft:banner")
  ? BANNERS.filter((_, data) => player.runCommand(`testfor @s[hasitem={item=minecraft:banner,data=${data}}]`).successCount > 0) : []);

function open(player, block) {
  const found = pieces(player, stack => GARMENTS.includes(stack.typeId));
  return list(player, {
    title: t("container.kingdomsatwar.tailor_table"), body: t(found.length ? "kaw.tailor.which" : "kaw.tailor.none"),
    entries: found.map(slot => ({ text: nameOf(slot.typeId), icon: iconOf(slot.typeId), run: () => choose(player, block, slot) })),
  });
}

function choose(player, block, slot) {
  const banners = new Set(bannerColors(player)), dyes = Object.keys(DYES).filter(color => creative(player) || countOf(player, stack => stack.typeId === dyeItem(color)));
  const colors = Object.keys(DYES).filter(color => banners.has(color) || dyes.includes(color)), realms = slot.typeId === HOOD ? new Map() : realmsOf(block);
  return list(player, {
    title: nameOf(slot.typeId), body: lines(t(colors.length ? "kaw.tailor.choose" : "kaw.tailor.no_color"), "", join("§7", t("kaw.tailor.how"))),
    entries: [
      ...colors.map(color => ({
        text: colorName(color), icon: iconOf(dyeItem(color)), info: join(t(banners.has(color) ? "kaw.tailor.banner" : "kaw.tailor.dye"), ...(realms.has(color) ? [" · ", t("kaw.tailor.realm", commas(realms.get(color)))] : [])),
        run: () => {
          if (!slot.hasItem() || !GARMENTS.includes(slot.typeId)) return;
          const banner = banners.has(color);
          if (!banner && !creative(player)) {
            const takes = plan(player, [{ items: [dyeItem(color)], count: 1 }]);
            if (!takes) return;
            consume(player, takes);
          }
          const stack = dye(slot.getItem(), color, banner);
          slot.setItem(stack);
          sound(block.dimension, "block.loom.use", block.center());
          actionbar(player, "§a", t("kaw.tailor.done", nameOf(stack.typeId), colorName(color)));
          emit("tailored", { player, id: stack.typeId, color, banner });
        },
      })),
      { text: t("kaw.menu.back"), run: () => open(player, block) },
    ],
  });
}
station("tailor_table", { use: ({ player, block }) => soon(() => open(player, block), "Schneider") });
