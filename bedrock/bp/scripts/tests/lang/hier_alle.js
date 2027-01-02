// Die übrigen Nester und Schreine, zu zweit und ohne dass sonst jemand das Land hält (tests/lib/hier.js; je einer von jeder Art läuft im Gesamtlauf: hier_zwei_a, hier_zwei_b).
import { together } from "../lib/hier.js";
import { probe } from "../lib/probe.js";

probe("hier_alle_nester", together(["blitz", "natur", "erde"], { x: 9600 }), { seconds: 420 });
probe("hier_alle_schreine_1", together(["glocke", "gelege", "uhr"], { x: 10800 }), { seconds: 420 });
probe("hier_alle_schreine_2", together(["flamme", "leere", "orgel"], { x: 12000 }), { seconds: 420 });
