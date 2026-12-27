// Terragon, der Bergbrecher: gräbt sich ein, statt zu fliegen, und taucht unter seinen Gegnern wieder auf. Sehr viel Leben, schwerer Panzer, langsam.
import { BlockPermutation } from "@minecraft/server";
import { attack, defineBoss, eruption, fx, give, placeFor, row, shockwave, shoot, spin, unit, when } from "../core/index.js";
import { flat, rand, randInt } from "../../core/vec.js";
import { bite, breathOf, claw, dragon, fallen, novaOf, openMound, roar, tail } from "./common.js";

const blind = e => give(e, "blindness", 50, 0) && give(e, "slowness", 50, 1);
const STEP = "kingdomsatwar:entity.dragon.step", AMBER = 0xe8a440;
const ROCK = "minecraft:dripstone_block", TIP = "minecraft:pointed_dripstone";
const crumble = (boss, at, n = 14, more) => fx.burst(boss.dimension, "dust", at, { n, radius: 0.7, speed: 4, size: 0.5, lift: -6, ...more });

/** Eine Felsnadel, die nach `ticks` wieder zerbröselt (die Spitze zuerst) – nur wo die ganze Säule frei ist, sonst verlöre eine ältere ihren Halt. */
function needle(boss, p, tall, ticks) {
  const { dimension } = boss, at = y => ({ x: p.x, y: p.y + y + 0.1, z: p.z });
  if (dimension.getBlock(at(-0.6))?.typeId === TIP) return false;
  for (let y = 0; y < tall; y++) {
    const rock = y < tall - 2;
    if (!placeFor(dimension, at(y), rock ? ROCK : TIP, ticks - y * 8, rock ? undefined : { dripstone_thickness: y === tall - 1 ? "tip" : "frustum", hanging: false })) return y > 0;
  }
  return true;
}

/** Felsbrocken: im hohen Bogen, einer nach dem anderen. */
const boulders = attack({
  name: "boulder_throw", clip: "volley", ticks: 56, cooldown: 130, turn: 56, weight: when(6, { near: 10, otherwise: 1 }),
  tick(boss, target, t) {
    if (t < 16 && t % 6 === 0) crumble(boss, boss.ground(boss.point(0, 0, 6)), 16);
    if (t < 16 || (t - 16) % 12 || t > 40) return;
    const from = boss.mouth, v = target.getVelocity(), l = target.location;
    const to = { x: l.x + v.x * 12 + rand(-1.5, 1.5) - from.x, y: l.y - from.y, z: l.z + v.z * 12 + rand(-1.5, 1.5) - from.z };
    const far = Math.max(1, Math.hypot(to.x, to.z)), time = far / 1.1;
    const throwing = { x: to.x / time, y: (to.y + 0.025 * time * time) / time, z: to.z / time };
    shoot(boss, "boulder", from, throwing, Math.hypot(throwing.x, throwing.y, throwing.z), 12);
    boss.sound("STONE_BREAK", 3, 0.4, from);
    boss.say("hurt", 1.6, 1.15);
  },
});

/** Erdbeben: eine weite Stoßwelle, Risse laufen sternförmig hinaus, danach prasseln Steine auf seine Gegner. */
const quake = attack({
  name: "quake", clip: "stomp", ticks: 60, cooldown: 190, weight: (boss, target, d) => (boss.around(boss.pos, 14, 5).length >= 2 ? 7 : d < 12 ? 4 : 0),
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === 7) fx.circle(dimension, boss.ground(boss.pos), 14, 13, { color: boss.color });
    if (t === 20) {
      run.c = { ...boss.pos };
      boss.sound("GENERIC_EXPLODE", 5, 0.4);
      boss.sound(STEP, 5, 0.3);
      boss.shake(70, 1.1, 25);
      shockwave(boss, run.c, 14, 12, { launch: 1, dust: "dust" });
      run.rocks = boss.around(run.c, 40, 12).map(e => ({ ...e.location }));
    }
    if (t > 20 && t < 32 && t % 2 === 0) {
      for (let k = 0; k < 8; k++) {
        const a = k * Math.PI / 4 + 0.3, r = (t - 20) * 1.4, at = boss.ground({ x: run.c.x + Math.cos(a) * r, y: run.c.y, z: run.c.z + Math.sin(a) * r }, 3, 6);
        fx.flat(dimension, "cracks", at, 0.8, 1.5, 40, { color: AMBER, angle: Math.random() * 360, alpha: 0.7 });
      }
    }
    if (t < 28 || t > 52 || t % 4) return;
    for (const p of run.rocks) {
      if (Math.random() > 0.6) continue;
      const spot = boss.ground({ x: p.x + rand(-3, 3), y: p.y, z: p.z + rand(-3, 3) }, 4, 8);
      fx.circle(dimension, spot, 2.2, 22, { color: boss.color });
      shoot(boss, "boulder", { ...spot, y: spot.y + 20 }, { x: 0, y: -1, z: 0 }, 0.6, 8.4);
    }
  },
});

