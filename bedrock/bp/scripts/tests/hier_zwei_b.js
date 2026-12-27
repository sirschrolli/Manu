// Zu zweit an den Horten der offenen Welt, an Ventors Siegel und vor einem Mini-Boss, und niemand sonst hält die Gegend geladen (tests/lib/hier.js).
import { together } from "./lib/hier.js";
import { probe } from "./lib/probe.js";

probe("hier_zwei_horte", together(["atoll", "kokon", "siegel"], { x: 5400 }), { seconds: 420 });
probe("hier_zwei_schlund", together(["schlund", "kerker"], { x: 6600 }), { seconds: 420 });
