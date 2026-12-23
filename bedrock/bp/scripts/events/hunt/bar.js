// Die Leiste des Wilden Jägers: Sie gehört zu den Bossleisten (tools/kaw/bossbars.json). Dem Namen des Wesens geht dasselbe unsichtbare Kennzeichen
// voraus wie bei den Bossen (boss/core/bar.js); fehlt die Oberfläche dazu, steht dort einfach sein Name über dem Balken von Minecraft.
import { world } from "@minecraft/server";
import { everyone } from "../../core/everyone.js";
import { BARS } from "../../data/bars.js";

const HEX = "0123456789abcdef", digit = n => `§${HEX[n & 15]}`;

export function bar(entity, name, { on = true, enraged = false } = {}) {
  if (!entity.isValid) return;
  if (!on) {
    entity.triggerEvent("kaw:leiste_aus");
    entity.nameTag = "";
    return;
  }
  const entry = BARS[name], german = (everyone()[0]?.clientSystemInfo?.locale ?? "de_DE").startsWith("de");
  const plain = entry?.names ? entry.names[german ? 0 : 1] : german ? "Der Wilde Jäger" : "The Wild Huntsman";
  entity.triggerEvent("kaw:leiste_an");
  entity.nameTag = entry ? `§1§e§5${digit(entry.id >> 4)}${digit(entry.id)}${digit(enraged ? 2 : 0)}§r${plain}` : plain;
}
