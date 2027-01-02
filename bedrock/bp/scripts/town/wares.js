// Besondere Waren für das Handelsfenster (core/trade.js): Was die Tabelle data/town_trades.js in Kurzschrift nennt – Verzauberung, Farbe, Trank, Muster,
// Rezept –, wird hier ein Gegenstand und bekommt einen Namen, der sagt, was daran besonders ist („Verzaubertes Buch (Schärfe III)“).
import { EnchantmentType, ItemStack } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { nameOf } from "../core/icons.js";
import { join, t } from "../core/text.js";
import { report } from "../core/time.js";
import { windowStack } from "../craft/glass.js";
import { MAGIC, TOME, enchant, magicName } from "../craft/enchant.js";
import { recipeCard } from "../craft/kitchen.js";

const TEXTS = { unbreaking: "durability", lure: "fishingSpeed", power: "arrowDamage", quick_charge: "crossbowQuickCharge", piercing: "crossbowPiercing", flame: "arrowFire", punch: "arrowKnockback",
  infinity: "arrowInfinite", multishot: "crossbowMultishot", bane_of_arthropods: "damage.arthropods", loyalty: "tridentLoyalty", smite: "damage.undead", vanishing: "curse.vanishing", thorns: "thorns",
  feather_falling: "protect.fall", depth_strider: "waterWalker", blast_protection: "protect.explosion", sharpness: "damage.all", projectile_protection: "protect.projectile", breach: "heavy_weapon.breach",
  luck_of_the_sea: "lootBonusFishing", riptide: "tridentRiptide", knockback: "knockback", efficiency: "digging", aqua_affinity: "waterWorker", channeling: "tridentChanneling", binding: "curse.binding",
  fire_protection: "protect.fire", protection: "protect.all", fortune: "lootBonusDigger", silk_touch: "untouching", fire_aspect: "fire", looting: "lootBonus", impaling: "tridentImpaling", respiration: "oxygen",
  mending: "mending", density: "heavy_weapon.density", frost_walker: "frostwalker", lunge: "lunge" };
const POTIONS = { leaping: "jump", harming: "harm", slow_falling: "slowFalling", night_vision: "nightVision", weakness: "weakness", poison: "poison", swiftness: "moveSpeed", healing: "heal", slowness: "moveSlowdown",
  strength: "damageBoost", fire_resistance: "fireResistance", water_breathing: "waterBreathing", regeneration: "regeneration", invisibility: "invisibility" };
const CHRONICLE = "book.kingdomsatwar.umbrer_chronicle", PAGES = 5;
/** Die Chronik der Umbrer: fünf Seiten, geschrieben vom Seher Ilvaren. (Auf den Einband passen nur sechzehn Zeichen, ohne Übersetzung.) */
function chronicle() {
  const stack = new ItemStack("minecraft:writable_book"), pages = stack.getComponent("minecraft:book");
  // (eine Seite fasst 256 Zeichen – gezählt wird, was das Script schickt, nicht der übersetzte Text)
  const first = [1, 3, 5].flatMap((n, i) => [i ? "\n\n" : "", t(`${CHRONICLE}.page1.${n}`)]).slice(1);
  pages.setContents([join(...first), ...Array.from({ length: PAGES - 1 }, (_, i) => t(`${CHRONICLE}.page${i + 2}`))]);
  pages.signBook("Umbrer", "Ilvaren");
  return stack;
}

const plainMagic = id => id.replace(/^vanishing_curse$/, "vanishing").replace(/^binding_curse$/, "binding");

/** Nur, was die gemeinsame Stelle nicht selbst kann: Fenster, Rezeptkarten, die Chronik, Verzauberungen der Mod. */
answer("trade_goods", ({ id, amount, more }) => {
  try {
    if (more.window) return windowStack(...more.window, amount);
    if (more.dish) return recipeCard(more.dish, amount);
    if (more.n === `${CHRONICLE}.title`) return chronicle();
    if (!more.e || more.l) return undefined;
    // Ein Buch mit einer Verzauberung der Mod ist unser eigenes: Nur das lässt sich am Amboss auftragen
    const stack = new ItemStack(id === "minecraft:enchanted_book" && Object.keys(more.e).some(name => MAGIC[name]) ? TOME : id);
    stack.amount = Math.min(amount, stack.maxAmount);
    for (const [name, level] of Object.entries(more.e)) {
      const plain = plainMagic(name);
      if (MAGIC[name]) enchant(stack, name, level);
      else if (TEXTS[plain]) {
        const able = stack.getComponent("minecraft:enchantable"), wish = { type: new EnchantmentType(plain), level };
        if (able?.canAddEnchantment(wish) || id === "minecraft:enchanted_book") able?.addEnchantment(wish);
        if (able?.getEnchantments().length) stack.setDynamicProperty("kaw:seen", true);          // was gekauft ist, hat schon alles: Niemand legt noch etwas dazu (craft/enchant.js)
      }
    }
    return stack;
  } catch (error) {
    report(`Ware ${id}`, error);
    return undefined;
  }
});

/** Name einer Ware mit allem, was sie besonders macht; undefined: Der gewöhnliche Name genügt. */
answer("trade_label", ({ id, more }) => {
  if (more.dish) return join(nameOf(id), ": ", t(`item.kingdomsatwar:${more.dish}`));
  if (more.window) return t(`block.kingdomsatwar.stained_window.${more.window[0]}`);
  if (more.p) {
    const long = more.p.startsWith("long_"), sort = POTIONS[more.p.replace(/^long_/, "")];
    return sort && join(id === "minecraft:arrow" ? t(`tipped_arrow.effect.${sort}`) : t(`potion.${sort}${id.includes("splash") ? ".splash" : ""}.name`), long ? " +" : "");
  }
  const magic = magicOf(more);
  return magic ? join(nameOf(id), " (", magic, ")") : undefined;
});
/** „Haltbarkeit II, Schärfe II“ – oder nichts. */
function magicOf(more) {
  const magic = Object.entries(more.e ?? {}).map(([name, level]) => {
    const plain = plainMagic(name);
    return MAGIC[name] ? magicName(name, level) : TEXTS[plain] ? join(t(`enchantment.${TEXTS[plain]}`), " ", t(`enchantment.level.${level}`)) : undefined;
  }).filter(Boolean);
  return magic.length ? join(...magic.flatMap((m, i) => [i ? ", " : "", m])) : undefined;
}
answer("trade_magic", ({ more }) => magicOf(more));
