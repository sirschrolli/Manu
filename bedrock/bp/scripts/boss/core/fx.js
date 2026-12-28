// Was man von den Künsten der Bosse sieht und hört. Ein Aufruf zeichnet eine ganze Form (Welle, Kreis, Wirbel, Strahl) – sparsam genug für ein
// Handy. Die Teilchen und Bilder macht tools/kaw/bossart.py; Klänge heißen wie in Java („kingdomsatwar:entity.fire_dragon.roar“,
// „GENERIC_EXPLODE“).
//
//   burst(dim, "flame", at, { n: 20, radius: 1, speed: 4 })          Wolke
//   spray(dim, "flame", from, dir, { speed: 18, spread: 2 })          Odem
//   ring / disc / sector / column / helix / line                      Formen aus Funken
//   spatter(dim, at, n, radius)   splash(dim, at, radius, { n, speed })   Glut oder Wasser spritzt hoch und fällt
//   beam(dim, from, to, { wide, color, ticks })                       klare Linie: Laser, Faden, Blitz
//   circle(dim, at, radius, ticks, { color })                         Warnkreis: füllt sich, bis es einschlägt
//   fan(dim, at, dir, half, radius, ticks, { color })                 Fächer am Boden: So weit reicht der Hieb
//   lane(dim, from, to, half, ticks, { color })                       Bahn am Boden: Hier stürmt er entlang
//   wave(dim, at, r0, r1, ticks, { color, sprite })                   Ring, der über den Boden läuft
//   stand(dim, "spike", at, { width, height, ticks })                 Felsspitze, Eiskristall, Ranke, Faust (plastisch), Kokon, Hand … (ein Bild)
//   ray(dim, from, to, { color, width })   streak(…)   pillar(…)      Strahl, zackiger Blitz, Säule aus Flammenzungen: gemalt und bewegt (tools/kaw/spells.py)
//   bolt(dim, at, color)                                              Blitz vom Himmel (nur zu sehen)
//   lance(dim, at, dir, speed, { color, size })                       Lanze aus Licht, die in dieser Richtung fliegt
//   fissure(dim, from, to, ticks, { color, width, late, ground })     Riss im Boden: dunkel, gezackt, darin glüht es; reißt von `from` her auf
//   vortex(dim, at, size, ticks, color)                               Schwarzes Loch: dunkler Kern, Lichtring, Wirbel; am Ende stürzt es in sich zusammen
//   wheel(dim, at, angle, { far, spin, ticks, color })                vier Strahlen über dem Boden, die sich drehen
//
// Wer mitten im Einschlag steht, soll noch etwas sehen: Nah an der Kamera werden Funken von selbst kleiner und stehende Bilder durchsichtig (bossart.py), und
// die Wolke einer Explosion bekommt nicht zu sehen, wer in ihr steht (`blast`).
import { CameraShakeType, MolangVariableMap, system } from "@minecraft/server";
import { everyoneIn } from "../../core/everyone.js";
import { blockColor, particle, particleRoom, sound as playSound } from "../../core/fx.js";
import { crack, hole, hoop, rays, sickle, single } from "../../core/shapes.js";
import { later } from "../../core/time.js";
import { dist } from "../../core/vec.js";

/** Reihen und Felder der Bilder (wie in tools/kaw/bossart.py). */
export const SPRITES = ["flame", "frost", "spark", "spore", "dust", "water", "shadow", "smoke", "fire", "glow", "cloud", "leaf", "snow", "star", "drop", "pixel", "lick", "crumb", "soul", "splash", "bubble", "gust", "ember"];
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

/**
 * Was am Boden Gefahr ansagt, hören die Proben mit: `signs.heard(form, ort, halbmesser, ticks)` (tests/lib/ansage.js misst damit, wie früh jede Kunst zu sehen ist);
 * `signs.drawn(teilchen, ort, farbe, werte, dir)`: alles, was gezeichnet wird (tests/lib/film.js).
 */
export const signs = { heard: undefined, drawn: undefined };

/**
 * So viele Ticks hinkt, was wir vom Spieler wissen, hinter dem her, was er sieht und tut (Weg zum Gerät und zurück, über einen Realm zwei Zehntelsekunden und
 * mehr). Warnkreise sind darum so viel früher voll, Wellen treffen so viel später, und wer gerade hinausläuft, ist schon draußen (foes.js). Eine Welle läuft für
 * alle zugleich, darum eine feste Zahl; wie weit jemand wirklich weg ist, weiß core/lag.js. Auf dem Server geprobt (tests/springen.js): Mit 4 lässt sich jede Welle
 * überspringen, ob einer im eigenen Spiel steht (Weg 1) oder fünf Ticks weit weg. Nach der Rechnung träfe ab 5 der Drachenring den, der im eigenen Spiel früh springt;
 * der Sternenstrahl des Königs täte es schon ab 4 und bleibt darum bei 3 (boss/welten/koenig.js).
 */
export const DELAY = 4;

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

/**
 * Ist es dort dunkel (Nacht, Höhle, schwarzer Himmel)? Nur dann leuchtet etwas (…_glow): Leuchtendes legt sein Licht auf das, was dahinter ist – vor dem Tag
 * wird aus Feuer blasses Weiß. Gemerkt je Gegend für fünf Sekunden.
 */
