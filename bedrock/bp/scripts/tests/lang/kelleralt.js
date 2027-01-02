// Eine Welt aus 1.0.4, in der zwei Tiefe Kerker nur aus ihrem Haus bestehen (tools/strecke/nachlass/kellerwelt.js): Kommt jemand vorbei, gräbt der Bauhof den Keller, und das Haus
// darüber bleibt.      VORHER=v104k AKTE=1.0.4 SAMEN=4711 TESTS=kelleralt … 420
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { awake } from "../lib/wach.js";
import { formerEditions, isFresh } from "../../world/era.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { placesNear } from "../../world/places.js";
import { isNatural, isSoft } from "../../world/ground.js";
import { belongs } from "../../world/remains.js";
import { marksOf, missing, stands } from "../../world/torn.js";
import { mendNow } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`), PLACES = [[1120, -208], [1152, -672]];
probe("Keller aus 1.0.4", async ({ ok, player, dimension, wait }) => {
  // (als Zuschauer: Sonst fiele er ins Haus und gälte als Besucher)
  const steps = [], { me } = await player({ mode: "Creative" }), go = awake(me);
  me.setGameMode("Spectator");
  watchBuilding(text => /Keller|unten war|baue nach|nachgebaut|angeschnitten/.test(text) && steps.push(text));
  ok(formerEditions().includes(1), `die Welt ist aus einer früheren Fassung (${formerEditions()})`);
  for (const [x, z] of PLACES) {
    const place = placesNear(dimension, { x, z }, 40, "deep_dungeon")[0];
    if (!ok(place, `bei ${x},${z} steht ein Tiefer Kerker im Verzeichnis`)) continue;
    const { box } = place, middle = { x: (box.x0 + box.x1) / 2, y: 200, z: (box.z0 + box.z1) / 2 }, wide = { x0: box.x0 - 16, z0: box.z0 - 16, x1: box.x1 + 16, z1: box.z1 + 16 };
    const share = async under => {
      const marks = await work(marksOf(place, under), "Spuren");
      return [[...marks.values()].filter(list => !missing(stands(dimension, list) ?? 0, list)).length, marks.size];
    };
    // (vom Haus über der Erde: so viele Blöcke stehen, wo sie hingehören)
    const house = () => {
      let right = 0, n = 0;
      for (const [i, [a, b, c]] of place.spec.tiles.entries()) {
        const tile = b >= 0 && world.structureManager.get(`kaw:${place.spec.name}_${i}`);
        if (!tile) continue;
        const { x: w, y: h, z: l } = tile.size;
        for (let k = 0, cell = 0; k < 300; k++, cell = (cell + 7919) % (w * h * l)) {
          const ty = cell % h, tx = Math.floor(cell / h) % w, tz = Math.floor(cell / h / w), id = tile.getBlockPermutation({ x: tx, y: ty, z: tz })?.type.id;
          if (!id || id === "minecraft:air") continue;
          n++;
          if (dimension.getBlock(place.at([a + tx, b + ty, c + tz]))?.typeId === id) right++;
        }
      }
      return Math.round((right / Math.max(1, n)) * 100);
    };
    await go(middle);
    await wait(40);
    const [before, all] = await share(-1), stood = house();
    ok(!before && all > 0, `unten fehlt alles (${before} von ${all})`);
    // (was steckt dort unten sonst, das nicht gewachsen ist?)
    const strange = await work((function* () {
      const out = new Map(), own = belongs(place);
      let n = 0;
      for (let bx = box.x0; bx <= box.x1; bx++) for (let bz = box.z0; bz <= box.z1; bz++) for (let y = box.y0; y < place.y; y++) {
        if (++n % 400 === 0) yield;
        const id = dimension.getBlock({ x: bx, y, z: bz })?.typeId;
        if (!id || id === "minecraft:air" || isNatural(id) || isSoft(id)) continue;
        const key = `${id.split(":")[1]}${own(bx, y, bz, id) ? " (eigen)" : ""}`, sum = out.get(key) ?? [0, y, y, `${bx},${y},${bz}`];
        out.set(key, [sum[0] + 1, Math.min(sum[1], y), Math.max(sum[2], y), sum[3]]);
      }
      return out;
    })(), "Nachsehen");
    say(`${x},${z}: Haus auf ${place.y}, unten ${[...strange].sort((a, b) => b[1][0] - a[1][0]).slice(0, 14).map(([id, [n, low, high, at]]) => `${id} ${n} (${low}…${high}, ${at})`).join("; ") || "nichts Fremdes"}`);
    ok(!isFresh(dimension, x >> 4, z >> 4), "sein Land ist alt");
    for (let i = 0; i < 40 && !place.entry.u; i++) await wait(10);
    ok(place.entry.u === 1, `es fällt auf (${JSON.stringify([place.entry.t, place.entry.u, place.entry.c])})`);
    await go({ x: box.x1 + 110, y: 200, z: middle.z });
    for (let i = 0; i < 60 && place.entry.u; i++) await wait(20);
    // (ist der Server beschäftigt, wartet der Bauhof bis zu drei Minuten auf einen ruhigen Augenblick)
    if (place.entry.u) say(`der Bauhof wartet noch: ${await mendNow(place) ? "jetzt gleich" : "nein"}`);
    await go(middle);
    for (let i = 0; i < 40 && place.entry.f; i++) await wait(10);
    await withLoaded(dimension, wide, async () => {
      const [right, whole] = await share(-1), now = house();
      ok(right === whole, `der Keller ist da (${right} von ${whole})`);
      ok(now >= stood - 3, `und das Haus steht noch (${stood} -> ${now} %)`);
    }, "probe");
    say(`${x},${z}: ${steps.splice(0).join(" | ")}`);
  }
  go.end();
  watchBuilding(undefined);
}, { seconds: 400 });
