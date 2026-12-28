// Künste der Mini-Bosse: sieben Bausteine mit den Zahlen der Java-Mod (RealmArts). Jede kündigt sich an, ehe sie trifft:
//
//   nova      ein Warnkreis um ihn füllt sich, dann bricht es los
//   rift      ein Riss läuft auf das Ziel zu, dann bricht Stück für Stück etwas aus ihm hervor
//   barrage   Warnkreise rings um das Ziel, dann schlagen sie nacheinander ein
//   vortex    ein Sog zieht alle ringsum zu ihm hin, dann ein Stoß
//   step      er vergeht und steht im Rücken des Ziels, dann ein Hieb
//   bind      ein Kreis unter dem Ziel: Wer nicht hinaustritt, wird festgehalten
//   call      Male am Boden, dann erheben sich dort seine Diener
//
// `look`: { color, sprite, glow, charge: [Klang, laut, hoch], strike: […] } – wie eine Kunst aussieht und klingt; `hit(opfer, boss)`: was ein Treffer
// zusätzlich bewirkt; `rest: [mindestens, dazu]`: Ticks, bis er sie wieder einsetzt; `rage: true`: nur in Rage.
import { alive } from "../../core/combat.js";
import { attack, blink, fx, middle, spin, toward, when } from "../core/index.js";
import { drag, flat, footing, hold, places, play, rand, roomy, servant, sparks } from "./tools.js";

const rested = ([least, more] = [120, 40]) => least + Math.round(more / 2);
const common = ({ weight = 4, rest, rage, ...more }, range) => ({ cooldown: rested(rest), phase: rage ? 2 : 1, weight: typeof weight === "function" ? weight : when(weight, range), ...more });

export const nova = (name, look, { radius, windup = 20, damage, knock = 1, up = 0.35, hit, ...more }) => attack({
  name, ticks: windup + 10, turn: 0, ...common(more, { far: radius + 0.5 }),
  start(boss, target, run) {
    run.at = boss.ground(boss.pos, 2, 4);
    fx.circle(boss.dimension, run.at, radius, windup, { color: look.color, sprite: look.sprite });
    play(boss, look.charge);
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, c = run.at;
    if (t < windup) {
      if (t % 4 === 0) fx.disc(dimension, look.sprite, { ...c, y: c.y + 0.15 }, radius, { n: 12, up: 0.9, ticks: 14, size: 0.3, color: look.color, glow: look.glow });
      return;
    }
    if (t !== windup) return;
    fx.wave(dimension, c, 0.8, radius, 9, { color: look.color, sprite: look.sprite });
    fx.disc(dimension, look.sprite, { ...c, y: c.y + 0.3 }, radius * 0.9, { n: 46, up: 2.4, ticks: 16, size: 0.5, color: look.color, glow: look.glow });
    play(boss, look.strike);
    boss.shake(18, 0.4, 10);
    boss.hit(boss.around(c, radius, 3), { damage, push: [knock, up], from: c, afflict: hit });
  },
}, more.also);

const OPEN = 14;
/** Was aus dem Riss bricht oder am Ort einschlägt. */
const ERUPT = {
  spike: (d, at, size, color) => fx.stand(d, "spike", at, { width: 2 * size, height: 2.2 * size, ticks: 20, color }),
  bone: (d, at, size) => fx.stand(d, "hand", at, { width: 1.5 * size, height: 1.9 * size, ticks: 20 }),
  crystal: (d, at, size, color) => fx.stand(d, "crystal", at, { width: 2 * size, height: 2.3 * size, ticks: 22, color }),
  vine: (d, at, size, color) => fx.stand(d, "vine", at, { width: 1.9 * size, height: 2.8 * size, ticks: 20, color }),
  saw: (d, at, size, color, yaw) => fx.stand(d, "saw", at, { width: 2.8 * size, height: 2.8 * size, ticks: 20, rise: 0.06, color, yaw }),      // (als Bild füllt das Rad die untere Hälfte; es steht längs des Risses)
  pillar: (d, at, size, color) => fx.pillar(d, at, 0.9 * size, 4, 14, color),
  bloom(d, at, size, color) {
    fx.stand(d, "bloom", at, { width: 2.6 * size, height: 2.2 * size, ticks: 22, rise: 0.18, color });
    fx.burst(d, "leaf", { ...at, y: at.y + 1 }, { n: 12, radius: 0.5, speed: 3, color, ticks: 20 });
  },
  blast(d, at, size, color) {
    fx.blast(d, { ...at, y: at.y + 0.6 });
    fx.wave(d, at, 0.3, 1.8 * size, 8, { color, sprite: "smoke" });
  },
};

