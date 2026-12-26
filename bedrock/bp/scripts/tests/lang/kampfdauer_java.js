// Dieselben acht Kämpfe wie in kampfdauer.js, aber mit den Zahlen der Java-Mod: der Hieb eines Schwerts dort, voll ausgeholt, und ihr Trefferfenster.
import { all } from "../lib/kampf.js";
import { probe } from "../lib/probe.js";

probe("kampfdauer_java", t => all(t, true), { seconds: 900 });
