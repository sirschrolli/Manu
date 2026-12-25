// Setzt Bauwerke auf dem Server und vergleicht sie mit ihren Kacheln: Steht Block für Block da, was darin steht, und fällt nichts ab?
// Jedes kommt an dieselbe Stelle über einer Wiese und wird danach ganz abgeräumt.
import { world } from "@minecraft/server";
import { empty, raise } from "../../world/build.js";
import { SITES } from "../../world/generated/sites.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const X = 2400, Y = 130, Z = 2400;
/** Was sich von selbst ändert: Gras wird unter Steinen zu Erde, Wasser fließt. */
const SAME = [/grass_block|dirt|podzol|mycelium/, /water|kelp/, /lava/, /cauldron/, /(sand|gravel|andesite|sandstone)$/];
const short = id => String(id).replace(/^\w+:/, "");

function* compare(spec, dimension, lost) {
  let n = 0;
  for (const [i, [a, b, c]] of spec.tiles.entries()) {
    const tile = world.structureManager.get(`kaw:${spec.name}_${i}`), { x: sx, y: sy, z: sz } = tile.size;
    for (let x = 0; x < sx; x++) {
      for (let y = 0; y < sy; y++) {
        for (let z = 0; z < sz; z++) {
          const want = tile.getBlockPermutation({ x, y, z })?.type.id;
          if (!want || want === "minecraft:air") continue;
          const now = dimension.getBlock({ x: X + a + x, y: Y + b + y, z: Z + c + z })?.typeId;
          if (now !== want && !SAME.some(kind => kind.test(want) && (kind.test(now) || short(want).includes("kelp")))) {
            const key = `${short(want)}→${short(now)}`;
            if (!lost.has(key)) lost.set(key, [0, [a + x, b + y, c + z]]);
            lost.get(key)[0]++;
          }
          if (++n % 200 === 0) yield;
        }
      }
    }
  }
  return n;
}

/** Setzt die Bauwerke [Art, Spielart] nacheinander, vergleicht sie mit ihren Kacheln und räumt sie ganz ab. */
export async function verify(list, { ok, dimension, wait }) {
  let built = 0;
  await withLoaded(dimension, { x0: X - 50, z0: Z - 50, x1: X + 50, z1: Z + 50 }, async () => {
    for (const [kind, variant] of list) {
      const spec = SITES[kind].variants[variant], [x0, y0, z0, x1, y1, z1] = spec.box, high = Math.min(300, Y + y1 + 2);
      await empty(dimension, { x: X + x0 - 3, y: Math.max(Y + y0, 60), z: Z + z0 - 3 }, { x: X + x1 + 3, y: high, z: Z + z1 + 3 });
      dimension.runCommand(`fill ${X - 45} ${Y - 1} ${Z - 45} ${X + 45} ${Y - 1} ${Z + 45} grass_block`);
      await raise(kind, { dimension, x: X, y: Y, z: Z, variant, level: false });
      await wait(15);
      const lost = new Map(), area = { location: { x: X + x0, y: Y + y0 - 3, z: Z + z0 }, volume: { x: x1 - x0 + 1, y: y1 - y0 + 6, z: z1 - z0 + 1 } };
      await work(compare(spec, dimension, lost), "Vergleich");
      // (Tang wächst nur im Wasser: Auf der Wiese fällt er ab)
      const items = dimension.getEntities({ ...area, type: "minecraft:item" }).filter(e => !/kelp|seagrass/.test(e.getComponent("minecraft:item")?.itemStack.typeId ?? ""));
      built++;
      const sum = [...lost.values()].reduce((s, [n]) => s + n, 0);
      if (sum || items.length) {
        const what = [...lost].sort((p, q) => q[1][0] - p[1][0]).slice(0, 6).map(([k, [n, at]]) => `${n}× ${k} (${at})`).join(", ");
        const fell = [...new Set(items.map(e => short(e.getComponent("minecraft:item")?.itemStack.typeId)))].slice(0, 8).join(" ");
        console.warn(`[KAW] MESS ${kind}/${variant} ${spec.name}: ${sum} anders – ${what}; ${items.length} Gegenstände: ${fell}`);
      }
      ok(sum <= 12 && items.length <= 6, `${kind}/${variant} (${spec.name}): ${sum} Blöcke anders, ${items.length} Gegenstände am Boden`);
      // ganz abräumen: Der Nächste ist vielleicht kleiner, und was hier noch abfällt, zählt nicht für ihn
      await empty(dimension, { x: X + x0 - 1, y: Y + y0, z: Z + z0 - 1 }, { x: X + x1 + 1, y: high, z: Z + z1 + 1 });
      await wait(10);
      for (const e of dimension.getEntities({ location: { x: X, y: Y, z: Z }, maxDistance: 120 })) if (e.typeId !== "minecraft:player") e.remove();
    }
  }, "pflege");
  console.warn(`[KAW] MESS ${built} Bauwerke verglichen`);
  return built;
}

/** Alle Spielarten der Arten, die aus Kacheln bestehen (Dörfer stehen aus einzelnen Häusern zusammen) */
export const everything = (kinds = Object.keys(SITES)) => kinds.filter(k => SITES[k]).flatMap(k => SITES[k].variants.map((spec, i) => [spec.tiles ? k : null, i])).filter(([k]) => k);
