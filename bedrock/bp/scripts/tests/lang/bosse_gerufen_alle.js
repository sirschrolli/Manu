// Jeder Boss des Spielleiter-Menüs, der das Bossgerüst hat: im Kreativmodus gerufen, eine halbe Minute angesehen, dann ins Überleben gewechselt (gut sechs Minuten;
// die Auswahl für jeden Lauf steht in ../bosse_gerufen.js).
import { probe } from "../lib/probe.js";
import { callThem } from "../lib/gerufen.js";
import { definitionOf } from "../../boss/core/index.js";
import { STORY } from "../../data/story.js";

probe("bosse_gerufen_alle", t => callThem(t, Object.values(STORY.bosses).flat().filter(id => definitionOf(id))), { seconds: 700 });
