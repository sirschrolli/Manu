// Was ein neuer Spieler zuerst sieht: ein Dorf mit seinen Wachen, dem Söldnerhaus, der Steckbrieftafel und der Fahne seines Reichs – so, wie es in der Welt entsteht.
import { BlockVolume } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { everyFighter } from "../war/fighter.js";
import { mercenariesAt } from "../war/army/mercenaries.js";
import { HOLD, PATROL } from "../war/army/types.js";
import { offers } from "../war/bounty/gangs.js";
import { isBanner } from "../war/realm/banners.js";
import { hoist } from "../war/realm/villages.js";
import { withLoaded } from "../world/load.js";
import { PEOPLED } from "../world/places.js";
import { nearest, realize } from "../world/plan.js";

const say = (...x) => console.warn(`[KAW] Dorf: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const WIDE = 56;

probe("Dorf: Wachen, Söldner, Tafel, Fahne", async ({ ok, player, dimension, wait }) => {
  const { me } = await player(), planned = await nearest("village_timber", dimension, { x: 0, y: 64, z: 0 }), place = planned && await realize(planned);
  if (!ok(!!place?.standing, `kein Dorf: ${JSON.stringify(planned?.id ?? null)}`)) return;
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const box = place.box;                                                  // (ein Marktflecken ist viel größer als ein Weiler)
  await withLoaded(dimension, box, async () => {
    me.teleport({ x: place.x + 0.5, y: place.y + 2, z: place.z + 0.5 });
    for (let i = 0; i < 60 && place.entry.s < PEOPLED; i++) await wait(10);
    await wait(260);
    const near = ({ entity: e }) => e.isValid && e.location.x > box.x0 - 12 && e.location.x < box.x1 + 12 && e.location.z > box.z0 - 12 && e.location.z < box.z1 + 12, all = [...everyFighter()].filter(near);
    const boards = id => {
      const found = [];
      for (let x = box.x0; x <= box.x1; x += WIDE) for (let z = box.z0; z <= box.z1; z += WIDE) {
        const part = new BlockVolume({ x, y: box.y0, z }, { x: Math.min(box.x1, x + WIDE - 1), y: box.y1, z: Math.min(box.z1, z + WIDE - 1) });
        found.push(...dimension.getBlocks(part, { includeTypes: [`kingdomsatwar:${id}`] }, true).getBlockLocationIterator());
      }
      return found;
    };
    const guards = all.filter(f => f.side.guard && !f.me.hall), halls = boards("mercenary_board"), posters = boards("wanted_board"), men = halls.flatMap(at => mercenariesAt(dimension, at));
    say(place.id, place.spec.name, { Zustand: place.entry.s, Wachen: guards.map(f => [f.me.t, f.me.name, f.me.guard, f.me.m]), Söldnertafeln: halls.length, Söldner: men.map(f => [f.me.t, f.me.r, f.me.guardName]), Steckbrieftafeln: posters.length });
    // (ein Weiler hat vielleicht nur einen, und der steht auf seinem Turm)
    ok(guards.length >= 1 && (guards.length < 2 || guards.some(f => f.me.m === PATROL)) && guards.every(f => (f.me.m === PATROL || f.me.m === HOLD) && f.me.guard.length > 1), "keine Wache auf Streife oder auf ihrem Turm");
    // (nicht jeder Weiler ist groß genug für ein Söldnerhaus)
    ok(halls.length ? men.length >= 1 && men.length <= 3 * halls.length : /weiler/.test(place.spec.name), `${halls.length} Söldnertafeln, ${men.length} Söldner in ${place.spec.name}`);
    ok(posters.length >= 1 && offers(dimension, posters[0]).length >= 1, "keine Steckbriefe");
    hoist(me, place);
    ok(Array.isArray(place.data.mast) && isBanner(dimension.getBlock({ x: place.data.mast[0], y: place.data.mast[1] + 3, z: place.data.mast[2] })), `keine Fahne: ${JSON.stringify(place.data.mast)}`);
  }, "probe");
}, { seconds: 240 });
