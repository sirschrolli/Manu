// Die Mini-Bosse der Oberwelt in ihren echten Bauwerken (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { visit } from "./lib/bosse3.js";

probe("bosse3_halle_brood_mother", t => visit(t, "brood_mother", { realm: "overworld", kind: "brood_grotto", deep: true, seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_crypt_king", t => visit(t, "crypt_king", { realm: "overworld", kind: "crypt", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_cyclops", t => visit(t, "cyclops", { realm: "overworld", kind: "cyclops_isle", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_rune_warden", t => visit(t, "rune_warden", { realm: "overworld", kind: "dwarf_hall", deep: true, seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_troll_father", t => visit(t, "troll_father", { realm: "overworld", kind: "troll_den", deep: true, seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_necromancer", t => visit(t, "necromancer", { realm: "overworld", kind: "graveyard", seconds: 20 }), { seconds: 240 });
probe("bosse3_halle_minotaur", t => visit(t, "minotaur", { realm: "overworld", kind: "labyrinth", seconds: 20 }), { seconds: 240 });
