// Wie viel von einem Treffer durch eine Rüstung kommt. Bedrock rechnet seit 1.26 wie Java, samt Härte (gemessen auf 1.26.71): Harte Treffer gehen weiter
// hindurch als sanfte. Darum zählt, in welcher Reihenfolge gerechnet wird: erst alles, was den Hieb härter oder milder macht, dann die Rüstung. Bei Spielern nimmt
// core/attributes.js sie dafür als Erstes ab und legt sie zuletzt wieder an.
//
// Nur Spieler verraten den Scripts, was sie tragen; bei allen anderen Wesen gilt hier: keine Rüstung.

/** Dagegen hilft Rüstung (wie in Java; Sturz, Zauber, Ertrinken, Hunger, Brennen am Leib nicht). */
export const ARMORED = new Set(["entityAttack", "projectile", "entityExplosion", "blockExplosion", "contact", "lava", "fire", "magma", "campfire", "soulCampfire", "thorns", "lightning", "anvil",
  "fallingBlock", "stalactite", "ramAttack", "maceSmash", "fireworks"]);

/** Getragene Rüstung und Härte: [Rüstung, Härte] */
export function wornBy(entity) {
  const gear = entity.getComponent("minecraft:equippable");
  return [gear?.totalArmor ?? 0, gear?.totalToughness ?? 0];
}

/** Welcher Anteil von `damage` durch die Rüstung kommt. `breach`: um so viel weniger hält sie ab (`hit.breach`: Rüstungsbrecher, Durchbruch; craft/gear.js). */
export const through = (damage, armor, toughness, breach = 0) => 1 - Math.max(0, Math.min(20, Math.max(armor / 5, armor - 4 * damage / (toughness + 8))) / 25 - breach);
/** Rüstung und Härte unter verbeultem Blech (`hit.dents`: die Stufe, core/effects.js): je Stufe vier Punkte und einer weniger. */
export const dented = ({ dents = 0 }, armor, toughness) => (dents ? [Math.max(0, armor - 4 * dents), Math.max(0, toughness - dents)] : [armor, toughness]);

/** Wie viel es vor der Rüstung war, wenn `after` durchgekommen ist. */
export function unarmored(after, armor, toughness) {
  if (armor <= 0 || after <= 0) return after;
  const free = 1 - armor / 25, k = 4 / (toughness + 8) / 25;
  const damage = (Math.sqrt(free * free + 4 * k * after) - free) / (2 * k);
  const points = armor - 25 * k * damage;
  return points > 20 ? after / 0.2 : points < armor / 5 ? after / (1 - armor / 125) : damage;
}

/**
 * Was Schutzzauber und Widerstandskraft des Getroffenen übrig lassen (je Punkt Schutz vier von hundert, höchstens achtzig; je Stufe Widerstandskraft zwanzig). Auch das hat das Spiel
 * schon abgezogen, ehe es uns fragt (gemessen, tests/ruestung.js); in Java kommt beides erst nach der Rüstung.
 */
export function warded(target, cause) {
  const gear = target.getComponent("minecraft:equippable"), firm = target.getEffect("resistance"), special = cause === "projectile" ? "projectile_protection" : /xplosion|fireworks/.test(cause) ? "blast_protection" : /ire|lava|magma/.test(cause) ? "fire_protection" : undefined;
  let points = 0;
  for (const slot of ["Head", "Chest", "Legs", "Feet"]) {
    const magic = gear?.getEquipment(slot)?.getComponent("minecraft:enchantable"), level = id => magic?.getEnchantment(id)?.level ?? 0;
    if (magic) points += level("protection") + (special ? 2 * level(special) : 0);
  }
  return (1 - 0.04 * Math.min(20, points)) * (firm ? Math.max(0, 1 - 0.2 * (firm.amplifier + 1)) : 1);
}
/** Was das Spiel an diesem Treffer schon abgezogen hat, ohne dass wir es zurücknahmen: bei Spielern nichts (`hit.plate`, core/attributes.js), bei anderen Wesen ihre Widerstandskraft. */
const taken = hit => (hit.plate ? 1 : warded(hit.target, hit.cause));
/** Legt dem Treffer `more` zu (oder nimmt es ihm), als hätte er es schon mitgebracht: Auch das muss noch durch alles hindurch, was das Ziel schützt. */
export function reinforce(hit, more) {
  if (more) hit.amount = Math.max(0, hit.amount + more * taken(hit));
}
/** Bemisst den Treffer selbst: `raw` ist, womit er ankommt, ehe ihn irgendetwas mindert. */
export const gauge = (hit, raw) => void (hit.amount = raw * taken(hit));

/** Der Treffer durch eine Rüstung, die wir selbst rechnen (Wesen, Kämpfer). */
export function clad({ target, amount, cause, breach }, armor, hard) {
  const kept = warded(target, cause), full = kept > 0 ? amount / kept : 0;
  return full * through(full, armor, hard, breach) * kept;
}
