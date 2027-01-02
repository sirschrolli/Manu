// Wie weit stehen Burgen, Grenztürme und Dörfer von den anderen Bauwerken weg? Nur aus dem Weltsamen gerechnet, gebaut wird nichts. Je Art: wie viele es sind, wie viele
// näher als 16, 32 und 48 Blöcke an etwas anderem stehen, der Median und wie rau ihr Bauplatz ist.      TESTS=abstand … 900
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly, tally } from "../../world/climate.js";
import { builtUp } from "../../world/grid.js";
import { work } from "../../world/pace.js";
import { CELL } from "../../world/places.js";
import { lesserSeat } from "../../world/realms.js";
import { chores } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), FAR = 200;
const gap = (a, b) => Math.hypot(Math.max(0, a.x0 - b.x1, b.x0 - a.x1), Math.max(0, a.z0 - b.z1, b.z0 - a.z1));
const same = (a, b) => a.x0 <= b.x1 && a.x1 >= b.x0 && a.z0 <= b.z1 && a.z1 >= b.z0;

probe("Abstand der Bauwerke", async ({ ok }) => {
  const dimension = world.getDimension("overworld"), found = new Map(), cells = [];
  for (let i = -5; i <= 5; i++) for (let j = -5; j <= 5; j++) {
    const seat = lesserSeat(i, j);
    if (seat) cells.push([Math.floor(seat.x / CELL), Math.floor(seat.z / CELL), "Sitz"]);
  }
  const seats = cells.length;
  for (let i = -9; i <= 9; i += 2) for (let j = -9; j <= 9; j += 2) cells.push([i * 2, j * 2, "Raster"]);
  let castles = 0, before = tally.ms, worst = 0, held = 0;
  for (const [cx, cz] of cells) {
    const mark = tally.ms, jobs = (await eagerly(work(chores("overworld", cx, cz), "Vorhaben"))) ?? [], own = jobs.filter(job => !job.told && !job.mend);
    worst = Math.max(worst, tally.ms - mark);
    held += tally.ms - mark;
    if (own.some(job => job.kinds[0] === "realm_castle")) castles++;
    for (const job of own) {
      const { box } = job, around = { x0: box.x0 - FAR, z0: box.z0 - FAR, x1: box.x1 + FAR, z1: box.z1 + FAR };
      // (ein Dorf steht in der Vorhersage dort, wo sein Los liegt; der Bauhof rückt es ein Stück: Es zählt nicht als sein eigener Nachbar)
      const others = [...await eagerly(work(builtUp(dimension, around), "Umgebung")), ...own.filter(other => other !== job).map(other => other.box)].filter(b => !(/^village/.test(job.kinds[0]) && same(b, box)));
      const kind = /^village/.test(job.kinds[0]) ? "Dorf" : job.kinds[0], list = found.get(kind) ?? [];
      list.push(Math.min(FAR, ...others.map(b => gap(b, box))));
      found.set(kind, list);
    }
  }
  say(`${cells.length} Felder, ${castles} Burgen von ${seats} Sitzen; Fragen ${tally.ms - before} ms, Vorhaben ${held} ms, größtes Feld ${worst} ms`);
  for (const [kind, list] of found) {
    list.sort((a, b) => a - b);
    say(`${kind}: ${list.length}; unter 16: ${list.filter(d => d < 16).length}, unter 32: ${list.filter(d => d < 32).length}, unter 48: ${list.filter(d => d < 48).length}, unter 80: ${list.filter(d => d < 80).length}; kleinste ${list.slice(0, 5).map(d => d.toFixed(0)).join(" ")}, Mitte ${list[list.length >> 1].toFixed(0)}`);
  }
  ok(castles > seats * 0.4, `${castles} von ${seats} Reichen haben ihre Burg`);
}, { seconds: 860 });
