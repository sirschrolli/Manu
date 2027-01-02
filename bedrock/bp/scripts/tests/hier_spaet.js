// Ein Boss kommt erst nach seinem Platz aus dem Speicher: Es bleibt immer bei einem, und nach dem Sieg kommt keiner mehr (tests/lib/hier.js, boss/core/seat.js).
import { allBosses, withArea } from "../boss/core/index.js";
import { emit } from "../core/bus.js";
import { stage, steel } from "./lib/boss.js";
import { AWAY, lateHere, PLACES, Y } from "./lib/hier.js";
import { probe } from "./lib/probe.js";

const all = list => t => Promise.all(Object.entries(list).map(async ([name, more], i) => {
  await t.wait(i * 10);
  return lateHere(t, name, { x: 7600 + i * 300, ...more });
}));
probe("hier_spaet", all({ feuer: {}, stein: { rest: "sleeping" }, siegel: { rest: "ready" }, atoll: {} }), { seconds: 200 });

// Ventor fällt, und das Siegel ist gerade nicht geladen: Es erfährt es, sobald es wieder da ist – statt auf „wach“ zu stehen und gleich den nächsten zu rufen (boss/hueter/arena.js)
probe("hier_siegel", async ({ ok, equal, player, dimension, wait }) => {
  const x = 7300, z = -4200, at = { x: x + 0.5, y: Y, z: z + 0.5 }, { me } = await player(), body = steel(me), ground = await stage(dimension, { x, y: Y, z, size: 30 });
  const far = { x: at.x + 26, y: Y, z: at.z }, ventor = () => allBosses().filter(b => b.id === "kingdomsatwar:ventor"), there = () => dimension.isChunkLoaded(at);
  me.teleport(far);
  body.heal();
  const place = PLACES.siegel.build({ dimension, x, z, at, pair: [me] });
  await wait(60);
  place.put("awake");
  ground.drop();
  me.teleport(AWAY);
  for (let i = 0; i < 100 && there(); i++) await wait(5);
  if (!ok(!there(), "das Land bleibt geladen")) return;
  emit("boss_defeated", { id: "kingdomsatwar:ventor", lair: place.lair, at });
  await wait(20);
  await withArea(dimension, at, 24, async () => {
    me.teleport(far);
    await wait(20);
  });
  equal([place.state(), ventor().length], [2, 0], "das Siegel weiß nichts von seinem Sieg");
  me.teleport({ x: at.x + 6, y: Y, z: at.z });
  let most = 0;
  for (let i = 0; i < 60; i++) await wait(2), (most = Math.max(most, ventor().length));
  equal([place.state(), most], [2, 0], "es ruft gleich den nächsten");
  me.teleport(AWAY);
  const again = await stage(dimension, { x, y: Y, z, size: 30, floor: "minecraft:air" });
  place.clear();
  again.clean();
}, { seconds: 90 });
