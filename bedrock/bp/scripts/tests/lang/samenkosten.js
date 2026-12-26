// Was kosten die Fragen an den Weltsamen? Erst die einmaligen Orte, dann die Vorhaben von hundert Feldern, je Art. Alles mit `eagerly`, also ohne Pausen: Hier zählt nur die
// Summe. Danach dieselbe Suche im Hintergrund: Wie viele Millisekunden je Tick sind es wirklich?      TESTS=samenkosten … 600
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly, tally } from "../../world/climate.js";
import { foretell } from "../../world/grid.js";
import { watchBuilding } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { prepareUnique } from "../../world/plan.js";
import { chores } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const meter = () => {
  const { asked, hits, ms } = tally;
  return () => `${tally.asked - asked} Fragen, ${tally.hits - hits} Treffer, ${tally.ms - ms} ms`;
};
probe("Kosten des Weltsamens", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld");
  let mark = meter();
  watchBuilding(text => {
    if (!/^einmalig|^Stammburg/.test(text)) return;
    say(`${text}: ${mark()}`);
    mark = meter();
  });
  const all = meter();
  await prepareUnique();
  watchBuilding(undefined);
  say(`Einmaliges zusammen: ${all()}`);
  const sums = new Map(), whole = meter();
  for (let i = 0; i < 100; i++) {
    const cx = 60 + (i % 10) * 3, cz = -70 + Math.floor(i / 10) * 3, before = tally.ms;
    await eagerly(work((function* () { for (let a = -1; a <= 1; a++) for (let b = -1; b <= 1; b++) yield* foretell(dimension, "land", cx + a, cz + b); })(), "Umschau"));
    const around = tally.ms, jobs = await eagerly(work(chores("overworld", cx, cz), "Vorhaben")), kind = jobs?.filter(j => !j.told).map(j => j.kinds[0]).join("+") || "nichts zu bauen";
    const sum = sums.get(kind) ?? [0, 0, 0, 0];
    sums.set(kind, [sum[0] + 1, sum[1] + around - before, sum[2] + tally.ms - around, Math.max(sum[3], tally.ms - around)]);
  }
  for (const [kind, [n, first, own, most]] of [...sums].sort((a, b) => b[1][2] - a[1][2])) say(`${kind}: ${n} Felder, Umschau ${first} ms, Vorhaben ${own} ms, größtes ${most} ms`);
  say(`hundert Felder: ${whole()}`);
  // im Hintergrund: zehn Felder zugleich
  const start = system.currentTick, own = meter(), before = tally.ms;
  await Promise.all(Array.from({ length: 10 }, (_, i) => work(chores("overworld", 200 + i * 3, 90), "Vorhaben")));
  const ticks = system.currentTick - start;
  say(`zehn Felder zugleich im Hintergrund: ${ticks} Ticks, ${own()}, ${((tally.ms - before) / ticks).toFixed(2)} ms je Tick`);
  ok((tally.ms - before) / ticks < 2, "höchstens zwei Millisekunden je Tick im Hintergrund");
  await wait(1);
}, { seconds: 560 });
