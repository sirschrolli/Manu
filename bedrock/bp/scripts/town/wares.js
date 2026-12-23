// Waren der Händler: aus der Kurzschrift der Tabelle (data/town_trades.js) wird ein Gegenstand – samt Verzauberung, Farbe, Trank, Muster – und
// sein Name in der Sprache des Spielers.
import { EnchantmentType, ItemStack, world } from "@minecraft/server";
import { join, para, t } from "../core/text.js";
import { report } from "../core/time.js";
import { windowStack } from "../craft/glass.js";
import { MAGIC, enchant, magicName } from "../craft/enchant.js";
import { recipeCard } from "../craft/kitchen.js";
import { icon } from "./types.js";

const TEXTS = { unbreaking: "durability", lure: "fishingSpeed", power: "arrowDamage", quick_charge: "crossbowQuickCharge", piercing: "crossbowPiercing", flame: "arrowFire", punch: "arrowKnockback",
  infinity: "arrowInfinite", multishot: "crossbowMultishot", bane_of_arthropods: "damage.arthropods", loyalty: "tridentLoyalty", smite: "damage.undead", vanishing: "curse.vanishing", thorns: "thorns",
  feather_falling: "protect.fall", depth_strider: "waterWalker", blast_protection: "protect.explosion", sharpness: "damage.all", projectile_protection: "protect.projectile", breach: "heavy_weapon.breach",
  luck_of_the_sea: "lootBonusFishing", riptide: "tridentRiptide", knockback: "knockback", efficiency: "digging", aqua_affinity: "waterWorker", channeling: "tridentChanneling", binding: "curse.binding",
  fire_protection: "protect.fire", protection: "protect.all", fortune: "lootBonusDigger", silk_touch: "untouching", fire_aspect: "fire", looting: "lootBonus", impaling: "tridentImpaling", respiration: "oxygen",
  mending: "mending" };
const POTIONS = { leaping: "jump", harming: "harm", slow_falling: "slowFalling", night_vision: "nightVision", weakness: "weakness", poison: "poison", swiftness: "moveSpeed", healing: "heal", slowness: "moveSlowdown",
  strength: "damageBoost", fire_resistance: "fireResistance", water_breathing: "waterBreathing", regeneration: "regeneration", invisibility: "invisibility" };
const CHRONICLE = "book.kingdomsatwar.umbrer_chronicle", PAGES = 5;
/** Die Chronik der Umbrer: fünf Seiten, geschrieben vom Seher Ilvaren. (Auf den Einband passen nur sechzehn Zeichen, ohne Übersetzung.) */
function chronicle() {
  const stack = new ItemStack("minecraft:writable_book"), pages = stack.getComponent("minecraft:book");
  pages.setContents(Array.from({ length: PAGES }, (_, i) => para(`${CHRONICLE}.page${i + 1}`)));
  pages.signBook("Umbrer", "Ilvaren");
  return stack;
}

const plainMagic = id => id.replace(/^vanishing_curse$/, "vanishing").replace(/^binding_curse$/, "binding");

/** Baut den Gegenstand zu einer Kurzschrift [Kennung, Anzahl, Besonderes]; undefined, wenn es ihn nicht gibt. */
export function makeWare([id, count = 1, more = {}]) {
  try {
    if (more.window) return windowStack(...more.window, count);
    if (more.dish) return recipeCard(more.dish, count);
    if (more.n === `${CHRONICLE}.title`) return chronicle();
    let stack;
    if (more.l) {
      const table = world.getLootTableManager().getLootTable(`kingdomsatwar/trade/${more.l}`);
      stack = table && world.getLootTableManager().generateLootFromTable(table)?.[0];
    }
    stack ??= new ItemStack(id);
    stack.amount = Math.min(count, stack.maxAmount);
    if (more.c !== undefined) {
      const dye = stack.getComponent("minecraft:dyeable");
      if (dye) dye.color = { red: (more.c >> 16 & 255) / 255, green: (more.c >> 8 & 255) / 255, blue: (more.c & 255) / 255 };
    }
    for (const [name, level] of Object.entries(more.e ?? {})) {
      const plain = plainMagic(name);
      if (MAGIC[name]) enchant(stack, name, level);
      else if (TEXTS[plain]) {
        const able = stack.getComponent("minecraft:enchantable"), wish = { type: new EnchantmentType(plain), level };
        if (able?.canAddEnchantment(wish)) able.addEnchantment(wish);
        else if (id === "minecraft:enchanted_book") able?.addEnchantment(wish);
      }
    }
    if (more.n) stack.setLore([join("§r§6", t(more.n))]);
    return stack;
  } catch (error) {
    report(`Ware ${id}`, error);
    return undefined;
  }
}

const keys = new Map();
/** Name eines schlichten Gegenstands. */
export function itemNameOf(id) {
  if (!keys.has(id)) {
    try {
      keys.set(id, new ItemStack(id).localizationKey);
    } catch {
      keys.set(id, id);
    }
  }
  return t(keys.get(id));
}

/** Name einer Ware mit allem, was sie besonders macht. */
export function wareName([id, , more = {}]) {
  if (more.n) return t(more.n);
  if (more.dish) return join(itemNameOf(id), ": ", t(`item.kingdomsatwar:${more.dish}`));
  if (more.p) {
    const long = more.p.startsWith("long_"), sort = POTIONS[more.p.replace(/^long_/, "")];
    if (sort) return join(id === "minecraft:arrow" ? t(`tipped_arrow.effect.${sort}`) : t(`potion.${sort}${id.includes("splash") ? ".splash" : ""}.name`), long ? " +" : "");
  }
  if (more.window) return t(`block.kingdomsatwar.stained_window.${more.window[0]}`);
  const magic = Object.entries(more.e ?? {}).map(([name, level]) => {
    const plain = plainMagic(name);
    return MAGIC[name] ? magicName(name, level) : TEXTS[plain] ? join(t(`enchantment.${TEXTS[plain]}`), " ", t(`enchantment.level.${level}`)) : undefined;
  }).filter(Boolean);
  let name = itemNameOf(id);
  if (more.l && /^\w+_(bed|banner)$/.test(more.l)) {
    const made = makeWare([id, 1, more]);
    if (made) name = t(made.localizationKey);
  }
  return magic.length ? join(name, " §8(", ...magic.flatMap((m, i) => [i ? ", " : "", m]), ")§r") : name;
}

/** Bild einer Ware. */
export function wareIcon([id, , more = {}]) {
  if (more.window) return `textures/kaw/item/window_${more.window[0]}`;
  if (more.i) return icon(`minecraft:${more.i}`) ?? icon(id);
  return icon(id);
}
