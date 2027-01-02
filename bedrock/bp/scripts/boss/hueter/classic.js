// Die alten Mini-Bosse mit ganz eigenen Künsten: Brutmutter, Gruftkönig, Runenwächter, Troll-Vater, Minotaurus, Nekromant, Zyklop. Zahlen und Ablauf wie
// in Java (entity/miniboss/*Entity.java).
import { ItemStack, world } from "@minecraft/server";
import { emit, on } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { guard } from "../../core/time.js";
import { attack, blink, bossOf, charge, cool, defineShot, field, free, fx, give, leap, midst, over, placeFor, spin, stands, strike, toward, volley, wallAt, when } from "../core/index.js";
import { call, nova, rift } from "./arts.js";
import { mini, stance } from "./mini.js";
import { crumble, hoist, hurl, rockfall } from "./stones.js";
import { both, crackle, flat, footing, hold, ill, isPlayer, middle, places, play, rand, roomy, servant, sparks } from "./tools.js";

const voice = (name, kind) => `kingdomsatwar:entity.${name}.${kind}`;

// ------------------------------------------------------------------------------------------------------------ Brutmutter
const BROOD = 0x5a2a6e, VENOM = 0x7fd04f;
const mother = kind => voice("brood_mother", kind);
const SILK = { color: 0xf0ece0, sprite: "cloud" }, SAP = { color: VENOM, sprite: "spore" };
/** Ein Netz bleibt drei Sekunden liegen. */
const web = (dimension, at) => free(dimension, at) && placeFor(dimension, at, "minecraft:web", 60);
defineShot("netz", {
  entity: "kingdomsatwar:monster_shot", look: 4, size: 0.7, radius: 1, seconds: 2.5, falls: 0.04, trail: "cloud", push: 0.1, sound: ["WOOL_PLACE", 1.6, 0.7], hit: (e, s) => give(e, "slowness", s * 20, 3),
  burst({ boss }, at) {
    fx.burst(boss.dimension, "cloud", at, { n: 18, radius: 0.4, speed: 2.4, color: 0xf0ece0 });
    fx.flat(boss.dimension, "web", footing(boss, at) ?? at, 0.4, 1.3, 40, { glow: false });
    web(boss.dimension, at);
  },
});

mini("brood_mother", {
  speed: [0.32, 0.37], color: BROOD, element: "poison", music: "beast", immune: ["poison"], arm: 1.5, turnRate: 16,
  melee: { clip: undefined, damage: 7, hit: 4, ticks: 12, afflict: ill("poison", 100, 1), start: boss => stance(boss, "bite"), stop: boss => stance(boss, "bite", false) },
  aura: { sprite: "cloud", color: 0xf0ece0, every: 22 },
  wakes: { look: SILK, sound: [[mother("ambient"), 3, 0.8]], run: boss => rear(boss, 18) },
  rages: { look: SAP, sound: [[mother("hurt"), 3, 0.75]], run: boss => rear(boss, 14) },
  onReset: boss => ["threat", "bite", "airborne"].forEach(pose => stance(boss, pose, false)),
  attacks: [
    // Netze: Sie bäumt sich auf und speit drei (in Rage fünf) Netze im Fächer
    volley({
      name: "web", clip: undefined, shot: "netz", first: 16, every: 40, count: 1, fan: boss => (boss.phase > 1 ? 5 : 3), angle: 12, speed: 1.25, damage: 4, lead: 5, spread: 0.02, ticks: 30, cooldown: 110,
      where: "ground", weight: when(4, { near: 4, far: 22 }), sound: ["LLAMA_SPIT", 2, 0.6],
      start(boss) {
        stance(boss, "threat");
        play(boss, [mother("ambient"), 2, 0.85]);
      },
      tick(boss, target, t) {
        if (t < 16 && t % 3 === 0) sparks(boss, SILK, boss.mouth, { n: 4, radius: 0.3, speed: -1 });
        if (t === 22) stance(boss, "threat", false);
      },
      stop: boss => stance(boss, "threat", false),
    }),
    // Brut: Eiersäcke rings um sie zittern und platzen
    call("brood", { ...SAP, charge: [mother("ambient"), 3, 0.75], strike: [["TURTLE_EGG_HATCH", 2, 0.7], [voice("spiderling", "step"), 2, 1]] }, {
      id: "minecraft:cave_spider", count: 3, max: 6, windup: 25, rest: [320, 100], near: 1.2, far: 4, provoke: true,
      also: {
        start: boss => stance(boss, "threat"),
        tick(boss, target, t, run) {
          if (t === 0) for (const at of run.spots) fx.stand(boss.dimension, "cocoon", at, { width: 1.1, height: 1.3, ticks: 26, rise: 0.4, sink: 0.05 });
          if (t === 12) play(boss, ["TURTLE_EGG_CRACK", 1.5, 0.6]);
          if (t === 25) for (const at of run.spots) fx.burst(boss.dimension, "cloud", { ...at, y: at.y + 0.5 }, { n: 14, radius: 0.4, speed: 3, color: 0xe8e4d8 });
        },
        stop: boss => stance(boss, "threat", false),
      },
    }),
    // Sprung: ducken, springen, und der Aufprall trifft alle in der Nähe
    leap({
      name: "pounce", clip: undefined, aim: 12, air: 14, high: 2.6, radius: 3.2, damage: 9, launch: 0.45, cooldown: 130, dust: "dust", color: VENOM, weight: when(4, { near: 4, far: 14 }), afflict: ill("poison", 120, 1),
      sound: [mother("step"), 2.5, 0.75],
      start: boss => play(boss, [mother("ambient"), 2, 1]),
      tick(boss, target, t) {
        if (t === 12) {
          stance(boss, "airborne");
          play(boss, [mother("hurt"), 2, 1.1]);
        }
        if (t === 26) stance(boss, "airborne", false);
      },
      stop: boss => stance(boss, "airborne", false),
    }),
    // Giftnebel (Rage): grüner Dunst steigt auf, dann liegt eine Wolke um sie
    attack({
      name: "venom", ticks: 30, cooldown: 270, phase: 2, turn: 0, weight: when(3, { far: 9 }),
      start(boss, target, run) {
        run.at = boss.ground(boss.pos, 2, 4);
        fx.circle(boss.dimension, run.at, 4.5, 20, { color: VENOM, sprite: "spore" });
        play(boss, ["PUFFER_FISH_BLOW_UP", 2, 0.5]);
        rear(boss, 24);
      },
      tick(boss, target, t, run) {
        if (t < 20 && t % 4 === 0) fx.disc(boss.dimension, "spore", run.at, 4.4, { n: 14, up: 1.6, ticks: 16, color: VENOM });
        if (t !== 20) return;
        play(boss, ["PUFFER_FISH_BLOW_OUT", 2.5, 0.5]);
        fx.wave(boss.dimension, run.at, 0.6, 4.6, 8, { color: VENOM, sprite: "spore" });
        field(boss, run.at, { radius: 4.2, ticks: 120, every: 20, damage: 1, sprite: "cloud", color: VENOM, afflict: ill("poison", 100, 1), tall: 2 });
      },
    }),
  ],
});
/** Sie bäumt sich kurz auf. */
function rear(boss, ticks) {
  stance(boss, "threat");
  boss.after(ticks, () => stance(boss, "threat", false));
}

