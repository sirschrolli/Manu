// Schmiede: Schlackengolem (Bodenschlag, Magmabatzen), Funkenkobold (wirft Funken, hüpft davon), Hammerknecht (Rüstungsbrecher) und Rußschwinge
// (kreist, beißt, stürzt herab).
import { play } from "../../../core/body.js";
import { dist, facing, norm, rand, sub } from "../../../core/vec.js";
import { crit, dust, own, shock, snd, sparks } from "../../fx.js";
import { middle } from "../../strike.js";
import { gravity, lead, lob, shoot } from "../../shots.js";
import { circle, drift, effect, glide, halt, touching } from "../lib.js";
import { dungeon, num } from "./lib.js";

const burning = (f, victim) => victim.setOnFire(2, true);

dungeon("slag_golem", {
  ground_slam(f) {
    const { mob, dimension } = f, reach = num("slag_golem", "SLAM_RADIUS"), at = mob.location;
    shock(dimension, at, 0xff7a1a, { radius: 0.8, growth: 0.45, ticks: 9 });
    for (let k = 0; k < 9; k++) {
      const way = facing(k * 40), far = 1.5 + k % 3 * 1.4;
      sparks(dimension, { x: at.x + way.x * far, y: at.y + 0.15, z: at.z + way.z * far }, 0xff8a2a, { count: 5, wide: 0.3, high: 0.05, speed: 0.6, rise: 2 });
    }
    dust(dimension, { ...at, y: at.y + 0.2 }, 0x5a2a1a, { count: 30, wide: 1.6, high: 0.1, speed: 2, rise: -2, size: 1.4 });
    snd(mob, "random.explode", 1, 0.6);
    snd(mob, "random.anvil_land", 1.2, 0.5);
    snd(mob, "liquid.lavapop", 1.5, 0.8);
    for (const victim of f.within(at, reach + 0.5)) {
      // wer springt, bleibt verschont
      if (!victim.isOnGround || !f.burn(victim, 8)) continue;
      f.knock(victim, 0.5, 0.33);
      victim.setOnFire(3, true);
    }
    return false;
  },
  magma_lob(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.8, 0.85), ticks = Math.max(14, Math.round(f.distance * 2));
    shoot(mob, "MAGMA", from, lob(from, { ...target.location, y: target.location.y + 0.4 }, ticks, gravity("MAGMA")), 6);
    snd(mob, "mob.blaze.shoot", 1.2, 0.5);
    return false;
  },
}, { struck: burning });

dungeon("spark_imp", {
  spark(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.4, 0.7), to = lead(target, 0, 0.72), way = norm(sub(to, from)), far = dist(from, to);
    shoot(mob, "SPARK", from, { x: way.x * 1.05, y: way.y * 1.05 + far * 0.008, z: way.z * 1.05 }, 3);
    snd(mob, "item.firecharge.use", 0.8, rand(1.6, 1.8));
    return false;
  },
  hop_back: {
    control: false,
    act(f) {
      const { mob } = f;
      if (f.target?.isValid) f.yaw = f.yawFrom(f.target) + rand(-34, 34);
      f.leapTo(0.8, 0.45);
      own(mob, "ambient", 0.8, 1.15);
      return false;
    },
  },
}, { stay: [4, 10] });

dungeon("hammer_thrall", {
  armor_breaker: {
    begin: f => own(f.mob, "hurt", 1.2, 0.9),
    act(f) {
      const { mob, dimension, target } = f, at = f.beside(0, 1.4, 0.05);
      dust(dimension, at, 0xc8c8c8, { count: 22, wide: 0.4, high: 0.1, speed: 1.8, rise: -3 });
      sparks(dimension, at, 0xff8a2a, { count: 14, wide: 0.3, high: 0.1, speed: 1.6, rise: 2 });
      snd(mob, "random.anvil_land", 1.4, 0.6);
      snd(mob, "random.anvil_use", 1, 0.5);
      if (!target?.isValid || f.distance > 3.8 || !f.inFront(target, 70) || !f.burn(target, 11)) return false;
      dent(target);
      f.knock(target, 0.8, 0.08);
      target.setOnFire(2, true);
      crit(dimension, middle(target, 0.6), 16);
      return false;
    },
  },
}, { struck: burning });
/** Jedes Stück Rüstung bekommt eine tiefe Delle. */
function dent(victim) {
  const worn = victim.getComponent("minecraft:equippable");
  if (!worn || victim.getGameMode?.() === "Creative") return;
  for (const slot of ["Head", "Chest", "Legs", "Feet"]) {
    const item = worn.getEquipment(slot), wear = item?.getComponent("minecraft:durability");
    if (!wear || wear.unbreakable) continue;
    if (wear.damage + num("hammer_thrall", "ARMOR_DAMAGE") >= wear.maxDurability) {
      worn.setEquipment(slot, undefined);
      victim.dimension.playSound("random.break", victim.location);
      continue;
    }
    wear.damage += num("hammer_thrall", "ARMOR_DAMAGE");
    worn.setEquipment(slot, item);
  }
}

dungeon("soot_wing", {
  dive: {
    control: true, recover: 0, longest: 24,
    begin: f => drift(f.mob, { x: 0, y: 0.04, z: 0 }, 12),
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      if (t === 0) {
        const to = sub({ ...target.location, y: target.location.y + 1.3 }, mob.location), far = Math.hypot(to.x, to.y, to.z) || 1, speed = Math.min(1.4, 0.6 + far * 0.08);
        halt(mob);
        f.a = { x: to.x / far * speed, y: to.y / far * speed, z: to.z / far * speed };
        snd(mob, "mob.phantom.swoop", 1.2, 1.4);
      }
      if (!touching(mob, target, 0.4)) {
        glide(mob, f.a);
        f.a = { x: f.a.x * 0.96, y: f.a.y * 0.96, z: f.a.z * 0.96 };
        return t < 20 && !(t > 2 && mob.isOnGround);
      }
      if (f.burn(target, 5)) {
        effect(target, "blindness", 40);
        target.setOnFire(2, true);
        dust(f.dimension, { ...target.location, y: target.location.y + 1.6 }, 0x2a2624, { count: 14, wide: 0.3, high: 0.2, speed: 0.8, size: 1.6 });
        play(mob, "attack");
      }
      drift(mob, { x: -f.a.x * 0.4, y: 0.35, z: -f.a.z * 0.4 }, 8);
      return false;
    },
  },
}, {
  think(f, foe) {
    if (!foe) return halt(f.mob);
    const { mob, data, now } = f, far = f.distanceTo(foe);
    // Dicht über seinem Kopf kreist sie, mal enger, mal weiter. Kommt sie ihm dabei nahe, fliegt sie ihm ins Gesicht und beißt; dann hat er anderthalb Sekunden Ruhe
    if (far < 3 && now >= (data.bites ?? 0)) {
      if (far < 2.2) {
        data.bites = now + 30;
        if (f.strike(foe, [1])) play(mob, "attack");
      } else {
        const way = norm(sub(middle(foe, 0.8), mob.location));
        drift(mob, { x: way.x * 0.35, y: way.y * 0.35, z: way.z * 0.35 }, 6);
      }
      return undefined;
    }
    circle(f, foe, { radius: 3 + Math.sin(now * 0.03), height: 2.6 + Math.sin(now * 0.07) * 0.6, speed: 0.28, turn: 40 });
    return undefined;
  },
});
