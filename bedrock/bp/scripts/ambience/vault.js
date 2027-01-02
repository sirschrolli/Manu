// Gemalte Himmel. Über Feenreich, Schattenwelt und Leere stehen Abendsonne, Mond und Sterne still, wie in Java (tools/kaw/vaultart.py). Und wie AbyssSkyRenderer und
// CreationSkyRenderer der Java-Mod: Über dem Abgrund (und dem Weltenschlund) klaffen glühende Risse, über der Schöpfung stehen
// Sonnenrad, Nebel, eine Galaxie und ferne Welten. Den Himmel selbst lässt Bedrock nicht bemalen – darum hängen hier große Leuchtbilder rund um jeden Spieler,
// viermal je Sekunde erneuert (die alten blenden aus, während die neuen kommen) und nur die, die er sehen kann; sie wandern mit ihm (core/drift.js). Wer keine Teilchen will, sieht
// auch keine Risse.
//
//   emit("sky_mood", { dimension, flare: 1 })                       alles flammt auf und verlischt in vier Sekunden (Zorn des Weltenfressers, Jüngstes Gericht)
//   emit("sky_mood", { dimension, reveal: 1, sunrise: 0, eclipse: 0 })   Schöpfung: die Wahre Gestalt, die Sonne des Allmächtigen, das Schwarze Loch (je 0 bis 1)
import { MolangVariableMap, system } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { eye } from "../core/drift.js";
import { everyone } from "../core/everyone.js";
import { struck } from "../core/ray.js";
import { every } from "../core/time.js";
import { VAULTS } from "../data/vaults.js";
import { setting } from "./settings.js";

const SKIES = { "kingdomsatwar:the_abyss": "abyss", "kingdomsatwar:world_maw": "abyss", "kingdomsatwar:creation": "creation",
  "kingdomsatwar:fae_realm": "fae", "kingdomsatwar:shadow_world": "shadow", "kingdomsatwar:the_void": "void" };
/**
 * So weit weg hängen die Bilder (Blöcke), so oft werden sie erneuert (Ticks) und so lange stehen sie (Sekunden). Jedes schwillt an und ab wie sin², und alle zusammen sind immer gleich
 * hell (siehe events/sky.js). Über der Schöpfung hängen die meisten, dort wird ohnehin gekämpft, und Nebel verzeihen es: halb so oft.
 */
const FAR = 60, STEP = 5, RAD = Math.PI / 180;
const LASTS = 0.65, SELDOM = { creation: { every: 2, lasts: 1 } };
const often = name => SELDOM[name]?.every ?? 1, lasts = name => SELDOM[name]?.lasts ?? LASTS;
const WHITE = { red: 1, green: 1, blue: 1 };
const clamp = value => Math.max(0, Math.min(1, value));

/** Ein Bild am Himmel: wohin man dafür blickt, die Achsen seiner Fläche (quer, längs) und was sich nie ändert. */
function hang(name, columns, [yaw, zenith, roll, width, height, cell, ...rest]) {
  const sinY = Math.sin(yaw * RAD), cosY = Math.cos(yaw * RAD), sinZ = Math.sin(zenith * RAD), cosZ = Math.cos(zenith * RAD), map = new MolangVariableMap();
  map.setFloat("variable.width", width * FAR / 100);
  map.setFloat("variable.height", height * FAR / 100);
  map.setFloat("variable.life", lasts(name));
  map.setFloat("variable.column", cell % columns);
  map.setFloat("variable.row", Math.floor(cell / columns));
  return {
    id: `kingdomsatwar:vault_${VAULTS[name].sheet ?? name}`, map, roll: roll * RAD, cell, rest, even: often(name) * STEP / 10 / lasts(name),
    dir: { x: -sinZ * sinY, y: cosZ, z: sinZ * cosY }, across: { x: cosY, y: 0, z: sinY }, along: { x: -cosZ * sinY, y: -sinZ, z: cosZ * cosY },
    // zu sehen, solange der Blick höchstens so weit daneben geht: halber Bildschirm, halbes Bild und was man bis zum nächsten Mal weiterdreht
    edge: Math.cos(Math.min(180, 70 + Math.atan(Math.max(width, height) / 100) / RAD) * RAD),
  };
}
const hung = {};
export const pictures = name => (hung[name] ??= VAULTS[name].pictures.map(row => hang(name, VAULTS[name].columns, row)));

