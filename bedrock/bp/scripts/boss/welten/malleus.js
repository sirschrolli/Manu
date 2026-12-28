// Malleus, der Glutschmied: ein verkohltes Gerippe, das auf dem Dach der Aschenesse am Glutamboss kniet und an seinem Speer schmiedet. Wer ihm zu nahe
// kommt, den reißt er in seine Glutesse. Unter halber Kraft facht er die Esse in seiner Brust an und wird weißglühend. (GlutschmiedEntity)
import { AFFLICT, attack, defineBoss, defineShot, fx, give, lob, middle, nova, phased, RAD, shoot, spin, stands, toward, when } from "../core/index.js";
import { dist, flat, rand } from "../../core/vec.js";
import { crash, drag, shine, SKY } from "./common.js";

const GLUT = 0xff7a20, BEAT = 26, ROOF = 19;
const burn = seconds => e => AFFLICT.burn(e, seconds);
const hot = boss => boss.phase >= 2;
defineShot("glob", { entity: "kingdomsatwar:glutklumpen", size: 0.9, radius: 2.3, seconds: 4, falls: 0.05, trail: "flame", hit: AFFLICT.burn, sound: ["kingdomsatwar:entity.glutschmied.glob", 1.6, 1], push: 0.4, big: true });

/** Was er trifft, brennt; weißglühend trifft er härter: vorher `cold`, danach `glowing` Schaden. */
const glows = (boss, cold, glowing) => (hot(boss) ? glowing : cold);
const dirTo = (boss, target) => toward(boss.pos, target.location, boss.forward);
const hammer = (boss, far = 2.2, pitch = 0.9) => {
  const at = boss.point(0, 0.2, far);
  boss.say("slam", 3.5, pitch);
  boss.shake(24, 0.45, 10);
  fx.blast(boss.dimension, at);
  fx.burst(boss.dimension, "flame", at, { n: 20, radius: 0.6, speed: 4, lift: 4, size: 0.35 });
  fx.spatter(boss.dimension, at, 16, 0.8);
};

/** Speerstoß: drei schnelle Stöße, gut fünf Blöcke weit – jeder setzt in Brand. */
const thrust = attack({
  name: "thrust", clip: "attack_3", ticks: 40, lands: 9, cooldown: 20, again: false, holds: false, steady: true, turn: 40, turnRate: 14, weight: when(2, { far: 6 }),
  tick(boss, target, i) {
    boss.stop();
    if (i % 10 === 4 && i < 26) {
      const from = boss.ground(boss.pos), f = boss.forward;
      fx.line(boss.dimension, "glow", { ...from, y: from.y + 0.15 }, { x: from.x + f.x * 5.8, y: from.y + 0.15, z: from.z + f.z * 5.8 }, { n: 16, color: GLUT, size: 0.18, ticks: 6, spread: 0.3 });
    }
    if (i !== 9 && i !== 19 && i !== 29) return;
    const d = dirTo(boss, target), from = boss.point(0, 2.2, 1);
    boss.vel = { x: d.x * 0.45, y: 0, z: d.z * 0.45 };
    boss.say("thrust", 2, rand(0.95, 1.05));
    fx.line(boss.dimension, "flame", from, { x: from.x + d.x * 5, y: from.y - 0.6, z: from.z + d.z * 5 }, { n: 20, size: 0.35, ticks: 7, spread: 0.12 });
    for (const e of boss.around(boss.pos, 5.8, 3)) {
      const to = toward(boss.pos, e.location, d);
      if (flat(e.location, boss.pos) > 0.5 && to.x * d.x + to.z * d.z < 0.55) continue;
      boss.hit([e], { damage: glows(boss, 9, 12), afflict: burn(4) });
      boss.fling(e, { x: d.x * 0.5, y: 0.15, z: d.z * 0.5 });
    }
  },
});

