// Die Attacken, die nur Zombies haben (seit 2.0; Java: entity/combat/moves/ZombieMoves). Jede hat ihre eigene Bewegung, und die sagt auch, wann etwas geschieht. Wer keine Beine mehr
// hat, ein Kind ist oder im Wasser steht, kann keine davon. Fristen, Reichweiten und Stärken kommen aus data/combat.js, die Augenblicke aus data/untote.js.
import { dist, flat, lerp } from "../../core/vec.js";
import { effect } from "../../core/combat.js";
import { particle, rgb } from "../../core/fx.js";
import { mountBelow } from "../../core/riding.js";
import { BILE, CLIPS, WAYS } from "../../data/untote.js";
import { MOVES } from "../../data/combat.js";
import { arts } from "../fight.js";
import { CALL, dust, groundDust, shock, snd, sparks } from "../fx.js";
import { breakShield } from "../shield.js";
import { halfWidth, height, propel } from "../strike.js";
import { everyZombie, hunt, isPiglin, zombieOf } from "./body.js";
import { spill } from "./bile.js";
import { knockDown } from "./floored.js";
import { rise } from "./hands.js";
import { drop, hurl } from "./limbs.js";

const mark = (clip, name) => CLIPS[clip][2][name][0];
/** Ein Punkt vor ihm: `far` Blöcke in seine Richtung, so hoch über seinen Füßen. */
const ahead = (f, far, up) => {
  const at = f.mob.location, way = f.forward;
  return { x: at.x + way.x * far, y: at.y + up, z: at.z + way.z * far };
};
const mouth = f => ahead(f, 0.5, 1.52);

/** Hier beginnt jede: mit ihrer Bewegung. Bricht sie vorzeitig ab, blendet auch die Bewegung aus. */
const performed = (clip, steps) => ({
  ...steps,
  ready: (f, far) => zombieOf(f).ready && (steps.ready?.(f, far) ?? true),
  begin(f) {
    const z = zombieOf(f);
    z.play(clip);
    z.groan();
  },
  end(f, aborted) {
    steps.end?.(f, aborted);
    if (aborted) zombieOf(f).halt(clip);
  },
});

/** Wer den Ruf hört und noch nicht mitkämpft. */
function listeners(f) {
  const { mob, target } = f, { RANGE } = MOVES.HORDE.num, at = mob.location, kin = isPiglin(mob);
  return everyZombie().filter(z => z.id !== f.id && isPiglin(z.mob) === kin && z.mob.dimension.id === mob.dimension.id && !(z.hurry && z.f.lastFoe === target?.id)
    && Math.abs(z.mob.location.y - at.y) <= 12 && flat(z.mob.location, at) <= RANGE && (z.f.lastFoe !== target?.id || dist(z.mob.location, target.location) > 12));
}

