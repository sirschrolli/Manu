// Was kostet eine Frage nach Landschaft und Höhe, wenn sie trifft und wenn nicht – und was kostet ein ganzes Feld des Bauhofs?   TESTS=biomkosten … 200
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { biomeOf, landAt, tempo } from "../../world/climate.js";
import { foretell } from "../../world/grid.js";
import { work } from "../../world/pace.js";
import { chores } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Lässt einen Generator durchlaufen und zählt nur, was er selbst rechnet */
function drain(steps) {
  let ms = 0, n = 0, most = 0;
  for (;;) {
    const start = Date.now(), { done, value } = steps.next(), took = Date.now() - start;
    ms += took;
    n++;
    most = Math.max(most, took);
    if (done) return { ms, n, most, value };
  }
}
probe("Biomkosten", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), box = { boundingSize: { x: 128, y: 128, z: 128 } };
  tempo.rest = 0;
  for (const [mx, mz] of [[2000, 2000], [-5000, 3000], [9000, -7000]]) {
    const land = await work(biomeOf(dimension, mx, mz), "Biom"), times = {};
    for (const [name, ids] of [["trifft", [land]], ["trifft nicht", ["minecraft:mushroom_island", "minecraft:ice_plains_spikes", "minecraft:bamboo_jungle", "minecraft:mesa_bryce"].filter(id => id !== land)]]) {
      const start = Date.now();
      let n = 0;
      for (let i = 0; i < 100; i++) for (const id of ids) {
        try {
          dimension.calculateClosestBiomeFromSeed({ x: mx + (i % 10) * 4, y: 64, z: mz + ((i / 10) | 0) * 4 }, id, box);
        } catch { /* gibt es nicht */ }
        n++;
      }
      times[name] = ((Date.now() - start) / n).toFixed(3);
      await wait(4);
    }
    say(`bei ${mx},${mz} (${land}): ${JSON.stringify(times)} ms je Frage`);
  }
  // ganze Felder: Vorhersage allein, dann alles, was der Bauhof wissen will
  for (const [name, make] of [["Vorhersage", (x, z) => foretell(dimension, "land", x, z)], ["Bauhof", (x, z) => chores("overworld", x, z)], ["Höhen, 21 × 21", (x, z) => (function* () {
    for (let i = 0; i < 21; i++) for (let j = 0; j < 21; j++) yield* landAt(dimension, x * 256 + i * 16, z * 256 + j * 16);
  })()]]) {
    let ms = 0, steps = 0, most = 0, n = 0;
    const slow = [];
    for (let i = 0; i < (name.startsWith("Höhen") ? 6 : 40); i++) {
      const cx = 30 + (i % 8) * 2, cz = (name === "Bauhof" ? -40 : name === "Vorhersage" ? 20 : 60) + ((i / 8) | 0) * 2, r = drain(make(cx, cz));
      ms += r.ms;
      steps += r.n;
      n++;
      most = Math.max(most, r.most);
      if (r.ms > 60) slow.push(`${r.ms} ms (${Array.isArray(r.value) ? r.value.map(j => j.kinds[0]).join("+") || "nichts" : "-"})`);
      await wait(2);
    }
    say(`${name}: je Feld ${(ms / n).toFixed(1)} ms in ${(steps / n).toFixed(0)} Schritten, längster ${most} ms; über 60 ms: ${slow.slice(0, 12).join(", ") || "keins"}`);
  }
  ok(true, "gemessen");
}, { seconds: 180 });
