// Zauberei: Diener rufen, sich versetzen, Schild.
import { burst, castCircle, circle, column, line, ring } from "../core/fx.js";
import { middle } from "../core/foes.js";
import { barOf } from "../core/mettle.js";
import { clear, groundY } from "../core/space.js";
import { amount, attack, noise, when } from "./base.js";

/** Beschwören: bei Tick `hit` erscheinen `count` Diener (`id` oder eine Liste) im Kreis um ihn – nie mehr als `max` zugleich. Sie vergehen mit ihm. */
export const summoning = ({ id, count = 3, max = 6, hit = 20, radius = 4, setup, sound = ["EVOKER_PREPARE_SUMMON", 2, 0.8], appear = ["EVOKER_CAST_SPELL", 2, 0.9], sprite, ...more }) => attack({
  ticks: hit + 20, cooldown: 400, turn: hit, weight: boss => (boss.minionCount() < amount(max, boss) * 0.5 ? 3 : 0),
  tick(boss, target, t) {
    if (t === 2) {
      noise(boss, sound);
      castCircle(boss.dimension, boss.ground(boss.pos), radius + 1.5, hit, boss.color);
    }
    if (t !== hit) return;
    noise(boss, appear);
    const n = Math.min(amount(count, boss), amount(max, boss) - boss.minionCount()), turn = Math.random() * Math.PI * 2;
    for (let i = 0; i < n; i++) {
      const a = turn + Math.PI * 2 * i / n;
      const at = boss.ground({ x: boss.pos.x + Math.cos(a) * radius, y: boss.pos.y + 1, z: boss.pos.z + Math.sin(a) * radius }, 2, 8);
      column(boss.dimension, sprite ?? boss.def.element ?? "smoke", at, 0.8, 1.6, { n: 14 });
      boss.summon(Array.isArray(id) ? id[i % id.length] : id, at, e => setup?.(e, boss, i));
    }
  },
}, more);

/** Ein freier Platz `near` bis `far` Blöcke vom Ziel, den er von dort sieht. `behind`: im Rücken des Ziels. */
export function blinkSpot(boss, target, { near = 5, far = 9, behind = false } = {}) {
  const l = target.location, back = target.getViewDirection?.() ?? { x: 0, z: 1 };
  for (let i = 0; i < 12; i++) {
    const a = behind && i < 4 ? Math.atan2(-back.z, -back.x) + (Math.random() - 0.5) * 0.8 : Math.random() * Math.PI * 2, r = near + Math.random() * (far - near);
    const wish = boss.inside({ x: l.x + Math.cos(a) * r, y: l.y + 1.2, z: l.z + Math.sin(a) * r }, boss.reach - 2);
    const y = groundY(boss.dimension, wish, 3, 8);
    if (y === undefined) continue;
    const at = { x: wish.x, y, z: wish.z };
    const head = { ...at, y: y + Math.max(1.6, boss.body.height * 0.8) };
    if (clear(boss.dimension, { ...at, y: y + 0.3 }, head) && clear(boss.dimension, head, middle(target))) return at;
  }
  return undefined;
}

/** Setzt ihn an einen Ort, mit Funken an beiden Enden. */
export function blink(boss, at, { sprite = boss.def.element ?? "shadow", sound = ["ENDERMAN_TELEPORT", 1.6, 1] } = {}) {
  burst(boss.dimension, sprite, boss.center, { n: 26, radius: 0.8, speed: 3 });
  line(boss.dimension, "glow", boss.center, { ...at, y: at.y + boss.body.height * 0.5 }, { n: 18, color: boss.color, size: 0.18, ticks: 8 });
  noise(boss, sound);
  boss.place(at);
  if (boss.target?.isValid) boss.turnTo(boss.target.location, 360);
  burst(boss.dimension, sprite, { ...at, y: at.y + boss.body.height * 0.5 }, { n: 26, radius: 0.8, speed: 3 });
  noise(boss, sound, at);
}

/** Versetzen als Angriff: `count`-mal; ein Kreis zeigt den neuen Platz `warn` Ticks vorher. `arrive(boss, target)`: was er dort tut. */
export const blinks = ({ count = 1, warn = 8, gap = 14, near, far, behind, sprite, sound, arrive, ...more }) => attack({
  ticks: boss => amount(count, boss) * (warn + gap) + 4, cooldown: 160, where: "any", weight: when(3), steady: true,
  tick(boss, target, t, run) {
    const i = t % (warn + gap);
    if (t >= amount(count, boss) * (warn + gap)) return;
    if (i === 0) {
      run.at = blinkSpot(boss, target, { near, far, behind });
      if (run.at) circle(boss.dimension, run.at, boss.body.width * 0.6 + 0.6, warn, { color: boss.color });
    }
    if (i !== warn || !run.at) return;
    blink(boss, run.at, { sprite, sound });
    arrive?.(boss, target, run);
  },
}, more);

/**
 * Schild: Von Tick `hit` an prallt alles ab, bis `last` Ticks vorbei sind, `hits` Treffer ihn zerbrachen (oder `strength`: so viel Schaden, als Anteil
 * seines Lebens) oder `until(boss)` wahr wird. `broken(boss)`: Er zerbrach; er ist dann `stun` Ticks benommen. Die Leiste zeigt ihn.
 */
export const ward = ({ hit = 14, last = 160, strength, hits, until, broken, stun = 40, sprite = "glow", color, sound = ["BEACON_ACTIVATE", 2, 1.3], shatter = ["GLASS_BREAK", 2.5, 0.7], ...more }) => attack({
  ticks: hit + 12, cooldown: 700, phase: 2, weight: 2,
  tick(boss, target, t) {
    if (t !== hit) return;
    noise(boss, sound);
    raise(boss, { last, strength, hits, until, broken, stun, sprite, color, shatter });
  },
}, more);

/** Zieht einen Schild hoch (auch außerhalb eines Angriffs). `drawn`: Man sieht ihn schon am Modell (die Erzmagier), dann kreisen keine Funken. */
export function raise(boss, { last = 160, strength, hits, until, broken, stun = 40, sprite = "glow", color, shatter, drawn = false } = {}) {
  boss.shield({ hits, left: strength === undefined ? Infinity : strength * barOf(boss) });
  const r = boss.body.width * 0.7 + 0.5;
  boss.during(last, i => {
    if (!boss.shielded) return false;
    if (!drawn && i % 8 === 0) {
      ring(boss.dimension, sprite, { ...boss.pos, y: boss.pos.y + 0.2 }, r, { n: 22, up: boss.body.height * 1.6, ticks: 14, size: 0.24, color: color ?? boss.color, spin: 90 });
      ring(boss.dimension, sprite, boss.center, r + 0.3, { n: 16, spin: 200, ticks: 9, size: 0.3, color: color ?? boss.color });
    }
    return !until?.(boss);
  }, () => {
    const cracked = boss.shieldLeft <= 0;
    boss.shield(undefined);
    if (!cracked) return;
    noise(boss, shatter);
    burst(boss.dimension, "star", boss.center, { n: 50, radius: r, speed: 6, color: color ?? boss.color });
    if (stun) boss.stun(stun);
    broken?.(boss);
  });
}
