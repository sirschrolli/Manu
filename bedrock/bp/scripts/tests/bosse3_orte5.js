// Die Mini-Bosse der anderen Welten in ihren echten Bauwerken (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { visit } from "./lib/bosse3.js";

probe("bosse3_halle_gorrak", t => visit(t, "gorrak", { realm: "nether", kind: "ember_dungeon", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_chorus_warden", t => visit(t, "chorus_warden", { realm: "end", kind: "chorus_garden", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_chain_lord", t => visit(t, "chain_lord", { realm: "abyss", kind: "chain_keep", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_ghost_captain", t => visit(t, "ghost_captain", { realm: "urmeer", kind: "galleon", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_shadow_archivist", t => visit(t, "shadow_archivist", { realm: "shadow", kind: "shadow_library", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_thorn_queen", t => visit(t, "thorn_queen", { realm: "fae", kind: "thorn_castle", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_void_keeper", t => visit(t, "void_keeper", { realm: "void", kind: "void_beacon", seconds: 20 }), { seconds: 240 });