// ------------------------------------------------------------------------------------------------------------ Gruftkönig
const SOUL = 0x7fe8ff;
const king = kind => voice("crypt_king", kind);
const GHOST = { color: SOUL, sprite: "fire", glow: true, charge: ["particle.soul_escape", 2.5, 0.7], strike: [["GLASS_BREAK", 2, 0.5], ["particle.soul_escape", 2.5, 0.4]] };

mini("crypt_king", {
  speed: [0.27, 0.31], color: SOUL, element: "shadow", music: "dark", weapon: { id: "kingdomsatwar:nightsteel_sword", chance: 0.12 }, immune: ["poison"],
  melee: { clip: "hieb", damage: 9, rage: ill("wither", 60) },
  aura: { sprite: "fire", glow: true, color: SOUL, lift: 0.8, every: 16, size: 0.18 },
  wakes: { clip: "ruf", look: { ...GHOST, sprite: "soul" }, sound: [[king("ambient"), 2.5, 0.85], ["particle.soul_escape", 2, 0.6]] },
  rages: { look: GHOST, sound: [[king("hurt"), 2.2, 0.7], [king("ambient"), 2.2, 0.75]] },
  attacks: [
    // Leibgarde: zwei (in Rage drei) Gerippe mit Eisenschwertern
    call("raise", { ...GHOST, charge: [king("chant"), 2, 1], strike: [["ZOMBIE_VILLAGER_CURE", 1, 0.5], [king("step"), 2, 0.85]] }, {
      clip: "raise", id: "minecraft:skeleton", count: 2, max: 4, windup: 28, rest: [380, 80], near: 2, far: 4.5, gear: () => ({ Mainhand: new ItemStack("minecraft:iron_sword") }),
      also: { tick(boss, target, t, run) {
        if (t === 20) for (const at of run.spots) fx.stand(boss.dimension, "hand", at, { width: 1, height: 1.3, ticks: 16, rise: 0.3 });
        if (t === 28) for (const at of run.spots) {
          fx.burst(boss.dimension, "soul", { ...at, y: at.y + 0.8 }, { n: 14, radius: 0.5, speed: 1, lift: 0.8, ticks: 24, color: SOUL, glow: true });
          fx.burst(boss.dimension, "dust", { ...at, y: at.y + 0.2 }, { n: 10, radius: 0.3, speed: 3, color: 0x77553b });
        }
      } },
    }),
    // Seelenspalter: Der Bogen leuchtet am Boden, dann fährt die Klinge hindurch
    strike({
      name: "cleave", clip: "cleave", hit: 14, ticks: 26, warn: 12, arc: 55, radius: 5, tall: 3.5, damage: 12, push: [0.8, 0.3], cooldown: 85, weight: when(5, { far: 4.5 }), afflict: ill("wither", 80),
      sound: boss => play(boss, [["PLAYER_ATTACK_SWEEP", 2, 0.6], ["particle.soul_escape", 2, 0.5]]),
      start: boss => play(boss, ["particle.soul_escape", 2, 1.2]),
      at: { 14(boss) {
        const a = Math.atan2(boss.forward.z, boss.forward.x);
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + 1.1 }, 2, 5.2, 7, { color: SOUL, angle: -boss.yaw });
        fx.sector(boss.dimension, "fire", { ...boss.pos, y: boss.pos.y + 0.6 }, a - 0.95, a + 0.95, 1.5, 4.8, { n: 26, glow: true, color: SOUL, grow: 3, ticks: 12, height: 1 });
      } },
    }),
    // Grabeskälte: Ein Kreis um ihn füllt sich, dann kriecht der Frost in die Glieder
    nova("chill", { ...GHOST, charge: [GHOST.charge, ["POWDER_SNOW_STEP", 2, 0.5]] }, { clip: "chill", radius: 5.5, windup: 20, damage: 7, knock: 0.2, up: 0.1, rest: [120, 40], hit: both(ill("slowness", 70, 1), e => cool(e, 140, 60)) }),
    // Pfad der Knochen (Rage)
    rift("bones", { ...GHOST, charge: ["WARDEN_DIG", 1.6, 0.9], strike: [king("hurt"), 1.4, 0.9] }, { clip: "bones", shape: "bone", segments: 8, damage: 8, up: 0.6, rest: [160, 40], rage: true }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Runenwächter
const RUNE = 0x6ff4ff;
const RUNES = { color: RUNE, sprite: "glow", charge: [["IRON_GOLEM_REPAIR", 2, 0.5], ["BEACON_POWER_SELECT", 1.4, 1.4]], strike: [["GENERIC_EXPLODE", 1.6, 0.5], ["IRON_GOLEM_DAMAGE", 2, 0.5]] };
const warding = boss => boss.attack?.name === "ward" && boss.t < 80;

mini("rune_warden", {
  speed: [0.24, 0.28], color: RUNE, element: "earth", music: "magic", immune: ["poison"], arm: 1.5,
  melee: { clip: "hieb", hit: 4, damage: 12, push: [0.3, 0.45], sound: ["IRON_GOLEM_ATTACK", 1.4, 0.6] },
  aura: { sprite: "glow", color: RUNE, lift: 0.4, every: 14, size: 0.16 },
  wakes: { clip: "ruf", look: RUNES, sound: [["BEACON_ACTIVATE", 2.5, 0.6], ["IRON_GOLEM_REPAIR", 2, 0.5], [voice("rune_warden", "ambient"), 2.4, 0.85]] },
  rages: { look: { color: RUNE, sprite: "spark" }, sound: [["BEACON_POWER_SELECT", 2.5, 0.5], [voice("rune_warden", "hurt"), 2.4, 0.75]] },
  // im Runenwall kommt nur ein Viertel durch, und wer nah steht, bekommt einen Schlag zurück
  guard(boss, hit) {
    if (!warding(boss)) return undefined;
    const { attacker } = hit;
    if (attacker && !hit.quiet && boss.age - (boss.data.zap ?? -9) >= 5 && flat(attacker.location, boss.pos) < 6) {
      boss.data.zap = boss.age;
      boss.after(1, () => {
        if (!alive(attacker) || !boss.foes.is(attacker)) return;
        fx.arc(boss.dimension, boss.center, middle(attacker), { color: RUNE });
        play(boss, ["AMETHYST_BLOCK_RESONATE", 1.6, 1.6]);
        boss.hit([attacker], { damage: 4, push: [0.9, 0.35] });
      });
    }
    return hit.amount * 0.25;
  },
  attacks: [
    // Runenbeben
    nova("slam", RUNES, { clip: "slam", radius: 5, windup: 18, damage: 11, knock: 0.6, up: 0.75, weight: 5, rest: [100, 40] }),
    // Runenblick: Die Linie wird fest, dann brennt der Strahl – einmal zur Seite, und er geht vorbei
    attack({
      name: "beam", clip: "beam", ticks: 44, cooldown: 160, turn: 24, turnRate: 14, steady: true, weight: when(4, { near: 4.5, far: 20, angle: 90 }),
      start: boss => play(boss, [["BEACON_AMBIENT", 2.5, 1.4], ["GUARDIAN_ATTACK", 1.6, 0.6]]),
      tick(boss, target, t, run) {
        const { dimension } = boss, from = boss.mouth;
        if (t < 24 || !run.aim) run.aim = middle(target);
        const d = { x: run.aim.x - from.x, y: run.aim.y - from.y, z: run.aim.z - from.z }, l = Math.hypot(d.x, d.y, d.z) || 1;
        const dir = { x: d.x / l, y: d.y / l, z: d.z / l };
        const far = Math.max(1, wallAt(dimension, from, dir, 24) ?? 24);
        const to = { x: from.x + dir.x * far, y: from.y + dir.y * far, z: from.z + dir.z * far };
        const locked = t >= 24;
        if (t < 32) {
          if (t % 3 === 0) fx.line(dimension, "glow", from, to, { n: far * (locked ? 2.4 : 1.2), color: locked ? 0xffffff : RUNE, size: locked ? 0.16 : 0.1, ticks: 5, spread: 0.02 });
          if (t === 24) play(boss, ["BEACON_POWER_SELECT", 2, 1.8]);
          return;
        }
        if (t !== 32) return;
        fx.line(dimension, "glow", from, to, { n: far * 3.4, color: RUNE, size: 0.7, ticks: 12, spread: 0.06 });
        fx.line(dimension, "glow", from, to, { n: far * 2, color: 0xffffff, size: 0.35, ticks: 9, spread: 0.02 });
        fx.burst(dimension, "spark", to, { n: 20, speed: 5 });
        play(boss, [["BEACON_DEACTIVATE", 2.5, 1.6], ["TRIDENT_THUNDER", 0.8, 1.8]]);
        const near = stands((l, e) => {
          const m = midst(l, e), s = Math.min(far, Math.max(0, (m.x - from.x) * dir.x + (m.y - from.y) * dir.y + (m.z - from.z) * dir.z));
          return Math.hypot(m.x - from.x - dir.x * s, (m.y - from.y - dir.y * s) * 0.6, m.z - from.z - dir.z * s) < 0.85;
        });
        boss.hit(boss.foes.all().filter(near), { damage: 12, push: [0.7, 0.3], from, afflict: ill("slowness", 40, 1) });
      },
    }),
    // Runenfallen: Zeichen am Boden, die nach anderthalb Sekunden hochgehen
    attack({
      name: "mines", clip: "mines", ticks: 42, cooldown: 180, turn: 10, weight: when(4, { far: 18 }),
      start(boss, target, run) {
        const l = target.location;
        run.spots = [footing(boss, l) ?? { ...l }, ...places(boss, l, (boss.phase > 1 ? 7 : 5) - 1, 1.8, 4.8, { apart: 2.6 })];
        run.once = new Set();
        for (const at of run.spots) {
          fx.circle(boss.dimension, at, 1.6, 30, { color: RUNE });
          fx.flat(boss.dimension, "glyph", at, 1.4, 1.4, 31, { color: RUNE, spin: 40 });
        }
        play(boss, [["ENCHANTMENT_TABLE_USE", 2, 0.6], ["BEACON_POWER_SELECT", 1.2, 1.2]]);
      },
      tick(boss, target, t, run) {
        if (t !== 30) return;
        play(boss, [["GENERIC_EXPLODE", 1.2, 1.3], ["AMETHYST_BLOCK_BREAK", 2, 0.6]]);
        for (const at of run.spots) {
          fx.pillar(boss.dimension, at, 1.1, 3.5, 14, RUNE);
          fx.burst(boss.dimension, "spark", { ...at, y: at.y + 0.5 }, { n: 8, radius: 0.5, speed: 4 });
          boss.hit(boss.around(at, 1.6, 3), { damage: 9, push: [0, 0.85], from: at, once: run.once });
        }
      },
    }),
    // Runenwall (Rage): Drei Bänder kreisen um ihn, am Ende entlädt er sich
    attack({
      name: "ward", clip: "ward", ticks: 92, cooldown: 290, phase: 2, turn: 0, steady: true, weight: when(3, { far: 10 }),
      start: boss => play(boss, [["BEACON_ACTIVATE", 2, 1.5], ["ANVIL_PLACE", 1.4, 0.5]]),
      tick(boss, target, t) {
        const { dimension, body } = boss, r = body.width * 0.5 + 0.9;
        if (t < 80) {
          if (t % 8 === 0) for (let band = 0; band < 3; band++) fx.ring(dimension, "glow", { ...boss.pos, y: boss.pos.y + body.height * (0.25 + band * 0.28) }, r, { n: 12, spin: band % 2 ? -260 : 260, ticks: 11, size: 0.24, color: RUNE });
          if (t % 20 === 10) play(boss, ["BEACON_AMBIENT", 1.6, 1.8]);
          if (t === 62) fx.circle(dimension, boss.ground(boss.pos, 2, 4), 6.5, 18, { color: RUNE });
          return;
        }
        if (t !== 80) return;
        const c = boss.ground(boss.pos, 2, 4);
        fx.wave(dimension, c, 1, 6.7, 9, { color: RUNE, sprite: "spark" });
        fx.burst(dimension, "spark", boss.center, { n: 50, radius: 1.2, speed: 8 });
        play(boss, [["BEACON_DEACTIVATE", 2.5, 0.8], ["GENERIC_EXPLODE", 1.4, 0.8]]);
        boss.shake(22, 0.5, 12);
        boss.hit(boss.around(c, 6.5, 3), { damage: 8, push: [1.3, 0.5], from: c });
      },
    }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Troll-Vater
const MOSS = 0xb8b44a;
const troll = kind => voice("cave_troll", kind);
const DUST = { sprite: "dust" };
/** Über den Händen eines Riesen. */
const overhead = high => boss => boss.point(0, boss.body.height * high, boss.body.width * 0.15);

mini("troll_father", {
  speed: [0.26, 0.3], color: MOSS, element: "earth", music: "beast", voice: voice("cave_troll", "").slice(0, -1), arm: 1.6, snore: [troll("snore"), 1.6, 0.8],
  melee: { clip: "attack", hit: 7, ticks: 19, damage: 14, push: [0.8, 0.3], sound: ["PLAYER_ATTACK_SWEEP", 1.6, 0.5] },
  wakes: { clip: "ruf", look: DUST, sound: [[troll("roar"), 2.5, 0.8]] },
  rages: { clip: "roar", look: DUST, sound: [[troll("roar"), 3, 0.75]] },
  attacks: [
    // Felsbrocken: aus dem Boden gerissen, über den Kopf gestemmt, geworfen
    attack({
      name: "boulder", clip: "boulder", ticks: 36, cooldown: 130, turn: 22, turnRate: 14, weight: when(5, { near: 5.5, far: 24 }),
      start(boss, target, run) {
        play(boss, [["STONE_BREAK", 2, 0.5], [troll("ambient"), 2, 0.6]]);
        fx.burst(boss.dimension, "dust", boss.point(0, 0.3, boss.body.width * 0.7), { n: 22, radius: 0.6, speed: 3 });
        run.rock = undefined;
      },
      tick(boss, target, t, run) {
        if (t === 8) run.rock = hoist(boss, "kingdomsatwar:troll_boulder", b => (b.t < 15 ? b.point(0, 0.4 + (b.t - 8) * b.body.height * 0.14, b.body.width * 0.75) : overhead(1.08)(b)));
        if (t !== 22) return;
        run.rock?.drop();
        play(boss, [["PLAYER_ATTACK_SWEEP", 2, 0.4], [troll("smash"), 1.4, 0.5]]);
        hurl(boss, "brocken", overhead(1.08)(boss), target, 1.15, 11, { split: boss.phase > 1 });
      },
      stop: (boss, run) => run.rock?.drop(),
    }),
    // Stampfen: vier Risse laufen von ihm fort
    nova("stomp", { ...DUST, color: MOSS, charge: [troll("ambient"), 2, 0.5], strike: [["GENERIC_EXPLODE", 1.8, 0.45], [troll("smash"), 2.5, 0.5]] }, {
      clip: "stomp", radius: 6, windup: 18, damage: 10, knock: 0.7, up: 0.7, weight: 5, rest: [90, 40], hit: ill("slowness", 50, 1),
      also: { at: { 18(boss, target, run) {
        for (const a of [45, 135, 225, 315]) crackle(boss, run.at, boss.yaw + a, 1.2, 7, 0xff9a3a);
        crumble(boss, run.at, 6);
      } } },
    }),
    // Gebrüll: Wer es hört, wird schwach, und Steine lösen sich von der Decke
    attack({
      name: "roar", clip: "roar", ticks: 40, cooldown: 250, turn: 8, weight: when(3, { far: 14 }),
      start: boss => play(boss, [troll("ambient"), 2, 0.7]),
      tick(boss, target, t, run) {
        if (t === 10) {
          const c = boss.ground(boss.pos, 2, 4);
          play(boss, [troll("roar"), 3, 0.75]);
          boss.shake(26, 0.6, 20);
          fx.wave(boss.dimension, c, 1, 9, 10, { color: 0xd8d0b0, sprite: "cloud" });
          crumble(boss, c, 9);
          for (const e of boss.around(c, 9, 4)) {
            boss.hit([e], { push: [0.45, 0.15], afflict: both(ill("slowness", 100, 1), ill("weakness", 100)) });
            boss.join(e);
          }
          const count = boss.phase > 1 ? 7 : 5;
          run.spots = boss.around(c, 16, 6).slice(0, 3).map(e => footing(boss, e.location) ?? { ...e.location });
          run.spots.push(...places(boss, c, count - run.spots.length, 2.5, 9.5));
          for (const at of run.spots) fx.circle(boss.dimension, at, 1.5, 26, { color: 0x8a7a68 });
        }
        if (t === 22 && run.spots) {
          for (const at of run.spots) rockfall(boss, at, 6);
          play(boss, ["GRAVEL_BREAK", 2, 0.5]);
        }
      },
    }),
    // Wirbel (Rage): Mit ausgestreckten Armen dreht er sich auf sein Ziel zu
    whirl({ name: "spin", clip: "spin", ready: 10, last: 50, radius: 3.6, every: 6, damage: 7, push: [1, 0.35], speed: 0.75, cooldown: 230, phase: 2, weight: when(4, { far: 8 }), sound: ["PLAYER_ATTACK_SWEEP", 1.8, 0.5], start: boss => play(boss, [troll("ambient"), 2, 0.8]) }),
  ],
});

/** Wirbel: `ready` Ticks holt er aus, dann dreht er sich `last` Ticks und geht dabei auf das Ziel zu; alle `every` Ticks trifft er jeden im Umkreis einmal. */
function whirl({ ready, last, radius, every, damage, push, speed, sound, color, ...more }) {
  return attack({
    ticks: ready + last + 6, turn: ready, holds: false, steady: true,
    tick(boss, target, t, run) {
      if (t < ready) {
        boss.stop();
        if (t === 0) fx.circle(boss.dimension, boss.ground(boss.pos, 2, 4), radius, ready, { color: boss.color });
        return;
      }
      if (t >= ready + last) return boss.stop();
      const d = toward(boss.pos, target.location, boss.forward), step = flat(target.location, boss.pos) > 1.4 ? boss.def.stride(boss) * speed * boss.speed : 0;
      boss.yaw += 40;
      boss.head = boss.yaw;
      boss.vel = { x: d.x * step, y: 0, z: d.z * step };
      if ((t - ready) % every === 0) {
        run.once = new Set();
        play(boss, sound);
        fx.flat(boss.dimension, "slash", { ...boss.pos, y: boss.pos.y + boss.body.height * 0.4 }, radius * 0.7, radius, every + 2, { color: 0xf0ece0, spin: -720, angle: rand(0, 360), alpha: 0.7 });
        fx.ring(boss.dimension, "dust", boss.pos, radius * 0.8, { n: 12, spin: 300, ticks: 10, size: 0.35 });
      }
      boss.hit(boss.around(boss.pos, radius, 3), { damage, push, once: run.once });
    },
  }, more);
}

// ------------------------------------------------------------------------------------------------------------ Minotaurus
const BLOOD = 0xc23a22;
const bull = kind => voice("minotaur", kind);
const RED = { color: BLOOD, sprite: "dust" };

mini("minotaur", {
  speed: [0.27, 0.31], color: BLOOD, element: "earth", music: "beast", snore: [bull("snore"), 1.6, 1], arm: 1.6,
  melee: { clip: "attack", hit: 8, ticks: 20, damage: 13, push: [0.5, 0.3], sound: ["PLAYER_ATTACK_SWEEP", 1.6, 0.55] },
  wakes: { clip: "ruf", look: { sprite: "smoke", color: 0xb8b0a8 }, sound: [[bull("roar"), 2.5, 1]] },
  rages: { look: RED, sound: [[bull("roar"), 3, 0.85]] },
  // benommen nach dem Aufprall: Jeder Treffer zählt anderthalbfach
  guard: (boss, hit) => (boss.data.reels > boss.age ? hit.amount * 1.5 : undefined),
  attacks: [
    // Hornstoß: Er scharrt, die Bahn glüht (zehn Ticks vor dem Start steht sie fest), dann stürmt er dreißig Ticks geradeaus – gegen eine Wand gelockt taumelt er drei Sekunden
    charge({
      name: "charge", clip: "charge", aim: 26, lock: 16, run: 30, speed: 0.82, wide: 1.35, damage: 15, push: [1.6, 0.6], stun: 60, cooldown: 145, weight: when(6, { near: 5, far: 22 }), trail: "dust", over: 25,
      sound: [bull("roar"), 2.5, 1.05], step: [bull("step"), 1.6, 1], afflict: (e, boss) => boss.sound("PLAYER_ATTACK_KNOCKBACK", 2, 0.6),
      start: boss => play(boss, [bull("ambient"), 2.2, 1]),
      tick(boss, target, t, run) {
        if (run.phase === "aim" && t % 8 === 0) {
          play(boss, [bull("step"), 1.2, 0.9]);
          fx.burst(boss.dimension, "dust", boss.point(-0.5, 0.1, -0.4), { n: 8, radius: 0.2, speed: 3 });
        }
        if (t === 16) play(boss, [bull("hurt"), 2.2, 0.8]);
      },
      wall(boss) {
        boss.data.reels = boss.age + 60;
        boss.gesture("stun");
        play(boss, [["ZOMBIE_ATTACK_WOODEN_DOOR", 2.2, 0.5], ["ANVIL_LAND", 1.2, 0.6], [bull("hurt"), 2, 0.75]]);
        fx.burst(boss.dimension, "dust", boss.point(0, 1.4, 1), { n: 34, radius: 0.6, speed: 5, size: 0.45 });
        boss.during(60, i => i % 12 === 0 && fx.ring(boss.dimension, "star", boss.point(0, boss.body.height + 0.2, 0), 0.7, { n: 6, spin: 240, ticks: 12, size: 0.24, color: 0xffe08a }));
      },
    }),
    whirl({ name: "whirl", clip: "whirl", ready: 12, last: 40, radius: 3.4, every: 8, damage: 8, push: [0.9, 0.3], speed: 0.7, cooldown: 155, weight: when(4, { far: 5 }), sound: ["PLAYER_ATTACK_SWEEP", 1.8, 0.55], start: boss => play(boss, [bull("hurt"), 2, 0.9]) }),
    // Hufschlag: nur, wer am Boden steht – springen hilft
    attack({
      name: "stomp", clip: "stomp", ticks: 36, cooldown: 120, turn: 14, weight: when(4, { far: 7 }),
      start(boss, target, run) {
        run.at = boss.ground(boss.pos, 2, 4);
        fx.circle(boss.dimension, run.at, 7, 20, { color: BLOOD, sprite: "dust" });
        play(boss, [bull("ambient"), 2, 0.9]);
      },
      tick(boss, target, t, run) {
        // (er trifft, wenn man ihn bei sich sieht)
        if (t === 20 + fx.DELAY) boss.hit(boss.around(run.at, 7, 1).filter(e => !over(e, run.at.y, Infinity)), { damage: 9, push: [0.6, 0.6], from: run.at, afflict: ill("slowness", 40, 1) });
        if (t !== 20) return;
        play(boss, [["GENERIC_EXPLODE", 1.6, 0.5], [bull("step"), 2.5, 0.75]]);
        boss.shake(24, 0.6, 14);
        fx.wave(boss.dimension, run.at, 0.8, 7.2, 10, { color: BLOOD, sprite: "dust" });
        fx.flat(boss.dimension, "cracks", run.at, 2.5, 5, 40, { color: 0x6a3020, glow: false });
      },
    }),
    attack({
      name: "roar", clip: "roar", ticks: 34, cooldown: 250, phase: 2, turn: 8, weight: when(5, { far: 12 }),
      start: boss => play(boss, [bull("ambient"), 2.2, 0.95]),
      tick(boss, target, t) {
        if (t !== 10) return;
        const c = boss.ground(boss.pos, 2, 4);
        play(boss, [bull("roar"), 3, 0.85]);
        boss.shake(26, 0.6, 20);
        fx.wave(boss.dimension, c, 1, 10, 11, { color: BLOOD, sprite: "cloud" });
        for (const e of boss.around(c, 10, 4)) {
          boss.hit([e], { push: [0.45, 0.12], afflict: both(ill("slowness", 100, 1), ill("weakness", 100)) });
          boss.join(e);
        }
      },
    }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Nekromant
const GREEN = 0x5cff7a;
const necro = kind => voice("necromancer", kind);
const FLAME = { color: GREEN, sprite: "fire", glow: true };
defineShot("totenfeuer", {
  entity: "kingdomsatwar:monster_shot", look: 22, size: 0.7, radius: 1, seconds: 3, trail: undefined, push: 0.2, sound: ["particle.soul_escape", 1.6, 1.2], hit: (e, s) => both(ill("wither", s * 20), ill("weakness", s * 20))(e),
  burst: ({ boss }, at) => fx.burst(boss.dimension, "fire", at, { n: 20, radius: 0.4, speed: 3.2, color: GREEN, glow: true }),
  fly: shot => shot.age % 3 === 0 && fx.burst(shot.boss.dimension, "fire", shot.at, { n: 3, radius: 0.15, speed: 0.3, size: 0.26, ticks: 10, color: GREEN, glow: true }),
});
const HELMETS = ["iron_helmet", "leather_helmet", "chainmail_helmet", "chainmail_helmet"];
/** So tief (Blöcke) liegt ein Toter, wenn der Ruf ihn erreicht, und so lange (Ticks) steigt er; solange ihn die Erde hält, trifft ihn nichts. */
const DEPTH = 1.7, RISE = 20, buried = new Set();
onDamage("Totenruf", 3, hit => {
  if (buried.has(hit.target?.id)) hit.cancel = true;
});
function lift({ e, at }, k) {
  if (e.isValid) e.teleport({ x: at.x, y: at.y - DEPTH * (1 - k / RISE), z: at.z });
}
/** Er steht auf seinem Grab und geht los – auch wenn der Ruf mittendrin abbricht. */
function release(run) {
  for (const one of run.rising ?? []) {
    if (buried.delete(one.e.id)) lift(one, RISE);
  }
  run.rising = [];
}
const dead = boss => (boss.phase > 1 ? 7 : 5);
/** Die Stellen, aus denen Tote steigen: die Gräber seines Friedhofs in der Nähe des Ziels, sonst irgendwo ringsum. */
function graves(boss, target, n) {
  const l = target.location, near = [];
  for (const [x, y, z] of boss.data.keep?.graves ?? []) {
    const at = { x: x + 0.5, y, z: z + 0.5 }, d = flat(at, l);
    if (flat(at, boss.pos) < 18 && d > 2.5 && d < 13) near.push([d, at]);
  }
  const chosen = near.sort((a, b) => a[0] - b[0]).slice(0, Math.max(n + 3, 6)).sort(() => Math.random() - 0.5).slice(0, n).map(([, at]) => footing(boss, { ...at, y: at.y + 0.5 }) ?? at);
  return chosen.length >= n ? chosen : [...chosen, ...places(boss, l, n - chosen.length, 3, 6, { apart: 1.5 })];
}

/** Auf dem Totenacker (Bauwerk „graveyard“) merkt er sich dessen Gräber: drei Reihen beiderseits des Wegs, zwei neben der Gruft (Graveyard in Java). */
const TOMBS = [...[6, 2, -2].flatMap(z => [-11, -8, -5, 5, 8, 11].map(x => [x, z])), ...[-7, -11].flatMap(z => [-11, -8, 8, 11].map(x => [x, z]))];
on("person_placed", ({ entity, place, details }) => {
  const boss = entity?.isValid && entity.typeId === "kingdomsatwar:necromancer" && place?.kind === "graveyard" && bossOf(entity);
  if (!boss) return;
  const turns = (((Math.round((details?.yaw ?? 0) / 90) % 4) + 4) % 4), turned = (x, z, n = turns) => (n ? turned(-z, x, n - 1) : [x, z]);
  boss.data.keep = { ...boss.data.keep, graves: TOMBS.map(([x, z]) => turned(x, z + 1)).map(([x, z]) => [place.x + x, place.y, place.z + z]) };
  boss.dirty = true;
});

mini("necromancer", {
  speed: [0.25, 0.29], color: GREEN, element: "shadow", music: "dark", immune: ["wither", "poison"],
  melee: undefined,
  aura: { sprite: "fire", glow: true, color: GREEN, lift: 0.7, every: 12, size: 0.18 },
  wakes: { clip: "ruf", look: FLAME, sound: [[necro("laugh"), 2.2, 1], ["particle.soul_escape", 2, 0.6]] },
  rages: { look: FLAME, sound: [[necro("ambient"), 2, 0.85], [necro("laugh"), 2.4, 0.9]] },
  // er bleibt auf Abstand: zu nah weicht er zurück, zu weit kommt er nach; wer ihm auf den Leib rückt, bekommt den Stab
  move(boss, target) {
    const d = flat(target.location, boss.pos), step = boss.def.stride(boss) * boss.speed;
    if (d < 2.4 + boss.body.width * 0.5 && boss.age >= (boss.data.next ?? 0)) {
      boss.data.next = boss.age + 30;
      return boss.startAttack(boss.def.attacks[0], target);
    }
    if (boss.age % 10 === 0) boss.data.seen = boss.sees(target);
    if (d > 13 || boss.data.seen === false) return void boss.chase(target, { stopAt: 6, speed: boss.def.stride(boss), turnRate: 12 });
    boss.turnTo(target.location, 12);
    if (d >= 5.5) return boss.stop();
    const away = toward(target.location, boss.pos, boss.forward);
    boss.data.side ??= Math.random() < 0.5 ? 1 : -1;
    if (boss.age % 20 === 0 && !roomy(boss, { x: boss.pos.x + away.x * 2, y: boss.pos.y, z: boss.pos.z + away.z * 2 })) boss.data.side *= -1;
    const way = spin(away, boss.data.side * 0.7);
    boss.vel = { x: way.x * step * 1.1, y: 0, z: way.z * step * 1.1 };
  },
  attacks: [
    strike({ name: "stab", clip: "attack", hit: 7, lands: 0, ticks: 17, spot: [0, 1, 1.2], radius: 2.1, tall: 2, damage: 7, push: [0.9, 0.3], cooldown: 0, weight: 0, sound: ["PLAYER_ATTACK_SWEEP", 1.4, 0.8] }),
    // Totenruf: An den Gräbern glüht es, dann kriechen sie hervor – jeder dritte ein Gerippe
    attack({
      name: "raise", clip: "raise", ticks: 54, cooldown: 340, turn: 20, weight: boss => (boss.minionCount() <= dead(boss) - 2 ? 4 : 0),
      start(boss, target, run) {
        run.spots = graves(boss, target, Math.min(boss.phase > 1 ? 4 : 3, dead(boss) - boss.minionCount()));
        run.rising = [];
        fx.castCircle(boss.dimension, boss.ground(boss.pos, 2, 4), 2.2, 30, GREEN);
        for (const at of run.spots) fx.circle(boss.dimension, at, 0.9, 24, { color: GREEN });
        play(boss, [[necro("chant"), 2, 1], ["particle.soul_escape", 2, 0.5]]);
      },
      tick(boss, target, t, run) {
        const { dimension } = boss;
        if (t < 24) {
          if (t % 6 === 0) for (const at of run.spots) fx.burst(dimension, "dust", { ...at, y: at.y + 0.1 }, { n: 5, radius: 0.4, speed: 2 });
          if (t % 8 === 4 && run.spots.length) boss.sound("ROOTED_DIRT_BREAK", 1.2, 0.6, run.spots[t % run.spots.length]);
          if (t === 14) for (const at of run.spots) fx.stand(dimension, "hand", at, { width: 0.9, height: 1.2, ticks: 20, rise: 0.35 });
          return;
        }
        // Zwanzig Ticks lang steigen sie aus der Erde, dann gehen sie los
        const k = t - 24;
        if (k > 0 && k < RISE) {
          for (const one of run.rising) lift(one, k);
          if (k % 3 === 0) for (const at of run.spots) fx.burst(dimension, "dust", { ...at, y: at.y + 0.1 }, { n: 5, radius: 0.4, speed: 2 });
        }
        if (k === RISE) release(run);
        if (k !== 0) return;
        play(boss, ["ZOMBIE_VILLAGER_CURE", 1, 0.5]);
        run.spots.forEach((at, i) => {
          const e = servant(boss, i % 3 === 1 ? "minecraft:skeleton" : "minecraft:zombie", { ...at, y: at.y - DEPTH }, target, { gear: () => ({ Head: new ItemStack(`minecraft:${HELMETS[Math.floor(Math.random() * HELMETS.length)]}`) }), setup: e => e.addEffect("slowness", RISE + 4, { amplifier: 9, showParticles: false }) });
          if (e) {
            buried.add(e.id);
            run.rising.push({ e, at });
          }
          fx.column(dimension, "fire", at, 0.6, 1.9, { n: 20, color: GREEN, glow: true });
        });
      },
      stop: (boss, run) => release(run),
    }),
    // Seelenblitze: drei nacheinander
    volley({
      name: "bolt", clip: "bolt", shot: "totenfeuer", first: 12, every: 6, count: 3, speed: 0.85, damage: boss => (boss.phase > 1 ? 7 : 6), lead: 6, spread: 0.02, ticks: 32, cooldown: 65, where: "ground", weight: when(5, { near: 3.5, far: 22 }),
      sound: ["particle.soul_escape", 1.6, 1.3], start: boss => play(boss, [necro("cast"), 1.8, 1]),
      tick: (boss, target, t) => t < 12 && t % 3 === 0 && sparks(boss, FLAME, boss.mouth, { n: 3, radius: 0.2, speed: -0.6, size: 0.24 }),
    }),
    // Griff aus dem Grab: Knochenhände packen, wer im Kreis stehen bleibt
    attack({
      name: "grasp", clip: "grasp", ticks: 32, cooldown: 160, turn: 18, weight: when(4, { far: 20 }),
      start(boss, target, run) {
        run.at = footing(boss, target.location) ?? { ...target.location };
        fx.circle(boss.dimension, run.at, 2.2, 18, { color: GREEN, sprite: "dust" });
        play(boss, [necro("cast"), 1.6, 0.9]);
        boss.sound("WARDEN_DIG", 1, 1.3, run.at);
      },
      tick(boss, target, t, run) {
        if (t !== 18) return;
        for (let i = 0; i < 5; i++) {
          const a = i * Math.PI / 2 + 0.4, r = i === 4 ? 0 : 1.1, at = footing(boss, { x: run.at.x + Math.cos(a) * r, y: run.at.y + 0.5, z: run.at.z + Math.sin(a) * r });
          if (at) fx.stand(boss.dimension, "hand", at, { width: i === 4 ? 1.5 : 1.1, height: i === 4 ? 1.9 : 1.4, ticks: 24 });
        }
        boss.sound("BONE_BLOCK_BREAK", 1.6, 0.6, run.at);
        boss.sound("EVOKER_FANGS_ATTACK", 1.2, 0.7, run.at);
        boss.hit(boss.around(run.at, 2.2, 2.5), { damage: 7, from: run.at, afflict: ill("slowness", 45, 4) });
      },
    }),
    // Schattenschritt: Kommt man ihm zu nah, ist er anderswo
    attack({
      name: "blink", clip: "blink", ticks: 16, cooldown: 120, turn: 0, weight: when(6, { far: 4.5 }),
      start: boss => play(boss, ["ILLUSIONER_MIRROR_MOVE", 1.6, 0.6]),
      tick(boss, target, t) {
        if (t < 6) return void (t % 2 === 0 && sparks(boss, FLAME, boss.center, { n: 8, radius: 0.6, speed: 1 }));
        if (t !== 6) return;
        let best, most = -1;
        for (let i = 0; i < 14; i++) {
          const a = rand(0, Math.PI * 2), r = rand(7, 12), l = target.location;
          const at = footing(boss, boss.inside({ x: l.x + Math.cos(a) * r, y: l.y + 1, z: l.z + Math.sin(a) * r }, 22), 2, 5);
          if (!at || !roomy(boss, at)) continue;
          const score = flat(at, l) - flat(at, boss.arena) * 0.2;
          if (score > most) [best, most] = [at, score];
        }
        if (best) blink(boss, best, { sprite: "smoke", sound: ["ENDERMAN_TELEPORT", 1, 0.5] });
      },
    }),
    // Seelenernte (Rage): Er zieht das Leben aus seinen Toten
    attack({
      name: "harvest", clip: "harvest", ticks: 44, cooldown: 390, phase: 2, turn: 0, weight: boss => (boss.minionCount() >= 2 ? 3 : 0),
      start: boss => play(boss, [[necro("ambient"), 2, 0.9], ["particle.soul_escape", 2, 0.4]]),
      tick(boss, target, t) {
        const servants = [...boss.minions].map(id => boss.known(id)).filter(Boolean);
        if (t < 30) {
          if (t % 5 === 0) for (const e of servants) {
            fx.line(boss.dimension, "fire", middle(e, 0.65), boss.center, { n: 8, color: GREEN, glow: true, size: 0.24, ticks: 9, spread: 0.3 });
            fx.burst(boss.dimension, "soul", middle(e, 0.65), { n: 2, radius: 0.3, speed: 0.6, lift: 0.8, ticks: 22, color: 0x9af0e8, glow: true });
            e.addEffect("slowness", 12, { amplifier: 9, showParticles: false });
          }
          return;
        }
        if (t !== 30) return;
        for (const e of servants) {
          fx.burst(boss.dimension, "soul", middle(e), { n: 10, radius: 0.4, speed: 1.4, lift: 0.6, ticks: 24, color: 0x9af0e8, glow: true });
          fx.burst(boss.dimension, "dust", middle(e), { n: 6, radius: 0.4, speed: 2.4, color: 0xe0dcc4 });
          boss.minions.delete(e.id);
          e.remove();
        }
        if (!servants.length) return;
        boss.mend(8 * servants.length);
        play(boss, ["ZOMBIE_VILLAGER_CURE", 1.2, 0.7]);
        fx.column(boss.dimension, "fire", boss.pos, 1, 2.4, { n: 40, color: GREEN, glow: true });
      },
    }),
  ],
});

// ------------------------------------------------------------------------------------------------------------ Zyklop
const AMBER = 0xf0b040;
const giant = kind => voice("cyclops", kind);
const EYE = 3.38;
const blinded = boss => boss.attack?.name === "blind";
/** Ein Geschoss ins Auge: von vorn (`v`: wohin es fliegt), in Augenhöhe. */
function shotInEye(boss, p, v) {
  const f = boss.forward;
  return (p.x - boss.pos.x) * f.x + (p.z - boss.pos.z) * f.z > 0.2 && v.x * f.x + v.z * f.z < 0 && Math.abs(p.y - boss.pos.y - EYE) < 0.75;
}
/** Ein Hieb ins Auge: von dort, wo sein Auge ist – oder aus seiner Faust heraus. */
function hitsEye(boss, { attacker, melee }) {
  const f = boss.forward;
  if (!attacker?.isValid || !melee) return false;
  if (boss.run?.held?.victim.id === attacker.id && !boss.run.held.free) return true;
  const l = attacker.location, eye = attacker.getHeadLocation?.().y ?? l.y + 1.6;
  return (l.x - boss.pos.x) * f.x + (l.z - boss.pos.z) * f.z > 0.6 && Math.abs(eye - boss.pos.y - EYE) < 0.9;
}

/** Sieht er schon nichts, oder ist er auf der Hut? (Nach jedem Treffer hält er das Auge eine Weile geschützt.) */
const wary = boss => blinded(boss) || boss.age < (boss.data.wary ?? 0);
/** Er ist geblendet: im nächsten Tick, denn mitten im Treffer ändert man nichts. */
function blindBy(boss, attacker) {
  boss.data.wary = boss.age + 440;
  boss.after(1, () => {
    if (boss.state !== "fight") return;
    const eye = boss.point(0, EYE, 0.9);
    fx.burst(boss.dimension, "drop", eye, { n: 18, radius: 0.3, speed: 3, color: 0xe8f4ff, lift: -8 });
    play(boss, [giant("blind"), 3, 1]);
    boss.startAttack(boss.def.attacks.find(a => a.name === "blind"), alive(attacker) && boss.foes.is(attacker) ? attacker : boss.target);
    if (attacker?.isValid && isPlayer(attacker)) emit("feat", { player: attacker, id: "adventure/nobody" });
  });
}
// Geschosse stehen in `guard` schon still, und was keinen Schaden macht, meldet das Spiel dort gar nicht – wie bei Odysseus genügt aber ein Schneeball. (Tränke,
// Zauberfläschchen und der Schwimmer der Angel sind auch in Java kein Treffer.)
const GENTLE = /potion|bottle|fishing|bobber/;
world.afterEvents.projectileHitEntity.subscribe(guard("Zyklop", event => {
  const boss = bossOf(event.getEntityHit()?.entity);
  if (boss?.def.id !== "kingdomsatwar:cyclops" || boss.state !== "fight" || wary(boss) || GENTLE.test(event.projectile?.typeId)) return;
  if (shotInEye(boss, event.location, event.hitVector)) blindBy(boss, event.source);
}));

mini("cyclops", {
  speed: [0.25, 0.29], color: AMBER, element: "earth", music: "beast", snore: [giant("snore"), 1.8, 1], arm: 1.8,
  melee: { clip: "hieb", hit: 8, ticks: 17, damage: 12, push: [0.9, 0.35], sound: ["PLAYER_ATTACK_SWEEP", 1.6, 0.55] },
  wakes: { clip: "ruf", look: { sprite: "smoke", color: 0xb8b0a8 }, sound: [[giant("roar"), 3, 1]] },
  rages: { look: DUST, sound: [[giant("roar"), 3, 0.85]] },
  // ein Treffer ins Auge blendet ihn; geblendet schadet ihm alles doppelt
  guard(boss, hit) {
    if (blinded(boss)) return hit.amount * 2;
    if (!wary(boss) && hitsEye(boss, hit)) blindBy(boss, hit.attacker);
    return undefined;
  },
  onReset(boss) {
    stance(boss, "blind", false);
    boss.data.wary = 0;
  },
  attacks: [
    attack({
      name: "boulder", clip: "boulder", ticks: 36, cooldown: 110, turn: 24, turnRate: 14, weight: when(5, { near: 5, far: 26 }),
      start(boss) {
        play(boss, [["STONE_BREAK", 2, 0.5], [giant("throw"), 1.6, 0.8]]);
        fx.burst(boss.dimension, "dust", boss.point(0.8, 0.3, 0.6), { n: 22, radius: 0.6, speed: 3 });
      },
      tick(boss, target, t, run) {
        if (t === 9) run.rock = hoist(boss, "kingdomsatwar:troll_boulder", b => (b.t < 17 ? b.point(0.9, 0.5 + (b.t - 9) * 0.45, 0.8) : b.point(0.75, 4.35, 0.1)));
        if (t !== 24) return;
        run.rock?.drop();
        play(boss, [[giant("throw"), 2.2, 1], ["PLAYER_ATTACK_SWEEP", 2, 0.4]]);
        hurl(boss, "brocken", boss.point(0.7, 4.2, 0.4), target, 1.2, 12, { split: boss.phase > 1 });
      },
      stop: (boss, run) => run.rock?.drop(),
    }),
    // Keulenschlag: Der Kreis liegt vor ihm und bleibt dort – er dreht sich nicht mehr mit
    attack({
      name: "smash", clip: "smash", ticks: 38, cooldown: 90, turn: 0, weight: when(5, { far: 5.9 }),
      start(boss, target, run) {
        boss.turnTo(target.location, 180);
        run.at = footing(boss, boss.point(0, 0.5, 3.2)) ?? boss.point(0, 0, 3.2);
        run.yaw = boss.yaw;
        fx.circle(boss.dimension, run.at, 2.2, 20, { color: AMBER, sprite: "dust" });
        play(boss, [giant("throw"), 1.8, 0.7]);
      },
      tick(boss, target, t, run) {
        if (t !== 20) return;
        fx.wave(boss.dimension, run.at, 0.4, 2.6, 7, { color: AMBER, sprite: "dust" });
        for (const a of [-32, 0, 32]) crackle(boss, run.at, run.yaw + a, 0.8, 4.5, 0xc08a40);
        play(boss, [[troll("smash"), 2.6, 0.55], ["GENERIC_EXPLODE", 1.4, 0.5]], run.at);
        boss.shake(22, 0.6, 12);
        crumble(boss, run.at, 6);
        boss.hit(boss.around(run.at, 2.2, 2.5), { damage: 13, push: [0.6, 0.75], from: run.at, afflict: ill("slowness", 40, 1) });
      },
    }),
    // Griff: Er hebt die Beute vor sein Auge – ein Hieb hinein, und er lässt los
    attack({
      name: "grab", clip: "grab", ticks: 70, lands: 10, cooldown: 180, turn: 10, turnRate: 14, steady: true, weight: when(4, { far: 4.2 }),
      start: boss => play(boss, [giant("ambient"), 2, 1.2]),
      tick(boss, target, t, run) {
        if (t === 10) {
          const reach = boss.point(0, 1, 1.9);
          const [caught] = boss.around(reach, 2.4, 2.5).sort((a, b) => flat(a.location, reach) - flat(b.location, reach));
          if (!caught) {
            play(boss, ["PLAYER_ATTACK_NODAMAGE", 1.6, 0.5]);
            boss.t = 58;                                          // danebengegriffen: Er steht offen da
            return;
          }
          const eye = (caught.getHeadLocation?.().y ?? caught.location.y + 1.6) - caught.location.y;
          run.held = hold(boss, caught, 46, { follow: () => boss.point(0.12, EYE - eye, 1.9), strength: 0.7, until: () => boss.attack?.name !== "grab" });
          boss.hurt(caught, 3);
          play(boss, [giant("ambient"), 2.4, 0.9]);
        }
        const victim = run.held?.victim;
        if (!victim || run.held.free || !alive(victim)) return void (t > 10 && t < 56 && run.held && (boss.t = 60));
        if (t === 26 || t === 42) {
          boss.hurt(victim, 5);
          fx.burst(boss.dimension, "drop", middle(victim), { n: 10, color: 0xc02020, speed: 2 });
          play(boss, ["PLAYER_HURT_SWEET_BERRY_BUSH", 1.6, 0.5]);
        }
        if (t !== 56) return;
        run.held.free = true;
        play(boss, [giant("throw"), 2.2, 1.1]);
        const away = spin(boss.forward, Math.random() < 0.5 ? 0.7 : -0.7);
        boss.after(1, () => boss.fling(victim, { x: away.x * 1.35, y: 0.75, z: away.z * 1.35 }));
      },
      stop(boss, run) {
        if (run.held) run.held.free = true;
      },
    }),
    // Felssturz (Rage): Er hämmert auf den Boden, bis die Decke nachgibt
    attack({
      name: "rockfall", clip: "rockfall", ticks: 44, cooldown: 230, phase: 2, turn: 8, weight: when(3, { far: 20 }),
      start(boss, target, run) {
        const l = target.location;
        run.spots = [footing(boss, l) ?? { ...l }, ...places(boss, l, 4, 1.8, 4.2)];
        run.spots.forEach((at, i) => fx.circle(boss.dimension, at, 1.4, 30 + i * 2, { color: AMBER }));
        play(boss, [giant("roar"), 2.6, 0.9]);
      },
      tick(boss, target, t, run) {
        if (t === 22) {
          const c = boss.point(0, 0.1, 1.4);
          fx.wave(boss.dimension, c, 0.5, 4, 8, { color: AMBER, sprite: "dust" });
          play(boss, [troll("smash"), 2.2, 0.6]);
          boss.shake(26, 0.6, 14);
          crumble(boss, boss.pos, 5);
        }
        const i = (t - 14) / 2;
        if (Number.isInteger(i) && run.spots[i]) rockfall(boss, run.spots[i], 7);
      },
    }),
    // Geblendet: Er taumelt umher und schlägt blind um sich
    attack({
      name: "blind", ticks: 140, cooldown: 0, weight: 0, holds: false, steady: true, turn: 0,
      start: boss => stance(boss, "blind"),
      tick(boss, target, t, run) {
        if (t % 28 === 8 || !run.to) {
          const a = rand(0, Math.PI * 2), r = rand(2.5, 5.5);
          run.to = boss.inside({ x: boss.pos.x + Math.cos(a) * r, y: boss.pos.y, z: boss.pos.z + Math.sin(a) * r }, 14);
        }
        boss.chase(run.to, { stopAt: 0.8, speed: boss.def.stride(boss) * 0.6, turnRate: 8 });
        if (t % 45 === 20) play(boss, [giant("hurt"), 2.2, rand(0.8, 1)]);
        if (t % 32 !== 16) return;
        play(boss, ["PLAYER_ATTACK_SWEEP", 1.6, 0.5]);
        const c = boss.point(0, 0, 1.6);
        fx.flat(boss.dimension, "slash", { ...c, y: c.y + 1 }, 1, 2.6, 7, { color: 0xf0ece0, angle: rand(0, 360) });
        boss.hit(boss.around(c, 2, 3), { damage: 9.6, push: [1, 0.35] });
      },
      stop(boss) {
        stance(boss, "blind", false);
        play(boss, [giant("roar"), 2.5, 1.1]);
      },
    }),
  ],
});