const places = new Map();
function gloom(dimension, at) {
  const key = `${dimension.id} ${at.x >> 5} ${at.z >> 5}`, now = system.currentTick, known = places.get(key);
  if (known && now < known.until) return known.dark;
  let light;
  try {
    light = dimension.getSkyLightLevel({ x: at.x, y: at.y + 2, z: at.z });
  } catch {
    // über der Welt oder nicht geladen
  }
  const dark = light === undefined ? known?.dark ?? false : light < 7;
  if (places.size > 100) places.clear();
  places.set(key, { dark, until: now + 100 });
  return dark;
}

/** Freie Sicht für den, den es trifft: wie weit weg (Blöcke) die ersten Augen auf diesem Weg sind (`dir`: Länge 1, `open`: So weit öffnet sich der Kegel je Block). */
function eyesOn(dimension, at, dir, reach, open) {
  let least;
  for (const { location: l } of everyoneIn(dimension.id)) {
    const x = l.x - at.x, y = l.y + 1.6 - at.y, z = l.z - at.z, along = x * dir.x + y * dir.y + z * dir.z;
    if (along < 1 || along > (least ?? reach) || x * x + y * y + z * z - along * along > (2 + along * open) ** 2) continue;
    least = along;
  }
  return least;
}
/** Endet (oder beginnt) eine Linie an jemandem, dann eine Armlänge vor ihm: Sonst füllte das breite Ende ihm den Bildschirm. */
function atArmsLength(dimension, from, to) {
  const far = dist(from, to);
  if (far < 3.5) return [from, to];
  const f = 1.1 / far, d = { x: (to.x - from.x) * f, y: (to.y - from.y) * f, z: (to.z - from.z) * f };
  const near = p => everyoneIn(dimension.id).some(({ location: l }) => Math.hypot(l.x - p.x, l.y + 1.3 - p.y, l.z - p.z) < 1.2);
  return [near(from) ? { x: from.x + d.x, y: from.y + d.y, z: from.z + d.z } : from, near(to) ? { x: to.x - d.x, y: to.y - d.y, z: to.z - d.z } : to];
}

/** Weitere Bilder: Name -> [Anfang der Teilchen, Feld]. `defineShapes("hueter", ["web", …])` nimmt kingdomsatwar:hueter_flat und …_stand (je 4 × 4 Felder). */
const more = new Map();
export const defineShapes = (set, names) => names.forEach((name, tile) => more.set(name, [set, tile]));
defineShapes("wacht", ["seal"]);                            // das Siegel der Himmelswacht (liegend)
const shapeOf = name => more.get(name) ?? ["boss", SHAPES.indexOf(name)];

function spawn(dimension, effect, at, color, values, dir, set = "boss") {
  if (values.n === 0) return;
  try {
    const map = mapOf(`${set}_${effect}`, color, values);
    if (dir) map.setVector3("variable.dir", dir);
    signs.drawn?.(`${set}_${effect}`, at, color, values, dir);
    dimension.spawnParticle(`kingdomsatwar:${set}_${effect}`, at, map);
  } catch {
    // nicht geladen
  }
}

/** Bilder, die grau gemalt sind und ohne eigene Farbe weiß wären: Laub ist grün, Seelen sind türkis. */
const PLAIN = { leaf: 0x7fbf4a, soul: 0x9af0e8 };
/** Überwiegt Blau oder Grün das Rot, ist es Seelen- oder Leichenfeuer. */
const cold = color => Math.max((color >> 8) & 255, color & 255) > ((color >> 16) & 255);

/** Feuer züngelt in Java als kleine Flamme (FLAME); nur was so groß oder größer ist, ballt sich und verraucht (BOSS_FLAME: Odem, Ausbrüche). */
const PUFF = 0.75, LICK = SPRITES.indexOf("lick"), GLOWS = "_glow";
/** Ebenso Staub: Was ein Tritt aufwirft, sind in Java Brocken des Bodens in dessen Farbe (BLOCK), dazwischen ein paar Wölkchen; nur Großes ist eine braune Staubwolke
 *  (BOSS_DUST: der Odem). Sie fallen mit 14 Blöcken je Sekunde im Quadrat. */
const CRUMB = SPRITES.indexOf("crumb"), WISP = SPRITES.indexOf("cloud"), FALL = 14;
/** Und Wasser: Es spritzt in hellen Tropfen (SPLASH); die blauen Ballen (BOSS_WATER) gehören zum Odem und zu den Wasserschlangen. */
const SPLASH = SPRITES.indexOf("splash");
/** Die Farbe des Bodens unter dieser Stelle, gemerkt je Fleck (vier Blöcke) für zehn Sekunden. */
const soils = new Map();
function soil(dimension, at) {
  const key = `${dimension.id} ${at.x >> 2} ${at.y >> 2} ${at.z >> 2}`, now = system.currentTick, known = soils.get(key);
  if (known && now < known.until) return known.color;
  let color = known?.color ?? 0x8a8378;
  try {
    for (let down = 0.5; down < 5; down++) {
      const block = dimension.getBlock({ x: at.x, y: at.y - down, z: at.z });
      if (!block || block.isAir || block.isLiquid) continue;
      const { red, green, blue } = blockColor(block);
      color = Math.round(red * 255) << 16 | Math.round(green * 255) << 8 | Math.round(blue * 255);
      break;
    }
  } catch {
    // unter der Welt oder nicht geladen
  }
  if (soils.size > 200) soils.clear();
  soils.set(key, { color, until: now + 200 });
  return color;
}
/** Ein Funkenbild: Name („flame“) oder Element („fire“) -> [Reihe, Farbe, Endung]. Kaltes Feuer nimmt das farblose Bild: Das orange der Elementfunken würde mit Blau braun. */
function look(sprite, color, glow, dimension, at, size = PUFF) {
  if (size < PUFF && sprite === "dust") return [CRUMB, color ?? soil(dimension, at), ""];
  if (size < PUFF && sprite === "water") return [SPLASH, color ?? 0xffffff, ""];
  if (size < PUFF && (sprite === "flame" || sprite === "fire") && !(color !== undefined && cold(color))) return [LICK, 0xffffff, (glow ?? true) && gloom(dimension, at) ? GLOWS : ""];
  const own = sprite === "fire" && color !== undefined && cold(color) ? ["fire", color, true] : SPARKS[sprite];
  const row = SPRITES.indexOf(own ? own[0] : sprite);
  return [row < 0 ? 9 : row, color ?? own?.[1] ?? PLAIN[sprite] ?? 0xffffff, (glow ?? (own ? own[2] : sprite === "glow" || sprite === "spark" || sprite === "star")) && gloom(dimension, at) ? GLOWS : ""];
}

