// Was an der Waffe hängt, die ein Spieler seinem Soldaten gegeben hat: Schmiedegüte, Rune, Fluch und alle Verzauberungen. In Java kämpft der Soldat mit genau diesem
// Stück, und dort rechnet Minecraft das alles für jedes Wesen (EnchantmentHelper, EnchantPower, ForgeQuality, RuneEffects); hier rechnen wir es ihm an. Zwei Dinge gelten
// auch in Java nur für Spieler: dass Verzauberungen auf starken Waffen stärker wirken, und der Blutzoll.
import { heal, push } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { apply } from "../../core/effects.js";
import { particle } from "../../core/fx.js";
import { rand } from "../../core/vec.js";
import { boss, breachOf, dragon, spark, undead } from "../../craft/gear.js";
import { curseOf, forgeOf, magicOf, runeOf, vanillaAll } from "../../craft/pieces.js";
import { GRADES } from "../../data/recipes_forge.js";
import { blade } from "../fight.js";
import { fighterOf } from "../fighter.js";
import { gearStack } from "./gear.js";

const NONE = { grade: 0, magic: {}, book: {} };
/** Nachgesehen wird einmal, solange er dasselbe Stück führt. */
const known = new WeakMap();
function traits(weapon) {
  if (!weapon) return NONE;
  let found = known.get(weapon);
  if (!found) {
    const stack = gearStack(weapon);
    known.set(weapon, (found = stack ? { grade: GRADES[forgeOf(stack)]?.damage ?? 0, rune: runeOf(stack), curse: !!curseOf(stack), magic: magicOf(stack), book: vanillaAll(stack) } : NONE));
  }
  return found;
}
const family = (entity, ...names) => names.some(name => entity.getComponent("minecraft:type_family")?.hasTypeFamily(name));

/** Was das Stück fest dazugibt, wie jeder Wert daran: Güte, Thurisaz und die Kraft eines Fluchs. */
export function forged({ me }) {
  const { grade, rune, curse } = traits(me.w);
  return grade + (rune === "thurisaz" ? 1.5 : 0) + (curse ? 3 : 0);
}
/** Was Bogen und Armbrust können. Der Pfeil fliegt mit 1,7 Blöcken je Tick, so oft zählt sein Grundschaden; der Rang macht in Java nur Hiebe härter. */
export function shotOf(me) {
  const { power, flame, punch, piercing, quick_charge: quick } = traits(me.w).book;
  return { bow: 4 + (power ? 1.7 * (0.65 * power + 0.5) : 0), bolt: 8, quick: 5 * Math.min(quick ?? 0, 4), more: { fire: flame ? 5 : 0, punch: punch ?? 0, pierce: piercing ?? 0 } };
}

/** Der Schaden eines Hiebs gegen dieses Ziel. */
blade.sharpen = ({ me }, target, amount) => {
  if (!me?.w) return amount;
  const { rune, magic, book } = traits(me.w);
  let more = book.sharpness ? 0.75 * book.sharpness + 0.5 : 0;
  if (book.smite && undead(target)) more += 3 * book.smite;
  if (book.bane_of_arthropods && family(target, "arthropod")) more += 3 * book.bane_of_arthropods;
  if (book.impaling && family(target, "aquatic", "fish", "squid", "guardian")) more += 3 * book.impaling;
  if (magic.dragonslayer && dragon(target)) more += 3 * magic.dragonslayer;
  if (magic.guardian_bane && boss(target)) more += 2.5 * magic.guardian_bane;
  if (rune === "kenaz" && undead(target)) more += 2;
  if (magic.thunderstrike && Math.random() < 0.08 + 0.07 * magic.thunderstrike) {
    more += 1 + 1.5 * magic.thunderstrike;
    spark(target);
  }
  return amount + more;
};
// Rüstungsbrecher und Durchbruch wirken erst an der Rüstung des Getroffenen
onDamage("Rüstungsbrecher im Heer", 18, hit => {
  const f = hit.projectile ? undefined : fighterOf(hit.attacker);
  if (!f?.me?.w) return;
  const { magic, book } = traits(f.me.w), breach = breachOf(magic, book, hit.target);
  if (breach) hit.breach = breach;
});
/** Was der Treffer außer dem Schaden tut. */
blade.bite = ({ me, entity }, target) => {
  if (!me?.w || !target.isValid) return;
  const { rune, magic, book } = traits(me.w), burn = Math.max(4 * (book.fire_aspect ?? 0), rune === "kenaz" ? 3 : 0), { frostbite, venom, lifesteal } = magic;
  if (burn) target.setOnFire(burn, true);
  if (book.knockback) push(target, entity.location, 0.5 * book.knockback, 0.2);
  if (rune === "isa") apply(target, "slowness", 40, 1);
  if (frostbite) apply(target, "slowness", Math.round(rand(20 + 20 * frostbite, 30 + 30 * frostbite)), frostbite - 1);
  if (venom) apply(target, "poison", Math.round(rand(20 + 20 * venom, 30 + 30 * venom)), 0);
  if (lifesteal) {
    heal(entity, 0.5 * lifesteal);
    particle(entity.dimension, "damage_indicator", { ...entity.location, y: entity.location.y + 1.2 }, { count: 1, spread: 0.2 });
  }
};
