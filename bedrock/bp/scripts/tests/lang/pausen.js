// Pausen der Welt: Kommt jeder Tick pünktlich, und wie lange hält die Müllabfuhr des Skript-Rechners das Spiel an?
// (Der Nutzer meldete am 23.12.2026 „alle paar Sekunden Ruckler“, auf dem Realm wie in der eigenen Welt, auch im Stehen.)
//   TESTS=pausen … 300
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { skipStart } from "../../story/start.js";

const say = text => console.warn(`[KAW] PAUSE ${text}`);

/** Wie lange steht alles still, wenn der Rechner seinen Müll zählt? Kreise (a zeigt auf b, b auf a) räumt nur die große Runde weg. */
async function collect(wait, rounds, title) {
  const slow = [], usual = [];
  for (let round = 0; round < rounds; round++) {
    const start = Date.now();
    for (let i = 0; i < 2000; i++) {
      const a = {}, b = { a };
      a.b = b;
    }
    const took = Date.now() - start;
    usual.push(took);
    if (took > 25) slow.push(`${round}:${took}`);
    if (round % 4 === 3) await wait(1);
  }
  usual.sort((a, b) => a - b);
  say(`${title}: ${rounds} Runden, gewöhnlich ${usual[rounds >> 1]} ms, lang: ${slow.join(" ") || "keine"}`);
}

probe("Pausen", async ({ ok, player, dimension, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle true", "doweathercycle true"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(3000);
  await collect(wait, 400, "vor dem ersten Spieler");
  const x = 300.5, z = 300.5;
  dimension.runCommand(`tickingarea add circle ${x} 64 ${z} 4 pausen true`);
  for (let i = 0; i < 200; i++) {
    await wait(5);
    try {
      if (dimension.getTopmostBlock({ x, z })) break;
    } catch {
      // noch nicht
    }
  }
  const { me } = await player({ name: "Stiller", at: { x, y: dimension.getTopmostBlock({ x, z }).y + 1, z } });
  try {
    skipStart?.(me);
  } catch {
    // schon begonnen
  }
  await wait(600);
  // Abstand der Ticks, zwei Minuten lang
  let last = Date.now(), first = last;
  const late = [];
  const run = system.runInterval(() => {
    const now = Date.now(), gap = now - last;
    last = now;
    if (gap > 75) late.push(`${((now - first) / 1000).toFixed(1)}s:${gap}`);
  }, 1);
  await wait(2400);
  system.clearRun(run);
  say(`Ticks über 75 ms in ${Math.round((last - first) / 1000)} s: ${late.length} – ${late.join(" ").slice(0, 700)}`);
  await collect(wait, 900, "mit Spieler");
  ok(true, "gemessen");
}, { seconds: 280 });
