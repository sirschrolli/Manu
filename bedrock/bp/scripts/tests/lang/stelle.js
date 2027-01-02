// Ein einzelnes Feld genau ansehen: Was sagt die Vorhersage, was steht wirklich da (Kachel für Kachel), wo sitzt der Anker, welche Landschaft liegt in welcher Höhe? Zum Nachsehen,
// wenn eine andere Probe ein Feld meldet (FELDER unten ändern).      TESTS=stelle SAMEN=7 … 200
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { eagerly, landAt } from "../../world/climate.js";
import { PUZZLE } from "../../world/generated/puzzle.js";
import { foretell } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces, Place, spin } from "../../world/places.js";
import { levelOf } from "../../world/borders.js";

const FELDER = [["land", -5, -2]];
const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Ein Feld genau", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld");
  for (const [layer, cx, cz] of FELDER) {
    const told = await eagerly(work(foretell(dimension, layer, cx, cz), "Vorhersage"));
    if (!ok(told, `${cx},${cz}: etwas vorhergesagt`)) continue;
    const { kind, variant, q, x, z, box: b, start } = told, [level] = await eagerly(work(levelOf(dimension, told), "Höhe")), land = await eagerly(work(landAt(dimension, ...start), "Höhe"));
    say(`${kind}/${variant} q${q} bei ${x},${z}, Anfang ${start}, Höhe ${level}, Land ${JSON.stringify(land)}`);
    await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
      const anchor = Object.values(PUZZLE.anchors).find(a => a[0] === kind && a[1] === variant), [dx, dz] = spin(anchor[2], anchor[4], q);
      const column = [];
      for (let y = level - 4; y < level + 90; y++) {
        const id = dimension.getBlock({ x: x + dx, y, z: z + dz })?.typeId;
        if (id === "kingdomsatwar:site_anchor") column.push(`Anker in ${y}`);
      }
      await wait(60);
      const biomes = [];
      for (let y = -60; y < 160; y += 4) {
        const id = dimension.getBiome({ x: start[0], y, z: start[1] })?.id.split(":")[1];
        if (biomes.at(-1)?.[1] !== id) biomes.push([y, id]);
      }
      const top = dimension.getTopmostBlock({ x: start[0], z: start[1] });
      say(`Anker erwartet bei ${x + dx},${level + anchor[3]},${z + dz}: ${column.join(" ") || "keiner"}; oben ${top?.y} ${top?.typeId}; Landschaften ${biomes.map(([y, id]) => `ab ${y} ${id}`).join(", ")}`);
      say(`im Verzeichnis: ${[...cellPlaces("overworld", cx, cz)].map(p => `${p.key} ${p.kind}/${p.entry.v} ${p.entry.p} s${p.entry.s}`).join("; ") || "nichts"}`);
      const shape = new Place("overworld", `${cx},${cz}`, { k: kind, v: variant, p: [x, level, z], q, s: 2 }), { spec } = shape;
      for (const [i, [a, c, d]] of spec.tiles.entries()) {
        const tile = world.structureManager.get(`kaw:${spec.name}_${i}`), { x: w, y: h, z: l } = tile.size;
        const best = await work((function* () {
          let most = [0, 0, 0];
          for (let lift = -30; lift <= 30; lift++) {
            let right = 0, all = 0;
            for (let n = 0, cell = 0; n < 400; n++, cell = (cell + 7919) % (w * h * l)) {
              const ty = cell % h, tx = Math.floor(cell / h) % w, tz = Math.floor(cell / h / w), id = tile.getBlockPermutation({ x: tx, y: ty, z: tz })?.type.id;
              if (!id || /:(air|water|stone|dirt|grass_block|sand|deepslate)$/.test(id)) continue;
              all++;
              if (dimension.getBlock({ ...shape.at([a + tx, 0, d + tz]), y: level + c + ty + lift })?.typeId === id) right++;
            }
            if (all && right / all > most[0]) most = [right / all, lift, all];
            yield;
          }
          return most;
        })(), "Kacheln");
        say(`Kachel ${i} ab ${c} (${w}x${h}x${l}): ${(best[0] * 100).toFixed(0)} % von ${best[2]} bei Versatz ${best[1]}`);
      }
    }, "probe");
  }
}, { seconds: 180 });
