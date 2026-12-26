// Fliegen: Abheben, Landen, Odem im Sturzflug. Zusammen mit `flies` in der Beschreibung des Bosses kreist er dazwischen über seinen Gegnern.
import { flat } from "../../core/vec.js";
import { ring, spray } from "../core/fx.js";
import { groundY, toward, unit } from "../core/space.js";
import { attack, noise, when } from "./base.js";
import { shockwave } from "./ground.js";

/** Abheben: in die Hocke, bei Tick `off` der Sprung in die Luft. */
export const takeOff = ({ off = 10, up = 1.1, sound, dust = "dust", ...more } = {}) => attack({
  name: "take_off", clip: "take_off", ticks: 32, cooldown: 0, weight: 0, holds: false,
  tick(boss, target, t) {
    if (t < off) return boss.stop();
    if (t === off) {
      const d = boss.forward;
      boss.setMode("air");
      boss.vel = { x: d.x * 0.25, y: up, z: d.z * 0.25 };
      noise(boss, sound);
      ring(boss.dimension, dust, boss.pos, 4, { n: 40, grow: 8, up: 1.5, size: 0.6, ticks: 18 });
      boss.shake(30, 0.4, 10);
      return;
    }
    const v = boss.vel;
    boss.vel = { x: v.x * 0.95, y: v.y * 0.9 + 0.05, z: v.z * 0.95 };
  },
}, more);

/** Landen: Sinkflug auf einen Platz `away` Blöcke vor dem Ziel, beim Aufprall eine kleine Welle. */
export const land = ({ away = 10, radius = 8, damage = 8, launch = 0.6, sound = ["GENERIC_EXPLODE", 2.5, 0.5], dust = "dust", afflict, ...more } = {}) => attack({
  name: "land", clip: "land", ticks: 90, cooldown: 0, weight: 0, where: "air", holds: false, steady: true,
  start(boss, target, run) {
    const d = toward(target.location, boss.pos);
    const at = boss.inside({ x: target.location.x + d.x * away, y: target.location.y + 3, z: target.location.z + d.z * away }, boss.reach - 6);
    run.spot = boss.ground(at, 8, 40);
  },
  tick(boss, target, t, run) {
    if (!boss.flying) return boss.endAttack();
    const d = flat(boss.pos, run.spot);
    boss.flyTo({ x: run.spot.x, y: run.spot.y + (d > 8 ? Math.min(10, d * 0.5) : -2), z: run.spot.z }, d > 8 ? 0.7 : 0.45, 0.12, { floor: 0 });
    if (d < 8) boss.turnTo(target.location, 4);
    const g = groundY(boss.dimension, boss.pos, 1, 6);
    const low = g !== undefined && boss.pos.y - g < 1;
    if (!(d < 4 && low) && !(boss.entity.isOnGround && t > 10) && t < 88) return;
    boss.setMode("ground");
    boss.vel = { x: 0, y: 0, z: 0 };
    noise(boss, sound);
    boss.shake(40, 0.6, 15);
    shockwave(boss, boss.pos, radius, damage, { launch, dust, afflict });
    boss.endAttack();
  },
}, more);

/**
 * Odem im Sturzflug: Er stößt herab, fliegt in `low` Blöcken Höhe über das Ziel und speit schräg nach unten. Der Odem reicht `range` Blöcke weit und verweht damit wie in Java meist über
 * den Köpfen derer am Boden: Wer hoch steht, bekommt ihn ab.
 */
export const diveBreath = ({ sprite = "fire", damage = 7, range = 15, half = 22, low = 8, away = 14, every = 3, afflict, sound, push, ...more }) => attack({
  name: "air_breath", clip: "air_breath", ticks: 95, cooldown: 160, where: "air", holds: false, steady: true, weight: when(6, { near: 12, otherwise: 2 }),
  start(boss, target, run) {
    run.dir = toward(boss.pos, target.location, boss.forward);
    run.over = { ...target.location };
    run.floor = boss.ground(run.over, 3, 20).y;
  },
  tick(boss, target, t, run) {
    const { dir, over, floor } = run, { pos } = boss;
    if (t < 30) {
      boss.flyTo({ x: over.x - dir.x * away, y: floor + low + 1, z: over.z - dir.z * away }, 0.8, 0.12, { turnRate: 0 });
      return boss.turnTo(over, 6);
    }
    if (t >= 70) return boss.flyTo({ x: pos.x + dir.x * 6, y: floor + 18, z: pos.z + dir.z * 6 }, 0.7, 0.08);
    boss.flyTo({ x: pos.x + dir.x * 4, y: floor + low, z: pos.z + dir.z * 4 }, 0.85, 0.15);
    const mouth = boss.mouth, down = unit({ x: dir.x, y: -0.75, z: dir.z });
    if (t === 30) noise(boss, sound, mouth);
    spray(boss.dimension, sprite, mouth, down, { n: 7, speed: 24, spread: 3.4, size: 0.6, ticks: Math.round(range / 24 * 20) });
    if (t % every === 0) boss.hit(boss.cone(mouth, down, range, half), { damage, afflict, push, from: mouth });
  },
}, more);