export const rift = (name, look, { shape = "spike", tint = look.color, size = 1, segments = 7, damage, up = 0.55, hit, ...more }) => attack({
  name, ticks: OPEN + segments * 2 + 6, turn: 5, turnRate: 30, ...common(more, { near: 3, far: segments * 2 + 2 }),
  start(boss, target, run) {
    run.dir = toward(boss.pos, target.location, boss.forward);
    run.from = boss.ground(boss.pos, 2, 4);
    run.once = new Set();
    const end = segments * 2 + 1, at = far => ({ x: run.from.x + run.dir.x * far, y: run.from.y + 0.14, z: run.from.z + run.dir.z * far });
    fx.fissure(boss.dimension, at(1.2), at(end), OPEN + segments * 2 + 8, { color: look.color, width: 0.7, late: 3, ground: p => footing(boss, p)?.y });
    play(boss, look.charge);
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, spot = k => {
      const far = 2 + 2 * k, p = { x: run.from.x + run.dir.x * far, y: run.from.y, z: run.from.z + run.dir.z * far };
      return footing(boss, p) ?? p;
    };
    if (t < OPEN) {
      // aus dem offenen Riss steigen Funken
      const k = Math.floor(t * segments / OPEN);
      if (k !== run.open) {
        run.open = k;
        const g = spot(k);
        sparks(boss, look, { ...g, y: g.y + 0.2 }, { n: 3, radius: 0.4, speed: 1 });
      }
      return;
    }
    const k = (t - OPEN) / 2;
    if (!Number.isInteger(k) || k >= segments) return;
    const g = spot(k);
    ERUPT[shape](dimension, g, size, tint, Math.atan2(-run.dir.x, run.dir.z) * 180 / Math.PI);
    sparks(boss, look, { ...g, y: g.y + 0.5 }, { n: 10, radius: 0.4, speed: 3.4, size: 0.35 });
    if (k % 2 === 0) play(boss, look.strike, g);
    boss.hit(boss.around(g, 1.6, 2.6), { damage, push: [0, up], from: g, afflict: hit, once: run.once });
  },
}, more.also);

export const barrage = (name, look, { impact = "pillar", tint = look.color, count = 5, spread = 4.5, radius = 1.6, windup = 22, damage, up = 0, hit, ...more }) => attack({
  name, ticks: windup + count * 4 + 8, turn: windup, ...common(more, { near: 3.5, far: 22 }),
  start(boss, target, run) {
    // der erste genau unter dem Ziel, die übrigen ringsum
    const l = target.location, first = footing(boss, l) ?? l;
    run.spots = [first, ...places(boss, l, count - 1, spread * 0.45, spread, { apart: radius })];
    run.spots.forEach((at, i) => fx.circle(boss.dimension, at, radius, windup + i * 4, { color: look.color }));
    play(boss, look.charge);
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (impact === "cog" && t >= windup - 4 && (t - windup) % 4 === 0) {
      // ein Zahnrad stürzt herab (vier Ticks lang) und bleibt im Boden stecken
      const next = (t - windup) / 4 + 1, at = run.spots[next];
      if (at) {
        fx.line(dimension, "star", { ...at, y: at.y + 7 }, { ...at, y: at.y + 0.5 }, { n: 8, color: look.color, size: 0.2, ticks: 8, spread: 0.7 });
        (run.fallen ??= [])[next] = fx.cog(dimension, at, radius * 0.75);
      }
    }
    if (t < windup) {
      if (t % 5 === 0) for (const at of run.spots) sparks(boss, look, { ...at, y: at.y + 0.2 }, { n: 2, radius: radius * 0.6, speed: 0.6, lift: 1.5 });
      return;
    }
    const i = (t - windup) / 4, at = Number.isInteger(i) && run.spots[i];
    if (!at) return;
    if (impact === "cog") run.fallen?.[i] || fx.stand(dimension, "saw", at, { width: radius * 2.2, height: radius * 2.2, ticks: 26, rise: 0.04, color: tint });
    else ERUPT[impact](dimension, at, radius * 0.62, tint);
    sparks(boss, look, { ...at, y: at.y + 0.5 }, { n: 16, radius: radius * 0.4, speed: 3.5, size: 0.35 });
    const [id, volume, pitch] = look.strike;
    boss.sound(id, volume * 0.8, pitch + i * 0.04, at);
    boss.hit(boss.around(at, radius, 3), { damage, push: [0, up], from: at, afflict: hit });
  },
}, more.also);

