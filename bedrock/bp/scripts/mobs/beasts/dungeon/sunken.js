// Versunkener Tempel: Muschelkrieger (Ausfall, Schildwacht, Korallenspeer), Tiefenaal (Stromschlag, schnellt vor), Korallengolem (Korallenhagel,
// Flutwelle) und Schlickkrake (Tinte, Fangarm).
import { play, pose } from "../../../core/body.js";
import { health } from "../../../core/combat.js";
import { soon } from "../../../core/time.js";
import { dist, facing, norm, rand, sub, yawTo } from "../../../core/vec.js";
import { dust, own, shock, snd, sparks } from "../../fx.js";
import { fan, gravity, lead, lob, shoot } from "../../shots.js";
import { middle } from "../../strike.js";
import { glide, leapAt, slow, touching } from "../lib.js";
import { dungeon, num } from "./lib.js";

const SPRAY = 0xbfe8ff;
const off = (from, to, yaw) => Math.abs(((yawTo(from, to) - yaw) % 360 + 540) % 360 - 180);

dungeon("shell_warrior", {
  lunge_thrust: {
    control: true, recover: 4,
    act: leapAt({
      speed: () => 0.85, up: 0.1, ticks: 10, gap: 1.4, start: f => snd(f.mob, "item.trident.throw", 1, 0.8),
      hit(f, victim) {
        if (!f.burn(victim, f.might + 1)) return;
        f.knock(victim, 0.7);
        sparks(f.dimension, middle(victim, 0.6), SPRAY, { count: 10, wide: 0.3, high: 0.3 });
      },
    }),
  },
  shell_guard: {
    recover: 2, longest: 52,
    // gegen Schützen aus der Ferne und unter halber Kraft
    ready(f, far) {
      const life = health(f.mob), held = f.target.getComponent("minecraft:equippable")?.getEquipment("Mainhand")?.typeId ?? "";
      return life && life.currentValue < life.effectiveMax * 0.5 || far > 5 && /bow$/.test(held);
    },
    act(f, t) {
      if (t === 0) pose(f.mob, "flag_blend", true), snd(f.mob, "item.shield.block", 0.8, 0.7);
      f.steer(12);
      f.mob.setRotation({ x: 0, y: f.yaw });
      return t < 48;
    },
    guard(f, hit) {
      if (f.phase !== "act") return;
      const { mob } = f, at = mob.location, reach = num("shell_warrior", "GUARD_ANGLE");
      if (hit.projectile) {
        const v = hit.projectile.getVelocity(), from = hit.projectile.location;
        if (off(at, { x: from.x - v.x * 3, z: from.z - v.z * 3 }, f.yaw) > reach) return;
        hit.cancel = true;
        soon(() => mob.isValid && snd(mob, "item.shield.block", 1, 0.9), "Muschelpanzer");
      } else if (hit.attacker?.isValid && off(at, hit.attacker.location, f.yaw) <= reach) {
        hit.amount *= 0.5;
        soon(() => mob.isValid && snd(mob, "item.shield.block", 1, 0.7), "Muschelpanzer");
      }
    },
    end: f => pose(f.mob, "flag_blend", false),
  },
  coral_spear(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.5, 0.85), to = lead(target, 0, 0.75);
    shoot(mob, "CORAL", from, lob(from, to, Math.max(6, Math.round(dist(from, to) / 1.3)), gravity("CORAL")), 6);
    snd(mob, "item.trident.throw", 1.2, 0.9);
    return false;
  },
});