/** Wohin die rechte Seite eines Bilds zeigt (vom Betrachter aus), wenn es um `turn` gedreht ist. */
export function rightOf({ roll, across, along }, turn = 0) {
  const s = Math.sin(roll + turn), c = Math.cos(roll + turn);
  return { x: s * along.x - c * across.x, y: s * along.y - c * across.y, z: s * along.z - c * across.z };
}

// ------------------------------------------------------------------------------------------------------------------ Stimmungen
const moods = new Map();
const mood = id => moods.get(id) ?? moods.set(id, { flare: 0, reveal: 0, sunrise: 0, eclipse: 0, goal: {} }).get(id);
on("sky_mood", ({ dimension, flare, ...goal }) => {
  const m = mood(typeof dimension === "string" ? dimension : dimension.id);
  if (flare) m.flare = Math.max(m.flare, clamp(flare));
  Object.assign(m.goal, goal);
});
/** Ein Schritt weiter: Das Aufflammen klingt ab wie in Java, die Gestalten blenden in etwa zwei Sekunden über. */
function pass(m) {
  m.flare = m.flare < 0.02 ? 0 : m.flare * Math.exp(-1.1 * STEP / 20);
  for (const [name, value] of Object.entries(m.goal)) m[name] += Math.max(-STEP / 40, Math.min(STEP / 40, clamp(value) - m[name]));
}

// ------------------------------------------------------------------------------------------------------------------ Abgrund
/** Helligkeit eines Risses: Er atmet, flackert fein und flammt ab und zu auf. */
function rift([bright, phase, speed, period], seconds) {
  const since = (seconds + phase * 7) % period, flame = since < 0.25 ? since / 0.25 : Math.exp(-(since - 0.25) * 1.6);
  return clamp(bright * (0.84 + 0.11 * Math.sin(seconds * speed + phase) + 0.05 * Math.sin(seconds * 2.3 + phase * 1.7) + 0.35 * flame));
}

// ------------------------------------------------------------------------------------------------------------------ Feenreich, Schattenwelt, Leere
const SUN = 0, MOON = 2;
/** Sonne und Mond hängen vor allem, was weiter weg ist als FAR: Steht dort ein Berg oder ein Wald davor, sind sie eben untergegangen. */
function hidden(player, head, { cell, dir }) {
  if (cell !== SUN && cell !== MOON) return false;
  try {
    return struck(player.dimension, { x: head.x + dir.x * FAR, y: head.y + dir.y * FAR, z: head.z + dir.z * FAR }, dir, 84, { passable: true }) !== undefined;
  } catch {
    return false;                                                    // dort ist nichts geladen
  }
}
/** Im dichten Nebel sieht man keine Sterne: so viel bleibt von ihnen */
const clearness = player => clamp((ask("sight", { player }, 144) - 40) / 60);
/** Sterne funkeln, Mond und Abendsonne atmen kaum merklich. */
const twinkle = ([bright, deep, speed, phase, red, green, blue], seconds) => ({ glow: clamp(bright * (1 - deep * (0.5 + 0.5 * Math.sin(seconds * speed + phase)))), color: { red, green, blue } });

