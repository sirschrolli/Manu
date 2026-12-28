// Eine Karte zu einem Ort, aufgeschlagen (finds/maps.js, town/landmap.js): das Land ringsum aus dem Weltsamen, ein rotes X am Ziel, er selbst, wo er steht – oder am Rand.
import { system, world } from "@minecraft/server";
import { MARK, MARKS, PIECE } from "../data/land_glyphs.js";
import { mapTo, open } from "../finds/maps.js";
import { COLS, NEAR, ROWS, chartOf, mapRows, mapped, measured, sketched } from "../town/landmap.js";
import { tally } from "../world/climate.js";
import { open as look, scene } from "./lib/augen.js";
import { answers, probe } from "./lib/probe.js";

const GRID = 128, grid = n => Math.round(n / GRID) * GRID;

probe("siedlung_karten", async ({ ok, equal, player, at, wait }) => {
  scene("Karte zu einem Ort");
  look();
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), bag = me.getComponent("minecraft:inventory").container;
  // Zeichen in einer Karte: Name -> [Spalte, Zeile]
  const signs = rows => Object.fromEntries(rows.flatMap((row, j) => {
    let c = 0;
    return [...row.replace(/§./g, "")].map(letter => {
      const n = letter.charCodeAt(0) - MARK, name = n >= 0 && Object.keys(MARKS).find(key => MARKS[key] === n - (n % 16)), here = c;
      c += n >= 0 ? 3 : 1;
      return name && [name, [here + 1, j]];
    }).filter(Boolean);
  }));
  const goal = { x: at.x + 700, z: at.z - 400 }, mid = { x: grid(goal.x), z: grid(goal.z) }, own = chartOf(world.getDimension("minecraft:overworld"), mid);
  bag.setItem(0, mapTo("rumor", { ...goal, dimension: "minecraft:overworld" }));
  me.selectedSlotIndex = 0;
  // (schlechtester Fall: Er schlägt sie im selben Augenblick auf, in dem er sie bekommt)
  const since = system.currentTick, asked = tally.asked, hits = tally.hits, seconds = () => ((system.currentTick - since) / 20).toFixed(1);
  answers(me, ["kaw.map.close"]);
  await open(me);
  console.warn(`[KAW] MESSUNG Ortskarte offen nach ${seconds()} s, davon gezeichnet ${Math.round(measured(own) * 100)} %`);
  ok(measured(own) > 0.03, `Das Blatt geht auf, und vom Land sind erst ${(measured(own) * 100).toFixed(1)} % gezeichnet`);
  for (let i = 0; i < 90 && !sketched(own); i++) await wait(10);
  console.warn(`[KAW] MESSUNG Ortskarte in groben Zügen nach ${seconds()} s`);
  for (let i = 0; i < 80 && !mapped(own); i++) await wait(20);
  console.warn(`[KAW] MESSUNG Ortskarte: nach ${seconds()} s ${Math.round(measured(own) * 100)} %, ${tally.asked - asked} Fragen, ${tally.hits - hits} Treffer`);
  ok(sketched(own) && measured(own) > 0.35, `Nach anderthalb Minuten sind erst ${Math.round(measured(own) * 100)} % gezeichnet`);
  answers(me, ["kaw.map.close"]);
  await open(me);
  for (let j = 0; j < ROWS; j++) console.warn(`[KAW] ORTSKARTE ${own.land.slice(j * COLS, (j + 1) * COLS)}`);
  const near = signs(mapRows(own.land, [{ x: goal.x - mid.x, z: goal.z - mid.z, sign: "cross", must: true }, { x: at.x - mid.x, z: at.z - mid.z, sign: "here0", must: true }], NEAR));
  ok(near.cross && near.here0 && near.rose0, `Auf der Karte fehlt etwas: ${JSON.stringify(near)}`);
  // er steht im Südwesten des Ziels: 700 Blöcke sind neunzehn Felder, 400 Blöcke gut drei Zeilen
  ok(Math.abs(near.cross[0] - near.here0[0] - 700 / NEAR.across) < 1.5 && Math.abs(near.here0[1] - near.cross[1] - 400 / NEAR.down / 2) < 1, `Er steht falsch: ${JSON.stringify(near)}`);
  // … und wer weit weg ist, steht am Rand
  const far = signs(mapRows(own.land, [{ x: 0, z: 0, sign: "cross", must: true }, { x: 9000, z: -9000, sign: "here1", must: true }], NEAR));
  equal([far.here1, far.rose0], [[COLS - 2, 0], [1, 0]], "Weit im Nordosten: am Rand, und die Windrose macht Platz");
  // noch gar nichts gemessen: leeres Papier, alle Zeilen gleich breit
  const blank = mapRows(undefined, []);
  equal([blank.length, new Set(blank.flatMap(row => [...row.replace(/§./g, "")]).filter(c => c.charCodeAt(0) < MARK)).size, blank[5].replace(/§./g, "").length], [ROWS / 2, 1, COLS], "Leeres Blatt");
  ok(blank[5].charCodeAt(2) >= PIECE, "Das leere Blatt ist nicht aus Kartenstücken");
}, { seconds: 130 });