/** Höchstens 90 Funken auf einmal, und so viele, wie die Spieler in der Nähe sehen wollen und ihre Geräte vertragen (core/fx.js zählt mit, was schon fliegt; diese leben `ticks`
 *  Ticks). Linien und Kreisausschnitte (`sign`) zeigen Gefahr: ein Drittel bleibt immer. */
const few = (n, dimension, at, ticks, sign = false) => particleRoom(dimension, at, Math.min(90, n), ticks / 20, sign);

export function burst(dimension, sprite, at, { n = 16, radius = 0.6, speed = 2, size = 0.3, ticks = 16, lift = 0, drag = 1.2, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow, dimension, at, size), big = sprite === "glow" && size >= 2;          // (ein großes Licht bekommt das feine Bild)
  if (row === CRUMB && speed > 0) return crumbs(dimension, at, tone, n, radius, speed, ticks);
  const picture = big ? { tile: SHAPES.indexOf("glow") } : { row };
  spawn(dimension, (big ? "licht" : "burst") + end, at, tone, { ...picture, n: few(n, dimension, at, ticks), radius, speed, size, life: ticks / 20, lift, drag });
}

/** Brocken fliegen auf und fallen zu Boden (dasselbe Teilchen wie BLOCK in Java), dazwischen steigen ein paar Wölkchen (BossFx.groundDust). Wenige – die Spur eines
 *  Felsens, alle paar Ticks – kommen als Funken: Die behalten ihren Satz Werte und kosten fast nichts. */
function crumbs(dimension, at, tone, n, radius, speed, ticks) {
  const count = Math.min(60, Math.ceil(n * 2)), flight = { row: CRUMB, n: count, radius, speed: speed * 1.2, size: 0.2, life: ticks / 20, lift: -FALL, drag: 0.4 };
  if (n < 10) return spawn(dimension, "burst", at, tone, { ...flight, n: few(count, dimension, at, ticks) });
  signs.drawn?.("boss_burst", at, tone, flight);
  particle(dimension, "block", at, { color: tone, count, spread: { x: radius * 0.4, y: Math.min(0.2, radius * 0.2), z: radius * 0.4 }, speed: speed * 0.03 });
  if (n >= 12) spawn(dimension, "burst", at, 0xffffff, { row: WISP, n: few(n / 4, dimension, at, 14), radius, speed: speed * 0.5, size: 0.3, life: 0.7, lift: 0.3, drag: 1.2 });
}

/**
 * `dir`: Richtung (Länge 1), `speed`: Blöcke je Sekunde, `spread`: Streuung in Blöcken je Sekunde. Funken wachsen unterwegs; dort, wo jemand steht, werden sie
 * wieder klein und fliegen als Schauer an ihm vorbei (`eyes`: nach so vielen Sekunden sind sie bei seinen Augen).
 */
export function spray(dimension, sprite, at, dir, { n = 8, speed = 16, spread = 2.5, size = 0.45, ticks = 18, lift = 0, drag = 0.6, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow, dimension, at);
  const far = eyesOn(dimension, at, dir, speed * ticks / 20, spread / speed), left = far === undefined ? 0 : 1 - far * drag / speed;       // so viel ihres Tempos haben sie dort noch
  const pass = left > 0.05 ? { eyes: drag ? -Math.log(left) / drag : far / speed, near: speed * left / 3.5 } : { eyes: 99, near: 1 };
  spawn(dimension, "spray" + end, at, tone, { row, n: few(n, dimension, at, ticks), spread, size, life: ticks / 20, lift, drag, ...pass }, { x: dir.x * speed, y: dir.y * speed, z: dir.z * speed });
}

function round(dimension, sprite, at, { n, r0, r1 = r0, grow = 0, a0 = 0, span = 360, spin = 0, height = 0.1, up = 0, fall = 0, size = 0.28, ticks = 12, color, glow }) {
  const [row, tone, end] = look(sprite, color, glow, dimension, at, size);
  signs.heard?.(span < 360 ? "ausschnitt" : "funken", at, r1 + grow * ticks / 20, ticks);
  // (Brocken springen auf und fallen; ein Spritzer besteht aus mehreren Tropfen und braucht darum mehr Platz)
  const hops = row === CRUMB ? { up: up + 2.6, fall: FALL, size: Math.min(size, 0.3) * 0.7 } : { up, fall, size: row === SPLASH ? Math.max(size, 0.32) : size };
  spawn(dimension, "ring" + end, at, tone, { row, n: few(n, dimension, at, ticks, span < 360), r0, r1, grow, a0, span, spin, height, ...hops, life: ticks / 20 });
}

