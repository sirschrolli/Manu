// Was geladen bleibt: Ist ein Herr in seiner Siedlung (oder auf seiner Großbaustelle), steht sie nirgends still – sonst rührten sich am Handy die Leute am
// anderen Ende nicht mehr. Dazu der Abschnitt, an dem die Baumeister gerade arbeiten: Eine Burg reicht weiter, als man sieht.
import { system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { every } from "../core/time.js";
import { bounds, planOf } from "./plans.js";
import { dimensionOf, greatSite, radius, ruled, towns } from "./state.js";
import { workOf } from "./work.js";

const FAR = 56, NEAR = 24, RIM = 18, AROUND = 64;
/** So viele Chunks (von den 300 dieses Pakets) bleiben frei für Ankünfte, Kämpfe und Dungeons, auch wenn mehrere Herren zugleich daheim sind. Wessen Siedlung
 *  dann nicht mehr hineinpasst, bei dem rührt sich nur, was er selbst geladen hält – bis wieder Platz ist. */
const SPARE = 100;
const chunks = ([x0, z0, x1, z1]) => ((x1 >> 4) - (x0 >> 4) + 1) * ((z1 >> 4) - (z0 >> 4) + 1);
/** Name des Bereichs -> sein Kasten als Text */
const open = new Map();

/** Bestimmt, was von dieser Siedlung geladen sein soll, und richtet es ein. (Eine gewöhnliche Baustelle nur, wenn sie über den Kasten um das Banner hinausreicht: am Rand einer Stadt.) */
export function cover(town) {
  const dimension = dimensionOf(town), [x, , z] = town.banner, r = Math.min(radius(town), FAR), wanted = {};
  const lords = town.up ? everyone().filter(p => p.isValid && p.dimension.id === dimension.id && ruled(p.id).includes(town)).map(p => p.location) : [];
  const beyond = ({ x0, x1, z0, z1 }) => x0 < x - r || x1 > x + r || z0 < z - r || z1 > z + r;
  const site = town.sites[0], work = site && lords.length && planOf(site) && (greatSite(site) || beyond(bounds(site))) ? workOf(town, site) : undefined;
  const home = lords.some(p => Math.hypot(p.x - x, p.z - z) < r + NEAR), there = work && lords.some(p => p.x > work.box.x0 - AROUND && p.x < work.box.x1 + AROUND && p.z > work.box.z0 - AROUND && p.z < work.box.z1 + AROUND);
  if (home || there) wanted[`kaw_town_${town.id}`] = [x - r, z - r, x + r, z + r];
  if (work && (home || there)) wanted[`kaw_site_${town.id}`] = [work.place.x0 - RIM, work.place.z0 - RIM, work.place.x1 + RIM, work.place.z1 + RIM];
  const manager = world.tickingAreaManager;
  for (const name of [`kaw_town_${town.id}`, `kaw_site_${town.id}`]) {
    const box = wanted[name], text = box?.join(" ");
    if (open.get(name) === text) continue;
    open.delete(name);
    if (manager.hasTickingArea(name)) manager.removeTickingArea(name);
    if (!box) continue;
    const options = { dimension, from: { x: box[0], y: 0, z: box[1] }, to: { x: box[2], y: 0, z: box[3] } };
    if (!manager.hasCapacity(options) || manager.chunkCount + chunks(box) + SPARE > manager.maxChunkCount) continue;
    open.set(name, text);
    manager.createTickingArea(name, options).catch(() => open.delete(name));
  }
}
every(100, () => {
  const all = towns(), ids = new Set(all.map(town => String(town.id)));
  all.forEach(cover);
  // eine aufgelöste Siedlung hält nichts mehr
  for (const name of [...open.keys()]) {
    if (ids.has(name.replace(/^kaw_(town|site)_/, ""))) continue;
    open.delete(name);
    if (world.tickingAreaManager.hasTickingArea(name)) world.tickingAreaManager.removeTickingArea(name);
  }
}, "Siedlungen laden");

// was eine frühere Sitzung geladen hielt, geht wieder zu
world.afterEvents.worldLoad.subscribe(() => system.runTimeout(() => {
  for (const { identifier } of world.tickingAreaManager.getAllTickingAreas()) if (/^kaw_(town|site)_/.test(identifier) && !open.has(identifier)) world.tickingAreaManager.removeTickingArea(identifier);
}, 60));
