// Zu zweit an die Horte mit Kampfwelt (tests/lib/zu_zweit.js), erster Teil: Zauberzylinder, Glutamboss, Sternstein, Fehlerkern.
import { probe } from "./lib/probe.js";
import { pairAt } from "./lib/zu_zweit.js";

probe("zu_zweit_mystik", t => pairAt(t, "stage_hat", "miss_mystik", { x: 3000, at: [6, 0] }), { seconds: 200 });
probe("zu_zweit_glut", t => pairAt(t, "glut_anvil", "glutschmied", { x: 3300, at: [4, 0], face: "south", posted: true }), { seconds: 200 });
probe("zu_zweit_asteria", t => pairAt(t, "starstone", "asteria", { x: 3600, dy: 2, at: [5, 0] }), { seconds: 200 });
probe("zu_zweit_anni", t => pairAt(t, "error_core", "anni_troll", { x: 3900, dy: 1, at: [6, 0] }), { seconds: 200 });
