// Trägt ganze Bauwerke des Weltgenerators so ab, wie es am Rand älteren Landes mit Resten geschieht (world/remains.js) – je Untergrund eins, und eins, in dem jemand wohnt. Zeichnet
// das Gelände vorher und nachher auf (tools/gelaende.py).      TESTS=reste … 900
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { ceiling, record } from "../lib/gelaende.js";
import { eagerly } from "../../world/climate.js";
import { isFresh } from "../../world/era.js";
import { SITES } from "../../world/generated/sites.js";
import { groundAt, isNatural, isSoft, isWater } from "../../world/ground.js";
import { seek } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { watch, work } from "../../world/pace.js";
import { cellPlaces, Place, strike } from "../../world/places.js";
import { raze } from "../../world/remains.js";
import { marksOf, stands } from "../../world/torn.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Eins je Untergrund: Land mit Keller, großes Land, im Fels, Grund des Meeres, auf dem Wasser, tief unten */
const KINDS = ["crypt", "dungeon", "hunting_lodge", "aqueduct", "sunken_temple", "clam_field", "treasure_isle", "pirate_ship", "troll_den", "crystal_grotto"];

/** Pflanzen und Muscheln der Mod: Die wachsen nach dem Heilen von selbst nach */
const GROWN = /lavender|garden_rose|_shells$|glow_algae|giant_kelp|_coral|crystal_formation/;
/** Wie viele Stufen von mehr als drei Blöcken hat der Boden? */
function steps(dimension, { x0, z0, x1, z1 }) {
  const y = new Map();
  let n = 0;
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) {
    const g = groundAt(dimension, x, z)?.y;
    y.set(x * 4096 + z, g);
    for (const other of [y.get((x - 1) * 4096 + z), y.get(x * 4096 + z - 1)]) if (g !== undefined && other !== undefined && Math.abs(other - g) > 3) n++;
  }
  return n;
}
/** Was in diesem Kasten nicht gewachsen ist: { Kennung: Anzahl } */
function* strange(dimension, { x0, y0, z0, x1, y1, z1 }) {
  const out = {};
  let n = 0;
  for (let x = x0; x <= x1; x++) for (let z = z0; z <= z1; z++) for (let y = y0; y <= y1; y++) {
    if (++n % 400 === 0) yield;
    const id = dimension.getBlock({ x, y, z })?.typeId;
    if (id && id !== "minecraft:air" && !isNatural(id) && !isSoft(id) && !isWater(id) && !GROWN.test(id)) out[id.replace("minecraft:", "")] = (out[id.replace("minecraft:", "")] ?? 0) + 1;
  }
  return out;
}

probe("Reste abtragen", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), slow = [], log = [];
  watch.slow = (name, ms) => /Rest|Spuren|Nachsehen/.test(name) && slow.push(`${name} ${ms} ms`);
  watchBuilding(text => /Rest/.test(text) && log.push(text));
  for (const kind of KINDS) {
    const told = await eagerly(work(seek(dimension, kind, { x: 3000, z: 3000 }, 9000), "Suche"));
    if (!ok(told, `${kind}: gefunden`)) continue;
    const b = told.box, find = () => [...cellPlaces("overworld", told.cx, told.cz)].find(place => place.kind === kind && place.standing);
    // (so geladen meldet sich der Anker, wie wenn jemand davorsteht)
    await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
      for (let i = 0; i < 60 && !(find() && !find().entry.f); i++) await wait(10);
    }, "probe");
    const place = find();
    if (!ok(place, `${kind}: eingetragen`)) continue;
    const { box } = place, around = { x0: box.x0 - 12, z0: box.z0 - 12, x1: box.x1 + 12, z1: box.z1 + 12 }, inner = { ...box, y0: Math.max(-60, box.y0), y1: Math.min(box.y1, 200) };
    const [field, extra] = place.key.split("/"), [cx, cz] = field.split(",").map(Number);
    let before, shot;
    await withLoaded(dimension, around, async () => {
      await wait(20);
      const top = SITES[kind].ground !== undefined && kind !== "troll_den" && kind !== "crystal_grotto" ? ceiling(dimension, around, 2) : box.y1 + 6;
      shot = { ...around, y0: Math.max(-63, box.y0 - 4), y1: Math.max(box.y1 + 3, Math.min(top + 2, box.y1 + 30)) };
      await work(record(dimension, `${kind} vorher`, shot), "Aufnahme");
      before = steps(dimension, around);
    }, "probe");
    strike("overworld", cx, cz, extra);
    const rest = new Place("overworld", field, { ...place.entry }), keys = new Set(), start = Date.now();
    for (let a = box.x0 >> 4; a <= box.x1 >> 4; a++) for (let c = box.z0 >> 4; c <= box.z1 >> 4; c++) keys.add(`${a},${c}`);
    const gone = await withLoaded(dimension, around, async () => {
      ok([...keys].every(key => isFresh(dimension, ...key.split(",").map(Number))), `${kind}: jeder Chunk trägt die Marke dieser Fassung`);
      return raze(rest, keys);
    }, "probe");
    say(`${kind}/${place.entry.v} (${SITES[kind].ground}) bei ${place.x},${place.y},${place.z} q${place.turn}: ${gone?.length} Chunks in ${((Date.now() - start) / 1000).toFixed(1)} s; ${log.splice(0).join(" | ")}`);
    if (!ok(gone?.length, `${kind}: abgetragen`)) continue;
    await withLoaded(dimension, around, async () => {
      await wait(40);
      const left = await work(strange(dimension, inner), "Zählen"), after = steps(dimension, around), marks = await work(marksOf(rest), "Spuren"), still = [...marks].filter(([, list]) => !list.plain && (stands(dimension, list) ?? 0) > 0.3);
      await work(record(dimension, `${kind} nachher`, shot), "Aufnahme");
      const sum = Object.values(left).reduce((a, c) => a + c, 0);
      say(`${kind}: Stufen ${before} -> ${after}, übrig ${sum} (${Object.entries(left).sort((a, c) => c[1] - a[1]).slice(0, 8).map(([id, n]) => `${id} ${n}`).join(", ")})`);
      ok(!still.length, `${kind}: nichts mehr davon zu erkennen (${still.map(([key]) => key)})`);
      ok(sum < 40, `${kind}: höchstens ein paar fremde Blöcke übrig (${sum})`);
    }, "probe");
  }
  say(`über dem Maß: ${slow.length} (${slow.slice(0, 8).join("; ")})`);
  watchBuilding(undefined);
}, { seconds: 860 });