// ------------------------------------------------------------------------------------------------------------------ Schöpfung
const WHEEL = 0, HALO = 12;
function light({ cell, rest: [bright, , breathe, revealed, sun] }, index, seconds, { flare, reveal, sunrise, eclipse }) {
  let glow = bright * (0.88 + 0.12 * Math.sin(seconds * breathe * 2 + index * 1.7));
  glow *= sun ? sunrise : revealed ? reveal * (1 - sunrise) : 1 + 0.35 * reveal;
  if (glow < 0.01) return undefined;                                 // was noch nicht da ist, flammt auch nicht auf
  glow = clamp(glow * (1 - 0.85 * eclipse) + flare * 0.35 * (1 - eclipse));
  const pale = reveal * (1 - sunrise);
  const color = sun ? { red: 1, green: cell === HALO ? 0.62 : 0.86, blue: cell === HALO ? 0.3 : 0.55 }
    : cell === WHEEL || cell === HALO ? { red: 1 - 0.15 * pale, green: 1 - 0.25 * pale - 0.2 * sunrise, blue: 1 - 0.5 * sunrise }
      : { red: 1, green: 1 - 0.18 * sunrise, blue: 1 - 0.45 * sunrise };
  return { glow, color };
}

// ------------------------------------------------------------------------------------------------------------------ Zeigen
function show(player, head, view, move, speed, picture, glow, color = WHITE, turn = 0) {
  const { dir, map } = picture;
  if (glow < 0.01 || view.x * dir.x + view.y * dir.y + view.z * dir.z < picture.edge) return 0;
  map.setVector3("variable.right", rightOf(picture, turn));
  map.setVector3("variable.move", move);
  map.setFloat("variable.speed", speed);
  map.setFloat("variable.alpha", glow * picture.even);
  map.setColorRGB("variable.color", color);
  try {
    player.spawnParticle(picture.id, { x: head.x + dir.x * FAR, y: head.y + dir.y * FAR, z: head.z + dir.z * FAR }, map);
    return 1;
  } catch {
    return 0;                                                        // über oder unter der Welt
  }
}

/** Zeigt einem Spieler den Himmel seiner Welt; gibt zurück, wie viele Bilder es waren. */
export function paint(player, now = system.currentTick) {
  const id = player.dimension.id, name = SKIES[id], wish = name && setting(player, "particles");
  if (!name || wish === "none") return 0;
  const { at: head, move: own } = eye(player), view = player.getViewDirection(), pace = Math.hypot(own.x, own.y, own.z);
  // die Bilder wandern mit ihm mit, sonst blieben sie beim Laufen zurück
  const move = pace < 0.0005 ? { x: 0, y: 1, z: 0 } : { x: own.x / pace, y: own.y / pace, z: own.z / pace }, speed = pace < 0.0005 ? 0 : pace * 20;
  const seconds = (now % 1728000) / 20, m = mood(id), clear = name === "creation" ? 1 : clearness(player);
  if (!clear) return 0;
  let shown = 0;
  pictures(name).forEach((picture, i) => {
    if (wish === "few" && picture.rest[0] < 0.7) return;             // auf schwachen Handys nur die großen, hellen
    if (name === "abyss") {
      shown += show(player, head, view, move, speed, picture, rift(picture.rest, seconds) * clear);
      if (m.flare > 0.05) shown += show(player, head, view, move, speed, picture, m.flare * (0.75 + 0.25 * picture.rest[0]), { red: 1, green: 0.92, blue: 0.85 });
      return;
    }
    if (name !== "creation") {
      const { glow, color } = twinkle(picture.rest, seconds);
      if (!hidden(player, head, picture)) shown += show(player, head, view, move, speed, picture, glow * clear, color);
      return;
    }
    const lit = light(picture, i, seconds, m), spin = picture.rest[1] * (picture.cell === WHEEL ? 1 + 1.5 * m.reveal : 1);
    if (lit) shown += show(player, head, view, move, speed, picture, lit.glow, lit.color, (seconds * spin % 360) * RAD);
  });
  return shown;
}

let beat = 0;
every(STEP, () => {
  beat++;
  for (const m of moods.values()) pass(m);
  for (const player of everyone()) {
    const name = SKIES[player.dimension.id];
    if (name && beat % often(name) === 0) paint(player);
  }
}, "Gemalter Himmel");