/** Hammerschlag: Eine Schockwelle läuft als Ring über das Dach – darüber springen. */
const slam = nova({
  name: "slam", clip: "attack_4", ticks: 36, load: 17, spread: 14, r0: 1.4, radius: 11.5, damage: boss => glows(boss, 8, 10), jump: 0.6, band: 1, push: [0.5, 0.65], sprite: "fire", color: GLUT, charging: undefined, sound: undefined,
  cooldown: 30, again: false, steady: true, turn: 14, weight: when(1.2, { far: 11 }), at: { 17: boss => hammer(boss) },
});

/** Funkenflug: Hammer auf Klinge – ein Kegel glühender Funken, gut acht Blöcke weit. */
const sparks = attack({
  name: "sparks", clip: "attack_5", ticks: 50, cooldown: 40, again: false, steady: true, turn: 42, turnRate: 5, weight: when(1.2, { far: 9 }),
  tick(boss, target, i) {
    if (i === 3) {
      fx.fan(boss.dimension, boss.ground(boss.pos), boss.forward, 36, 8.9, 10, { color: GLUT, inner: 1.2 });
    }
    if (i < 10 || i > 42) return;
    const f = boss.forward, from = boss.point(0, 2, 1.3);
    if (i % 12 === 10) boss.say("sparks", 2.5, rand(0.9, 1.1));
    if (i % 2 === 0) fx.spray(boss.dimension, "spark", from, { x: f.x, y: -0.12, z: f.z }, { n: 8, speed: 13, spread: 5, size: 0.3, ticks: 14, lift: -4, color: 0xffc060 });
    if (i % 4 === 0) fx.spray(boss.dimension, "flame", from, { x: f.x, y: -0.1, z: f.z }, { n: 7, speed: 11, spread: 4.4, size: 0.45, ticks: 14 });
    if (i % 4 === 2) fx.spray(boss.dimension, "ember", from, { x: f.x, y: 0.15, z: f.z }, { n: 5, speed: 10, spread: 3.6, size: 0.2, ticks: 20, lift: -11, glow: true });
    if (i % 3) return;
    boss.hit(boss.around(boss.pos, 8.8, 3).filter(stands(l => boss.angleTo(l) <= 36 || flat(l, boss.pos) < 0.6)), { damage: glows(boss, 3, 4), afflict: burn(3) });
  },
});

/** Glutwurf: Mit dem Hammer schleudert er Klumpen geschmolzenen Metalls dorthin, wo du gleich sein wirst. */
const globs = attack({
  name: "globs", clip: "attack_6", ticks: 42, cooldown: 20, again: false, steady: true, turn: 40, turnRate: 14, weight: (boss, target, d) => (d < 5.5 ? 0 : d < 11 ? 2 : 3),
  tick(boss, target, i) {
    if (i !== 12 && i !== 20 && i !== 28 && !(hot(boss) && i === 36)) return;
    boss.say("throw", 2, rand(0.9, 1.1));
    const hand = boss.point(1.1, 3.1, 0.9), v = target.getVelocity(), s = i === 12 ? 0 : 1.5, l = target.location;
    const to = boss.ground({ x: l.x + v.x * 10 + rand(-s, s), y: l.y + 0.5, z: l.z + v.z * 10 + rand(-s, s) }, 3, 12);
    const ticks = Math.round(14 + flat(to, hand) * 0.9), d = lob(hand, { ...to, y: to.y + 0.3 }, ticks);
    fx.circle(boss.dimension, to, 2.3, ticks, { color: GLUT });
    fx.burst(boss.dimension, "flame", hand, { n: 10, radius: 0.3, speed: 1.4 });
    shoot(boss, "glob", hand, d, Math.hypot(d.x, d.y, d.z), glows(boss, 6, 8));
  },
});

