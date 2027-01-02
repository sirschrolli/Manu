// Die sichtbaren Zauberwirkungen der Java-Mod (SpellFxEntity). Plastisch, aus denselben Modellen: Felsspitzen, Eiskristalle, Kerker, Ranken und Flutwelle
// (core/shapes.js). Aus Licht: Runenkreise, Strahlen, Blitzbögen, Säulen, Wasserblase – mit den Teilchen der Bosse (boss/core/fx.js). Fehlt jenes Thema in
// einem Teilbau, sieht man nichts, aber es läuft alles.
//
// Größen in Blöcken, Zeiten in Ticks, Farben als 0xRRGGBB wie in Java.
import { MolangVariableMap } from "@minecraft/server";
import { bolt, burst, circle as drawCircle, column, defineShapes, disc, flat, helix, line, pillar as drawPillar, ray, ring, shake as drawShake, spray, stand, streak, wave as drawWave } from "../boss/core/fx.js";
import * as shapes from "../core/shapes.js";
import { later, report } from "../core/time.js";

defineShapes?.("spell", ["wreath"]);                        // der Zeichenkranz um den Zauberkreis (tools/kaw/spells.py)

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
/** Ein Stück des Zauberkreises beim Aufladen (alle paar Ticks neu): `angle` dreht ihn weiter, `charge` 0 bis 1. Außen herum laufen zehn Zeichen in die andere Richtung,
 *  und vom Rand steigen Funken auf, immer dichter und schneller. */
