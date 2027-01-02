// Wachtürme an den Grenzen der Reiche: Entstehen sie auf den Ecken der Felder, stehen sie auf dem Boden, und wacht jemand darin?   TESTS=wachturm … 330
import { probe } from "./lib/probe.js";
import { CELL, entryAt, isSettled } from "../world/places.js";
import { settleCell } from "../world/plan.js";
import { withLoaded } from "../world/load.js";
import { ownerAt } from "../world/realms.js";

probe("wachturm", async ({ ok, dimension, wait }) => {
  const border = [], start = Date.now(), towers = [];
  for (let cx = -14; cx <= 14; cx++) {
    for (let cz = -14; cz <= 14; cz++) {
      const x = cx * CELL, z = cz * CELL, own = ownerAt(x, z);
      if (own && !isSettled("overworld", cx, cz) && [[96, 0], [-96, 0], [0, 96], [0, -96]].some(([a, b]) => ownerAt(x + a, z + b)?.id !== own.id)) border.push([cx, cz]);
    }
  }
  if (!ok(border.length > 10, `${border.length} Felder an einer Grenze`)) return;
  for (let i = 0; i < border.length && towers.length < 3 && Date.now() - start < 240000; i += 3) {
    await settleCell("overworld", ...border[i]);
    const tower = entryAt("overworld", ...border[i], "w");
    if (tower?.standing) towers.push(tower);
  }
  ok(towers.length > 0, `kein Turm an ${border.length} Grenzfeldern`);
  for (const tower of towers) {
    await withLoaded(dimension, tower.box, async () => {
      await wait(20);
      const { x, y, z } = tower, holes = [];
      for (let dx = -2; dx <= 2; dx += 2) for (let dz = -2; dz <= 2; dz += 2) if (dimension.getBlock({ x: x + dx, y: y - 2, z: z + dz })?.isAir) holes.push(`${dx}/${dz}`);
      ok(holes.length < 3, `${tower.name ?? tower.kind} bei ${x} ${y} ${z}: unter dem Boden Luft (${holes.join(" ")})`);
      console.warn(`[KAW] MESS Turm ${tower.entry.v} von ${tower.entry.r} bei ${x} ${y} ${z}, Leute: ${tower.people().map(p => p.id.replace(/^\w+:/, "")).join(", ")}`);
    }, "probe");
  }
}, { seconds: 300 });
