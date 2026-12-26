// Bausteine für Angriffe: Jeder gibt eine fertige Beschreibung zurück, die man in `attacks` stellt. Alles, was dort steht (name, clip, ticks, cooldown,
// phase, where, weight, turn, start, at, tick, stop …), darf man überschreiben; `start`, `at`, `tick` und `stop` laufen zusätzlich zum Baustein.
// `lands`: der Tick des ersten Treffers, wenn nur die Bewegung ihn ankündigt und man ihm ausweichen soll (Biss, Hieb, Stoß): Dafür holt er gegen jemanden am anderen
// Ende eines Realms etwas langsamer aus (`slower` in core/boss.js). Wen es trifft: `foes.filter(stands(ort => …))`, damit zählt, wo jeder auf seinem Bild steht.
import { flat } from "../../core/vec.js";

/** Wie gern er den Angriff wählt: nur zwischen `near` und `far` Blöcken (waagerecht) und höchstens `angle` Grad neben seiner Blickrichtung. */
export const when = (w, { near = 0, far = Infinity, angle = 180, otherwise = 0 } = {}) => (boss, target, d, a) => (d >= near && d <= far && a <= angle ? w : otherwise);

const both = (a, b) => (a && b ? (...args) => (a(...args), b(...args)) : a ?? b);

/** Fügt den Baustein und die Wünsche des Bosses zusammen. */
export function attack(base, more = {}) {
  const out = { ...base, ...more };
  for (const step of ["start", "tick", "stop"]) out[step] = both(base[step], more[step]);
  if (base.at && more.at) {
    out.at = { ...base.at };
    for (const t in more.at) out.at[t] = both(base.at[t], more.at[t]);
  }
  return out;
}

/** Klang aus einer Liste [Name, Lautstärke, Tonhöhe] oder einer Funktion. */
export function noise(boss, sound, at = boss.pos) {
  if (!sound) return;
  if (typeof sound === "function") sound(boss, at);
  else boss.sound(sound[0], sound[1] ?? 2, sound[2] ?? 1, at);
}

/** Ein Punkt: "mouth", [x links, y oben, z vorn] am Körper oder eine Funktion (boss, target). */
export function spotOf(boss, at, target) {
  if (at === undefined || at === "mouth") return boss.mouth;
  return typeof at === "function" ? at(boss, target) : boss.point(...at);
}

/** Ein Wert je Phase, der letzte gilt weiter: `pause: phased([34, 54], [22, 42])`. */
export const phased = (...values) => boss => values[Math.min(boss.phase, values.length) - 1];
/** Zahl oder Funktion des Bosses (etwa mehr in späteren Phasen): `count: boss => boss.phase + 2`. */
export const amount = (value, boss) => (typeof value === "function" ? value(boss) : value);

export const byDistance = (list, at) => [...list].sort((a, b) => flat(a.location, at) - flat(b.location, at));
