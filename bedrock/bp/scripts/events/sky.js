// Was am Himmel steht: roter Mond, schwarze Sonne, Sternbilder, Sternschnuppen. Den Himmel selbst kann ein Addon nicht umfärben – darum hängen
// hier große Teilchen in 64 Blöcken Abstand an der richtigen Stelle vor dem Himmel, jedes nur für den einen Spieler, der es sieht. Sie werden
// viermal je Sekunde erneuert (die alten blenden dabei weich aus) und wandern mit ihm mit (core/drift.js), damit sie beim Laufen nicht zurückbleiben.
//
//   onSky("blutmond", player => [{ image: "moon", dir, size: 3.6 }, …])   meldet an, was ein Spieler gerade am Himmel sieht (oder nichts)
//   showSky(player, { image, dir, … })                                    zeigt ein Bild einmal
//
// Ein Bild: { image: Name aus CELLS oder Nummer, dir: Richtung (Länge 1), up: wohin sein oberer Rand zeigt (sonst nach Norden), size: halbe Größe in
// Blöcken oder [Breite, Höhe], color: { red, green, blue }, alpha: Deckkraft, glow: leuchtet auf (sonst deckt es zu), life: Sekunden,
// drift: Bewegung in Blöcken je Sekunde }.
import { MolangVariableMap, system, world } from "@minecraft/server";
import { eye } from "../core/drift.js";
import { wallAt } from "../core/ray.js";
import { cross, dot, len, mul, norm } from "../core/vec.js";
import { every, guard } from "../core/time.js";
import { overworldPlayers } from "./frame.js";

/** So weit weg hängt der Himmel: vor dem Nebel, hinter fast allem, was in der Nähe steht. */
export const FAR = 64;
/** Das Bild textures/kaw/particle/sky.png (tools/kaw/events.py): acht Spalten zu 128 Punkten; ab 8 die Sterne der Sternbilder, ab 26 ihre Linien. */
export const CELLS = { halo: 0, moon: 1, corona: 2, ring: 3, streak: 4, shade: 5, star: 6, blast: 7, beam: 44, circle: 45, pennant: 46, spark: 47 };
const WHITE = { red: 1, green: 1, blue: 1 };
const NORTH = { x: 0, y: 0, z: -1 };
/** So oft wird der Himmel erneuert (Ticks), so lange steht ein Bild (Sekunden). Ein leuchtendes schwillt an und ab wie sin²: Zwei bis drei überlappen sich, und zusammen sind sie immer
 *  gleich hell (auf ein Fünfundzwanzigstel genau); EVEN macht aus der Summe wieder die Helligkeit von einem. Kürzer, und bei jeder kleinen Verspätung flackerte der Himmel; länger, und
 *  beim Umschwenken zöge jeder Stern eine Spur. Eines, das zudeckt, steht länger: Käme das nächste zu spät, schiene sonst durch, was es verbirgt. */
const STEP = 5, GLOWS = 0.65, COVERS = 0.9, EVEN = STEP / 10 / GLOWS;

/**
 * Zeigt ein Bild irgendwo in der Welt – `where`: ein Spieler (nur er sieht es) oder eine Dimension (alle). `right`: wohin die rechte Seite des
 * Bilds zeigt (es dreht sich um diese Achse zum Betrachter: So liegt ein Schweif an seiner Bahn); `move`: Bewegung in Blöcken je Sekunde.
 */
export function showAt(where, at, { image, right = { x: 1, y: 0, z: 0 }, size = 1, color = WHITE, alpha = 1, glow = true, life = 0.5, move }) {
  const [width, height] = Array.isArray(size) ? size : [size, size];
  const speed = move ? len(move) : 0, cell = CELLS[image] ?? image;
  const map = new MolangVariableMap();
  map.setVector3("variable.right", right);
  map.setVector3("variable.move", speed < 0.01 ? { x: 0, y: 1, z: 0 } : mul(move, 1 / speed));
  map.setFloat("variable.speed", speed < 0.01 ? 0 : speed);
  map.setFloat("variable.width", width);
  map.setFloat("variable.height", height);
  map.setFloat("variable.column", cell % 8);
  map.setFloat("variable.row", Math.floor(cell / 8));
  map.setFloat("variable.alpha", alpha);
  map.setFloat("variable.life", life);
  map.setColorRGB("variable.color", color);
  try {
    where.spawnParticle(glow ? "kingdomsatwar:sky_light" : "kingdomsatwar:sky_disc", at, map);
  } catch {
    // außerhalb der Welt oder nicht geladen
  }
}

