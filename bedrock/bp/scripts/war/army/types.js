// Feste Zahlen des Heers, wie in der Java-Mod (SoldierType, Training, Mercenaries, Provisions). Nur Zahlen und reine Rechnung – kein Spielzustand.
import { t } from "../../core/text.js";

const S = "kingdomsatwar:", M = "minecraft:";
/**
 * health, armor, tough, attack (Grundschaden, dazu kommt die Waffe), speed (Attribut aus Java), stand (Standfestigkeit), faces (Gesichter), coins
 * (Sold in Bronze), bring (Wert dessen, was ein Söldner mitbringt), main/off (Ausrüstung), woman (letztes Gesicht ist eine Frau), clink (Klirren).
 */
export const TYPES = {
  swordsman: { health: 30, armor: 8, tough: 0, attack: 2, speed: 0.3, stand: 0.1, faces: 4, coins: 45, bring: 0, main: `${M}iron_sword`, woman: true, clink: 0.15 },
  archer: { health: 24, armor: 4, tough: 0, attack: 2, speed: 0.32, stand: 0, faces: 4, coins: 63, bring: 0, main: `${M}bow`, woman: true, ranged: true },
  knight: { health: 44, armor: 14, tough: 4, attack: 3, speed: 0.28, stand: 0.5, faces: 2, coins: 126, bring: 54, main: `${S}steel_sword`, off: `${S}shield_army`, shielded: true, helmet: true, clink: 0.25 },
  captain: { health: 50, armor: 12, tough: 2, attack: 4, speed: 0.3, stand: 0.3, faces: 3, coins: 207, bring: 81, main: `${S}steel_sword`, clink: 0.25 },
  spearman: { health: 32, armor: 9, tough: 0, attack: 2.5, speed: 0.3, stand: 0.2, faces: 3, coins: 54, bring: 9, main: `${M}iron_spear`, woman: true, spear: true, clink: 0.15 },
  crossbowman: { health: 28, armor: 8, tough: 0, attack: 2, speed: 0.29, stand: 0.1, faces: 3, coins: 81, bring: 18, main: `${M}crossbow`, woman: true, ranged: true, crossbow: true, clink: 0.15 },
  shieldbearer: { health: 40, armor: 12, tough: 2, attack: 2, speed: 0.27, stand: 0.6, faces: 3, coins: 90, bring: 27, main: `${M}iron_sword`, off: `${S}shield_army`, shielded: true, clink: 0.25 },
  man_at_arms: { health: 52, armor: 18, tough: 4, attack: 4, speed: 0.25, stand: 0.8, faces: 2, coins: 162, bring: 81, main: `${M}mace`, helmet: true, clink: 0.32 },
  lancer: { health: 44, armor: 14, tough: 3, attack: 3, speed: 0.3, stand: 0.5, faces: 2, coins: 243, bring: 108, main: `${S}knight_lance`, spear: true, helmet: true, mounted: true, clink: 0.25 },
  engineer: { health: 26, armor: 5, tough: 0, attack: 1.5, speed: 0.3, stand: 0, faces: 3, coins: 72, bring: 18, main: `${M}iron_axe`, woman: true },
  field_surgeon: { health: 26, armor: 4, tough: 0, attack: 1, speed: 0.31, stand: 0, faces: 3, coins: 72, bring: 0, main: `${S}bandage`, woman: true },
};
export const TYPE_IDS = Object.keys(TYPES);
export const SOLDIERS = TYPE_IDS.map(id => S + id);
for (const [id, type] of Object.entries(TYPES)) type.id = id;

export const typeName = id => t(`entity.kingdomsatwar.${id}.name`);
export const rankName = rank => t(`soldier.kingdomsatwar.rank.${rank}`);
export const isWoman = (type, face) => !!TYPES[type].woman && face === TYPES[type].faces - 1;

/** Befehle. */
export const FOLLOW = 0, HOLD = 1, PATROL = 2;
/** Wie weit der Kommandostab reicht; so weit reicht das Feldlager um den Tisch; so nah muss man an Tisch und Tafel stehen. */
export const COMMAND = 48, CAMP = 24, TABLE = 8;
export const PER_BARRACKS = 8, ARMY_LIMIT = 32;

// ------------------------------------------------------------------------------------------------ Laufen
/** Tempo in Blöcken je Tick zu einem Java-Attribut: Der Schub ist sein Quadrat, am Boden bleiben 54,6 % des Schwungs. */
export const pace = (attribute, factor = 1) => (attribute * factor) ** 2 * 2.2;

