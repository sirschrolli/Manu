// Wo im Intro alle stehen, fliegen und versinken (wie `IntroFlight` in Java). Reine Rechnung: `stage` beschreibt den Schauplatz –
// { home, forward, right, center, hover, soldiers, ground: [6], angle } –, `t` ist die Zeit in Sekunden.
import * as T from "./times.js";

const { clamp, ease, easeOut, lerp, smooth, RING } = T;
export const RADIUS = 30, AHEAD = 42;
const FIRE = 0, LIGHTNING = 1, ICE = 3, WATER = 4, EARTH = 5;
export const indexOf = element => RING.indexOf(element);

export const plus = (a, b, k = 1) => ({ x: a.x + b.x * k, y: a.y + b.y * k, z: a.z + b.z * k });
export const minus = (a, b) => ({ x: a.x - b.x, y: a.y - b.y, z: a.z - b.z });
export const at = (p, y) => ({ x: p.x, y, z: p.z });
export const up = (p, y) => ({ x: p.x, y: p.y + y, z: p.z });
export const mix = (a, b, k) => ({ x: lerp(k, a.x, b.x), y: lerp(k, a.y, b.y), z: lerp(k, a.z, b.z) });
export const length = v => Math.hypot(v.x, v.y, v.z);
export const unit = v => {
  const l = length(v) || 1;
  return { x: v.x / l, y: v.y / l, z: v.z / l };
};
export const rotate = (v, degrees) => {
  const a = degrees * Math.PI / 180, c = Math.cos(a), s = Math.sin(a);
  return { x: v.x * c - v.z * s, y: v.y, z: v.x * s + v.z * c };
};
export const yawOf = v => Math.atan2(-v.x, v.z) * 180 / Math.PI;

/** Richtung zum Platz i im Sechseck: Pyrrhon steht auf der anderen Seite der Mitte. */
export const ringAngle = (stage, i) => stage.angle + i * Math.PI / 3;
export const dir = (stage, i) => ({ x: Math.cos(ringAngle(stage, i)), y: 0, z: Math.sin(ringAngle(stage, i)) });

const bezier = (a, b, c, u) => mix(mix(a, b, u), mix(b, c, u), u);

// ------------------------------------------------------------------------------------------------------------------ Nyxar
export const nyxarSeen = t => (t >= T.riseStart && t < T.seal + 0.05) || (t >= T.swallowStart && t < T.hopeStart);
export function nyxar(stage, t) {
  const { center, forward, right } = stage, top = stage.hover + 8;
  if (t >= T.warnStart) {
    // die Vision: Er schießt aus dem zerbrochenen Siegel empor, dem Betrachter entgegen
    const k = easeOut((t - T.swallowStart) / 1.2);
    return at(plus(center, forward, -6 * k), lerp(k, center.y - 24, center.y + 9));
  }
  let y;
  if (t < T.sinkStart) {
    const k = ease((t - T.riseStart - 0.6) / Math.max(1, T.riseEnd - 0.5 - T.riseStart - 0.6));
    y = lerp(k, center.y - 24, top) + Math.sin(t * 0.9) * 0.8 * k;
  } else {
    const k = clamp((t - T.sinkStart) / Math.max(0.5, T.seal - T.sinkStart));
    y = lerp(k * k, top, center.y - 28);
  }
  return at(plus(center, right, t >= T.sinkStart ? Math.sin(t * 7) * 0.6 : 0), y);
}
/** Aus der Säule steigt er halb abgewandt und wendet sich langsam um; in der Vision stürzt er dem Betrachter entgegen. */
export function nyxarYaw(stage, t) {
  const turn = t >= T.warnStart ? 0 : lerp(smooth((t - T.riseStart) / Math.max(3, T.arriveStart - T.riseStart)), 62, 34) + Math.sin(t * 0.7) * 6;
  return yawOf({ x: -stage.forward.x, y: 0, z: -stage.forward.z }) + turn;
}

// ------------------------------------------------------------------------------------------------------------------ Die sechs Drachen
const hoverSpot = (stage, i, t) => at(plus(stage.center, dir(stage, i), RADIUS), stage.hover + (i === WATER ? -4 : 0) + Math.sin(t * 0.8 + i * 1.1) * 0.7);

/** Terragon fliegt nicht: Er bricht aus dem Boden, steht im Sechseck und versinkt später wieder im Fels. */
function earth(stage, t) {
  const emerge = T.arrival(EARTH).from + 1, down = smooth((t - T.earthDive) / 1.7);
  if (t < emerge - 0.2 || down >= 1) return undefined;
  return up(stage.ground[EARTH], -15 * (1 - easeOut((t - emerge) / 2.4)) - 16 * down);
}