/** Ruf der Gesellen: Er stößt den Speer auf das Dach – zwei Brandgebeine treten aus den Flammen (höchstens dreimal). */
const call = attack({
  name: "call", clip: "attack_7", ticks: 30, cooldown: 200, steady: true, weight: boss => ((boss.data.calls ?? 0) < 3 && boss.share < 0.85 && boss.minionCount() < 2 ? 2 : 0),
  tick(boss, target, i) {
    if (i === 4) boss.say("call", 3.5, 1);
    if (i !== 15) return;
    boss.data.calls = (boss.data.calls ?? 0) + 1;
    fx.burst(boss.dimension, "flame", boss.pos, { n: 16, radius: 0.8, speed: 2, lift: 2 });
    for (const side of [-1, 1]) {
      const at = boss.ground(boss.point(side * 3, 0.5, 0.6), 2, 5);
      fx.column(boss.dimension, "flame", at, 0.6, 2.2, { n: 24, up: 2 });
      fx.spatter(boss.dimension, at, 10);
      fx.burst(boss.dimension, "smoke", { ...at, y: at.y + 1 }, { n: 8, radius: 0.4, speed: 0.8, size: 0.5 });
      boss.summon("minecraft:wither_skeleton", at);
    }
  },
});

/** Glutkette: Eine glühende Kette schnellt auf ihr Ziel (hinter Deckung ist man sicher), reißt es heran – dann fällt der Hammer. */
const chain = attack({
  name: "chain", clip: "attack_9", ticks: 50, cooldown: 70, again: false, steady: true, turn: 14, turnRate: 14, weight: (boss, target, d) => (d < 5.5 ? 0 : d < 11 ? 1 : 2),
  tick(boss, target, i, run) {
    const hand = boss.point(0.4, 2.3, 0.9), { dimension } = boss;
    if (i === 2) boss.say("stoke", 2, 1.4);
    if (i < 14) {
      if (i % 2 === 0) fx.ring(dimension, "flame", { ...hand, y: hand.y + 1.3 }, 1.4, { n: 9, spin: 420, a0: i * 40, ticks: 6, size: 0.32 });
      if (i % 4 === 0) fx.line(dimension, "glow", hand, middle(target), { n: 24, color: GLUT, size: 0.09, ticks: 5, spread: 0.02 });
      return;
    }
    if (i === 14) {
      boss.say("throw", 2.5, 0.8);
      if (dist(target.location, boss.pos) < 22 && boss.sees(target)) {
        run.prey = target;
        boss.sound("CHAIN_HIT", 2, 0.7, target.location);
        AFFLICT.burn(target, 2);
      } else {
        const m = middle(target), l = dist(m, hand) || 1, f = 13 / l;
        fx.line(dimension, "flame", hand, { x: hand.x + (m.x - hand.x) * f, y: hand.y + (m.y - hand.y) * f, z: hand.z + (m.z - hand.z) * f }, { n: 36, size: 0.3, ticks: 7, spread: 0.05 });
      }
    }
    const { prey } = run;
    if (prey?.isValid && boss.foes.is(prey) && i < 28) {
      if (i % 2 === 0) {
        fx.line(dimension, "glow", hand, middle(prey, 0.6), { n: 34, color: GLUT, size: 0.24, ticks: 3, spread: 0.04 });
        fx.line(dimension, "flame", hand, middle(prey, 0.6), { n: 8, size: 0.25, ticks: 6, spread: 0.2 });
      }
      const x = boss.pos.x - prey.location.x, z = boss.pos.z - prey.location.z, d = Math.hypot(x, z), pull = Math.min(1.3, 0.35 + d * 0.08);
      if (d > 2.8) {
        drag(prey, { x: x / d * pull, y: Math.max(prey.getVelocity().y, 0.12), z: z / d * pull });
        if (i % 6 === 0) give(prey, "slowness", 20, 2);
      }
    }
    if (i === 20) fx.circle(dimension, boss.ground(boss.pos), 3.6, 8, { color: GLUT });
    if (i !== 28) return;
    hammer(boss, 1.8, 1.1);
    boss.hit(boss.around(boss.pos, 4.2, 3), { damage: glows(boss, 12, 16), push: [0.9, 0.6], afflict: burn(4) });
  },
});

