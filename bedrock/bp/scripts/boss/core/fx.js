// Was man von den Künsten der Bosse sieht und hört. Ein Aufruf zeichnet eine ganze Form (Welle, Kreis, Wirbel, Strahl) – sparsam genug für ein
// Handy. Die Teilchen und Bilder macht tools/kaw/bossart.py; Klänge heißen wie in Java („kingdomsatwar:entity.fire_dragon.roar“,
// „GENERIC_EXPLODE“).
//
//   burst(dim, "flame", at, { n: 20, radius: 1, speed: 4 })          Wolke
//   spray(dim, "flame", from, dir, { speed: 18, spread: 2 })          Odem
//   ring / disc / sector / column / helix / line                      Formen aus Funken
//   circle(dim, at, radius, ticks, { color })                         Warnkreis: füllt sich, bis es einschlägt
//   wave(dim, at, r0, r1, ticks, { color, sprite })                   Ring, der über den Boden läuft
//   stand(dim, "spike", at, { width, height, ticks })                 Säule, Felsspitze, Eiskristall, Ranke, Faust
//   bolt(dim, at, color)                                              Blitz vom Himmel (nur zu sehen)
//   lance(dim, at, dir, speed, { color, size })                       Lanze aus Licht, die in dieser Richtung fliegt
//
// Wer mitten im Einschlag steht, soll noch etwas sehen: Nah an der Kamera werden Funken von selbst kleiner und stehende Bilder durchsichtig (bossart.py), und
// die Wolke einer Explosion bekommt nicht zu sehen, wer in ihr steht (`blast`).
import { CameraShakeType, MolangVariableMap } from "@minecraft/server";
import { everyoneIn } from "../../core/everyone.js";
import { particleRoom, sound as playSound } from "../../core/fx.js";
import { dist } from "../../core/vec.js";

/** Reihen und Felder der Bilder (wie in tools/kaw/bossart.py). */
export const SPRITES = ["flame", "frost", "spark", "spore", "dust", "water", "shadow", "smoke", "fire", "glow", "cloud", "leaf", "snow", "star", "drop", "pixel"];
export const SHAPES = ["ring", "fill", "glow", "swirl", "wave", "cracks", "circle", "disk", "pillar", "bolt", "bolt2", "spike", "crystal", "vine", "fist", "coral"];
/** Farben der Elemente (wie DragonType und FuryElement). */
export const COLORS = {
  fire: 0xff6a1a, ice: 0x9fe8ff, lightning: 0xffe45a, nature: 0x7fe05a, earth: 0xc8a070, water: 0x4fd0f0, shadow: 0x7a3ac8, light: 0xffe9a0, sound: 0x40e0d0, void: 0xc060ff,
  poison: 0x8fd04f, steel: 0xd0d8e4, wind: 0xd8f4ff,
};
/** Welche Funken zu einem Element gehören: [Bild, Farbe, leuchtet]. */
export const SPARKS = {
  fire: ["flame", 0xffffff, true], ice: ["frost", 0xffffff], lightning: ["spark", 0xffffff, true], nature: ["spore", 0xffffff], earth: ["dust", 0xffffff], water: ["water", 0xffffff],
  shadow: ["shadow", 0xffffff], light: ["star", 0xffe9a0, true], sound: ["glow", 0x40e0d0, true], void: ["glow", 0xc060ff, true], poison: ["cloud", 0x8fd04f], steel: ["star", 0xe8f0ff, true],
  wind: ["cloud", 0xf0fbff],
};

const rgb = new Map();
function tint(color) {
  let found = rgb.get(color);
  if (!found) rgb.set(color, (found = { red: ((color >> 16) & 255) / 255, green: ((color >> 8) & 255) / 255, blue: (color & 255) / 255 }));
  return found;
}

/** Je Teilchen ein Satz Werte, der bleibt: Nur was sich geändert hat, wird dem Spiel neu gesagt (sonst kostete jedes Bild ein Dutzend Fragen ans Spiel). */
const sets = new Map();
function mapOf(id, color, values) {
  let known = sets.get(id);
  if (!known) sets.set(id, (known = { map: new MolangVariableMap(), color: undefined, values: {} }));
  const { map, values: last } = known;
  if (known.color !== color) {
    map.setColorRGB("variable.color", tint(color));
    known.color = color;
  }
  for (const name in values) {
    if (last[name] === values[name]) continue;
    map.setFloat(`variable.${name}`, values[name]);
    last[name] = values[name];
  }
  return map;
}

