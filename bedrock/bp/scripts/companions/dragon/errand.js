// Weit fort von jedem Spieler steht für Wesen die Zeit still: Bedrock lässt nur vier Chunks rings um jeden leben (in Java sind es zehn), auf einem Realm lässt sich
// das nicht ändern. Das Drachenhorn aber schickt Drachen bis zu 160 Blöcke weit – sie blieben auf halbem Weg in der Luft stehen. Darum nimmt ein Drache auf einem
// Kriegsbefehl sein Stück Land mit: drei mal drei Chunks, die ihm vorausgehen, bis er zurück ist.
import { world } from "@minecraft/server";
import { everyoneIn } from "../../core/everyone.js";
import { later, report } from "../../core/time.js";
import { flat } from "../../core/vec.js";

/** So nah an einem Spieler lebt alles von selbst; so viele Ticks fliegt das Land ihm voraus. */
const LIVELY = 48, AHEAD = 20;
/** Drache -> { area, cx, cz } */
const trips = new Map();
let last = 0;

const drop = area => {
  if (world.tickingAreaManager.hasTickingArea(area)) world.tickingAreaManager.removeTickingArea(area);
};
/** Alle zehn Ticks, solange er einen Befehl hat. */
export function takeLand({ id, dragon }) {
  const { dimension, location: at } = dragon, trip = trips.get(id);
  if (everyoneIn(dimension.id).some(player => flat(player.location, at) < LIVELY)) return leaveLand(id);
  const v = dragon.getVelocity(), cx = Math.floor((at.x + v.x * AHEAD) / 16), cz = Math.floor((at.z + v.z * AHEAD) / 16);
  if (trip?.cx === cx && trip.cz === cz) return undefined;
  const manager = world.tickingAreaManager, area = `kaw_drache_${++last}`;
  const options = { dimension, from: { x: (cx - 1) * 16, y: 0, z: (cz - 1) * 16 }, to: { x: (cx + 1) * 16 + 15, y: 0, z: (cz + 1) * 16 + 15 } };
  try {
    if (!manager.hasCapacity(options)) return undefined;
    manager.createTickingArea(area, options).catch(() => undefined);
    trips.set(id, { area, cx, cz });
    if (trip) later(20, () => drop(trip.area), "Land des Drachen");          // (erst wenn das neue da ist)
  } catch (error) {
    report("Land des Drachen", error);
  }
  return undefined;
}
/** Er ist zurück, oder der Befehl ist aufgehoben. */
export function leaveLand(id) {
  const trip = trips.get(id);
  if (!trip) return;
  trips.delete(id);
  drop(trip.area);
}
