// Horcht mit (TESTS=langsam,rennen …): meldet jeden Schritt des Bauhofs und jeden einzelnen Aufruf, der länger als zehn Millisekunden dauert, und jeden
// Tick über 75 ms – mit dem, was das Addon davor getan hat. So findet man heraus, wer einen Ruckler macht.
import * as server from "@minecraft/server";
import { trail } from "../../core/time.js";
import { watch } from "../../world/pace.js";

const { system } = server, start = Date.now(), at = () => ((Date.now() - start) / 1000).toFixed(1);
let last = Date.now(), done = [];
const note = (text, ms) => {
  done.push(`${ms} ms ${text}`);
  console.warn(`[KAW] LANGSAM ${at()} s: ${ms} ms ${text}`);
};
watch.slow = (name, ms) => note(`Schritt ${name}`, ms);
for (const [type, keys] of [["StructureManager", ["place", "createFromWorld"]], ["Dimension", ["fillBlocks", "getBlocks", "calculateClosestBiomeFromSeed", "getEntities", "spawnEntity", "runCommand", "placeFeature"]], ["TickingAreaManager", ["createTickingArea", "removeTickingArea"]], ["World", ["setDynamicProperty", "getDynamicPropertyIds"]]]) {
  for (const key of keys) {
    const { prototype } = server[type] ?? {}, found = prototype && Object.getOwnPropertyDescriptor(prototype, key);
    if (typeof found?.value !== "function") continue;
    Object.defineProperty(prototype, key, { ...found, value(...args) {
      const from = Date.now();
      try {
        return found.value.apply(this, args);
      } finally {
        const took = Date.now() - from;
        if (took > 10) note(`${key} ${String(args[0]?.id ?? (typeof args[0] === "string" ? args[0] : "")).slice(0, 60)}`, took);
      }
    } });
  }
}
/** Was läuft gerade? Die letzten Namen aus `guard` (core/time.js) */
const names = new Map();
trail.say = name => names.set(name, (names.get(name) ?? 0) + 1);
system.runInterval(() => {
  const gap = Date.now() - last;
  last = Date.now();
  if (gap > 75) console.warn(`[KAW] LANGSAM ${at()} s: Tick ${gap} ms; langsam darin: ${done.join(", ") || "nichts von uns"}; gelaufen: ${[...names].map(([name, n]) => (n > 1 ? `${name}×${n}` : name)).join(", ").slice(0, 260)}`);
  done = [];
  names.clear();
}, 1);