/** Der Flug durch die Mondnacht: Pyrrhon in weitem Bogen um die Mitte, hinter ihm links und rechts Voltarion und Glaciara. */
function ride(stage, i, t) {
  if (![FIRE, LIGHTNING, ICE].includes(i)) return undefined;
  const radius = i === FIRE ? 45 : i === LIGHTNING ? 57 : 34, angle = stage.angle - 1.9 + 0.34 * (t - T.FINALE) - (i === FIRE ? 0 : 0.42);
  return { x: stage.center.x + Math.cos(angle) * radius, y: stage.hover + (i === FIRE ? 3 : 8) + 1.6 * Math.sin(t * 0.9 + i), z: stage.center.z + Math.sin(angle) * radius };
}
/** Unter dem Titel ziehen drei Drachen über die Kamera und das Heer hinweg zum Horizont (nicht so weit wie in Java: Jenseits ist nichts geladen). */
function parade(stage, i, t) {
  if (![FIRE, LIGHTNING, ICE].includes(i)) return undefined;
  const u = t - T.TITLE - (i === FIRE ? 0.5 : i === LIGHTNING ? 0.9 : 1.5);
  if (u < -2.4) return undefined;
  const way = -22 + 19 * u - 0.55 * u * u, side = i === FIRE ? 3 : (i === LIGHTNING ? 1 : -1) * (24 + 3.6 * Math.max(0, u)), height = i === FIRE ? 34 : i === LIGHTNING ? 26 : 31;
  return up(plus(plus(stage.soldiers, stage.forward, way), stage.right, side), height + 0.9 * u + 1.4 * Math.sin(u * 0.8 + i));
}
/** Zum Schluss rauscht Pyrrhon von hinten über die Kamera und das Heer hinweg zum Horizont. */
function flyover(stage, t) {
  const u = t - T.flyover;
  return at(plus(plus(stage.soldiers, stage.forward, -12 + 27 * u), stage.right, 5 - 3 * u), Math.max(stage.soldiers.y + 24, stage.hover - 4) + u * u * 0.9);
}

/** Wo Drache i zur Zeit t ist – oder nichts, wenn er nicht zu sehen ist. `real`: die Zeit des Intros, `t`: die erzählte. */
export function dragon(stage, i, t, real = t) {
  const scene = T.sceneAt(real);
  if (scene) {
    if (scene.kind === "ride") return ride(stage, i, real);
    if (scene.kind === "morning") return parade(stage, i, real);
    if (scene.kind === "break") return undefined;
  } else if (t >= T.finalStart) return i === FIRE && t >= T.flyover - 2.2 && t < T.flyover + 4.2 ? flyover(stage, t) : undefined;
  if (t >= T.warnStart) return undefined;
  if (i === EARTH) return earth(stage, t);
  const { from, to } = T.arrival(i);
  if (t < from) return undefined;
  const spot = hoverSpot(stage, i, t);
  if (t < to) {
    const d = dir(stage, i);
    // aus großer Höhe herab (nicht von weit her: dort wäre die Welt nicht geladen)
    return bezier(at(plus(stage.center, d, 48), stage.hover + 58), at(plus(stage.center, rotate(d, 38), 44), stage.hover + 16), spot, easeOut((t - from) / (to - from)));
  }
  const wild = T.scatterAt(i);
  if (t < wild) return spot;
  // nach außen, dann im weiten Bogen herum (weiter hinaus dürfen sie nicht: dort wäre die Welt nicht geladen)
  const u = t - wild, radius = RADIUS + 23 * (1 - Math.exp(-(8 * u + 0.8 * u * u) / 23)), angle = ringAngle(stage, i) + 0.17 * u;
  const rise = Math.min(30, 3.4 * u) + (i === WATER ? -10 * Math.min(1, u / 4) : 0);
  return { x: stage.center.x + Math.cos(angle) * radius, y: stage.hover + rise + Math.sin(t * 0.8 + i) * 0.7, z: stage.center.z + Math.sin(angle) * radius };
}

/** Wohin Drache i gerade fliegt; kurz vor einem Bildwechsel (danach gibt es ihn nicht mehr) zählt, woher er kam. */
export function heading(stage, i, t, real, pos, span = 0.3) {
  const next = dragon(stage, i, t + span, real + span);
  if (next) return minus(next, pos);
  const before = dragon(stage, i, t - span, real - span);
  return before ? minus(pos, before) : dir(stage, i);
}

/** Blickrichtung von Drache i: beim Schweben und Schmieden zur Mitte, sonst in Flugrichtung. */
export function dragonYaw(stage, i, t, real, pos) {
  const inward = yawOf(minus(stage.center, pos));
  if (!T.sceneAt(real) || T.sceneAt(real).kind === "light") {
    if (i === EARTH) return t < T.scatterAt(i) ? inward : yawOf(dir(stage, i));
    if (t >= T.arrival(i).to && t < T.scatterAt(i)) return inward;
  }
  const yaw = yawOf(heading(stage, i, t, real, pos, 0.25));
  // weich zur Mitte wenden, kurz bevor er seinen Platz erreicht
  const settle = t < T.arrival(i).to ? smooth((t - (T.arrival(i).to - 1.2)) / 1.2) : 0;
  return settle > 0 ? yaw + ((((inward - yaw) % 360) + 540) % 360 - 180) * settle : yaw;
}

/** Das Herz eines Drachen (Ausgang der Strahlen, Ziel der Splitter); `height`: wie hoch er ist. */
export const chest = (pos, yaw, height) => {
  const a = yaw * Math.PI / 180;
  return { x: pos.x - Math.sin(a) * 2.5, y: pos.y + height * 0.55, z: pos.z + Math.cos(a) * 2.5 };
};

/** Fuß der Lichtsäule über dem fernen Nest j, fächerförmig am Horizont vor den Soldaten. */
export function pillar(stage, j) {
  const d = rotate(stage.forward, -52 + j * 20.8), spot = plus(stage.soldiers, d, 74 + (j % 2) * 9);
  return at(spot, stage.home.y - 12);
}
/** Vom Nest (Höhe der Säule) zu Platz i im Kreis. */
export const homecoming = (stage, i) => ({ from: at(pillar(stage, T.MONTAGE.indexOf(RING[i])), stage.hover + 10), to: up(plus(stage.center, dir(stage, i), 15.3), 0.6) });
