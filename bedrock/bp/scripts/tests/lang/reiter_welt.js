// Wer im Sattel sitzt und mit seinem Ross in eine andere Welt versetzt wird: Kommt er mit, und an der richtigen Stelle? (Bei Spielern nicht: Sie landeten an ihren alten Koordinaten.)
// Ein Lanzenreiter wird so in die Garnison geholt (war/army/garrison.js -> men.js: fetch).
import { system, world } from "@minecraft/server";
import { bodyOfMan, dismiss, fetch, raise } from "../../war/army/men.js";
import { HORSE } from "../../war/army/steed.js";
import { withLoaded } from "../../world/load.js";
import { stage } from "../lib/boss.js";
import { probe } from "../lib/probe.js";

const say = text => console.warn(`[KAW] RITT ${text}`), where = e => (e?.isValid ? `${e.dimension.id.split(":")[1]} ${Object.values(e.location).map(v => v.toFixed(1)).join(" ")}` : "nirgends");
probe("Reiter in eine andere Welt", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), nether = world.getDimension("minecraft:nether"), spot = { x: 400.5, y: 60, z: 400.5 };
  await withLoaded(nether, { x0: 384, z0: 384, x1: 416, z1: 416 }, async () => {
    const there = await stage(nether, { x: 400, y: 60, z: 400, size: 12 });
    const { me: man } = raise(me, "lancer", dimension, { x: at.x + 4, y: at.y, z: at.z + 4 });
    for (let i = 0; i < 40 && !bodyOfMan(man)?.mount?.isValid; i++) await wait(10);
    const f = bodyOfMan(man);
    if (!ok(f?.mount?.isValid, "er sitzt im Sattel")) return;
    say(`vorher: Reiter ${where(f.entity)}, Ross ${where(f.mount)}`);
    fetch(man, nether, there.at ?? spot);
    for (const t of [2, 20, 60, 100]) {
      await system.waitTicks(t);
      const now = bodyOfMan(man);
      say(`nach ${t}: Reiter ${where(now?.entity)}, Ross ${where(now?.mount)}, in der Unterwelt ${nether.getEntities({ type: HORSE }).length} Rösser, daheim ${dimension.getEntities({ type: HORSE }).length}`);
    }
    const now = bodyOfMan(man);
    ok(now?.entity.isValid && now.entity.dimension.id === nether.id && Math.hypot(now.entity.location.x - spot.x, now.entity.location.z - spot.z) < 8, `Der Reiter ist drüben (${where(now?.entity)})`);
    ok(now?.mount?.isValid && now.mount.dimension.id === nether.id, `und sitzt auf seinem Ross (${where(now?.mount)})`);
    dismiss(man);
    for (const d of [nether, dimension]) for (const horse of d.getEntities({ type: HORSE })) horse.remove();
  }, "probe");
}, { seconds: 120 });
