// Was der Weltgenerator setzt, die erste Hälfte der Arten (Prüfliste: lib/generator.js)
import { survey } from "../lib/generator.js";

survey("Generator Land 1", "land", lots => lots.filter((_, i) => i % 2 === 0));
