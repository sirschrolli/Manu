// Die Mini-Bosse der Reiche auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

probe("bosse3_reiche_a", t => trials(t, {
  gorrak: { maybe: ["prisoners"] }, chain_lord: {}, ghost_captain: { maybe: ["crew"] }, thorn_queen: { maybe: ["court"], spots: { volley: 7 } },
}), { seconds: 120 });
probe("bosse3_reiche_b", t => trials(t, {
  chorus_warden: { maybe: ["vermin"] }, void_keeper: { maybe: ["echoes"] }, shadow_archivist: { maybe: ["readers"] },
}), { seconds: 120 });
