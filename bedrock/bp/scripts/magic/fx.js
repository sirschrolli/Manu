// Die sichtbaren Zauberwirkungen der Java-Mod (SpellFxEntity): Runenkreise, Strahlen, Blitzbögen, Säulen, Felsspitzen, Kristalle, Wellen. Gezeichnet
// werden sie mit den Teilchen der Bosse (boss/core/fx.js, Bilder aus tools/kaw/bossart.py) – ein Aufruf je Form, das hält auch ein Handy aus.
// Fehlt jenes Thema in einem Teilbau, sieht man nichts, aber es läuft alles.
//
// Größen in Blöcken, Zeiten in Ticks, Farben als 0xRRGGBB wie in Java.
import { arc as drawArc, bolt, burst, circle as drawCircle, column, disc, flat, helix, line, pillar as drawPillar, ring, shake as drawShake, spray, stand, wave as drawWave } from "../boss/core/fx.js";
import { report } from "../core/time.js";

const draw = (fn, ...args) => {
  if (typeof fn !== "function") return;
  try {
    fn(...args);
  } catch (error) {
    report("Zauberbild", error);
  }
};
const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });

/** Warnkreis am Boden, füllt sich bis zum Einschlag. */
export const circle = (dimension, at, radius, ticks, color) => draw(drawCircle, dimension, at, radius, ticks, { color });
/** Runenkreis, der kurz unter dem Zaubernden aufblitzt. */
export const sigil = (dimension, at, radius, ticks, color) => draw(flat, dimension, "circle", at, radius * 0.7, radius * 1.05, ticks, { color, spin: 90, alpha: 0.9 });
/** Ein Stück des Zauberkreises beim Aufladen (alle paar Ticks neu): `angle` dreht ihn weiter, `charge` 0 bis 1. */
export function charging(dimension, at, charge, angle, color, ticks = 5) {
  const radius = 0.8 + 0.8 * charge;
  draw(flat, dimension, "circle", at, radius, radius + 0.03, ticks, { color, angle, spin: 60 + 180 * charge, alpha: 0.35 + 0.5 * charge, sink: 0.35 });
  if (charge >= 1) draw(flat, dimension, "ring", at, radius * 1.3, radius * 1.34, ticks, { color, angle: -angle, spin: -80, alpha: 0.7, sink: 0.35 });
}
/** Gerader Lichtstrahl. */
export function beam(dimension, from, to, color, width = 0.16, ticks = 8) {
  draw(line, dimension, "glow", from, to, { color, size: width * 1.7, ticks, spread: 0.01, n: Math.min(85, 6 + Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) * 3.4) });
  draw(line, dimension, "glow", from, to, { color: 0xffffff, size: width * 0.6, ticks: Math.max(3, ticks - 2), spread: 0.01, n: Math.min(60, 4 + Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) * 2.2) });
  draw(burst, dimension, "glow", to, { n: 5, radius: 0.1, speed: 1, size: width * 2.2, ticks, color });
}
/** Gezackter Blitzbogen. */
export const arc = (dimension, from, to, color = 0xfff06a, width = 0.2, ticks = 7) => draw(drawArc, dimension, from, to, { color, size: width, ticks });
/** Säule aus Licht, Feuer oder Wasser. */
export const pillar = (dimension, at, radius, height, ticks, color) => draw(drawPillar, dimension, at, radius, height, ticks, color);
/** Ring aus Energie, der sich am Boden ausbreitet: von `r0` um `grow` Blöcke je Tick. */
export const shock = (dimension, at, r0, grow, ticks, color, sprite = "glow") => draw(drawWave, dimension, at, r0, r0 + grow * ticks, ticks, { color, sprite, height: 0.4 });
/** Der leise Ruf der Echoortung: zwei flache Ringe. */
export function echo(dimension, at, radius, ticks, color) {
  draw(flat, dimension, "wave", at, 0.6, radius, ticks, { color, alpha: 0.5, sink: 0.5 });
  draw(ring, dimension, "glow", up(at, 0.1), 0.6, { n: 40, grow: (radius / ticks) * 20, ticks, size: 0.14, color });
}
/** Felsspitze, Mondkristall, Koralle, Ranke, Faust – sie brechen aus dem Boden und versinken wieder. Größe wie der Maßstab in Java. */
export const spike = (dimension, at, scale, ticks) => draw(stand, dimension, "spike", at, { width: scale * 2.2, height: scale * 3.4, ticks });
export const crystal = (dimension, at, scale, ticks, color = 0xbfe4ff) => draw(stand, dimension, "crystal", at, { width: scale * 2.4, height: scale * 3.2, ticks, color });
export const vine = (dimension, at, scale, ticks) => draw(stand, dimension, "vine", at, { width: scale * 2.6, height: scale * 3.6, ticks });
/** Kerker aus Eiskristallen um ein Wesen. */
export function prison(dimension, at, scale, ticks) {
  for (let i = 0; i < 5; i++) {
    const a = (i * Math.PI * 2) / 5;
    crystal(dimension, { x: at.x + Math.cos(a) * 0.55 * scale, y: at.y, z: at.z + Math.sin(a) * 0.55 * scale }, scale * (0.55 + (i % 2) * 0.15), ticks);
  }
  draw(burst, dimension, "snow", up(at, 0.9), { n: 14, radius: 0.8 * scale, speed: 0.6, ticks: 24, lift: -0.6 });
}
/** Flutwelle, die `ticks` lang in eine Richtung rollt. */
export function flood(dimension, at, dir, width, speed, ticks) {
  const side = { x: -dir.z, z: dir.x };
  for (let i = -2; i <= 2; i++) {
    const from = { x: at.x + side.x * width * 0.22 * i, y: at.y + 0.5, z: at.z + side.z * width * 0.22 * i };
    draw(spray, dimension, "water", from, dir, { n: 9, speed: speed * 20, spread: 0.7, size: 0.6, ticks, drag: 0 });
    draw(spray, dimension, "cloud", up(from, 0.7), dir, { n: 4, speed: speed * 20, spread: 0.5, size: 0.45, ticks, drag: 0, color: 0xe8f8ff });
  }
}
/** Wasserhülle um ein Wesen. */
export const bubble = (dimension, at, color = 0x7fe0ff) => {
  for (const y of [0.3, 1, 1.7]) draw(ring, dimension, "drop", up(at, y), y === 1 ? 1.1 : 0.8, { n: 14, spin: 160, ticks: 14, size: 0.16, color });
};
export const thunder = (dimension, at) => draw(bolt, dimension, at);
export const burstOf = (dimension, sprite, at, options) => draw(burst, dimension, sprite, at, options);
/** Formen aus Funken mit einem Aufruf: Ring, Scheibe, Säule, Schraube, Strecke, Strahl (Bilder: flame, frost, spark, dust, water, shadow, smoke, glow, star …). */
export const ringOf = (dimension, sprite, at, radius, options) => draw(ring, dimension, sprite, at, radius, options);
export const discOf = (dimension, sprite, at, radius, options) => draw(disc, dimension, sprite, at, radius, options);
export const columnOf = (dimension, sprite, at, radius, height, options) => draw(column, dimension, sprite, at, radius, height, options);
export const helixOf = (dimension, sprite, at, options) => draw(helix, dimension, sprite, at, options);
export const lineOf = (dimension, sprite, from, to, options) => draw(line, dimension, sprite, from, to, options);
export const sprayOf = (dimension, sprite, at, dir, options) => draw(spray, dimension, sprite, at, dir, options);
/** Liegendes Bild am Boden: ring, fill, glow, swirl, wave, cracks, circle, disk. */
export const flatOf = (dimension, shape, at, r0, r1, ticks, options) => draw(flat, dimension, shape, at, r0, r1, ticks, options);
export const shake = (dimension, at, radius, strength, ticks) => draw(drawShake, dimension, at, radius, strength, ticks);

/** Farben der sechs Elemente (DragonType) und des Aethers. */
export const AETHER = 0xc79bff;
