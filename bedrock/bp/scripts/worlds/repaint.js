// Land aus früheren Fassungen (bis 1.0.7) trägt überall dasselbe Violett oder Grün: Es bekommt die Farben seiner Gegenden (tint.js), Scholle für Scholle, sobald jemand
// in die Nähe kommt – sonst verliefe mitten durch die Wiese eine Kante. Was da schon stand, wird beim ersten Start mit dieser Fassung vermerkt; neue Welten haben nichts davon.
import { world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { NotNow, withLoaded } from "../world/load.js";
import { hurrying, turn, work } from "../world/pace.js";
import { NONE, SIDE } from "./piece.js";
import { realmOf } from "./realms.js";
import { pieceOf, settled } from "./settle.js";
import { tint } from "./tint.js";

/** Blätter wie in settle.js (32 × 32 Schollen): „1“ = hier steht noch Gras ohne Farbe */
const KEY = "kaw:farbe", SHEET = 32;
/** So weit (Schollen) sucht es rings um jeden Spieler; so hoch ragen Kronen über ihren Boden */
const REACH = 2, CROWN = 32;
/** Kantenlänge der Stücke, die auf einmal gefärbt werden: so fein kennt das Land seine Gegenden */
const CELL = 4;

const sheets = new Map();
const keyOf = (realm, sx, sz) => `${KEY}/${realm.name}/${Math.floor(sx / SHEET)},${Math.floor(sz / SHEET)}`;
const slot = (sx, sz) => (sx & (SHEET - 1)) * SHEET + (sz & (SHEET - 1));
function sheet(key) {
  if (!sheets.has(key)) sheets.set(key, world.getDynamicProperty(key) ?? "");
  return sheets.get(key);
}
/** Fehlt dieser Scholle noch ihre Farbe? */
export const pale = (realm, sx, sz) => sheet(keyOf(realm, sx, sz))[slot(sx, sz)] === "1";
export function setPale(realm, sx, sz, on) {
  const key = keyOf(realm, sx, sz), cells = [...sheet(key).padEnd(SHEET * SHEET, "0")];
  cells[slot(sx, sz)] = on ? "1" : "0";
  const text = cells.includes("1") ? cells.join("") : "";
  sheets.set(key, text);
  world.setDynamicProperty(key, text || undefined);
}

let begun = false;
function begin() {
  begun = true;
  if (world.getDynamicProperty(KEY)) return;
  for (const id of world.getDynamicPropertyIds()) {
    const found = /^kaw:boden\/((?:shadow|fae)\/-?\d+,-?\d+)$/.exec(id);
    if (found) world.setDynamicProperty(`${KEY}/${found[1]}`, String(world.getDynamicProperty(id)).replace(/[1-9]/g, "1"));
  }
  world.setDynamicProperty(KEY, 1);
}

function* paint(realm, dimension, { X, Z, layers }) {
  for (let chunk = 0; chunk < 16; chunk++) {
    const cx = (chunk >> 2) * 16, cz = (chunk & 3) * 16;
    yield* turn(dimension, X + cx + 8, Z + cz + 8, 3 * layers.length);
    for (const [k, { top }] of layers.entries()) {
      // (Kronen ragen über den Rand einer schwebenden Insel hinaus: darum dort überall dieselben Schichten)
      const high = k ? Math.max(...top) : 0, low = k ? top.reduce((least, h) => (h === NONE ? least : Math.min(least, h)), 999) : 0;
      if (high === NONE) continue;
      for (let a = cx; a < cx + 16; a += CELL) {
        for (let c = cz; c < cz + 16; c += CELL) {
          let y0 = low, y1 = high;
          if (!k) {
            y0 = 999, y1 = NONE;
            for (let x = a; x < a + CELL; x++) for (let z = c; z < c + CELL; z++) y0 = Math.min(y0, top[x * SIDE + z]), y1 = Math.max(y1, top[x * SIDE + z]);
          }
          yield* tint(realm, dimension, { x0: X + a, y0: y0 - 1, z0: Z + c, x1: X + a + CELL - 1, y1: y1 + CROWN, z1: Z + c + CELL - 1 });
        }
      }
    }
  }
  return true;
}
async function repaint(realm, sx, sz) {
  const piece = await pieceOf(realm, sx, sz), dimension = world.getDimension(realm.id);
  const whole = await withLoaded(dimension, { x0: piece.X, z0: piece.Z, x1: piece.X + SIDE - 1, z1: piece.Z + SIDE - 1 }, () => work(paint(realm, dimension, piece), "Farbe der Gegend"), "farbe");
  if (whole) setPale(realm, sx, sz, false);
}

let busy = false;
every(40, () => {
  if (!begun) begin();
  if (busy || hurrying()) return;
  let best;
  for (const player of everyone()) {
    const realm = player.isValid ? realmOf(player.dimension) : undefined;
    if (realm?.name !== "shadow" && realm?.name !== "fae") continue;
    const { x, z } = player.location, px = Math.floor(x / SIDE), pz = Math.floor(z / SIDE);
    for (let sx = px - REACH; sx <= px + REACH; sx++) {
      for (let sz = pz - REACH; sz <= pz + REACH; sz++) {
        const far = Math.hypot(sx * SIDE + SIDE / 2 - x, sz * SIDE + SIDE / 2 - z);
        if ((!best || far < best.far) && pale(realm, sx, sz) && settled(realm, sx * SIDE, sz * SIDE)) best = { realm, sx, sz, far };
      }
    }
  }
  if (!best) return;
  busy = true;
  repaint(best.realm, best.sx, best.sz).catch(error => error instanceof NotNow || report("Farbe der Gegend", error)).finally(() => (busy = false));
}, "Farbe der Gegenden");
