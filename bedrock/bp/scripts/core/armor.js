// Wie viel von einem Treffer durch eine Rüstung kommt. Bedrock rechnet seit 1.26 wie Java, samt Härte (gemessen auf 1.26.71): Harte Treffer gehen weiter
// hindurch als sanfte. Der Schaden in `onDamage` ist schon mit der getragenen Rüstung gerechnet – was dazukommt, muss auch hindurch (`reinforced`).
//
// Nur Spieler verraten den Scripts, was sie tragen; bei allen anderen Wesen gilt hier: keine Rüstung.

/** Getragene Rüstung und Härte: [Rüstung, Härte] */
export function wornBy(entity) {
  const gear = entity.getComponent("minecraft:equippable");
  return [gear?.totalArmor ?? 0, gear?.totalToughness ?? 0];
}

/** Welcher Anteil von `damage` durch die Rüstung kommt. */
export const through = (damage, armor, toughness) => 1 - Math.min(20, Math.max(armor / 5, armor - 4 * damage / (toughness + 8))) / 25;

/** Wie viel es vor der Rüstung war, wenn `after` durchgekommen ist. */
export function unarmored(after, armor, toughness) {
  if (armor <= 0 || after <= 0) return after;
  const free = 1 - armor / 25, k = 4 / (toughness + 8) / 25;
  const damage = (Math.sqrt(free * free + 4 * k * after) - free) / (2 * k);
  const points = armor - 25 * k * damage;
  return points > 20 ? after / 0.2 : points < armor / 5 ? after / (1 - armor / 125) : damage;
}

/** Der Treffer mit einem Zuschlag (oder Abzug) `more`, der wie er selbst durch die Rüstung des Ziels muss. */
export function reinforced(target, amount, more) {
  if (!more) return amount;
  const [armor, hard] = wornBy(target), full = Math.max(0, unarmored(amount, armor, hard) + more);
  return full * through(full, armor, hard);
}

/** Derselbe Treffer, wenn von der getragenen Rüstung nur noch `left(Rüstung)` zählt. */
export function pared(target, amount, left) {
  const [armor, hard] = wornBy(target);
  if (armor <= 0) return amount;
  const full = unarmored(amount, armor, hard);
  return full * through(full, Math.max(0, left(armor)), hard);
}
