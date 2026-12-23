// Werwolf: heult, wenn er nachts ein Opfer erblickt, und ist danach schneller und stärker; jagt auf allen vieren und springt an. Bei Tag wird er matt.
import { play, pose } from "../../core/body.js";
import { isNight } from "../../core/sky.js";
import { chance, flat } from "../../core/vec.js";
import { beast } from "../fight.js";
import { groundDust, own } from "../fx.js";
import { pace } from "../pace.js";
import { due, effect, slow, sunlit } from "./lib.js";

beast("kingdomsatwar:werewolf", {
  arts: {
    howl: {
      clip: "howl", windup: 34, recover: 3, cooldown: [600, 400], first: 100, reach: [6, 24], sight: true,
      ready: f => isNight(f.mob),
      begin: f => own(f.mob, "howl", 2),
      act(f) {
        effect(f.mob, "speed", 240);
        effect(f.mob, "strength", 240);
        return false;
      },
    },
    pounce: {
      clip: "pounce", windup: 6, recover: 8, cooldown: [70, 40], first: 40, reach: [4, 9], level: 3, ground: true, sight: true,
      ready: () => chance(0.25),
      begin: f => own(f.mob, "snarl", 1.2),
      act(f, t) {
        if (t === 0) {
          f.leapTo(Math.min(1.25, 0.35 + 0.13 * flat(f.mob.location, f.target.location)), 0.48);
          groundDust(f.dimension, f.mob.location, 10, 0.3, 1);
          return true;
        }
        for (const victim of f.within(f.mob.location, 1.5)) {
          if (f.hit.has(victim.id)) continue;
          f.hit.add(victim.id);
          if (f.strike(victim, [9 / 7])) f.knock(victim, 0.9, 0.13);
        }
        return t < 4 || (!f.mob.isOnGround && t < 26);
      },
    },
  },
  think(f, foe) {
    const { mob } = f, far = foe ? flat(mob.location, foe.location) : 0, runs = far > 3;
    if (runs !== !!f.data.runs) {
      f.data.runs = runs;
      pose(mob, "run", runs);
      pace(mob, "Hatz", runs ? 1.45 : 1);
    }
    if (due(f, "sonne", 40) && sunlit(mob)) {
      effect(mob, "weakness", 60);
      slow(mob, 60);
    }
  },
  struck: f => void (f.phase === "idle" && play(f.mob, "swipe")),
});
