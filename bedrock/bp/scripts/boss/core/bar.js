// Die Bossleiste. Bedrock zeigt über dem Balken den Namen des Wesens; wir setzen davor ein Kennzeichen aus Farbzeichen (§…), die man nicht sieht. Unsere
// Oberfläche (rp/ui/kaw_bosse.json) liest daraus, welche Leiste sie zeichnet, und zeigt den Namen in der Sprache des Spielers. Wo sie fehlt, steht
// einfach der Name über dem Balken von Minecraft.
//
//   bar: "fire"     welche Leiste (data/bars.js, aus tools/kaw/bossbars.json); mitten im Kampf: setBar(boss, "schrolli_true")
import { BARS } from "../../data/bars.js";
import { everyone } from "../../core/everyone.js";
import { report } from "../../core/time.js";

const HEX = "0123456789abcdef";
const digit = n => `§${HEX[n & 15]}`;
/** Anfang jedes Kennzeichens, dann zwei Ziffern für die Leiste und Zeichen für ihren Zustand (wie in tools/kaw/bossbars.py). */
export const MARK = "§1§e§5";
const SHIELD = "§9§b", RAGE = "§9§c", LAST = "§9§e";

/** Der Name, falls unsere Oberfläche fehlt: in der Sprache des ersten Mitstreiters. */
function plain(boss) {
  const names = BARS[boss.bar]?.names;
  if (!names) return "";
  const first = everyone().find(p => boss.members.has(p.id)) ?? everyone()[0];
  return (first?.clientSystemInfo?.locale ?? "de_DE").startsWith("de") ? names[0] : names[1];
}

export function updateBar(boss) {
  if (!boss.barOn || !boss.valid) return;
  const bar = BARS[boss.bar];
  if (!bar) return;
  const state = `${boss.shielded || boss.armored ? SHIELD : ""}${boss.fury?.enraged ? RAGE : ""}${boss.lastStand ? LAST : ""}`;
  const tag = `${MARK}${digit(bar.id >> 4)}${digit(bar.id)}${state}§r${boss.data.label ?? plain(boss)}`;
  if (boss.entity.nameTag !== tag) boss.entity.nameTag = tag;
}

export function setBar(boss, name) {
  boss.bar = name;
  updateBar(boss);
}

export function showBar(boss) {
  if (boss.barOn) return;
  boss.barOn = true;
  try {
    boss.entity.triggerEvent("kaw:leiste_an");
  } catch (error) {
    report(`Leiste ${boss.name}`, error);
  }
  updateBar(boss);
}
export function hideBar(boss) {
  boss.barOn = false;
  if (!boss.valid) return;
  boss.entity.triggerEvent("kaw:leiste_aus");
  if (boss.entity.nameTag.startsWith(MARK)) boss.entity.nameTag = "";
}
