// Seraphlinge: kleine Lichtboten, die Schrolli aus Licht formt. Sie umschwirren den Gegner ihres Herrn und schießen Lichtpfeile in kurzen Salven; nach
// einer Minute (oder mit ihm) vergehen sie. (SeraphlingEntity)
import { give, middle, unit, yawOf } from "../core/index.js";
import { rand } from "../../core/vec.js";
import { aimFlyer, flyer } from "./flyers.js";
import { dart } from "./props.js";
import { BOLT, GOLD, HEX, HOLY, SHOT, glare, sparks, truly } from "./schrolli_licht.js";

const ID = "kingdomsatwar:seraphling";

/** Formt einen Seraphling an dieser Stelle. In der Wahren Gestalt sind sie doppelt so zäh. */
export function calling(boss, at, prey) {
  const mob = boss.summon(ID, at);
  if (!mob) return;
  aimFlyer(mob, prey, { master: boss, wait: 40, orbit: rand(0, 6.28), burst: 0 });
  if (truly(boss)) {
    give(mob, "health_boost", 24000, 5);
    boss.after(2, () => mob.isValid && mob.getComponent("minecraft:health").resetToMaxValue());
  }
  glare(boss, at, HOLY, 3);
  sparks(boss, at, 18, 0.5, 3);
  boss.sound("kingdomsatwar:entity.seraphling.ambient", 1.5, 1.2, at);
}

flyer(ID, {
  life: 1200, range: 40, spark: "star", color: HEX[GOLD],
  step(mob, s, prey) {
    const boss = s.master, at = mob.location, { v } = s;
    if (boss && !boss.valid) return true;
    const who = boss?.target?.isValid ? boss.target : prey;
    if (!who?.isValid) {
      v.x *= 0.88, v.z *= 0.88;
      v.y = Math.sin(s.age * 0.1) * 0.04;
    } else {
      const l = who.location, r = 6 + Math.sin(s.age * 0.05) * 1.5;
      s.orbit = (s.orbit ?? 0) + 0.045;
      const d = { x: l.x + Math.cos(s.orbit) * r - at.x, y: l.y + 3.2 + Math.sin(s.age * 0.11) * 0.8 - at.y, z: l.z + Math.sin(s.orbit) * r - at.z }, far = Math.hypot(d.x, d.y, d.z) || 1, k = Math.min(far, 3) * 0.03 / far;
      v.x = v.x * 0.88 + d.x * k, v.y = v.y * 0.88 + d.y * k, v.z = v.z * 0.88 + d.z * k;
      const speed = Math.hypot(v.x, v.y, v.z);
      if (speed > 0.55) v.x *= 0.55 / speed, v.y *= 0.55 / speed, v.z *= 0.55 / speed;
      if (s.age % 2 === 0) mob.setRotation({ x: 0, y: yawOf({ x: l.x - at.x, z: l.z - at.z }) });
      if (boss) shoot(boss, mob, s, who);
    }
    mob.clearVelocity();
    mob.applyImpulse(v);
    return true;
  },
});
/** Drei Pfeile kurz hintereinander, dann eine Pause. */
function shoot(boss, mob, s, who) {
  if (s.burst > 0) {
    if (s.age % 5) return;
    s.burst--;
    const l = mob.location, from = { x: l.x, y: l.y + 0.8, z: l.z }, m = middle(who), r = f => (Math.random() - 0.5) * f;
    dart(boss, SHOT, from, unit({ x: m.x - from.x + r(0.6), y: m.y - from.y + r(0.4), z: m.z - from.z + r(0.6) }), 1.1, { kind: "pfeil", look: BOLT, damage: 5, cause: "entityAttack", push: [0.2, 0.12], size: 0.25, life: 60 });
    boss.sound("kingdomsatwar:entity.seraphling.shoot", 1.2, rand(1, 1.3), from);
    return;
  }
  s.wait = (s.wait ?? 40) - 1;
  if (s.wait > 0) return;
  s.burst = 3;
  s.wait = truly(boss) ? rand(36, 50) : rand(46, 66);
}
