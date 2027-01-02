// Steinhüter, Meerhexe und Seelenhirte in ihren echten Bauwerken, in ihren eigenen Welten (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { visit } from "./lib/bosse3.js";

probe("bosse3_ort_steinbruch", t => visit(t, "stone_keeper", { realm: "fae", kind: "moonstone_quarry", core: "keeper_stone" }), { seconds: 300 });
probe("bosse3_ort_grotte", t => visit(t, "sea_witch", { realm: "urmeer", kind: "witch_grotto", core: "witch_cauldron" }), { seconds: 300 });
probe("bosse3_ort_pferch", t => visit(t, "soul_shepherd", { realm: "shadow", kind: "soul_pen", core: "soul_bell" }), { seconds: 300 });
