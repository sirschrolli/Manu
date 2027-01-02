// Sternenweberin, Stundenwächter und Kuno in ihren echten Bauwerken, in ihren eigenen Welten (braucht die Bauwerke im Paket).
import { probe } from "./lib/probe.js";
import { visit } from "./lib/bosse3.js";

probe("bosse3_ort_netz", t => visit(t, "star_weaver", { realm: "void", kind: "star_web", core: "weaver_nest", hangs: 7 }), { seconds: 300 });
probe("bosse3_ort_uhrturm", t => visit(t, "hour_warden", { realm: "abyss", kind: "clock_tower", core: "clock_heart" }), { seconds: 300 });
probe("bosse3_ort_burg", t => visit(t, "robber_knight", { realm: "overworld", kind: "robber_castle", core: "raven_banner", last: "fallen" }), { seconds: 300 });