/** Stalagmitenreihe: Er schlägt mit dem Schädel auf, und spitze Tropfsteine schießen auf das Ziel zu aus der Erde (ab der zweiten Phase drei Reihen). */
const stalagmites = row({
  name: "stalagmite_row", first: 13, spot: [0, 0, 6], length: 31, damage: 11, up: 1.1, cooldown: 160, angles: boss => (boss.phase >= 2 ? [0, 22, -22] : [0]), sound: ["GENERIC_EXPLODE", 3, 0.45], quake: 0.6, weight: when(6, { near: 6, far: 32, angle: 50 }),
  show(boss, p, i) {
    if (!needle(boss, p, 2 + randInt(0, 2), 100) || i % 2) return;
    crumble(boss, { ...p, y: p.y + 1 }, 8);
    boss.sound("POINTED_DRIPSTONE_LAND", 2, 0.6, p);
  },
});

/** Eingraben: unverwundbar wühlt er sich als Erdwelle zum Ziel, dann glüht ein Kreis, und er bricht darunter hervor. */
const DIG = 28, TRAVEL = 90, WARN = 18, RISE = 10, DEEP = 8;
const burrow = attack({
  name: "burrow", clip: "special_1", ticks: DIG + TRAVEL + WARN + RISE + 30, cooldown: 340, steady: true, holds: false, away: true, weight: when(6, { near: 12, otherwise: 2 }),
  start(boss, target, run) {
    run.stage = run.i = 0;
    run.at = { ...boss.pos };
    boss.data.burrowed = true;
    boss.setMode("ghost");
  },
  tick(boss, target, t, run) {
    const { dimension } = boss, next = () => (run.stage++, (run.i = 0));
    run.i++;
    boss.vel = { x: 0, y: 0, z: 0 };
    if (run.stage === 0) {
      boss.glide({ x: run.at.x, y: run.at.y - DEEP * run.i / DIG, z: run.at.z });
      if (run.i % 3 === 0) crumble(boss, { ...run.at, y: run.at.y + 0.6 }, 22, { radius: 3 });
      if (run.i === 2) boss.say("roar", 5, 1.05);
      if (run.i % 5 === 0) {
        boss.sound("GRAVEL_BREAK", 3, 0.5, run.at);
        boss.sound("ROOTED_DIRT_BREAK", 3, 0.4, run.at);
        boss.shake(40, 0.35, 6);
      }
      if (run.i >= DIG) next();
    } else if (run.stage === 1) {
      const l = target.location, x = l.x - run.at.x, z = l.z - run.at.z, d = Math.hypot(x, z);
      if (d > 0.5) {
        const f = Math.min(0.55, d) / d;
        run.at = boss.ground(boss.inside({ x: run.at.x + x * f, y: run.at.y, z: run.at.z + z * f }, boss.reach - 3), 3, 8);
        boss.turnTo(l, 8);
      }
      boss.glide({ x: run.at.x, y: run.at.y - DEEP, z: run.at.z });
      if (run.i % 2 === 0) crumble(boss, { ...run.at, y: run.at.y + 0.3 }, 12, { radius: 1.6, speed: 3 });
      if (run.i % 6 === 0) {
        boss.sound("GRAVEL_STEP", 3, 0.4, run.at);
        boss.shake(20, 0.25, 6);
      }
      if (d < 2 || run.i >= TRAVEL) {
        fx.circle(dimension, run.at, 5.5, WARN, { color: boss.color, sprite: "dust" });
        next();
      }
    } else if (run.stage === 2) {
      boss.glide({ x: run.at.x, y: run.at.y - DEEP, z: run.at.z });
      if (run.i % 4 === 0) boss.sound("STONE_BREAK", 2.5, 0.5, run.at);
      if (run.i >= WARN) next();
    } else if (run.stage === 3) {
      boss.glide({ x: run.at.x, y: run.at.y - DEEP + DEEP * Math.min(1, run.i / RISE), z: run.at.z });
      if (run.i === 1) {
        boss.sound("GENERIC_EXPLODE", 5, 0.5, run.at);
        boss.say("roar", 6, 1.05);
        boss.shake(50, 1, 18);
        fx.blast(dimension, { ...run.at, y: run.at.y + 1 }, true);
        crumble(boss, { ...run.at, y: run.at.y + 1 }, 70, { radius: 3, speed: 9, size: 0.7 });
        boss.hit(boss.around(run.at, 5.5, 4), { damage: 14, push: [0.8, 1.4], from: run.at });
      }
      if (run.i < RISE) return;
      boss.data.burrowed = false;
      boss.place(run.at);
      boss.setMode("ground");
      next();
    } else if (run.i > 20) boss.endAttack();
  },
  stop(boss, run) {
    boss.data.burrowed = false;
    if (boss.mode === "ground") return;
    boss.place(run.at);                                            // nie unter der Erde stecken bleiben
    boss.setMode("ground");
  },
});

