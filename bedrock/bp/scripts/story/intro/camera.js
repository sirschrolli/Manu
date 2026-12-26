// Die Kamera des Intros (wie die „Shots“ in `IntroFlight`): Zu jeder Zeit ein Standort, ein Blickziel und ob hier hart geschnitten wird.
import * as P from "./paths.js";
import * as T from "./times.js";

const { at, chest, dir, dragon, heading, mix, plus, unit, up } = P;
const { clamp, lerp, smooth } = T;
const FIRE = 0, EARTH = 5, HEIGHT = 9;

const blend = (a, b, k) => (k <= 0 ? a : k >= 1 ? b : { eye: mix(a.eye, b.eye, k), target: mix(a.target, b.target, k) });
const around = (stage, angle, radius, y) => ({ x: stage.center.x + Math.cos(angle) * radius, y, z: stage.center.z + Math.sin(angle) * radius });
const back = stage => Math.atan2(-stage.forward.z, -stage.forward.x);
const rad = degrees => degrees * Math.PI / 180;
/** Ein Ort relativ zur Mitte (oder zum Heer): nach vorn, nach rechts, nach oben. */
const spot = (stage, from, ahead, right, height) => up(plus(plus(from, stage.forward, ahead), stage.right, right), height);

/** Ein ruhiger Morgen: hoch über dem Land, der Blick wandert vom Horizont langsam herab. */
function dawn(s, t) {
  const k = smooth(t / Math.max(3, T.riseStart + 1)), rise = s.hover - s.center.y;
  return { eye: spot(s, s.center, -lerp(k, 96, 78), lerp(k, -26, -10), lerp(k, rise + 14, rise * 0.7 + 4)), target: spot(s, s.center, lerp(k, 120, 0), 0, lerp(k, rise * 1.1, 5)) };
}
/** Die Dunkelheit steigt: auf die Säule zu, bis Nyxar das Bild beherrscht. */
function dark(s, t) {
  const k = smooth((t - T.riseStart) / Math.max(3, T.arriveStart + 0.6 - T.riseStart)), rise = s.hover - s.center.y;
  return { eye: spot(s, s.center, -lerp(k, 74, 33), lerp(k, -6, 9), lerp(k, 9, 13)), target: up(s.center, lerp(smooth((t - T.riseStart) / Math.max(2.5, T.riseEnd - T.riseStart)), 8, rise * 0.95)) };
}
/** Die Drachen kommen: weit und hoch, das ganze Sechseck im Bild. */
function wide(s, t) {
  const rise = s.hover - s.center.y;
  return { eye: spot(s, s.center, -(84 - (t - T.arriveStart) * 0.6), 26, rise + 22), target: up(s.center, rise - 5) };
}
/** Das Siegel wird geschmiedet: langsam um die Mitte herum, der Blick folgt der Lichtkugel nach unten. */
function orbit(s, t) {
  const k = smooth((t - T.beamStart) / Math.max(1, T.seal + 0.5 - T.beamStart)), rise = s.hover - s.center.y;
  const eye = around(s, back(s) + rad(lerp(k, 22, 62)), lerp(k, 72, 58), s.center.y + lerp(k, rise + 14, rise * 0.55));
  const focus = P.nyxarSeen(t) ? P.nyxar(s, t).y + 3 : s.center.y + 4;
  return { eye, target: at(s.center, Math.max(s.center.y + 3, focus)) };
}
/** Das Siegel am Boden und die sechs Splitter, die aus ihm in die Herzen der Drachen fliegen: schräg von oben. */
function glyph(s, t) {
  const rise = s.hover - s.center.y, k = smooth((t - T.seal) / Math.max(1, T.closeUp - T.seal));
  return { eye: spot(s, s.center, -lerp(k, 46, 40), lerp(k, 18, 10), rise + lerp(k, 24, 30)), target: up(s.center, rise * lerp(k, 0.15, 0.4)) };
}
/** Pyrrhon aus der Nähe: Der Splitter leuchtet in seinem Herzen. */
function heart(s, t) {
  const pos = dragon(s, FIRE, Math.min(t, T.scatter));
  if (!pos) return wide(s, t);
  const inward = { x: -dir(s, FIRE).x, y: 0, z: -dir(s, FIRE).z }, side = { x: -inward.z, y: 0, z: inward.x }, c = chest(pos, P.yawOf(inward), HEIGHT);
  return { eye: up(plus(plus(c, inward, 19 - (t - T.closeUp) * 0.8), side, 9), 2.5), target: up(c, 1) };
}
/** Verfolgung eines Drachen von hinten und der Seite. */
function chase(s, i, t, side, far, height) {
  const pos = dragon(s, i, t);
  if (!pos) return wide(s, t);
  const way = heading(s, i, t, t, pos), f = Math.hypot(way.x, way.z) < 1e-3 ? dir(s, i) : unit({ x: way.x, y: 0, z: way.z });
  return { eye: up(plus(plus(pos, f, -far), { x: -f.z, y: 0, z: f.x }, side * far * 0.45), height), target: up(plus(pos, f, 6), 3) };
}
/** Die schnellen Schnitte: jeder Drache in seinem Element. */
function montage(s, j, t) {
  const i = P.indexOf(T.MONTAGE[j]);
  if (i === EARTH) {
    // Terragon versinkt im Fels: Blick von schräg unten über den Boden
    const g = s.ground[EARTH], out = dir(s, EARTH);
    return { eye: up(plus(plus(g, out, -17), { x: -out.z, y: 0, z: out.x }, 9), 3.5), target: up(g, 4) };
  }
  return chase(s, i, t, j % 2 ? -1 : 1, 20 - (t - T.CUTS[1 + j]) * 1.5, 4 + (j % 3));
}
/** Das zerfallende Siegel: tief um den Kreis herum, immer näher – bis Nyxar daraus hervorbricht. */
function crack(s, t) {
  const k = smooth((t - T.warnStart) / Math.max(1, T.swallowStart - T.warnStart)), recoil = smooth((t - T.swallowStart) / 0.7);
  return { eye: around(s, back(s) + rad(lerp(k, 28, 0)), lerp(k, 31, 25) + 21 * recoil, s.center.y + lerp(k, 20, 13) + 3 * recoil), target: up(s.center, lerp(recoil, 0.5, 19)) };
}
/** Hoffnung: aus der Höhe zum Horizont, wo über jedem Nest eine Lichtsäule steht. */
function horizon(s, t) {
  return { eye: at(plus(s.soldiers, s.forward, -(26 - (t - T.hopeStart) * 1.2)), s.hover + 6), target: at(plus(s.soldiers, s.forward, 90), s.center.y + (s.hover - s.center.y) * 0.9) };
}
/** Die Lichter sammeln sich im Kreis, das Tor öffnet sich: schräg von oben hinab und darauf zu. */
function gate(s, t) {
  const rise = s.hover - s.center.y, k = smooth((t - T.returnStart) / Math.max(2, T.homeStart - T.returnStart));
  return { eye: spot(s, s.center, -lerp(k, 48, 26), lerp(k, 8, 0), lerp(k, rise + 16, 17)), target: up(s.center, lerp(k, 6, 3)) };
}
/** Das Heer: auf Augenhöhe an seinen Gesichtern entlang, hinter ihm am Horizont die Lichtsäulen; dann salutiert es. */
function army(s, t) {
  const k = smooth((t - T.homeStart) / Math.max(2.5, T.finalStart - T.homeStart));
  return { eye: spot(s, s.soldiers, -lerp(k, 7.4, 9.6), lerp(k, -2.8, 1.6), lerp(k, 2.3, 3)), target: spot(s, s.soldiers, -1, 0, lerp(k, 1.4, 2.2)), low: true };
}
/** Die Kamera steigt über das Heer auf, der Blick geht über das Land zu den Lichtsäulen. */
function rise(s, t) {
  const u = t - T.finalStart;
  return { eye: spot(s, s.soldiers, -(9.6 + u * 0.9), 1.6, 3 + u * u * 0.42 + u * 0.9), target: mix(up(s.soldiers, 2.2), spot(s, s.soldiers, 90, 0, 26), smooth(u / 3.8)), low: true };
}
/** Der Flug durch die Nacht: dicht hinter Pyrrhon her, dann an seiner Seite entlang nach vorn, bis man ihm ins Gesicht sieht. */
function night(s, t, scene) {
  const pos = dragon(s, FIRE, t, t);
  if (!pos) return rise(s, t);
  const way = heading(s, FIRE, t, t, pos), f = unit({ x: way.x, y: 0, z: way.z }), out = unit({ x: pos.x - s.center.x, y: 0, z: pos.z - s.center.z });
  const k = smooth((clamp((t - scene.from) / (scene.to - scene.from)) - 0.12) / 0.88);
  return { eye: up(plus(plus(pos, f, -lerp(k, 23, -15)), out, lerp(k, 5, 17) + 5 * Math.sin(k * Math.PI)), lerp(k, 7, -1.5)), target: up(plus(pos, f, lerp(k, 9, 0)), lerp(k, 3, 4)) };
}
/** Der Morgen: hinter dem jubelnden Heer im Morgenlicht; die Kamera steigt weit über das Land, der Titel. */
function morning(s, t, scene) {
  const u = t - scene.from, k = smooth((u - 0.8) / 10);
  return { eye: spot(s, s.soldiers, -(8 + 20 * k + 0.4 * u), lerp(k, -2.6, 3), 1.9 + 27 * k + 0.12 * u), target: mix(up(s.soldiers, 2.2), spot(s, s.soldiers, 90, 0, 26), smooth((u - 1.4) / 6.5)), low: true };
}

