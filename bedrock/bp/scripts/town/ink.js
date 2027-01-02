// Was der Bauplan und der Vermessungsstab in die Luft zeichnen, wie in Java (client/architect/ArchitectClient): durchgehende Linien, die sich zu ihm drehen, eine
// getönte Fläche am Boden, einen Pfeil auf die Tür zu und eine Beschriftung, die mit der Entfernung wächst. Nur der, der den Plan hält, sieht es.
import { MolangVariableMap } from "@minecraft/server";
import { rgb } from "../core/fx.js";
import { sign } from "./signs.js";

/** So oft (Ticks) wird gezeichnet, solange er hinsieht, und so lange lebt ein Strich: Kommt das nächste Bild auf einem Realm einmal später, flackert nichts. */
export const EVERY = 5;
const LIFE = 9;
export const GOLD = 0xf2c23a, BAD = 0xe0473a, GREEN = 0x5bd46c, BLUE = 0x56a9f2, LABEL = 0xffe9a8, WARN = 0xff8e80, PALE = 0xe8e0c8;
/** Für Proben: `ink(player, was, …)` hört mit. */
export const spy = {};

function draw(player, id, at, color, values) {
  const map = new MolangVariableMap();
  map.setColorRGB("variable.color", rgb(color));
  for (const name in values) typeof values[name] === "number" ? map.setFloat(`variable.${name}`, values[name]) : map.setVector3(`variable.${name}`, values[name]);
  try {
    player.spawnParticle(id, at, map);
  } catch {
    // nicht geladen
  }
}
/** Ein Strich von hier bis hier (das Teilchen der Warnlinien, boss/core/fx.js): innen hell, mit dunklem Saum. In Java ist er überall gleich viele Bildpunkte breit; hier misst
 *  er in Blöcken: je weiter weg sein nächster Punkt, desto breiter. */
export function stroke(player, from, to, color, alpha = 1) {
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, far = Math.hypot(dir.x, dir.y, dir.z);
  spy.ink?.(player, "stroke", from, to, color);
  if (far < 0.01) return;
  const p = player.getHeadLocation(), t = Math.max(0, Math.min(1, ((p.x - from.x) * dir.x + (p.y - from.y) * dir.y + (p.z - from.z) * dir.z) / (far * far)));
  const away = Math.hypot(from.x + dir.x * t - p.x, from.y + dir.y * t - p.y, from.z + dir.z * t - p.z);
  draw(player, "kingdomsatwar:boss_beam", from, color, { dir, tile: 1, n: 1, far, size: Math.min(0.2, Math.max(0.02, away * 0.005)), life: LIFE / 20, alpha });
}
/** Ein Kasten: alle zwölf Kanten. `low` und `high`: seine Ecken. */
export function frame(player, low, high, color, alpha = 1) {
  const corners = [[low.x, low.z], [high.x, low.z], [high.x, high.z], [low.x, high.z]];
  corners.forEach(([x, z], i) => {
    const [nx, nz] = corners[(i + 1) & 3];
    for (const y of [low.y, high.y]) stroke(player, { x, y, z }, { x: nx, y, z: nz }, color, alpha);
    stroke(player, { x, y: low.y, z }, { x, y: high.y, z }, color, alpha);
  });
}
/** Eine durchscheinende Fläche auf der Höhe `y`: Jedes Bild blendet auf und ab, zwei zusammen ergeben immer dasselbe. */
export function sheet(player, low, high, y, color, alpha) {
  spy.ink?.(player, "sheet", low, high, color);
  draw(player, "kingdomsatwar:plan_floor", { x: (low.x + high.x) / 2, y, z: (low.z + high.z) / 2 }, color, { wide: (high.x - low.x) / 2, deep: (high.z - low.z) / 2, life: 2 * EVERY / 20, alpha });
}
/** Ein Pfeil: Schaft und vier Striche der Spitze. */
export function arrow(player, from, to, color) {
  const far = Math.hypot(to.x - from.x, to.y - from.y, to.z - from.z) || 1, d = { x: (to.x - from.x) / far, y: (to.y - from.y) / far, z: (to.z - from.z) / far }, head = Math.min(0.6, far * 0.35), half = head * 0.6;
  const base = { x: to.x - d.x * head, y: to.y - d.y * head, z: to.z - d.z * head };
  stroke(player, from, to, color);
  for (const side of [-1, 1]) {
    stroke(player, to, { x: base.x - d.z * side * half, y: base.y, z: base.z + d.x * side * half }, color);
    stroke(player, to, { x: base.x, y: base.y + side * half, z: base.z }, color);
  }
}
/** So groß wie in Java wird eine Schrift hier mit dem Zweieinhalbfachen (dort ein Sechzehntel Block je Punkt, hier ein Vierzigstel). */
const LETTER = 2.5;
/** Eine Beschriftung ohne dunklen Grund, immer obenauf: Ab acht Blöcken wächst sie mit der Entfernung (höchstens sechsfach). Gibt zurück, um wie viel. */
export function label(player, name, at, text, color, scale) {
  const p = player.getHeadLocation(), grow = Math.min(6, Math.max(1, Math.hypot(at.x - p.x, at.y - p.y, at.z - p.z) / 8));
  spy.ink?.(player, "label", at, text, color);
  sign(`${name} ${player.id}`, { dimension: player.dimension, at }, text, { ticks: 3 * EVERY, high: 0, distance: 160, scale: scale * LETTER * grow, players: [player], color: { ...rgb(color), alpha: 1 }, bare: true });
  return grow;
}
