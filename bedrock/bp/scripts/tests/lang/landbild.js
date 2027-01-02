// Nimmt Landschaften Block für Block auf, wie sie vor einem Spieler liegen; tools/landbild.py zeichnet daraus, was er sieht. Zum Ansehen, keine Prüfung.
// Je Gegend der eigenen Welten eine Aufnahme (Probe „Landbild <Welt>“), dazu die eigenen Landschaften der Oberwelt und einige von Minecraft („Landbild Oberwelt“ …).
import { world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { closest, deeper } from "../../world/climate.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { N, SIDE } from "../../worlds/piece.js";
import { realmOf } from "../../worlds/realms.js";
import { ensure, pieceOf } from "../../worlds/settle.js";
import { probe } from "../lib/probe.js";

/** So breit und so tief ist die Aufnahme; der Spieler steht in der Mitte des nahen Randes (Süden) und blickt nach Norden */
const WIDE = 120, LONG = 120, UNDER = 34, OVER = 72;
const SIGNS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789!#$%&()*+,./:;<=>?@^_`{|}~";
const word = n => SIGNS[Math.floor(n / SIGNS.length)] + SIGNS[n % SIGNS.length];

/** Eine Säule von oben nach unten: Paare aus Block (zwei Zeichen) und Anzahl (eines). */
function* shot(dimension, title, { x, y, z }, more) {
  const { min, max } = dimension.heightRange, low = Math.max(min, y - UNDER), high = Math.min(max - 1, y + OVER), x0 = x - WIDE / 2, z0 = z - LONG;
  const words = new Map([["-", 0]]), rows = [];
  for (let k = 0; k < LONG; k++) {
    let row = "";
    for (let i = 0; i < WIDE; i++) {
      let run = 0, last = 0, lastId = "", solid = 0;
      const put = () => {
        for (let left = run; left > 0; left -= SIGNS.length) row += word(last) + SIGNS[Math.min(left, SIGNS.length) - 1];
      };
      for (let h = high; h >= low; h--) {
        const block = dimension.getBlock({ x: x0 + i, y: h, z: z0 + k }), id = block?.typeId ?? "-";
        let now = 0;
        if (id === lastId && solid > 2) now = last;                       // (tief im Boden genügt die Art)
        else if (id !== "minecraft:air" && id !== "-") {
          const states = JSON.stringify(block.permutation.getAllStates()), key = `${id}${states === "{}" ? "" : states}${block.isWaterlogged ? "~" : ""}`;
          now = words.get(key) ?? (words.set(key, words.size), words.size - 1);
        }
        solid = now ? solid + 1 : 0;
        lastId = id;
        if (now === last) run++;
        else {
          put();
          last = now;
          run = 1;
        }
      }
      put();
      row += " ";
      if (i % 6 === 5) yield;
    }
    rows.push(row);
  }
  console.warn(`[KAW] LAND AN ${JSON.stringify({ title, x: x0, y: low, z: z0, wide: WIDE, high: high - low + 1, long: LONG, eye: [WIDE / 2, y - low, LONG - 1], ...more })}`);
  for (const [key, n] of words) if (n) console.warn(`[KAW] LAND W ${word(n)} ${key}`);
  for (const [i, row] of rows.entries()) {
    // (eine Zeile des Protokolls darf nicht zu lang werden)
    for (let at = 0; at < row.length; at += 1800) console.warn(`[KAW] LAND ${at ? "+" : "="}${row.slice(at, at + 1800)}`);
    if (i % 6 === 5) yield;
  }
  console.warn("[KAW] LAND AUS");
}

/** Die nächste Scholle, in der fast nur diese Gegend liegt: ihre Mitte */
async function find(realm, land) {
  const wanted = realm.lands.indexOf(land);
  let best;
  for (let r = 0; r < 26; r++) {
    for (let i = -r; i <= r; i++) {
      for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
        const piece = await pieceOf(realm, i + 9, j + 9), share = piece.land.reduce((n, l) => n + (l === wanted ? 1 : 0), 0) / (N * N), there = !piece.floating || piece.layers.length;
        if (there && share > (best?.share ?? 0.3)) best = { share, x: (i + 9) * SIDE + 32, z: (j + 9) * SIDE + 32 };
        if (best?.share > 0.9) return best;
      }
    }
    if (best && r > 10) return best;
  }
  return best;
}
const ground = (dimension, x, z) => {
  let sum = 0, n = 0, top = -999;
  for (const [a, b] of [[0, 0], [0, -12], [-8, -8], [8, -8], [0, -24]]) {
    const found = dimension.getTopmostBlock({ x: x + a, z: z + b });
    if (!found) continue;
    sum += found.y, n++;
    if (b === 0) top = found.y;
  }
  return n ? Math.max(Math.round(sum / n), top) : undefined;
};

