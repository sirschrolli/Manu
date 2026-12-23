// Moorschlurfer: lauert halb versunken im Schlamm und steigt auf, wenn man herankommt oder ihn trifft; schleudert Schlamm, packt mit Wurzeln zu, heilt im
// Nassen. Allein sinkt er wieder ein.
import { system } from "@minecraft/server";
import { hasPose, pose } from "../../core/body.js";
import { heal } from "../../core/combat.js";
import { raining } from "../../core/sky.js";
import { chance, clamp, dist } from "../../core/vec.js";
import { onArrival } from "../arrival.js";
import { beast } from "../fight.js";
import { dust, groundDust, own } from "../fx.js";
import { pace } from "../pace.js";
import { gravity, lead, lob, shoot } from "../shots.js";
import { middle } from "../strike.js";
import { drag, due, slow } from "./lib.js";

const ID = "kingdomsatwar:mire_shambler", MUDDY = /mud|dirt|grass|peat|clay|moss|podzol|soil|sand|gravel|mycelium/;
const sink = (mob, on) => {
  pose(mob, "sunk", on);
  pace(mob, "Versunken", on ? 0 : 1);
};
const soft = mob => {
  const { x, y, z } = mob.location;
  return MUDDY.test(mob.dimension.getBlock({ x, y: y - 0.3, z })?.typeId ?? "");
};
const arts = {
  rise: {
    clip: "rise", windup: 36, cooldown: [0, 0], reach: [0, 999], ready: () => false,
    begin(f) {
      sink(f.mob, false);
      own(f.mob, "rise", 1.4);
    },
    warn: (f, t) => t % 4 === 0 && groundDust(f.dimension, f.mob.location, 12, 0.6, 1.2),
    act: () => false,
  },
  throwing: {
    clip: "throwing", windup: 14, recover: 12, cooldown: [70, 50], first: 30, reach: [5, 16], sight: true,
    begin: f => own(f.mob, "throw", 1.2),
    act(f) {
      const from = f.beside(20, 0.4, 0.85), ticks = clamp(Math.round(dist(from, middle(f.target)) / 0.75), 6, 32), to = lead(f.target, ticks, 0.5);
      shoot(f.mob, "MUD", from, lob(from, { ...to, y: middle(f.target).y }, ticks, gravity("MUD")), 5);
      return false;
    },
  },
  grasp: {
    clip: "grasp", windup: 1, recover: 6, cooldown: [160, 80], reach: [0, 4], longest: 61, ready: () => false,
    begin: f => own(f.mob, "grasp", 1.3),
    act(f, t) {
      const victim = f.target;
      if (!victim?.isValid || f.taken >= 8 || dist(f.mob.location, victim.location) > 5) return false;
      drag(victim, f.mob.location, 0.08);
      if (t % 10 === 0) slow(victim, 15, 4);
      if (t % 12 === 11) f.burn(victim, 2.5);
      if (t % 5 === 0) dust(f.dimension, victim.location, 0x5a4326, { count: 6, wide: 0.4, high: 0.5 });
      return t < 60;
    },
  },
};
beast(ID, {
  sure: true, arts,
  start: f => void (hasPose(f.mob, "sunk") && pace(f.mob, "Versunken", 0)),
  think(f, foe, near) {
    const { mob } = f;
    if (due(f, "nass", 20) && (mob.isInWater || raining(mob))) heal(mob, 1);
    if (hasPose(mob, "sunk")) {
      if (near <= 6 || (foe && f.data.hunted !== false && dist(mob.location, foe.location) <= 7)) f.start(arts.rise, foe);
      return false;
    }
    // vierhundert Ticks allein auf weichem Grund: Er versinkt wieder
    if (foe) f.data.lonely = undefined;
    else if (system.currentTick - (f.data.lonely ??= system.currentTick) > 400 && soft(mob)) sink(mob, true);
    return undefined;
  },
  hurt(f, hit) {
    if (hasPose(f.mob, "sunk") && f.phase === "idle") f.start(arts.rise, hit.attacker);
  },
  struck(f, victim) {
    if (f.phase === "idle" && system.currentTick >= (f.next.grasp ?? 0) && chance(1 / 3)) f.start(arts.grasp, victim);
  },
});
onArrival(ID, mob => {
  if (soft(mob)) sink(mob, true);
});
