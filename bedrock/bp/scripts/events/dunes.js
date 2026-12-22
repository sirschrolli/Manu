// Wandernde Dünen (wie DuneShift in der Java-Mod): Legt sich der Sandsturm, liegt so manche zugewehte Ruine in der Wüste wieder frei (zu zwei
// Dritteln), und über so manche freie ist eine Düne gewandert (knapp zur Hälfte) – auf der Seite, aus der der Wind kam, ein langer, sanfter Hang,
// auf der anderen ein steiler. Zugewehte erkennt man am Flugsand; die freien fragen wir bei den Bauwerken nach oder merken sie uns.
import { BlockPermutation, BlockVolume } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { book } from "../core/store.js";
import { job } from "../core/time.js";
import { chance } from "../core/vec.js";
import { wind } from "./clock.js";
import { overworldPlayers } from "./frame.js";
import { biomeAt, idAt, isAir, isLoaded, isPlant, isWater, overworld, sandy, surface } from "./land.js";
import { onWeather } from "./weather.js";

const DRIFT = "kingdomsatwar:drift_sand", CHUNKS = 6, REACH = 14;
export const odds = { uncover: 0.65, cover: 0.45 };
/** Freie Ruinen, die schon einmal zugeweht waren: „x,y,z“ der Mitte */
const free = book("kaw:dunes", () => []);

const key = ({ x, y, z }) => `${x},${y},${z}`;
const place = text => {
  const [x, y, z] = text.split(",").map(Number);
  return { x, y, z };
};

/** Flugsand in den Chunks um die Spieler, zu Haufen zusammengefasst. */
function* findDunes(dimension, found) {
  const chunks = new Set();
  for (const player of overworldPlayers()) {
    const cx = Math.floor(player.location.x / 16), cz = Math.floor(player.location.z / 16);
    for (let dx = -CHUNKS; dx <= CHUNKS; dx++) for (let dz = -CHUNKS; dz <= CHUNKS; dz++) chunks.add(`${cx + dx},${cz + dz}`);
  }
  for (const chunk of chunks) {
    yield;
    const [x, z] = chunk.split(",").map(n => Number(n) * 16);
    if (!isLoaded(dimension, x, z)) continue;
    const top = surface(dimension, x + 8, z + 8)?.y;
    if (top === undefined || !sandy(biomeAt(dimension, { x: x + 8, y: top, z: z + 8 }))) continue;
    const list = dimension.getBlocks(new BlockVolume({ x, y: top - 16, z }, { x: x + 15, y: top + 14, z: z + 15 }), { includeTypes: [DRIFT] }, true);
    let n = 0;
    for (const at of list.getBlockLocationIterator()) {
      if (++n % 60 === 0) yield;
      let dune = found.find(d => Math.abs(d.x / d.n - at.x) < 20 && Math.abs(d.z / d.n - at.z) < 20);
      if (!dune) found.push((dune = { x: 0, z: 0, n: 0, y: at.y, blocks: [] }));
      dune.x += at.x;
      dune.z += at.z;
      dune.n++;
      dune.y = Math.min(dune.y, at.y);
      dune.blocks.push(at);
    }
  }
}

/** Nach dem Sturm: Die Dünen um die Spieler wandern. `done(wie viele)` am Ende. */
export function afterStorm(done = () => {}) {
  job((function* () {
    const dimension = overworld(), dunes = [], angle = wind();
    let changed = 0;
    yield* findDunes(dimension, dunes);
    const known = new Set([...free.data, ...(ask("places_near", { id: "dune_ruin", dimension, players: overworldPlayers(), radius: CHUNKS * 16 }, []).map(key))]);
    for (const dune of dunes) {
      if (dune.n < 40) continue;                       // nur ein Rest
      const centre = { x: Math.round(dune.x / dune.n), y: dune.y, z: Math.round(dune.z / dune.n) };
      for (const text of known) if (Math.hypot(place(text).x - centre.x, place(text).z - centre.z) < 24) known.delete(text);
      if (!chance(odds.uncover)) continue;
      for (let i = 0; i < dune.blocks.length; i++) {
        dimension.setBlockType(dune.blocks[i], "minecraft:air");
        if (i % 12 === 0) yield;
      }
      free.data.push(key(centre));
      free.touch();
      changed++;
    }
    for (const text of known) {
      const centre = place(text);
      if (!isLoaded(dimension, centre.x - REACH, centre.z - REACH) || !isLoaded(dimension, centre.x + REACH, centre.z + REACH) || !chance(odds.cover)) continue;
      // wo gerade jemand steht, weht keine Düne hin
      if (dimension.getPlayers({ location: centre, maxDistance: REACH + 6 }).length) continue;
      yield* cover(dimension, centre, angle);
      const index = free.data.indexOf(text);
      if (index >= 0) free.data.splice(index, 1);
      free.touch();
      changed++;
    }
    done(changed);
  })(), "Dünen");
}

/** Eine Sicheldüne: der Kamm etwas hinter der Mitte, davor ein langer Hang, dahinter ein steiler; die Hörner biegen sich mit dem Wind. */
export function* cover(dimension, centre, angle) {
  const ux = Math.cos(angle), uz = Math.sin(angle), sand = BlockPermutation.resolve(DRIFT);
  for (let x = -REACH; x <= REACH; x++) {
    for (let z = -REACH; z <= REACH; z++) {
      const wobble = Math.sin(x * 0.9 + centre.x) * 0.8 + Math.sin(z * 0.7 + centre.z) * 0.8, u = x * ux + z * uz + wobble, v = -x * uz + z * ux - wobble;
      const crest = 2 + 4 * (v / 11.5) ** 2, f = u <= crest ? 1 - ((crest - u) / 14) ** 2 : 1 - ((u - crest) / 6.5) ** 1.6, g = 1 - (v / 11.5) ** 2;
      if (f <= 0 || g <= 0) continue;
      const height = Math.round(4.6 * f * g ** 0.7 + Math.sin(x * 0.5) * 0.5 + Math.sin(z * 0.6) * 0.5);
      for (let y = centre.y; y < centre.y + height; y++) {
        const at = { x: centre.x + x, y, z: centre.z + z }, here = idAt(dimension, at), below = idAt(dimension, { ...at, y: y - 1 });
        if (!(isAir(here) || isPlant(here) || here === "minecraft:cactus") || isAir(below) || isWater(below) || !below) continue;
        dimension.setBlockPermutation(at, sand);
      }
      if (z % 3 === 0) yield;
    }
  }
}

onWeather(({ wet, was }) => {
  if (was.wet && !wet) afterStorm();
});
