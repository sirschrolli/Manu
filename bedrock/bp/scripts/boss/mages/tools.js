// Handwerk der Erzmagier: wohin sie zielen, Warnkreise mit dem, was danach geschieht, Kraft sammeln.
import { flat, rand } from "../../core/vec.js";
import { fx, middle, unit, wallAt } from "../core/index.js";

export const TAU = Math.PI * 2;
export const ORDER = ["fire", "ice", "lightning", "nature", "earth", "water"];
/** Gesten der Java-Mod (gesture_1 … gesture_7), geliehen vom Spiegelbild. */
export const CLIP = { cast: "gesture_1", missiles: "gesture_2", ultimate: "gesture_3", shield: "gesture_4", summon: "gesture_5", awaken: "gesture_6", change: "gesture_7" };

/** Spitze des Stabs: rechte Hand, über dem Kopf. */
export const tip = boss => boss.point(-0.72, 2.75, 0.4);
/** Diese Künste steigert seine Kampfphase zweimal: in Java in der Kunst selbst und noch einmal beim Treffer (1,21-, 1,82- und 2,56-fach). */
export const twice = (boss, damage) => damage * boss.def.power(boss);
/** Schaden, den seine Kampfphase nicht noch einmal steigert (die Zauber haben eigene Stufen). */
export const plain = (boss, damage) => damage / boss.power;
/** Zauberstufe 1 bis 3 (gleich seiner Phase): 1 / 1,35 / 1,7. */
export const rank = boss => [1, 1.35, 1.7][boss.phase - 1] ?? 1.7;
export const wide = boss => 1 + 0.15 * (boss.phase - 1);

/** Gegner im Saal, das Ziel zuerst, höchstens `most`. */
export const victims = (boss, target, most) => [target, ...boss.foes.all().filter(e => e.id !== target.id)].slice(0, most);
export const anyone = boss => {
  const foes = boss.foes.all();
  return foes[Math.floor(Math.random() * foes.length)];
};
/** Wo das Wesen in `ticks` Ticks steht, auf dem Boden; `scatter`: Streuung in Blöcken. */
export function lead(boss, e, ticks = 0, scatter = 0) {
  const l = e.location, v = e.getVelocity();
  return boss.ground({ x: l.x + v.x * ticks + rand(-0.5, 0.5) * scatter, y: l.y, z: l.z + v.z * ticks + rand(-0.5, 0.5) * scatter }, 1.5, 8);
}
/** Ein Platz `far` Blöcke neben einem Wesen. */
export function beside(boss, e, far) {
  const a = rand(0, TAU), l = e.location;
  return boss.ground({ x: l.x + Math.cos(a) * far, y: l.y, z: l.z + Math.sin(a) * far }, 1.5, 8);
}
/** Waagerechte Richtung zum Ziel (Länge 1). */
export const toward = (boss, e) => unit({ x: e.location.x - boss.pos.x, y: 0, z: e.location.z - boss.pos.z }, boss.forward);
/** Wer an einem Einschlag steht: höchstens einen Block darunter und `tall` darüber. */
export const standing = (boss, at, radius, tall) => boss.around(at, radius, tall + 1).filter(e => e.location.y > at.y - 1 && e.location.y < at.y + tall);

/** Ein Kreis füllt sich `ticks` lang, dann geschieht `land(ort)`. */
export function mark(boss, at, radius, ticks, land) {
  fx.circle(boss.dimension, at, radius, ticks, { color: boss.color });
  boss.after(ticks, () => boss.fighting && land(at));
}
/** Kraft sammeln: Funken wirbeln um den erhobenen Stab. */
export function gather(boss, t, sprite = boss.def.element) {
  if (t % 3) return;
  const at = tip(boss);
  fx.ring(boss.dimension, "glow", at, 0.65, { n: 6, spin: 420, ticks: 7, size: 0.22, color: boss.color });
  fx.burst(boss.dimension, sprite, at, { n: 4, radius: 0.9, speed: -1.6, size: 0.26, ticks: 9 });
}
/** Von wo ein Geschoss auf `at` herabstürzt: `up` Blöcke darüber, unter einem Dach knapp darunter. */
export function above(boss, at, up, sway = 0) {
  const want = { x: at.x + rand(-1, 1) * sway, y: at.y + up, z: at.z + rand(-1, 1) * sway }, start = { ...at, y: at.y + 0.6 };
  const d = unit({ x: want.x - start.x, y: want.y - start.y, z: want.z - start.z }), wall = wallAt(boss.dimension, start, d, up);
  if (wall === undefined) return want;
  const far = Math.max(2.4, wall - 1.2);
  return { x: start.x + d.x * far, y: start.y + d.y * far, z: start.z + d.z * far };
}
export const down = (from, to) => ({ x: to.x - from.x, y: to.y - from.y, z: to.z - from.z });

export const eyes = boss => ({ ...boss.pos, y: boss.pos.y + boss.body.eye });
/** Ein Zeichen am Boden, das dem Ziel `ticks` lang folgt: Gezielt wird (wie in Java) erst im Augenblick des Zaubers. `draw(n)` zeichnet es für die nächsten n Ticks. */
export const follow = (boss, target, ticks, draw) => boss.during(ticks, i => void (i % 3 === 0 && boss.fighting && target.isValid && draw(Math.min(4, ticks - i))));
/** Zeigt den Kegel, in den sein Zauber gleich fährt. */
export function announce(boss, target, reach, cos, ticks) {
  follow(boss, target, ticks, n => {
    const d = down(eyes(boss), middle(target));
    fx.fan(boss.dimension, boss.ground(boss.pos, 1, 5), unit({ x: d.x, y: 0, z: d.z }, boss.forward), Math.acos(cos) * 180 / Math.PI, reach, n, { color: boss.color });
  });
}
/** Alle in einem Kegel vor ihm auf das Ziel zu; `cos`: wie eng. */
export function ahead(boss, target, reach, cos) {
  const from = eyes(boss), d = unit(down(from, middle(target)), boss.forward);
  return { from, dir: d, foes: boss.cone(from, d, reach, Math.acos(cos) * 180 / Math.PI) };
}
export const nearest = (list, at) => [...list].sort((a, b) => flat(a.location, at) - flat(b.location, at));
