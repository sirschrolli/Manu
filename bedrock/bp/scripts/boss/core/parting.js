// Er stirbt zu Ende, auch wenn im selben Augenblick alle fort sind – gefallen, heimgereist, vom Realm getrennt: So lange bleibt das Land um ihn und um seinen Platz geladen. Sonst läge
// er halb tot im Speicher, sein Nest wüsste von nichts, niemand hätte Sieg und Beute, und was auf dem Nest erscheint (Ei, Siegelsplitter), fiele ins Leere.
import { system } from "@minecraft/server";
import { ARENAS } from "../../data/arenas.js";
import { report } from "../../core/time.js";
import { flat } from "../../core/vec.js";
import { NotNow } from "../../world/load.js";
import { withArea } from "./area.js";

/** So weit (Blöcke) um ihn und um seinen Platz. */
const AROUND = 16;

export function stay(boss) {
  const { dimension, pos, home } = boss;
  if (dimension.id.replace("kingdomsatwar:", "") in ARENAS) return;                    // (den Kampfplatz einer Kampfwelt hält arena.js)
  const gone = async () => {
    while (boss.valid && !boss.gone) await system.waitTicks(5);
  };
  for (const at of home && flat(pos, home) > AROUND ? [pos, home] : [pos]) {
    withArea(dimension, at, AROUND, gone).catch(error => error instanceof NotNow || report(`Boss ${boss.name}: sein Ende`, error));
  }
}
