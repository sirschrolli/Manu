// Die Bossleiste. Bedrock zeigt über dem Balken den Namen des Wesens; wir setzen davor ein Kennzeichen aus Farbzeichen (§…), die man nicht sieht. Unsere
// Oberfläche (rp/ui/kaw_bosse.json) liest daraus, welche Leiste sie zeichnet, und zeigt den Namen in der Sprache des Spielers. Wo sie fehlt, steht
// einfach der Name über dem Balken von Minecraft.
//
//   bar: { id: 0, … }     Nummer der Leiste: data/bars.js (aus tools/kaw/bosses/*.json, Feld "bar")
import { world } from "@minecraft/server";
import { BARS } from "../../data/bars.js";
import { report } from "../../core/time.js";

const HEX = "0123456789abcdef";
const digit = n => `§${HEX[n & 15]}`;
/** Anfang jedes Kennzeichens, dann zwei Ziffern für die Leiste und eine für den Zustand (1 Schild, 2 Zorn, 4 letztes Aufbäumen). */
export const MARK = "§1§e§5";

/** Der Name, falls unsere Oberfläche fehlt: in der Sprache des ersten Mitstreiters. */
function plain(boss) {
  const names = BARS[boss.name]?.names;
  if (!names) return "";
  const first = world.getAllPlayers().find(p => boss.members.has(p.id)) ?? world.getAllPlayers()[0];
  return (first?.clientSystemInfo?.locale ?? "de_DE").startsWith("de") ? names[0] : names[1];
}

export function updateBar(boss) {
  if (!boss.barOn || !boss.valid) return;
  const bar = BARS[boss.name];
  if (!bar) return;
  const flags = (boss.shielded ? 1 : 0) + (boss.fury?.enraged ? 2 : 0) + (boss.lastStand ? 4 : 0);
  const tag = `${MARK}${digit(bar.id >> 4)}${digit(bar.id)}${digit(flags)}§r${boss.data.label ?? plain(boss)}`;
  if (boss.entity.nameTag !== tag) boss.entity.nameTag = tag;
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
