// Räumt Minecrafts Bauwerke in altem Land und zeichnet es vorher und nachher auf (Bilder: tools/gelaende.py). Das Paket dafür wird ohne die Zwillings-
// Landschaften gebaut (nach build.py die Dateien bp/biomes/mc_*.json löschen), dann entsteht das Land wie in den ersten Fassungen – mit Dörfern und Tempeln.
//
// Zu jeder Dorfart und jedem Tempel sucht die Probe im Umkreis von 6.000 Blöcken Stellen, an denen Minecraft in der passenden Landschaft baut. In jedes Dorf
// setzt sie vorher eine kleine Hütte aus denselben Blöcken, eine gefüllte Truhe in ein Haus, Leute und Vieh: Was Spieler gebaut haben, muss danach noch stehen.
import { BlockTypes, BlockVolume, ItemStack, world } from "@minecraft/server";
import { answers, probe } from "../lib/probe.js";
import { openAdmin } from "../../core/admin.js";
import { ceiling, count, record } from "../lib/gelaende.js";
import { instead } from "../../world/instead.js";
import { withLoaded } from "../../world/load.js";
import { watch, work } from "../../world/pace.js";
import { search, raze, survey } from "../../world/oldworld.js";
import { kin } from "../../world/pieces.js";
import { CELL, settle } from "../../world/places.js";
import { hold, spots } from "../../world/vanilla.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** [Name, Raster, Landschaften, halbe Breite der Aufnahme, so viele] */
const WANT = [
  ["Dorf Savanne", "village", ["savanna"], 100, 1], ["Dorf Ebene", "village", ["plains", "sunflower_plains", "meadow"], 100, 1], ["Wüstentempel", "temple", ["desert"], 32, 1], ["Dschungeltempel", "temple", ["jungle", "bamboo_jungle"], 32, 1],
  ["Hexenhütte", "temple", ["swampland"], 32, 1], ["Iglu", "temple", ["ice_plains", "cold_taiga"], 32, 1], ["Außenposten", "outpost", ["plains", "desert", "savanna", "taiga"], 48, 1], ["Wrack", "shipwreck", ["ocean", "deep_ocean"], 32, 1],
  ["Dorf Taiga", "village", ["taiga"], 100, 1], ["Dorf Schnee", "village", ["ice_plains"], 100, 1], ["Dorf Wüste", "village", ["desert"], 100, 1], ["Ruinen", "ruins", ["ocean", "lukewarm_ocean"], 48, 1],
  ["Monument", "monument", ["deep_ocean", "deep_lukewarm_ocean", "deep_cold_ocean"], 48, 1], ["Villa", "mansion", ["roofed_forest"], 72, 1],
];
/** Über dem Meer entsteht beim Heilen kein Wasser: Was dort neu ist, ist ausgelaufen */
const wetAbove = (dimension, { x0, z0, x1, z1 }, y1) => Object.values(count(dimension, { x0, y0: 64, z0, x1, y1, z1 }, ["minecraft:water", "minecraft:flowing_water"])).reduce((a, b) => a + b, 0);
/** Steht hier eines unserer eigenen Lager? (Sie haben auch Trampelpfade) */
let own;
function ours(dimension, { x, y, z }) {
  own ??= BlockTypes.getAll().map(type => type.id).filter(id => id.startsWith("kingdomsatwar:"));
  return dimension.containsBlock(new BlockVolume({ x: x - 10, y: y - 2, z: z - 10 }, { x: x + 10, y: y + 8, z: z + 10 }), { includeTypes: own }, true);
}
const TRACES = ["farmland", "grass_path", "composter", "bell", "hay_block"].map(name => `minecraft:${name}`);
const FOLK = ["villager_v2", "villager_v2", "villager_v2", "cat", "iron_golem"];

