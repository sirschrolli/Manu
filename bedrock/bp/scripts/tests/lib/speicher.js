// Zahlen über den Speicher der Skripte für die Proben speicher_fenster und speicher_blaettern (die Beta-Schnittstelle kommt durch deren Zeile „// braucht: …“ ins Manifest).
import { collectRuntimeStats } from "@minecraft/debug-utilities";

const MB = 1048576;
/** Der bloße Text eines Knopfs oder Titels */
export const plain = text => {
  const parts = [];
  const walk = x => (typeof x === "string" ? parts.push(x) : Array.isArray(x) ? x.forEach(walk) : x && typeof x === "object" && walk(x.translate ?? x.text ?? x.rawtext ?? ""));
  walk(text);
  return parts.join(" ").replace(/\s+/g, " ").slice(0, 60);
};
/** Was gerade gehalten wird: MB und Tausend Objekte */
export const state = () => {
  const s = collectRuntimeStats();
  return { all: Number(s.memoryAllocatedSize) / MB, used: Number(s.memoryUsedSize) / MB, objects: Number(s.objectCount) / 1000 };
};
export const plus = (a, b) => `belegt ${(b.all - a.all).toFixed(1)} MB, benutzt ${(b.used - a.used).toFixed(1)} MB, Objekte ${(b.objects - a.objects).toFixed(0)}k`;
/**
 * Was wirklich noch gebraucht wird: Die Maschine räumt Kreise erst weg, wenn genug zusammengekommen ist. Hier wächst darum Ballast, bis sie es tut (mehr verschwindet, als dazukam),
 * dann fällt er selbst weg. Gibt { all, used, objects } zurück; `swept: false`, wenn sie bis 120 MB Ballast nicht aufräumte.
 */
export async function tidy(wait) {
  let ballast = [], last = state(), swept = false;
  for (let i = 0; i < 80 && !swept; i++) {
    ballast.push(Array.from({ length: 6000 }, (_, n) => [n, i]));
    const now = state(), grown = now.all - last.all;
    swept = i > 1 && grown < 0.3;
    last = now;
    await wait(1);
  }
  ballast = undefined;
  await wait(2);
  return { ...state(), swept };
}
