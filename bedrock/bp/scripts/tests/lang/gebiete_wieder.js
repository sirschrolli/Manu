// Messung: Was wird aus Land, das eben freigegeben und gleich wieder verlangt wird? Ein Kampfplatz (Halbmesser 24) wird aufgegeben, `gap` Ticks später an derselben Stelle ein größerer
// (36) verlangt – mit demselben Namen oder einem neuen, über den Befehl oder die Schnittstelle. Je Fall: wie viele der 36 Chunks nach 1, 5, 20 und 60 Sekunden da sind.
// Gemessen am 27.12. (1.26.71): Im selben Tick wieder verlangt, bleibt das Land einfach da. Schon einen Tick später dauert es fünf bis zwölf Sekunden, bis es zurück ist, ganz gleich, wie
// lange man wartet; ganz fort blieb es nie. Und `tickingarea add` nimmt einen Namen im selben Tick, in dem er frei wurde, nicht an (die Schnittstelle schon): Daran scheiterten anni_frei,
// asteria_frei und haerte_lohn, als ihr Kampfplatz jedes Mal gleich hieß (lib/boss.js, `stage`).
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";

const CASES = [
  ["Befehl", 0, true], ["Befehl", 1, true], ["Befehl", 5, true], ["Befehl", 20, true], ["Befehl", 0, false], ["Befehl", 5, false], ["Befehl", 60, false],
  ["Schnittstelle", 0, true], ["Schnittstelle", 0, false], ["Schnittstelle", 1, false], ["Schnittstelle", 5, false], ["Schnittstelle", 40, false],
];

probe("gebiete_wieder", async ({ dimension, wait }) => {
  const manager = world.tickingAreaManager, rows = [];
  await Promise.all(CASES.map(async ([way, gap, same], k) => {
    const x = 20000 + k * 320, z = 6400, name = `kaw_probe_wieder_${k}`, byName = way === "Befehl";
    const add = (id, r) => {
      if (byName) return dimension.runCommand(`tickingarea add ${x - r} 0 ${z - r} ${x + r} 0 ${z + r} ${id} true`).successCount;
      manager.createTickingArea(id, { dimension, from: { x: x - r, y: 0, z: z - r }, to: { x: x + r, y: 0, z: z + r } }).catch(() => undefined);
      return 1;
    };
    const drop = id => (byName ? dimension.runCommand(`tickingarea remove ${id}`) : manager.hasTickingArea(id) && manager.removeTickingArea(id));
    const spots = r => {
      const list = [];
      for (let a = Math.floor((x - r) / 16); a <= Math.floor((x + r) / 16); a++) for (let b = Math.floor((z - r) / 16); b <= Math.floor((z + r) / 16); b++) list.push({ x: a * 16 + 8, y: 80, z: b * 16 + 8 });
      return list;
    };
    const there = r => spots(r).filter(p => {
      try {
        return !!dimension.getBlock(p);
      } catch {
        return false;
      }
    }).length;
    if (!byName) await wait(200);                       // (nicht mehr als zehn Gebiete des Befehls, nicht mehr als 300 Chunks zugleich)
    add(name, 24);
    let first = 0;
    for (; first < 1200 && there(24) < spots(24).length; first += 10) await wait(10);
    await wait(60);
    drop(name);
    if (gap) await wait(gap);
    const next = same ? name : `${name}_neu`, got = add(next, 36), seen = [];
    for (const until of [20, 100, 400, 1200]) {
      await wait(until - (seen.length ? [20, 100, 400, 1200][seen.length - 1] : 0));
      seen.push(there(36));
    }
    rows.push(`[KAW] WIEDER ${way}, ${gap} Ticks, ${same ? "derselbe" : "neuer"} Name: angenommen ${got}, erstes Mal ${first} Ticks, dann ${seen.join("/")} von ${spots(36).length}`);
    drop(next);
  }));
  for (const row of rows.sort()) console.warn(row);
}, { seconds: 200 });

/**
 * Dasselbe mit einem Nachbarn, der nur eine Reihe Chunks teilt: Bei welchem Abstand (Ticks) kommen die geteilten spät oder gar nicht? Nebenan lädt laufend anderes Land. `dirty`: Im
 * Augenblick der Freigabe wird dort noch gebaut, und ein Wesen steht da (so endet jede Probe und jede Kampfwelt).
 */
for (const dirty of [false, true]) probe(dirty ? "gebiete_nachbar_bebaut" : "gebiete_nachbar", async ({ dimension, wait }) => {
  const manager = world.tickingAreaManager, late = [];
  let on = true, extra = 0;
  const busy = (async () => {
    for (let k = 0; on; k++) {
      const name = `kaw_probe_last_${k % 2}`, x = 40000 + k * 96;
      if (manager.hasTickingArea(name)) manager.removeTickingArea(name);
      manager.createTickingArea(name, { dimension, from: { x, y: 0, z: 0 }, to: { x: x + 95, y: 0, z: 95 } }).then(() => extra++, () => undefined);
      await wait(20);
    }
    for (const k of [0, 1]) if (manager.hasTickingArea(`kaw_probe_last_${k}`)) manager.removeTickingArea(`kaw_probe_last_${k}`);
  })();
  for (let from = 0; from < 64; from += 6) {
    await Promise.all(Array.from({ length: 6 }, async (_, i) => {
      const gap = from + i, x = 26000 + gap * 160, z = dirty ? 9600 : 6400, a = `kaw_probe_a${gap}`, b = `kaw_probe_b${gap}`, there = p => {
        try {
          return !!dimension.getBlock(p);
        } catch {
          return false;
        }
      };
      const spots = low => Array.from({ length: 16 }, (_, k) => ({ x: low + 16 * (k >> 2) + 8, y: 80, z: z + 16 * (k & 3) + 8 }));
      const open = (name, low) => manager.createTickingArea(name, { dimension, from: { x: low, y: 0, z }, to: { x: low + 63, y: 0, z: z + 63 } }).catch(() => undefined);
      open(a, x);
      for (let k = 0; k < 120 && !spots(x).every(there); k++) await wait(10);
      if (dirty) for (let k = 0; k < 4; k++) dimension.spawnEntity("minecraft:cow", { x: x + 56, y: 200, z: z + 8 + 16 * k });
      await wait(40);
      if (dirty) for (const y of [180, 190, 200, 210]) dimension.fillBlocks(new BlockVolume({ x, y, z }, { x: x + 63, y, z: z + 63 }), "minecraft:stone");
      manager.removeTickingArea(a);
      if (gap) await wait(gap);
      open(b, x + 48);
      let ticks = 0;
      for (; ticks < 700 && !spots(x + 48).every(there); ticks += 5) await wait(5);
      late.push([gap, ticks, spots(x + 48).filter(p => !there(p)).length]);
      manager.removeTickingArea(b);
    }));
  }
  on = false;
  await busy;
  console.warn(`[KAW] NACHBAR${dirty ? " bebaut" : ""} Abstand:Ticks bis alles da war (fehlend) ${late.sort((p, q) => p[0] - q[0]).map(([gap, ticks, missing]) => `${gap}:${ticks}${missing ? ` (${missing})` : ""}`).join(" ")} | nebenan ${extra} Gebiete geladen`);
}, { seconds: 600 });
