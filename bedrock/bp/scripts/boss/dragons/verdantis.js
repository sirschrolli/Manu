// Verdantis, die Hüterin des Hains: schläft unter einem überwucherten Hügel, der beim Erwachen aufbricht. Langsam, schwer und zäh; fliegt nur selten,
// ruft Ranklinge und heilt sich aus den Lebensblüten rund um ihr Nest – die man zertreten kann.
import { BlockVolume } from "@minecraft/server";
import { afterDamage } from "../../core/damage.js";
import { pose } from "../../core/body.js";
import { AFFLICT, attack, beam, defineBoss, field, fx, give, middle, placeFor, rainfall, RAD, segmentDistance, spin, unit, volley, when } from "../core/index.js";
import { clamp, flat, rand, randInt } from "../../core/vec.js";
import { bite, breathOf, buffet, claw, diveOf, dragon, fallen, openMound, roar, tail } from "./common.js";

const venom = seconds => e => AFFLICT.poison(e, seconds);
const ROOTS = "kingdomsatwar:gnarled_roots", BRAMBLE = "kingdomsatwar:bramble", BLOSSOM = "kingdomsatwar:life_blossom", BELL = "kingdomsatwar:grove_bell", VINELING = "kingdomsatwar:vineling";
const GREEN = 0x7fcb3a;

/** Wurzelfessel: Unter allen Gegnern grollt die Erde – eine Dreiviertelsekunde zum Ausweichen –, dann umschlingen Wurzeln die Beine. */
const roots = attack({
  name: "root_grasp", clip: "special_1", ticks: 64, cooldown: 230, turn: 14, weight: when(5, { far: 34 }),
  tick(boss, target, t, run) {
    const { dimension, pos } = boss;
    if (t === 4) boss.say("roar", 5, 1.08);
    if (t === 22) {
      boss.sound("ROOTED_DIRT_BREAK", 4, 0.5);
      boss.sound("GENERIC_EXPLODE", 2, 0.6);
      boss.shake(50, 0.5, 15);
      fx.ring(dimension, "dust", boss.ground(boss.point(0, 0, 5)), 3, { n: 26, grow: 5, up: 1.5 });
      run.spots = boss.around(pos, 34, 10).map(e => boss.ground(e.location, 2, 8));
      for (const spot of run.spots) fx.circle(dimension, spot, 1.8, 16, { color: GREEN, sprite: "dust" });
    }
    if (t !== 38) return;
    for (const spot of run.spots) {
      const x = Math.floor(spot.x), y = Math.floor(spot.y + 0.1), z = Math.floor(spot.z);
      for (const [a, c] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        placeFor(dimension, { x: x + a, y, z: z + c }, ROOTS, 70);
        if (Math.random() < 0.5) placeFor(dimension, { x: x + a, y: y + 1, z: z + c }, ROOTS, 60);
      }
      fx.stand(dimension, "vine", spot, { width: 2.6, height: 2.6, ticks: 30 });
      boss.sound("MANGROVE_ROOTS_BREAK", 2, 0.5, spot);
      boss.hit(boss.around(spot, 1.8, 2.5), { damage: 8, afflict: e => (e.clearVelocity?.(), give(e, "slowness", 60, 4)) });
    }
  },
});

/** Rankensäulen: Eine Reihe dorniger Säulen bricht auf das Ziel zu aus der Erde (in der letzten Phase drei im Fächer); wen sie trifft, der fliegt hoch. */
const pillars = attack({
  name: "vine_pillars", clip: "erupt", ticks: 52, cooldown: 170, turn: 12, weight: when(6, { near: 6, far: 30, angle: 50 }),
  start(boss, target, run) {
    run.hit = new Set();
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    if (t === 12) {
      run.from = boss.ground(boss.point(0, 0, 5));
      const d = unit({ x: target.location.x - run.from.x, y: 0, z: target.location.z - run.from.z }, boss.forward);
      run.dirs = boss.phase >= 3 ? [d, spin(d, 25 * RAD), spin(d, -25 * RAD)] : [d];
      boss.sound("GENERIC_EXPLODE", 2.5, 0.5, run.from);
      boss.shake(40, 0.5, 12);
      for (const dir of run.dirs) fx.line(dimension, "glow", { ...run.from, y: run.from.y + 0.15 }, { x: run.from.x + dir.x * 31, y: run.from.y + 0.15, z: run.from.z + dir.z * 31 }, { n: 34, color: GREEN, size: 0.16, ticks: 16 });
    }
    if (t < 13 || t > 42) return;
    for (const d of run.dirs) {
      const far = 3 + t - 13, p = boss.ground({ x: run.from.x + d.x * far, y: run.from.y, z: run.from.z + d.z * far }, 4, 8), tall = 2 + randInt(0, 2);
      let grown = 0;
      for (let y = 0; y < tall; y++) if (placeFor(dimension, { x: p.x, y: p.y + y + 0.1, z: p.z }, y === tall - 1 ? BRAMBLE : ROOTS, 90 - y * 6)) grown++;
      if (grown && t % 2 === 0) {
        fx.burst(dimension, "dust", { ...p, y: p.y + 1 }, { n: 8, radius: 0.5, speed: 3 });
        boss.sound("MANGROVE_ROOTS_BREAK", 1.6, 0.6, p);
      }
      boss.hit(boss.around({ ...p, y: p.y + 1 }, 1.7, 3), { damage: 10, once: run.hit, afflict: e => (boss.fling(e, { x: d.x * 0.3, y: 1, z: d.z * 0.3 }), give(e, "slowness", 60, 1)) });
    }
  },
});

