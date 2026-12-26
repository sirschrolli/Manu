// Was die Erzmagier werfen: magische Geschosse, die ihrem Ziel folgen (ein gut gezielter Schlag wirft sie zurück), Kugelblitze, die erst um ihren Herrn
// kreisen, Phönixe und Eislanzen (MagicMissile, SpellProjectile in Java).
import { AFFLICT, defineShot, fx, give, middle, shoot, unit } from "../core/index.js";
import { ORDER } from "./tools.js";

/** Lenkt die Bewegung um den Anteil `turn` auf ein Ziel zu. */
function bend(v, from, to, turn, speed) {
  const now = unit(v), want = unit({ x: to.x - from.x, y: to.y - from.y, z: to.z - from.z }, now), mix = k => now[k] * (1 - turn) + want[k] * turn;
  const d = unit({ x: mix("x"), y: mix("y"), z: mix("z") }, want);
  return { x: d.x * speed, y: d.y * speed, z: d.z * speed };
}

function chase(shot) {
  const { boss, prey, speed } = shot;
  if (shot.waits) {
    // kreist knisternd um den Magier, bis seine Zeit gekommen ist
    shot.angle += 0.24;
    const { pos } = boss, a = shot.angle, want = { x: pos.x + Math.cos(a) * 2.1, y: pos.y + 1.9 + Math.sin(shot.age * 0.35) * 0.25, z: pos.z + Math.sin(a) * 2.1 };
    shot.v = { x: want.x - shot.at.x, y: want.y - shot.at.y, z: want.z - shot.at.z };
    if (--shot.orbit > 0) return;
    shot.waits = false;
    const goal = prey?.isValid ? middle(prey) : want, d = unit({ x: goal.x - shot.at.x, y: goal.y - shot.at.y, z: goal.z - shot.at.z });
    shot.v = { x: d.x * speed, y: d.y * speed, z: d.z * speed };
    fx.sound(boss.dimension, "TRIDENT_THUNDER", shot.at, 0.5, 1.9);
    return;
  }
  if (shot.returned) shot.v = bend(shot.v, shot.at, boss.center, 0.35, speed * 1.5);
  else if (prey?.isValid) shot.v = bend(shot.v, shot.at, middle(prey), 0.085, speed);
}

const TOUCH = {
  fire: e => AFFLICT.burn(e, 2), ice: e => AFFLICT.freeze(e, 1), lightning: e => AFFLICT.stun(e, 1), nature: e => AFFLICT.poison(e, 2), water: e => AFFLICT.soak(e, 2),
  earth: e => e.applyImpulse({ x: 0, y: 0.3, z: 0 }),
};
ORDER.forEach((element, i) => {
  for (const [style, name, life] of [[0, "missile", 110], [1, "orb", 170]]) {
    defineShot(`${name}_${element}`, {
      entity: "kingdomsatwar:magic_missile", look: `${i}/${style}`, size: 0.5, radius: 0.8, direct: true, returns: true, guided: true, guide: chase, life, trail: element, push: 0,
      seconds: 1, hit: TOUCH[element], sound: ["AMETHYST_CLUSTER_BREAK", 0.9, 1.45],
      burst: (shot, at) => {
        fx.burst(shot.boss.dimension, "glow", at, { n: 12, radius: 0.2, speed: 3, size: 0.26, ticks: 12, color: shot.boss.color });
        fx.burst(shot.boss.dimension, "star", at, { n: 6, radius: 0.1, speed: 4, size: 0.2, ticks: 10 });
      },
    });
  }
});
/** Ein Geschoss aus reiner Magie, das `prey` folgt. */
export const missile = (boss, prey, from, dir, speed, damage) => shoot(boss, `missile_${boss.def.element}`, from, dir, speed, damage, { prey, speed });
/** Ein Kugelblitz, der erst `orbit` Ticks um den Magier kreist. */
export const orb = (boss, prey, angle, orbit, speed, damage) => {
  const { x, y, z } = boss.pos;
  return shoot(boss, `orb_${boss.def.element}`, { x: x + Math.cos(angle) * 2, y: y + 1.8, z: z + Math.sin(angle) * 2 }, { x: 0, y: 1, z: 0 }, 0.01, damage, { prey, speed, angle, orbit, waits: true });
};

defineShot("phoenix", {
  entity: "kingdomsatwar:spell_projectile", look: "phoenix", cause: "entityAttack", fire: true, guided: true, life: 130, size: 1, radius: 3.5, least: 0.5, trail: "flame", seconds: 4, hit: AFFLICT.burn, push: 0.8, sound: ["GENERIC_EXPLODE", 1.6, 1.1],
  // er steigt auf, zieht einen Bogen und stößt dann auf sein Ziel herab
  guide(shot) {
    const { age, prey, speed } = shot;
    if (prey?.isValid) shot.v = bend(shot.v, shot.at, middle(prey), age < 8 ? 0.05 : age < 24 ? 0.11 : 0.18, speed * (age < 12 ? 0.8 : 1 + Math.min(0.5, age * 0.01)));
  },
  burst(shot, at) {
    const { dimension } = shot.boss, foot = { ...at, y: at.y - 0.6 };
    fx.pillar(dimension, foot, 1.5, 5, 16, 0xff8a2a);
    fx.flat(dimension, "wave", foot, 0.8, 3.6, 12, { color: 0xff5a1a });
    fx.burst(dimension, "flame", at, { n: 40, radius: 0.8, speed: 7, ticks: 18, size: 0.45 });
    fx.blast(dimension, at);
    fx.sound(dimension, "BLAZE_SHOOT", at, 1.4, 0.5);
  },
});
export const phoenix = (boss, prey, from, dir, speed, damage) => shoot(boss, "phoenix", from, dir, speed, damage, { prey, speed });

defineShot("ice_lance", {
  entity: "kingdomsatwar:spell_projectile", look: "ice_lance", size: 0.8, radius: 0.9, direct: true, life: 60, trail: "snow", push: 0, seconds: 2,
  hit: (e, s) => AFFLICT.freeze(e, s) && give(e, "slowness", 60, 2), sound: ["GLASS_BREAK", 0.8, 1.4],
});
// der Feuerblitz des Stabs
defineShot("firebolt", { entity: "kingdomsatwar:spell_projectile", look: 2, cause: "entityAttack", fire: true, size: 0.7, radius: 1, direct: true, life: 70, trail: "flame", push: 0, seconds: 5, hit: AFFLICT.burn, sound: ["GENERIC_EXPLODE", 0.7, 1.5] });
