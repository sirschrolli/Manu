// Steht ein Drachennest samt seiner Landschaft, bevor jemand dort ankommt?   TESTS=nestritt … 420
// Vier reiten zugleich auf vier Nester zu, danach fliegen zwei auf die beiden anderen, jeder aus sechzehnhundert Blöcken Entfernung und geradewegs.
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { SITES } from "../../world/generated/sites.js";
import { CELL, isSettled, placesNear, WORLDS } from "../../world/places.js";
import { prepareUnique } from "../../world/plan.js";

const say = text => console.warn(`[KAW] MESS ${text}`), FAR = 1600, NEAR = 30;

probe("Ritt zum Nest", async ({ ok, player, wait }) => {
  await prepareUnique();
  const lairs = Object.keys(SITES).filter(kind => SITES[kind].zone);
  const find = kind => placesNear(WORLDS.overworld, { x: 0, z: 0 }, 30000, kind, true)[0];
  if (!ok(lairs.length === 6 && lairs.every(find), `vorgemerkt: ${lairs.filter(find).join(", ")}`)) return;
  const from = Date.now(), steps = [];
  watchBuilding(text => {
    if (/lair|später|lädt nicht/.test(text)) steps.push(`${((Date.now() - from) / 1000).toFixed(0)} ${text}`);
  });
  const people = [];
  for (const who of ["Nord", "Ost", "Süd", "West"]) people.push((await player({ name: `${who} Nest`, mode: "Creative" })).me);
  for (const [how, speed, kinds] of [["reitet", 11, lairs.slice(0, 4)], ["fliegt", 20, lairs.slice(4)]]) {
    const trips = kinds.map((kind, i) => {
      const goal = find(kind), away = Math.hypot(goal.x, goal.z) || 1;
      // (vom Ursprung her, wie die meisten kommen)
      return { kind, me: people[i], goal, dx: goal.x / away, dz: goal.z / away, left: FAR };
    });
    for (let t = 0; trips.some(trip => trip.settled === undefined) && t < (FAR / speed + 60) * 4; t++) {
      for (const trip of trips) {
        // (ist für den Platz etwas Besseres gefunden, zieht das Nest ein Feld weiter)
        const goal = find(trip.kind) ?? trip.goal;
        trip.left = Math.max(NEAR, trip.left - speed / 4);
        if (trip.left === NEAR) trip.arrived ??= t;
        trip.me.teleport({ x: goal.x - trip.dx * trip.left, y: 150, z: goal.z - trip.dz * trip.left });
        if (goal.standing) trip.stood ??= [t, trip.left];
        if (goal.standing && isSettled("overworld", Math.floor(goal.x / CELL), Math.floor(goal.z / CELL))) trip.settled ??= [t, trip.left];
      }
      await wait(5);
    }
    for (const { kind, stood, settled, arrived = Infinity } of trips) {
      const when = at => (!at ? "nie" : at[1] > NEAR ? `${at[1].toFixed(0)} Blöcke vorher` : `${((at[0] - arrived) / 4).toFixed(0)} s nach der Ankunft`);
      say(`${kind}, jemand ${how} hin: Nest steht ${when(stood)}, Landschaft fertig ${when(settled)}`);
      ok(stood?.[1] > 100, `${kind}: Nest steht ${when(stood)}`);
    }
    for (let i = 0; i < steps.length; i += 6) say(`Bauhof ${steps.slice(i, i + 6).join(" | ")}`);
    steps.length = 0;
  }
}, { seconds: 440 });
