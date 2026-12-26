// Die verschönerten Bauwerke (tools/kaw/pflege.py) auf dem Server: alle Burgen und eine Auswahl der Orte, Block für Block mit ihren Kacheln verglichen (lib/verify.js).
// Jede Spielart jeder Art prüft lang/pflege_alle.js (eine halbe Stunde).
import { probe } from "./lib/probe.js";
import { everything, verify } from "./lib/verify.js";

const KINDS = ["realm_castle", "realm_tower", "castle_ruin", "ash_forge", "flame_sanctuary", "crystal_mine", "smuggler_cove", "pirate_bay", "coral_palace", "thorn_castle", "galleon", "drift_raft",
  "star_raft", "dungeon", "ice_mage_tower", "nature_mage_tower", "phase_sanctuary", "soul_pen", "soul_chapel", "starwatch"];

probe("pflege", async scene => {
  const list = everything(KINDS).filter(([kind, i]) => kind === "realm_castle" || i <= 3 || i % 5 === 0 || kind === "castle_ruin");
  scene.ok(await verify(list, scene) > 20, "zu wenige gebaut");
}, { seconds: 400 });