export const vortex = (name, look, { radius = 9, pull = 20, strength = 0.18, damage, hit, ...more }) => attack({
  name, ticks: pull + 12, turn: pull, ...common(more, { near: 2.5, far: radius }),
  start(boss) {
    fx.vortex(boss.dimension, { x: boss.pos.x, y: boss.pos.y + boss.body.height * 0.5, z: boss.pos.z }, Math.min(3.5, radius * 0.35), pull + 8, look.color);
    fx.flat(boss.dimension, "swirl", boss.ground(boss.pos, 2, 4), radius, radius * 0.5, pull + 4, { color: look.color, spin: -300, alpha: 0.6 });
    fx.circle(boss.dimension, boss.ground(boss.pos, 2, 4), 3.2, pull, { color: look.color });
    play(boss, look.charge);
  },
  tick(boss, target, t) {
    const { dimension } = boss, c = boss.pos;
    if (t < pull) {
      if (t % 3 === 0) fx.ring(dimension, look.sprite, { ...c, y: c.y + 0.3 }, radius * 0.95, { n: 18, grow: -radius * 1.5, spin: 160, height: 1.4, ticks: 12, size: 0.4, color: look.color, glow: look.glow });
      for (const e of boss.around(c, radius, 4)) drag(boss, e, c, strength * 0.65);
      return;
    }
    if (t !== pull) return;
    fx.wave(dimension, boss.ground(c, 2, 4), 0.6, 3.6, 7, { color: look.color, sprite: look.sprite });
    sparks(boss, look, { ...c, y: c.y + 0.9 }, { n: 50, radius: 1.2, speed: 6, size: 0.45 });
    play(boss, look.strike);
    boss.shake(16, 0.4, 8);
    boss.hit(boss.around(c, 3.2, 3), { damage, push: [1.1, 0.4], from: c, afflict: hit });
  },
}, more.also);

/** Ein Platz gut zwei Blöcke hinter dem Ziel, sonst neben ihm, sonst davor. */
export function backOf(boss, target, far = 2.2) {
  const view = target.getViewDirection?.() ?? { x: 0, z: 1 }, l = target.location;
  const back = toward({ x: 0, z: 0 }, view, boss.forward);
  const away = Math.max(3, boss.berth + 0.6, far + Math.max(0, boss.body.width * 0.5 - 0.5));      // nie so nah, dass man nur noch Stoff sähe
  for (const a of [Math.PI, Math.PI / 2, -Math.PI / 2, Math.PI * 0.75, -Math.PI * 0.75, 0]) {
    const d = spin(back, a), at = footing(boss, { x: l.x + d.x * away, y: l.y + 0.5, z: l.z + d.z * away }, 1.5, 4);
    if (at && roomy(boss, at)) return at;
  }
  return undefined;
}

const VANISH = 10, STRIKE = 7;
export const step = (name, look, { damage, hit, clips = {}, ...more }) => attack({
  name, ticks: VANISH + STRIKE + 6, turn: VANISH + STRIKE, turnRate: 30, where: "any", ...common(more, { near: 4, far: 20 }),
  start(boss) {
    play(boss, look.charge);
  },
  tick(boss, target, t, run) {
    if (t < VANISH) {
      if (t % 2 === 0) sparks(boss, look, boss.center, { n: 7, radius: boss.body.width * 0.6, speed: 1.2, lift: 1 });
      return;
    }
    if (t === VANISH) {
      const at = backOf(boss, target);
      if (!at) return;
      blink(boss, at, { sprite: look.sprite, sound: look.strike });
      run.there = true;
      if (clips.strike) boss.gesture(clips.strike);
      fx.circle(boss.dimension, at, boss.body.width * 0.5 + 2.9, STRIKE, { color: look.color });
      return;
    }
    if (t !== VANISH + STRIKE || !run.there) return;
    boss.sound("PLAYER_ATTACK_STRONG", 1.6, 0.7);
    fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + boss.body.height * 0.4 }, 1.2, boss.body.width * 0.5 + 2.4, 7, { color: look.color, angle: rand(0, 360) });
    if (alive(target) && flat(target.location, boss.pos) < boss.body.width * 0.5 + 2.9) boss.hit([target], { damage, push: [0.7, 0.3], afflict: hit });
  },
}, more.also);

