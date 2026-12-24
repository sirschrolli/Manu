// Wie `rennen`, nur in den eigenen Welten: Einer rennt durchs Feenreich, einer durch die Schattenwelt, einer fährt im Boot übers Urmeer. Was mutet das Land,
// das vor ihnen entsteht, ihren Geräten zu – und kommt es schnell genug?   TESTS=rennen_welten … 420
import { Dimension, StructureManager, system, world } from "@minecraft/server";
import { measure } from "../lib/last.js";
import { probe } from "../lib/probe.js";
import { watch } from "../../world/pace.js";
import { ensure, settled } from "../../worlds/settle.js";
import { realmOf } from "../../worlds/realms.js";

/** Die längsten einzelnen Aufrufe und Schritte: Wer war es, wenn ein Tick zu lang war? */
const slow = [];
watch.slow = (name, ms) => slow.push([ms, `Schritt ${name}`]);
for (const [type, key] of [[StructureManager, "place"], [Dimension, "fillBlocks"], [Dimension, "getBlocks"]]) {
  const found = Object.getOwnPropertyDescriptor(type.prototype, key), { value } = found;
  Object.defineProperty(type.prototype, key, { ...found, value(...args) {
    const from = Date.now();
    try {
      return value.apply(this, args);
    } finally {
      const took = Date.now() - from;
      if (took > 9) slow.push([took, `${key} ${key === "place" ? args[0]?.id ?? args[0] : args[1]?.type?.id ?? ""}`]);
    }
  } });
}

for (const [name, speed] of [["fae", 5.6], ["shadow", 5.6], ["urmeer", 8]]) {
  probe(`rennen ${name}`, async ({ ok, player, wait }) => {
    const realm = realmOf(name), dimension = world.getDimension(realm.id), { me } = await player({ name: `Läufer ${name}`, mode: "Creative" });
    let x = 40.5, z = 40.5, stuck = 0, least = 999;
    await ensure(realm, x, z, 60);
    me.teleport({ x, y: 160, z }, { dimension });
    await wait(200);
    slow.length = 0;
    const load = measure(() => [me], 160), from = [x, z];
    const run = system.runInterval(() => {
      if (!me.isValid) return;
      const nx = x + (speed / 20) * 4 * 0.94, nz = z + (speed / 20) * 4 * 0.34;
      if (!settled(realm, nx, nz)) return void stuck++;
      [x, z] = [nx, nz];
      me.teleport({ x, y: 160, z });
      let free = 0;
      while (free < 152 && settled(realm, x + free * 0.94, z + free * 0.34)) free += 8;
      least = Math.min(least, free);
    }, 4);
    await wait(1600);
    system.clearRun(run);
    const { seconds, calls, cubes, sum, busy, late } = load.report();
    load.stop();
    console.warn(`[KAW] RENNEN ${name} ${seconds} s, ${Math.round(Math.hypot(x - from[0], z - from[1]))} Blöcke weit, gewartet ${stuck}, Land voraus mindestens ${least}; Aufrufe ${sum[0]}, höchste je Sekunde ${calls.slice(0, 6).join(" ")}; Würfel ${sum[1]}, höchste je Sekunde ${cubes.slice(0, 8).join(" ")}, Sekunden über 20: ${busy}; Ticks über 75 ms: ${late.length} – ${late.join(" ").slice(0, 300)}`);
    console.warn(`[KAW] RENNEN ${name} am längsten: ${slow.sort((a, b) => b[0] - a[0]).slice(0, 10).map(([ms, what]) => `${ms} ms ${what}`).join("; ")}`);
    ok(stuck < 5, `${stuck}-mal stand er am Rand des Landes`);
  }, { seconds: 160 });
}
