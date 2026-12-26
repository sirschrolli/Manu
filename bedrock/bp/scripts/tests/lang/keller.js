// Manches Bauwerk reicht tief unter die Erde, und dort unten liegt oft eine andere Landschaft: Üppige Höhlen, Tropfsteinhöhlen, das Tiefe Dunkel. Der Weltgenerator setzt Haus und
// Keller getrennt und fragt für beide nach dem Biom. Steht unter dem Haus auch dann sein Keller?      TESTS=keller SAMEN=4711 … 900
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { biomeOf, eagerly, landAt } from "../../world/climate.js";
import { SITES } from "../../world/generated/sites.js";
import { seek } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces } from "../../world/places.js";
import { marksOf, missing, stands } from "../../world/torn.js";

const say = text => console.warn(`[KAW] MESS ${text}`), CAVE = /lush_caves|dripstone_caves|sulfur_caves|deep_dark/, WANTED = 3, SECONDS = 100;
const KINDS = ["deep_dungeon", "basilisk_well", "serpent_temple", "trap_temple", "robber_castle", "fallen_star", "crypt"];
probe("Keller über Höhlen", async ({ ok, wait }) => {
  const dimension = world.getDimension("overworld"), all = [];
  for (const kind of KINDS) {
    const start = Date.now(), seen = new Set(), { ground, variants } = SITES[kind], found = [];
    while (found.length < WANTED && seen.size < 40 && Date.now() - start < SECONDS * 1000) {
      const told = await eagerly(work(seek(dimension, kind, { x: 0, z: 0 }, 9000, f => !seen.has(`${f.cx},${f.cz}`)), "Suche"));
      if (!told) break;
      seen.add(`${told.cx},${told.cz}`);
      const [x, z] = told.start, box = variants[told.variant].box, low = Math.min(box[1], ...(variants[told.variant].parts ?? []).map(part => part.box[1]));
      const top = (await eagerly(work(landAt(dimension, x, z), "Höhe")))?.y ?? 64, depth = top + low - (ground === "rock" ? 30 : 0), biome = await eagerly(work(biomeOf(dimension, x, z, depth), "Biom"));
      if (!CAVE.test(biome)) continue;
      const b = told.box, find = () => [...cellPlaces("overworld", told.cx, told.cz)].find(place => place.kind === kind && place.standing);
      await withLoaded(dimension, { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 }, async () => {
        for (let i = 0; i < 60 && !(find() && !find().entry.f); i++) await wait(10);
        const place = find(), title = `${kind}/${told.variant} bei ${told.x},${told.z} über ${biome.split(":")[1]} (${depth})`;
        if (!ok(place, `${title}: eingetragen`)) return;
        const marks = await work(marksOf(place), "Spuren"), gaps = [...marks].filter(([, list]) => missing(stands(dimension, list) ?? 0, list)).map(([key]) => key);
        ok(marks.size && !gaps.length, `${title}: steht ganz (es fehlt in ${gaps.join(" ")} von ${marks.size})`);
        found.push(`${title}: ${marks.size - gaps.length} von ${marks.size}`);
      }, "probe");
    }
    all.push(...found);
    say(`${kind}: ${seen.size} angesehen, ${found.length} über Höhlen: ${found.join("; ")}`);
  }
  ok(all.length >= 3, `${all.length} Keller über Höhlen geprüft`);
}, { seconds: 860 });
