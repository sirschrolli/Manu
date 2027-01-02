// Die Reiche auf der Landkarte: wo ihre Burgen stehen und wem ein Ort gehört. Vier große Reiche liegen rings um den Ursprung (900 bis 2.400 Blöcke,
// jedes in seinem Viertel), dazu in jedem Feld von 1.024 Blöcken ein kleineres. Alles folgt allein aus dem Startwert der Welt.
import { SITES } from "./generated/sites.js";
import { CELL, cellPlaces, isSettled } from "./places.js";
import { Dice } from "./random.js";

export const REALM_CELL = 1024;
const JITTER = REALM_CELL / 2 - 150, CLEAR = 640;
/** Wie weit das Land eines Sitzes reicht (gewichtet beim Teilen der Welt) */
const REACH = { keep: 0.8, castle: 1, fortress: 1.25, stronghold: 1.6 };
const seats = new Map();
/** Sitze, die im Meer lägen oder keinen Platz fanden: gemerkt bis zum Neustart, danach sagt es das Verzeichnis (`sunken`) */
export const drowned = new Set();
/** Wo die Burg eines kleineren Reichs entstehen wird: Kennung -> { x, z } (yard.js trägt es ein) */
export const plots = new Map();
let great;

const castles = () => SITES.realm_castle.variants;
function seat(id, index, x, z) {
  const { info, name } = castles()[index];
  return { id, variant: index, x, z, great: info.great, design: name, seat: info.seat, reach: REACH[info.seat] ?? 1, info };
}

/** Die Stammburgen der vier großen Reiche. */
export function greatSeats() {
  if (!great) {
    const dice = new Dice(0x7ea1), base = dice.next() * Math.PI * 2;
    great = castles().map((c, i) => [c, i]).filter(([c]) => c.info.great).map(([c, i], k) => {
      const angle = base + (k * Math.PI) / 2 + (dice.next() - 0.5) * 1.1, r = dice.range(900, 2000);
      return seat(c.info.realm, i, Math.round(Math.cos(angle) * r), Math.round(Math.sin(angle) * r));
    });
  }
  return great;
}

/** Der Sitz des kleineren Reichs in einem Feld; undefined, wo eine Stammburg zu nah ist oder nur Meer liegt. */
export function lesserSeat(cellX, cellZ) {
  const key = `${cellX},${cellZ}`;
  if (!seats.has(key)) {
    const dice = new Dice(0x5ea7, cellX, cellZ);
    const x = cellX * REALM_CELL + REALM_CELL / 2 + dice.range(-JITTER, JITTER), z = cellZ * REALM_CELL + REALM_CELL / 2 + dice.range(-JITTER, JITTER);
    const small = castles().map((c, i) => [c, i]).filter(([c]) => !c.info.great);
    const near = greatSeats().some(g => Math.hypot(g.x - x, g.z - z) < CLEAR) || Math.hypot(x, z) < 300;
    seats.set(key, near ? undefined : seat(`r_${cellX}_${cellZ}`, dice.pick(small)[1], x, z));
  }
  const found = seats.get(key);
  return found && !sunken(found) ? found : undefined;
}
/** Sein Feld ist bebaut, eine Burg steht dort aber nicht: Dieses Reich gibt es nicht. (Sonst tauchte es nach jedem Neustart wieder auf – ohne Burg, nicht zu
 *  erobern, aber mit Land, Grenztürmen und Heerhaufen.) */
function sunken(seat) {
  if (drowned.has(seat.id)) return true;
  const cx = Math.floor(seat.x / CELL), cz = Math.floor(seat.z / CELL);
  if (seat.safe || !isSettled("overworld", cx, cz)) return false;
  seat.safe = [...cellPlaces("overworld", cx, cz)].some(place => place.kind === "realm_castle" && place.entry.r === seat.id);
  if (!seat.safe) drowned.add(seat.id);
  return !seat.safe;
}

/** Der Sitz eines kleineren Reichs, der in diesem Feld des Verzeichnisses (places.js) liegt */
export function seatIn(cx, cz) {
  const seat = lesserSeat(Math.floor((cx * CELL) / REALM_CELL), Math.floor((cz * CELL) / REALM_CELL));
  return seat && Math.floor(seat.x / CELL) === cx && Math.floor(seat.z / CELL) === cz ? seat : undefined;
}

/** Alle Sitze, die für einen Ort in Frage kommen. */
export function seatsAround(x, z, cells = 2) {
  const cx = Math.floor(x / REALM_CELL), cz = Math.floor(z / REALM_CELL), out = greatSeats().filter(g => !drowned.has(g.id));
  for (let i = -cells; i <= cells; i++) {
    for (let j = -cells; j <= cells; j++) {
      const found = lesserSeat(cx + i, cz + j);
      if (found) out.push(found);
    }
  }
  return out;
}

/** Das Reich, dem ein Ort der Oberwelt gehört: der nächste Sitz, gewichtet nach seiner Größe. */
export function ownerAt(x, z) {
  let best, low = Infinity;
  for (const s of seatsAround(x, z)) {
    const score = Math.hypot(s.x - x, s.z - z) / s.reach;
    if (score < low) {
      low = score;
      best = s;
    }
  }
  return best;
}