/** Weitere Bilder: Name -> [Anfang der Teilchen, Feld]. `defineShapes("hueter", ["web", …])` nimmt kingdomsatwar:hueter_flat und …_stand (je 4 × 4 Felder). */
const more = new Map();
export const defineShapes = (set, names) => names.forEach((name, tile) => more.set(name, [set, tile]));
defineShapes("wacht", ["seal"]);                            // das Siegel der Himmelswacht (liegend, leuchtend)
const shapeOf = name => more.get(name) ?? ["boss", SHAPES.indexOf(name)];

function spawn(dimension, effect, at, color, values, dir, set = "boss") {
  if (values.n === 0) return;
  try {
    const map = mapOf(`${set}_${effect}`, color, values);
    if (dir) map.setVector3("variable.dir", dir);
    dimension.spawnParticle(`kingdomsatwar:${set}_${effect}`, at, map);
  } catch {
    // nicht geladen
  }
}

/** Ein Funkenbild: Name („flame“) oder Element („fire“) -> [Reihe, Farbe, Endung]. */
function look(sprite, color, glow) {
  const own = SPARKS[sprite];
  const row = SPRITES.indexOf(own ? own[0] : sprite);
  return [row < 0 ? 9 : row, color ?? (own ? own[1] : 0xffffff), (glow ?? (own ? own[2] : sprite === "glow" || sprite === "spark" || sprite === "star")) ? "_glow" : ""];
}

/** Höchstens 90 Funken auf einmal, und so viele, wie die Spieler in der Nähe sehen wollen und ihre Geräte vertragen (core/fx.js zählt mit, was schon fliegt; diese leben `ticks`
 *  Ticks). Linien und Kreisausschnitte (`sign`) zeigen Gefahr: ein Drittel bleibt immer. */
const few = (n, dimension, at, ticks, sign = false) => particleRoom(dimension, at, Math.min(90, n), ticks / 20, sign);

export function burst(dimension, sprite, at, { n = 16, radius = 0.6, speed = 2, size = 0.3, ticks = 16, lift = 0, drag = 1.2, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow);
  spawn(dimension, "burst" + end, at, tone, { row, n: few(n, dimension, at, ticks), radius, speed, size, life: ticks / 20, lift, drag });
}

/** `dir`: Richtung (Länge 1), `speed`: Blöcke je Sekunde, `spread`: Streuung in Blöcken je Sekunde. */
export function spray(dimension, sprite, at, dir, { n = 8, speed = 16, spread = 2.5, size = 0.45, ticks = 18, lift = 0, drag = 0.6, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow);
  spawn(dimension, "spray" + end, at, tone, { row, n: few(n, dimension, at, ticks), spread, size, life: ticks / 20, lift, drag }, { x: dir.x * speed, y: dir.y * speed, z: dir.z * speed });
}

function round(dimension, sprite, at, { n, r0, r1 = r0, grow = 0, a0 = 0, span = 360, spin = 0, height = 0.1, up = 0, size = 0.28, ticks = 12, color, glow }) {
  const [row, tone, end] = look(sprite, color, glow);
  spawn(dimension, "ring" + end, at, tone, { row, n: few(n, dimension, at, ticks, span < 360), r0, r1, grow, a0, span, spin, height, up, size, life: ticks / 20 });
}

/** Ring aus Funken; `grow` Blöcke je Sekunde nach außen, `up` nach oben. */
export const ring = (dimension, sprite, at, radius, { n = radius * 6 + 6, ...more } = {}) => round(dimension, sprite, at, { n, r0: radius, ...more });
/** Gefüllte Scheibe. */
export const disc = (dimension, sprite, at, radius, { n = radius * radius * 1.6 + 4, ...more } = {}) => round(dimension, sprite, at, { n, r0: 0, r1: radius, ...more });
/** Kreisausschnitt: Winkel wie Math.atan2(z, x), im Bogenmaß. */
export const sector = (dimension, sprite, at, from, to, r0, r1, { n = 18, ...more } = {}) =>
  round(dimension, sprite, at, { n, r0, r1, a0: from * 180 / Math.PI, span: (to - from) * 180 / Math.PI, ...more });
/** Säule aus aufsteigenden Funken. */
export const column = (dimension, sprite, at, radius, height, { n = 22, up = 3, ...more } = {}) => round(dimension, sprite, at, { n, r0: 0, r1: radius, height, up, ...more });