/** Ring aus Funken; `grow` Blöcke je Sekunde nach außen, `up` nach oben. */
export const ring = (dimension, sprite, at, radius, { n = radius * 6 + 6, ...more } = {}) => round(dimension, sprite, at, { n, r0: radius, ...more });
/** Gefüllte Scheibe. */
export const disc = (dimension, sprite, at, radius, { n = radius * radius * 1.6 + 4, ...more } = {}) => round(dimension, sprite, at, { n, r0: 0, r1: radius, ...more });
/** Glut, die hochspritzt und in Bögen fällt (LAVA). */
export const spatter = (dimension, at, n = 10, radius = 0.6) => disc(dimension, "ember", at, radius, { n, up: 5.5, fall: 12, size: 0.24, ticks: 22, glow: true });
/** Wasser, das hochspritzt und wieder fällt (SPLASH). */
export const splash = (dimension, at, radius, { n = 24, speed = 5 } = {}) =>
  disc(dimension, "water", { x: at.x, y: at.y + 0.2, z: at.z }, radius, { n, up: speed * 1.3, grow: speed * 0.4, fall: 13, size: 0.42, ticks: 24 });
/** Kreisausschnitt: Winkel wie Math.atan2(z, x), im Bogenmaß. */
export const sector = (dimension, sprite, at, from, to, r0, r1, { n = 18, ...more } = {}) =>
  round(dimension, sprite, at, { n, r0, r1, a0: from * 180 / Math.PI, span: (to - from) * 180 / Math.PI, ...more });
/** Säule aus aufsteigenden Funken. */
export const column = (dimension, sprite, at, radius, height, { n = 22, up = 3, ...more } = {}) => round(dimension, sprite, at, { n, r0: 0, r1: radius, height, up, ...more });

/** Schraube aus drei Armen (Wirbelsturm): unten r0, oben r1. */
export function helix(dimension, sprite, at, { height = 8, r0 = 0.4, r1 = 2.4, turns = 1.7, spin = 500, angle = 0, n = 36, size = 0.35, ticks = 6, up = 0, color, glow } = {}) {
  const [row, tone, end] = look(sprite, color, glow, dimension, at, size);
  spawn(dimension, "helix" + end, at, tone, { row, n: few(n, dimension, at, ticks), r0, r1, turns, spin, a0: angle * 180 / Math.PI, height, up, size, life: ticks / 20 });
}

/** Kräftig genug für jeden Boden: Dunkles (Schatten, Leere) wird aufgehellt, der gemalte Saum hebt Helles ab. */
const bold = new Map();
function lit(color) {
  let found = bold.get(color);
  if (found === undefined) {
    const parts = [16, 8, 0].map(s => (color >> s) & 255), light = (0.3 * parts[0] + 0.59 * parts[1] + 0.11 * parts[2]) / 255;
    const f = Math.max(0.12, light < 0.62 ? Math.min(0.5, (0.62 - light) / (1 - light)) : 0);
    bold.set(color, (found = parts.reduce((sum, v) => (sum << 8) | Math.round(v + (255 - v) * f), 0)));
  }
  return found;
}

/** Die Streifen des Strahls (boss_signs): weich, mit dunklem Saum für den Boden, zu beiden Enden verblassend. */
const SOFT = 0, SEAMED = 1, FADING = 2;
const along = (a, b, f) => ({ x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f, z: a.z + (b.z - a.z) * f });
function strip(dimension, from, to, tile, { wide = 0.12, ticks = 6, color = 0xffffff, alpha = 0.95 }) {
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, far = Math.hypot(dir.x, dir.y, dir.z);
  if (far >= 0.05) spawn(dimension, "beam", from, tile === SEAMED ? lit(color) : color, { tile, n: Math.min(12, Math.ceil(far / 5)), far, size: wide, life: ticks / 20, alpha }, dir);
}
/** Dieselbe, an einem Ende (`fadeA`, `fadeB`) verblassend. */
function fading(dimension, a, b, fadeA, fadeB, look) {
  const far = dist(a, b), k = Math.min(0.45, 1.6 / far), over = Math.min(0.1, 0.6 / far);
  if (far < 0.2) return;
  if (fadeA) strip(dimension, a, along(a, b, k + over), FADING, look);
  if (fadeB) strip(dimension, along(a, b, 1 - k - over), b, FADING, look);
  strip(dimension, fadeA ? along(a, b, k) : a, fadeB ? along(a, b, 1 - k) : b, SOFT, look);
}
/** Führt diese Strecke dicht an jemandes Augen vorbei? Dann, bei welchem Anteil. */
function brushes(dimension, a, b, far) {
  const d = { x: (b.x - a.x) / far, y: (b.y - a.y) / far, z: (b.z - a.z) / far };
  for (const { location: l } of everyoneIn(dimension.id)) {
    const x = l.x - a.x, y = l.y + 1.6 - a.y, z = l.z - a.z, s = x * d.x + y * d.y + z * d.z;
    if (s > 3 && s < far - 3 && x * x + y * y + z * z - s * s < 2.2) return s / far;
  }
}
/** Eine klare Linie: Laser, Faden, Blitz. `wide`: halbe Breite; `seam`: mit dunklem Saum, für den Boden. Vor den Augen dessen, den sie trifft oder streift, verblasst sie. */
export function beam(dimension, from, to, { seam = false, ...look } = {}) {
  if (seam) return strip(dimension, from, to, SEAMED, look);
  signs.heard?.("linie", from, dist(from, to), look.ticks ?? 6);
  const [a, b] = atArmsLength(dimension, from, to), far = dist(a, b), at = (look.wide ?? 0.12) >= 0.1 && far > 6 ? brushes(dimension, a, b, far) : undefined;
  if (at === undefined) return fading(dimension, a, b, a !== from, b !== to, look);
  fading(dimension, a, along(a, b, at - 1.4 / far), a !== from, true, look);
  fading(dimension, along(a, b, at + 1.4 / far), b, true, b !== to, look);
}

