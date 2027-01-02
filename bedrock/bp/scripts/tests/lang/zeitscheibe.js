// Wie viel Zeit nimmt sich ein Auftrag (`system.runJob`) je Tick, und nimmt er Rücksicht darauf, was der Tick sonst schon kostet? Und wie lange dauern dadurch die
// Ticks, solange eine Wegsuche läuft?   LAST=1 BETA=1 TESTS=zeitscheibe … 200
import { system } from "@minecraft/server";
import { job } from "../../core/time.js";
import { search } from "../../core/walk.js";
import { stage } from "../lib/boss.js";
import { quiet } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] ZEITSCHEIBE ${text}`);
const mean = list => list.reduce((a, b) => a + b, 0) / Math.max(1, list.length);
const burn = ms => {
  const end = Date.now() + ms;
  while (Date.now() < end);
};
/** Lässt `make()` als Auftrag laufen, während jeder Tick schon `burden` Millisekunden kostet; misst je Tick, wie lange der Auftrag dran war, und den Abstand der Ticks. */
async function observe(name, wait, burden, run, make, most = 100) {
  const spans = new Map(), gaps = [];
  let last = 0, over = false;
  const load = system.runInterval(() => {
    const now = Date.now();
    if (last) gaps.push(now - last);
    last = now;
    if (burden) burn(burden);
  }, 1);
  run((function* () {
    for (const from = system.currentTick; system.currentTick - from < most;) {
      const tick = system.currentTick, span = spans.get(tick) ?? [Date.now(), 0];
      if (make.next().done) break;
      span[1] = Date.now();
      spans.set(tick, span);
      yield;
    }
    over = true;
  })());
  while (!over) await wait(5);
  system.clearRun(load);
  const took = [...spans.values()].map(([a, b]) => b - a);
  say(`${name}, ${burden} ms Grundlast: ${spans.size} Ticks, je Tick im Mittel ${mean(took).toFixed(1)} ms, höchstens ${Math.max(...took)} ms; Abstand der Ticks im Mittel ${mean(gaps).toFixed(1)} ms, höchstens ${Math.max(...gaps)} ms`);
}
/** Kleine Schritte ohne Ende (je etwa ein Zehntel Millisekunde) */
function* crumbs() {
  for (let n = 0; ; n++) {
    for (let i = 0; i < 1500; i++) n = (n * 31 + i) % 1000003;
    yield;
  }
}

probe("Zeitscheibe", async ({ ok, dimension, wait }) => {
  quiet(0, 400);
  await wait(100);
  for (const [name, run] of [["system.runJob", g => system.runJob(g)], ["unser job()", g => job(g, "Probe")]]) {
    for (const burden of [0, 10, 25, 40]) await observe(name, wait, burden, run, crumbs());
  }
  // eine Wegsuche zu einem Ziel, das es nicht gibt: So viele Schritte, wie eine Suche höchstens macht (zweimal im Wechsel, damit nicht der frische Platz zählt)
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 40 }), { at } = place;
  await wait(200);
  for (const [name, run] of [["Wegsuche mit job()", g => job(g, "Probe")], ["Wegsuche mit system.runJob", g => system.runJob(g)], ["Wegsuche mit job()", g => job(g, "Probe")], ["Wegsuche mit system.runJob", g => system.runJob(g)]]) {
    await observe(name, wait, 0, run, search(dimension, at, { x: at.x + 20, y: at.y + 30, z: at.z }));
    await wait(120);
  }
  // Räumt der Skript-Rechner auf (Kreise findet nur die große Runde), und wie lange hält das alles an? Zugleich der Beweis, dass der Köder in lib/messung.js anbeißt.
  for (let round = 1; round <= 3; round++) {
    let ring = {}, circles = 0;
    ring.ring = ring;
    const bait = new WeakRef(ring), steps = [];
    ring = undefined;
    while (bait.deref() && circles < 4e6) {
      const from = Date.now();
      for (let i = 0; i < 10000; i++) {
        const a = {}, b = { a };
        a.b = b;
      }
      circles += 10000;
      steps.push(Date.now() - from);
      if (circles % 50000 === 0) await wait(1);
    }
    const last = steps[steps.length - 1], usual = steps.slice(0, -1).sort((a, b) => a - b)[steps.length >> 1] ?? 0;
    say(`Aufräumen, Runde ${round}: Der Köder ${bait.deref() ? "blieb" : `verschwand nach ${circles} Kreisen`}; dieser Schritt ${last} ms, sonst ${usual} ms`);
  }
  ok(true, "gemessen");
  place.clean();
}, { seconds: 150 });
