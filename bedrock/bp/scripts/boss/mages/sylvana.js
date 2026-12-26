// Sylvana, Erzmagierin der Wildnis: Ihre Haut sticht, wer sie mit der Klinge trifft; lässt man sie eine Weile in Ruhe, schließen sich ihre Wunden.
import { roots } from "../../core/shapes.js";
import { soon } from "../../core/time.js";
import { dist, rand } from "../../core/vec.js";
import { AFFLICT, defineBoss, fx, give, impact, placeFor } from "../core/index.js";
import { mage } from "./common.js";
import { anyone, beside, lead, mark, plain, rank, standing, TAU, twice, victims } from "./tools.js";

const GREEN = 0x7fe05a, PINK = 0xff9ad8;
const earth = (boss, at, n = 14) => fx.burst(boss.dimension, "dust", { ...at, y: at.y + 0.3 }, { n, radius: 0.5, speed: 3, lift: -6, size: 0.35 });
const mended = (boss, at, n = 8) => fx.burst(boss.dimension, "leaf", at, { n, radius: 0.8, speed: 0.8, lift: 0.8, size: 0.26, ticks: 26, color: GREEN });

/** Drei Ranken brechen rings um eine Stelle hervor und peitschen nach innen. */
function vines(boss, at, ticks = 44) {
  const turn = rand(0, TAU), whole = roots(boss.dimension, at, { size: 1.2, far: 1, ticks });
  for (let k = 0; k < 3 && !whole; k++) {
    const a = turn + k * TAU / 3;
    fx.stand(boss.dimension, "vine", { x: at.x + Math.cos(a), y: at.y, z: at.z + Math.sin(a) }, { width: 2.4, height: rand(3, 3.8), ticks: ticks - k * 4, rise: 0.12 });
  }
  earth(boss, at, 20);
}

/** Die Giftblüte: wächst beim Ziel, stößt Sporen aus und nährt Sylvana, solange sie blüht. */
function bloom(boss, goal) {
  let at;
  for (let i = 0; i < 8 && !at; i++) {
    const spot = beside(boss, goal, 2);
    if (Math.abs(spot.y - goal.location.y) < 1.5) at = spot;
  }
  at ??= lead(boss, goal);
  boss.sound("ROOTED_DIRT_BREAK", 1.6, 0.8, at);
  boss.sound("AZALEA_LEAVES_PLACE", 1.6, 0.6, at);
  earth(boss, at);
  fx.stand(boss.dimension, "bloom", at, { width: 3, height: 3.6, ticks: 150, rise: 1.1, sink: 0.6, color: PINK });
  boss.during(150, age => {
    if (!boss.fighting) return false;
    if (age === 20) fx.circle(boss.dimension, at, 4.2, 128, { color: 0x9ad04f });
    if (age < 24 || age > 140 || age % 10) return true;
    fx.burst(boss.dimension, "spore", { ...at, y: at.y + 2.6 }, { n: 12, radius: 1.2, speed: 2.4, lift: -1, size: 0.34, ticks: 30 });
    if (age % 30 === 0) boss.sound("PUFFER_FISH_BLOW_OUT", 1.2, 0.6, at);
    boss.hit(standing(boss, at, 4.2, 3.5), { damage: twice(boss, 1.6), afflict: e => AFFLICT.poison(e, 3) });
    if (boss.share < 1 && dist(boss.pos, at) < 14) {
      boss.heal(boss.health.effectiveMax * 0.006);
      fx.line(boss.dimension, "glow", { ...at, y: at.y + 2.4 }, boss.center, { n: 12, size: 0.16, ticks: 9, color: GREEN });
    }
    return true;
  });
}

