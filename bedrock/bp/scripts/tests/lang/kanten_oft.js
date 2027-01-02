// Zufall oder nicht? Dieselbe holprige Landschaft viele Male, abwechselnd mit der Warteschlange der Wegsuche, wie sie ist, und mit einem Auftrag des Spiels
// (bis zu 25 ms je Tick). Läuft nur, wenn man sie nennt: --proben kanten_oft
import { system } from "@minecraft/server";
import { engine } from "../../core/walk.js";
import { probe } from "../lib/probe.js";
import { crowd, rough } from "../lib/kanten.js";

probe("kanten_oft", async tools => {
  const { ok } = tools, land = await rough(tools), own = engine.run, all = { eigene: [], "des Spiels": [] };
  try {
    for (let i = 0; i < 16; i++) {
      const name = i % 2 ? "des Spiels" : "eigene";
      engine.run = i % 2 ? generator => void system.runJob(generator) : own;
      const from = Date.now(), one = await crowd(tools, land.spot);
      all[name].push(one);
      console.warn(`[KAW] Runde ${i + 1}, Warteschlange ${name}: ${one.done} Wege, ${one.stuck.length} hängen, ${one.hops} Hüpfer, ${one.jumps} versetzt, ${one.lost} ohne Weg, ${one.searches} Suchen, je Suche ${(one.waited / Math.max(1, one.searches)).toFixed(1)} Ticks gewartet; ${((Date.now() - from) / 700).toFixed(0)} ms je Tick`);
      for (const line of one.stuck.slice(0, 5)) console.warn(`[KAW]   hängt: ${line}`);
      for (const line of one.moves.slice(0, 3)) console.warn(`[KAW]   ${line}`);
      await tools.wait(20);
    }
  } finally {
    engine.run = own;
  }
  for (const [name, runs] of Object.entries(all)) {
    const sum = key => runs.reduce((n, run) => n + (run[key].length ?? run[key]), 0);
    console.warn(`[KAW] Zusammen, Warteschlange ${name}: ${sum("done")} Wege, ${sum("stuck")} hängen, ${sum("hops") + sum("jumps")} versetzt, je Suche ${(sum("waited") / sum("searches")).toFixed(1)} Ticks`);
  }
  ok(all.eigene.reduce((n, run) => n + run.stuck.length, 0) <= 1, "mit der eigenen Warteschlange bleibt jemand hängen");
  land.clear();
}, { seconds: 900 });
