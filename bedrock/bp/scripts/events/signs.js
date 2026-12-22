// Zeichen in der Welt: Lichtstrahlen, die eine Bahn zeigen, Warnkreise am Boden, Blitze, die niemandem das Haus anzünden.
import { MolangVariableMap } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";
import { dist, lerp, mul, norm, sub } from "../core/vec.js";
import { showAt } from "./sky.js";
import { rgb } from "./words.js";

/** Ein Lichtstrahl von hier nach dort, `ticks` lang, halb so dick wie `width`. */
export function beam(dimension, from, to, { color = 0xffffff, ticks = 20, width = 0.4 } = {}) {
  const length = dist(from, to);
  if (length < 0.2) return;
  showAt(dimension, lerp(from, to, 0.5), { image: "beam", right: mul(sub(to, from), 1 / length), size: [length / 2, width / 2], color: rgb(color), life: ticks / 20 });
}

/** Ein Kreis am Boden, der `ticks` lang warnt. */
export function circle(dimension, at, radius, { color = 0xffffff, ticks = 20 } = {}) {
  const map = new MolangVariableMap();
  map.setFloat("variable.size", radius / 0.9);
  map.setFloat("variable.life", ticks / 20);
  map.setColorRGB("variable.color", rgb(color));
  try {
    dimension.spawnParticle("kingdomsatwar:ground_circle", { x: at.x, y: at.y + 0.06, z: at.z }, map);
  } catch {
    // nicht geladen
  }
}

/** Ein Blitz, den man nur sieht und hört (der des Spiels würde Feuer legen). `from`: woher er kommt – sonst aus den Wolken. */
export function lightning(dimension, at, { color = 0xcfe8ff, from, loud = 5 } = {}) {
  let last = from ?? { x: at.x + (Math.random() - 0.5) * 14, y: at.y + 44, z: at.z + (Math.random() - 0.5) * 14 };
  const steps = 6, start = last;
  for (let i = 1; i <= steps; i++) {
    const straight = lerp(start, at, i / steps), bend = i === steps ? 0 : from ? 0.8 : 3;
    const next = { x: straight.x + (Math.random() - 0.5) * bend, y: straight.y, z: straight.z + (Math.random() - 0.5) * bend };
    beam(dimension, last, next, { color, ticks: 9, width: 0.9 });
    beam(dimension, last, next, { ticks: 7, width: 0.35 });
    last = next;
  }
  showAt(dimension, { x: at.x, y: at.y + 1, z: at.z }, { image: "halo", size: 7, color: rgb(color), life: 0.45 });
  particle(dimension, "electric_spark", { x: at.x, y: at.y + 0.3, z: at.z }, { count: 24, spread: { x: 0.8, y: 0.4, z: 0.8 }, speed: 0.2 });
  sound(dimension, "LIGHTNING_BOLT_THUNDER", at, { volume: loud, pitch: 0.8 + Math.random() * 0.2 });
  sound(dimension, "LIGHTNING_BOLT_IMPACT", at, { volume: 2, pitch: 0.5 + Math.random() * 0.2 });
}

/** Richtung von hier nach dort, Länge 1. */
export const toward = (from, to) => norm(sub(to, from));
