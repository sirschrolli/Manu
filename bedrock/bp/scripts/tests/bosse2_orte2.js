// Die Horte der Weltenbosse in ihren echten Bauwerken (Aschenesse, Atoll, Thron, Schlund). Was geprüft wird, steht in lib/welten.js (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { site } from "./lib/welten.js";

probe("bosse2_ort_esse", t => site(t, "glutschmied", { realm: "nether", kind: "ash_forge", core: "glut_anvil", step: [0, 1, 0] }), { seconds: 260 });
probe("bosse2_ort_atoll", t => site(t, "reef_colossus", { realm: "overworld", kind: "sunken_atoll", core: "atoll_core", step: [6, 4, 0] }), { seconds: 260 });
probe("bosse2_ort_thron", t => site(t, "shattered_king", { realm: "void", kind: "void_throne", core: "throne_seal", step: [0, 4, 8], floats: true }), { seconds: 260 });
probe("bosse2_ort_schlund", t => site(t, "world_eater", { realm: "abyss", kind: "world_eater_hoard", core: "hoard_seal", step: [14, 5, 19], floats: true, seconds: 34 }), { seconds: 260 });
