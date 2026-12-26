// Was plastisch aus dem Boden bricht oder rollt: Felsspitzen, Eiskristalle, Eiskerker, Ranken, Flutwelle (SpellFxEntity in Java). Ein Wesen je Bild
// (kingdomsatwar:spell_fx, gebaut von tools/kaw/spells.py): Es erfährt einmal, was, wie groß, wie viele, wohin, wie lange und wie hoch der Boden an jeder
// Stelle liegt; alles Weitere rechnet das Gerät. Es lebt höchstens ein paar Sekunden, niemand kann es treffen, gespeichert wird es nie.
//
//   ring(dimension, at, { count: 12, far: 3.4, size: 0.7, ticks: 20, ground })          Felsspitzen im Kreis (count 1, far 0: eine einzelne)
//   row(dimension, at, yaw, { count: 12, step: 1.3, size: 1, ticks: 30, pace: 2, ground })        Felsspitzen in einer Reihe, alle `pace` Ticks die nächste
//   path(dimension, at, yaw, { count: 9, far: 10, size: 0.6, ticks: 18, ground })       Eiskristalle, die einer nach dem anderen davonlaufen
//   cage(dimension, at, { size: 1, ticks: 30 })          Eiskristalle rings um jemanden
//   roots(dimension, at, { size: 0.7, far: 0.6, ticks: 36 })       drei Ranken, die nach innen greifen
//   wave(dimension, at, yaw, { width: 6, far: 9, ticks: 17 })      Flutwelle, die `far` Blöcke weit rollt
//   hoop(dimension, at, r0, r1, { ticks: 12, tint, height: 0.9 })       Bebenring: eine niedrige, leuchtende Wand, die von `r0` nach `r1` läuft
//   single(dimension, at, "moon", { size: 1, ticks: 24 })          ein einzelnes Stück: spike, vine, moon (Mondkristalle), coral, fist, flower, cage, bars (eiserner
//                                                                 Käfig), web (Netz um jemanden), cog (Zahnrad; `fall`: stürzt aus so vielen Blöcken herab, in vier Ticks ist es unten)
//
// `ground(punkt)`: wie hoch dort der Boden liegt (oder nichts, wo keiner ist). Größen wie die Maßstäbe in Java, `yaw` wie die Drehung eines Wesens,
// `tint` (0xRRGGBB) tönt das Bild.
// Alle geben zurück, ob es zu sehen ist: Sind schon zu viele da oder ist das Land nicht geladen, zeichnet der Aufrufer besser Teilchen.
import { later } from "./time.js";
import { clamp } from "./vec.js";

const ID = "kingdomsatwar:spell_fx", FORM = { ring: 0, path: 1, cage: 2, roots: 3, wave: 4, moon: 5, coral: 6, fist: 7, flower: 8, spike: 9, vine: 10, row: 11, hoop: 12, web: 13, cog: 14, bars: 15 }, MOST = 32, RAD = Math.PI / 180;
/** Schwankung von Winkel (Grad) und Seite (Anteil des Abstands) – dieselben Zahlen wie in tools/kaw/spells.py. */
const jitter = i => 9 * Math.sin(i * 137 * RAD), aside = i => 0.25 * Math.sin((i * 97 + 40) * RAD);
let shown = 0;
/** So viele sind gerade zu sehen (für Proben). */
export const shapesShown = () => shown;

function show(dimension, at, form, ticks, values) {
  if (shown >= MOST) return false;
  let entity;
  try {
    entity = dimension.spawnEntity(ID, at);
  } catch {
    return false;                       // nicht geladen
  }
  // (zuerst sein Ende: Misslingt danach etwas, bleibt nichts stehen)
  shown++;
  later(ticks, () => {
    shown--;
    if (entity.isValid) entity.remove();
  }, "Zauberbild");
  entity.setProperty("kingdomsatwar:form", FORM[form]);
  for (const name in values) if (values[name] !== undefined) entity.setProperty(`kingdomsatwar:${name}`, values[name]);
  return true;
}

