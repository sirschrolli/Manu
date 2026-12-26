// Horcht mit (--proben speicher_wo,dauerlauf …): wiegt alle zwei Minuten, was die Veränderlichen auf oberster Ebene jedes Moduls halten – so steht da, WER den
// Speicher belegt und wessen Merkzettel wächst. Dafür muss der Bau vorher vorbereitet sein: Jedes Modul gibt über `globalThis.__zustand` Auskunft (tools/zustand.mjs).
// Geschätzt mit den Größen von QuickJS (Objekt 80 Byte, je Eigenschaft oder Wert 16, je Eintrag einer Map 100); was nur in Funktionen steckt, sieht hier niemand.
// Dazu jede Sekunde ein Blick auf das ganze Maß: Springt es, wird gleich gewogen, und fällt es, hat der Server aufgeräumt.
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { collectRuntimeStats } from "@minecraft/debug-utilities";
import { system } from "@minecraft/server";
import { trail } from "../../core/time.js";
import { watchBuilding } from "../../world/load.js";

const kb = bytes => Math.round(bytes / 1024), before = new Map();
let round = 0;
function* weigh() {
  const state = globalThis.__zustand;
  if (!state) return console.warn("[KAW] WIEGT nichts: Dieser Bau ist nicht vorbereitet (tools/zustand.mjs)");
  const seen = new Set(), texts = new Set(), found = [];
  let steps = 0;
  for (const [file, tell] of state) {
    let all;
    try {
      all = tell();
    } catch {
      continue;
    }
    for (const [name, root] of Object.entries(all)) {
      let bytes = 0, count = 0;
      const stack = [root];
      while (stack.length) {
        const v = stack.pop(), kind = typeof v;
        if (++steps % 1500 === 0) yield;
        if (kind === "string") {
          if (v.length > 12 && !texts.has(v)) {
            texts.add(v);
            bytes += 32 + v.length;
          }
          continue;
        }
        if (v === null || (kind !== "object" && kind !== "function") || seen.has(v)) continue;
        seen.add(v);
        count++;
        if (kind === "function") {
          bytes += 120;
          continue;
        }
        if (Array.isArray(v)) {
          bytes += 130 + v.length * 16;
          for (const x of v) stack.push(x);
        } else if (v instanceof Map) {
          bytes += 250 + v.size * 100;
          for (const [k, x] of v) stack.push(k, x);
        } else if (v instanceof Set) {
          bytes += 250 + v.size * 100;
          for (const x of v) stack.push(x);
        } else if (ArrayBuffer.isView(v)) bytes += 200 + v.byteLength;
        else {
          const own = Object.getOwnPropertyDescriptors(v), keys = Object.keys(own);
          bytes += 100 + keys.length * 24;
          for (const key of keys) if ("value" in own[key]) stack.push(own[key].value);
        }
      }
      found.push([bytes, count, `${file} ${name}`]);
    }
  }
  const total = found.reduce((sum, [bytes]) => sum + bytes, 0), minute = (system.currentTick / 1200).toFixed(1);
  console.warn(`[KAW] WIEGT ${minute} zusammen ${kb(total)} kB in ${found.reduce((sum, [, count]) => sum + count, 0)} Dingen`);
  if (!round++) for (const [bytes, count, name] of found.sort((a, b) => b[0] - a[0]).slice(0, 40)) console.warn(`[KAW] WIEGT ${minute} ${kb(bytes)} kB ${count} ${name}`);
  else {
    const grown = found.map(([bytes, count, name]) => [bytes - (before.get(name) ?? 0), bytes, count, name]).filter(([more]) => Math.abs(more) > 8000).sort((a, b) => b[0] - a[0]);
    for (const [more, bytes, count, name] of grown.slice(0, 30)) console.warn(`[KAW] WIEGT ${minute} ${more > 0 ? "+" : ""}${kb(more)} auf ${kb(bytes)} kB ${count} ${name}`);
  }
  for (const [bytes, , name] of found) before.set(name, bytes);
}
system.runTimeout(() => system.runJob(weigh()), 60);
system.runInterval(() => system.runJob(weigh()), 2400);

// Wer lief in dieser Sekunde (Aufgaben und Aufträge mit Namen), und was tat der Bauhof?
const ran = new Map();
trail.say = name => ran.set(name, (ran.get(name) ?? 0) + 1);
watchBuilding(text => console.warn(`[KAW] BAUHOF ${text}`));
const names = () => {
  const jobs = new Map();
  for (const { name } of globalThis.__zustand?.get("core/time.js")?.().jobs ?? []) jobs.set(name, (jobs.get(name) ?? 0) + 1);
  return `Aufträge: ${[...jobs].map(([name, n]) => `${name}×${n}`).join(", ")} | gelaufen: ${[...ran].sort((a, b) => b[1] - a[1]).slice(0, 14).map(([name, n]) => `${name}×${n}`).join(", ")}`;
};

let last = 0, high = 0, weighed = 0;
system.runInterval(() => {
  const s = collectRuntimeStats(), size = Number(s.memoryAllocatedSize) / 1048576, second = (system.currentTick / 20).toFixed(0);
  const line = `belegt ${size.toFixed(1)} | Objekte ${s.objectCount}, Eigenschaften ${s.propertyCount}, Texte ${s.stringCount} ${(Number(s.stringSize) / 1048576).toFixed(1)}, Funktionen ${s.functionCount}, Reihen ${s.arrayCount} mit ${s.fastArrayElementCount}`;
  if (size < last - 4) console.warn(`[KAW] AUFGERAEUMT Sekunde ${second}: ${last.toFixed(1)} -> ${line}`);
  else if (size > last + 1.5) console.warn(`[KAW] SPRUNG Sekunde ${second}: ${last.toFixed(1)} -> ${line} | ${names()}`);
  ran.clear();
  if (size > high + 10 && system.currentTick - weighed > 300) {
    if (high) system.runJob(weigh());
    high = size;
    weighed = system.currentTick;
  }
  last = size;
}, 20);
