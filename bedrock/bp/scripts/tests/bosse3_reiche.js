// Die Mini-Bosse der Reiche auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

probe("bosse3_reiche_a", t => trials(t, {
  gorrak: {}, chain_lord: {}, ghost_captain: {}, thorn_queen: { spots: { volley: 7 } },
}), { seconds: 120 });
probe("bosse3_reiche_b", t => trials(t, {
  chorus_warden: {}, void_keeper: {}, shadow_archivist: {},
}), { seconds: 120 });