/** Die Gegenden eigener Welten */
function own(...names) {
  for (const realm of names.map(realmOf)) {
    const half = Math.ceil(realm.lands.length / 2);
    for (const [part, lands] of [realm.lands.slice(0, half), realm.lands.slice(half)].entries()) {
      probe(`Landbild ${realm.name} ${part}`, async ({ ok, player }) => {
        const { me } = await player({ mode: "Creative" });
        for (const land of lands) {
          if (land === realm.lands[realm.depths] || (land === realm.lands[8] && realm.name === "shadow")) continue;
          const at = await find(realm, land);
          if (!at) {
            console.warn(`[KAW] LAND FEHLT ${land}`);
            continue;
          }
          const z = at.z + LONG / 2;                                          // (die Gegend liegt in der Mitte des Bildes)
          await ask("travel", { player: me, to: realm.id, at: { x: at.x, y: 90, z } });
          const dimension = world.getDimension(realm.id);
          await ensure(realm, at.x, at.z, 84);
          await withLoaded(dimension, { x0: at.x - WIDE / 2, z0: z - LONG, x1: at.x + WIDE / 2, z1: z }, async () => {
            const y = realm.sea !== undefined ? Math.max(realm.sea + 1, ground(dimension, at.x, z) ?? 0) : ground(dimension, at.x, z) ?? realm.home;
            await work(shot(dimension, land, { x: at.x, y: y + (realm.name === "urmeer" ? 1 : 9), z }, { fog: `land_${land}`, share: Number(at.share.toFixed(2)), world: realm.name }), "Landbild");
          }, "probe");
        }
        ok(true, "");
      }, { seconds: 900 });
    }
  }
}

const WILD = {
  Oberwelt: ["minecraft:overworld", ["ash_fields", "coral_coast", "frost_peaks", "mist_moor", "primeval_forest", "rock_gorges", "royal_meadows", "storm_coast", "dragon_graveyard", "wisteria_vale"].map(n => `kingdomsatwar:${n}`)],
  Heimat: ["minecraft:overworld", ["plains", "forest", "birch_forest", "roofed_forest", "taiga", "savanna", "desert", "swampland", "mushroom_island", "mesa", "jungle", "cherry_grove"].map(n => `minecraft:${n}`)],
};
/** Landschaften, die der Erzeuger des Spiels setzt */
function wild(...names) {
  for (const [name, [home, biomes]] of names.map(name => [name, WILD[name]])) {
    const half = Math.ceil(biomes.length / 2);
    for (const [part, some] of [biomes.slice(0, half), biomes.slice(half)].entries()) {
      probe(`Landbild ${name} ${part}`, async ({ ok, player, wait }) => {
        const { me } = await player({ mode: "Creative" }), dimension = world.getDimension(home);
        for (const biome of some) {
          const near = await work(closest(dimension, [biome], 600, 600, 5000), "Suche");
          let at = near && (await work(deeper(dimension, [biome], near), "Suche"));
          if (!at) {
            console.warn(`[KAW] LAND FEHLT ${biome}`);
            continue;
          }
          at = { x: Math.floor(at.x), z: Math.floor(at.z) };
          me.teleport({ x: at.x, y: 200, z: at.z });
          await withLoaded(dimension, { x0: at.x - WIDE / 2, z0: at.z - LONG / 2, x1: at.x + WIDE / 2, z1: at.z + LONG / 2 }, async () => {
            await wait(60);
            const z = at.z + LONG / 2, y = Math.max(63, ground(dimension, at.x, z) ?? 63);
            await work(shot(dimension, biome.split(":")[1], { x: at.x, y: y + 6, z }, { fog: "", biome, world: "overworld" }), "Landbild");
          }, "probe");
        }
        ok(true, "");
      }, { seconds: 900 });
    }
  }
}

// (in 25 Minuten kommt ein Lauf nicht durch alles: Was gerade ansteht, steht vorn)
wild("Oberwelt", "Heimat");
own("urmeer", "fae", "shadow", "void", "abyss");
