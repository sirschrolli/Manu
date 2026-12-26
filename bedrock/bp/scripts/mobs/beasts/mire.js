// Moorschlurfer: lauert halb versunken im Schlamm und steigt auf, wenn man herankommt oder ihn trifft; schleudert Schlamm, packt mit Wurzeln zu, heilt im
// Nassen. Allein sinkt er wieder ein.
import { system } from "@minecraft/server";
import { hasPose, pose } from "../../core/body.js";
import { heal } from "../../core/combat.js";
import { raining } from "../../core/sky.js";
import { soon } from "../../core/time.js";
import { chance, dist, flat, rand } from "../../core/vec.js";
import { onArrival } from "../arrival.js";
import { beast } from "../fight.js";
import { dust, groundDust, own } from "../fx.js";
import { pace } from "../pace.js";
import { gravity, lead, lob, shoot } from "../shots.js";
import { drag, due, intruder, slow } from "./lib.js";

const ID = "kingdomsatwar:mire_shambler", MUDDY = /mud|dirt|grass|peat|clay|moss|podzol|soil|sand|gravel|mycelium/;
const sink = (mob, on) => {
  pose(mob, "sunk", on);
  pace(mob, "Versunken", on ? 0 : 1);
  mob.triggerEvent(on ? "kaw:sink" : "kaw:rise");                 // (versunken lässt er sich nicht schieben)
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
      own(f.mob, "rise", 2, 1);
    },
    warn: (f, t) => t % 4 === 0 && groundDust(f.dimension, f.mob.location, 12, 0.6, 1.2),
    act: () => false,
  },
  throwing: {
    clip: "throwing", windup: 14, recover: 12, cooldown: [44, 50], first: 30, reach: [5, 16], sight: true,
    warn: (f, t) => void (t === 2 && own(f.mob, "ambient", 1.2, 0.8)),
    act(f) {
      const from = f.beside(90, 0.1, 0.85), to = lead(f.target, 8), ticks = 10 + Math.floor(dist(from, to) * 0.9);
      own(f.mob, "throw", 1.4, rand(0.9, 1.1));
      shoot(f.mob, "MUD", from, lob(from, to, ticks, gravity("MUD")), 5);
      return false;
    },
  },
  grasp: {
    clip: "grasp", windup: 1, recover: 1, cooldown: [100, 80], first: 60, reach: [0, 4], longest: 61, ready: () => false,
    begin: f => own(f.mob, "grasp", 1.6, 0.9),
    act(f, t) {
      const victim = f.target;
      if (!victim?.isValid || dist(f.mob.location, victim.location) > 5) return false;
      if (f.taken >= 8) return own(f.mob, "hurt", 1.2, 1.2), false;                 // wer kräftig zuschlägt, reißt sich los
      if (flat(victim.location, f.mob.location) > 1.8) drag(victim, f.mob.location, 0.08);
      if (t % 10 === 0) slow(victim, 15, 4);
      if (t % 12 === 11) f.burn(victim, 2.5);
      if (t % 5 === 0) dust(f.dimension, victim.location, 0x5a4326, { count: 6, wide: 0.4, high: 0.5 });
      return t < 60;
    },
  },
};
beast(ID, {
  sure: true, arts,
  start: f => sink(f.mob, hasPose(f.mob, "sunk")),
  think(f, foe) {
    const { mob } = f;
    if (due(f, "nass", 20) && (mob.isInWater || raining(mob))) heal(mob, 1);
    if (hasPose(mob, "sunk")) {
      const close = foe && dist(mob.location, foe.location) <= 7 ? foe : intruder(mob, 6);
      if (close) f.start(arts.rise, close);
      else if (due(f, "blasen", 30)) dust(f.dimension, { ...mob.location, y: mob.location.y + 0.7 }, 0x6a5a3a, { count: 3, wide: 0.5, high: 0.1, rise: 0.6, size: 0.8 });
      return false;
    }
    // vierhundert Ticks allein auf weichem Grund: Er versinkt wieder
    if (foe) f.data.lonely = undefined;
    else if (system.currentTick - (f.data.lonely ??= system.currentTick) > 400 && soft(mob)) sink(mob, true), own(mob, "rise", 1, 0.7);
    return undefined;
  },
  hurt(f, hit) {
    if (hasPose(f.mob, "sunk") && f.phase === "idle") f.start(arts.rise, hit.attacker);
  },
  // Jeder dritte Hieb ist keiner: Er greift stattdessen zu
  instead(f, victim) {
    if (f.phase !== "idle" || system.currentTick < f.next.grasp || !chance(1 / 3)) return false;
    soon(() => f.mob.isValid && victim.isValid && f.phase === "idle" && f.start(arts.grasp, victim), "Moorschlurfer");
    return true;
  },
});
onArrival(ID, mob => {
  if (soft(mob)) sink(mob, true);
});
