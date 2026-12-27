// Hält die Welt, was Kompass und Chronik versprechen (lib/versprochen.js)? Zweite Hälfte.
import { probe } from "../lib/probe.js";
import { visits } from "../lib/versprochen.js";

probe("Versprochene Plätze 2", visits(["village_clay", "village_nordic", "village_stilt", "graveyard", "bandit_camp", "fallen_star"]), { seconds: 1250 });
