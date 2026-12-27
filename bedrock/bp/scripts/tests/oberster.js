// Was von oben und von unten zu sehen ist. Gemessen auf 1.26.71:
//   `getTopmostBlock` sieht durch Wasser, Lava, Laub und Pflanzen hindurch bis zum ersten festen Block.
//   `getBlockBelow` und `getBlockAbove` sehen mit `includePassableBlocks: false` nur volle Blöcke – kein Laub, keine Treppe, keine Stufe, kein Glas.
//   Wasser und Lava sieht mit `includePassableBlocks: false` niemand, auch kein Strahl, was immer `includeLiquidBlocks` sagt.
// Wer das nicht weiß, stellt ein Lager auf den Seegrund, springt in einen Lavasee, lässt es unter einem Dach regnen oder findet nie einen Wipfel. Hier wird es
// nachgemessen (ändert sich das Spiel, fällt es auf), und alle, die einen Platz suchen, bekommen Pfütze, Teich, Lava und Baum vorgesetzt.
import { stand } from "../admin/landing.js";
import { struck } from "../core/ray.js";
import { openSky } from "../core/sky.js";
import { findSpot } from "../mobs/spots.js";
import { ground as dry } from "../story/ambush.js";
import { REACH, SIDE, STEP, survey } from "../story/intro/stage.js";
import { groundAt } from "../town/sites.js";
import { soil } from "../town/villageinn.js";
import { ground as muster } from "../war/realm/raids.js";
import { footing } from "../world/ground.js";
import { probe } from "./lib/probe.js";

const CELLS = { land: [], pfuetze: ["water"], teich: ["water", "water"], tang: ["seagrass", "water"], lava: ["lava"], gras: ["short_grass"], schnee: ["snow_layer"], baum: ["air", "air", "air", "oak_leaves"] };
const ROOFS = { frei: "air", stein: "stone", treppe: "oak_stairs", stufe: "oak_slab", laub: "oak_leaves", wasser: "water", eis: "ice", glas: "glass", scheibe: "glass_pane", zaun: "oak_fence", gitter: "iron_bars", netz: "web" };

probe("Von oben gesehen", async ({ equal, dimension, at, wait }) => {
  const y = Math.floor(at.y) + 2, z = Math.floor(at.z), home = { x: Math.floor(at.x) - 12, y, z }, set = (x, height, dz, id) => dimension.getBlock({ x, y: height, z: z + dz }).setType(`minecraft:${id}`);
  const columns = Object.entries(CELLS).map(([name, above], i) => {
    const x = home.x + i * STEP;
    set(x, y - 1, 0, "grass_block");
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) for (let k = -1; k < 2; k++) set(x + dx, y + k, dz, "stone");
    above.forEach((id, k) => set(x, y + k, 0, id));
    return [name, x];
  });
  await wait(4);
  const all = look => Object.fromEntries(columns.map(([name, x]) => [name, look(x)])), height = found => found && Math.floor(found.y) - y, down = { x: 0, y: -1, z: 0 };
  const flat = { land: 0, pfuetze: 0, teich: 0, tang: 0, lava: 0, gras: 0, schnee: 0, baum: 0 }, seen = { land: 0, pfuetze: 1, teich: 2, tang: 2, lava: 1, gras: 0, schnee: 0, baum: 4 };
  const onLand = { land: 0, pfuetze: "–", teich: "–", tang: "–", lava: "–", gras: 0, schnee: 0, baum: 0 };
  equal(all(x => dimension.getTopmostBlock({ x, z }).y - y + 1), flat, "Spiel: getTopmostBlock findet immer den festen Boden");
  equal(all(x => dimension.getBlockBelow({ x, y: y + 20, z }, { includeLiquidBlocks: true, includePassableBlocks: false }).y - y + 1), flat, "Spiel: getBlockBelow ohne Durchlässiges sieht weder Wasser noch Laub");
  equal(all(x => footing(dimension, { x, y: y + 20, z }).y - y + 1), seen, "footing: Wasser, Lava und Laub, aber kein Gras");
  equal(all(x => struck(dimension, { x: x + 0.5, y: y + 9, z: z + 0.5 }, down, 20, { liquids: true }).block.y - y + 1), seen, "struck mit liquids: ein Strahl, den Wasser und Lava aufhalten");
  equal(all(x => height(dry(dimension, x, z)) ?? "–"), onLand, "Orte der Questreihen, Lager der Banden");
  equal(all(x => height(muster(dimension, x, z)) ?? "–"), onLand, "Sammelplatz der Heerhaufen");
  equal(all(x => height(stand(dimension, x, z)) ?? "–"), onLand, "Ankunft auf Befehl");
  equal(all(x => height(findSpot(dimension, x, z, y + 12, {}, 0)) ?? "–"), onLand, "Wesen, die Scripts erscheinen lassen");
  equal(all(x => { const found = soil(dimension, x, z); return found === undefined ? "–" : found - y; }), onLand, "Herberge im Dorf");
  equal(all(x => { const g = groundAt(dimension, x, z); return [g.y - y, g.water]; }), { land: [0, false], pfuetze: [0, false], teich: [0, true], tang: [0, true], lava: [0, false], gras: [0, false], schnee: [0, false], baum: [0, false] },
    "Bauplatz: erst zwei Lagen Wasser stören, wie in Java");
  // das Intro: Höhe des obersten Blocks samt Laub und Wasser
  const map = await survey(dimension, home), cell = i => map[(REACH / STEP + i) * SIDE + REACH / STEP];
  equal(Object.fromEntries(columns.map(([name], i) => [name, cell(i) && [cell(i).y - y, cell(i).tree, cell(i).wet]])),
    { land: [0, false, false], pfuetze: [1, false, true], teich: [2, false, true], tang: [2, false, true], lava: [1, false, true], gras: [0, false, false], schnee: [0, false, false], baum: [4, true, false] }, "Schauplatz des Intros");

  // Freier Himmel? Dächer aus Treppen und Stufen, Laub, Wasser und Eis verdecken ihn, Glas, Zäune und Gitter nicht
  // (über dem Platz hängt manchmal noch etwas von einer Probe davor)
  for (const [low, high] of [[y + 3, y + 22], [y + 23, y + 42]]) dimension.runCommand(`fill ${Math.floor(at.x) - 17} ${low} ${z + 3} ${Math.floor(at.x) + 2} ${high} ${z + 11} air`);
  const spots = Object.entries(ROOFS).map(([name, id], i) => {
    const p = { x: Math.floor(at.x) - 15 + (i % 6) * 3, y: y + 4, z: z + 5 + Math.floor(i / 6) * 4 };
    for (const [dx, dy, dz] of [[1, 0, 0], [-1, 0, 0], [0, 0, 1], [0, 0, -1], [0, -1, 0]]) dimension.getBlock({ x: p.x + dx, y: p.y + dy, z: p.z + dz }).setType("minecraft:barrier");
    dimension.getBlock(p).setType(`minecraft:${id}`);
    dimension.getBlock({ ...p, y: p.y - 1 }).setType("minecraft:air");
    return [name, p];
  });
  await wait(1);
  equal(Object.fromEntries(spots.map(([name, p]) => [name, openSky(dimension, { x: p.x + 0.5, y: y - 0.4, z: p.z + 0.5 })])),
    { frei: true, stein: false, treppe: false, stufe: false, laub: false, wasser: false, eis: false, glas: true, scheibe: true, zaun: true, gitter: true, netz: true }, "freier Himmel");
}, { seconds: 60 });
