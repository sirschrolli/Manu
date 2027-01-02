// Was kostet eine Lage den Server? Drei Durchgänge: erst nur die Uhr (Ticks, Wesen; die Rechenzeit misst tools/auslastung.py von außen, je „[KAW] PHASE“), dann
// zählen, was je Sekunde an Teilchen, Klängen und Paketen hinausgeht, zuletzt das Profil der Skripte (tools/profil.py). Aufruf mit SCHWACH=50 LAST=1.
//
//   const { rate } = await measure("Dorf", { wait, seconds: 15, each: s => … });
import { system, world } from "@minecraft/server";
import { particlesAlive } from "../../core/fx.js";
import { trail } from "../../core/time.js";
import { entryAt, settle } from "../../world/places.js";
import { arrivals } from "./ankunft.js";

let last = 0, gaps = [], clouds;
/** Schritte, die begonnen haben und noch nicht fertig sind: [Name, Beginn] */
const open = [];
/** Räumt der Skript-Rechner auf (die große Runde, die auch Kreise findet)? Ein Kreis, den niemand mehr hält, verschwindet nur dabei: [Länge des Ticks, …] */
let sweeps = [], bait;
const lay = () => {
  const ring = {};
  ring.ring = ring;
  bait = new WeakRef(ring);
};
if (typeof WeakRef === "function") lay();
system.runInterval(() => {
  const now = Date.now();
  open.length = 0;                                          // (warf ein Schritt, fehlt sein Ende)
  if (last) gaps.push(now - last);
  if (bait && !bait.deref()) {
    sweeps.push(now - last);
    lay();
  }
  last = now;
  clouds?.push(Math.max(0, ...world.getAllPlayers().map(particlesAlive)));      // so viele leben gerade vor dem, der am meisten sieht
}, 1);

/** Wie lange jeder mit `guard` benannte Schritt braucht (auf eine Millisekunde genau, Verschachteltes zählt beim Äußeren mit): So findet man, wer einen Ruckler macht. */
let steps = new Map();
/** Tick -> wie viele Millisekunden darin alle Schritte zusammen brauchten */
let beats = new Map();
const begin = name => void open.push([name, Date.now()]);
const finish = name => {
  while (open.length) {
    const [last, since] = open.pop(), took = Date.now() - since;
    if (last !== name) continue;                            // (dazwischen warf einer: Dem fehlt sein Ende)
    if (took > 0) {
      if (!open.length) beats.set(system.currentTick, (beats.get(system.currentTick) ?? 0) + took);
      const old = steps.get(name) ?? [0, 0, 0];
      steps.set(name, [old[0] + 1, Math.max(old[1], took), old[2] + took]);
    }
    return;
  }
};

/** Verteilen sich die Schritte über die Ticks, oder häufen sie sich? Mittel je Tick, je Stelle im Takt von zwanzig, und die schwersten Ticks. */
function rhythm(from, to) {
  const n = to - from, all = Array.from({ length: n }, (_, i) => beats.get(from + i) ?? 0), mean = list => list.reduce((a, b) => a + b, 0) / Math.max(1, list.length);
  const places = Array.from({ length: 20 }, (_, k) => mean(all.filter((_, i) => (from + i) % 20 === k))), top = all.map((ms, i) => [ms, from + i]).sort((a, b) => b[0] - a[0]).slice(0, 8);
  return `im Mittel ${mean(all).toFixed(2)} ms je Tick, im Takt von zwanzig ${places.map(ms => ms.toFixed(1)).join(" ")}; am schwersten ${top.map(([ms, tick]) => `${ms} ms (Tick ${tick % 200} von 200)`).join(", ")}`;
}

/** Der Bauhof soll hier nichts Neues anfangen (was vorgemerkt ist, bleibt vorgemerkt): Sonst mäße man seine Chunks statt der Wesen. */
export function quiet(x, z, r = 3) {
  const cx = Math.floor(x / 256), cz = Math.floor(z / 256);
  for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) if (!entryAt("overworld", cx + i, cz + j)) settle("overworld", cx + i, cz + j);
}
/** Wartet, bis zehn Sekunden lang kein Trupp des Bauhofs mehr an etwas arbeitet (höchstens `most` Ticks); gibt die Wartezeit in Sekunden zurück. */
export async function resting(wait, most = 6000) {
  let calm = 0, waited = 0;
  for (; waited < most && calm < 200; waited += 20) {
    const busy = world.tickingAreaManager.getAllTickingAreas().some(area => /^kaw_(vor|bau)\d?_/.test(area.identifier));
    calm = busy ? 0 : calm + 20;
    await wait(20);
  }
  return Math.round(waited / 20);
}

export const phase = name => console.warn(`[KAW] PHASE ${name}`);
const say = text => console.warn(`[KAW] MESSUNG ${text}`);

