// Gegenden laden, in denen kein Spieler ist. Bedrock erlaubt einem Paket 300 Chunks auf einmal – darum wartet hier eins auf das andere.
import { system, world } from "@minecraft/server";
import { report } from "../core/time.js";

let last = 0;
const lines = new Map();
/** So lange darf ein Gebiet laden (Ticks), bevor es noch einmal versucht wird */
const PATIENCE = 400;
/** Pause zwischen zwei Gebieten: Wird ein Chunk im selben Augenblick entladen und wieder verlangt, kommt er auf 1.26.71 nie an */
const PAUSE = 10;

/** Für die Fehlersuche: `watchBuilding(text => …)` erfährt jeden Schritt des Bauhofs. */
let listener;
export const watchBuilding = fn => (listener = fn);
export const trace = (...words) => listener?.(words.join(" "));

async function open(id, options) {
  for (let attempt = 0; attempt < 4; attempt++) {
    const manager = world.tickingAreaManager;
    if (manager.hasCapacity(options)) {
      let loaded = false;
      manager.createTickingArea(id, options).then(() => (loaded = true)).catch(error => report("Ladebereich", error));
      for (let i = 0; i < PATIENCE && !loaded; i += 2) await system.waitTicks(2);
      if (loaded) return;
      trace("lädt nicht, noch einmal", id);
      manager.removeTickingArea(id);
    }
    await system.waitTicks(40);
  }
  throw new Error(`Gebiet ${options.from.x},${options.from.z} … ${options.to.x},${options.to.z} lädt nicht`);
}

/**
 * Lädt den Kasten (Blockkoordinaten), ruft `work` und gibt ihn danach wieder frei. Aufträge derselben `line` laufen nacheinander;
 * verschiedene Themen nehmen verschiedene Reihen, damit sie einander nicht aufhalten.
 */
export function withLoaded(dimension, { x0, z0, x1, z1 }, work, line = "bau") {
  const mine = (lines.get(line) ?? Promise.resolve()).then(async () => {
    const id = `kaw_${line}_${++last}`;
    trace("lade", id, x0, z0, x1, z1);
    await open(id, { dimension, from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } });
    try {
      return await work();
    } finally {
      try {
        world.tickingAreaManager.removeTickingArea(id);
      } catch (error) {
        report("Ladebereich", error);
      }
      await system.waitTicks(PAUSE);
    }
  });
  lines.set(line, mine.catch(() => undefined));
  return mine;
}

/** Räumt Ladebereiche weg, die ein Absturz hinterlassen hat. */
world.afterEvents.worldLoad.subscribe(() => {
  for (const area of world.tickingAreaManager.getAllTickingAreas()) {
    if (area.identifier.startsWith("kaw_")) world.tickingAreaManager.removeTickingArea(area);
  }
});
