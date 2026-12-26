// Horcht mit (--proben speicher,dauerlauf …): Der Server schreibt jede Minute auf, wie viel Speicher die Skripte halten (tools/speicher.py zeigt es am Ende). Bei 100 MB
// warnt er („High memory usage detected“), bei 250 MB speichert er und schließt die Welt.
import { system } from "@minecraft/server";

let n = 0;
const note = () => {
  console.warn(`[KAW] SPEICHER ${++n} nach ${(system.currentTick / 1200).toFixed(1)} Minuten`);
  console.warn("[KAW] KONSOLE script watchdog exportstats");
};
system.runTimeout(note, 60);
system.runInterval(note, 1200);
