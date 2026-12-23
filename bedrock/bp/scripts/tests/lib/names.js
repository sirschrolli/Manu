// Jeden Klang und jedes Teilchen, das ein Script spielt, muss es geben: Zu einem falschen Namen schweigt das Spiel. Darum hören die Proben bei jedem Aufruf mit –
// auch bei zusammengesetzten Namen und solchen aus Tabellen, die tools/klangnamen.py beim Bauen nicht sehen kann.
import { Dimension, Player } from "@minecraft/server";
import { PARTICLES, SOUNDS } from "../../data/names.js";

const strange = new Set();
function watch(kind, method, known, what) {
  const real = kind.prototype[method];
  kind.prototype[method] = function (id, ...rest) {
    if (known.size && !known.has(id) && !strange.has(id)) {
      strange.add(id);
      console.error(`[KAW] ${what} FEHLT: ${id}\n${new Error().stack}`);
    }
    return real.call(this, id, ...rest);
  };
}
for (const kind of [Dimension, Player]) {
  watch(kind, "playSound", SOUNDS, "KLANG");
  watch(kind, "spawnParticle", PARTICLES, "TEILCHEN");
}
for (const method of ["playMusic", "queueMusic"]) watch(Player, method, SOUNDS, "KLANG");