/** Schraube aus drei Armen (Wirbelsturm): unten r0, oben r1. */
export function helix(dimension, sprite, at, { height = 8, r0 = 0.4, r1 = 2.4, turns = 1.7, spin = 500, angle = 0, n = 36, size = 0.35, ticks = 6, up = 0, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow);
  spawn(dimension, "helix" + end, at, tone, { row, n: few(n, dimension, at, ticks), r0, r1, turns, spin, a0: angle * 180 / Math.PI, height, up, size, life: ticks / 20 });
}

/** Funken entlang der Strecke. */
export function line(dimension, sprite, from, to, { n, spread = 0.15, size = 0.25, ticks = 8, up = 0, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow);
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  spawn(dimension, "line" + end, from, tone, { row, n: few(n ?? dist(from, to) * 2.5, dimension, from, ticks, true), spread, size, up, life: ticks / 20 }, dir);
}

/** Liegendes Bild am Boden (SHAPES): Halbmesser von r0 nach r1. */
export function flat(dimension, shape, at, r0, r1, ticks, { color = 0xffffff, alpha = 0.9, spin = 0, angle = 0, sink = 0.2, glow = true } = {}) {
  const [set, tile] = shapeOf(shape);
  spawn(dimension, glow ? "flat_glow" : "flat", { x: at.x, y: at.y + 0.07, z: at.z }, color, { tile, r0, r1, life: ticks / 20, alpha, spin, a0: angle, sink }, undefined, set);
}

/** Warnkreis: Der Rand steht fest, die Füllung wächst bis zum Einschlag. */
export function circle(dimension, at, radius, ticks, { color = 0xff5030, sprite } = {}) {
  flat(dimension, "ring", at, radius, radius, ticks + 2, { color, alpha: 1, spin: 40, sink: 0.1 });
  flat(dimension, "fill", { x: at.x, y: at.y + 0.02, z: at.z }, 0.1, radius * 0.97, ticks, { color, alpha: 0.55, sink: 0.05, glow: false });
  if (sprite) ring(dimension, sprite, at, radius, { n: radius * 5 + 5, up: 0.8, ticks, size: 0.16 });
}

/** Zauberkreis unter einem Boss, der ausholt. */
export const castCircle = (dimension, at, radius, ticks, color) => flat(dimension, "circle", at, radius * 0.4, radius, ticks, { color, spin: 60, alpha: 0.9 });

/** Welle, die über den Boden läuft: liegender Ring und Funken am Rand, beide genau so schnell wie der Treffer. */
export function wave(dimension, at, r0, r1, ticks, { color = 0xffffff, sprite = "cloud", height = 0.9 } = {}) {
  flat(dimension, "wave", at, r0 / 0.9, r1 / 0.9, ticks, { color, alpha: 0.95, sink: 0.15 });
  ring(dimension, sprite, at, r0, { n: 70, grow: (r1 - r0) / ticks * 20, ticks, height, size: 0.4, up: 0.2 });
}

/** Etwas, das aus dem Boden bricht und wieder versinkt (SHAPES: spike, crystal, vine, fist, coral, pillar, bolt). */
export function stand(dimension, shape, at, { width = 2, height = 3, ticks = 20, rise = 0.12, sink = 0.25, color = 0xffffff, alpha = 1, glow = false } = {}) {
  const [set, tile] = shapeOf(shape);
  spawn(dimension, glow ? "stand_glow" : "stand", at, color, { tile, width, height, life: ticks / 20, rise, sink, alpha }, undefined, set);
}

/** Säule aus Licht, Feuer oder Wasser (`bare`: ohne den Schein am Boden, für viele zugleich). */
export const pillar = (dimension, at, radius, height, ticks, color, bare = false) => {
  stand(dimension, "pillar", at, { width: radius * 2.4, height, ticks, color, glow: true, alpha: 0.95 });
  if (!bare) flat(dimension, "glow", at, radius * 2, radius * 1.4, ticks, { color, alpha: 0.8 });
};

/** Ein Blitz vom Himmel, nur zu sehen und zu hören. */
export function bolt(dimension, at, color = 0xe8f4ff, { height = 18, quiet = false } = {}) {
  stand(dimension, Math.random() < 0.5 ? "bolt" : "bolt2", at, { width: height * 0.45, height, ticks: 6, rise: 0.01, sink: 0.12, color, glow: true });
  flat(dimension, "glow", at, 3.2, 1.6, 7, { color, alpha: 1 });
  burst(dimension, "spark", { x: at.x, y: at.y + 0.4, z: at.z }, { n: 12, speed: 6, radius: 0.3, size: 0.3, ticks: 9 });
  if (!quiet) sound(dimension, "LIGHTNING_BOLT_IMPACT", at, 1.6, 0.9 + Math.random() * 0.3);
}

