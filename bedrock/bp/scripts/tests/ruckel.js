// Der Ruckel-Test (helpers/stutter.js) findet, was ein Gerät zum Hängen bringt: Hier hält ein nachgestelltes Gerät nach jedem „random.levelup“ sechs Ticks inne.
import { Dimension, system } from "@minecraft/server";
import { measure, suspects } from "../helpers/stutter.js";
import { probe } from "./lib/probe.js";

probe("Ruckel-Test", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player({ name: "Hektisch" }), home = { ...me.location };
  const path = () => Object.getOwnPropertyDescriptor(Dimension.prototype, "playSound").value, before = path();
  let stopped = 0, heard = 0, turn = 0;
  // Klänge kommen an, wenn sie wirklich gespielt werden: Ohne sie hängt das Gerät auch nicht
  const seen = Object.getOwnPropertyDescriptor(me.constructor.prototype, "playSound"), { value } = seen;
  Object.defineProperty(me.constructor.prototype, "playSound", { ...seen, value(id, ...more) {
    if (id === "random.levelup") stopped = system.currentTick + 6, heard++;
    return value.call(this, id, ...more);
  } });
  const run = system.runInterval(() => {
    const tick = system.currentTick;
    if (tick % 50 === 0) me.playSound("random.levelup");
    if (tick % 17 === 0) me.playSound("random.pop");
    if (tick >= stopped) me.teleport({ x: home.x + Math.sin(turn / 9), y: home.y, z: home.z + Math.cos(turn / 9) }, { rotation: { x: 10, y: (turn++ * 7) % 360 - 180 } });
  }, 1);
  const first = measure(me, { part: 200 });
  await wait(5);
  equal(await measure(me), undefined, "nur einer zugleich");
  const found = await first;
  system.clearRun(run);
  Object.defineProperty(me.constructor.prototype, "playSound", seen);
  console.warn(`[KAW] Ruckel-Test ${JSON.stringify(found)}`);
  ok(found.parts.all.stops >= 6, `alles an: ${found.parts.all.stops} Hänger gefunden`);
  // (auf einem vollen Rechner stockt der Server auch einmal von selbst)
  ok(found.parts.sounds.stops <= Math.max(1, found.parts.all.stops / 3), `ohne Klänge keine mehr (${found.parts.sounds.stops})`);
  equal(found.causes[0]?.[0], "random.levelup", "Ursache gefunden");
  const [guilty, ...others] = found.causes, weight = ([, hits, luck]) => hits / (luck + 0.5);
  ok(guilty && others.every(one => weight(one) < 0.7 * weight(guilty)), `Unschuldiges bleibt dahinter: ${JSON.stringify(found.causes)}`);
  // danach ist alles wie vorher
  ok(path() === before, "Wege wieder frei");
  equal(suspects(new Map([["a", [100, 200, 300]], ["b", [5, 50, 95, 140, 190, 240, 290]]]), [{ tick: 103 }, { tick: 204 }, { tick: 303 }], 0, 1000).map(s => s[0]), ["a"], "Rechnung");
}, { seconds: 120 });