/** Ein Punkt der Bahn am Boden: So folgt die Linie Stufen und Hängen. */
const low = (p, y = p.y) => ({ x: p.x, y: y + 0.13, z: p.z });

/** Fächer: So weit reicht ein Hieb, ein Odem, ein Windstoß. `dir`: Blickrichtung (Länge 1), `half`: halber Winkel in Grad; `inner`: ab dort; `sides: false`: ohne die beiden Seiten (dort klafft schon ein Riss). */
export function fan(dimension, at, dir, half, radius, ticks, { color = 0xff5030, inner = 0.8, sides = true } = {}) {
  const mid = Math.atan2(dir.z, dir.x), w = half * Math.PI / 180, steps = Math.max(2, Math.ceil(half / 13));
  const on = (a, r) => low({ x: at.x + Math.cos(a) * r, y: at.y, z: at.z + Math.sin(a) * r }), look = { color, ticks, seam: true };
  signs.heard?.("fächer", { x: at.x + dir.x * radius / 2, y: at.y, z: at.z + dir.z * radius / 2 }, radius * Math.max(0.55, Math.sin(Math.min(w, Math.PI / 2))), ticks);
  for (let i = 0; i < steps; i++) beam(dimension, on(mid - w + 2 * w * i / steps, radius), on(mid - w + 2 * w * (i + 1) / steps, radius), { ...look, wide: 0.1 });
  if (sides && half < 170) for (const a of [mid - w, mid + w]) beam(dimension, on(a, inner), on(a, radius), { ...look, wide: 0.08 });
  // drei Reihen Punkte laufen nach außen: Dorthin geht der Schlag
  for (const f of half > 25 ? [-0.55, 0, 0.55] : [0]) track(dimension, on(mid + w * f, inner + 0.3), on(mid + w * f, radius - 0.3), Math.min(0.3, radius * 0.06), ticks, color);
}

/** Eine Reihe Punkte, über die ein Licht läuft. */
function track(dimension, from, to, size, ticks, color) {
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  spawn(dimension, "path", from, lit(color), { n: Math.max(2, Math.min(14, Math.round(Math.hypot(dir.x, dir.z) / Math.max(1.1, size * 3.4)))), size, life: ticks / 20 }, dir);
}

/** Bahn: Hier stürmt, rollt oder bricht es entlang. `half`: halbe Breite. */
export function lane(dimension, from, to, half, ticks, { color = 0xff5030 } = {}) {
  const d = { x: to.x - from.x, z: to.z - from.z }, far = Math.hypot(d.x, d.z) || 1, s = { x: -d.z / far * half, z: d.x / far * half };
  signs.heard?.("bahn", from, far, ticks);
  for (const k of [-1, 1]) beam(dimension, low({ x: from.x + s.x * k, y: from.y, z: from.z + s.z * k }), low({ x: to.x + s.x * k, y: to.y, z: to.z + s.z * k }), { wide: 0.09, ticks, color, seam: true });
  track(dimension, low(from), low(to), Math.min(0.55, half * 0.42), ticks, color);
}

/** Riss im Boden (FISSURE): ein dunkler, gezackter Spalt, in dem es in seiner Farbe glüht. Nach `late` Ticks reißt er von `from` her auf, am Ende schließt er sich. `width`: Blöcke, `ground(punkt)`: Höhe
 *  des Bodens dort, dann folgt er Stufen. Stehen schon zu viele Gestalten, tut es eine Linie mit dunklem Saum. */
export function fissure(dimension, from, to, ticks, { color = 0xffffff, width = 0.8, late = 4, grow, ground } = {}) {
  if (late || grow) signs.heard?.("bahn", from, dist(from, to), ticks);               // (sonst ist er die Folge eines Einschlags, keine Warnung)
  if (crack(dimension, from, to, { width, ticks, late, grow, tint: color, ground })) return;
  beam(dimension, low(from), low(to), { wide: width * 0.22, ticks, color, seam: true });
  for (const f of [0.2, 0.5, 0.8]) flat(dimension, "cracks", along(from, to, f), 0.6, 1.5, ticks, { color, angle: f * 700 });
}

/** Funken entlang der Strecke. Lichtlinien („glow“) sind gemalt statt gepunktet, wenn sie nicht streuen sollen. */
export function line(dimension, sprite, from, to, { n, spread = 0.15, size = 0.25, ticks = 8, up = 0, color, glow } = {}) {
  if (sprite === "glow" && spread < 0.4 && !up) return beam(dimension, from, to, { wide: size * 0.75, ticks: ticks + 1, color });
  const [row, tone, end] = look(sprite, color, glow, dimension, from, size);
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  signs.heard?.("linie", from, dist(from, to), ticks);
  spawn(dimension, "line" + end, from, tone, { row, n: few(n ?? dist(from, to) * 2.5, dimension, from, ticks, true), spread, size, up, life: ticks / 20 }, dir);
}

