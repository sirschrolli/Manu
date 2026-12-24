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

/** So lange (Ticks) wartet ein Gebiet darauf, dass ein anderes seine Chunks freigibt */
const QUEUE = 3600;
/** Wer warten kann, je größer, desto geduldiger: Diese Reihen bauen auf Vorrat und lassen den anderen (Ankunft, Kämpfe, Siedlungen, Dungeons) den Vortritt
 *  und, solange es geht, so viele Chunks frei. */
const PATIENCE_OF = { boden: 1, bau: 2 }, SPARE = 48;
/** So viele Gebiete warten gerade auf Platz, je Geduld */
const waiting = [0, 0, 0];

/** Wartet jemand Ungeduldiges (Ankunft, Kampf, Dungeon), bis andere ihre Chunks freigeben? Dann sollen die sich beeilen. */
export const pressed = () => waiting[0] > 0;

/** Gerade ging es nicht (zu viele andere Gebiete, oder das Spiel kommt nicht nach): kein Fehler, nur später noch einmal versuchen. */
export class NotNow extends Error {}

function room(manager, options, patience) {
  const { from, to } = options, count = (Math.floor(to.x / 16) - Math.floor(from.x / 16) + 1) * (Math.floor(to.z / 16) - Math.floor(from.z / 16) + 1);
  const spare = patience && count + SPARE <= manager.maxChunkCount ? SPARE : 0;
  return !waiting.slice(0, patience).some(n => n) && manager.hasCapacity(options) && manager.chunkCount + count + spare <= manager.maxChunkCount;
}

/** Öffnet ein Gebiet und kommt zurück, sobald es geladen ist; kommt das Land nicht an, versucht es das viermal und wirft dann `NotNow`. Schließen muss es, wer
 *  es öffnet (`removeTickingArea`) – und nie im selben Augenblick, in dem der Nächste dieselbe Gegend verlangt. */
export async function openArea(id, options, line) {
  const manager = world.tickingAreaManager, patience = PATIENCE_OF[line] ?? 0;
  for (let attempt = 0; attempt < 4; attempt++) {
    waiting[patience]++;
    for (let i = 0; i < QUEUE && !room(manager, options, patience); i += 10) await system.waitTicks(10);
    waiting[patience]--;
    let loaded = false;
    try {
      manager.createTickingArea(id, options).then(() => (loaded = true)).catch(error => trace("Ladebereich", error));
    } catch (error) {
      // (im selben Augenblick hat ihn ein anderer genommen)
      trace("Ladebereich", error);
      await system.waitTicks(20);
      continue;
    }
    for (let i = 0; i < PATIENCE && !loaded; i += 2) await system.waitTicks(2);
    if (loaded) return;
    trace("lädt nicht, noch einmal", id);
    if (manager.hasTickingArea(id)) manager.removeTickingArea(id);
    await system.waitTicks(40);
  }
  throw new NotNow(`Gebiet ${options.from.x},${options.from.z} … ${options.to.x},${options.to.z} lädt nicht`);
}

/**
 * Lädt den Kasten (Blockkoordinaten), ruft `work` und gibt ihn danach wieder frei. Aufträge derselben `line` laufen nacheinander;
 * verschiedene Themen nehmen verschiedene Reihen, damit sie einander nicht aufhalten.
 */
export function withLoaded(dimension, { x0, z0, x1, z1 }, work, line = "bau") {
  const mine = (lines.get(line) ?? Promise.resolve()).then(async () => {
    const id = `kaw_${line}_${++last}`;
    trace("lade", id, x0, z0, x1, z1);
    await openArea(id, { dimension, from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } }, line);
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
