// Wachsen Bäume in die Bauwerke des Weltgenerators hinein? Nur die Arten mit Höfen im Wald (Prüfliste: lib/generator.js)
import { survey } from "../lib/generator.js";

survey("Generator Bäume", "land", lots => lots.filter(([kind]) => /ghost_village|labyrinth|hunting_lodge|mirror|expedition|basilisk_well/.test(kind)));