/** Die Höhen an den Stellen, gepackt: je drei Bit halbe Blöcke von −2 (auch: kein Boden) bis +1,5, sechs Stellen je Zahl. */
function heights(at, spots, ground) {
  const packed = [0, 0];
  spots.forEach((spot, i) => {
    const y = ground ? ground(spot) : at.y;
    packed[Math.floor(i / 6)] += (y === undefined ? 0 : clamp(Math.round((y - at.y) * 2) + 4, 0, 7)) * 8 ** (i % 6);
  });
  return { h0: packed[0], h1: packed[1] };
}

export function ring(dimension, at, { count = 8, far = 2.6, size = 0.6, ticks = 20, yaw = Math.random() * 360, tint, ground } = {}) {
  const spots = Array.from({ length: count }, (_, i) => {
    const a = (yaw + (i * 360) / count + jitter(i)) * RAD;
    return { x: at.x - Math.sin(a) * far, y: at.y, z: at.z + Math.cos(a) * far };
  });
  return show(dimension, at, "ring", ticks, { count, far, size, life: ticks, yaw, tint, ...heights(at, spots, ground) });
}

/** Mehr als zwölf Spitzen teilen sich auf mehrere Wesen auf. */
export function row(dimension, at, yaw, { count = 8, step = 1.3, size = 0.9, ticks = 24, pace = 0, tint, ground } = {}) {
  const a = yaw * RAD, spot = i => ({ x: at.x - Math.sin(a) * step * i, y: at.y, z: at.z + Math.cos(a) * step * i });
  const part = from => {
    const n = Math.min(12, count - from), here = spot(from);
    return show(dimension, here, "row", ticks + pace * n, { count: n, far: step, pace, size, life: ticks, yaw, tint, ...heights(here, Array.from({ length: n }, (_, i) => spot(from + i)), ground) });
  };
  for (let from = 12; from < count; from += 12) later(from * pace || 1, () => part(from), "Zauberbild");
  return part(0);
}

export function path(dimension, at, yaw, { count = 5, far = 8, size = 0.5, ticks = 18, ground } = {}) {
  const a = yaw * RAD, step = (far - 2.5) / Math.max(1, count - 1);
  const spots = Array.from({ length: count }, (_, i) => {
    const d = 2 + step * i, side = aside(i) * d;
    return { x: at.x - Math.sin(a) * d + Math.cos(a) * side, y: at.y, z: at.z + Math.cos(a) * d + Math.sin(a) * side };
  });
  // die hinteren stehen länger: Sie kamen auch später
  return show(dimension, at, "path", ticks + 2 * count, { count, far, size, life: ticks, yaw, ...heights(at, spots, ground) });
}

export const cage = (dimension, at, { size = 1, ticks = 30 } = {}) => show(dimension, at, "cage", ticks, { size, life: ticks, yaw: Math.random() * 360 });
export const roots = (dimension, at, { size = 0.7, far = 0.6, count = 3, ticks = 36, yaw = Math.random() * 360, tint } = {}) => show(dimension, at, "roots", ticks, { count, size, far, life: ticks, yaw, tint });
export const wave = (dimension, at, yaw, { width = 4, far = 7, ticks = 14 } = {}) => show(dimension, at, "wave", ticks, { size: width, far, life: ticks, yaw });
export const hoop = (dimension, at, r0, r1, { ticks = 12, tint, height = 0.9 } = {}) => show(dimension, at, "hoop", ticks, { size: r0, far: r1, life: ticks, yaw: 0, pace: height / 0.9, tint });
export function single(dimension, at, kind, { size = 1, ticks = 24, yaw, tint, fall } = {}) {
  return show(dimension, at, kind, ticks, { count: 1, size, life: ticks, yaw: yaw ?? Math.random() * 360, tint, pace: fall });
}
