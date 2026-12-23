// Der erste Abend in einer frischen Welt (SAMEN=… TESTS=wanderer, 14 Minuten): Einer läuft los, so schnell wie ein Spieler. Was findet er, wann – und ruckelt
// es, wenn die Bauwerke vor ihm entstehen? (Ein simulierter Spieler lädt keine Chunks: Hier zählt nur, was das Addon tut.)
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { groundAt } from "../../world/ground.js";
import { placesNear } from "../../world/places.js";

/** Blöcke je Sekunde (gehen und rennen gemischt), Sekunden, Sichtweite */
const SPEED = 5, SECONDS = 720, SEES = 90;
const gaps = [];
let last = 0;
system.runInterval(() => {
  const now = Date.now();
  if (last) gaps.push(now - last);
  last = now;
}, 1);

probe("Wanderer", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), start = world.getDefaultSpawnLocation();
  let x = start.x, z = start.z, turn = 0.6;
  const seen = new Map(), from = Date.now();
  gaps.length = 0;
  for (let t = 0; t < SECONDS; t++) {
    // ein Weg mit weiten Bögen; vor dem offenen Meer dreht er um
    turn += Math.sin(t / 47) * 0.03;
    x += Math.cos(turn) * SPEED;
    z += Math.sin(turn) * SPEED;
    const ground = groundAt(dimension, Math.floor(x), Math.floor(z));
    me.teleport({ x, y: (ground?.y ?? 90) + 1, z });
    for (const place of placesNear(dimension, me.location, 400)) {
      const b = place.box, far = Math.hypot(Math.max(b.x0 - x, 0, x - b.x1), Math.max(b.z0 - z, 0, z - b.z1));
      if (far < SEES && !seen.has(place.id)) {
        // was tief im Fels liegt, sieht niemand im Vorbeigehen
        const deep = b.y1 < 50;
        seen.set(place.id, { kind: place.kind, at: t, deep });
        console.warn(`[KAW] MESS nach ${Math.floor(t / 60)}:${String(t % 60).padStart(2, "0")} ${deep ? "(tief unten) " : ""}${place.kind} in ${Math.round(far)} Blöcken`);
      }
    }
    await wait(20);
  }
  const found = [...seen.values()].filter(s => !s.deep), sorted = [...gaps].sort((a, b) => a - b), late = n => gaps.filter(g => g > n).length;
  console.warn(`[KAW] MESS ${found.length} Bauwerke in ${Math.round((Date.now() - from) / 60000)} Minuten auf ${SPEED * SECONDS} Blöcken, das erste nach ${found[0] ? Math.round(found[0].at / 6) / 10 : "–"} Minuten; Ticks: Mitte ${sorted[sorted.length >> 1]} ms, 99 % unter ${sorted[Math.floor(sorted.length * 0.99)]} ms, über 60 ms ${late(60)}, über 100 ms ${late(100)}, längster ${sorted.at(-1)} ms`);
  ok(found.length >= 3, `nur ${found.length} Bauwerke in ${SECONDS / 60} Minuten`);
  ok(found[0]?.at < 600, `das erste erst nach ${found[0]?.at} s`);
  ok(late(100) < gaps.length * 0.002, `${late(100)} von ${gaps.length} Ticks über 100 ms`);
}, { seconds: 800 });