/** Giftsporen: Eine grüne Wolke legt sich gut acht Sekunden um den Platz, auf dem sie stand. */
const spores = attack({
  name: "spore_cloud", clip: "ring", ticks: 46, cooldown: 300, weight: (boss, target, d) => (boss.around(boss.pos, 11, 5).length >= 2 ? 6 : d < 10 ? 3 : 0),
  tick(boss, target, t) {
    const { dimension } = boss, back = boss.point(0, 4.5, -1);
    if (t < 20) {
      if (t % 4 === 0) fx.burst(dimension, "spore", back, { n: 14, radius: 2.5, speed: 0.6 });
      if (t % 5 === 0) boss.sound("AZALEA_LEAVES_HIT", 2, 0.5, back);
      if (t === 0) fx.circle(dimension, boss.pos, 10, 20, { color: GREEN });
      return;
    }
    if (t !== 20) return;
    boss.sound("PUFFER_FISH_BLOW_OUT", 4, 0.4, back);
    boss.sound("SPORE_BLOSSOM_BREAK", 3, 0.5, back);
    fx.burst(dimension, "spore", back, { n: 70, radius: 3.5, speed: 7, size: 0.5, ticks: 30 });
    field(boss, { ...boss.pos }, { radius: i => 10 - i * 0.02, ticks: 170, every: 20, damage: 0, sprite: "spore", color: 0xa8e070, afflict: e => give(e, "poison", 80, 1) && give(e, "nausea", 80, 0) });
  },
});

/** Dornensaat: Aus der Luft fallen Samen, die zu Gestrüpp aufplatzen. */
const seeds = rainfall({
  name: "seed_rain", shot: "seed", where: "air", from: 16, to: 88, every: 3, damage: 8, height: 20, speed: 0.9, radius: 2.4, aimed: 0.7, scatter: 7, around: 24, cooldown: 260, at: { 6: boss => boss.say("roar", 6, 1.05) },
});

/** Rankendiener: höchstens sechs zugleich; nach einer halben Minute verwelken sie. */
const servants = attack({
  name: "vine_servants", clip: "stomp", ticks: 44, cooldown: 480, phase: 2, weight: boss => (boss.minionCount() < 4 ? 4 : 0),
  at: {
    20(boss) {
      const { dimension, pos } = boss, c = boss.ground(boss.point(0, 0, 3)), foes = boss.around(pos, 40, 12);
      boss.sound("GENERIC_EXPLODE", 3, 0.5, c);
      boss.sound("ROOTED_DIRT_BREAK", 4, 0.4, c);
      boss.shake(40, 0.6, 15);
      fx.ring(dimension, "dust", c, 4, { n: 34, grow: 5, up: 1.6 });
      for (let i = Math.min(6 - boss.minionCount(), 2 + boss.phase); i > 0; i--) {
        const near = foes.length && i % 2 === 0 ? foes[randInt(0, foes.length - 1)].location : pos, a = rand(0, 2 * Math.PI), r = near === pos ? rand(7, 12) : rand(3, 6);
        const at = boss.ground({ x: near.x + Math.cos(a) * r, y: near.y, z: near.z + Math.sin(a) * r }, 4, 8);
        fx.burst(dimension, "dust", { ...at, y: at.y + 0.3 }, { n: 14, radius: 0.4, speed: 3 });
        boss.summon(VINELING, at, e => {
          pose(e, "sprout", true);
          e.addEffect("slowness", 20, { amplifier: 9, showParticles: false });
          boss.after(20, () => e.isValid && pose(e, "sprout", false));
          boss.after(600, () => {
            if (!e.isValid) return;
            fx.burst(e.dimension, "leaf", middle(e), { n: 20, radius: 0.4, speed: 2 });
            fx.sound(e.dimension, "AZALEA_LEAVES_BREAK", e.location, 1, 0.8);
            e.remove();
          });
        });
      }
    },
  },
});
afterDamage("Rankling", hit => hit.attacker?.typeId === VINELING && give(hit.target, "slowness", 40, 1));

