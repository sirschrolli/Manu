// Was man sieht und hört. Orte außerhalb geladener Gebiete stören nicht: Dann geschieht einfach nichts.
import { MolangVariableMap } from "@minecraft/server";
import { soundId, soundVolume } from "./sounds.js";

export function particle(dimension, id, at, vars) {
  try {
    if (!vars) return void dimension.spawnParticle(id, at);
    const map = new MolangVariableMap();
    for (const [name, value] of Object.entries(vars)) {
      if (typeof value === "number") map.setFloat(name, value);
      else if ("red" in value) map.setColorRGB(name, value);
      else map.setVector3(name, value);
    }
    dimension.spawnParticle(id, at, map);
  } catch {
    // nicht geladen
  }
}

export function ring(dimension, id, at, radius, count, vars) {
  for (let i = 0; i < count; i++) {
    const a = (i / count) * Math.PI * 2;
    particle(dimension, id, { x: at.x + Math.cos(a) * radius, y: at.y, z: at.z + Math.sin(a) * radius }, vars);
  }
}

export function line(dimension, id, from, to, step = 0.5, vars) {
  const n = Math.max(1, Math.ceil(Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) / step));
  for (let i = 0; i <= n; i++) {
    particle(dimension, id, { x: from.x + (to.x - from.x) * i / n, y: from.y + (to.y - from.y) * i / n, z: from.z + (to.z - from.z) * i / n }, vars);
  }
}

/**
 * Ein Klang für alle in der Nähe. `id`: Name aus der Java-Mod („entity.fire_dragon.roar“, „minecraft:block.anvil.land“, auch die Konstante
 * „ANVIL_LAND“) oder eine Kennung von Bedrock; Lautstärke und Stimmlage wie in Java – über 1 reicht er weiter, statt lauter zu werden.
 */
export function sound(dimension, id, at, { volume = 1, pitch = 1 } = {}) {
  const name = soundId(id);
  if (!name) return;
  try {
    dimension.playSound(name, at, { volume: soundVolume(id, volume), pitch });
  } catch {
    // nicht geladen
  }
}

/** Ein Klang, den nur dieser Spieler hört; ohne `at` gleich bei ihm. Gibt die laufende Wiedergabe zurück (`stop()`, `fade(sekunden, 0)`). */
export function soundTo(player, id, { volume = 1, pitch = 1, at, loop = 0 } = {}) {
  const name = soundId(id);
  if (!name || !player.isValid) return undefined;
  return player.playSound(name, { volume: at ? soundVolume(id, volume) : volume, pitch, loopCount: loop, ...(at ? { location: at } : {}) });
}
