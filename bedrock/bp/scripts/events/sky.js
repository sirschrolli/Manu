// Was am Himmel steht: roter Mond, schwarze Sonne, Sternbilder, Sternschnuppen. Den Himmel selbst kann ein Addon nicht umfärben – darum hängen
// hier große Teilchen in 64 Blöcken Abstand an der richtigen Stelle vor dem Himmel, jedes nur für den einen Spieler, der es sieht. Sie werden
// zweimal je Sekunde erneuert (die alten blenden dabei weich aus) und wandern mit ihm mit, damit sie beim Laufen nicht zurückbleiben.
//
//   onSky("blutmond", player => [{ image: "moon", dir, size: 3.6 }, …])   meldet an, was ein Spieler gerade am Himmel sieht (oder nichts)
//   showSky(player, { image, dir, … })                                    zeigt ein Bild einmal
//
// Ein Bild: { image: Name aus CELLS, dir: Richtung (Länge 1), up: wohin sein oberer Rand zeigt (sonst nach Norden), size: halbe Größe in
// Blöcken oder [Breite, Höhe], color: { red, green, blue }, alpha: Deckkraft, glow: leuchtet auf (sonst deckt es zu), life: Sekunden,
// drift: Bewegung in Blöcken je Sekunde }.
import { MolangVariableMap, system } from "@minecraft/server";
import { cross, len, mul, norm } from "../core/vec.js";
import { every, guard } from "../core/time.js";
import { overworldPlayers } from "./frame.js";

/** So weit weg hängt der Himmel: vor dem Nebel, hinter fast allem, was in der Nähe steht. */
export const FAR = 64;
/** Das Bild textures/kaw/particle/sky.png (tools/kaw/events.py): acht Spalten zu 128 Punkten. */
export const CELLS = {
  halo: 0, moon: 1, corona: 2, ring: 3, streak: 4, shade: 5, star: 6, blast: 7,
  ship: 8, crown: 9, stag: 10, bear: 11, dragon: 12, owl: 13, bow: 14, wolf: 15, anvil: 16, fox: 17, unicorn: 18, raven: 19, shield: 20, sheaf: 21, feather: 22, whale: 23, swan: 24, harp: 25,
};
const WHITE = { red: 1, green: 1, blue: 1 };
const NORTH = { x: 0, y: 0, z: -1 };

/**
 * Zeigt ein Bild irgendwo in der Welt – `where`: ein Spieler (nur er sieht es) oder eine Dimension (alle). `right`: wohin die rechte Seite des
 * Bilds zeigt (es dreht sich um diese Achse zum Betrachter: So liegt ein Schweif an seiner Bahn); `move`: Bewegung in Blöcken je Sekunde.
 */
export function showAt(where, at, { image, right = { x: 1, y: 0, z: 0 }, size = 1, color = WHITE, alpha = 1, glow = true, life = 0.5, move }) {
  const [width, height] = Array.isArray(size) ? size : [size, size];
  const speed = move ? len(move) : 0, cell = CELLS[image];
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

/** Zeigt ein Bild am Himmel. */
export function showSky(player, { dir, up = NORTH, drift, far = FAR, life = 1.1, ...picture }) {
  // rechts im Bild: senkrecht zum Blick und zur Richtung nach oben
  const right = norm(cross(dir, up));
  const head = player.getHeadLocation(), own = player.getVelocity();
  const move = { x: own.x * 20 + (drift?.x ?? 0), y: own.y * 20 + (drift?.y ?? 0), z: own.z * 20 + (drift?.z ?? 0) };
  showAt(player, { x: head.x + dir.x * far, y: head.y + dir.y * far, z: head.z + dir.z * far },
    { ...picture, life, move, right: len(right) < 0.5 ? { x: 1, y: 0, z: 0 } : right });
}

const painters = [];
export const onSky = (name, fn) => void painters.push({ name, fn: guard(`Himmel ${name}`, fn) });

/** Verdeckt etwas Festes diese Stelle des Himmels (ein Berg hinter dem Bild; was davor steht, verdeckt es von selbst)? */
export function hidden(player, dir) {
  try {
    const head = player.getHeadLocation();
    const from = { x: head.x + dir.x * FAR, y: head.y + dir.y * FAR, z: head.z + dir.z * FAR };
    const range = player.dimension.heightRange;
    if (from.y >= range.max || from.y <= range.min) return false;
    return !!player.dimension.getBlockFromRay(from, dir, { maxDistance: 96 });
  } catch {
    return false;
  }
}

every(10, () => {
  if (!painters.length) return;
  for (const player of overworldPlayers()) {
    const view = player.getViewDirection();
    for (const { fn } of painters) {
      for (const picture of fn(player, system.currentTick) ?? []) {
        // was weit hinter dem Rücken steht, braucht niemand
        const { dir } = picture;
        if (view.x * dir.x + view.y * dir.y + view.z * dir.z < -0.35) continue;
        if (dir.y > 0.02 && !hidden(player, dir)) showSky(player, picture);
      }
    }
  }
}, "Himmel");
