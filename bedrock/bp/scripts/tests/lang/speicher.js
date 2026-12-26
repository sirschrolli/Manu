// Horcht mit (--proben speicher,dauerlauf …): schreibt jede halbe Minute auf, wie viel Speicher alle Skripte zusammen halten und woraus er besteht (tools/speicher.py
// liest daraus, was wächst). Ab 100 MB warnt der Server („High memory usage detected“), bei 250 MB speichert er und schließt die Welt – auch auf einem Realm.
// Das Zählen selbst dauert einen Augenblick: Ein langer Schritt genau dann kommt von hier.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { collectRuntimeStats } from "@minecraft/debug-utilities";
import { system } from "@minecraft/server";

const MB = 1048576, mb = bytes => (Number(bytes) / MB).toFixed(1), k = count => `${Math.round(Number(count) / 1000)}k`;
const minutes = () => (system.currentTick / 1200).toFixed(1);
function note() {
  const start = Date.now(), s = collectRuntimeStats();
  console.warn(`[KAW] SPEICHER ${minutes()} benutzt ${mb(s.memoryUsedSize)} belegt ${mb(s.memoryAllocatedSize)} Grenze ${mb(s.memoryAllocatedLimit)} | Objekte ${k(s.objectCount)} ${mb(s.objectSize)}, `
    + `Eigenschaften ${k(s.propertyCount)} ${mb(s.propertySize)}, Texte ${k(s.stringCount)} ${mb(s.stringSize)}, Namen ${k(s.atomCount)} ${mb(s.atomSize)}, Funktionen ${k(s.functionCount)} ${mb(s.functionSize)} (Code ${mb(s.functionCodeSize)}), `
    + `Reihen ${k(s.arrayCount)}, schnelle ${k(s.fastArrayCount)} mit ${k(s.fastArrayElementCount)} Werten (${Date.now() - start} ms)`);
}
system.runTimeout(note, 20);
system.runInterval(note, 600);
// Dazwischen jede Sekunde: Jeder neue Höchststand steht da, mit dem Augenblick, in dem er kam
let peak = 0;
system.runInterval(() => {
  const s = collectRuntimeStats(), size = Number(s.memoryAllocatedSize);
  if (size < peak + 5 * MB) return;
  peak = size;
  console.warn(`[KAW] SPEICHER SPITZE ${minutes()} belegt ${mb(size)} benutzt ${mb(s.memoryUsedSize)} | Objekte ${k(s.objectCount)}, Texte ${mb(s.stringSize)}, Werte ${k(s.fastArrayElementCount)}`);
}, 20);
