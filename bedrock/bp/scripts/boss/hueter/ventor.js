// Ventor, der Gladiator der Winde: Er steigt aus dem Siegel der Arena, sobald alle Käfige bezwungen sind. Netz und Dreizack, Böen, die einen gegen die Mauer
// werfen, Wirbel, die einen in die Höhe reißen, und der Sturzflug auf einen Kreis im Sand. Ist er in Rage, fegt der Sturm der Arena alle auf eine Seite –
// geduckt hält man stand. Zahlen und Ablauf wie in Java (VentorEntity, WindVortexEntity, GladiatorNetEntity).
import { alive } from "../../core/combat.js";
import { particle } from "../../core/fx.js";
import { snare } from "../../items/shots.js";
import { attack, clear, defineShot, fx, placeFor, shoot, spin, stands, toward } from "../core/index.js";
import { SKY } from "../welten/common.js";
import { guardian, pace } from "./guardian.js";
import { flat, footing, ill, isPlayer, middle, play, rand, sparks } from "./tools.js";

const WIND = 0x62dbe8, BRONZE = 0xd7b25e, ARENA = 22, NET = "kingdomsatwar:gladiator_net";
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.ventor.${kind}`, volume, pitch];
const CLOUD = { sprite: "cloud", color: 0xe6ffff }, GUST = { sprite: "gust", color: 0xe6ffff }, DUST = { sprite: "dust" };
const wild = boss => boss.phase > 1;
const hand = (boss, right, up) => boss.point(right ? -0.9 : 0.9, up, 0.5);
const armed = boss => boss.age >= (boss.data.lost ?? 0);
const netted = boss => boss.age >= (boss.data.cast ?? 0);
/** Ein Ring kleiner Böen; `burst`: Dazu bricht in der Mitte der Windstoß los, den die Windkugel des Spiels hinterlässt (GUST_EMITTER_SMALL, am Ende LARGE). */
function gustRing(boss, at, radius, n = 24, burst) {
  fx.ring(boss.dimension, "gust", { ...at, y: at.y + 0.3 }, radius * 0.4, { n, grow: radius * 4, ticks: 11, size: 0.42, color: 0xe6ffff });
  if (burst) particle(boss.dimension, `gust_emitter_${burst}`, { ...at, y: at.y + 0.4 });
}
/** Kleine Böen an einer Stelle (SMALL_GUST). */
const puffs = (boss, at, n = 3, radius = 0.4) => sparks(boss, GUST, at, { n, radius, speed: 0.3, size: 0.34, ticks: 13 });

/** Hängt jemand in einem Netz? */
function tangled(e) {
  try {
    const l = e.location;
    return [0.2, 1.5].some(y => e.dimension.getBlock({ x: l.x, y: l.y + y, z: l.z })?.typeId === NET);
  } catch {
    return false;
  }
}
/** Geschleudert: Prallt er in der nächsten Sekunde gegen eine Mauer, tut das noch einmal weh. */
function hurlBack(boss, e, dir, power, up) {
  boss.fling(e, { x: dir.x * power, y: up, z: dir.z * power });
  boss.during(20, i => {
    if (!alive(e)) return false;
    if (i < 2) return true;
    const m = middle(e);
    if (clear(boss.dimension, m, { x: m.x + dir.x * 0.85, y: m.y, z: m.z + dir.z * 0.85 })) return true;
    boss.hurt(e, 6, "flyIntoWall");
    play(boss, say("slam", 2), m);
    sparks(boss, DUST, m, { n: 18, radius: 0.4, speed: 4 });
    return false;
  });
}

defineShot("gladiatornetz", {
  entity: NET, size: 0.6, radius: 0.8, falls: 0.035, direct: true, push: 0, trail: undefined, sound: ["kingdomsatwar:item.gladiator_net.snare", 1.2, 1.1], burst() {},
  after(e, shot) {
    shot.caught = true;
    snare(e, 70);
    shot.boss.data.followUp = e.id;
  },
});
defineShot("sturmdreizack", {
  entity: "kingdomsatwar:storm_trident", size: 0.6, radius: 2.4, trail: "cloud", push: 0.8, sound: ["kingdomsatwar:item.storm_trident.burst", 2, 1],
  burst({ boss }, at) {
    gustRing(boss, at, 2.6, 24, "small");
    puffs(boss, { ...at, y: at.y + 0.4 }, 10, 0.9);
  },
});
defineShot("windladung", { entity: "minecraft:wind_charge_projectile", size: 0.5, radius: 1.4, push: 1.2, trail: undefined, burst: ({ boss }, at) => gustRing(boss, at, 2, 14) });

// ------------------------------------------------------------------------------------------------------------ Windwirbel
const vortices = boss => [...boss.minions].map(id => boss.known(id)).filter(e => e?.typeId === "kingdomsatwar:wind_vortex");
/** Er zieht zehn Sekunden lang durch den Sand, dem Nächsten nach: Wen er fasst, den dreht er in die Höhe und wirft ihn oben hinaus. */
function vortex(boss, at) {
  const e = boss.summon("kingdomsatwar:wind_vortex", at);
  if (!e) return;
  const { dimension } = boss, phase = rand(0, 6), thrown = new Map();
  let v = { x: 0, z: 0 };
  boss.during(200, i => {
    if (!e.isValid || !boss.fighting) return false;
    const l = e.location, foes = boss.foes.all();
    if (i % 2 === 0) {
      const near = foes.filter(isPlayer).sort((a, b) => flat(a.location, l) - flat(b.location, l))[0];
      let steer = { x: 0, z: 0 };
      if (near && flat(near.location, l) < 18) {
        const d = toward(l, near.location), w = Math.sin(i * 0.09 + phase) * 0.05;
        steer = { x: d.x * 0.075 - d.z * w, z: d.z * 0.075 + d.x * w };
      }
      v = { x: v.x * 0.36 + steer.x * 1.6, z: v.z * 0.36 + steer.z * 1.6 };
      const now = e.getVelocity();
      e.applyImpulse({ x: v.x - now.x, y: 0, z: v.z - now.z });
    }
    if (i % 30 === 1) play(boss, ["kingdomsatwar:entity.wind_vortex.howl", 1.4, rand(0.9, 1.1)], l);
    if (i % 6 === 0) fx.helix(dimension, "cloud", l, { height: 3.4, r0: 0.5, r1: 2, turns: 1.4, spin: 520, angle: i, n: 22, ticks: 8, size: 0.32, color: 0xe6ffff });
    for (const foe of foes) {
      const p = foe.location, d = flat(p, l), high = p.y - l.y;
      if (d > 2.2 || high < -0.5 || high > 4.2 || i - (thrown.get(foe.id) ?? -99) < 30) continue;
      const inward = d < 0.01 ? { x: 0, z: 0 } : { x: (l.x - p.x) / d, z: (l.z - p.z) / d }, round = { x: -inward.z, z: inward.x }, now = foe.getVelocity();
      if (high > 3.2) {
        thrown.set(foe.id, i);
        boss.fling(foe, { x: (round.x * 0.6 - inward.x) * 0.86 - now.x, y: 0.45 - now.y, z: (round.z * 0.6 - inward.z) * 0.86 - now.z });
        continue;
      }
      boss.fling(foe, { x: inward.x * 0.12 + round.x * 0.18 - now.x * 0.3, y: Math.max(0, 0.32 - now.y), z: inward.z * 0.12 + round.z * 0.18 - now.z * 0.3 });
      if (i % 20 === 10) boss.hit([foe], { damage: 2 });
    }
    return true;
  }, () => {
    boss.minions.delete(e.id);
    if (!e.isValid) return;
    fx.burst(dimension, "cloud", { ...e.location, y: e.location.y + 1.4 }, { n: 30, radius: 1, speed: 3, color: 0xe6ffff });
    e.remove();
  });
}

/** Der Sturm der Arena: Alle acht Sekunden fegt er alle auf eine Seite; anderthalb Sekunden vorher treibt schon der Sand. */
function storm(boss) {
  const { data, dimension } = boss, c = boss.arena, t = (data.storm = (data.storm ?? 0) + 1) % 160;
  if (t === 130) {
    const a = rand(0, Math.PI * 2);
    data.wind = { x: Math.cos(a), z: Math.sin(a) };
    play(boss, say("storm", 3, 0.9), c);
  }
  const { wind } = data;
  if (!wind) return;
  if (t > 130 && t % 6 === 0) {
    for (let i = 0; i < 3; i++) {
      const off = rand(-11, 11), along = rand(-11, 4), from = { x: c.x - wind.z * off + wind.x * along, y: c.y + rand(0.6, 2.6), z: c.z + wind.x * off + wind.z * along };
      fx.line(dimension, "cloud", from, { x: from.x + wind.x * 7, y: from.y, z: from.z + wind.z * 7 }, { n: 16, color: 0xe0d8b8, size: 0.24, ticks: 8, spread: 0.2 });
    }
  }
  if (t) return;
  play(boss, say("gust", 3, 0.7), c);
  for (const e of boss.around(c, ARENA, 10)) {
    const power = e.isSneaking ? 0.7 : 1.4;
    boss.fling(e, { x: wind.x * power, y: 0.35, z: wind.z * power });
    puffs(boss, middle(e));
  }
  data.wind = undefined;
}

/** Je nachdem, wie weit das Ziel ist – und hängt es im Netz, kommt der Dreizack. */
const pick = (near, middle, far, ready = () => true, spear = 0) => (boss, target, d) => {
  if (armed(boss) && tangled(target)) return spear && (d < 6) === (spear === 1) ? 100 : 0;
  return ready(boss) ? (d < 4.6 ? near : d < 11 ? middle : far) : 0;
};

guardian("ventor", {
  color: WIND, element: "wind", music: "warrior", xp: 450, arena: ARENA, low: 9, high: 15, leash: 25, wakeAt: 12, patience: 600, dust: CLOUD, sound: { away: say("gather", 2, 1.2) }, stride: pace(1, 1.15), stopAt: 3.6, turnRate: 14,
  pause(boss) {
    const k = wild(boss) ? 0.65 : 1, long = boss.lastAttack === "dive" ? 8 : 0;
    return [16 * k + long, 32 * k + long];
  },
  fury: { element: "wind", attacks: ["beams", "pull"], voice: "rage", pitch: 1 },
  sky: SKY.wind,
  // Windladungen tun ihm nichts, und solange die Böe weht oder er sich im Zyklon dreht, prallt jedes andere Geschoss an ihm ab (nur sein eigener Dreizack nicht)
  guard(boss, hit) {
    const id = hit.projectile?.typeId ?? "", { attack: now, t } = boss;
    if (/wind_charge/.test(id)) hit.cancel = true;
    else if (id && id !== "kingdomsatwar:storm_trident" && (now?.name === "gust" ? t >= 8 && t <= 22 : now?.name === "cyclone" && t >= 10 && t <= 62)) {
      const at = { ...hit.projectile.location };
      hit.cancel = true;
      boss.after(1, () => {
        play(boss, ["BREEZE_DEFLECT", 1.4, 0.8], at);
        sparks(boss, GUST, at, { n: 10, radius: 0.2, speed: 3 });
      });
    }
    return undefined;
  },
  // Verlässt ihn das Publikum, zieht er sich ins Siegel zurück; ohne Siegel bleibt er
  onReset(boss) {
    Object.assign(boss.data, { storm: 0, wind: undefined, lost: 0, cast: 0, followUp: undefined });
    if (boss.lair) boss.after(1, () => boss.valid && boss.leave());
  },
  slumber: {
    ticks: 40,
    tick(boss, i) {
      if (i === 1) boss.gesture("attack_3"), play(boss, say("awaken", 2, 0.8));
      if (i % 4 === 0) fx.helix(boss.dimension, "cloud", boss.pos, { height: 3.4, r0: 1.6, r1: 0.8, n: 20, ticks: 8, color: 0xe6ffff });
    },
  },
  tick(boss) {
    const { data } = boss;
    if (!boss.fighting) return;
    if (wild(boss) && boss.transition <= 0) storm(boss);
    // gefangen: sofort nachsetzen
    if (data.followUp && !boss.attack) {
      data.followUp = undefined;
      boss.idle = Math.min(boss.idle, 1);
    }
    const hands = (armed(boss) ? 0 : 1) + (netted(boss) ? 0 : 2);
    if (hands !== data.hands) boss.entity.setProperty("kingdomsatwar:hands", (data.hands = hands));
    if (data.lost === boss.age) puffs(boss, hand(boss, true, 1.9), 6, 0.3);
  },
  awaken: {
    ticks: 80, clip: "attack_1",
    tick(boss, i) {
      if (i === 1) play(boss, say("awaken", 3));
      if (i < 30 && i % 4 === 0) fx.helix(boss.dimension, "cloud", boss.pos, { height: 3.4 * i / 30 + 0.6, r0: 1.4, r1: 0.8, n: 26, ticks: 8, spin: 600, color: 0xe6ffff });
      if (i < 30 && i % 4 === 2) puffs(boss, boss.point(0, 1.2, 0), 4, 1);
      if (i === 30) gustRing(boss, boss.pos, 4, 36, "small");
      if (i === 46) play(boss, say("shout", 3));
      if (i === 62) play(boss, say("crowd", 3.5));
    },
  },
  rage: {
    ticks: 40, clip: "attack_2", text: "boss.kingdomsatwar.ventor.rage",
    tick(boss, i) {
      if (i === 1) play(boss, say("rage", 3.5));
      if (i === 12) play(boss, say("crowd", 3, 1.1));
      if (i < 24 && i % 4 === 0) fx.helix(boss.dimension, "cloud", boss.pos, { height: 4, r0: 2.2, r1: 1.2, n: 30, ticks: 8, spin: 700, color: 0xe6ffff });
      if (i < 24 && i % 4 === 2) fx.ring(boss.dimension, "gust", { ...boss.pos, y: boss.pos.y + 0.5 + i * 0.1 }, 2, { n: 8, spin: 220, ticks: 12, size: 0.36, color: 0xe6ffff });
      if (i !== 24) return;
      boss.shake(30, 0.6, 14);
      for (const r of [3, 6]) gustRing(boss, boss.pos, r, 40, r === 3 ? "small" : undefined);
      boss.hit(boss.around(boss.pos, 6, 3), { push: [1.6, 0.5] });
    },
  },
  attacks: [
    // Böe: ein Kegel, der einen gegen die Mauer wirft
    attack({
      name: "gust", clip: "attack_4", ticks: 30, lands: 14, cooldown: 0, turn: 6, turnRate: 14, again: false, weight: pick(2, 1, 0),
      tick(boss, target, t) {
        const f = boss.forward, a = Math.atan2(f.z, f.x), w = 42 * Math.PI / 180;
        if (t === 2) play(boss, say("gather", 2.2));
        if (t === 4) fx.fan(boss.dimension, boss.pos, f, 42, 9.4, 11, { color: WIND });
        if (t < 14 && t % 3 === 0) puffs(boss, hand(boss, false, 1.7), 3);
        if (t !== 14) return;
        play(boss, say("gust", 3));
        // Böen über den ganzen Kegel, an seinem Ende große (SMALL_GUST, GUST)
        for (const y of [0.6, 1.3]) fx.sector(boss.dimension, "gust", { ...boss.pos, y: boss.pos.y + y }, a - w, a + w, 1.2, 3, { n: 40, grow: 13, color: 0xe6ffff, ticks: 11, size: 0.5 });
        for (const turn of [-0.8, 0, 0.8]) particle(boss.dimension, "gust", { x: boss.pos.x + Math.cos(a + turn * w) * 8, y: boss.pos.y + 1.2, z: boss.pos.z + Math.sin(a + turn * w) * 8 });
        for (const e of boss.around(boss.pos, 9.3, 4).filter(stands(l => flat(l, boss.pos) <= 1 || boss.angleTo(l) <= 42))) {
          const d = flat(e.location, boss.pos);
          boss.hit([e], { damage: 6 });
          hurlBack(boss, e, toward(boss.pos, e.location, f), 2.1 * (1 - d / 9 * 0.4), 0.45);
        }
      },
    }),
    // Dreizackstoß: ein Satz nach vorn; wer im Netz hängt, bekommt die Hälfte mehr
    attack({
      name: "thrust", clip: "attack_5", ticks: 26, lands: 12, cooldown: 0, turn: 10, turnRate: 16, holds: false, again: false, weight: pick(2, 0, 0, armed, 1),
      start: (boss, target, run) => void (run.once = new Set()),
      tick(boss, target, t, run) {
        const f = boss.forward;
        boss.vel = t >= 11 && t < 15 ? { x: f.x * 0.8, y: 0, z: f.z * 0.8 } : { x: 0, y: 0, z: 0 };
        if (t === 3) fx.lane(boss.dimension, boss.point(0, 0, 0.8), boss.point(0, 0, 7.6), 1.6, 11, { color: BRONZE });
        if (t === 11) play(boss, say("thrust", 2.4));
        if (t < 12 || t > 15) return;
        if (t === 12) fx.line(boss.dimension, "star", boss.point(-0.3, 1.8, 1), boss.point(-0.3, 1.6, 4.8), { n: 20, color: BRONZE, size: 0.3, ticks: 7, spread: 0.1 });
        const speared = stands(l => {
          const x = l.x - boss.pos.x, z = l.z - boss.pos.z, along = x * f.x + z * f.z;
          return along >= -0.5 && along <= 4.8 && Math.abs(x * f.z - z * f.x) <= 1.6;
        });
        for (const e of boss.around(boss.pos, 5.2, 3)) {
          if (run.once.has(e.id) || !speared(e)) continue;
          const caught = tangled(e);
          run.once.add(e.id);
          boss.hit([e], { damage: 12 * (caught ? 1.5 : 1) });
          boss.fling(e, { x: f.x * 1.2, y: 0.35, z: f.z * 1.2 });
          play(boss, say("stab", 2.2, caught ? 0.8 : 1), e.location);
        }
      },
    }),
    // Netz: Wen es trifft, den hält es dreieinhalb Sekunden; daneben bleibt es als Falle liegen
    attack({
      name: "net", clip: "attack_6", ticks: 36, cooldown: 0, turn: 20, turnRate: 14, again: false, weight: pick(1, 2, 1, netted),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("net", 2));
        if (t !== 21) return;
        boss.data.cast = boss.age + 80;
        const from = hand(boss, false, 3.1), m = middle(target), v = target.getVelocity(), to = { x: m.x + v.x * 8 - from.x, y: m.y - from.y, z: m.z + v.z * 8 - from.z }, l = Math.hypot(to.x, to.y, to.z) || 1, ticks = l / 1.15;
        const way = { x: to.x / l * 1.15, y: to.y / l * 1.15 + 0.035 * ticks * 0.5, z: to.z / l * 1.15 };
        const shot = shoot(boss, "gladiatornetz", from, way, Math.hypot(way.x, way.y, way.z), 2, {
          done(at) {
            if (!shot.caught) placeFor(boss.dimension, footing(boss, at, 1, 3) ?? at, NET, 200, { "kaw:trap": true });
          },
        });
      },
    }),
    // Dreizackwurf: Danach steht er sieben Sekunden ohne ihn da
    attack({
      name: "throw", clip: "attack_7", ticks: 34, cooldown: 0, turn: 17, turnRate: 16, again: false, weight: pick(0, 1, 2, armed, 2),
      tick(boss, target, t) {
        if (t === 6) play(boss, say("gather", 1.8, 1.4));
        if (t > 5 && t < 17 && t % 3 === 0) fx.line(boss.dimension, "glow", hand(boss, true, 3.3), middle(target), { n: 22, color: BRONZE, size: 0.12, ticks: 4, spread: 0.03 });
        if (t !== 18) return;
        const from = hand(boss, true, 3.3), m = middle(target, 0.6), v = target.getVelocity(), ticks = Math.hypot(m.x - from.x, m.y - from.y, m.z - from.z) / 2.2;
        shoot(boss, "sturmdreizack", from, { x: m.x + v.x * ticks - from.x, y: m.y - from.y, z: m.z + v.z * ticks - from.z }, 2.2, 11);
        boss.data.lost = boss.age + 140;
        play(boss, say("throw", 2.6));
      },
    }),
    // Windladungen: drei nacheinander, in Rage jede als Fächer
    attack({
      name: "charges", clip: "attack_8", ticks: 40, cooldown: 0, turn: 30, turnRate: 14, again: false, weight: pick(0, 1, 2),
      tick(boss, target, t) {
        if (t !== 14 && t !== 20 && t !== 26) return;
        const from = boss.point(0, 2.4, 2.3), m = middle(target, 0.8), dir = { x: m.x - from.x, y: m.y - from.y, z: m.z - from.z };
        for (const k of wild(boss) ? [-1, 0, 1] : [0]) shoot(boss, "windladung", from, spin(dir, k * 14 * Math.PI / 180), 1.05, 2);
        play(boss, ["BREEZE_SHOOT", 2.2, 0.75]);
      },
    }),
    // Windwirbel
    attack({
      name: "vortex", clip: "attack_9", ticks: 50, cooldown: 0, turn: 10, again: false, weight: pick(0, 1, 1, boss => vortices(boss).length < (wild(boss) ? 2 : 1)),
      tick(boss, target, t, run) {
        if (t === 4) {
          play(boss, say("vortex", 3));
          run.spots = [];
          for (let i = 0; i < Math.min(wild(boss) ? 4 : 3, 4 - vortices(boss).length); i++) {
            const a = rand(0, Math.PI * 2), r = rand(4, 7), l = target.location, at = footing(boss, boss.inside({ x: l.x + Math.cos(a) * r, y: l.y + 0.5, z: l.z + Math.sin(a) * r }, 10.5), 2, 8);
            if (at) run.spots.push(at);
          }
          for (const at of run.spots) fx.circle(boss.dimension, at, 1.8, 18, { color: WIND });
        }
        if (t < 22 && t % 4 === 0) puffs(boss, boss.point(0, 3.4, 0), 5, 0.9);
        if (t === 22) for (const at of run.spots ?? []) vortex(boss, at);
      },
    }),
    // Sturzflug: hoch über den Sand, dann auf den Kreis
    attack({
      name: "dive", clip: "attack_10", ticks: 72, cooldown: 0, turn: 6, holds: false, steady: true, away: true, again: false, weight: pick(0, 1, 1, armed),
      tick(boss, target, t, run) {
        const { dimension, pos } = boss;
        boss.vel = { x: 0, y: 0, z: 0 };
        if (t === 6) {
          boss.setMode("water");
          run.top = pos.y + 7;
          play(boss, say("rise", 2.6));
          gustRing(boss, pos, 2.4, 24, "small");
        }
        if (t >= 6 && t < 24) {
          const free = clear(dimension, { ...pos, y: pos.y + boss.body.height }, { ...pos, y: pos.y + boss.body.height + 0.8 }), d = toward(pos, target.location);
          boss.vel = { x: d.x * 0.1, y: free ? Math.min(0.5, Math.max(0, run.top - pos.y)) : 0, z: d.z * 0.1 };
          if (t % 4 === 0) fx.helix(dimension, "cloud", { ...pos, y: pos.y - 1.6 }, { height: 2, r0: 1.2, r1: 0.4, n: 16, ticks: 6, color: 0xe6ffff });
        }
        if (t >= 24 && t < 44) {
          if (t < 40) run.mark = footing(boss, target.location, 2, 10) ?? { ...target.location };
          const d = flat(run.mark, pos), way = toward(pos, run.mark), k = d > 0.5 ? Math.min(0.12, d * 0.2) : 0;
          boss.vel = { x: way.x * k, y: 0, z: way.z * k };
          boss.turnTo(run.mark, 20);
          if (t === 40) fx.circle(dimension, run.mark, 3.6, 8, { color: WIND });
          else if (t >= 28 && t % 3 === 0) fx.ring(dimension, "glow", { ...run.mark, y: run.mark.y + 0.1 }, 3.6, { n: 26, ticks: 4, size: 0.22, color: WIND });
        }
        if (t === 44) play(boss, say("dive", 3));
        if (t < 44 || run.landed) return;
        const to = { x: run.mark.x - pos.x, y: run.mark.y - pos.y, z: run.mark.z - pos.z }, l = Math.hypot(to.x, to.y, to.z);
        if (l > 0.8 && t < 58) {
          const k = Math.min(1.6, l) / l;
          boss.vel = { x: to.x * k, y: to.y * k, z: to.z * k };
          return;
        }
        run.landed = true;
        boss.setMode("ground");
        play(boss, say("impact", 3.2));
        boss.shake(30, 0.8, 14);
        const at = boss.ground(pos, 2, 6);
        gustRing(boss, at, 3.6, 24, "small");
        fx.wave(dimension, at, 0.6, 4, 8, { color: WIND, sprite: "dust" });
        fx.flat(dimension, "cracks", at, 1.8, 3.4, 40, { color: BRONZE });
        sparks(boss, DUST, { ...at, y: at.y + 0.3 }, { n: 60, radius: 1.4, speed: 5, size: 0.45 });
        for (const e of boss.around(at, 3.9, 3)) boss.hit([e], { damage: 14 * (1 - 0.5 * Math.min(1, flat(e.location, at) / 3.6)), push: [1, 0.65], from: at });
      },
      stop: boss => boss.setMode("ground"),
    }),
    // Zyklon (Rage): Er dreht sich auf sein Ziel zu und zieht alle an sich
    attack({
      name: "cyclone", clip: "attack_11", ticks: 70, cooldown: 0, phase: 2, turn: 10, holds: false, steady: true, again: false, weight: pick(2, 1, 0),
      tick(boss, target, t) {
        boss.vel = { x: 0, y: 0, z: 0 };
        if (t === 2) fx.circle(boss.dimension, boss.ground(boss.pos), 3, 10, { color: WIND });
        if (t === 10) play(boss, say("cyclone", 3));
        if (t < 10 || t >= 62) return;
        const d = toward(boss.pos, target.location);
        boss.vel = { x: d.x * 0.17, y: 0, z: d.z * 0.17 };
        if (t % 5 === 0) fx.helix(boss.dimension, "cloud", boss.pos, { height: 3.6, r0: 2.6, r1: 1.6, turns: 1.2, spin: 700, angle: t, n: 26, ticks: 7, color: 0xe6ffff, size: 0.42 });
        if (t % 5 === 2) fx.helix(boss.dimension, "gust", { ...boss.pos, y: boss.pos.y + 0.5 }, { height: 2.7, r0: 2.4, r1: 2.4, turns: 1, spin: 300, angle: t, n: 9, ticks: 12, color: 0xe6ffff, size: 0.38 });
        for (const e of boss.around(boss.pos, 6.5, 3)) {
          const far = flat(e.location, boss.pos), way = toward(e.location, boss.pos), k = 0.05 * (1 - far / 6.5) + 0.015;
          if (far > 0.05) boss.fling(e, { x: way.x * k, y: 0, z: way.z * k });
          if (t % 8 || far > 3.1) continue;
          boss.hit([e], { damage: 6 });
          boss.fling(e, { x: -way.x * 0.9 + way.z * 0.5, y: 0.55, z: -way.z * 0.9 - way.x * 0.5 });
          play(boss, say("stab", 1.6, 1.3), e.location);
        }
      },
    }),
  ],
  death: {
    ticks: 70,
    tick(boss, i) {
      if (i === 1) play(boss, say("death", 4));
      if (i === 52) play(boss, say("fall", 2.6)), sparks(boss, DUST, boss.pos, { n: 40, radius: 1.2, speed: 3 });      // (da schlägt das Standbild auf)
      if (i < 40 && i % 5 === 0) fx.helix(boss.dimension, "cloud", boss.pos, { height: 3.2, r0: 1.4, r1: 0.6, n: 18, ticks: 8, color: 0xe6ffff });
    },
    end(boss) {
      for (const r of [3, 6]) gustRing(boss, boss.pos, r, 40, r === 3 ? "large" : undefined);
      sparks(boss, CLOUD, boss.center, { n: 70, radius: 1.2, speed: 6, size: 0.6, ticks: 30 });
      play(boss, say("crowd", 4));
    },
  },
});