/** Glutfächer: Feuersäulen jagen in fünf (weißglühend sieben) Bahnen über das Dach – zwischen ihnen ist Platz. */
const molten = attack({
  name: "molten", clip: "attack_10", ticks: 58, cooldown: 60, again: false, steady: true, turn: 7, turnRate: 14, weight: when(1, { far: 11 }),
  tick(boss, target, i, run) {
    if (i === 4) boss.say("roar", 2, 1.2);
    if (i === 7) {
      const d = dirTo(boss, target), n = hot(boss) ? 7 : 5, wide = (hot(boss) ? 150 : 110) * RAD;
      run.dirs = Array.from({ length: n }, (_, k) => spin(d, (k / (n - 1) - 0.5) * wide));
      run.hit = new Set();
      const g = boss.ground(boss.pos);
      for (const dir of run.dirs) fx.line(boss.dimension, "glow", { x: g.x + dir.x * 1.6, y: g.y + 0.15, z: g.z + dir.z * 1.6 }, { x: g.x + dir.x * 16, y: g.y + 0.15, z: g.z + dir.z * 16 }, { n: 26, color: GLUT, size: 0.2, ticks: 12, spread: 0.25 });
    }
    if (i === 17) hammer(boss, 2, 0.8);
    const step = (i - 17) / 2;
    if (step < 1 || step > 14 || !Number.isInteger(step)) return;
    if (step % 3 === 1) boss.say("glob", 1.6, 0.7 + step * 0.03);
    if (step % 4 === 0) run.hit.clear();
    for (const dir of run.dirs) {
      const r = 1.6 + step * 1.05, at = boss.ground({ x: boss.pos.x + dir.x * r, y: boss.pos.y, z: boss.pos.z + dir.z * r }, 2, 4);
      fx.stand(boss.dimension, "pillar", at, { width: 1.5, height: 2.6, ticks: 15, color: 0xff8a30, glow: true });
      for (const e of boss.around(at, 1.3, 2.5)) {
        boss.hit([e], { damage: glows(boss, 5, 7), once: run.hit, afflict: burn(5) });
        boss.fling(e, { x: dir.x * 0.35, y: 0.35, z: dir.z * 0.35 });
      }
    }
  },
});

/** Glutrost: Ringsum glühen Felder wie auf einem Schachbrett auf und brechen beim nächsten Hammerschlag auf; dann die dazwischen. */
const CELL = 3;
const grate = attack({
  name: "grate", clip: "attack_11", ticks: 70, cooldown: 120, again: false, steady: true, weight: when(1, { far: 11 }),
  tick(boss, target, i, run) {
    if (i === 4) boss.say("roar", 2.2, 1);
    if (i !== 12 && i !== 32 && i !== 52) return;
    hammer(boss, 2.2, 1.05);
    if (i === 12) {
      const c = { x: Math.floor(boss.pos.x) + 0.5, z: Math.floor(boss.pos.z) + 0.5 }, range = hot(boss) ? 13.5 : 10.5, n = Math.ceil(range / CELL);
      run.cells = [[], []];
      for (let a = -n; a <= n; a++) {
        for (let b = -n; b <= n; b++) {
          const x = c.x + a * CELL, z = c.z + b * CELL;
          if ((!a && !b) || Math.hypot(x - boss.pos.x, z - boss.pos.z) > range) continue;
          const y = boss.ground({ x, y: boss.pos.y, z }, 2, 4).y;
          if (Math.abs(y - boss.pos.y) < 3) run.cells[Math.abs(a + b) % 2].push({ x, y, z });
        }
      }
    }
    const erupt = i === 12 ? [] : run.cells[i === 32 ? 0 : 1], glow = i === 52 ? [] : run.cells[i === 12 ? 0 : 1];
    for (const at of glow) fx.flat(boss.dimension, "fill", at, 0.2, 1.5, 21, { color: 0xff6a10, alpha: 0.85, sink: 0.05 });
    if (!erupt.length) return;
    boss.sound("FIRECHARGE_USE", 2.6, 0.6);
    const hit = new Set();
    for (const at of erupt) {
      fx.stand(boss.dimension, "pillar", at, { width: 2.7, height: 3.4, ticks: 13, color: 0xff7a20, glow: true });
      boss.hit(boss.around(at, 1.8, 2.5), { damage: glows(boss, 7, 9), push: [0, 0.4], once: hit, afflict: burn(4) });
    }
  },
});