/** Die Lebensblüten im Umkreis des Nests, nächste zuerst. */
function blossoms(boss, max) {
  const { dimension, arena } = boss, x = Math.floor(arena.x), y = Math.floor(arena.y), z = Math.floor(arena.z);
  try {
    const found = [...dimension.getBlocks(new BlockVolume({ x: x - 30, y: y - 6, z: z - 30 }, { x: x + 30, y: y + 8, z: z + 30 }), { includeTypes: [BLOSSOM] }, true).getBlockLocationIterator()];
    return found.sort((a, b) => flat(a, boss.pos) - flat(b, boss.pos)).slice(0, max);
  } catch {
    return [];
  }
}
/** Heilung: Aus bis zu drei Lebensblüten strömt Licht zu ihr. Zertritt sie – oder triff sie hart genug (7 % ihres Lebens), dann taumelt sie. */
const CHANNEL = 100;
const healing = attack({
  name: "blossom_heal", clip: "special_2", ticks: CHANNEL + 20, cooldown: 640, phase: 2, steady: true,
  weight(boss) {
    if (boss.share > 0.62) return 0;
    if (boss.age > (boss.data.looked ?? 0)) {
      boss.data.looked = boss.age + 100;
      boss.data.blossoms = blossoms(boss, 3).length;
    }
    return boss.data.blossoms ? 7 : 0;
  },
  start(boss, target, run) {
    run.list = blossoms(boss, 3);
    run.last = boss.health.currentValue;
    run.lost = 0;
  },
  tick(boss, target, t, run) {
    const { dimension, health } = boss, chest = boss.point(0, 3.5, 2);
    run.lost += Math.max(0, run.last - health.currentValue);
    run.last = health.currentValue;
    if (t === 4) {
      boss.sound("BEACON_POWER_SELECT", 3, 0.6, chest);
      boss.say("ambient", 5, 1.03);
    }
    if (run.lost > health.effectiveMax * 0.07 && t < CHANNEL) {
      boss.say("hurt", 6, 0.98);
      boss.sound("AZALEA_LEAVES_BREAK", 3, 0.5, chest);
      fx.burst(dimension, "smoke", chest, { n: 24, radius: 2, speed: 1.4, size: 0.6 });
      boss.stun(30);
      return;
    }
    if (t >= 8 && t < CHANNEL) {
      for (const at of run.list) {
        if (dimension.getBlock(at)?.typeId !== BLOSSOM) continue;
        const from = { x: at.x + 0.5, y: at.y + 0.6, z: at.z + 0.5 };
        if (t % 4 === 0) fx.line(dimension, "spore", from, chest, { n: 14, size: 0.3, ticks: 9, color: 0xc8ff90 });
        if (t % 10 === 0) boss.heal(health.effectiveMax * 0.0028);
        run.any = true;
      }
      if (run.any && t % 20 === 8) boss.sound("AMETHYST_BLOCK_CHIME", 2.5, 0.7, chest);
    }
    if (t !== CHANNEL) return;
    for (const at of run.list) {
      if (dimension.getBlock(at)?.typeId !== BLOSSOM) continue;
      dimension.setBlockType(at, "minecraft:deadbush");
      fx.burst(dimension, "smoke", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { n: 6, radius: 0.2, speed: 0.4 });
    }
    boss.say("roar", 6, 1.03);
    fx.burst(dimension, "spore", chest, { n: 40, radius: 2.6, speed: 3, color: 0xc8ff90 });
  },
});