/** Gemalte Zeichen (boss_signs): Name -> Feld. Leuchtende Ringe gehen auf Schnee, Sand und Quarz unter; diese haben einen dunklen Saum. */
const SIGNS = { ring: 0, fill: 1, wave: 4, circle: 5 };
/** `grow`: nach so vielen Ticks ist es ganz da. */
const sign = (dimension, name, at, r0, r1, ticks, { color, grow = ticks, alpha = 1, spin = 0, angle = 0, up = 0.08 }) =>
  spawn(dimension, "sign", { x: at.x, y: at.y + up, z: at.z }, name === "fill" ? color : lit(color), { tile: SIGNS[name], r0, r1, grow: Math.max(2, grow) / 20, life: ticks / 20, alpha, spin, a0: angle });

/** Liegendes Bild am Boden (SHAPES): Halbmesser von r0 nach r1. */
export function flat(dimension, shape, at, r0, r1, ticks, { color = 0xffffff, alpha = 0.9, spin = 0, angle = 0, sink = 0.2, glow = true } = {}) {
  const [set, tile] = shapeOf(shape);
  signs.heard?.(shape, at, Math.max(r0, r1), ticks);
  if (glow && SIGNS[shape] !== undefined && shape !== "fill") return sign(dimension, shape, at, r0, r1, ticks, { color, alpha, spin, angle });
  spawn(dimension, glow && gloom(dimension, at) ? "flat_glow" : "flat", { x: at.x, y: at.y + 0.07, z: at.z }, color, { tile, r0, r1, life: ticks / 20, alpha, spin, a0: angle, sink }, undefined, set);
}

/** Steht jemand in diesem Kreis? */
const stoodIn = (dimension, at, radius) => everyoneIn(dimension.id).some(({ location: l }) => Math.abs(l.y - at.y) < 3 && Math.hypot(l.x - at.x, l.z - at.z) < radius + 0.4);

/**
 * Warnkreis, auf Schnee so gut zu sehen wie auf Schlacke: Der Rand steht fest, die Füllung wächst – ist sie voll, schlägt es ein. `fill: false`: nur der Rand (er zielt noch).
 * Steht jemand darin, ragen vom Rand Lichtstäbe bis über seine Augen: Wer zu einem fliegenden Boss hinaufschaut, sähe sonst nicht, was unter seinen Füßen glüht.
 */
export function circle(dimension, at, radius, ticks, { color = 0xff5030, sprite, fill = true } = {}) {
  signs.heard?.("kreis", at, radius, ticks);
  if (fill) sign(dimension, "fill", at, 0.1, radius, ticks + 2, { color, grow: ticks - DELAY, alpha: 0.95 });
  sign(dimension, "ring", at, radius / 0.95, radius / 0.95, ticks + 2, { color, spin: 40, up: 0.1 });
  if (sprite) ring(dimension, sprite, at, radius, { n: radius * 5 + 5, up: 0.8, ticks, size: 0.16 });
  if (fill && radius <= 12 && stoodIn(dimension, at, radius)) for (let k = 0; k < 8; k++) {
    const x = at.x + Math.cos(k * Math.PI / 4) * radius, z = at.z + Math.sin(k * Math.PI / 4) * radius;
    strip(dimension, { x, y: at.y - 0.6, z }, { x, y: at.y + 3.4, z }, FADING, { wide: 0.075, ticks, color: lit(color), alpha: 0.85 });
  }
}

/** Zauberkreis unter einem Boss, der ausholt. */
export const castCircle = (dimension, at, radius, ticks, color) => flat(dimension, "circle", at, radius * 0.4, radius, ticks, { color, spin: 60, alpha: 0.9 });

/** Welle, die über den Boden läuft: liegender Ring, darauf eine niedrige leuchtende Wand wie in Java und ein paar Funken, alle genau so schnell wie der Treffer. Ohne Wand
 *  (es stehen schon zu viele Gestalten) zeigen mehr Funken, wo sie gerade ist. */
export function wave(dimension, at, r0, r1, ticks, { color = 0xffffff, sprite = "cloud", height = 0.9 } = {}) {
  sign(dimension, "wave", at, r0 / 0.9, r1 / 0.9, ticks, { color });
  const wall = hoop(dimension, at, r0, r1, { ticks, tint: color, height: Math.max(0.9, height) });
  ring(dimension, sprite, at, r0, { n: wall ? 8 + 2 * Math.max(r0, r1) : 24 + 3 * Math.max(r0, r1), grow: (r1 - r0) / ticks * 20, ticks, height, size: wall ? 0.22 : 0.3, up: wall ? 0.9 : 0.3 });
}

/** Was kürzer steht (und dafür alle paar Ticks neu kommt), ist als Bild besser dran: Ein Wesen müsste jedes Mal erst herauswachsen. */
const BRIEF = 12;
/** Was es plastisch gibt: Bild -> [Gestalt in core/shapes.js, ihre Höhe in Blöcken beim Maßstab 1]. */
const SOLID = { spike: ["spike", 2.7], crystal: ["moon", 1.9], vine: ["vine", 3.4], fist: ["fist", 2], coral: ["coral", 1.9], bloom: ["flower", 2.5], cage: ["bars", 2.3], cocoon: ["web", 2], saw: ["cog", 2.8] };
/** Etwas, das aus dem Boden bricht und wieder versinkt (SHAPES: spike, crystal, vine, fist, coral, bolt). Felsspitzen, Ranken, Fäuste … kommen plastisch (`yaw`: ihre
 *  Richtung), solange nicht schon zu viele stehen; sonst, und alles andere, als ein Bild, das zur Kamera schaut. */
