// Hält die Welt, was Kompass und Chronik versprechen (lib/versprochen.js)? Erste Hälfte.   tools/lange_proben.sh, Zeile „NAME SAMEN 1300 versprochen“
import { probe } from "../lib/probe.js";
import { visits } from "../lib/versprochen.js";

probe("Versprochene Plätze", visits(["village_vampire", "ghost_village", "volcano", "witch_tree", "caravanserai"]), { seconds: 1250 });
