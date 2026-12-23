// Bauwerke der eigenen Welten: Das Einmalige ist vorgemerkt, sein Land formt sich danach, es entsteht, wenn jemand kommt, und seine Blöcke sitzen.
import { probe } from "./lib/probe.js";
import { ask } from "../core/bus.js";
import { withLoaded } from "../world/load.js";
import { placesNear, WORLDS } from "../world/places.js";
import { nearest } from "../world/plan.js";

probe("Orte der eigenen Welten", async ({ ok, equal, player, wait }) => {
  const { me } = await player({ mode: "Creative" });
  await wait(100);
  for (const [realm, kind] of [["shadow", "shadow_citadel"], ["void", "void_throne"], ["abyss", "world_eater_hoard"], ["fae", "mondhain"], ["shadow", "soul_pen"], ["void", "world_archive"], ["urmeer", "kraken_maw"], ["urmeer", "sea_village"]]) {
    const id = WORLDS[realm], from = Date.now();
    const place = await nearest(kind, id, me.dimension.id === id ? me.location : { x: 0, y: 80, z: 0 });
    if (!ok(place, `${kind}: nicht vorgemerkt`)) continue;
    await ask("travel", { player: me, to: id, at: { x: place.x + 30, y: 90, z: place.z + 30 } });
    const here = () => placesNear(id, { x: place.x, z: place.z }, 300, kind)[0];
    for (let i = 0; i < 90 && !here(); i++) await wait(20);
    const built = here();
    if (!ok(built, `${kind}: steht nach anderthalb Minuten nicht (${JSON.stringify(place.entry)})`)) continue;
    console.warn(`[KAW] ${kind}: steht nach ${Date.now() - from} ms bei ${built.x} ${built.y} ${built.z}, Spieler bei ${me.location.x.toFixed(0)} ${me.location.y.toFixed(0)} ${me.location.z.toFixed(0)}`);
    // nachsehen, ob seine besonderen Blöcke sitzen (ein simulierter Spieler lädt nichts von selbst)
    const marks = built.marks(), b = built.box;
    let good = 0, bad = 0;
    await withLoaded(me.dimension, { x0: b.x0, z0: b.z0, x1: b.x1, z1: b.z1 }, () => {
      for (const mark of marks.slice(0, 80)) {
        const found = me.dimension.getBlock(mark)?.typeId;
        if (found === `kingdomsatwar:${mark.block}`) good++;
        else if (bad++ < 3) console.warn(`[KAW] ${kind}: ${mark.block} fehlt bei ${mark.x} ${mark.y} ${mark.z}, dort ${found}`);
      }
    }, "probe");
    ok(bad <= good * 0.05 && (good || !marks.length), `${kind}: ${bad} von ${good + bad} Blöcken sitzen falsch`);
    equal(built.entry.s >= 2, true, `${kind}: Zustand`);
  }
}, { seconds: 900 });
