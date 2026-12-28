// Schneidertisch: gibt Kapuze, Wappenrock und Umhang ihre Farbe. Ein Banner ist nur die Vorlage und bleibt; ohne Banner kostet es einen Farbstoff.
// Das Muster eines Banners kann Bedrock auf Kleidung nicht zeigen (Java: das ganze Wappen). Wie die Kleider am Körper aussehen: items/outfit.js.
import { ItemStack, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { sound } from "../core/fx.js";
import { iconOf } from "../core/icons.js";
import { keepLore, loreLines, relore } from "../core/lore.js";
import { list } from "../core/menu.js";
import { actionbar, join, lines, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { dist } from "../core/vec.js";
import { shade } from "../items/outfit.js";
import { pack } from "../items/stack.js";
import { greatRealms, realmsAround, shortName } from "../war/realm/realms.js";
import { consume, countOf, creative, nameOf, plan } from "./bag.js";
import { BANNERS, colorName, dyeItem, DYES, rgb } from "./dyes.js";
import { commas } from "./names.js";
import { pieces } from "./runes.js";
import { station } from "./station.js";

const HOOD = "kingdomsatwar:hood";
export const GARMENTS = [HOOD, "kingdomsatwar:tabard", "kingdomsatwar:cloak"];
loreLines("Kleidung", 50, stack => {
  if (!GARMENTS.includes(stack.typeId)) return [];
  const color = stack.getDynamicProperty("kaw:color"), arms = !!stack.getDynamicProperty("kaw:arms");
  if (!color) return [join("§7", t("item.kingdomsatwar.garment.plain"))];
  // nach dem Banner eines Reichs gefärbt, halten einen dessen Krieger für einen der Ihren (war/realm/disguise.js) – die Kapuze zählt nicht
  return [join("§7", t(arms ? "kaw.tailor.arms" : "kaw.tailor.color", colorName(color))), ...(arms && stack.typeId !== HOOD ? [join("§7", t("item.kingdomsatwar.garment.disguise"))] : [])];
});
keepLore(...GARMENTS);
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

// ------------------------------------------------------------------------------------------- Werkbank und Kessel
// Auch in der Werkbank färbt man Kleidung mit einem Farbstoff (Java: hood_dyed, tabard_dyed, cloak_dyed). Ein Rezept kann in Bedrock aber weder eine Farbe vergeben
// noch behalten, was an dem Stück hing: Heraus kommt ein Zwischenstück („Roter Umhang“, tools/kaw/tourney.py), und sobald es im Gepäck liegt, wird daraus das
// gefärbte Kleidungsstück – mit allem, was das hineingelegte an sich hatte.
const HALF = new RegExp(`^(${GARMENTS.join("|")})_(${Object.keys(DYES).join("|")})$`), KEPT = 9;
/** Spieler-Kennung -> { out: Kleider, die sein Gepäck verließen und nicht zurückkamen (das jüngste zuletzt), made: Arten, die er eben färbte,
 *  used: was in seinen Zwischenstücken steckt } */
const benches = new Map();
const bench = player => benches.get(player.id) ?? benches.set(player.id, { out: [], made: [], used: [] }).get(player.id);
world.afterEvents.playerLeave.subscribe(({ playerId }) => benches.delete(playerId));
/** Nimmt das jüngste heraus, das passt. */
function take(from, fits) {
  const i = from.findLastIndex(fits);
  return i < 0 ? undefined : from.splice(i, 1)[0];
}
const keep = (to, piece) => void (to.push(piece) > KEPT && to.shift());
const spot = player => ({ ...player.location, look: player.getRotation().y });
/** In einem Fach liegt etwas anderes. Was zurückkommt, steckt nicht mehr in der Werkbank; ist es dasselbe Stück, nur verändert, ging auch keines fort. */
export function moved(player, was, now) {
  const { out } = bench(player), back = GARMENTS.includes(now?.typeId) && take(out, ({ stack }) => JSON.stringify(pack(stack)) === JSON.stringify(pack(now)));
  if (GARMENTS.includes(was?.typeId) && (back || was.typeId !== now?.typeId)) keep(out, { stack: was, ...spot(player) });
}
/** Rechnet ab, wenn alles gemeldet ist, was zu einem Handgriff gehört (in welcher Reihenfolge das Spiel es meldet, ist offen). */
export function settle(player) {
  const { out, made, used } = bench(player), { container } = player.getComponent("minecraft:inventory"), here = spot(player);
  for (const id of made.splice(0)) {
    const piece = take(out, ({ stack }) => stack.typeId === id);
    if (piece) keep(used, piece);
  }
  for (let slot = 0; slot < container.size; slot++) {
    const [, id, color] = HALF.exec(container.getItem(slot)?.typeId ?? "") ?? [];
    if (!id) continue;
    // Bliebe das Werken ungemeldet, gälte das letzte Stück, das er am selben Fleck herausnahm: Sobald er sich rührt, ist jedes Fenster zu
    const piece = take(used, ({ stack }) => stack.typeId === id) ?? take(out, own => own.stack.typeId === id && dist(own, here) < 0.05 && Math.abs(own.look - here.look) < 1);
    container.setItem(slot, dye(piece?.stack ?? new ItemStack(id), color));
  }
}
const settleSoon = player => soon(() => player.isValid && settle(player), "Kleidung aus der Werkbank");
/** Er hat gefärbt: Das Stück, das er zuletzt hineinlegte, steckt jetzt im Zwischenstück. */
export function dyed(player, made) {
  const [, id] = HALF.exec(made?.typeId ?? "") ?? [];
  if (id) bench(player).made.push(id), settleSoon(player);
}
world.afterEvents.playerCraftRecipe.subscribe(guard("Kleidung aus der Werkbank", ({ player, itemStack }) => player.isValid && dyed(player, itemStack)));
world.afterEvents.playerInventoryItemChange.subscribe(guard("Kleidung aus der Werkbank", ({ player, itemStack: now, beforeItemStack: was }) => {
  const half = HALF.test(now?.typeId ?? "");
  if (!half && !GARMENTS.includes(was?.typeId) && !GARMENTS.includes(now?.typeId) || !player.isValid) return;
  moved(player, was, now);
  if (half) settleSoon(player);
}));

/** Im Kessel färbt (und wäscht) das Spiel selbst. Danach steht die Farbe, die man sieht, auch in der Zeile; das Wappen eines Banners ist mit der alten fort. */
export function soaked(stack) {
  const color = Object.keys(DYES)[shade(stack) - 2];
  if (color === stack.getDynamicProperty("kaw:color")) return undefined;
  stack.setDynamicProperty("kaw:color", color);
  stack.setDynamicProperty("kaw:arms", undefined);
  return relore(stack);
}
world.afterEvents.playerInteractWithBlock.subscribe(guard("Kleidung im Kessel", ({ player, block, itemStack, beforeItemStack }) => {
  if (block.typeId !== "minecraft:cauldron" || !GARMENTS.includes(beforeItemStack?.typeId ?? itemStack?.typeId)) return;
  soon(() => {
    const hand = player.isValid && player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), stack = hand && hand.hasItem() && hand.getItem();
    const changed = stack && GARMENTS.includes(stack.typeId) && soaked(stack);
    if (changed) hand.setItem(changed);
  }, "Kleidung im Kessel");
}));