/** Kristallpanzer: Zehn Sekunden lang prallen sieben von zehn Teilen allen Schadens ab, dann zerspringt er in Splitter. */
function shatter(boss) {
  const c = boss.point(0, 3.5, 0);
  boss.armor(false);
  boss.sound("AMETHYST_CLUSTER_BREAK", 5, 0.5, c);
  boss.sound("GLASS_BREAK", 4, 0.5, c);
  fx.burst(boss.dimension, "star", c, { n: 80, radius: 3, speed: 9, size: 0.45, color: AMBER, ticks: 24 });
  boss.hit(boss.around(boss.pos, 9, 6), { damage: 10, push: [1.2, 0.4] });
}
const crystals = attack({
  name: "crystal_armor", clip: "special_2", ticks: 50, cooldown: 620, phase: 2, weight: boss => (boss.share < 0.7 && !boss.armored ? 6 : 0),
  tick(boss, target, t) {
    const back = boss.point(0, 5, 0);
    if (t === 4) {
      boss.say("roar", 6, 1.03);
      boss.sound("AMETHYST_BLOCK_RESONATE", 4, 0.5, back);
    }
    if (t < 40 && t % 4 === 0) {
      fx.burst(boss.dimension, "star", back, { n: 10, radius: 3.2, speed: 0.8, color: AMBER, size: 0.4 });
      const side = rand(-3, 3), at = boss.point(side, 3.6, rand(-3, 3));
      fx.stand(boss.dimension, "crystal", at, { width: 1.6, height: 2, ticks: 240 - t, color: AMBER });
    }
    if (t % 8 === 0 && t < 40) boss.sound("AMETHYST_CLUSTER_PLACE", 3, 0.5 + t * 0.01, back);
    if (t !== 36) return;
    boss.armor(true);
    boss.during(200, i => {
      if (i % 6 === 0) fx.burst(boss.dimension, "star", boss.point(rand(-3, 3), 5, rand(-3, 3)), { n: 3, radius: 0.6, speed: 0.6, color: AMBER });
    }, () => boss.valid && boss.armored && shatter(boss));
  },
});

