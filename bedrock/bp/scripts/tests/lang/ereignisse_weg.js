// Die ganze Spur der Expedition, wie ein Spieler ihr folgt: Die Welt lädt weit weg, sucht freie Plätze und baut die drei Lager (etwa eine halbe Minute).
// Läuft nur, wenn man sie nennt: --proben ereignisse_weg
import { advance, forgetTrail, trail, trailOf } from "../../events/expedition/index.js";
import { withLoaded } from "../../world/load.js";
import { chestOf, chestWanted } from "../lib/ereignisse.js";
import { probe } from "../lib/probe.js";

probe("Expedition: der ganze Weg", async ({ ok, equal, player, dimension }) => {
  const { me } = await player(), key = trailOf({ x: 420, y: 70, z: -380 });
  let from = { x: 420, y: 70, z: -380 };
  for (let leg = 1; leg <= 3; leg++) {
    const start = Date.now(), camp = await advance(key, leg);
    if (!ok(camp, `kein Platz für Lager ${leg + 1}`)) return;
    const far = Math.hypot(camp.x - from.x, camp.z - from.z);
    ok(far >= 150 && far <= 240, `Lager ${leg + 1} liegt ${far.toFixed(0)} Blöcke weiter`);
    const found = await withLoaded(dimension, { x0: camp.x - 12, z0: camp.z - 12, x1: camp.x + 12, z1: camp.z + 12 },
      () => [chestOf(dimension, camp), dimension.getBlock({ ...camp, y: camp.y - 1 })?.isAir], "expedition_probe");
    equal(found, [chestWanted(leg + 1, me), false], `Truhe in Lager ${leg + 1}`);
    console.warn(`[KAW] Lager ${leg + 1} nach ${((Date.now() - start) / 1000).toFixed(1)} s bei ${camp.x} ${camp.y} ${camp.z}`);
    from = camp;
  }
  equal(trail(key).camps.length, 4, "die Spur kennt alle Lager");
  forgetTrail(key);
}, { seconds: 120 });