/** Esse anfachen: Unter halber Kraft stößt er den Speer ins Dach und wird weißglühend. */
const stoke = attack({
  name: "stoke", clip: "attack_8", ticks: 50, cooldown: 1e6, weight: 0, steady: true,
  tick(boss, target, i) {
    if (i === 4) {
      boss.say("roar", 4, 0.8);
      fx.circle(boss.dimension, boss.ground(boss.pos), 4.6, 14, { color: GLUT });
    }
    if (i !== 18) return;
    boss.say("stoke", 4, 1);
    boss.pose("stoked");
    boss.shake(32, 0.6, 16);
    for (const r of [1.5, 3, 4.5]) fx.ring(boss.dimension, "fire", { ...boss.pos, y: boss.pos.y + 0.2 }, r, { n: 22, up: 3, ticks: 18, size: 0.5 });
    fx.spatter(boss.dimension, { ...boss.pos, y: boss.pos.y + 0.5 }, 30, 1.8);
    boss.hit(boss.around(boss.pos, 5.2, 3), { damage: 6, push: [1, 0.5], afflict: burn(5) });
  },
});

defineBoss("kingdomsatwar:glutschmied", {
  name: "boss.kingdomsatwar.forge", title: "boss.kingdomsatwar.forge.title", bar: "forge", music: "warrior", element: "fire", color: 0xff8a30, voice: "kingdomsatwar:entity.glutschmied",
  reach: 32, leash: 40, tall: 20, phases: [0.5], pause: phased([24, 44], [12, 26]), patience: 600, rest: 4, xp: 400, power: () => 1, tempo: () => 1, even: true,
  stopAt: 3.2, stride: boss => (hot(boss) ? 0.185 : 0.148),
  attacks: [thrust, slam, sparks, globs, call, chain, molten, grate, stoke],
  onPhase: boss => boss.after(2, () => boss.force("stoke")),
  fury: { element: "fire", attacks: ["rain", "waves"] }, sky: SKY.forge,
  /** Feuer und Lava tun ihm nichts. */
  guard: (boss, hit) => (/fire|lava|magma|campfire/i.test(hit.cause) ? void (hit.cancel = true) : hit.amount),
  wake: { radius: 5, height: 5 },

  tick(boss) {
    const { state, age, dimension } = boss;
    if (age % 10 === 0) shine(boss, hot(boss) && boss.attack?.name !== "stoke");
    if (state === "sleep") return forges(boss);
    if (age % (hot(boss) ? 5 : 12) === 0) fx.burst(dimension, "flame", { ...boss.center, y: boss.pos.y + 2.4 }, { n: 2, radius: 0.7, speed: 0.4, lift: 1.4, size: 0.3 });
    if (age % 30 === 0) fx.spatter(dimension, { ...boss.center, y: boss.pos.y + 2.4 }, 2);
    if (state !== "fight") return;
    // weißglühend: Wer ihm zu nahe kommt, verbrennt
    if (hot(boss) && age % 20 === 0) {
      fx.ring(dimension, "flame", { ...boss.pos, y: boss.pos.y + 0.3 }, 3, { n: 16, up: 0.8, ticks: 14, size: 0.3 });
      boss.hit(boss.around(boss.pos, 3.4, 2.5), { damage: 2, cause: "fireTick", afflict: burn(2) });
    }
    // Vom Dach gestürzt: Er kehrt in einer Flammensäule zurück
    if (age % 10 === 0 && boss.home && (flat(boss.pos, boss.home) > ROOF || boss.pos.y < boss.home.y - 3.5)) returnTo(boss, boss.home);
  },
  comeBack: boss => returnTo(boss, boss.home),
  onReset: boss => (boss.pose("stoked", false), boss.data.calls = 0),

  // Er richtet sich auf, nimmt den Speer vom Amboss, reckt Hammer und Speer empor und brüllt
  awaken: {
    ticks: 60,
    start: boss => boss.gesture("attack_2"),
    tick(boss, i) {
      if (i === 4) boss.say("ambient", 3, 0.7);
      if (i === 34) {
        boss.say("thrust", 2, 0.7);
        boss.data.tookSpear?.();
      }
      if (i > 38) {
        const near = boss.foes.all()[0];
        if (near) boss.turnTo(near.location, 10);
      }
      if (i !== 46) return;
      boss.say("roar", 4, 1);
      boss.shake(48, 0.6, 24);
      fx.burst(boss.dimension, "flame", { ...boss.pos, y: boss.pos.y + 3.4 }, { n: 50, radius: 0.8, speed: 3, lift: 2 });
      fx.spatter(boss.dimension, boss.center, 20, 1);
    },
  },
  slumber: { ticks: 30 },
  death: {
    ticks: 60,
    tick(boss, i) {
      const { dimension, center } = boss;
      if (i === 1) {
        boss.say("death", 4, 1);
        fx.burst(dimension, "flame", center, { n: 70, radius: 1.2, speed: 4, lift: 1 });
        fx.spatter(dimension, center, 40, 1.3);
      }
      if (i % 4 === 0) fx.burst(dimension, i % 8 ? "smoke" : "flame", center, { n: 10, radius: 0.7, speed: 0.9, lift: 1.2, size: 0.5, ticks: 24 });
      if (i === 30) boss.sound("FIRE_EXTINGUISH", 3, 0.5);
      if (i === 58) {
        boss.sound("BASALT_BREAK", 3, 0.5);
        fx.burst(dimension, "dust", center, { n: 60, radius: 0.9, speed: 4, color: 0x5a5450 });
        fx.burst(dimension, "smoke", center, { n: 30, radius: 0.8, speed: 1.6, size: 0.7, ticks: 30 });
        fx.spatter(dimension, center, 24, 0.9);
      }
    },
  },
});