/** Abschnitt und Bild zur Zeit t: { segment, eye, target, low } – wechselt der Abschnitt zu einem aus `CUT`, wird hart geschnitten. */
export function shot(s, t) {
  const scene = T.sceneAt(t);
  if (scene) {
    const segment = 20 + T.SCENES.indexOf(scene);
    if (scene.kind === "ride") return { segment, ...night(s, t, scene) };
    if (scene.kind === "break") return { segment, ...crack(s, T.storyTime(t)) };
    if (scene.kind === "light") return { segment, ...orbit(s, T.storyTime(t)) };
    return { segment, ...morning(s, t, scene) };
  }
  if (t < T.arriveStart + 0.6) return { segment: 0, ...blend(dawn(s, t), dark(s, t), smooth((t - T.riseStart + 0.6) / 3)) };
  if (t < T.beamStart) return { segment: 1, ...blend(dark(s, t), wide(s, t), smooth((t - T.arriveStart - 0.6) / 3.2)) };
  if (t < T.seal + 0.5) return { segment: 2, ...blend(wide(s, t), orbit(s, t), smooth((t - T.beamStart) / 2.2)) };
  if (t < T.closeUp) return { segment: 2, ...blend(orbit(s, t), glyph(s, t), smooth((t - T.seal - 0.5) / 1.6)) };
  if (t < T.scatter) return { segment: 3, ...heart(s, t) };
  if (t < T.montageStart) return { segment: 4, ...blend(heart(s, t), chase(s, FIRE, t, 1, 22, 6), smooth((t - T.scatter) / 1.4)) };
  if (t < T.montageEnd) return { segment: 5 + T.montageIndex(t), ...montage(s, T.montageIndex(t), t) };
  if (t < T.hopeStart) return { segment: 11, ...crack(s, t) };
  if (t < T.homeStart) return { segment: 12, ...blend(horizon(s, t), gate(s, t), smooth((t - T.returnStart + 0.2) / 2.4)) };
  if (t < T.finalStart) return { segment: 13, ...army(s, t) };
  return { segment: 14, ...rise(s, t) };
}
export const isCut = (before, now) => before !== now && (now === 3 || (now >= 5 && now !== 14));