dungeon("deep_eel", {
  shock(f) {
    const { mob, dimension } = f, reach = num("deep_eel", "SHOCK_RADIUS");
    shock(dimension, middle(mob, 0.4), 0xfff6a0, { radius: 0.5, growth: 0.5, ticks: 7 });
    sparks(dimension, middle(mob, 0.6), 0xfff6a0, { count: 34, wide: reach / 2, high: 0.4, speed: 1.6, life: 0.6 });
    snd(mob, "ambient.weather.lightning.impact", 0.8, 1.6);
    for (const victim of f.within(mob.location, reach + 0.5)) {
      // im Wasser trifft er doppelt so hart
      if (!f.burn(victim, victim.isInWater ? 10 : 5, { cause: "magic" })) continue;
      slow(victim, 40, 1);
      sparks(dimension, middle(victim), 0xfff6a0, { count: 14, wide: 0.3, high: 0.5, speed: 1.2, life: 0.5 });
    }
    return false;
  },
  lunge: {
    longest: 16,
    act(f, t) {
      const { mob, target } = f;
      if (!target?.isValid) return false;
      if (t === 0) {
        own(mob, "hurt", 1.2, 1.1);
        const way = norm(sub(target.location, mob.location));
        f.yaw = yawTo(mob.location, target.location);
        if (mob.isInWater) f.a = way;
        else f.leapTo(0.85, 0.2);
      }
      if (f.a) glide(mob, { x: f.a.x * 0.9, y: f.a.y * 0.8, z: f.a.z * 0.9 });
      if (!touching(mob, target, 0.5)) return t < 14 && !(t > 4 && !f.a && mob.isOnGround);
      if (f.burn(target, f.might + 1)) play(mob, "attack");
      return false;
    },
  },
});

dungeon("coral_golem", {
  coral_burst(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.3, 0.95), ticks = Math.max(10, Math.round(f.distance * 1.4));
    fan(mob, "CORAL", from, lob(from, lead(target, 0, 0.75), ticks, gravity("CORAL")), [-10, 0, 10], 4, {}, 0.6);
    dust(f.dimension, from, 0xd86a9a, { count: 14, wide: 0.5, high: 0.3, speed: 1.2, rise: -2 });
    snd(mob, "dig.coral", 1.5, 0.6);
    return false;
  },
  tide_slam(f) {
    const { mob, dimension } = f, reach = num("coral_golem", "WAVE_RADIUS"), at = mob.location;
    shock(dimension, { ...at, y: at.y + 0.1 }, SPRAY, { radius: 0.8, growth: 0.4, ticks: 8 });
    for (let k = 0; k < 8; k++) {
      const way = facing(k * 45), far = 1.4 + k % 2 * 1.4;
      dust(dimension, { x: at.x + way.x * far, y: at.y + 0.2, z: at.z + way.z * far }, 0x9ad0e8, { count: 7, wide: 0.4, high: 0.1, speed: 1, rise: 2.4 });
    }
    snd(mob, "random.splash", 2, 0.5);
    snd(mob, "random.explode", 0.8, 0.7);
    for (const victim of f.within(at, reach + 0.5)) {
      if (!f.burn(victim, 6)) continue;
      f.knock(victim, 1.2, 0.13);
      slow(victim, 40);
    }
    return false;
  },
});

dungeon("silt_kraken", {
  ink(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.5, 0.5);
    shoot(mob, "INK", from, lob(from, lead(target, 0, 0.85), Math.max(8, Math.round(f.distance * 1.5)), gravity("INK")), 2);
    dust(f.dimension, from, 0x20202c, { count: 10, wide: 0.2, high: 0.2, speed: 0.8 });
    snd(mob, "mob.squid.ink_squirt", 1.2, 0.8);
    return false;
  },
  tentacle_grab(f) {
    const { mob, dimension, target } = f;
    if (!target?.isValid || f.distance > 7.5) return false;
    const from = { ...mob.location, y: mob.location.y + 0.4 }, to = middle(target);
    for (let k = 1; k < 8; k++) dust(dimension, { x: from.x + (to.x - from.x) * k / 8, y: from.y + (to.y - from.y) * k / 8, z: from.z + (to.z - from.z) * k / 8 }, 0x4a3a5a, { count: 2, wide: 0.06, high: 0.06, size: 1.4, life: 0.5 });
    snd(mob, "mob.slime.attack", 1, 0.6);
    if (!f.burn(target, 3)) return false;
    // zieht ihn heran
    const far = Math.hypot(mob.location.x - target.location.x, mob.location.z - target.location.z);
    f.knock(target, -Math.min(1.2, 0.35 + far * 0.12), 0.03);
    slow(target, 40, 1);
    return false;
  },
}, { struck: (f, victim) => rand(0, 1) < 0.3 && slow(victim, 30) });
