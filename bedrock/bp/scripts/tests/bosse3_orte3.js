// Ignara, Phasmor, Sordin und Quetzara in ihren echten Bauwerken (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { visit } from "./lib/bosse3.js";

probe("bosse3_ort_flammen", t => visit(t, "ignara", { realm: "nether", kind: "flame_sanctuary", core: "flame_altar" }), { seconds: 300 });
probe("bosse3_ort_phasen", t => visit(t, "phasmor", { realm: "end", kind: "phase_sanctuary", core: "void_throne" }), { seconds: 300 });
probe("bosse3_ort_kathedrale", t => visit(t, "sordin", { realm: "overworld", kind: "silent_cathedral", core: "organ_desk", last: "silenced" }), { seconds: 300 });
probe("bosse3_ort_tempel", t => visit(t, "quetzara", { realm: "overworld", kind: "serpent_temple", core: "serpent_altar", last: "fallen", off: 1.7 }), { seconds: 300 });