/** Dornenwelle: Zwei (in der letzten Phase drei) kniehohe Ringe aus Ranken laufen nach außen – darüber springen. */
const FIRST = 14, GAP = 18, PACE = 0.55, WIDEST = 26;
const wave = attack({
  name: "thorn_wave", clip: "stomp", ticks: FIRST + 2 * GAP + Math.floor(WIDEST / PACE) + 4, cooldown: 280, weight: when(6, { far: WIDEST, otherwise: 1 }),
  start(boss, target, run) {
    run.rings = Array.from({ length: boss.phase >= 3 ? 3 : 2 }, () => new Set());
  },
  tick(boss, target, t, run) {
    const { dimension } = boss;
    run.c ??= boss.ground(boss.pos);
    run.rings.forEach((hit, k) => {
      const age = t - FIRST - k * GAP, r = 3.5 + age * PACE;
      if (age === 0) {
        boss.sound("ROOTED_DIRT_BREAK", 4, 0.5);
        boss.sound("SWEET_BERRY_BUSH_BREAK", 4, 0.6);
        boss.shake(40, 0.35, 12);
        fx.wave(dimension, run.c, 3.5, WIDEST, Math.round((WIDEST - 3.5) / PACE), { color: 0x4f8a2a, sprite: "leaf", height: 1 });
      }
      if (age < 0 || r > WIDEST) return;
      if (age % 4 === 0) {
        const n = Math.min(20, Math.round(r * 1.3)), a0 = Math.random();
        for (let i = 0; i < n; i++) {
          const a = (i + a0) * 2 * Math.PI / n, at = { x: run.c.x + Math.cos(a) * r, y: run.c.y, z: run.c.z + Math.sin(a) * r };
          fx.stand(dimension, "vine", r > 8 && i % 3 ? at : boss.ground(at, 3, 6), { width: 1.1, height: 1.3, ticks: 8, rise: 0.05, sink: 0.1 });
        }
      }
      if (age % 6 === 0) boss.sound("AZALEA_LEAVES_BREAK", 3, 0.6);
      for (const e of boss.around(run.c, r + 1, 8)) {
        if (Math.abs(flat(e.location, run.c) - r) > 0.8 || e.location.y - boss.ground(e.location, 1, 6).y > 1) continue;
        boss.hit([e], { damage: 10, once: hit, afflict: x => (AFFLICT.poison(x, 3), give(x, "slowness", 60, 1)) });
      }
    });
  },
});

/** Sonnenstrahl: Sie trinkt das Licht, eine blasse Linie zeigt, wohin sie zielt, dann bricht ein gerader Strahl hervor. Jeder Treffer gibt ihr Kraft zurück. */
const sun = beam({
  name: "solar_beam", color: 0xffe36a, damage: 18, range: 30, width: 1.2, load: 30, last: 22, track: 0, thick: 0.8, single: true, cooldown: 320, phase: 2, weight: when(6, { near: 8, far: 30, otherwise: 1 }),
  charging: ["BEACON_POWER_SELECT", 3, 0.6], sound: ["BEACON_ACTIVATE", 5, 0.8], at: { 30: boss => boss.say("roar", 4, 1.25) },
  afflict(e, boss) {
    AFFLICT.burn(e, 4);
    give(e, "blindness", 40, 0);
    boss.heal(boss.health.effectiveMax * 0.01);
  },
});