/** Alle Wesen der geladenen Welten, die häufigsten zuerst. */
export function crowd(dimensions = ["overworld"]) {
  const count = {}, things = {};
  for (const name of dimensions) {
    for (const entity of world.getDimension(name).getEntities()) {
      count[entity.typeId] = (count[entity.typeId] ?? 0) + 1;
      if (entity.typeId !== "minecraft:item") continue;
      const id = entity.getComponent("minecraft:item").itemStack.typeId;
      things[id] = (things[id] ?? 0) + 1;
    }
  }
  const sorted = list => Object.entries(list).sort((a, b) => b[1] - a[1]), most = sorted(count), lying = sorted(things).slice(0, 12).map(([id, c]) => `${c} ${id.replace(/^.*:/, "")}`).join(", ");
  return `${lying && `(am Boden: ${lying}) `}${most.reduce((n, [, c]) => n + c, 0)} Wesen: ${most.slice(0, 14).map(([id, c]) => `${c} ${id.replace(/^.*:/, "")}`).join(", ")}`;
}

export async function measure(name, { wait, seconds = 15, counting = 6, profile = 8, each, dimensions } = {}) {
  let s = 0;
  const run = async n => {
    for (let i = 0; i < n; i++) {
      await each?.(s++);
      await wait(20);
    }
  };
  await run(2);
  phase(name);
  gaps = [];
  sweeps = [];
  steps = new Map();
  beats = new Map();
  const from = system.currentTick;
  [trail.say, trail.done] = [begin, finish];
  await run(seconds);
  trail.say = trail.done = undefined;
  const to = system.currentTick;
  const ticks = gaps.slice().sort((a, b) => a - b), sum = ticks.reduce((a, b) => a + b, 0), over = ms => ticks.filter(t => t > ms).length, rate = ticks.length * 1000 / sum;
  phase("dazwischen");
  say(`${name}: ${rate.toFixed(1)} Ticks je Sekunde, im Mittel ${(sum / ticks.length).toFixed(1)} ms, 95 % unter ${ticks[Math.floor(ticks.length * 0.95)]} ms, längster ${ticks[ticks.length - 1]} ms; von ${ticks.length} über 55 ms ${over(55)}, über 75 ms ${over(75)}, über 100 ms ${over(100)}, über 200 ms ${over(200)}; aufgeräumt ${bait ? `${sweeps.length}-mal${sweeps.length ? ` (Ticks von ${sweeps.slice(0, 12).join(", ")} ms)` : ""}` : "unbekannt"}`);
  say(`${name}: ${crowd(dimensions)}`);
  say(`${name}, Schritte der Skripte: ${rhythm(from, to)}`);
  const slow = [...steps].filter(([, [, most]]) => most >= 3).sort((a, b) => b[1][1] - a[1][1]).slice(0, 10);
  if (slow.length) say(`${name}, langsame Schritte: ${slow.map(([step, [n, most, all]]) => `${step} ${most} ms (${n}-mal, zusammen ${all})`).join(", ")}`);
  if (counting) {
    const load = arrivals();
    clouds = [];
    await run(counting);
    const alive = clouds, kinds = new Map(), counts = [...load.take()].sort((a, b) => b[1] - a[1]);
    load.stop();
    for (const [id, n] of counts) {
      const key = id.split(" ")[0].replace(/^(Dimension|Player|Entity|Block)\./, "");
      kinds.set(key, (kinds.get(key) ?? 0) + n);
    }
    say(`${name}, je Sekunde: ${[...kinds].sort((a, b) => b[1] - a[1]).slice(0, 16).map(([k, n]) => `${k} ${(n / counting).toFixed(1)}`).join(", ")}`);
    clouds = undefined;
    say(`${name}, Teilchen vor einem Spieler: im Mittel ${Math.round(alive.reduce((n, c) => n + c, 0) / alive.length)}, höchstens ${Math.max(...alive)}`);
    say(`${name}, am häufigsten: ${counts.slice(0, 14).map(([k, n]) => `${k} ${(n / counting).toFixed(1)}`).join(" | ")}`);
  }
  if (profile) {
    console.warn(`[KAW] PROFIL AN ${name}`);
    await run(profile);
    console.warn("[KAW] PROFIL AUS");
    await wait(60);
  }
  return { rate, worst: ticks[ticks.length - 1] };
}

/** Der längste Tick, nachdem `act` geschah (`ticks` lang), und jeder Schritt der Skripte ab drei Millisekunden. Gibt `act` eine Funktion zurück, läuft sie am Ende. */
export async function peak(name, wait, ticks, act) {
  await wait(2);
  gaps = [];
  steps = new Map();
  [trail.say, trail.done] = [begin, finish];
  const from = Date.now(), after = act(), took = Date.now() - from;
  await wait(ticks);
  trail.say = trail.done = undefined;
  const worst = Math.max(0, ...gaps), slow = [...steps].filter(([, [, most]]) => most >= 3).sort((a, b) => b[1][1] - a[1][1]).slice(0, 8);
  console.warn(`[KAW] SPITZE ${name}: längster Tick ${worst} ms, davon über 60 ms ${gaps.filter(g => g > 60).length}; der Auslöser selbst ${took} ms${slow.length ? `; ${slow.map(([step, [n, most]]) => `${step} ${most} ms${n > 1 ? ` (${n}-mal)` : ""}`).join(", ")}` : ""}`);
  if (typeof after === "function") after();
  return worst;
}
