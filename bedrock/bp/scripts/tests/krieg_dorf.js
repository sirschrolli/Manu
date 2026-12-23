// Was ein neuer Spieler zuerst sieht: ein Dorf mit seinen Wachen, dem Söldnerhaus, der Steckbrieftafel und der Fahne seines Reichs – so, wie es in der Welt entsteht.
import { BlockVolume } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { everyFighter } from "../war/fighter.js";
import { mercenariesAt } from "../war/army/mercenaries.js";
import { PATROL } from "../war/army/types.js";
import { offers } from "../war/bounty/gangs.js";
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
  await withLoaded(dimension, { x0: place.x - WIDE, z0: place.z - WIDE, x1: place.x + WIDE, z1: place.z + WIDE }, async () => {
    me.teleport({ x: place.x + 0.5, y: place.y + 2, z: place.z + 0.5 });
    for (let i = 0; i < 60 && place.entry.s < PEOPLED; i++) await wait(10);
    await wait(260);
    const near = f => f.entity.isValid && Math.hypot(f.entity.location.x - place.x, f.entity.location.z - place.z) < WIDE + 12, all = [...everyFighter()].filter(near);
    const boards = id => [[-WIDE, -WIDE], [0, -WIDE], [-WIDE, 0], [0, 0]].flatMap(([dx, dz]) => [...dimension.getBlocks(new BlockVolume({ x: place.x + dx, y: place.y - 16, z: place.z + dz }, { x: place.x + dx + WIDE - 1, y: place.y + 24, z: place.z + dz + WIDE - 1 }), { includeTypes: [`kingdomsatwar:${id}`] }, true).getBlockLocationIterator()]);
    const guards = all.filter(f => f.side.guard && !f.me.hall), halls = boards("mercenary_board"), posters = boards("wanted_board"), men = halls.flatMap(at => mercenariesAt(dimension, at));
    say(place.id, { Zustand: place.entry.s, Wachen: guards.map(f => [f.me.t, f.me.name, f.me.guard, f.me.m]), Söldnertafeln: halls.length, Söldner: men.map(f => [f.me.t, f.me.r, f.me.guardName]), Steckbrieftafeln: posters.length });
    ok(guards.length >= 1 && guards.every(f => f.me.m === PATROL && f.me.guard.length > 1), "keine Wache auf Streife");
    ok(halls.length >= 1 && men.length >= 1 && men.length <= 3 * halls.length, `${halls.length} Söldnertafeln, ${men.length} Söldner`);
    ok(posters.length >= 1 && offers(dimension, posters[0]).length >= 1, "keine Steckbriefe");
    hoist(me, place);
    ok(Array.isArray(place.data.mast) && dimension.getBlock({ x: place.data.mast[0], y: place.data.mast[1] + 3, z: place.data.mast[2] })?.typeId === "minecraft:standing_banner", `keine Fahne: ${JSON.stringify(place.data.mast)}`);
  }, "probe");
}, { seconds: 240 });
