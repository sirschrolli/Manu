// Die Künste des Wilden Jägers (Zahlen aus WildHuntsmanEntity): jede mit `ready` (geht es gerade?), `ticks` (Dauer), `tick` (je Tick) und `rest` (Pause).
import { alive, hurt } from "../../core/combat.js";
import { effect } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { flat, mul, randInt } from "../../core/vec.js";
import { mountBelow } from "../../core/riding.js";
import { underSky } from "../land.js";
import { beam, circle, lightning, toward } from "../signs.js";
import { fling, foesAround, groundAt, sees, sweep } from "./prey.js";

/** Sturmlicht – die Farbe seiner Strahlen und Kreise. */
export const COLOR = 0xa8e8ff;
const middle = entity => ({ ...entity.location, y: entity.location.y + 0.9 });
const saddle = spirit => ({ ...spirit.at, y: spirit.at.y + 1.2 });
const loud = (spirit, id, volume, pitch) => sound(spirit.dimension, id, spirit.at, { volume, pitch });

/** Sturmritt: Ein Strahl zeigt die Bahn, dann stürzt er hindurch – wer im Weg steht, wird umgerissen. */
const charge = {
  weight: 5, ticks: 44,
  ready: (hunt, target, far) => far > 5 && far < 30 && underSky(target) && sees(hunt.lord, target),
  tick(hunt, target, t, own) {
    const { lord } = hunt;
    if (t === 0) {
      own.aim = middle(target);
      own.hit = new Set();
      const dir = toward(saddle(lord), own.aim);
      beam(lord.dimension, saddle(lord), { x: own.aim.x + dir.x * 6, y: own.aim.y + dir.y * 6, z: own.aim.z + dir.z * 6 }, { color: COLOR, ticks: 20, width: 0.7 });
      loud(lord, "HORSE_ANGRY", 2, 0.55);
    }
    if (t < 16) {
      lord.slow(0.7);
      lord.v.y += 0.015;
      lord.faceTo(own.aim, 30);
      return;
    }
    if (t === 16) {
      own.dir = toward(saddle(lord), own.aim);
      loud(lord, "entity.wild_hunt.charge", 2.5, 1);
    }
    if (t < 34) {
      lord.v = mul(own.dir, 1.25);
      sweep(lord, own.hit, { reach: 1.4, damage: 11, knock: 1.2 });
    } else lord.v = { x: lord.v.x * 0.75 + own.dir.x * 0.125, y: lord.v.y * 0.75 + 0.0875, z: lord.v.z * 0.75 + own.dir.z * 0.125 };
    lord.faceMotion();
  },
  rest: () => randInt(80, 120),
};

/** Blitzspieß: Warnkreise, dann schlagen Blitze ein (in Rage drei). */
const bolt = {
  weight: 5, ticks: 36,
  ready: (hunt, target, far) => far > 3 && far < 32 && underSky(target),
  tick(hunt, target, t, own) {
    const { lord } = hunt, { dimension } = lord;
    if (t === 0) {
      own.spots = [groundAt(dimension, target.location)];
      for (let i = 0; hunt.enraged && i < 2; i++) {
        const a = Math.random() * Math.PI * 2, r = 3 + Math.random() * 2.5;
        own.spots.push(groundAt(dimension, { ...target.location, x: target.location.x + Math.cos(a) * r, z: target.location.z + Math.sin(a) * r }));
      }
      for (const spot of own.spots) circle(dimension, spot, 2.4, { color: COLOR, ticks: 26 });
      loud(lord, "TRIDENT_THUNDER", 0.6, 1.4);
    }
    lord.slow(0.75);
    lord.faceTo(target.location, 20);
    if (t !== 26) return;
    for (const spot of own.spots) {
      lightning(dimension, spot, { from: { ...lord.at, y: lord.at.y + 3.4 } });
      for (const victim of foesAround(hunt, spot, 2.4, 3)) if (hurt(victim, 9, lord.entity)) victim.setOnFire(3, true);
    }
  },
  rest: () => randInt(70, 110),
};

/** Jagdhorn: Zwei Hunde mehr stoßen zur Meute, und die ganze Jagd wird schneller. */
const horn = {
  weight: 3, ticks: 34,
  ready: hunt => hunt.hounds.length < (hunt.enraged ? 5 : 3),
  tick(hunt, target, t) {
    const { lord } = hunt;
    lord.slow(0.7);
    lord.faceTo(target.location, 15);
    if (t !== 8) return;
    loud(lord, "entity.wild_hunt.horn", 4, 1.05);
    for (let i = 0; i < 2; i++) {
      const a = Math.random() * Math.PI * 2, at = { x: target.location.x + Math.cos(a) * 9, y: target.location.y + 5, z: target.location.z + Math.sin(a) * 9 };
      if (hunt.addHound(at)) particle(lord.dimension, "soul", { ...at, y: at.y + 0.5 }, { count: 10, spread: 0.4, speed: 0.03 });
    }
    hunt.haste = 120;
  },
  rest: () => randInt(220, 280),
};

/** Mitreißen (nur in Rage): Er stürzt herab, packt sein Wild, reißt es in die Höhe und lässt es fallen. Wer im Griff zuschlägt, kommt los. */
const snatch = {
  weight: 4, ticks: 54, rage: true,
  ready: (hunt, target, far) => far < 24 && underSky(target) && !mountBelow(target),
  tick(hunt, target, t, own) {
    const { lord } = hunt;
    if (t === 0) loud(lord, "entity.wild_hunt.charge", 2.5, 1.2);
    if (t < 18) {
      lord.steer({ ...target.location, y: target.location.y + 2 }, 1.1, 0.35);
      lord.faceTo(target.location, 25);
      return;
    }
    if (t === 18) {
      const here = lord.at, there = target.location;
      if (Math.hypot(here.x - there.x, here.y - there.y - 1.8, here.z - there.z) > 3 || !alive(target)) return void (own.missed = true);
      hunt.held = target;
      hurt(target, 4, lord.entity);
      effect(target, "levitation", 30, 5, false);
      loud(lord, "entity.wild_hunt.horn", 1.5, 1.4);
    }
    if (!hunt.held?.isValid || !alive(hunt.held)) {
      hunt.release();
      lord.slow(0.8);
      own.missed = true;
      return;
    }
    if (t < 46) {
      // er bleibt über seinem Wild, das die Schwebekraft nach oben trägt
      const f = lord.forward, there = hunt.held.location;
      lord.steer({ x: there.x - f.x * 0.3, y: there.y + 1.9, z: there.z - f.z * 0.3 }, 1.2, 0.7);
      if (t % 2) fling(hunt.held, { x: f.x * 0.22, z: f.z * 0.22 });
    } else if (t === 46) {
      hunt.release();
      loud(lord, "entity.wild_hunt.wail", 2, 1.2);
    }
  },
  over: (t, own) => own.missed && t > 28,
  stop: hunt => hunt.release(),
  rest: () => randInt(180, 240),
};

export const ARTS = { charge, bolt, horn, snatch };
export const farFrom = (spirit, target) => Math.hypot(flat(spirit.at, target.location), spirit.at.y - target.location.y);
