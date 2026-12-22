// Was man sieht und hört. Orte außerhalb geladener Gebiete stören nicht: Dann geschieht einfach nichts.
import { MolangVariableMap, system } from "@minecraft/server";
import { BLOCK_COLORS, PARTICLES } from "../data/particles.js";
import { soundId, soundVolume } from "./sounds.js";
import { report } from "./time.js";

/** Zahl 0xRRGGBB, [rot, grün, blau] (0 bis 1) oder { red, green, blue } -> { red, green, blue }. */
export const rgb = color =>
  typeof color === "number" ? { red: ((color >> 16) & 255) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 }
    : Array.isArray(color) ? { red: color[0], green: color[1], blue: color[2] } : color;

/** Die Farbe der Splitter eines Blocks: Kennung („minecraft:stone“, „kingdomsatwar:faestone“), ein Block der Welt oder ein Blockzustand. */
export function blockColor(block) {
  const id = typeof block === "string" ? (block.includes(":") ? block : `minecraft:${block}`) : block?.typeId ?? block?.type?.id;
  if (BLOCK_COLORS[id] !== undefined) return rgb(BLOCK_COLORS[id]);
  try {
    return block.getComponent("minecraft:map_color").tintedColor;
  } catch {
    return rgb(0x8a8378);
  }
}

/** Das Bedrock-Teilchen zu einem Namen aus Java: „flame“, „minecraft:end_rod“, „ParticleTypes.CLOUD“; eigene („kingdomsatwar:boss_flame“) heißen gleich. */
export function particleId(name) {
  if (name.startsWith("kingdomsatwar:")) return name;
  const plain = name.slice(Math.max(name.indexOf(":"), name.lastIndexOf(".")) + 1).toLowerCase();
  return PARTICLES[plain] ? `kingdomsatwar:${PARTICLES[plain]}` : name;
}

// Ein Handy verträgt nur so viel: Was in einem Tick darüber hinausgeht, fällt weg.
const PER_TICK = 160;
let tick = 0;
let spent = 0;

/**
 * Teilchen wie `ServerLevel.sendParticles` in Java – ein Aufruf für die ganze Wolke, nicht einer je Teilchen:
 *
 *   particle(dimension, "flame", at, { count: 20, spread: 0.4, speed: 0.05 })        Streuung (Zahl oder { x, y, z }) und Tempo wie dort
 *   particle(dimension, "kingdomsatwar:boss_flame", mouth, { motion: { x, y, z } })  eines mit dieser Geschwindigkeit (Blöcke je Tick; in Java count 0)
 *   particle(dimension, "dust", at, { color: 0xffd35a, size: 1.2 })                  Farbe und Größe (DustParticleOptions)
 *   particle(dimension, "block", at, { block: "minecraft:sand", count: 12, spread: 0.3 })
 *   particle(dimension, "trail", eyes, { to: target, ticks: 9, color: 0x80ff60 })    fliegt in so vielen Ticks dorthin
 *
 * Dazu `life` (Vielfaches der Dauer). Schlüssel, die mit „variable.“ anfangen, gehen unverändert an Teilchen mit eigenen Variablen.
 */
export function particle(dimension, name, at, options) {
  if (system.currentTick !== tick) {
    tick = system.currentTick;
    spent = 0;
  }
  if (++spent > PER_TICK) return;
  try {
    if (!options) return void dimension.spawnParticle(particleId(name), at);
    const map = new MolangVariableMap();
    for (const [key, value] of Object.entries(options)) {
      if (value === undefined || key === "ticks") continue;
      const variable = key.startsWith("variable.") ? key : `variable.${key}`;
      if (key === "block") map.setColorRGB("variable.color", blockColor(value));
      else if (key === "to") {
        const ticks = options.ticks ?? 10;
        map.setFloat("variable.life", ticks / 20);
        map.setVector3("variable.motion", { x: (value.x - at.x) / ticks, y: (value.y - at.y) / ticks, z: (value.z - at.z) / ticks });
      } else if (key === "color") map.setColorRGB(variable, rgb(value));
      else if (key === "spread" && typeof value === "number") map.setVector3(variable, { x: value, y: value, z: value });
      else if (typeof value === "number") map.setFloat(variable, value);
      else if ("red" in value) map.setColorRGB(variable, value);
      else map.setVector3(variable, value);
    }
    dimension.spawnParticle(particleId(name), at, map);
  } catch (error) {
    if (!/unloaded|LocationInUnloaded/i.test(String(error))) report("Teilchen", `${name}: ${error}`);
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