/** Felslawine: Drei bis fünf Brocken brechen vor ihm aus dem Boden und rollen schnurgerade auf seine Gegner zu – zur Seite springen. */
const avalanche = attack({
  name: "rolling_boulders", clip: "tail_sweep", ticks: 46, cooldown: 300, turn: 14, weight: when(6, { near: 6, otherwise: 2 }),
  tick(boss, target, t, run) {
    const n = 2 + boss.phase;
    if (t === 16) {
      boss.sound("GENERIC_EXPLODE", 4, 0.45);
      boss.say("roar", 4, 1.1);
      boss.shake(50, 0.5, 18);
      const foes = boss.foes.all();
      run.list = Array.from({ length: n }, (_, i) => {
        const side = i - (n - 1) / 2, at = boss.ground(boss.point(side * 3.4, 0, 7)), e = foes[i];
        crumble(boss, { ...at, y: at.y + 0.8 }, 30, { radius: 1 });
        const d = e ? unit({ x: e.location.x - at.x, y: 0, z: e.location.z - at.z }, boss.forward) : spin(boss.forward, side * 0.32);
        fx.line(boss.dimension, "glow", { ...at, y: at.y + 0.15 }, { x: at.x + d.x * 22, y: at.y + 0.15, z: at.z + d.z * 22 }, { n: 24, color: boss.color, size: 0.18, ticks: 18 });
        return { at, d };
      });
    }
    if (t < 22 || (t - 22) % 3 || !run.list?.[(t - 22) / 3]) return;
    const { at, d } = run.list[(t - 22) / 3];
    shoot(boss, "rolling", { ...at, y: at.y + 0.05 }, d, 0.5, 16);
    boss.sound("STONE_BREAK", 3, 0.5, at);
    boss.sound("GRINDSTONE_USE", 2, 0.4, at);
  },
});

/** Erdspalter: Ein Riss läuft im Zickzack auf das Ziel zu, kurz hinter der Spitze schießen Felsnadeln empor (in der letzten Phase zwei Risse daneben). */
const IMPACT = 18, LENGTH = 30, DELAY = 7;
const splitter = attack({
  name: "earthsplitter", clip: "erupt", ticks: IMPACT + LENGTH + DELAY + 14, cooldown: 280, turn: IMPACT - 6, weight: when(7, { near: 5, far: LENGTH + 4, angle: 50, otherwise: 2 }),
  start(boss, target, run) {
    run.hit = new Set();
    run.cracks = (boss.phase >= 3 ? [0, 0.35, -0.35] : [0]).map(turn => ({ turn, points: [] }));
  },
  tick(boss, target, t, run) {
    const { dimension, pos } = boss, step = t - IMPACT;
    if (step === -6) {                                                // er holt aus: Hier entlang wird es reißen
      run.aim = Math.atan2(target.location.z - pos.z, target.location.x - pos.x);
      for (const { turn } of run.cracks) {
        const on = r => boss.ground({ x: pos.x + Math.cos(run.aim + turn) * r, y: pos.y, z: pos.z + Math.sin(run.aim + turn) * r }, 3, 6);
        fx.lane(dimension, on(4), on(4 + LENGTH), 1.4, 24, { color: AMBER });
      }
    }
    if (step === 0) {
      boss.sound("GENERIC_EXPLODE", 4, 0.4);
      boss.shake(60, 0.7, 20);
      crumble(boss, boss.ground(boss.point(0, 0, 5)), 30, { radius: 3 });
    }
    if (step > 0 && step <= LENGTH) {
      for (const { turn, points } of run.cracks) {
        const a = run.aim + turn, zig = (step % 4 < 2 ? 1 : -1) * 0.6, r = 4 + step;
        const p = boss.ground({ x: pos.x + Math.cos(a) * r - Math.sin(a) * zig, y: points.at(-1)?.y ?? pos.y, z: pos.z + Math.sin(a) * r + Math.cos(a) * zig }, 3, 6);
        if (flat(p, boss.arena) > boss.reach) continue;
        points.push(p);
        fx.flat(dimension, "cracks", p, 0.8, 1.2, 30, { color: AMBER, angle: Math.random() * 360 });
        if (step % 2 === 0) crumble(boss, { ...p, y: p.y + 0.2 }, 6, { radius: 0.3, speed: 2.4 });
      }
      if (step % 3 === 0) boss.sound("STONE_BREAK", 3, 0.5, run.cracks[0].points.at(-1) ?? pos);
    }
    const i = step - DELAY - 1;
    if (i < 0) return;
    for (const { points } of run.cracks) {
      const p = points[i];
      if (!p) continue;
      fx.stand(dimension, "spike", p, { width: 1.5, height: 3, ticks: 12, rise: 0.08 });
      const foes = boss.around(p, 1.6, 3);
      if (!foes.length) needle(boss, p, i % 3 ? 2 : 1, 46 + (i % 4) * 3);     // echte Nadeln – nicht dort, wo jemand steht
      boss.hit(foes, { damage: 14, once: run.hit, push: [0, 1.05], from: p });
      if (i % 3 === 0) boss.sound("POINTED_DRIPSTONE_LAND", 3, 0.6, p);
    }
  },
});

