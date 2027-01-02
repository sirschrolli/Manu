// Messung: Wie fliegt der Drache? Anfahren, Ausgleiten, Steigen, Sinken, Wenden, Aufsetzen – Weg und Tempo je Tick, wie der Server sie rechnet.
//   build.py … --proben lang/flugmessung
import { system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { giveDragon } from "../../companions/admin.js";
import { pretend } from "../../companions/inputs.js";
import { stateOf } from "../../companions/dragon/data.js";
import { mountOf } from "../../companions/ride.js";

const say = (...x) => console.warn("[KAW] FLUG", ...x);
const n = (v, d = 2) => v.toFixed(d);
const wrap = a => ((a + 540) % 360 + 360) % 360 - 180;

probe("Flugmessung", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player({ name: "Flieger" });
  world.tickingAreaManager.createTickingArea("kaw_flug", { dimension, from: { x: -40, y: 0, z: -90 }, to: { x: 40, y: 0, z: 90 } });
  await wait(60);
  const send = (action, ...args) => system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: "Flieger", action, args }));
  for (const stage of [4, 5]) {
    const dragon = giveDragon(me, "fire", stage);
    await wait(6);
    dragon.getComponent("minecraft:rideable").addRider(me);
    await wait(6);
    pretend(me, { jump: true });
    await wait(4);
    pretend(me, {});
    ok(mountOf(dragon)?.air, `Stufe ${stage}: hebt nicht ab (${stateOf(dragon).lage})`);
    /** Eine Lage: `walk` [seitwärts, vorwärts], `look(tick)` gibt { x, y }, `keys`, `jump`: der Spieler springt jeden Tick. */
    const run = async (name, { walk, look = () => ({ x: 0, y: 0 }), keys = {}, jump = false, ticks = 60, from = { x: 0.5, y: 180, z: -60.5 }, before = 0, every = 5, stopAt }) => {
      send("stop");
      pretend(me, {});
      dragon.teleport(from, { rotation: { x: 0, y: 0 } });
      dragon.clearVelocity();
      me.setRotation(look(0));
      await wait(before || 6);
      const start = { ...dragon.location }, rows = [];
      let last = start, top = 0;
      pretend(me, keys);
      for (let i = 0; i < ticks; i++) {
        me.setRotation(look(i));
        if (walk && (i === 0 || i % 10 === 0) && !(stopAt && i >= stopAt)) send("walk", walk[0], walk[1], 1);
        if (stopAt === i) send("stop"), pretend(me, {});
        if (jump) send("jump");
        await wait(1);
        const p = dragon.location, d = { x: p.x - last.x, y: p.y - last.y, z: p.z - last.z }, v = Math.hypot(d.x, d.y, d.z);
        top = Math.max(top, v);
        if (i % every === every - 1 || i < 3) rows.push(`${i + 1}:${n(d.x)}/${n(d.y)}/${n(d.z)}|${n(wrap(dragon.getRotation().y), 0)}`);
        last = { ...p };
      }
      const e = dragon.location;
      say(`S${stage} ${name}: weg ${n(e.x - start.x, 1)}/${n(e.y - start.y, 1)}/${n(e.z - start.z, 1)} spitze ${n(top * 20, 1)} B/s (${stateOf(dragon).lage}) tempo ${n(dragon.getComponent("minecraft:flying_speed")?.value ?? 0, 3)} :: ${rows.join(" ")}`);
    };
    await run("schweben", { ticks: 40 });
    await run("voraus, dann loslassen", { walk: [0, 1], keys: { forward: 1 }, ticks: 90, stopAt: 60 });
    await run("steil hinauf 60", { walk: [0, 1], keys: { forward: 1 }, look: () => ({ x: -60, y: 0 }), ticks: 50, from: { x: 0.5, y: 150, z: -60.5 } });
    await run("Sturzflug 60", { walk: [0, 1], keys: { forward: 1 }, look: () => ({ x: 60, y: 0 }), ticks: 40, from: { x: 0.5, y: 230, z: -60.5 } });
    await run("nur springen", { jump: true, keys: { jump: true }, ticks: 40, from: { x: 0.5, y: 150, z: 0.5 } });
    await run("voraus und springen", { walk: [0, 1], jump: true, keys: { jump: true, forward: 1 }, ticks: 50, from: { x: 0.5, y: 150, z: -60.5 } });
    await run("ducken im Stand", { keys: { sneak: true }, ticks: 40, from: { x: 0.5, y: 200, z: 0.5 } });
    await run("voraus und ducken", { walk: [0, 1], keys: { sneak: true, forward: 1 }, ticks: 50, from: { x: 0.5, y: 200, z: -60.5 } });
    await run("rückwärts", { walk: [0, -1], keys: { forward: -1 }, ticks: 40, from: { x: 0.5, y: 180, z: 0.5 } });
    await run("seitwärts", { walk: [1, 0], keys: { strafe: 1 }, ticks: 40, from: { x: 0.5, y: 180, z: 0.5 } });
    await run("Kurve 90 Grad nach 40", { walk: [0, 1], keys: { forward: 1 }, look: i => ({ x: 0, y: i < 40 ? 0 : 90 }), ticks: 70, every: 2 });
    await run("Kehre 180 Grad nach 40", { walk: [0, 1], keys: { forward: 1 }, look: i => ({ x: 0, y: i < 40 ? 0 : 179 }), ticks: 80, every: 4 });
    await run("in den Boden", { walk: [0, 1], keys: { forward: 1 }, look: () => ({ x: 25, y: 0 }), ticks: 60, from: { x: 0.5, y: at.y + 8, z: -14.5 }, every: 3 });
    dragon.getComponent("minecraft:rideable").ejectRiders();
    await wait(10);
    dragon.remove();
    pretend(me);
  }
  world.tickingAreaManager.removeTickingArea("kaw_flug");
}, { seconds: 240 });
