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
const PATIENCE_OF = { boden: 1, stadt: 1, bau: 2, bau2: 2, bau3: 2, vor1: 2, vor2: 2, vor3: 2, ruine: 2, farbe: 2 }, SPARE = 48;
/** Wer gerade auf Platz wartet, in der Reihenfolge des Kommens: { patience, count, possible } – `possible`: Es ginge, wenn nur die Geduldigen fertig wären */
const waiting = [];
/** So viele Chunks halten die Geduldigen (PATIENCE_OF: 2) selbst geladen oder laden sie gerade */
let patiently = 0;
const hold = (line, chunks) => {
  if (PATIENCE_OF[line] === 2) patiently += chunks;
};

/** Wartet jemand (Ankunft, Kampf, Dungeon, das Land der eigenen Welten), bis andere ihre Chunks freigeben? Dann soll sich beeilen, wer sie hält. */
export const pressed = () => waiting.some(w => w.patience < 2);

/** Eben freigegeben: { world, x0, z0, x1, z1, at } – wer dort gleich wieder etwas lädt, wartet PAUSE ab, auch in einer anderen Reihe */
let released = [];
const fresh = ({ dimension, from, to }) => {
  released = released.filter(r => system.currentTick - r.at < PAUSE);
  return released.some(r => r.world === dimension.id && r.x0 <= to.x + 16 && r.x1 >= from.x - 16 && r.z0 <= to.z + 16 && r.z1 >= from.z - 16);
};

/** Gerade ging es nicht (zu viele andere Gebiete, oder das Spiel kommt nicht nach): kein Fehler, nur später noch einmal versuchen. */
export class NotNow extends Error {}

const amount = ({ from, to }) => (Math.floor(to.x / 16) - Math.floor(from.x / 16) + 1) * (Math.floor(to.z / 16) - Math.floor(from.z / 16) + 1);

/** Ist Platz für den, der diese Nummer gezogen hat? */
function room(manager, options, mine) {
  const { patience, count } = mine, spare = patience && count + SPARE <= manager.maxChunkCount ? SPARE : 0, fits = held => held + count + spare <= manager.maxChunkCount;
  mine.possible = fits(manager.chunkCount - patiently);
  if (waiting.some(w => w.patience < patience)) return false;
  // Unter Gleichen überholt keiner: Sonst kämen kleine Gebiete immer wieder dazwischen, und ein großes wartete ewig. (Halten andere so viel, dass es ohnehin
  // nicht ginge – ein Kampf dauert Minuten –, dürfen die kleinen vorbei.)
  for (const w of waiting) {
    if (w === mine) break;
    if (w.patience === patience && w.possible) return false;
  }
  return manager.hasCapacity(options) && fits(manager.chunkCount);
}

/** Nur für Proben: Das geschieht vor jedem Laden (ein stockender Realm; wirft es `NotNow`, kommt das Land gar nicht). */
let before;
export const beforeLoading = fn => void (before = fn);

/** Verlangt ein Gebiet und wartet, bis es geladen ist: true; kommt sein Land nicht an oder ist kein Platz mehr dafür, ist es wieder weg: false. */
async function fetch(manager, id, options, line) {
  const count = amount(options);
  let loaded = false;
  if (before) await before(id);
  try {
    manager.createTickingArea(id, options).then(() => (loaded = true)).catch(error => trace("Ladebereich", error));
  } catch (error) {
    trace("Ladebereich", error);
    return false;
  }
  hold(line, count);
  for (let i = 0; i < PATIENCE && !loaded; i++) await system.waitTicks(1);
  if (loaded) return true;
  trace("lädt nicht", id);
  if (manager.hasTickingArea(id)) manager.removeTickingArea(id);
  hold(line, -count);
  return false;
}

/** Öffnet ein Gebiet und kommt zurück, sobald es geladen ist; kommt das Land nicht an, versucht es das viermal und wirft dann `NotNow`. Schließen muss es, wer
 *  es öffnet (`removeTickingArea`) – und nie im selben Augenblick, in dem der Nächste dieselbe Gegend verlangt. */
export async function openArea(id, options, line) {
  const manager = world.tickingAreaManager, mine = { patience: PATIENCE_OF[line] ?? 0, count: amount(options), possible: true };
  for (let attempt = 0; attempt < 4; attempt++) {
    waiting.push(mine);
    try {
      for (let i = 0; i < QUEUE && (fresh(options) || !room(manager, options, mine)); i += 2) await system.waitTicks(2);
    } finally {
      waiting.splice(waiting.indexOf(mine), 1);
    }
    if (await fetch(manager, id, options, line)) return;
    await system.waitTicks(40);
  }
  throw new NotNow(`Gebiet ${options.from.x},${options.from.z} … ${options.to.x},${options.to.z} lädt nicht`);
}

const span = (dimension, { x0, z0, x1, z1 }) => ({ dimension, from: { x: x0, y: 0, z: z0 }, to: { x: x1, y: 0, z: z1 } });
const chunks = box => amount(span(undefined, box));
const holds = (a, b) => a.x0 >> 4 <= b.x0 >> 4 && a.z0 >> 4 <= b.z0 >> 4 && a.x1 >> 4 >= b.x1 >> 4 && a.z1 >> 4 >= b.z1 >> 4;

/**
 * Lädt den Kasten (Blockkoordinaten), ruft `work` und gibt ihn danach wieder frei. Aufträge derselben `line` laufen nacheinander;
 * verschiedene Themen nehmen verschiedene Reihen, damit sie einander nicht aufhalten.
 * `work(narrow)`: Nach `await narrow(kasten)` ist nur noch dieser Kasten geladen (meist ein Stück des ersten) – ohne dass sein Land dazwischen entladen wird.
 */
export function withLoaded(dimension, { x0, z0, x1, z1 }, work, line = "bau") {
  const mine = (lines.get(line) ?? Promise.resolve()).then(async () => {
    const manager = world.tickingAreaManager, name = () => `kaw_${line}_${++last}`;
    let id = name(), box = { x0, z0, x1, z1 };
    trace("lade", id, x0, z0, x1, z1);
    await openArea(id, span(dimension, box), line);
    const close = () => {
      try {
        manager.removeTickingArea(id);
      } catch (error) {
        report("Ladebereich", error);
      }
      hold(line, -chunks(box));
      released.push({ world: dimension.id, ...box, at: system.currentTick });
      id = undefined;
    };
    const narrow = async smaller => {
      const within = holds(box, smaller), other = name(), options = span(dimension, smaller), count = chunks(smaller);
      if (within && count > chunks(box) * 0.7) return;
      // solange für beide Platz ist: erst das kleine dazu, dann das große weg
      const both = manager.chunkCount + count <= manager.maxChunkCount && manager.hasCapacity(options) && (await fetch(manager, other, options, line));
      if (!both && within) return;
      close();
      if (!both) await openArea(other, options, line);
      [id, box] = [other, smaller];
    };
    try {
      return await work(narrow);
    } finally {
      if (id) close();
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