/** Steinfäuste: Unter jedem Gegner glimmt ein Kreis (dorthin, wohin er läuft), dann schlägt eine Faust aus Stein empor. */
const fists = eruption({
  name: "stone_fists", first: 14, waves: boss => (boss.phase >= 2 ? 3 : 2), gap: 24, warn: 18, radius: 2.9, tall: 3, extra: 0, lead: 9, most: 4, range: 66, damage: 14, up: 1.2, cooldown: 280, where: "any", quake: 0.4,
  weight: when(7, { near: 5, otherwise: 3 }), afflict: e => give(e, "nausea", 60, 0),
  show(boss, spot) {
    fx.stand(boss.dimension, "fist", spot, { width: 3.4, height: 4.4, ticks: 30, rise: 0.12 });
    crumble(boss, { ...spot, y: spot.y + 0.5 }, 20, { radius: 1.2 });
    boss.sound("GENERIC_EXPLODE", 3, 0.55, spot);
    boss.sound("ANVIL_LAND", 1.6, 0.45, spot);
  },
});

/** Er wird selbst zum Berg: Ein Hügel aus Stein mit Bernstein bleibt, wo er fiel. */
function mountain(boss) {
  const { dimension } = boss, base = boss.ground(boss.pos), x = Math.floor(base.x), y = Math.floor(base.y + 0.1), z = Math.floor(base.z);
  const stones = ["kingdomsatwar:rift_stone", "kingdomsatwar:shale", "kingdomsatwar:shale", "minecraft:cobblestone", "minecraft:cobblestone"];
  for (let a = -4; a <= 4; a++) {
    for (let c = -4; c <= 4; c++) {
      const r = Math.hypot(a, c), tall = r > 4.2 ? 0 : Math.round(2.5 * (1 - r / 4.5) + Math.random() * 0.8);
      for (let h = 0; h <= tall && tall; h++) {
        const block = dimension.getBlock({ x: x + a, y: y + h, z: z + c });
        if (!block || !(block.isAir || block.typeId.endsWith("grass"))) continue;
        if (h < tall) block.setPermutation(BlockPermutation.resolve(stones[randInt(0, stones.length - 1)]));
        else if (Math.random() < 0.25) block.setPermutation(BlockPermutation.resolve("kingdomsatwar:amber_cluster"));
      }
    }
  }
}

