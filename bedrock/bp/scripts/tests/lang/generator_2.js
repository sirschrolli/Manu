// Was der Weltgenerator setzt, die zweite Hälfte der Arten (Prüfliste: lib/generator.js)
import { survey } from "../lib/generator.js";

survey("Generator Land 2", "land", lots => lots.filter((_, i) => i % 2 === 1));
