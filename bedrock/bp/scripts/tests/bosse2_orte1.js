// Die Horte der Weltenbosse in ihren echten Bauwerken (Feenreich, Fehlerzone, Sternwarte). Was geprüft wird, steht in lib/welten.js (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { site } from "./lib/welten.js";

probe("bosse2_ort_sternwarte", t => site(t, "asteria", { realm: "end", kind: "starwatch", core: "starstone", step: [3, 0, 3], floats: true }), { seconds: 260 });
probe("bosse2_ort_mondhain", t => site(t, "moth_queen", { realm: "fae", kind: "mondhain", core: "moth_cocoon", step: [4, 1, 0], floats: true }), { seconds: 260 });
probe("bosse2_ort_buehne", t => site(t, "miss_mystik", { realm: "fae", kind: "mystik_stage", core: "stage_hat", step: [0, 1, 4], floats: true }), { seconds: 260 });
probe("bosse2_ort_fehlerzone", t => site(t, "anni_troll", { realm: "overworld", kind: "error_zone", core: "error_core", step: [0, 1, 6] }), { seconds: 260 });