probe("Altland", async ({ ok, equal, player, wait }) => {
  hold.on = true;
  const dimension = world.getDimension("overworld"), only = globalThis.kawWant, slow = [], { me } = await player({ mode: "Creative" });
  let clicked = false, razed = 0;
  watch.slow = (name, ms) => slow.push(`${name} ${ms}`);
  say(`Samen ${world.seed}`);
  for (const [name, grid, biomes, half, many] of WANT.filter(([n]) => !only || only.some(o => n.includes(o)))) {
    const list = [...spots(grid, { x0: -6000, z0: -6000, x1: 6000, z1: 6000 })].sort((a, b) => Math.hypot(a.x, a.z) - Math.hypot(b.x, b.z));
    let done = 0, asked = 0;
    for (const spot of list) {
      if (done >= many || asked > 500) break;
      asked++;
      const { x, z } = spot;
      const here = biomes.some(b => {
        const at = dimension.calculateClosestBiomeFromSeed({ x: x + 8, y: 64, z: z + 8 }, `minecraft:${b}`, { boundingSize: { x: 128, y: 128, z: 128 } });
        return at && Math.hypot(at.x - x - 8, at.z - z - 8) < 10;
      });
      if (!here) continue;
      const found = (await search(dimension, { x: x + 8, z: z + 8 }, 12)).filter(f => f.kind !== "portal" && f.spot.x === x && f.spot.z === z)[0];
      say(`${name} bei ${x} ${z}: ${found ? found.kind : "nichts da"}`);
      if (!found) continue;
      done++;
      // (in einer alten Welt ist die Gegend längst erledigt: Der Bauhof stellt dort nichts mehr hin)
      for (let i = -2; i <= 2; i++) for (let j = -2; j <= 2; j++) settle("overworld", Math.floor(x / CELL) + i, Math.floor(z / CELL) + j);
      const label = `${name} ${x} ${z}`, box = { x0: x - half, z0: z - half, x1: x + half + 15, z1: z + half + 15 }, load = { x0: box.x0 - 8, z0: box.z0 - 8, x1: box.x1 + 8, z1: box.z1 + 8 };
      let from = Date.now(), plan = await survey(dimension, found), shot, built = [], people = 0, wet = 0;
      say(`${label}: ${plan.houses} Häuser, ${plan.cells.length} Zellen, ${plan.paths} Wege, fremd ${plan.foreign} ${JSON.stringify(plan.strange)}, voll ${plan.full.length}, Bewohner ${plan.folk}; angesehen in ${Date.now() - from} ms`);
      await withLoaded(dimension, load, async () => {
        const top = ceiling(dimension, box, 3) + 1, low = Math.min(...plan.cells.map(c => c[1])) - 6;
        shot = { ...box, y0: Math.max(-60, Math.min(low, 54)), y1: top };
        await work(record(dimension, `${label} vorher`, shot), "Aufnahme");
        wet = wetAbove(dimension, box, top);
        if (found.kind !== "village") return;
        // Eine kleine Hütte aus denselben Blöcken, gleich neben dem zweiten Haus; eine Truhe mit Diamanten mitten in einem Haus
        const b = plan.boxes.find(p => p.x1 - p.x0 > 5 && p.y1 - p.y0 > 4) ?? plan.boxes[0], y = Math.max(...[0, 2, 4].map(d => dimension.getTopmostBlock({ x: b.x1 + 3 + d, z: b.z0 + 2 })?.y ?? 64)) + 1;
        const put = (px, py, pz, id) => {
          dimension.setBlockType({ x: px, y: py, z: pz }, `minecraft:${id}`);
          built.push([px, py, pz, `minecraft:${id}`]);
        };
        for (let dx = 0; dx < 5; dx++) for (let dz = 0; dz < 5; dz++) for (let dy = 0; dy < 4; dy++) if (dx % 4 === 0 || dz % 4 === 0 || dy === 3) put(b.x1 + 3 + dx, y + dy, b.z0 + dz, dy === 0 ? "cobblestone" : "oak_planks");
        const inside = [];
        for (let px = b.x0 + 1; px < b.x1; px++) for (let pz = b.z0 + 1; pz < b.z1; pz++) for (let py = b.y0 + 1; py < b.y0 + 4; py++) if (dimension.getBlock({ x: px, y: py, z: pz })?.isAir && !dimension.getBlock({ x: px, y: py - 1, z: pz })?.isAir) inside.push([px, py, pz]);
        if (inside.length) {
          const [px, py, pz] = inside[Math.floor(inside.length / 2)];
          put(px, py, pz, "barrel");
          dimension.getBlock({ x: px, y: py, z: pz }).getComponent("minecraft:inventory").container.addItem(new ItemStack("minecraft:diamond", 5));
        }
        for (const [i, who] of FOLK.entries()) {
          const at = plan.boxes[(i * 3) % plan.boxes.length], entity = dimension.spawnEntity(`minecraft:${who}`, { x: at.x0 + 1.5, y: at.y1 + 2, z: at.z0 + 1.5 });
          if (i === 0) entity.nameTag = "Hugo";
        }
        people = FOLK.length;
      }, "probe");
      me.teleport({ x: x + 90, y: 200, z: z + 8 });
      if (found.kind === "village") plan = await survey(dimension, found);
      const text = `${label}: jetzt fremd ${plan.foreign} ${JSON.stringify(plan.strange)}, voll ${plan.full.length}, Bewohner ${plan.folk}`;
      slow.length = 0;
      from = Date.now();
      let gone;
      // (das erste Dorf nimmt den Weg, den ein Spielleiter nimmt: Menü, Liste, Rückfrage)
      if (found.kind === "village" && !clicked) {
        clicked = true;
        answers(me, ["kaw.alt.title", "kaw.alt.kind.village", true, false]);
        await openAdmin(me);
        await withLoaded(dimension, load, () => {
          gone = plan.cells.filter(([px, py, pz, what]) => what !== "soil" && kin(dimension.getBlock({ x: px, y: py, z: pz })?.typeId ?? "") !== what).length + plan.cells.filter(cell => cell[3] === "soil").length;
        }, "probe");
      } else gone = await raze(dimension, plan);
      say(`${text}; ${gone} von ${plan.cells.length} Blöcken abgetragen in ${Date.now() - from} ms, lange Schritte: ${slow.join(", ") || "keine"}`);
      ok(gone >= plan.cells.length * 0.9, `${label}: nur ${gone} von ${plan.cells.length} Blöcken`);
      await withLoaded(dimension, load, async () => {
        await wait(100);
        await work(record(dimension, `${label} nachher`, shot), "Aufnahme");
        const now = wetAbove(dimension, box, shot.y1);
        ok(now <= wet + 3, `${label}: ${now - wet} Blöcke Wasser sind ausgelaufen`);
        if (found.kind !== "village") return;
        const lost = built.filter(([px, py, pz, id]) => dimension.getBlock({ x: px, y: py, z: pz })?.typeId !== id);
        equal(lost.length, 0, `${label}: Von Spielern Gebautes verschwand (${lost.slice(0, 4).map(l => l.join(" "))})`);
        const area = { location: { x: box.x0, y: 0, z: box.z0 }, volume: { x: box.x1 - box.x0, y: 250, z: box.z1 - box.z0 } }, left = dimension.getEntities(area).filter(e => ["minecraft:villager_v2", "minecraft:cat", "minecraft:iron_golem"].includes(e.typeId));
        equal(left.map(e => e.nameTag), people ? ["Hugo"] : [], `${label}: Wer noch da ist`);
        const again = count(dimension, { ...box, y0: 60, y1: shot.y1 }, TRACES, at => !ours(dimension, at));
        ok(Object.values(again).reduce((a, b) => a + b, 0) <= 3, `${label}: Vom Dorf ist noch da: ${JSON.stringify(again)}`);
        for (const e of left) e.remove();
      }, "probe");
      if (found.kind !== "village" || ++razed !== 2) continue;
      // An seiner Stelle eines unserer Dörfer: Die Hütte bleibt stehen, das Dorf rückt zur Seite. (Ist daneben kein Platz mehr, geht es ohne sie auf jeden Fall)
      const middle = { x: x + 8, z: z + 8 };
      from = Date.now();
      let place = await instead(dimension, middle);
      const told = () => `${place?.kind ?? place} ${place?.info?.layout} bei ${place?.x} ${place?.y} ${place?.z} nach ${Date.now() - from} ms`;
      say(`${label}: neues Dorf neben der Hütte: ${told()}`);
      await withLoaded(dimension, load, () => {
        const lost = built.filter(([px, py, pz, id]) => dimension.getBlock({ x: px, y: py, z: pz })?.typeId !== id);
        equal(lost.length, 0, `${label}: Das neue Dorf hat die Hütte beschädigt (${lost.slice(0, 4).map(l => l.join(" "))})`);
        if (!place?.standing) for (const [px, py, pz] of built) dimension.setBlockType({ x: px, y: py, z: pz }, "minecraft:air");
      }, "probe");
      if (!place?.standing) {
        from = Date.now();
        place = await instead(dimension, middle);
        say(`${label}: neues Dorf ohne Hütte: ${told()}`);
      }
      ok(place?.standing && place.kind.startsWith("village_"), `${label}: Das neue Dorf steht nicht (${place?.kind ?? place})`);
      if (!place?.standing) continue;
      await withLoaded(dimension, load, async () => {
        me.teleport({ x: place.x + 0.5, y: place.y + 40, z: place.z + 0.5 });
        await wait(300);
        const folk = dimension.getEntities({ type: "kingdomsatwar:villager", location: { x: place.x, y: place.y, z: place.z }, maxDistance: 110 }).length;
        say(`${label}: ${folk} Leute im neuen Dorf`);
        ok(folk >= 5, `${label}: nur ${folk} Leute im neuen Dorf`);
        await work(record(dimension, `${label} neu`, { ...shot, y1: Math.max(shot.y1, place.y + 34) }), "Aufnahme");
      }, "probe");
    }
    if (!done) say(`${name}: keines gefunden (${asked} Stellen)`);
  }
  watch.slow = undefined;
  hold.on = false;
}, { seconds: 1400 });