defineBoss("kingdomsatwar:nature_mage", mage("nature", {
  fury: ["lines", "pull"], immune: /contact|thorns/,
  sign: (boss, target, ticks) => boss.phase >= 3 && fx.circle(boss.dimension, boss.ground(boss.pos, 1, 5), 8, ticks, { color: boss.color }),
  /** Ihr Zauber heilt sie selbst; in der letzten Phase halten Wurzeln ihre Gegner fest. */
  spell(boss) {
    boss.mend((2 + 2 * boss.phase) * rank(boss) + [4, 10, 21][boss.phase - 1]);        // (samt der Regeneration und Absorption, die der Zauber in Java nachlegt)
    mended(boss, boss.center, 26);
    fx.ring(boss.dimension, "spore", boss.ground(boss.pos, 1, 5), 1.8, { n: 22, up: 1.6, ticks: 22, size: 0.3 });
    if (boss.phase >= 3) {
      for (const e of boss.around(boss.pos, 8, 3)) {
        give(e, "slowness", 60, 4);
        vines(boss, e.location, 36);
      }
      boss.sound("ROOTED_DIRT_BREAK", 1.2, 0.6);
    }
    boss.sound("AMETHYST_BLOCK_CHIME", 1.4, 0.8);
  },
  strike: {
    name: "thorn_vines", ticks: 28,
    tick(boss, target, t) {
      if (t === 0) boss.say("cast", 1.6, 1);
      if (t !== 4) return;
      for (const spot of boss.foes.all().slice(0, 4).flatMap(e => (boss.phase >= 3 ? [lead(boss, e, 8), beside(boss, e, 2.2)] : [lead(boss, e, 8)]))) {
        mark(boss, spot, 1.5, 20, at => {
          vines(boss, at);
          boss.sound("ROOTED_DIRT_BREAK", 1.6, 0.6, at);
          boss.sound("SWEET_BERRY_BUSH_PLACE", 1.4, 0.7, at);
          boss.hit(standing(boss, at, 1.7, 3.5), { damage: twice(boss, 7), push: [0, 0.35], from: at, afflict: e => (AFFLICT.poison(e, 3), give(e, "slowness", 40, 4)) });
        });
      }
    },
  },
  trap: {
    name: "poison_bloom", ticks: 22,
    tick(boss, target, t) {
      if (t === 0) boss.say("chant", 1.6, 1);
      if (t !== 6) return;
      const count = boss.phase >= 3 ? 2 : 1, goals = victims(boss, target, count);
      for (let i = 0; i < count; i++) bloom(boss, goals[i % goals.length]);
    },
  },
  ultimate: {
    ticks: 60,
    tick(boss, target, t) {
      if (t === 16) {
        // Ranklinge brechen aus dem Boden
        boss.sound("ROOTED_DIRT_BREAK", 2.5, 0.5);
        for (let i = boss.phase >= 3 ? 3 : 2; i > 0 && boss.minionCount() < 6; i--) {
          const at = beside(boss, anyone(boss) ?? target, 3);
          boss.summon("kingdomsatwar:vineling", at);
          earth(boss, at, 24);
        }
      }
      if (t !== 28) return;
      // Wurzeln und Dornen halten jeden fest, und sie selbst erholt sich
      for (const e of boss.around(boss.arena, 12, 6)) {
        const l = e.location;
        give(e, "slowness", 70, 4);
        AFFLICT.poison(e, 3);
        for (let x = -2; x <= 2; x++) {
          for (let z = -2; z <= 2; z++) {
            const far = Math.abs(x) + Math.abs(z);
            if (far < 2 || far > 3 || Math.random() > 0.6) continue;
            const at = boss.ground({ x: l.x + x, y: l.y, z: l.z + z }, 1.5, 3);
            if (Math.abs(at.y - l.y) < 1.6) placeFor(boss.dimension, { ...at, y: at.y + 0.1 }, "kingdomsatwar:bramble", 160);
          }
        }
        earth(boss, l, 26);
      }
      boss.sound("SWEET_BERRY_BUSH_PLACE", 2, 0.6);
      boss.during(100, i => {
        if (i % 12 || !boss.fighting) return;
        boss.mend(1);
        mended(boss, boss.center, 6);
      });
    },
  },
  // Lebenssaft: vier Sekunden ungestört, dann schließen sich ihre Wunden
  tick(boss) {
    if (boss.age % 20 || boss.age - boss.lastHurt < 80 || boss.share >= 1) return;
    boss.heal(boss.health.effectiveMax * 0.007);
    mended(boss, boss.center);
  },
  struck(boss, hit, damage) {
    const { attacker } = hit;
    if (attacker && !hit.projectile && dist(attacker.location, boss.pos) < 5) {
      soon(() => {
        if (!boss.valid || !boss.foes.is(attacker)) return;
        boss.hit([attacker], { damage: plain(boss, Math.max(1.5, damage * 0.25)), cause: "thorns", afflict: e => give(e, "poison", 50, 0) });
        impact(boss.dimension, "nature", attacker.location, 0.5, { quiet: true });
        boss.sound("SWEET_BERRY_BUSH_BREAK", 1.2, 0.7, attacker.location);
      }, "Dornenhaut");
    }
    return damage;
  },
}));
