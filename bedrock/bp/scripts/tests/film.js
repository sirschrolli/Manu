// Schaltet die Aufnahme ein: Zusammen mit einer Bossprobe („film,drachen1“) druckt der Prüfstand jede Kunst als Film (tests/lib/film.js, tools/kampf_schau.py).
import { probe } from "./lib/probe.js";

globalThis.kawFilm = true;
probe("film", ({ ok }) => ok(globalThis.kawFilm, "Aufnahme läuft nicht"), { seconds: 5 });
