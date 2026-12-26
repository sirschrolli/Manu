// Nur der Erzmagier, hier und mit Javas Zahlen zugleich (lib/kampf.js): Er blinzelt fort und heilt, darum dauert er am längsten.
import { all } from "../lib/kampf.js";
import { probe } from "../lib/probe.js";

const more = { rounds: 2, limit: 9600, only: "fire_mage" };
probe("kampf_magier", t => Promise.all([all(t, false, more), all(t, true, { ...more, shift: 300 })]), { seconds: 1000 });