/** Rechts im Bild: senkrecht zum Blick und zur Richtung nach oben. */
function rightOf(dir, up) {
  const right = norm(cross(dir, up));
  return len(right) < 0.5 ? { x: 1, y: 0, z: 0 } : right;
}
/** Zeigt ein Bild am Himmel (`from`: wo das Auge ist und wohin es wandert, siehe core/drift.js). */
export function showSky(player, { dir, up = NORTH, drift, far = FAR, life, ...picture }, from = eye(player)) {
  const { at, move: own } = from, move = { x: own.x * 20 + (drift?.x ?? 0), y: own.y * 20 + (drift?.y ?? 0), z: own.z * 20 + (drift?.z ?? 0) };
  showAt(player, { x: at.x + dir.x * far, y: at.y + dir.y * far, z: at.z + dir.z * far },
    { ...picture, life: life ?? (picture.glow === false ? COVERS : GLOWS), move, right: rightOf(dir, up) });
}

const painters = [];
export const onSky = (name, fn) => void painters.push({ name, fn: guard(`Himmel ${name}`, fn) });

/** Verdeckt etwas Festes diese Stelle des Himmels (ein Berg hinter dem Bild; was davor steht, verdeckt es von selbst)? */
export function hidden(player, dir) {
  const head = player.getHeadLocation(), range = player.dimension.heightRange;
  const from = { x: head.x + dir.x * FAR, y: head.y + dir.y * FAR, z: head.z + dir.z * FAR };
  return from.y < range.max && from.y > range.min && wallAt(player.dimension, from, dir, 96) !== undefined;
}

/** Diese Stellen eines großen Bilds werden angesehen (Teile seiner halben Breite und Höhe); bei einem kleinen genügt die Mitte. */
const SPOTS = [[0, 0], [-0.6, 0], [0.6, 0], [0, -0.6], [0, 0.6]], SMALL = 6;
/** Wie viel von ihm frei am Himmel steht (0 bis 1): Vor einem fernen Berg verblasst es, statt vor ihm zu hängen. */
function clearness(player, { dir, up = NORTH, size = 1 }) {
  const [width, height] = Array.isArray(size) ? size : [size, size], right = rightOf(dir, up), top = cross(right, dir);
  const spots = Math.max(width, height) < SMALL ? SPOTS.slice(0, 1) : SPOTS;
  return spots.filter(([a, b]) => {
    const x = a * width / FAR, y = b * height / FAR;
    return !hidden(player, norm({ x: dir.x + right.x * x + top.x * y, y: dir.y + right.y * x + top.y * y, z: dir.z + right.z * x + top.z * y }));
  }).length / spots.length;
}
/** Spieler -> { tick, free: Bild -> wie frei }: Berge laufen nicht davon, zweimal je Sekunde hinsehen genügt. */
const looked = new Map();
function freely(player, picture) {
  const now = system.currentTick, { dir, size } = picture, key = `${[dir.x, dir.y, dir.z].map(v => Math.round(v * 40))}/${size}`;
  let own = looked.get(player.id);
  if (!own || now - own.tick >= 10) looked.set(player.id, (own = { tick: now, free: {} }));
  return (own.free[key] ??= clearness(player, picture));
}

every(STEP, () => {
  if (!painters.length) return;
  for (const player of overworldPlayers()) {
    const pictures = painters.flatMap(({ fn }) => fn(player, system.currentTick) ?? []);
    if (!pictures.length) continue;
    const view = player.getViewDirection(), from = eye(player);
    for (const picture of pictures) {
      // was weit hinter dem Rücken steht, braucht niemand
      const { dir, alpha = 1, glow = true } = picture;
      if (dot(view, dir) < -0.35 || dir.y <= 0.02) continue;
      const free = freely(player, picture);
      if (free) showSky(player, { ...picture, alpha: alpha * free * (glow ? EVEN : 1) }, from);
    }
  }
}, "Himmel");
world.afterEvents.playerLeave.subscribe(({ playerId }) => void looked.delete(playerId));