/** Er kniet am Amboss und schmiedet: Hammerschläge mit Funkenregen, dann und wann zischt das Werkstück. */
function forges(boss) {
  const { age, dimension } = boss;
  if (age % (BEAT * 4) === 1) boss.gesture("attack_1");
  if (age % 4 || !dimension.getPlayers({ location: boss.pos, maxDistance: 48 }).length) return;
  const beat = age % BEAT, top = boss.data.anvil ?? boss.point(0, 1, 2);
  if (beat >= 13 && beat < 17) {
    boss.sound("kingdomsatwar:entity.glutschmied.clang", 1.8, rand(0.92, 1.08), top);
    fx.burst(dimension, "spark", top, { n: 10, radius: 0.2, speed: 3, lift: 3, size: 0.25, color: 0xffb050 });
    fx.spatter(dimension, top, 4, 0.25);
  }
  if (age % (BEAT * 5) < 4) {
    boss.sound("LAVA_EXTINGUISH", 0.6, 1.4, top);
    fx.burst(dimension, "smoke", top, { n: 5, radius: 0.2, speed: 0.5, lift: 0.8 });
  }
}

function returnTo(boss, home) {
  const burst = () => {
    fx.column(boss.dimension, "fire", boss.pos, 0.9, 4, { n: 40, up: 3 });
    fx.burst(boss.dimension, "smoke", boss.center, { n: 14, radius: 0.7, speed: 1 });
  };
  burst();
  if (boss.attack) boss.endAttack();
  boss.place(home);
  burst();
  boss.say("stoke", 2.5, 1.3);
}