/** Rankenpeitschen: In einem Bogen vor ihr brechen sieben Ranken nacheinander hervor (ab der zweiten Phase hin und zurück), jede peitscht zur nächsten. */
const VINES = 7, LASH = 11;
const lashes = attack({
  name: "vine_lash", clip: "stomp", ticks: 12 + 2 * VINES * 3 + LASH + 6, cooldown: 280, turn: 12, weight: when(7, { near: 4, far: 18, otherwise: 1 }),
  start(boss, target, run) {
    run.vines = [];
    run.radius = clamp(flat(target.location, boss.pos), 6, 14);
    run.aim = Math.atan2(target.location.z - boss.pos.z, target.location.x - boss.pos.x);
  },
  tick(boss, target, t, run) {
    const { dimension, pos } = boss, k = t - 12;
    if (t === 10) boss.sound("ROOTED_DIRT_BREAK", 4, 0.5);
    if (k >= 0 && k % 3 === 0 && k / 3 < VINES * (boss.phase >= 2 ? 2 : 1)) {
      const n = k / 3, back = n >= VINES, i = back ? 2 * VINES - 1 - n : n, a = run.aim + 120 * RAD * (i / (VINES - 1) - 0.5), s = back ? -1 : 1;
      const at = boss.ground({ x: pos.x + Math.cos(a) * run.radius, y: pos.y, z: pos.z + Math.sin(a) * run.radius }, 4, 8);
      run.vines.push({ at, lash: { x: -Math.sin(a) * s, z: Math.cos(a) * s }, born: t, hit: new Set() });
      fx.stand(dimension, "vine", at, { width: 3, height: 5.5, ticks: 28, rise: 0.25 });
      fx.burst(dimension, "dust", { ...at, y: at.y + 0.3 }, { n: 12, radius: 0.6, speed: 2.5 });
      boss.sound("ROOTED_DIRT_BREAK", 2.5, 0.7, at);
    }
    for (const { at, lash, born, hit } of run.vines) {
      if (t - born !== LASH) continue;
      const end = { x: at.x + lash.x * 3.6, y: at.y, z: at.z + lash.z * 3.6 };
      boss.sound("SWEET_BERRY_BUSH_PLACE", 3, 0.5, at);
      boss.sound("PLAYER_ATTACK_SWEEP", 2.5, 0.6, at);
      for (const h of [0.6, 1.4]) fx.line(dimension, "leaf", { ...at, y: at.y + h }, { ...end, y: end.y + h }, { n: 10, size: 0.4, ticks: 8, spread: 0.3 });
      for (const e of boss.around(at, 6.8, 5)) {
        const l = e.location;
        if (segmentDistance({ x: l.x, y: 0, z: l.z }, { ...at, y: 0 }, { ...end, y: 0 }) > 2.5 || l.y - at.y > 4) continue;
        if (boss.hit([e], { damage: 12, once: hit, afflict: venom(4) })) boss.fling(e, { x: lash.x * 0.9, y: 0.45, z: lash.z * 0.9 });
      }
    }
  },
});