export function charging(dimension, at, charge, angle, color, ticks = 5) {
  const radius = 0.8 + 0.8 * charge, slower = (1 + 5 * charge) / (3 + 6 * charge);
  draw(flat, dimension, "circle", at, radius, radius + 0.03, ticks, { color, angle, spin: 60 + 180 * charge, alpha: 0.35 + 0.5 * charge, sink: 0.35 });
  draw(flat, dimension, "wreath", at, radius * 1.4, (radius + 0.03) * 1.4, ticks, { color, angle: -angle * slower, spin: -20 - 100 * charge, alpha: 0.25 + 0.6 * charge, sink: 0.35 });
  draw(ring, dimension, "glow", at, radius, { n: 1 + 2 * charge, up: 0.7 + charge, ticks: 14, size: 0.08 + 0.06 * charge, color });
  if (charge >= 1) draw(flat, dimension, "ring", at, radius * 1.3, radius * 1.34, ticks, { color, angle: -angle, spin: -80, alpha: 0.7, sink: 0.35 });
}
/** Gerader Lichtstrahl; `width` wie die Breite in Java. */
export function beam(dimension, from, to, color, width = 0.16, ticks = 8) {
  draw(ray, dimension, from, to, { color, width: width * 4.8, ticks });
  for (const [at, size] of [[from, 2], [to, 3]]) draw(burst, dimension, "glow", at, { n: 2, radius: 0.04, speed: 0.1, size: width * size, ticks, color, drag: 0 });
}
/** Zackiger Blitz. */
export const arc = (dimension, from, to, color = 0xfff06a, width = 0.2, ticks = 7) => draw(streak, dimension, from, to, { color, size: width, ticks });
/** Säule aus Licht, Feuer oder Wasser. */
export const pillar = (dimension, at, radius, height, ticks, color) => draw(drawPillar, dimension, at, radius, height, ticks, color);
/** Ring aus Energie, der sich am Boden ausbreitet: von `r0` um `grow` Blöcke je Tick. */
export const shock = (dimension, at, r0, grow, ticks, color, sprite = "glow") => draw(drawWave, dimension, at, r0, r0 + grow * ticks, ticks, { color, sprite, height: 0.4 });
/** Kurzes Aufblitzen (in Java das Teilchen „flash“): ein einziger weicher Schein. */
export const flash = (dimension, at, color, size = 1.7) => draw(burst, dimension, "glow", at, { n: 1, radius: 0, speed: 0, size, ticks: 5, color, glow: true });
/** Der leise Ruf der Echoortung: zwei flache Ringe. */
export function echo(dimension, at, radius, ticks, color) {
  draw(flat, dimension, "wave", at, 0.6, radius, ticks, { color, alpha: 0.5, sink: 0.5 });
  draw(ring, dimension, "glow", up(at, 0.1), 0.6, { n: 40, grow: (radius / ticks) * 20, ticks, size: 0.14, color });
}
/** Wohin jemand schaut, als Drehung eines Wesens (Grad). */
const yawOf = dir => (Math.atan2(-dir.x, dir.z) * 180) / Math.PI;
/** Felsspitzen im Kreis (`count` 1, `far` 0: eine einzelne). Sind schon zu viele Gestalten zu sehen, genügt ein Bild. `ground(punkt)`: Höhe des Bodens dort. */
export function spikes(dimension, at, { count = 1, far = 0, size = 0.55, ticks = 20, ground } = {}) {
  if (!shapes.ring(dimension, at, { count, far, size, ticks, ground }) && !far) draw(stand, dimension, "spike", at, { width: size * 2.2, height: size * 3.4, ticks });
}
/** Mondkristalle (Hammer des Steinhüters). */
export function crystal(dimension, at, size, ticks) {
  if (!shapes.single(dimension, at, "moon", { size, ticks })) draw(stand, dimension, "crystal", at, { width: size * 2.4, height: size * 3.2, ticks, color: 0x9fd0ff });
}
/** Eiskristalle, die in Blickrichtung davonlaufen. */
export const crystals = (dimension, at, dir, options) => void shapes.path(dimension, at, yawOf(dir), options);
/** Kerker aus Eis um ein Wesen; am Ende zerspringt er. `broken(punkt)`: die Splitter. */
export function prison(dimension, at, size, ticks, broken) {
  if (!shapes.cage(dimension, at, { size, ticks })) for (let i = 0; i < 4; i++) {
    const a = (i * Math.PI) / 2;
    draw(stand, dimension, "crystal", { x: at.x + Math.cos(a) * 0.55 * size, y: at.y, z: at.z + Math.sin(a) * 0.55 * size }, { width: size * 1.4, height: size * 2, ticks });
  }
  draw(burst, dimension, "snow", up(at, 0.9 * size), { n: 14, radius: 0.8 * size, speed: 0.6, ticks: 24, lift: -0.6 });
  if (broken) later(ticks - 1, () => broken(up(at, size)), "Eiskerker");
}
/** Ranken, die sich um ein Wesen schließen. */
export function vines(dimension, at, { size = 0.7, far = 0.6, ticks = 36 } = {}) {
  if (!shapes.roots(dimension, at, { size, far, ticks })) draw(stand, dimension, "vine", at, { width: size * 2.6, height: size * 3.6, ticks });
}
/** Flutwelle, die `ticks` lang in eine Richtung rollt; über dem Kamm sprüht die Gischt. */
export function flood(dimension, at, dir, width, speed, ticks) {
  const solid = shapes.wave(dimension, at, yawOf(dir), { width, far: speed * ticks, ticks }), side = { x: -dir.z, z: dir.x };
  for (let i = -2; i <= 2; i++) {
    const from = { x: at.x + side.x * width * 0.22 * i, y: at.y + 0.5, z: at.z + side.z * width * 0.22 * i };
    draw(spray, dimension, "drop", up(from, solid ? 1.9 : 0.3), dir, { n: 5, speed: speed * 20, spread: 0.9, size: 0.2, ticks, drag: 0, lift: solid ? -3 : 0 });
    draw(spray, dimension, "cloud", up(from, solid ? 2 : 0.7), dir, { n: 3, speed: speed * 20, spread: 0.5, size: 0.4, ticks, drag: 0, color: 0xe8f8ff });
    if (!solid) draw(spray, dimension, "water", from, dir, { n: 9, speed: speed * 20, spread: 0.7, size: 0.6, ticks, drag: 0 });
  }
}
/** Wasserblase um ein Wesen: Sie schwebt mit ihm (`velocity`, Blöcke je Tick) und platzt. */
export function bubble(dimension, at, velocity = { x: 0, y: 0, z: 0 }, size = 2.6, ticks = 12, color = 0xbff0ff) {
  const map = new MolangVariableMap();
  map.setColorRGB("variable.color", { red: (color >> 16) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 });
  for (const [name, value] of Object.entries({ size, alpha: 1, life: ticks / 20 })) map.setFloat(`variable.${name}`, value);
  map.setVector3("variable.dir", { x: velocity.x * 20, y: velocity.y * 20, z: velocity.z * 20 });
  draw(() => dimension.spawnParticle("kingdomsatwar:spell_bubble", up(at, 0.95), map));
  for (const y of [0.3, 1, 1.7]) draw(ring, dimension, "drop", up(at, y), y === 1 ? 1.1 : 0.8, { n: 8, spin: 160, ticks: 14, size: 0.14, color });
}
/** Ein Blitz vom Himmel, der noch einmal nachzuckt; wo er einschlug, glühen Risse. */
export function thunder(dimension, at) {
  draw(bolt, dimension, at, 0xd0e8ff, { height: 26, quiet: true });
  draw(flat, dimension, "cracks", at, 1.7, 1.9, 26, { color: 0xfff0a0, sink: 0.6 });
  later(4, () => draw(streak, dimension, { x: at.x + 2, y: at.y + 24, z: at.z - 1.5 }, at, { color: 0xd0e8ff, size: 0.5, ticks: 5, piece: 9 }), "Blitz");
}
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
