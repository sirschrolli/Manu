// Die Härte der Bosse, wie in Java fest eingebaut (rules/Hardness, rules/HardCombat, entity/boss/BossHealth). Wer dort als Boss zählt – Drachen, Erzmagier, Mini-Bosse, der
// Zerbrochene König –, hält ein Viertel mehr aus und trifft 15 % härter. Alle übrigen (`hard` in data/bosses.js: Weltenbosse, Hüter, Manuel) sind dort gewöhnliche Feinde: doppelt
// so viel Leben, anderthalbfacher Schaden, giftige Hiebe – und ein halbes Leben je Sekunde Heilung, sobald sie fünf Sekunden niemand trifft.
import { BODIES } from "../../data/bosses.js";

const BOSS = { life: 0.25, blow: 1.15 }, FOE = { life: 1, blow: 1.5 };
/** Mehr Lebenspunkte lässt Minecraft in Java keinem Wesen; wer mehr haben soll, bei dem zählen dort die Treffer weniger – Heilung aber nicht. */
const MOST = 1024;

export const mettle = boss => (boss.body.hard ? FOE : BOSS);
/** Zählt dieses Wesen für die Härte als Boss (rules/Hardness.isBoss)? Außer denen am Bossgerüst noch vier – nicht aber die Weltenbosse, die Hüter und Manuel. */
const FURTHER = new Set(["kingdomsatwar:wild_huntsman", "kingdomsatwar:realm_lord", "minecraft:wither", "minecraft:ender_dragon"]);
export function harshly({ typeId }) {
  const body = BODIES[typeId.replace("kingdomsatwar:", "")];
  return body ? !body.hard : FURTHER.has(typeId);
}

/**
 * Sein gedachtes Leben gegen `crowd` (1 allein, mit jedem Mitstreiter mehr): Schwierigkeit samt Mitstreitern und Härte zählen beide auf den Grundwert, erst dann kommen die Stärke
 * dieses einen Wesens und seine zweite Gestalt dazu (`vigor`).
 */
export const lifeOf = (boss, crowd) => (boss.def.health ?? boss.body.health) * (boss.strength?.health ?? 1) * (boss.data.keep?.vigor ?? 1) * (boss.hardness() * crowd + mettle(boss).life);

/** So viele Lebenspunkte fasst seine Leiste in Java. Was dort in Punkten heilt oder bricht, zählt daran. */
export const barOf = boss => Math.min(MOST, boss.tough * boss.health.effectiveMax);