/** Was ihn festhält: Netz, Kerker, Blase, Ranken, Fäden. */
export const CAGES = {
  web: (d, at, tall, color, ticks) => fx.stand(d, "cocoon", at, { width: tall * 0.75, height: tall * 1.1, ticks, color, rise: 0.15, sink: 0.2 }),
  cage: (d, at, tall, color, ticks) => fx.stand(d, "cage", at, { width: 1.9, height: tall * 1.3, ticks, color, rise: 0.12 }),
  bubble: (d, at, tall, color, ticks) => fx.stand(d, "sphere", { ...at, y: at.y - tall * 0.1 }, { width: tall * 1.3, height: tall * 1.3, ticks, color, rise: 0.1, glow: true }),
  vine: (d, at, tall, color, ticks) => fx.stand(d, "vine", at, { width: 2.2, height: tall * 1.35, ticks, color, rise: 0.15 }),
};

export const bind = (name, look, { cage = "cage", windup = 18, last = 50, damage = 0, hit, ...more }) => attack({
  name, ticks: windup + 8, turn: windup, ...common(more, { far: 18 }),
  start(boss, target, run) {
    run.at = footing(boss, target.location) ?? { ...target.location };
    fx.circle(boss.dimension, run.at, 1.6, windup, { color: look.color, sprite: look.sprite });
    play(boss, look.charge);
    boss.sound("NOTE_BLOCK_BASEDRUM", 1.4, 0.6, run.at);
  },
  tick(boss, target, t, run) {
    if (t !== windup) return;
    play(boss, look.strike, run.at);
    for (const e of boss.around(run.at, 1.7, 3)) {
      const tall = middle(e, 1).y - e.location.y;
      CAGES[cage](boss.dimension, e.location, tall, look.color, last);
      sparks(boss, look, middle(e), { n: 20, radius: 0.5, speed: 1.6 });
      if (damage) boss.hurt(e, damage);
      hit?.(e, boss);
      hold(boss, e, last);
    }
  },
}, more.also);

/** `id`: Kennung oder Liste, `gear`, `setup`, `provoke`: siehe `servant`; in Rage kommt einer mehr. */
export const call = (name, look, { id, count = 2, max = 4, windup = 24, gear, setup, provoke, near = 2.5, far = 5, more: extra = 1, ...more }) => attack({
  name, ticks: windup + 8, turn: windup, ...common({ rest: [300, 80], weight: boss => (boss.minionCount() <= max - count ? 3 : 0), ...more }),
  start(boss, target, run) {
    const n = Math.min(count + (boss.phase > 1 ? extra : 0), max - boss.minionCount());
    run.spots = places(boss, boss.pos, n, boss.body.width * 0.5 + near, boss.body.width * 0.5 + far);
    for (const at of run.spots) fx.circle(boss.dimension, at, 0.9, windup, { color: look.color });
    play(boss, look.charge);
  },
  tick(boss, target, t, run) {
    if (t < windup) {
      if (t % 3 === 0) for (const at of run.spots) sparks(boss, look, { ...at, y: at.y + 0.2 }, { n: 3, radius: 0.3, speed: 0.8, lift: 1.6 });
      return;
    }
    if (t !== windup) return;
    play(boss, look.strike);
    run.spots.forEach((at, i) => {
      servant(boss, Array.isArray(id) ? id[i % id.length] : id, at, target, { gear, setup, provoke });
      fx.column(boss.dimension, look.sprite, at, 0.6, 1.8, { n: 18, color: look.color, glow: look.glow });
    });
  },
}, more.also);
