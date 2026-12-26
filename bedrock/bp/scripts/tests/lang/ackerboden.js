// Bleibt der Ackerboden der Felder heil – auf ebenem und auf gewachsenem Land, mit und ohne Bauer? Läuft nur, wenn man sie nennt: --proben ackerboden
import { world } from "@minecraft/server";
import { clearing, ground } from "../../story/ambush.js";
import { spawnCitizen } from "../../town/citizens.js";
import { bounds, designs } from "../../town/plans.js";
import { check } from "../../town/sites.js";
import { today } from "../../town/state.js";
import { withLoaded } from "../../world/load.js";
import { placesNear } from "../../world/places.js";
import { probe } from "../lib/probe.js";
import { endTown, newTown, raise, storage } from "../lib/siedlung.js";

const say = text => console.warn(`[KAW] ${text}`);
probe("ackerboden", async ({ ok, player, dimension, wait }) => {
  world.setAbsoluteTime(24000 * 10 + 1500);
  const { me } = await player({ mode: "Creative" });
  const land = dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, "minecraft:plains", { boundingSize: { x: 4096, y: 128, z: 4096 } });
  me.teleport({ x: land.x + 0.5, y: 160, z: land.z + 0.5 });
  await withLoaded(dimension, { x0: land.x - 90, z0: land.z - 90, x1: land.x + 90, z1: land.z + 90 }, async () => {
    const at = clearing(dimension, land.x, land.z, 5, 40);
    me.teleport({ x: at.x + 0.5, y: at.y + 13, z: at.z + 0.5 });
    const town = newTown(me, dimension, at, "Ackerdorf");
    storage(town, dimension, { x: at.x, y: at.y, z: at.z + 2 }, [["bread", 64]]);
    const list = designs("field"), fields = [], id = p => dimension.getBlock(p)?.typeId.replace(/^.*:/, "");
    for (let ring = 16; ring <= 64 && fields.length < list.length; ring += 10) for (let i = 0; i < 12 && fields.length < list.length; i++) {
      const a = i / 12 * Math.PI * 2 + ring, x = Math.round(at.x + Math.cos(a) * ring), z = Math.round(at.z + Math.sin(a) * ring), here = ground(dimension, x, z);
      const b = here && { type: "field", d: list[fields.length], r: i % 4, at: [x, here.y, z] };
      if (b && check({ ...town, people: Array(40).fill({}), sites: [] }, b, dimension) === "placed") fields.push(await raise(town, b, wait));
    }
    const cells = b => {
      const box = bounds(b), found = new Map();
      for (let x = box.x0; x <= box.x1; x++) for (let z = box.z0; z <= box.z1; z++) for (let y = box.y0 - 1; y <= box.y1; y++) if (id({ x, y, z }) === "farmland") found.set(`${x},${y},${z}`, { x, y, z });
      return found;
    };
    const first = fields.map(cells);
    say(`Felder: ${fields.map((b, i) => `Entwurf ${b.d} bei ${b.at} mit ${first[i].size} Ackerboden`).join("; ")}`);
    for (let k = 0; k < fields.length - 1; k++) {                          // das letzte bleibt ohne Bauer
      const p = spawnCitizen(town, "farmer");
      if (p) p.fed = today();
    }
    for (let minute = 1; minute <= 6; minute++) {
      await wait(1200);
      const now = fields.map(cells);
      say(`nach ${minute} min: ${now.map((set, i) => `${set.size}/${first[i].size}`).join(", ")}`);
    }
    fields.forEach((b, i) => {
      const now = cells(b), lost = [...first[i].values()].filter(p => !now.has(`${p.x},${p.y},${p.z}`)), turned = {};
      for (const p of lost) {
        const wet = [];
        for (let dx = -4; dx <= 4; dx++) for (let dz = -4; dz <= 4; dz++) for (const dy of [0, 1]) if (/water/.test(id({ x: p.x + dx, y: p.y + dy, z: p.z + dz }) ?? "")) wet.push(1);
        const key = `${id(p)} unter ${id({ ...p, y: p.y + 1 })}, Wasser ${wet.length ? "nah" : "fehlt"}`;
        turned[key] = (turned[key] ?? 0) + 1;
      }
      say(`Entwurf ${b.d}: verloren ${lost.length}: ${JSON.stringify(turned)}`);
      ok(!lost.length, `Entwurf ${b.d}: ${lost.length} von ${first[i].size} Ackerboden verloren`);
    });
    say(`Bauwerke der Welt ringsum: ${placesNear(dimension, at, 160, undefined, true).map(one => `${one.kind} (${one.entry.s}) ${one.box.x0}..${one.box.x1} ${one.box.z0}..${one.box.z1}`).join("; ") || "keine"}`);
    endTown(town);
  }, "acker");
}, { seconds: 480 });
