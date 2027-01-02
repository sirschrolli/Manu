// Woher Kobolde kommen (3.4.2): Wer unter Tage unterwegs ist – in Höhlen wie in den Gängen, die er selbst gräbt, auch hell erleuchtet –, bei dem wühlt sich mitunter ein Kobold aus dem Gestein,
// ein paar Schritte hinter ihm, wo er gerade nicht hinsieht. Seit Java 1.1 im Mittel gut alle vier Minuten (vorher alle sieben), aber nur, solange man wirklich unterwegs ist (depths.js), nie auf
// Gebautem, nie, wenn schon einer in der Nähe ist, und nur, wo er auch bis zu einem käme.
import { reachable } from "../../core/walk.js";
import { dist, rand } from "../../core/vec.js";
import { encounters, floor, Pace, sees } from "./depths.js";
import { digUp } from "./kobold.js";

const KOBOLD = "kingdomsatwar:kobold";
/** In diesem Umkreis darf noch kein Kobold sein; so weit weg kommt er heraus. */
const CROWD = 40, NEAR = 6, FAR = 13;
const crowded = (player, crowd) => player.dimension.getEntities({ type: KOBOLD, location: player.location, maxDistance: crowd }).length > 0;

/** Mischt eine Liste. */
export function shuffled(list) {
  for (let i = list.length - 1; i > 0; i--) {
    const j = Math.floor(Math.random() * (i + 1));
    [list[i], list[j]] = [list[j], list[i]];
  }
  return list;
}

/**
 * Lässt bei einem Spieler einen Kobold aus dem Boden kommen und gibt ihn zurück (nichts: Es ist schon einer da, oder es findet sich kein Fleck) – sechs bis dreizehn Schritte entfernt, wo er
 * nicht hinsieht, am liebsten hinter ihm. In einem schmalen Gang ist es so der Fleck hinter einem.
 */
export function* emerge(player, crowd = CROWD) {
  const { dimension } = player, home = { ...player.location };
  if (crowded(player, crowd)) return undefined;
  const behind = [], aside = [], view = player.getViewDirection();
  // (nur, wohin man zu Fuß käme: nicht in eine abgeschlossene Blase im Fels)
  for (const spot of yield* reachable(dimension, home, { far: 24, limit: 700 })) {
    const x = spot.x - Math.floor(home.x), z = spot.z - Math.floor(home.z), square = x * x + z * z;
    if (square >= NEAR * NEAR && square <= FAR * FAR && Math.abs(spot.y - home.y) <= 3.5) (view.x * x + view.z * z < 0 ? behind : aside).push(spot);
  }
  let looks = 0;
  for (const spot of [...shuffled(behind), ...shuffled(aside)]) {
    if (++looks % 8 === 0) yield;
    if (!player.isValid || player.dimension.id !== dimension.id || looks > 160) return undefined;
    if (!floor(dimension, spot) || sees(player, spot) || dist(player.location, spot) < NEAR - 1) continue;
    return crowded(player, crowd) ? undefined : digUp(dimension, { x: spot.x + 0.5, y: spot.y, z: spot.z + 0.5 }, rand(0, 360));
  }
  return undefined;
}

/** Erst nach vierzig Sekunden unterwegs, dann alle zwanzig eins zu fünf, danach zweieinhalb Minuten Ruhe: im Mittel gut vier Minuten. */
export const pace = () => new Pace(40, 20, 5, 150);
/** Spieler -> sein Takt (für Proben) */
export const paces = encounters("Kobolde", pace, emerge);