// ------------------------------------------------------------------------------------------------ Ausbildung
export const MAX_RANK = 4;
const round = coins => Math.ceil(coins / 9) * 9;
/** Was der nächste Rang kostet: { coins, items: [[Kennung, Anzahl] …] }; undefined: schon Legende. */
export function rankCost(type, rank) {
  const { coins } = TYPES[type], steel = `${S}steel_ingot`, gem = `${S}gemstone`;
  return [
    { coins: round(coins * 0.5), items: [[`${M}iron_ingot`, 3]] },
    { coins: round(coins), items: [[steel, 2]] },
    { coins: round(coins * 1.5), items: [[steel, 3], [gem, 1]] },
    { coins: round(coins * 2), items: [[gem, 2], [`${S}draconium`, 1]] },
  ][rank];
}
/** Wozu sich eine Art ausbilden lässt, die übliche zuerst, und was es kostet. */
export const PROMOTIONS = {
  swordsman: {
    knight: { coins: 81, items: [[`${S}steel_ingot`, 2]] },
    spearman: { coins: 27, items: [[`${M}iron_spear`, 1]] },
    shieldbearer: { coins: 45, items: [[`${M}shield`, 1], [`${M}iron_ingot`, 2]] },
    engineer: { coins: 36, items: [[`${M}iron_ingot`, 3], [`${M}crafting_table`, 1]] },
  },
  knight: {
    captain: { coins: 162, items: [[`${S}gemstone`, 1]] },
    lancer: { coins: 162, items: [[`${M}saddle`, 1], [`${S}steel_ingot`, 2]] },
    man_at_arms: { coins: 108, items: [[`${S}steel_ingot`, 4]] },
  },
  archer: {
    crossbowman: { coins: 45, items: [[`${M}crossbow`, 1]] },
    field_surgeon: { coins: 36, items: [[`${S}bandage`, 8]] },
  },
};
export const promotions = type => Object.keys(PROMOTIONS[type] ?? {});
/** Welches Gesicht jemand nach der Ausbildung hat: Eine Frau bleibt eine Frau, ein Mann ein Mann. */
export function faceFor(from, face, to) {
  const n = TYPES[to].faces, woman = !!TYPES[to].woman;
  if (isWoman(from, face) && woman) return n - 1;
  return Math.max(0, Math.min(face, woman ? Math.max(0, n - 2) : n - 1));
}

/** Heilen am Tisch: eine Bronze je vier fehlende Leben; ein neues Ross. */
export const LIFE_PER_COIN = 4, STEED_COST = 27;
/** `missing`: fehlende Leben; `ailing`: brennt oder ist vergiftet; `steed`: braucht ein Ross; `surgeon`: ein eigener Feldscher ist da. */
export function healCost({ missing, ailing = false, steed = false }, surgeon = false) {
  const care = missing > 0.01 ? Math.max(1, Math.ceil(missing / LIFE_PER_COIN)) : ailing ? 1 : 0;
  return (steed ? STEED_COST : 0) + (surgeon && care ? Math.floor((care + 1) / 2) : care);
}

// ------------------------------------------------------------------------------------------------ Söldner
/** Wie oft welche Art an der Tafel wartet (Gewichte aus Java). */
export const MERCENARIES = { knight: 22, swordsman: 16, archer: 15, spearman: 11, crossbowman: 10, shieldbearer: 7, engineer: 5, field_surgeon: 4, man_at_arms: 4, captain: 3, lancer: 3 };
export function randomType(roll = Math.random()) {
  let left = roll * 100;
  for (const [type, weight] of Object.entries(MERCENARIES)) if ((left -= weight) < 0) return type;
  return "swordsman";
}
export const randomRank = (roll = Math.random()) => (roll < 0.55 ? 0 : roll < 0.88 ? 1 : 2);
/** Sold eines Söldners in Bronze: Art, was er mitbringt, je Rang die Hälfte mehr, je Stufe vier Prozent – auf ganze Silber. */
export const hirePrice = (type, rank, level) => {
  const { coins, bring } = TYPES[type];
  return Math.floor((Math.ceil((coins + bring) * (1 + 0.5 * rank) * (1 + 0.04 * (level - 1))) + 8) / 9) * 9;
};

// ------------------------------------------------------------------------------------------------ Proviant
export const MAX_RATIONS = 7, START_RATIONS = 3, HUNGRY_DAMAGE = 0.7, MEAL = 6;

// ------------------------------------------------------------------------------------------------ Verband und Feldscher
export const BANDAGE = 6, SURGEON_HEAL = 3, SURGEON_TICKS = 60;
