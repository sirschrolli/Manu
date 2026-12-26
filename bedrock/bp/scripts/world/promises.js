// Versprochenes aus einer früheren Fassung: Eine Karte, ein Auftrag oder ein Gerücht weist auf ein Bauwerk, das der Weltgenerator nach der Lostabelle von damals dort gesetzt hätte.
// Heute setzt er auf demselben Fleck etwas anderes oder nichts. Versprochen ist versprochen: Es entsteht genau dort, in der Spielart und Drehung von damals, und das Neue weicht –
// solange sich darin noch niemand umgesehen und an der Stelle niemand gebaut hat. Sonst verlegt es der Bauhof ins nächste freie Feld, und die Karte folgt (places.js: `forward`).
//
//   await honour(place, told, look)      // told: was die frühere Tabelle hier setzte (grid.js: `formerly`); look(): Steht es vielleicht doch schon? Gibt den fertigen Ort zurück;
//                                        // undefined: Hier geht es nicht. Wirft NotNow, solange jemand zusähe.
import { system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyoneIn } from "../core/everyone.js";
import { found, levelOf } from "./borders.js";
import { isFresh } from "./era.js";
import { foretell } from "./grid.js";
import { Relief } from "./ground.js";
import { DEEP } from "./layers.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { swept } from "./mines.js";
import { work } from "./pace.js";
import { patch } from "./patch.js";
import { cellPlaces, enter, Place, placesNear, STANDING, strike } from "./places.js";
import { belongs, raze } from "./remains.js";
import { levelAt } from "./spot.js";
import { lived } from "./torn.js";

const OVERWORLD = "minecraft:overworld";
/** Näher als so viele Blöcke wird vor niemandem etwas abgetragen; so weit ringsum muss alles geladen sein; so weit wird neben dem Bauwerk noch geebnet (patch.js) */
const EYES = 80, AROUND = 16, BESIDE = 9;
/** Mehr Gebautes unter seinem Grundriss heißt: Hier hat jemand gebaut */
const BUILT = 0.05;
const grow = (b, by) => ({ x0: b.x0 - by, z0: b.z0 - by, x1: b.x1 + by, z1: b.z1 + by });
const meets = (a, b) => a.x0 <= b.x1 && a.x1 >= b.x0 && a.z0 <= b.z1 && a.z1 >= b.z0;
const away = ({ x0, z0, x1, z1 }) => Math.min(...everyoneIn(OVERWORLD).map(({ location: { x, z } }) => Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1))));
const keysOf = ({ x0, z0, x1, z1 }) => {
  const out = [];
  for (let cx = x0 >> 4; cx <= x1 >> 4; cx++) for (let cz = z0 >> 4; cz <= z1 >> 4; cz++) out.push(`${cx},${cz}`);
  return out;
};

export async function honour(place, told, look) {
  const { dimension, kind, key } = place, [cell, slot] = key.split("/"), [cx, cz] = cell.split(",").map(Number), { layer, variant, q = 0, x, z, box } = told, deep = DEEP.has(kind);
  const now = await work(foretell(dimension, layer, cx, cz, { old: true }), "Vorhersage"), other = now?.natural && meets(now.box, grow(box, 3)) ? now : undefined;
  const refuse = (...why) => void trace("Wort nicht gehalten", kind, x, z, ...why);
  const whole = other ? { x0: Math.min(box.x0, other.box.x0), z0: Math.min(box.z0, other.box.z0), x1: Math.max(box.x1, other.box.x1), z1: Math.max(box.z1, other.box.z1) } : box;
  return withLoaded(dimension, grow(whole, AROUND), async () => {
    const there = await look();
    if (there) return there;
    // (die Anker melden sich, und Pflanzen und Marken kommen als Letztes)
    await system.waitTicks(40);
    await swept(dimension, keysOf(whole));
    if (other) {
      const known = [...cellPlaces("overworld", cx, cz)].find(p => p.standing && p.kind === other.kind && Math.hypot(p.x - other.x, p.z - other.z) < 12);
      if (known?.entry.w?.length) return refuse("dort war schon jemand", known.kind);
      const fresh = new Set(keysOf(other.box).filter(at => isFresh(dimension, ...at.split(",").map(Number)))), here = fresh.size && (await work(found(dimension, other, cx, cz, fresh), "Nachsehen"));
      if (here) {
        if (away(other.box) < EYES) throw new NotNow(`${kind}: Davor steht jemand`);
        if (!(await raze(here.shape, fresh))) return refuse("darin wohnt jemand", other.kind);
        if (known) strike("overworld", cx, cz, known.key.split("/")[1]);
        trace("weicht einem Versprechen", other.kind, other.x, other.z);
      }
    }
    const rival = placesNear(dimension, { x: (box.x0 + box.x1) / 2, z: (box.z0 + box.z1) / 2 }, 320, undefined, true).find(p => p.id !== place.id && DEEP.has(p.kind) === deep && meets(p.box, box));
    if (rival) return refuse("im Weg steht", rival.kind);
    let [y] = await work(levelOf(dimension, told), "Höhe");
    if (!deep) {
      const relief = new Relief(dimension), at = await work(levelAt(kind, variant, { dimension, relief, x, z, size: [box.x0 - x, box.z0 - z, box.x1 - x, box.z1 - z] }), "Höhe");
      if (!at) return refuse("kein Grund dafür");
      if ((await work(relief.scan(box.x0, box.z0, box.x1, box.z1, 3), "Nachsehen")).built > BUILT) return refuse("hier ist gebaut");
      ({ y } = at);
    }
    const shape = new Place("overworld", key, { k: kind, v: variant, p: [x, y, z], ...(q && { q }), s: STANDING }), { y0, y1 } = shape.box;
    const sign = await work(lived(dimension, [{ ...grow(box, 3), y0: y0 - 2, y1: y1 + 6 }], belongs(shape)), "Nachsehen");
    if (sign) return refuse("hier wohnt jemand", sign);
    const touched = await patch(shape, new Set(keysOf(grow(box, BESIDE))));
    // (was sich Karte und Auftrag dazu gemerkt haben, bleibt)
    const { g, m, q: before, ...kept } = place.entry, real = enter("overworld", cx, cz, { ...kept, ...shape.entry, f: touched }, slot);
    trace("Wort gehalten", kind, variant, x, y, z, "gedreht", q);
    emit("place_built", { place: real });
    return real;
  }, "bau");
}
