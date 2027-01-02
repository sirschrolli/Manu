// Vier Spieler rennen drei Minuten lang in vier Richtungen durch neues Land (wie Freunde auf einem Realm): Was mutet das Bauen ihren Geräten zu, und kommt
// jeder Tick pünktlich?   TESTS=rennen … 420
import { system, world } from "@minecraft/server";
import { measure } from "../lib/last.js";
import { probe } from "../lib/probe.js";
import { skipStart } from "../../story/start.js";

const SPEED = 5.6 / 20;
probe("rennen", async ({ ok, player, dimension, wait }) => {
  for (const rule of ["domobspawning true", "dodaylightcycle false", "doweathercycle false"]) dimension.runCommand(`gamerule ${rule}`);
  world.setTimeOfDay(3000);
  const people = [];
  for (const [name, dx, dz] of [["Nord", 0.2, -1], ["Ost", 1, 0.2], ["Süd", -0.2, 1], ["West", -1, -0.2]]) {
    const { me } = await player({ name });
    try {
      skipStart?.(me);
    } catch {
      // schon begonnen
    }
    me.runCommand("gamemode survival @s");
    me.addEffect("resistance", 12000, { amplifier: 4, showParticles: false });
    people.push({ me, dx, dz, x: me.location.x + dx * 40, z: me.location.z + dz * 40, stuck: 0 });
  }
  await wait(100);
  const load = measure(() => people.map(p => p.me));
  const run = system.runInterval(() => {
    for (const p of people) {
      if (!p.me.isValid) continue;
      const x = p.x + p.dx * SPEED * 4, z = p.z + p.dz * SPEED * 4;
      try {
        const top = dimension.getTopmostBlock({ x, z });
        if (!top) throw new Error("leer");
        p.me.teleport({ x, y: top.y + 1, z }, { rotation: { x: 0, y: Math.atan2(-p.dx, p.dz) * 180 / Math.PI } });
        Object.assign(p, { x, z });
      } catch {
        p.stuck++;
      }
    }
  }, 4);
  await wait(3600);
  system.clearRun(run);
  const { seconds, calls, cubes, sum, busy, late } = load.report();
  load.stop();
  const say = text => console.warn(`[KAW] RENNEN ${text}`);
  say(`${seconds} s; Aufrufe, die Blöcke ändern: ${sum[0]} insgesamt, höchste je Sekunde ${calls.join(" ")}`);
  say(`neu zu zeichnende Würfel: ${sum[1]} insgesamt, höchste je Sekunde ${cubes.join(" ")}; Sekunden mit mehr als 20: ${busy}`);
  say(`Ticks über 75 ms: ${late.length} – ${late.join(" ").slice(0, 900)}`);
  say(`gewartet auf Land: ${people.map(p => p.stuck).join(" ")}; gelaufen: ${people.map(p => Math.round(Math.hypot(p.x, p.z))).join(" ")}`);
  ok(true, "gemessen");
}, { seconds: 400 });
