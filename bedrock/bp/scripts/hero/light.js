// Licht und Klang des Helden: Ringe, Spiralen, Säulen. Alles aus wenigen Teilchen – die Ringe sind ein einziges, das wächst.
import { particle, sound } from "../core/fx.js";

export const color = value => ({ red: (value >> 16 & 255) / 255, green: (value >> 8 & 255) / 255, blue: (value & 255) / 255 });
const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

/** Ein Ring aus Licht, der über den Boden läuft (bis `radius`, in `life` Sekunden). */
export const ripple = (dimension, at, value, radius = 3, life = 0.8) =>
  particle(dimension, "kingdomsatwar:hero_ring", up(at, 0.08), { "variable.color": color(value), "variable.radius": radius, "variable.life": life });
/** Eine Spirale, die um den Ort aufsteigt (eine Sekunde lang). */
export const spiral = (dimension, at, value, radius = 1) =>
  particle(dimension, "kingdomsatwar:hero_spiral", up(at, 0.1), { "variable.color": color(value), "variable.radius": radius });
/** Eine kleine Wolke aus Funken in dieser Farbe. */
export const burst = (dimension, at, value, count = 12, spread = 0.5) =>
  particle(dimension, "kingdomsatwar:hero_burst", at, { "variable.color": color(value), "variable.count": count, "variable.spread": spread });
/** Ein einzelner Lichtpunkt, der kurz stehen bleibt. */
export const dot = (dimension, at, value, size = 0.09) =>
  particle(dimension, "kingdomsatwar:hero_dot", at, { "variable.color": color(value), "variable.size": size });
/** Goldene Funken wie beim Totem. */
export const sparks = (dimension, at) => particle(dimension, "minecraft:totem_particle", up(at, 1));

export { particle, sound, up };
