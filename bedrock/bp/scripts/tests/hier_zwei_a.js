// Zu zweit an Nestern und Schreinen, und niemand sonst hält die Gegend geladen (tests/lib/hier.js).
import { together } from "./lib/hier.js";
import { probe } from "./lib/probe.js";

probe("hier_zwei_nester", together(["feuer", "schatten", "wasser"]), { seconds: 420 });
probe("hier_zwei_schreine", together(["stein", "banner", "schlange"], { x: 4200 }), { seconds: 420 });
// Hier gehen sie nicht, sie sterben beide mitten im Kampf und erscheinen weit fort
probe("hier_zwei_tod", together(["eis", "kessel"], { x: 8800, die: true }), { seconds: 420 });
