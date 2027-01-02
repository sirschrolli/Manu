// Das Licht des Intros (wie `IntroVisionRenderer` in Java): Siegel, Risse, Strahlen, Lichtsäulen, die Säule der Dunkelheit. Jedes ist EIN Teilchen, das
// sein ganzes Leben lang selbst weiß, wie es wächst, fliegt und verlischt (tools/kaw/introcast.py) – das hält auch ein Handy aus.
import { MolangVariableMap } from "@minecraft/server";

const colors = new Map();
export function tone(color) {
  let found = colors.get(color);
  if (!found) colors.set(color, (found = { red: ((color >> 16) & 255) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 }));
  return found;
}
/** Mischt zwei Farben. */
export const blend = (a, b, k) => [16, 8, 0].reduce((sum, s) => sum | (Math.round(((a >> s) & 255) + (((b >> s) & 255) - ((a >> s) & 255)) * k) << s), 0);
export const COLORS = { fire: 0xff6a1a, ice: 0x9fe8ff, lightning: 0xffe45a, nature: 0x7fe05a, earth: 0xc8a070, water: 0x4fd0f0 };
export const VIOLET = 0x9a4dff, WHITE = 0xffffff;

/** Zeigt ein Teilchen allen, die zusehen (egal wie weit es von ihnen weg ist). */
export function emit(players, name, at, color, values, dir) {
  const map = new MolangVariableMap();
  map.setColorRGB("variable.color", tone(color));
  for (const key in values) map.setFloat(`variable.${key}`, values[key]);
  map.setVector3("variable.dir", dir ?? { x: 0, y: 0, z: 0 });
  for (const player of players) {
    try {
      player.spawnParticle(`kingdomsatwar:${name}`, at, map);
    } catch {
      // er ist gerade nicht hier
    }
  }
}

const flat = { x: 0, y: 0, z: 0 };
/** Das Siegel am Boden; `turn`: Winkel der ersten Ecke in Grad. */
export const seal = (players, at, seconds, { alpha = 1, color = WHITE, turn = 0, rise = 0.6, sink = 1.6, size = 16.5 } = {}) =>
  emit(players, "intro_seal", { ...at, y: at.y + 0.14 }, color, { life: seconds, alpha, a0: turn, spin: 4.6, rise, sink, size });
export const cracks = (players, at, seconds, { alpha = 1, turn = 0, sink = 0.6, size = 17.5 } = {}) =>
  emit(players, "intro_cracks", { ...at, y: at.y + 0.2 }, WHITE, { life: seconds, alpha, a0: turn, spin: 4.6, rise: 0.4, sink, size });
/** Ein Licht der Größe `size` (wächst nach `to`); mit `way` fliegt es in `seconds` um diesen Weg weiter, in einem Bogen der Höhe `arc`. */
export const glow = (players, at, seconds, size, color, { to = size, alpha = 1, rise = 0.1, sink = 0.1, way = flat, arc = 0 } = {}) =>
  emit(players, "intro_glow", at, color, { life: seconds, s0: size, s1: to, alpha, rise, sink, arc }, way);
export function beam(players, from, to, color, width, seconds, alpha = 1) {
  const way = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, len = Math.hypot(way.x, way.y, way.z);
  if (len < 0.5) return;
  emit(players, "intro_beam", { x: from.x + way.x / 2, y: from.y + way.y / 2, z: from.z + way.z / 2 }, color, { life: seconds, len, width, alpha, rise: 0.05, sink: 0.08 }, { x: way.x / len, y: way.y / len, z: way.z / len });
}
export const pillar = (players, at, seconds, height, width, color, { alpha = 1, rise = 1.4, sink = 1.2 } = {}) =>
  emit(players, "intro_pillar", at, color, { life: seconds, height, width, alpha, rise, sink });
/** Die Säule der Dunkelheit: wächst in `grow` Sekunden; nach `press` Sekunden drückt das Licht sie in `down` Sekunden unter die Erde. */
export function column(players, at, seconds, { height = 70, width = 13, grow = 4, press = 999, down = 1, sink = 0.5 } = {}) {
  for (const [wide, speed, alpha] of [[1, 60, 0.95], [1.65, -34, 0.7]]) {
    emit(players, "intro_column", { ...at, y: at.y - 4 }, WHITE, { life: seconds, height: height * (wide > 1 ? 0.8 : 1), width: width * wide, grow, press, down, speed, alpha, rise: 0.4, sink });
  }
}
/** Funken und Ringe aus dem Werkzeugkasten der Bosse (boss/core/fx.js). */
const SPRITES = ["flame", "frost", "spark", "spore", "dust", "water", "shadow", "smoke", "fire", "glow", "cloud", "leaf", "snow", "star", "drop", "pixel"];
export const TRAILS = { fire: "flame", ice: "frost", lightning: "spark", nature: "spore", earth: "dust", water: "water" };
const row = sprite => SPRITES.indexOf(sprite), shine = new Set(["flame", "spark", "glow", "star"]), end = sprite => (shine.has(sprite) ? "_glow" : "");
export const burst = (players, sprite, at, { n = 16, radius = 0.6, speed = 2, size = 0.4, seconds = 0.8, lift = 0, drag = 1.2, color = WHITE } = {}) =>
  emit(players, `boss_burst${end(sprite)}`, at, color, { row: row(sprite), n, radius, speed, size, life: seconds, lift, drag });
export const ring = (players, sprite, at, radius, { n = 40, grow = 0, up = 0.6, height = 1, size = 0.9, seconds = 1, color = WHITE } = {}) =>
  emit(players, `boss_ring${end(sprite)}`, at, color, { row: row(sprite), n, r0: radius, r1: radius, grow, a0: 0, span: 360, spin: 0, height, up, size, life: seconds });
export const rising = (players, sprite, at, radius, { n = 14, up = 6, height = 4, size = 0.5, seconds = 1.2, color = WHITE } = {}) =>
  emit(players, `boss_ring${end(sprite)}`, at, color, { row: row(sprite), n, r0: 0, r1: radius, grow: 0, a0: 0, span: 360, spin: 0, height, up, size, life: seconds });
/** Eine Welle aus Licht, die über den Boden läuft (Bild „wave“ der Bosse). */
export const wave = (players, at, from, to, seconds, color, alpha = 0.95) =>
  emit(players, "boss_flat_glow", { ...at, y: at.y + 0.3 }, color, { tile: 4, r0: from, r1: to, life: seconds, alpha, spin: 0, a0: 0, sink: seconds * 0.6 });
export const swirl = (players, at, radius, seconds, color) =>
  emit(players, "boss_flat_glow", { ...at, y: at.y + 0.35 }, color, { tile: 3, r0: radius * 0.3, r1: radius, life: seconds, alpha: 0.95, spin: 90, a0: 0, sink: 0.6 });
/** Ein Blitz vom Himmel, nur zu sehen. */
export function bolt(players, at, height = 34) {
  emit(players, "boss_stand_glow", at, 0xe8f0ff, { tile: Math.random() < 0.5 ? 9 : 10, width: height * 0.45, height, life: 0.3, rise: 0.01, sink: 0.14, alpha: 1 });
  glow(players, { ...at, y: at.y + 2 }, 0.35, 16, 0xdfe6ff, { to: 8, rise: 0.02, sink: 0.25 });
}