/** Gezackter Bogen zwischen zwei Punkten. */
export function arc(dimension, from, to, { sprite = "glow", color = 0xfff0a0, size = 0.22, ticks = 5, jag = 1.2 } = {}) {
  const steps = Math.max(2, Math.min(6, Math.round(dist(from, to) / 3)));
  let last = from;
  for (let i = 1; i <= steps; i++) {
    const f = i / steps, r = i === steps ? 0 : jag;
    const next = { x: from.x + (to.x - from.x) * f + (Math.random() - 0.5) * r, y: from.y + (to.y - from.y) * f + (Math.random() - 0.5) * r, z: from.z + (to.z - from.z) * f + (Math.random() - 0.5) * r };
    line(dimension, sprite, last, next, { n: dist(last, next) * 5 + 2, spread: 0.05, size, ticks, color, glow: true });
    last = next;
  }
}

/** Eine Lanze aus Licht, die in Richtung `dir` (Länge 1) fliegt, `speed` Blöcke je Tick; jeden Tick neu gerufen, zieht sie eine Bahn. */
export const lance = (dimension, at, dir, speed, { color = 0xffffff, size = 1.3, ticks = 2 } = {}) =>
  spawn(dimension, "lance", at, color, { size, life: ticks / 20 }, { x: dir.x * speed * 20, y: dir.y * speed * 20, z: dir.z * speed * 20 }, "wacht");

/** So nah vor seinen Augen nähme die Wolke jemandem die Sicht (die große, die kleine). */
const CLOUD = [6.5, 4.5];
/** Explosionswolke von Minecraft (macht nichts kaputt). Wer mitten darin stünde, sieht sie nicht: Er sieht, was daneben geschieht. */
export function blast(dimension, at, big = false) {
  const id = big ? "minecraft:huge_explosion_emitter" : "minecraft:large_explosion", far = big ? CLOUD[0] : CLOUD[1];
  try {
    const all = everyoneIn(dimension.id), free = all.filter(({ location: l }) => Math.hypot(l.x - at.x, l.y + 1.6 - at.y, l.z - at.z) >= far);
    if (free.length === all.length) dimension.spawnParticle(id, at);
    else for (const player of free) if (dist(player.location, at) < 128) player.spawnParticle(id, at);
  } catch {
    // nicht geladen
  }
}

/** Klang mit Lautstärke und Tonhöhe wie in Java. */
export const sound = (dimension, id, at, volume = 1, pitch = 1) => playSound(dimension, id, at, { volume, pitch });

/** Lässt den Bildschirm der Spieler im Umkreis beben (Stärke wie in Java: 1 = stark), nach außen schwächer. */
export function shake(dimension, at, radius, strength, ticks) {
  for (const player of dimension.getPlayers({ location: at, maxDistance: radius })) {
    const near = 1 - dist(player.location, at) / radius * 0.7;
    try {
      player.camera.addShake({ type: CameraShakeType.Rotational, intensity: Math.min(1.2, strength * near * 0.35), duration: Math.max(0.1, ticks / 20) });
    } catch {
      // gerade nicht zu sehen
    }
  }
}

/** § für Farben in Meldungen: die nächste der Farben des Spiels. */
const CODES = { 0: 0x000000, 1: 0x0000aa, 2: 0x00aa00, 3: 0x00aaaa, 4: 0xaa0000, 5: 0xaa00aa, 6: 0xffaa00, 7: 0xaaaaaa, 8: 0x555555, 9: 0x5555ff, a: 0x55ff55, b: 0x55ffff, c: 0xff5555, d: 0xff55ff, e: 0xffff55, f: 0xffffff,
  g: 0xddd605, p: 0xdeb12d, q: 0x47a036, s: 0x2cbaa8, u: 0x9a5cc6, v: 0xeb7114 };
export function chatColor(color) {
  const part = (c, s) => (c >> s) & 255;
  let best = "f", least = Infinity;
  for (const [code, c] of Object.entries(CODES)) {
    const d = 2 * (part(c, 16) - part(color, 16)) ** 2 + 4 * (part(c, 8) - part(color, 8)) ** 2 + 3 * (part(c, 0) - part(color, 0)) ** 2;
    if (d < least) [best, least] = [code, d];
  }
  return "§" + best;
}
