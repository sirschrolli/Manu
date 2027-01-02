// Der Ablauf des Intros in Sekunden, genau wie in der Java-Mod (`IntroFlight`): Alles richtet sich nach den zehn Zeilen des Erzählers.
import { STORY } from "../../data/story.js";

const { length = 134.3, title = 123.3, lines = [], finale } = STORY.intro ?? {};
export const LENGTH = length, TITLE = title;
/** Zeilen: [Beginn, Ende] */
export const LINES = lines.map(([start, duration]) => [start, start + duration]);
const l = i => LINES[i]?.[0] ?? 0, e = i => LINES[i]?.[1] ?? 0;
const max = Math.max, min = Math.min;

/** Die Drachen im Sechseck (Gegensätze liegen einander gegenüber) – und in der Reihenfolge der schnellen Schnitte und der Lichtsäulen. */
export const RING = ["fire", "lightning", "nature", "ice", "water", "earth"];
export const MONTAGE = ["fire", "ice", "lightning", "nature", "earth", "water"];
export const HEARTBEATS = 4;

// 1 „… gab es das Licht … und den Schatten“ – beim letzten Wort bebt die Erde; 2 Nyxar bricht hervor, Wälder verdorren
export const riseStart = max(0.8, e(0) - 1.1);
export const riseEnd = l(1) + max(2.5, (e(1) - l(1)) * 0.42);
export const spreadStart = l(1) + (e(1) - l(1)) * 0.42;
// 3 Sechs Drachen kommen, während ihre Elemente genannt werden; „Also sperrten sie ihn ein“
export const arriveStart = l(2) - 1.4;
export const arriveEnd = max(l(2) + (e(2) - l(2)) * 0.72, arriveStart + 5);
export const beamStart = max(e(2) - 1.9, arriveEnd);
export const sinkStart = beamStart + 1.5;
// 4 Sie schmieden das Siegel und teilen es in sechs Splitter
export const seal = max(l(3) + 1.2, sinkStart + 2.4);
export const shardStart = seal + 1.2;
export const shardEnd = max(e(3) + 0.2, shardStart + 3.2);
// 5 Schatten sickern in ihre Herzen; „… machte aus Hütern Bestien“ – dann (ohne Worte) die schnellen Schnitte
export const corruptStart = max(l(4) + 0.8, shardEnd);
export const scatter = max(e(4) - 1.8, corruptStart + 2);
export const montageStart = max(e(4) + 0.2, scatter + 1.6);
export const montageEnd = max(l(5) - 0.2, montageStart + 2.7);
// 6 Das Siegel zerfällt; „… verschlingt die Schattenwelt alles“
export const warnStart = montageEnd;
export const swallowStart = max(l(5) + (e(5) - l(5)) * 0.58, warnStart + 2.5);
export const swallowEnd = swallowStart + 2.3;
// 7 Der Weg: Befreie die Drachen – bring die Splitter in den Kreis – öffne das Tor
export const hopeStart = max(min(l(6) - 0.3, swallowEnd + 1.1), swallowEnd + 0.4);
const way = max(6, e(6) - l(6));
export const returnStart = l(6) + way * 0.32;
export const gateStart = max(l(6) + way * 0.62, returnStart + 2.6);
// 8 Das Königreich und sein Heer
export const homeStart = max(l(7) - 0.4, gateStart + 2);
export const salute = homeStart + max(2, (e(7) - homeStart) * 0.62);
// 9 „Dies ist dein Königreich“ und 10 „Und dies ist dein Krieg“
export const finalStart = l(8) - 0.4;
export const flyover = l(9) + 0.2;
const shot = (montageEnd - montageStart) / 6;
// erst sieht man von oben alle sechs Splitter aus dem Siegel aufsteigen, dann Pyrrhon aus der Nähe
export const closeUp = min(max(shardStart + 2.8, e(3) - 1.4), corruptStart - 0.2);
/** Hier wird hart geschnitten. */
export const CUTS = [closeUp, ...Array.from({ length: 6 }, (_, j) => montageStart + j * shot), warnStart, homeStart];

// ------------------------------------------------------------------------------------------------------------------ Die Schlussbilder, auf den Takt
/** { kind, from, to, hit } in Sekunden */
export const SCENES = (finale?.scenes ?? []).map(({ scene, bar, hit }, i, all) => ({
  kind: scene, from: finale.start + bar * finale.bar, to: i + 1 < all.length ? finale.start + all[i + 1].bar * finale.bar : title, hit: hit === undefined ? undefined : finale.start + hit * finale.bar,
}));
export const FINALE = SCENES[0]?.from ?? Infinity;
export function sceneAt(t) {
  let found;
  for (const scene of SCENES) if (t >= scene.from) found = scene;
  return found;
}

export const clamp = (v, low = 0, high = 1) => Math.max(low, Math.min(high, v));
export const lerp = (k, a, b) => a + (b - a) * k;
export const smooth = v => {
  const k = clamp(v);
  return k * k * (3 - 2 * k);
};
export const ease = smooth;
export const easeOut = v => 1 - (1 - clamp(v)) ** 3;

/**
 * Welche Stelle der Geschichte man gerade sieht. Meist die, die eben erzählt wird; zum Schluss kehren zwei Augenblicke wieder: das Siegel, das
 * zerbricht, und das Licht, das Nyxar bannt.
 */
export function storyTime(t) {
  const scene = sceneAt(t);
  if (!scene) return t;
  const before = scene.hit === undefined ? 0 : clamp((t - scene.from) / max(0.1, scene.hit - scene.from));
  if (scene.kind === "break") return t < scene.hit ? lerp(before, warnStart, swallowStart) : swallowStart + 2.5 * (t - scene.hit) / max(0.1, scene.to - scene.hit);
  if (scene.kind === "light") return t < scene.hit ? lerp(before, beamStart + 0.7, seal) : seal + (t - scene.hit);
  return t;
}

export const arrival = i => ({ from: arriveStart + 0.45 * i, to: arriveEnd - 0.25 * (5 - i) });
export const scatterAt = i => scatter + 0.3 * i;
/** Wann Terragon im Schnitt „tief im Fels“ versinkt. */
export const earthDive = CUTS[5] + 0.15;
export const shardLaunch = i => shardStart + 0.25 * i, shardArrival = i => shardLaunch(i) + 1.9;
export const returnLaunch = i => returnStart + 0.16 * i, returnArrival = i => returnLaunch(i) + 2;
export const heartbeat = k => warnStart + 0.35 + [0, 0.36, 0.64, 0.86][k % 4] * max(2, swallowStart - warnStart - 0.5);
export const montageIndex = t => (t < montageStart || t >= montageEnd ? -1 : Math.min(5, Math.floor((t - montageStart) / shot)));
/** Wie weit die Dunkelheit schon in die Herzen gesickert ist (0..1). */
export const corruption = t => smooth((t - corruptStart) / max(1, scatter - corruptStart));
