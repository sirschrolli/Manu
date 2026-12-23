// Bauwerke auf fremdem Land (SAMEN=… tools/bds_cloud.sh): Erst wachsen die Felder rund um den Ursprung wie im Spiel, dann entsteht jede Art der Oberwelt,
// des Nethers und des Ends einmal dort, wo die Suche sie vormerkt. Bei jedem Bauwerk wird nachgesehen, ob es auf festem Grund steht, ob das Land ringsum
// anschließt und ob etwas herunterfällt.
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { footprint } from "../../world/build.js";
import { SITES } from "../../world/generated/sites.js";
import { groundAt, isFirm } from "../../world/ground.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { entryAt, WORLDS } from "../../world/places.js";
import { nearest, prepareUnique, realize, settleCell } from "../../world/plan.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Untersucht ein stehendes Bauwerk: hohle Stellen unter dem Boden, Stufen ringsum, fallende Blöcke, Wasser im Haus */
async function judge(place) {
  const dimension = world.getDimension(WORLDS[place.world]), b = place.box, site = SITES[place.kind], found = { hollow: 0, floor: 0, steps: 0, ring: 0, worst: 0, falling: 0, wet: 0 };
  await withLoaded(dimension, { x0: b.x0 - 8, z0: b.z0 - 8, x1: b.x1 + 8, z1: b.z1 + 8 }, async () => {
    found.falling = dimension.getEntities({ type: "minecraft:falling_block", location: { x: b.x0 - 8, y: b.y0 - 8, z: b.z0 - 8 }, volume: { x: b.x1 - b.x0 + 16, y: b.y1 - b.y0 + 16, z: b.z1 - b.z0 + 16 } }).length;
    if (!["land", "coast", "seabed"].includes(site.ground)) return;
    await work((function* () {
      for (const [i, part] of (place.spec.parts ?? [place.spec]).entries()) {
        if (!part.rows?.length || (place.spec.parts && part.floor === undefined)) continue;
        const floor = place.y - 1 + (place.entry.h?.[i] ?? 0) + (part.floor ?? 0), z0 = part.rows[0];
        for (let k = 1; k < part.rows.length; k += 2) {
          const z = place.z + z0 + (k - 1) / 2;
          // am Rand des Grundrisses fiele es auf, wenn er in der Luft hinge (innen liegen Keller)
          for (const x of new Set([part.rows[k], part.rows[k] + 1, part.rows[k + 1] - 1, part.rows[k + 1]])) {
            if (part.rows[k] > part.rows[k + 1]) continue;
            const under = dimension.getBlock({ x: place.x + x, y: floor - 1, z });
            found.floor++;
            if (!isFirm(under)) found.hollow++;
          }
          if (k % 8 === 1) yield;
        }
        const [x0, w0, x1, w1] = footprint(part.rows, part.box);
        if (place.world === "nether" || site.ground !== "land") continue;
        for (const far of [2, 5]) {
          for (let x = x0 - far; x <= x1 + far; x += 3) {
            for (let z = w0 - far; z <= w1 + far; z += 3) {
              if (x > x0 - far && x < x1 + far && z > w0 - far && z < w1 + far) { z = w1 + far - 3; continue; }
              const g = groundAt(dimension, place.x + x, place.z + z);
              if (!g) continue;
              const step = Math.abs(g.y - floor);
              found.ring++;
              if (step > 3) found.steps++;
              found.worst = Math.max(found.worst, step);
            }
          }
          yield;
        }
      }
    })(), "Prüfen");
  }, "probe");
  return found;
}
const share = (a, b) => (b ? Math.round((a / b) * 100) : 0);
const sum = {}, bad = [];
async function report(place, took, how) {
  const f = await judge(place), hollow = share(f.hollow, f.floor), steps = share(f.steps, f.ring), poor = hollow > 4 || steps > 45 || f.falling;
  say(`${poor ? "SCHLECHT " : ""}${how} ${place.world} ${place.kind}/${place.entry.v} bei ${place.x} ${place.y} ${place.z}: hohl ${hollow} %, Stufen ${steps} % (höchste ${f.worst}), fallend ${f.falling}, ${took} ms`);
  sum[place.kind] = (sum[place.kind] ?? 0) + 1;
  if (poor) bad.push(`${place.kind}/${place.entry.v} ${place.x} ${place.y} ${place.z}`);
}
const placesIn = (name, cx, cz) => ["", "t", "w"].map(extra => entryAt(name, cx, cz, extra)).filter(p => p?.standing);

probe("Samen", async ({ ok, equal }) => {
  await prepareUnique();
  const start = Date.now(), dimension = world.getDimension("overworld");
  // rund um den Ursprung, wie es ein Spieler erlebt
  let cells = 0;
  for (let r = 1; r <= 4 && Date.now() - start < 260000; r++) {
    for (let i = -r; i <= r; i++) {
      for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r || Date.now() - start > 260000) continue;
        const from = Date.now();
        await settleCell("overworld", i, j);
        cells++;
        for (const place of placesIn("overworld", i, j)) await report(place, Date.now() - from, "Feld");
      }
    }
  }
  say(`${cells} Felder in ${Math.round((Date.now() - start) / 1000)} s, darin ${Object.values(sum).reduce((a, b) => a + b, 0)} Bauwerke: ${JSON.stringify(sum)}`);
  // jede Art einmal
  const missing = [], failed = [], done = new Set(Object.keys(sum));
  for (const name of ["overworld", "nether", "end"]) {
    const there = world.getDimension(WORLDS[name]);
    for (const kind of Object.keys(SITES).filter(k => SITES[k].world === name && !done.has(k) && k !== "realm_tower")) {
      if (Date.now() - start > 1150000) break;
      const from = Date.now(), place = await nearest(kind, there, name === "end" ? { x: 1500, y: 64, z: 0 } : { x: 300, y: 64, z: 300 });
      if (!place) {
        missing.push(kind);
        continue;
      }
      const built = await realize(place);
      if (!built?.standing) failed.push(`${kind} (${place.x} ${place.z})`);
      else {
        if (built.id !== place.id) say(`${kind} zog um: ${place.id} -> ${built.id}`);
        await report(built, Date.now() - from, "Suche");
      }
    }
  }
  equal(missing, [], "überall zu finden");
  equal(failed, [], "am gesuchten Platz gebaut");
  equal(bad, [], "steht gut");
  ok(cells > 8, `nur ${cells} Felder geschafft`);
  void dimension;
}, { seconds: 1300 });
