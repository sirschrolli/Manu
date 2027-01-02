// Kleine Flieger im Dienst der Bosse (Mondfalter, Lichttauben, Seraphlinge …). Bedrock kennt für sie keinen eigenen Verstand: Hier flattern sie auf ihr
// Ziel zu, beißen, weichen zurück und verglimmen nach einer Weile.
//
//   flyer("kingdomsatwar:moon_moth", { bite: 2.5, life: 600, … })
import { kind } from "../../core/kinds.js";
import { alive, hurt } from "../../core/combat.js";
import { dist } from "../../core/vec.js";
import { fighter, fx, middle, unit, yawOf } from "../core/index.js";

/** Kennung -> { v, born, back, prey } */
const flying = new Map();
const own = mob => flying.get(mob.id) ?? flying.set(mob.id, { v: { x: 0, y: 0, z: 0 }, age: 0, back: 0, seed: Math.random() * 100 }).get(mob.id);

/** Setzt ihm ein Ziel; `bold`: so viel stärker beißt er. */
export const aimFlyer = (mob, prey, more = {}) => void Object.assign(own(mob), { prey, ...more });

/**
 * Meldet einen Flieger an. `accel`: Schub je Tick, `drag`: was vom Schwung bleibt, `bite`: Schaden, `reach`: so nah beißt er, `rest`: [kurz, lang] Ticks
 * Rückzug danach, `life`: Ticks bis zum Verglimmen, `spark`: Funken, `step(mob, state, target)`: eigenes Verhalten (wahr: das gewöhnliche entfällt).
 */
export function flyer(id, { accel = 0.07, drag = 0.88, bite = 2.5, reach = 1.4, rest = [20, 35], life = 600, range = 24, spark = "star", color, wobble = 1, step, hit } = {}) {
  kind(id, {
    every: 1,
    tick(mob) {
      const s = own(mob), at = mob.location;
      if (++s.age > life) return void vanish(mob, spark, color);
      if (s.age % 10 === 1 || !alive(s.prey)) {
        const near = mob.dimension.getPlayers({ location: at, maxDistance: range }).filter(fighter);
        if (!alive(s.prey) || (s.prey.typeId === "minecraft:player" && !fighter(s.prey)) || s.prey.dimension.id !== mob.dimension.id) s.prey = near.sort((a, b) => dist(a.location, at) - dist(b.location, at))[0];
      }
      if (s.age % 6 === 0) fx.burst(mob.dimension, spark, middle(mob), { n: 1, radius: 0.2, speed: 0.2, size: 0.16, color });
      const { prey, v } = s;
      if (step?.(mob, s, prey)) return;
      if (prey) {
        const head = middle(prey, 0.8);
        let want = head;
        if (s.back > 0) {
          s.back--;
          const away = unit({ x: at.x - head.x, y: at.y - head.y, z: at.z - head.z });
          want = { x: head.x + away.x * 5, y: head.y + away.y * 5 + 2.5, z: head.z + away.z * 5 };
        }
        const d = unit({ x: want.x - at.x, y: want.y - at.y, z: want.z - at.z }), w = s.age + s.seed;
        v.x = v.x * drag + d.x * accel + Math.sin(w * 0.5) * 0.06 * wobble;
        v.y = v.y * drag + d.y * accel + Math.cos(w * 0.37) * 0.05 * wobble;
        v.z = v.z * drag + d.z * accel + Math.cos(w * 0.43) * 0.06 * wobble;
        if (s.back <= 0 && dist(middle(mob), middle(prey)) < reach + 0.5) {
          hurt(prey, bite * (s.bold ?? 1), s.master?.valid ? s.master.entity : mob);
          hit?.(prey, mob, s);
          s.back = rest[0] + Math.random() * (rest[1] - rest[0]);
        }
        if (s.age % 2 === 0) mob.setRotation({ x: 0, y: yawOf({ x: head.x - at.x, z: head.z - at.z }) });
      } else {
        v.x *= drag;
        v.z *= drag;
        v.y = Math.sin(s.age * 0.2) * 0.05;
      }
      mob.clearVelocity();
      mob.applyImpulse(v);
    },
  });
}

/** In einem Funkenregen verglimmen. */
export function vanish(mob, spark = "star", color) {
  flying.delete(mob.id);
  if (!mob.isValid) return;
  fx.burst(mob.dimension, spark, middle(mob), { n: 8, radius: 0.2, speed: 1.5, size: 0.2, color });
  mob.remove();
}