export function stand(dimension, shape, at, { width = 2, height = 3, ticks = 20, rise = 0.12, sink = 0.25, color = 0xffffff, alpha = 1, glow = false, yaw } = {}) {
  const solid = !glow && ticks >= BRIEF && SOLID[shape];
  if (solid && single(dimension, at, solid[0], { size: height / solid[1], ticks, yaw, tint: color === 0xffffff ? undefined : color })) return;
  const [set, tile] = shapeOf(shape);
  spawn(dimension, glow && gloom(dimension, at) ? "stand_glow" : "stand", at, color, { tile, width, height, life: ticks / 20, rise, sink, alpha }, undefined, set);
}

/** Ein Zahnrad stürzt aus `fall` Blöcken herab, schlägt nach vier Ticks ein und bleibt schräg stecken. Gibt zurück, ob es zu sehen ist (sonst: stand „saw“). */
export const cog = (dimension, at, size, { ticks = 34, fall = 7 } = {}) => single(dimension, at, "cog", { size, ticks, fall });

/** Schwarzes Loch (VORTEX): `size` ist der Halbmesser seiner Scheibe. Es wächst in einer halben Sekunde und stürzt am Ende in sich zusammen. Gibt sein Wesen zurück – oder nichts, dann wirbeln Scheiben. */
export function vortex(dimension, at, size, ticks, color) {
  // Funken stürzen in den Kern (ein weicher Schein darum schiene durch ihn hindurch, und er wäre nicht mehr schwarz)
  for (let t = 0; t < Math.min(ticks - 8, 40); t += 14) later(t + 1, () => ring(dimension, "glow", at, size * 1.35, { n: 14 + size * 4, grow: -size * 2.2, spin: 260, height: size * 0.3, ticks: 11, size: 0.16, color }), "Sog");
  const shape = hole(dimension, at, { size, ticks, tint: color });
  if (shape) return shape;
  flat(dimension, "swirl", at, size, size * 0.7, ticks, { color, spin: -400, alpha: 0.9 });
  burst(dimension, "shadow", at, { n: 10, radius: size * 0.2, speed: 0.1, size: size * 0.3, ticks, color: 0x060210, glow: false });
  return undefined;
}

/** Vier Strahlen dicht über dem Boden, die sich um `at` drehen (BEAM): der erste zeigt beim Winkel `angle` (wie Math.atan2(z, x)) hinaus, `spin`: Bogenmaß je Tick. Gibt ihr Wesen zurück, wenn es zu sehen ist. */
export const wheel = (dimension, at, angle, { far = 15, size = 0.5, spin = 0, ticks = 70, color = 0xffffff } = {}) =>
  rays(dimension, at, angle * 180 / Math.PI - 90, { far, size, ticks, spin: spin * 180 / Math.PI, tint: color }) || undefined;

/** Sichel aus Licht (CRESCENT): eine gewölbte Klinge, `span` Blöcke breit, die sich in Richtung `dir` (Länge 1) dicht über den Boden bewegt, `speed` Blöcke je Tick. Die Mitte eilt BULGE Blöcke voraus.
 *  Dazu glitzern ihr Funken hinterher. Gibt ihr Wesen zurück – oder nichts, dann zeichnet der Aufrufer Lichtstreifen. */
export const BULGE = 1.1;
export const blade = (dimension, at, dir, { span = 8, speed = 0.8, ticks = 30, color = 0xffffff, ground } = {}) =>
  sickle(dimension, at, Math.atan2(-dir.x, dir.z) * 180 / Math.PI, { span, far: speed * ticks, ticks, tint: color, ground }) || undefined;
/** Eine Stelle auf der Schneide: `x` von −1 (rechts) bis 1 (links), `up` Blöcke über dem Boden. */
export const edge = (at, dir, span, x, up = 0.85) => ({ x: at.x - dir.z * x * span / 2 + dir.x * BULGE * (1 - x * x), y: at.y + up, z: at.z + dir.x * x * span / 2 + dir.z * BULGE * (1 - x * x) });

/** Der Schallring des Tiefenhüters (SONIC_BOOM): einer in `at` – oder einer je Block von `at` bis `to`, wie sein Schallstoß. */
export function boom(dimension, at, to) {
  if (!to) return void particle(dimension, "sonic_boom", at, { sign: true });
  const far = dist(at, to);
  for (let d = 1; d < far; d++) particle(dimension, "sonic_boom", along(at, to, d / far), { sign: true });
}

/** Dieselbe Farbe, um den Anteil `f` zu Weiß hin aufgehellt. */
const pale = (color, f) => [16, 8, 0].reduce((sum, s) => sum | (Math.round(((color >> s) & 255) + (255 - ((color >> s) & 255)) * f) << s), 0);
/** Was aus zwei Schichten besteht – der Schein in seiner Farbe, darüber ein Kern, der überstrahlt –, je ein einziges bewegtes Bild (tools/kaw/spells.py). */
function shine(dimension, effect, at, color, glow, core, dir) {
  spawn(dimension, effect, at, color, glow, dir, "spell");
  spawn(dimension, `${effect}_core`, at, pale(color, 0.7), { ...glow, ...core }, dir, "spell");
}

