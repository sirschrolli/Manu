// Der Nether ohne Minecrafts Festungen und Bastionen: Seine Landschaften tragen eigene Namen (tools/kaw/lands.py), unsere Bauwerke finden sie trotzdem, und
// was man früher nur aus der Festung bekam, gibt es in der Aschenesse und auf der eingestürzten Brücke.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { count } from "./lib/gelaende.js";
import { written } from "../core/lands.js";
import { haunt } from "../mobs/haunts.js";
import { unloaded } from "../mobs/spots.js";
import { RULES } from "../world/generated/rules.js";
import { SITES } from "../world/generated/sites.js";
import { withLoaded } from "../world/load.js";
import { nearest, realize } from "../world/plan.js";

const say = text => console.warn(`[KAW] MESS ${text}`), HERE = { x: 0, y: 64, z: 0 };
const found = (dimension, name) => {
  try {
    return dimension.runCommand(`locate structure ${name}`).successCount;
  } catch {
    return 0;
  }
};
probe("Nether", async ({ ok, equal }) => {
  const nether = world.getDimension("nether"), lands = new Map();
  equal([found(nether, "fortress"), found(nether, "bastion_remnant")], [0, 0], "Festung und Bastion von Minecraft");
  for (const [x, z] of [[0, 0], [700, 0], [0, 700], [-700, -700]]) {
    await withLoaded(nether, { x0: x - 24, z0: z - 24, x1: x + 24, z1: z + 24 }, () => void lands.set(written(nether, { x, y: 64, z }), nether.getBiome({ x, y: 64, z }).id), "probe");
  }
  ok([...lands].every(([real, told]) => real.startsWith("kingdomsatwar:mc_") && told === real.replace("kingdomsatwar:mc_", "minecraft:")), `Namen der Landschaften: ${JSON.stringify([...lands])}`);
  const missing = [], places = {};
  for (const kind of Object.keys(SITES).filter(kind => SITES[kind].world === "nether")) {
    const place = await nearest(kind, nether, HERE);
    if (place) places[kind] = place;
    else missing.push(kind);
  }
  say(`Bauwerke: ${Object.entries(places).map(([kind, p]) => `${kind} ${Math.round(Math.hypot(p.x, p.z))}`).join(", ")}`);
  ok(!missing.length, `Keinen Platz finden: ${missing.join(", ")}`);
  for (const [kind, wanted] of [["ash_forge", ["nether_wart", "mob_spawner"]], ["wart_brewery", ["nether_wart"]], ["broken_bridge", []], ["hortfeste", ["gold_block"]]]) {
    const place = places[kind] && (await realize(places[kind]));
    if (!ok(place?.standing, `${kind} steht nicht`)) continue;
    const { box } = place, homes = RULES.homes[place.kind] ?? [];
    await withLoaded(nether, box, () => {
      const many = wanted.length ? count(nether, box, wanted.map(id => `minecraft:${id}`)) : {}, land = nether.getBiome({ x: place.x, y: place.y, z: place.z }).id;
      say(`${place.kind} bei ${place.x} ${place.y} ${place.z} in ${land}: ${JSON.stringify(many)}, Bewohner ${[...new Set(place.people().map(one => one.id))].join(" ")}`);
      // (auf der Suche nach festem Grund rückt der Bauhof manchmal über die Grenze ins Nachbarland)
      const near = homes.some(home => nether.calculateClosestBiomeFromSeed({ x: place.x, y: 64, z: place.z }, home, { boundingSize: { x: 256, y: 128, z: 256 } }));
      ok(!homes.length || near, `${place.kind} steht in ${land}, weit weg von ${homes.join(", ")}`);
      for (const id of wanted) ok(many[id] > 0, `${place.kind} hat kein ${id}`);
      if (kind !== "ash_forge") return;
      // In der Festung erschienen Lohen und Witherskelette immer wieder (Ruten, Schädel): So muss es in der Aschenesse auch sein
      const came = {}, once = () => {
        try {
          return haunt(place);
        } catch (error) {
          if (unloaded(error)) return [];                                    // (am Rand des Geladenen – wie im Spiel: dieses Mal eben niemand)
          throw error;
        }
      };
      for (let i = 0; i < 160 && !(came["minecraft:blaze"] && came["minecraft:wither_skeleton"]); i++) for (const entity of once()) {
        came[entity.typeId] = (came[entity.typeId] ?? 0) + 1;
        entity.remove();
      }
      say(`Aschenesse: es erscheinen ${JSON.stringify(came)}`);
      ok(came["minecraft:blaze"] && came["minecraft:wither_skeleton"], `In der Aschenesse erscheinen keine Lohen oder Witherskelette: ${JSON.stringify(came)}`);
    }, "probe");
  }
}, { seconds: 260 });
