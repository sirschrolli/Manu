// Kampferfahrung (Veterancy): Wer kämpft, lernt – je Schaden, je Sieg, und Kameraden daneben lernen ein Viertel mit. Hier stehen nur die Regeln;
// wer wann etwas bekommt, sagt fight.js.
export const MAX_LEVEL = 20;
/** Mindeststufe je Rang: Rekrut, Veteran, Elite, Meister, Legende. */
const RANK_LEVEL = [1, 3, 6, 10, 15];
export const PER_DAMAGE = 0.5, PER_HEALTH = 0.5, MAX_KILL = 400, BOSS = 1.5;
export const SHARE = 0.25, SHARE_RANGE = 12, LEGEND = 1.25, LEGEND_RANGE = 12;
export const HEALTH_PER_LEVEL = 0.03, DAMAGE_PER_LEVEL = 0.15, ARMOR_PER_LEVEL = 0.1;
export const HEALTH_PER_RANK = 0.25, ARMOR_PER_RANK = 2, DAMAGE_PER_RANK = 1, STAND_PER_RANK = 0.05;
/** Zweiter Atem einer Legende: unter einem Viertel zurück auf die Hälfte, dann zwei Minuten Ruhe. */
export const SECOND_WIND = 2400;

/** So viel Kampferfahrung braucht eine Stufe insgesamt. */
export const total = level => (level <= 1 ? 0 : Math.round(18 * (Math.min(level, MAX_LEVEL) - 1) ** 1.95 / 5) * 5);
export function levelFor(xp) {
  let level = 1;
  while (level < MAX_LEVEL && xp >= total(level + 1)) level++;
  return level;
}
export const minLevel = rank => RANK_LEVEL[Math.max(0, Math.min(RANK_LEVEL.length - 1, rank))];
/** Wie weit er auf dem Weg zur nächsten Stufe ist (0 bis 1). */
export function progress(xp) {
  const level = levelFor(xp);
  return level >= MAX_LEVEL ? 1 : (xp - total(level)) / (total(level + 1) - total(level));
}
/** Kampferfahrung für einen Sieg über jemanden mit so viel Leben. */
export const killXp = (health, boss = false) => Math.min(MAX_KILL, Math.max(2, health * PER_HEALTH) * (boss ? BOSS : 1));

/** Was Rang und Stufe aus den Grundwerten machen. */
export function strength({ health, armor, attack, stand }, rank, level) {
  return {
    health: health * (1 + HEALTH_PER_RANK * rank + HEALTH_PER_LEVEL * (level - 1)),
    armor: armor + ARMOR_PER_RANK * rank + ARMOR_PER_LEVEL * (level - 1),
    attack: attack + DAMAGE_PER_RANK * rank + DAMAGE_PER_LEVEL * (level - 1),
    stand: Math.min(1, stand + STAND_PER_RANK * rank),
  };
}
