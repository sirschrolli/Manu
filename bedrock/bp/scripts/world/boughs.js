// Was beim Roden in der Luft hängen bliebe: Die Bäume haben Äste. Steht ihr Stamm auf dem Bauplatz, schwebten Zweige und Laub daneben. Dieses Script nimmt
// sie gleich mit. Was etwas Festes berührt (der Balken eines Hauses), Bäume, die noch stehen, und gesetztes Laub bleiben.
//
//   yield* boughs(tafel, [x0, y0, z0, x1, y1, z1], hölzer, laub)     der Kasten ist auf der Tafel (slate.js) schon gerodet; angesehen wird der Ring darum
import { BlockVolume } from "@minecraft/server";

/** So weit reicht ein Baum über seinen Stamm hinaus; so weit sieht das Script, um die Nachbarn zu erkennen; über so viele Blätter hält sich Laub am Holz:
 *  das von Minecraft vier (gemessen, tests/lang/laub.js; was weiter weg bliebe, verginge danach minutenlang Blatt für Blatt), unseres sechs (blocks/decay.js). */
const REACH = 9, SIGHT = 12, HOLD = 4, HOLD_OWN = 6;
const LEAF = 1, WOOD = 2, KEPT = 3, DONE = 4, OWN_LEAF = 5;
const LIGHT = /^minecraft:(air|.*vines?|cocoa|bee_nest|snow_layer|.*moss_carpet|pale_hanging_moss|light_block.*)$/;

export function* boughs(slate, [x0, y0, z0, x1, y1, z1], woods, leaves) {
  const ax = x0 - SIGHT, az = z0 - SIGHT, wide = x1 - x0 + 1 + 2 * SIGHT, long = z1 - z0 + 1 + 2 * SIGHT, high = y1 - y0 + 1;
  const grid = new Uint8Array(wide * long * high), logs = [], green = [];
  const place = i => ({ x: ax + (i % wide), y: y0 + Math.floor(i / (wide * long)), z: az + (Math.floor(i / wide) % long) });
  const around = i => {
    const x = i % wide, z = Math.floor(i / wide) % long, y = Math.floor(i / (wide * long)), out = [];
    if (y) out.push(i - wide * long);
    if (x) out.push(i - 1);
    if (x < wide - 1) out.push(i + 1);
    if (z) out.push(i - wide);
    if (z < long - 1) out.push(i + wide);
    if (y < high - 1) out.push(i + wide * long);
    return out;
  };
  const at = where => slate.block(where);
  let work = 0;
  const wanted = [[woods, WOOD, logs], [leaves.filter(id => id.startsWith("minecraft:")), LEAF, green], [leaves.filter(id => !id.startsWith("minecraft:")), OWN_LEAF, green]].filter(([types]) => types.length);
  // was steht im Ring?
  for (let x = ax; x < ax + wide; x += 8) {
    for (let z = az; z < az + long; z += 8) {
      const ex = Math.min(x + 7, ax + wide - 1), ez = Math.min(z + 7, az + long - 1);
      if (x >= x0 && ex <= x1 && z >= z0 && ez <= z1) continue;
      const box = new BlockVolume({ x, y: y0, z }, { x: ex, y: y1, z: ez });
      for (const [types, mark, list] of wanted) {
        for (const p of slate.dimension.getBlocks(box, { includeTypes: types }, true).getBlockLocationIterator()) {
          // (was auf der Tafel steht, ist schon gefällt oder überbaut)
          if (slate.at(p.x, p.y, p.z)) continue;
          const i = p.x - ax + wide * (p.z - az + long * (p.y - y0));
          grid[i] = mark;
          list.push(i);
          if (++work % 250 === 0) yield;
        }
        yield;
      }
    }
  }
  // Holz, das zusammenhängt (auch über Eck): Steht es irgendwo auf, oder berührt es etwas Festes?
  const edge = [], loose = [];
  for (const first of logs) {
    if (grid[first] !== WOOD) continue;
    const part = [first];
    let low = first;
    grid[first] = DONE;
    for (let k = 0; k < part.length; k++) {
      const { x, y, z } = place(part[k]);
      for (let dy = -1; dy <= 1; dy++) {
        for (let dz = -1; dz <= 1; dz++) {
          for (let dx = -1; dx <= 1; dx++) {
            const [nx, ny, nz] = [x + dx - ax, y + dy - y0, z + dz - az];
            if (nx < 0 || ny < 0 || nz < 0 || nx >= wide || ny >= high || nz >= long) continue;
            const n = nx + wide * (nz + long * ny);
            if (grid[n] !== WOOD) continue;
            grid[n] = DONE;
            part.push(n);
            if (n < low) low = n;
          }
        }
      }
      if (++work % 40 === 0) yield;
    }
    const solid = where => {
      const b = at(where);
      return !b || !LIGHT.test(b.typeId) && !/leaves/.test(b.typeId);
    };
    const { x, y, z } = place(low);
    let firm = solid({ x, y: y - 1, z }) || part.some(i => { // (am Rand des Blickfelds: Der Stamm steht wohl gleich dahinter)
      const ex = i % wide, ez = Math.floor(i / wide) % long;
      return !ex || !ez || ex === wide - 1 || ez === long - 1;
    });
    for (let k = 0; k < part.length && !firm; k++) {
      firm = around(part[k]).some(n => !grid[n] && solid(place(n)));
      if (++work % 20 === 0) yield;
    }
    (firm ? edge : loose).push(...part);
  }
  // welches Laub hält sich noch an stehendem Holz?
  let front = edge;
  for (let step = 0; step < HOLD_OWN && front.length; step++) {
    const next = [];
    for (const i of front) {
      for (const n of around(i)) {
        if (grid[n] !== OWN_LEAF && (grid[n] !== LEAF || step >= HOLD)) continue;
        grid[n] = KEPT;
        next.push(n);
      }
      if (++work % 150 === 0) yield;
    }
    front = next;
  }
  // der Rest hängt in der Luft
  for (const i of [...loose, ...green]) {
    if (grid[i] === KEPT) continue;
    const where = place(i);
    if (where.x < x0 - REACH || where.x > x1 + REACH || where.z < z0 - REACH || where.z > z1 + REACH) continue;
    const b = at(where);
    if (!b || b.permutation.getState("persistent_bit") || b.permutation.getState("kaw:persistent")) continue;
    slate.run(where.x, where.z, where.y, where.y, "minecraft:air");
    if (++work % 60 === 0) yield;
  }
}
