// Wie lange ein Kampf dauert und wie viele Treffer ein Held aushält (lib/kampf.js): die Zahlen gegen Java, dann acht ganze Kämpfe, wie sie hier laufen.
import { all, numbers } from "../lib/kampf.js";
import { probe } from "../lib/probe.js";

probe("kampfdauer_zahlen", numbers, { seconds: 200 });
probe("kampfdauer_hier", t => all(t, false), { seconds: 900 });
