// Acht ganze Kämpfe, wie sie hier laufen (lib/kampf.js): vier typische Gegner, allein und zu viert. Nur auf Abruf, sie dauern Minuten.
import { all, numbers } from "./lib/kampf.js";
import { probe } from "./lib/probe.js";

probe("kampf_zahlen", numbers, { seconds: 200 });
probe("kampf_dauer", t => all(t, false, { rounds: 1 }), { seconds: 620 });
