// Gegenden laden, in denen niemand steht (Kampfwelten werden gebaut, ehe die Kämpfer dort sind; Beute kommt heim, ehe es die Sieger tun).
import { system, world } from "@minecraft/server";
import { report } from "../../core/time.js";
import { NotNow, openArea } from "../../world/load.js";

const NAME = "kaw_kampf_";
/** So lange (Ticks) bleibt eine Gegend danach noch offen: Meist verlangt gleich der nächste Schritt dieselbe, und was dazwischen kurz entladen wird, kommt auf
 *  1.26.71 nicht wieder an. */
const LINGER = 40;
let count = 0;

/** Lädt den Umkreis (Blöcke) um `at`, ruft `work` und gibt ihn danach wieder frei. Ist kein Platz für weitere Gebiete, wartet er; kommt das Land gar nicht oder nicht ganz,
 *  wirft er nach vier Versuchen `NotNow` (world/load.js), statt für immer zu hängen. */
export async function withArea(dimension, at, radius, work) {
  const id = `${NAME}${++count}`;
  await openArea(id, { dimension, from: { x: at.x - radius, y: 0, z: at.z - radius }, to: { x: at.x + radius, y: 0, z: at.z + radius } });
  try {
    for (let i = 0; i < 200 && !ready(dimension, at, radius); i++) await system.waitTicks(2);
    // (Auf einem schwachen Realm fehlt vielleicht noch immer ein Stück. Wer jetzt weitermachte, baute und kopierte ins Leere, und das Spiel wirft „UnloadedChunksError“)
    if (!ready(dimension, at, radius)) throw new NotNow(`Um ${Math.round(at.x)}, ${Math.round(at.z)} fehlt noch Land`);
    return await work();
  } finally {
    system.runTimeout(() => {
      try {
        world.tickingAreaManager.removeTickingArea(id);
      } catch (error) {
        report("Ladebereich", error);
      }
    }, LINGER);
  }
}

function ready(dimension, at, radius) {
  const y = Math.max(dimension.heightRange.min, Math.min(dimension.heightRange.max - 1, at.y));
  try {
    for (let x = at.x - radius; x < at.x + radius + 16; x += 16) {
      for (let z = at.z - radius; z < at.z + radius + 16; z += 16) {
        if (!dimension.getBlock({ x: Math.min(x, at.x + radius), y, z: Math.min(z, at.z + radius) })) return false;
      }
    }
    return true;
  } catch {
    return false;
  }
}

/** Führt einen Generator über mehrere Ticks aus und wartet auf sein Ende. */
export const work = (generator, name = "Arbeit") => new Promise(done => {
  system.runJob((function* () {
    try {
      done(yield* generator);
    } catch (error) {
      report(name, error);
      done(undefined);
    }
  })());
});

// was ein Absturz hinterließ
world.afterEvents.worldLoad.subscribe(() => {
  for (const area of world.tickingAreaManager.getAllTickingAreas()) {
    if (area.identifier.startsWith(NAME)) world.tickingAreaManager.removeTickingArea(area);
  }
});