/** Neun Lebensblüten blühen im Kreis um das Nest auf, dazwischen Blumen. */
function bloom(boss) {
  const { dimension, home } = boss, soil = /grass_block|moss_block|dirt|podzol/;
  const plant = (x, z, id, range) => {
    for (let y = Math.floor(home.y) + range; y >= home.y - range; y--) {
      const here = dimension.getBlock({ x, y, z }), below = here?.below();
      if (!here || !below || !soil.test(below.typeId) || !(here.isAir || /short_grass|deadbush/.test(here.typeId))) continue;
      here.setType(id);
      fx.burst(dimension, "spore", { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, { n: 5, radius: 0.4, speed: 0.6, color: 0xc8ff90 });
      return;
    }
  };
  for (let k = 0; k < 9; k++) {
    const a = k * 2 * Math.PI / 9 + 0.2;
    plant(Math.floor(home.x) + Math.round(Math.cos(a) * 20), Math.floor(home.z) + Math.round(Math.sin(a) * 20), BLOSSOM, 4);
  }
  const flowers = [BELL, "minecraft:allium", "minecraft:azure_bluet", "minecraft:oxeye_daisy", "minecraft:cornflower", "minecraft:lily_of_the_valley"];
  for (let i = 0; i < 50; i++) {
    const a = rand(0, 2 * Math.PI), r = rand(10, 26);
    plant(Math.round(home.x + Math.cos(a) * r), Math.round(home.z + Math.sin(a) * r), flowers[randInt(0, flowers.length - 1)], 3);
  }
  boss.sound("AMETHYST_BLOCK_CHIME", 4, 0.8, home);
}

const OPEN = 92;
defineBoss("kingdomsatwar:nature_dragon_boss", dragon("nature", {
  afflict: venom(3),
  flies: { ground: [560, 880], air: [170, 260], height: 15 },
  attacks: [
    bite(18, 12), claw(15), tail(13), buffet(5), roar(20), breathOf("nature", 4, 20, { mist: "leaf", afflict: venom(4), inhale: ["AZALEA_LEAVES_HIT", 3, 0.5] }), diveOf("nature", 5, { afflict: venom(4) }),
    volley({ name: "volley", shot: "thorn", count: 6, damage: 7, sound: ["SWEET_BERRY_BUSH_BREAK", 3, 0.6] }), roots, pillars, spores, seeds, servants, healing, wave, sun, lashes,
  ],
  signature: (boss, phase) => (phase >= 3 ? "seed_rain" : "vine_pillars"),
  fury: { element: "nature", attacks: ["lines", "pull"] },

  // Der überwucherte Hügel bekommt Risse und bricht auf, der Hain erblüht
  awaken: {
    ticks: 190,
    start(boss) {
      boss.setMode("ghost");
      boss.place({ x: boss.home.x, y: boss.home.y - 5.5, z: boss.home.z });
      boss.gesture("state_awakening");
    },
    tick(boss, t) {
      const { dimension, home } = boss;
      const deep = t < OPEN ? 5.5 - 2.5 * clamp((t - 30) / 60, 0, 1) : 3 * (1 - clamp((t - OPEN) / 18, 0, 1)) ** 3;
      boss.glide({ x: home.x, y: home.y - deep, z: home.z });
      if (t < OPEN) {
        if (t % 4 === 0) {
          const a = rand(0, 2 * Math.PI), r = rand(0, 8.5);
          fx.burst(dimension, "dust", { x: home.x + Math.cos(a) * r, y: home.y + 6 * (1 - r / 10) + 0.6, z: home.z + Math.sin(a) * r }, { n: 8, radius: 0.5, speed: 2 });
          fx.burst(dimension, "spore", { ...home, y: home.y + 6.5 }, { n: 4, radius: 3, speed: 0.4 });
        }
        if (t % 10 === 0) boss.sound("ROOTED_DIRT_BREAK", 3, 0.4 + t * 0.004, home);
        if (t === 30) boss.sound(`${boss.def.voice}.ambient`, 5, 0.95, home);
        if (t >= 56 && t % 6 === 2) boss.sound("MANGROVE_ROOTS_BREAK", 2, 0.6, home);
        return;
      }
      if (t === OPEN) {
        openMound(boss, 9.5, 8);
        for (const noise of [["GENERIC_EXPLODE", 6, 0.5], ["ROOTED_DIRT_BREAK", 6, 0.4], ["MANGROVE_ROOTS_BREAK", 5, 0.4]]) boss.sound(...noise, home);
        fx.burst(dimension, "spore", { ...home, y: home.y + 3 }, { n: 80, radius: 6, speed: 4, ticks: 34 });
        boss.shake(90, 1, 25);
        boss.hit(boss.around(home, 12, 6), { push: [1.5, 0.7], from: home });
      }
      if (t < 140) {
        if (t % 4 === 0) fx.burst(dimension, t % 8 ? "leaf" : "dust", { ...boss.pos, y: boss.pos.y + 4 }, { n: 12, radius: 3.4, speed: 1.2, lift: -3 });
        if (t === 118) bloom(boss);
      } else if (t === 142) {
        boss.say("roar", 8, 0.95);
        boss.sound("SPORE_BLOSSOM_BREAK", 4, 0.5);
        boss.shake(90, 0.85, 30);
        fx.burst(dimension, "spore", { ...boss.pos, y: boss.pos.y + 4 }, { n: 80, radius: 5, speed: 5, ticks: 30 });
      } else if (t % 3 === 0) {
        const a = rand(0, 2 * Math.PI), r = rand(0, 26);
        fx.burst(dimension, t % 6 ? "spore" : "leaf", { x: home.x + Math.cos(a) * r, y: home.y + 12, z: home.z + Math.sin(a) * r }, { n: 8, radius: 4, speed: 0.4, lift: -1.4, size: 0.25, ticks: 60, color: t % 6 ? undefined : 0xffb8d8 });
      }
    },
  },
  // Der Hain nimmt sie zurück: Moos und Blumen breiten sich um sie aus
  death: fallen({
    sparks: "leaf", mist: "spore", crack: ["AZALEA_LEAVES_BREAK", 3, 0.5], last: [["TOTEM_USE", 3, 0.8], ["AMETHYST_BLOCK_RESONATE", 4, 0.6]], glow: 0xd8ffa0,
    tick(boss, t) {
      if (t < 60 || t >= 140 || t % 4) return;
      const { dimension, pos } = boss, a = rand(0, 2 * Math.PI), r = rand(2, 9), at = boss.ground({ x: pos.x + Math.cos(a) * r, y: pos.y + 1, z: pos.z + Math.sin(a) * r }, 2, 3);
      const here = dimension.getBlock({ x: at.x, y: at.y + 0.1, z: at.z }), below = here?.below();
      if (!here?.isAir || !below || !/grass_block|dirt|moss_block/.test(below.typeId)) return;
      below.setType("minecraft:moss_block");
      here.setType(Math.random() < 0.34 ? BELL : "minecraft:moss_carpet");
    },
  }),
}));