/** Säule aus aufsteigenden Flammenzungen: Feuer, Wasser, Licht (`bare`: ohne den Schein am Boden, für viele zugleich). */
export const pillar = (dimension, at, radius, height, ticks, color, bare = false) => {
  shine(dimension, "pillar", at, color, { width: radius * 2.3, height, life: ticks / 20, alpha: 0.9 }, { width: radius * 1.3, height: height * 1.04 });
  if (!bare) flat(dimension, "glow", at, radius * 2, radius * 1.4, ticks, { color, alpha: 0.8 });
};

/** Ein Strahl aus Magie von `from` nach `to`, in dem Funken laufen; beide Enden laufen spitz aus. */
export function ray(dimension, from, to, { color = 0xffffff, width = 0.8, ticks = 9, alpha = 1 } = {}) {
  const dir = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
  shine(dimension, "beam", from, color, { width, len: dist(from, to), life: ticks / 20, alpha }, { width: width * 0.42 }, dir);
}

/** Ein zackiger, verästelter Blitz, alle zwei Ticks in neuer Gestalt; `size`: wie dick er ist, `jag`: wie weit er ausschlägt. An den Enden wird er schlank –
 *  sonst füllte er dem, der ihn schickt, den Bildschirm. */
export function streak(dimension, from, to, { color = 0xfff0a0, size = 0.22, ticks = 5, jag = 1.2, piece = 6 } = {}) {
  const long = dist(from, to), n = Math.max(1, Math.min(8, Math.round(long / piece))), most = Math.min((0.35 + size * 3) * (0.4 + jag * 0.8), long * 0.3);
  const dir = { x: (to.x - from.x) / n, y: (to.y - from.y) / n, z: (to.z - from.z) / n };
  for (let i = 0; i < n; i++) {
    const width = most * (n > 1 ? Math.max(0.32, Math.sin((Math.PI * (i + 0.35)) / n)) : 1);
    shine(dimension, "arc", { x: from.x + dir.x * i, y: from.y + dir.y * i, z: from.z + dir.z * i }, color, { width, len: long / n, life: ticks / 20, alpha: 1, tile: Math.floor(Math.random() * 4) }, {}, dir);
  }
}

/** Ein Blitz vom Himmel, nur zu sehen und zu hören. */
export function bolt(dimension, at, color = 0xe8f4ff, { height = 18, quiet = false } = {}) {
  streak(dimension, { x: at.x + (Math.random() - 0.5) * height * 0.3, y: at.y + height, z: at.z + (Math.random() - 0.5) * height * 0.3 }, at, { color, size: 0.75, ticks: 7, piece: 9 });
  flat(dimension, "glow", at, 3.2, 1.6, 7, { color, alpha: 1 });
  burst(dimension, "spark", { x: at.x, y: at.y + 0.4, z: at.z }, { n: 12, speed: 6, radius: 0.3, size: 0.3, ticks: 9 });
  if (!quiet) sound(dimension, "LIGHTNING_BOLT_IMPACT", at, 1.6, 0.9 + Math.random() * 0.3);
}

/** Gezackter Blitz zwischen zwei Punkten; `sprite`: Funken, die dabei abspringen. */
export function arc(dimension, from, to, { sprite = "glow", color = 0xfff0a0, size = 0.22, ticks = 5, jag = 1.2 } = {}) {
  const [start, end] = atArmsLength(dimension, from, to), open = [start !== from, end !== to];
  [from, to] = [start, end];
  const far = dist(from, to), steps = Math.max(3, Math.min(6, Math.round(far / 2))), sway = Math.min(jag, far / steps * 0.9);
  let last = from;
  for (let i = 1; i <= steps; i++) {
    const f = i / steps, r = i === steps ? 0 : sway;
    const next = { x: from.x + (to.x - from.x) * f + (Math.random() - 0.5) * r, y: from.y + (to.y - from.y) * f + (Math.random() - 0.5) * r, z: from.z + (to.z - from.z) * f + (Math.random() - 0.5) * r };
    // das Ende vor jemandes Augen verblasst
    const first = i === 1 && open[0], final = i === steps && open[1], tile = first || final ? FADING : SOFT, a = final ? along(last, next, -0.3) : last, b = first ? along(last, next, 1.3) : next;
    strip(dimension, a, b, tile, { wide: size * 0.6, ticks: ticks + 1, color, alpha: 0.4 });
    strip(dimension, a, b, tile, { wide: size * 0.2, ticks: ticks + 1, color: lit(color) });
    if (sprite !== "glow" && i % 2) line(dimension, sprite, last, next, { n: 4, spread: 0.4, size, ticks, color, glow: true });
    last = next;
  }
}

/** Eine Lanze aus Licht, die in Richtung `dir` (Länge 1) fliegt, `speed` Blöcke je Tick; jeden Tick neu gerufen, zieht sie eine Bahn. `rim`: Farbe ihres Saums, damit
 *  man sie auch vor dem hellen Himmel sieht. */
export function lance(dimension, at, dir, speed, { color = 0xffffff, rim, size = 1.3, ticks = 2 } = {}) {
  const way = { x: dir.x * speed * 20, y: dir.y * speed * 20, z: dir.z * speed * 20 }, dark = gloom(dimension, at), life = ticks / 20;
  if (rim !== undefined && !dark) spawn(dimension, "lance", at, rim, { size: size * 1.5, life }, way, "wacht");
  spawn(dimension, dark ? "lance_glow" : "lance", at, color, { size, life }, way, "wacht");
}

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