arts({
  // Umwerfen: Er bäumt sich auf und lässt sich mit dem ganzen Körper nach vorn fallen. Wen er unter sich begräbt, der liegt eine gute Sekunde am Boden – und er selbst muss sich danach
  // erst wieder aufrappeln: die beste Gelegenheit, zuzuschlagen
  TOPPLE: performed("umwerfen", {
    ready: f => Math.abs(f.target.location.y - f.mob.location.y) < 1.2,
    warn(f, t) {
      if (t === 9) zombieOf(f).groan(1.2, 0.55);
      const way = WAYS.umwerfen, step = (way[t + 1] ?? 0) - (way[t] ?? 0);
      if (step > 0) propel(f.mob, f.forward.x * step, f.mob.isOnGround ? 0 : -0.16, f.forward.z * step);
    },
    act(f) {
      const { mob, dimension, art: { num } } = f, middle = ahead(f, 0.55, 0);
      mob.clearVelocity();
      snd(mob, "damage.fallbig", 1.3, 0.6);
      groundDust(dimension, middle, 26, 0.7, 2);
      for (const victim of f.victims(middle, 2)) {
        if (flat(victim.location, middle) > 1.15 + halfWidth(victim) || Math.abs(victim.location.y - middle.y) > 1.1) continue;
        breakShield(victim, 2);
        if (!f.strike(victim)) continue;
        knockDown(victim, num.FLOORED);
        snd(mob, "game.player.attack.strong", 1, 0.6);
      }
      return false;
    },
  }),

  // Galle spucken: Er würgt dreimal, dann speit er einen Schwall. Wo er auftrifft, bleibt eine ätzende Pfütze liegen, in der man kaum vorankommt
  BILE: performed("galle", {
    warn(f, t) {
      if (t % 7 === 2) snd(f.mob, "mob.slime.squish", 0.8, 0.5 + t * 0.01);
      if (t > 5 && t % 6 === 0) dust(f.dimension, mouth(f), BILE[zombieOf(f).kind], { count: 4, wide: 0.06, high: 0.05, rise: -4, size: 0.8, life: 0.7 });
    },
    act(f, t) {
      const { mob, dimension, art: { num, effects } } = f, z = zombieOf(f), color = BILE[z.kind], from = mouth(f);
      if (t === 0) {
        // Der Schwall geht, wohin er schaut – nur die Weite richtet sich nach dem Ziel
        const v = f.target.getVelocity(), to = f.target.location, far = Math.min(num.RANGE, Math.max(1.6, Math.hypot(to.x + v.x * 4 - mob.location.x, to.z + v.z * 4 - mob.location.z)));
        f.a = { ...ahead(f, far, 0), y: to.y };
        snd(mob, "mob.llama.spit", 1.3, 0.45);
        snd(mob, "mob.slime.squish", 1.2, 0.5);
        spew(dimension, from, f.a, num.STREAM / 20, color);
      }
      if (t === 4) {
        spill(z, f.a);
        snd({ dimension, location: f.a }, "mob.slime.squish", 1, 0.6);
      }
      if (t >= 2 && t % 2 === 0) {
        for (const victim of f.victims(lerp(from, f.a, 0.5), dist(from, f.a) / 2 + 1)) {
          const to = victim.location;
          if (f.hit.has(victim.id) || off({ x: to.x, y: to.y + height(victim) * 0.5, z: to.z }, from, f.a) > 0.75 + halfWidth(victim)) continue;
          f.hit.add(victim.id);
          f.strike(victim);
          effect(victim, "slowness", ...effects.slowness);
        }
      }
      return t < num.STREAM;
    },
  }),

  // Armwurf: Er reißt sich den linken Arm aus und schleudert ihn. Das geht nur einmal – danach hat er nur noch einen und lernt eine andere Attacke
  ARM_THROW: performed("armwurf", {
    ready: f => zombieOf(f).bothArms && !zombieOf(f).hands().laden,
    warn(f, t) {
      if (t !== mark("armwurf", "rip")) return;
      zombieOf(f).rip();
      zombieOf(f).groan(1.2, 1.3);
      f.n = 1;
    },
    act(f) {
      const { target, mob } = f;
      if (f.n === 1 && target?.isValid) {
        const v = target.getVelocity(), to = target.location;
        hurl(zombieOf(f), ahead(f, 0.35, 1.86), { x: to.x + v.x * 6, y: to.y + height(target) * 0.55, z: to.z + v.z * 6 }, f.art.num.DAMAGE);
        snd(mob, "mob.witch.throw", 1.2, 0.55);
        f.n = 2;
      }
      return false;
    },
    end(f) {
      if (f.n === 1) drop(zombieOf(f), "arm_l", f.forward);             // unterbrochen: Er lässt ihn fallen
      if (f.n > 0) zombieOf(f).relearn("ARM_THROW");
    },
  }),

  // Hände aus dem Boden: Er rammt die Arme in die Erde. Unter dem Opfer bröckelt der Boden, dann greifen Hände nach den Füßen und halten fest
  GRAVE_HANDS: performed("erdhaende", {
    ready: f => f.target.isOnGround && !mountBelow(f.target),
    act(f, t) {
      const { mob, target } = f, at = ahead(f, 0.6, 0);
      if (t === 0) {
        snd(mob, "dig.gravel", 1.6, 0.45);
        snd(mob, "mob.zombie.wood", 0.6, 0.5);
        groundDust(f.dimension, at, 24, 0.4, 2);
        const v = target.getVelocity(), to = target.location;
        rise(zombieOf(f), { x: to.x + v.x * 3, y: to.y, z: to.z + v.z * 3 }, target);
      } else if (t % 6 === 0) groundDust(f.dimension, at, 5, 0.35, 0.8);
      return t < mark("erdhaende", "done") - mark("erdhaende", "ram");
    },
  }),

  // Die Horde rufen: ein Stöhnen, das weithin zu hören ist. Alle Zombies der Umgebung kommen und haben es eilig
  HORDE: performed("horde", {
    ready: f => listeners(f).length > 0,
    act(f, t) {
      const { mob, dimension, target, art: { num } } = f;
      if (t === 0) {
        const kin = isPiglin(mob);
        snd(mob, kin ? "mob.zombiepig.zpigangry" : "mob.zombie.say", 4, kin ? 0.55 : 0.5);
        snd(mob, "mob.ravager.roar", 1.2, 0.55);
        const called = listeners(f);
        hunt(target, num.HURRY);
        for (const z of called) z.answer(target, num.HURRY);
      }
      if (t % 5 === 0 && t <= 15) {
        shock(dimension, mob.location, f.color, { radius: 0.8, growth: 0.45, ticks: 12, high: t ? 0 : CALL });
        sparks(dimension, mouth(f), 0xd8e0a0, { count: 3, wide: 0.2, high: 0.1, rise: 1.5, size: 1, life: 0.8 });
      }
      return t < 27;
    },
  }),
});

/** Abstand eines Punkts von der Strecke. */
function off(p, a, b) {
  const d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, long = d.x * d.x + d.y * d.y + d.z * d.z || 1e-6;
  const u = Math.min(1, Math.max(0, ((p.x - a.x) * d.x + (p.y - a.y) * d.y + (p.z - a.z) * d.z) / long));
  return dist(p, { x: a.x + d.x * u, y: a.y + d.y * u, z: a.z + d.z * u });
}

/** Der Schwall: ein einziges Teilchen-Bündel, das `last` Sekunden lang im Bogen von `from` nach `to` speit (rp/particles/combat/spew.particle.json). */
function spew(dimension, from, to, last, color) {
  const time = 0.24, arc = 0.25 + dist(from, to) * 0.06, x = (to.x - from.x) / time, y = (to.y - from.y + 4 * arc) / time, z = (to.z - from.z) / time;
  particle(dimension, "kingdomsatwar:combat_spew", from, { "variable.x": x, "variable.y": y, "variable.z": z, "variable.speed": Math.hypot(x, y, z), "variable.fall": 8 * arc / (time * time),
    "variable.time": time, "variable.last": last, "variable.color": rgb(color) });
}