const OPEN = 84;
defineBoss("kingdomsatwar:earth_dragon_boss", dragon("earth", {
  flies: null, afflict: blind,
  attacks: [
    bite(22, 12), claw(17), tail(18), roar(22), breathOf("earth", 4, 18, { mist: "smoke", afflict: blind, inhale: ["GRAVEL_BREAK", 3, 0.5] }), boulders, quake, stalagmites, burrow, crystals, novaOf("earth", 12, 22, { afflict: blind }), avalanche, splitter, fists,
  ],
  signature: (boss, phase) => (phase >= 3 ? "stalagmite_row" : "quake"),
  fury: { element: "earth", attacks: ["waves", "lines"] },
  guard(boss, hit) {
    if (boss.data.burrowed) return 0;
    if (!boss.armored) return undefined;
    if (Math.random() < 0.34) boss.after(1, () => boss.sound("AMETHYST_BLOCK_HIT", 2, 0.6));
    return hit.amount * 0.3;
  },

  // Die Schlucht bebt, dann bricht der Fels über ihm auf
  awaken: {
    ticks: 180,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y - 9, z: boss.home.z });
      boss.gesture("state_awakening");
    },
    tick(boss, t) {
      const { dimension, home } = boss;
      const deep = t < OPEN ? 9 - 3 * Math.min(1, Math.max(0, (t - 20) / 60)) : 6 * (1 - Math.min(1, (t - OPEN) / 16)) ** 3;
      boss.glide({ x: home.x, y: home.y - deep, z: home.z });
      if (t < OPEN) {
        if (t % 4 === 0) {
          const a = rand(0, 2 * Math.PI), r = rand(0, 6 + t * 0.25);
          crumble(boss, boss.ground({ x: home.x + Math.cos(a) * r, y: home.y + 4, z: home.z + Math.sin(a) * r }, 6, 10), 8, { speed: 2.5 });
          fx.burst(dimension, "dust", { x: home.x + rand(-20, 20), y: home.y + rand(6, 16), z: home.z + rand(-20, 20) }, { n: 6, radius: 2, speed: 0.5, lift: -3, ticks: 40 });
        }
        if (t % 10 === 0) {
          boss.sound("GRAVEL_BREAK", 3, 0.3, home);
          boss.sound("GENERIC_EXPLODE", 1.5, 0.3, home);
          boss.shake(60, 0.2 + t / 200, 10);
        }
        if (t === 30) boss.sound(`${boss.def.voice}.ambient`, 5, 0.95, home);
        return;
      }
      if (t === OPEN) {
        openMound(boss, 6.5, 9, { floor: undefined, sparks: ["dust", "smoke"] });
        for (const noise of [["GENERIC_EXPLODE", 6, 0.4], ["STONE_BREAK", 6, 0.3], ["ANCIENT_DEBRIS_BREAK", 5, 0.4]]) boss.sound(...noise, home);
        crumble(boss, { ...home, y: home.y + 3 }, 90, { radius: 5, speed: 10, size: 0.8, ticks: 28 });
        fx.blast(dimension, { ...home, y: home.y + 2 }, true);
        boss.shake(90, 1.2, 30);
        boss.hit(boss.around(home, 12, 6), { push: [1.6, 0.8], from: home });
      }
      if (t < 135) {
        if (t % 4 === 0) crumble(boss, { ...boss.pos, y: boss.pos.y + 4 }, 14, { radius: 3.2, speed: 1.5 });
      } else if (t === 138) {
        boss.say("roar", 8, 0.92);
        boss.shake(90, 1, 35);
        fx.burst(dimension, "dust", { ...boss.pos, y: boss.pos.y + 3 }, { n: 70, radius: 5, speed: 5, ticks: 28 });
      } else if (t % 5 === 0) {
        const a = rand(0, 2 * Math.PI), r = rand(18, 32);
        crumble(boss, { x: home.x + Math.cos(a) * r, y: home.y + rand(10, 18), z: home.z + Math.sin(a) * r }, 12, { speed: 1.5, lift: -12, ticks: 30 });
      }
    },
  },
  // Er gräbt sich wieder ein
  slumber: {
    ticks: 60,
    tick(boss, t) {
      if (t === 1) boss.setMode("ghost");
      boss.vel = { x: 0, y: -0.16, z: 0 };
      if (t % 4 === 0) crumble(boss, boss.ground({ ...boss.pos, y: boss.home?.y ?? boss.pos.y }, 3, 8), 20, { radius: 3 });
      if (t % 8 === 0) boss.sound("GRAVEL_BREAK", 3, 0.4);
    },
  },
  death: fallen({
    sparks: "dust", mist: "dust", crack: ["STONE_BREAK", 2.5, 0.5], last: [["GENERIC_EXPLODE", 6, 0.5], ["TOTEM_USE", 3, 0.5]], glow: AMBER,
    tick(boss, t) {
      if (t >= 60 && t < 140 && t % 8 === 0) boss.sound("DRIPSTONE_BLOCK_BREAK", 2, 0.5);
      if (t === 160) mountain(boss);
    },
  }),
}));
