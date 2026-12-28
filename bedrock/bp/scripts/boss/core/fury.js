// Der Zorn der Bosse: je Boss zwei Zornangriffe in seinem Element, die neben seinen eigenen herlaufen, und ab halber Kraft die Zornphase –
// Ausbruch, mehr Tempo und Schaden, doppelt so viele Zornangriffe und die Vernichtung, vor der nur Deckung schützt. Zahlen wie in Java (Fury).
//
//   fury: { element: "fire", attacks: ["sectors", "lines"], voice: "roar" }      Elemente: fx.js COLORS; Angriffe: rain waves lines pull beams sectors;
//                                                                                `pitch`: Tonhöhe der Stimme beim Ausbruch (0,9; FuryVoice in Java)
import { system } from "@minecraft/server";
import { actionbar, t } from "../../core/text.js";
import { over } from "../../core/body.js";
import { report } from "../../core/time.js";
import { alive } from "../../core/combat.js";
import { flat, randInt } from "../../core/vec.js";
import { chill } from "../../mobs/frost.js";
import { AFFLICT, caught, fighter, give, impulse, isPlayer, middle, width } from "./foes.js";
import { beam, blast, bolt, boom, burst, castCircle, circle, COLORS, DELAY, fan, fissure, flat as lying, line, pillar, ring, sector, sound, stand, vortex, wave, wheel } from "./fx.js";
import { clear, groundY, toward } from "./space.js";

const RANGE = 32, FIRST = 200, ENRAGE_AT = 0.5, NOVA_RADIUS = 16, SECTOR_RADIUS = 13, BEAM = 15, PULL_RADIUS = 6.5;
const DAMAGE = { rain: 6, waves: 5, lines: 6, pull: 9, beams: 4, sectors: 6, nova: 12, burst: 4 };
const TAU = Math.PI * 2;
/** So hoch reicht ein Ring über dem Boden; wer im Sprung höher ist, bleibt unversehrt. */
export const JUMP = 0.9;
/** Diese Einschläge sind Gestalten (Kristall, Ranke, Fels), die anderen nur Bilder. */
const SOLID = new Set(["ice", "nature", "earth", "steel"]);

const HIT = {
  fire: "FIRECHARGE_USE", ice: "GLASS_BREAK", lightning: "LIGHTNING_BOLT_IMPACT", nature: "CAVE_VINES_PLACE", earth: "MACE_SMASH_GROUND", water: "GENERIC_SPLASH", shadow: "ENDERMAN_TELEPORT",
  void: "ENDERMAN_TELEPORT", light: "AMETHYST_BLOCK_RESONATE", sound: "WARDEN_SONIC_BOOM", poison: "PUFFER_FISH_BLOW_OUT", steel: "ANVIL_LAND", wind: "BREEZE_WIND_CHARGE_BURST",
};

/** Was ein Treffer des Elements anrichtet. */
export function afflict(element, victim) {
  switch (element) {
    case "fire": return AFFLICT.burn(victim, 4);
    case "ice": return chill(victim, 100, 80), give(victim, "slowness", 60, 1);
    case "lightning": return give(victim, "slowness", 20, 3);
    case "nature": return give(victim, "poison", 80, 0);
    case "poison": return give(victim, "poison", 80, 1);
    case "earth": return give(victim, "slowness", 40, 0);
    case "water": return give(victim, "mining_fatigue", 60, 0);
    case "shadow": return give(victim, "darkness", 70, 0) && give(victim, "weakness", 60, 0);
    case "light": return give(victim, "glowing", 100, 0) && give(victim, "blindness", 20, 0);
    case "sound": return give(victim, "nausea", 80, 0);
    case "void": return give(victim, "wither", 40, 0);
    case "steel": return give(victim, "weakness", 60, 0);
  }
  return undefined;
}

/** Ein Einschlag des Elements am Boden – nur zu sehen und zu hören. */
export function impact(dimension, element, at, size = 1, { quiet = false, mute = false } = {}) {
  const color = COLORS[element];
  switch (element) {
    case "fire": case "water": pillar(dimension, at, size * 0.8, 5, 14, color, quiet); break;
    case "ice": stand(dimension, "crystal", at, { width: size * 2.4, height: size * 2.8, ticks: 26 }); break;
    case "lightning": bolt(dimension, at, color, { height: 14, quiet: true }); break;
    case "nature": stand(dimension, "vine", at, { width: size * 2.2, height: size * 3.4, ticks: 16 }); break;
    case "earth": case "steel": stand(dimension, "spike", at, { width: size * 2.4, height: size * 2.4, ticks: 18 }); break;
    case "sound": lying(dimension, "wave", at, 0.4, 3.6, 14, { color }); break;
    case "void":
      if (quiet) lying(dimension, "disk", at, size * 0.6, size * 1.6, 14, { color, spin: 500 });
      else vortex(dimension, { x: at.x, y: at.y + 0.6, z: at.z }, size * 0.6, 14, color);
      break;
    case "wind": lying(dimension, "wave", at, 0.4, 2.4, 8, { color }); break;
    default: pillar(dimension, at, size * 0.55, 6, 14, color, quiet);
  }
  if (quiet) return;                                      // einer von vielen: nur das Bild
  burst(dimension, element, { x: at.x, y: at.y + 0.4, z: at.z }, { n: 10, radius: size * 0.4, speed: 3 });
  if (!mute) sound(dimension, HIT[element], at, 1.4, 0.8 + Math.random() * 0.3);
}

export class Fury {
  constructor(boss, profile) {
    this.boss = boss;
    this.element = profile.element;
    this.attacks = profile.attacks;
    this.profile = profile;
    this.color = COLORS[this.element];
    /** Wie hoch der Boden an einer Stelle liegt (dem folgen die Risse). */
    this.floor = p => this.ground(p, 3)?.y;
    this.reset();
  }
  reset() {
    this.enraged = false;
    this.cooldown = this.nova = this.engaged = this.next = this.quiet = this.t = 0;
    this.current = undefined;
    this.held = 0;
  }
  /** Nach dem Laden: Unter halber Kraft ist er schon im Zorn – ohne neuen Ausbruch. */
  resume() {
    this.enraged = this.boss.share <= ENRAGE_AT;
  }
  /** Hält die Zornangriffe so lange zurück (Ticks). */
  hold(ticks) {
    this.held = Math.max(this.held, system.currentTick + ticks);
  }

  // ------------------------------------------------------------------------------------------------------------ Ablauf
  tick() {
    const { boss } = this;
    if (!boss.fighting) {
      if (this.current) this.stop();
      return;
    }
    if (this.current) {
      if (this.nova > 0) this.nova--;                          // (ihre Pause läuft weiter, während er etwas anderes tut)
      let go = false;
      try {
        go = this[this.current](this.t++);
      } catch (error) {
        report(`Zorn ${boss.name}.${this.current}`, error);
      }
      if (!go || this.t > 400) this.stop();
      return;
    }
    if (boss.age % 5 === 0 || this.near === undefined) {       // (wie weit das Ziel weg ist, ändert sich nicht so schnell)
      const l = alive(boss.target) && boss.target.location;
      this.near = !!l && Math.hypot(l.x - boss.pos.x, l.y - boss.pos.y, l.z - boss.pos.z) < RANGE + 16;
    }
    if (!this.near) {
      if (++this.quiet > 100) {
        this.engaged = 0;
        if (this.enraged && boss.share >= 0.9) this.enraged = false;
      }
      return;
    }
    this.quiet = 0;
    this.engaged++;
    if ((this.held && this.held > system.currentTick) || boss.transition > 0) return;
    if (!this.enraged && boss.share <= ENRAGE_AT && this.engaged > 20) return this.enrage();
    if (this.nova > 0) this.nova--;
    if (this.engaged < FIRST || --this.cooldown > 0 || boss.shielded) return;
    this.start(this.enraged && this.nova <= 0 ? "nova_" : this.attacks[this.next++ % this.attacks.length]);
  }

  start(name) {
    const { boss } = this;
    if (this.current) this.stop();
    this.current = name;
    this.t = 0;
    this.spots = [];
    this.dirs = [];
    this.struck = new Set();
    this.last = new Map();
    this.center = this.ground(boss.pos, 12) ?? this.ground(boss.target?.location, 8) ?? { ...boss.pos };
    const nova = name === "nova_";
    this.announce("§6", t(nova ? "fury.kingdomsatwar.announce_nova" : "fury.kingdomsatwar.announce", boss.title, { rawtext: [{ text: nova ? "§c" : "§e" }, t(`fury.kingdomsatwar.${name.replace("_", "")}.${this.element}`), { text: "§6" }] }));
    if (nova) this.nova = 700 + randInt(0, 200);
  }
  stop() {
    if (this.current) this.cooldown = this.enraged ? 180 + randInt(0, 100) : 320 + randInt(0, 140);
    if (this.thing?.isValid) this.thing.remove();             // (Schwarzes Loch, kreisende Strahlen: Sie vergehen mit dem Angriff)
    this.current = this.thing = undefined;
    this.t = 0;
  }

  /** Der Ausbruch zu Beginn der Zornphase: Gebrüll und eine Druckwelle. */
  enrage() {
    const { boss } = this;
    this.enraged = true;
    boss.say(this.profile.voice ?? "roar", 4, this.profile.pitch ?? 0.9);
    const g = this.ground(boss.pos, 12) ?? boss.pos;
    wave(boss.dimension, g, 1.5, 12, 14, { color: this.color, sprite: this.element });
    burst(boss.dimension, this.element, boss.center, { n: 60, radius: boss.body.width * 0.6, speed: 7, size: 0.45, ticks: 24 });
    for (const e of this.fighters()) {
      if (flat(e.location, boss.pos) > 9 + boss.body.width * 0.5) continue;
      this.hurt(e, DAMAGE.burst);
      this.knock(e, g, 1.4, 0.45);
    }
    this.announce("§c§l", t("fury.kingdomsatwar.enraged", boss.title));
    this.cooldown = 60;
    this.nova = 160;
  }

  // ------------------------------------------------------------------------------------------------------------ Die Angriffe
  /** Einschläge: erst ein Warnkreis unter jedem Kämpfer und um ihn herum, gut eine Sekunde später schlägt es ein. */
  rain(i) {
    const { boss, element } = this, { dimension } = boss;
    if (i === 0) castCircle(dimension, this.center, 3, 14, this.color);
    if (i >= 4 && i <= 46 && (i - 4) % 6 === 0) {
      for (const e of this.fighters()) {
        let at = e.location;
        if (i > 4) {
          const a = Math.random() * TAU, r = 1.5 + Math.random() * 3, v = e.getVelocity();
          at = { x: at.x + Math.cos(a) * r + v.x * 6, y: at.y, z: at.z + Math.sin(a) * r + v.z * 6 };
        }
        const g = this.ground(at, 8);
        if (!g) continue;
        this.spots.push({ at: g, due: i + 22 });
        circle(dimension, g, 1.6, 22, { color: this.color });
      }
    }
    let last = 0;
    for (const spot of this.spots) {
      last = Math.max(last, spot.due);
      if (spot.due !== i) continue;
      impact(dimension, element, spot.at, 1.3);
      if (element === "steel") this.arrows(spot.at);
      for (const e of this.fighters()) if (this.over(e, spot.at, 1.8, 3)) this.strike(e, DAMAGE.rain);
    }
    return i < Math.max(last + 2, 50);
  }
  /** Pfeilhagel: Ein Schwarm Pfeile prasselt herab. */
  arrows({ x, y, z }) {
    const { dimension } = this.boss;
    for (let k = 0; k < 7; k++) {
      const a = Math.random() * TAU, r = Math.random() * 1.2, to = { x: x + Math.cos(a) * r, y: y + 0.1, z: z + Math.sin(a) * r };
      beam(dimension, { x: to.x + 0.5, y: to.y + 2.6 + Math.random() * 2, z: to.z + 0.3 }, to, { wide: 0.05, ticks: 5 + k % 3, color: 0xe8ecf4 });
    }
    burst(dimension, "star", { x, y: y + 1.6, z }, { n: 24, radius: 0.8, speed: 1.2, size: 0.2, ticks: 12, color: 0xfff2c8 });
    sound(dimension, "ARROW_HIT", { x, y, z }, 1.2, 0.7 + Math.random() * 0.4);
  }

  /** Drei Ringe laufen nacheinander vom Boss aus – darüber springen. */
  waves(i) {
    const { boss } = this, starts = [14, 30, 46], life = 32;
    if (i === 0) {
      castCircle(boss.dimension, this.center, 3.5, starts[0], this.color);
      boss.sound("WARDEN_SONIC_CHARGE", 2, 1.2);
    }
    starts.forEach((start, k) => {
      const age = i - start;
      if (age === 0) {
        wave(boss.dimension, this.center, 1, 1 + 0.45 * life, life, { color: this.color, sprite: this.element });
        boss.sound("MACE_SMASH_GROUND_HEAVY", 1.6, 0.6 + k * 0.1);
      }
      if (age < DELAY || age > life + DELAY) return;       // (er trifft, wenn man ihn bei sich sieht)
      const r = 1 + 0.45 * (age - DELAY);
      for (const e of this.fighters()) {
        const key = `${e.id}#${k}`;
        if (this.struck.has(key) || Math.abs(flat(e.location, this.center) - r) > 0.7 + width(e) * 0.5 || over(e, this.center.y, JUMP)) continue;
        this.struck.add(key);
        this.strike(e, DAMAGE.waves);
        this.knock(e, this.center, 0.7, 0.25);
      }
    });
    return i < starts[2] + life + DELAY + 1;
  }

  /** Risse laufen sternförmig vom Boss aus, einer auf jeden Kämpfer; dann bricht das Element an ihnen entlang hervor. */
  lines(i) {
    const { boss, element } = this, { dimension } = boss, open = 18;
    if (i === 0) {
      let base = Math.random() * TAU;
      for (const e of this.fighters().slice(0, 3)) {
        const d = toward(this.center, e.location);
        this.dirs.push(d);
        base = Math.atan2(d.z, d.x);
      }
      for (let k = this.dirs.length; k < 5; k++) this.dirs.push({ x: Math.cos(base + TAU * k / 5 + 0.3), y: 0, z: Math.sin(base + TAU * k / 5 + 0.3) });
      for (const d of this.dirs) fissure(dimension, this.along(d, 1.5, 0), this.along(d, 19, 0), 44, { color: this.color, ground: this.floor });
      boss.sound("WARDEN_DIG", 2, 0.8);
    }
    const k = (i - open) / 2;
    if (k >= 0 && Number.isInteger(k) && k <= 11) {
      const foes = this.fighters();
      for (const d of this.dirs) {
        const g = this.ground(this.along(d, 2 + 1.5 * k, 2), 6);
        if (!g) continue;
        impact(dimension, element, g, 0.9, { quiet: k % 2 === 1, mute: true });
        for (const e of foes) {
          if (this.struck.has(e.id) || !this.over(e, g, 1.3, 3)) continue;
          this.struck.add(e.id);
          this.strike(e, DAMAGE.lines);
        }
      }
      // (ein Schlag für alle fünf Risse, wie in Java: Fünf auf einmal, sechsmal in der Sekunde, wären nur Lärm)
      if (k % 2 === 0) boss.sound(HIT[element], 1.2, 0.9 + k * 0.03);
    }
    return i < open + 26;
  }

  /** Ein Sog zieht alle heran, dann explodiert die Mitte: gegen ihn anlaufen und aus dem Kreis bleiben. */
  pull(i) {
    const { boss } = this, { dimension } = boss, end = 56;
    const hole = { x: this.center.x, y: Math.min(boss.pos.y + boss.body.height + 1.6, this.center.y + 6), z: this.center.z };
    if (i === 0) {
      this.thing = vortex(dimension, hole, 2.4, end, this.color);                // das schwarze Loch schwebt über ihm
      circle(dimension, this.center, PULL_RADIUS, end, { color: this.color });
      boss.sound("WARDEN_SONIC_CHARGE", 2.5, 0.6);
    }
    if (i >= 6 && i < end) {
      for (const e of this.fighters()) {
        const d = flat(e.location, this.center);
        if (d < 0.6 || d > 18) continue;
        const to = toward(e.location, this.center);
        impulse(e, { x: to.x * 0.075, y: 0, z: to.z * 0.075 });
      }
      if (i % 4 === 0) {
        lying(dimension, "swirl", this.center, 9, 5, 8, { color: this.color, spin: -260, alpha: 0.6 });
        ring(dimension, this.element, this.center, 10, { n: 18, grow: -14, up: 5, ticks: 12, color: this.color });
        burst(dimension, "glow", hole, { n: 6, radius: 1.2, speed: -2, color: this.color, size: 0.5 });
      }
    }
    if (i === end) {
      wave(dimension, this.center, 1, 7, 10, { color: this.color, sprite: this.element });
      blast(dimension, { ...this.center, y: this.center.y + 1 }, true);
      burst(dimension, this.element, { ...this.center, y: this.center.y + 1 }, { n: 60, radius: 2, speed: 9, size: 0.45 });
      boss.sound("GENERIC_EXPLODE", 2.5, 0.8);
      for (const e of this.fighters()) {
        if (!this.over(e, this.center, PULL_RADIUS, 4)) continue;
        this.strike(e, DAMAGE.pull);
        this.knock(e, this.center, 1.3, 0.4);
      }
    }
    return i < end + 4;
  }

  /** Vier Strahlen am Boden drehen sich um den Boss: darüber springen oder vor ihnen herlaufen. */
  beams(i) {
    const { boss } = this, { dimension } = boss, arm = 15, end = 86, n = 4;
    if (i === 0) {
      const first = this.fighters()[0]?.location ?? { x: this.center.x + 1, z: this.center.z };
      this.angle = Math.atan2(first.z - this.center.z, first.x - this.center.x) + Math.PI / n;
      this.spin = (Math.random() < 0.5 ? 1 : -1) * 2.2 * Math.PI / 180;
      castCircle(dimension, this.center, 2.5, arm, this.color);
      boss.sound("BEACON_ACTIVATE", 2, 1.4);
    }
    const a0 = this.angle + this.spin * Math.max(0, i - arm), late = this.spin * Math.min(DELAY, Math.max(0, i - arm));       // (er trifft, wo man ihn sieht)
    const from = { x: this.center.x, y: this.center.y + 0.55, z: this.center.z }, foes = i < arm ? [] : this.fighters();
    if (i === arm) this.thing = wheel(dimension, from, this.angle, { far: BEAM, spin: this.spin, ticks: end - arm + 2, color: this.color });
    for (let k = 0; k < n; k++) {
      const a = a0 + TAU * k / n, d = { x: Math.cos(a), z: Math.sin(a) }, seen = { x: Math.cos(a - late), z: Math.sin(a - late) };
      const to = { x: from.x + d.x * BEAM, y: from.y, z: from.z + d.z * BEAM };
      if (i < arm) {
        if (i % 4 === 0) line(dimension, "glow", from, to, { n: 15, color: this.color, size: 0.12, ticks: 6 });
        continue;
      }
      if (!this.thing && i % 3 === 0) line(dimension, "glow", from, to, { n: 36, color: this.color, size: 0.42, ticks: 4, spread: 0.12 });
      if (i % 8 === k) line(dimension, this.element, from, to, { n: 12, size: 0.3, ticks: 10, spread: 0.4, up: 0.8 });
      for (const e of foes) {
        const x = e.location.x - from.x, z = e.location.z - from.z, along = x * seen.x + z * seen.z, y = e.location.y - this.center.y;
        if (along < 0 || along > BEAM || Math.hypot(x - seen.x * along, z - seen.z * along) > 0.6 + width(e) * 0.5 || over(e, this.center.y, JUMP) || y < -1.5) continue;
        if (i - (this.last.get(e.id) ?? -100) < 12) continue;
        this.last.set(e.id, i);
        this.strike(e, DAMAGE.beams);
      }
    }
    if (i >= arm && i % 10 === 0) boss.sound("BEACON_AMBIENT", 2, 1.6);
    return i < end;
  }

  /** Acht Felder rings um den Boss: erst glühen und brechen die einen auf, dann die anderen. */
  sectors(i) {
    const { boss, element } = this, { dimension } = boss, first = 24, second = 50, part = Math.PI / 4;
    if (i === 0) {
      this.angle = Math.random() * TAU;
      castCircle(dimension, this.center, 3, first, this.color);
      boss.sound("WARDEN_SONIC_CHARGE", 1.8, 1.5);
      boss.sound("WARDEN_DIG", 1.6, 1.2);
      // Risse teilen den Boden in acht Felder
      for (let s = 0; s < 8; s++) {
        const d = { x: Math.cos(this.angle + part * s), z: Math.sin(this.angle + part * s) };
        fissure(dimension, this.along(d, 1.6, 0), this.along(d, SECTOR_RADIUS, 0), second + 6, { color: this.color, width: 0.6, late: 2, ground: this.floor });
      }
    }
    if (i === 0 || i === first + 1) {
      for (let s = i ? 1 : 0; s < 8; s += 2) {
        const a = this.angle + part * (s + 0.5);
        fan(dimension, this.center, { x: Math.cos(a), y: 0, z: Math.sin(a) }, 22, SECTOR_RADIUS, i ? second - i : first, { color: this.color, inner: 1.6, sides: false });
      }
    }
    const early = i < first + 2, blastAt = early ? first : second;
    if (i >= (early ? 0 : first + 2) && i < blastAt && i % 8 === 0) {
      for (let s = early ? 0 : 1; s < 8; s += 2) {
        const a = this.angle + part * s;
        sector(dimension, "glow", { ...this.center, y: this.center.y + 0.12 }, a + 0.04, a + part - 0.04, 1.5, SECTOR_RADIUS, { n: 20, color: this.color, size: 0.3, ticks: 12, up: 0.3 });
      }
    }
    if (i === first || i === second) {
      // je Feld sechs, zwei innen und vier außen; was plastisch hervorbricht, nur vier (sonst stünden zu viele Gestalten zugleich)
      const odd = i === first ? 0 : 1, solid = SOLID.has(element), near = solid ? 1 : 2, count = solid ? 4 : 6;
      for (let s = odd; s < 8; s += 2) {
        for (let k = 0; k < count; k++) {
          const inner = k < near, a = this.angle + part * (s + (inner ? (k + 1) / (near + 1) : 0.12 + 0.76 * (k - near) / (count - near - 1))), r = inner ? 3.5 + Math.random() * 1.5 : 8 + Math.random() * 3.5;
          const g = this.ground({ x: this.center.x + Math.cos(a) * r, y: this.center.y + 2, z: this.center.z + Math.sin(a) * r }, 6);
          if (g) impact(dimension, element, g, 1.1, { quiet: true });
        }
      }
      const inside = l => {
        const x = l.x - this.center.x, z = l.z - this.center.z, d = Math.hypot(x, z);
        return d <= SECTOR_RADIUS && d >= 1 && Math.abs(l.y - this.center.y) <= 4 && Math.floor(((Math.atan2(z, x) - this.angle) % TAU + TAU) % TAU / part) % 2 === odd;
      };
      for (const e of this.fighters()) {
        if (!caught(e, inside)) continue;
        this.strike(e, DAMAGE.sectors);
        impulse(e, { x: 0, y: 0.45, z: 0 });
      }
      boss.sound(HIT[element], 2, 0.7);
      boss.sound("GENERIC_EXPLODE", 1.2, 1.1);
    }
    return i < second + 4;
  }

  /** Die Vernichtung: Er lädt drei Sekunden; nur wer Blöcke zwischen sich und ihm hat, bleibt unversehrt. */
  nova_(i) {
    const { boss } = this, { dimension } = boss, end = 62;
    const eye = { x: boss.pos.x, y: boss.pos.y + boss.body.height * 0.6, z: boss.pos.z };
    if (i === 0) {
      lying(dimension, "circle", this.center, 1, 5.5, end, { color: this.color, spin: 90 });
      circle(dimension, this.center, NOVA_RADIUS, end, { color: this.color });
      boss.sound("WARDEN_SONIC_CHARGE", 3, 0.5);
    }
    if (i < end) {
      if (i % 4 === 0) {
        ring(dimension, this.element, { ...eye, y: eye.y - 2 }, 8, { n: 14, grow: -13, height: 4, ticks: 11 });
        burst(dimension, "glow", eye, { n: 5, radius: 0.3 + i / 50, speed: 0.4, size: 0.4 + i / 70, color: this.color, ticks: 8 });
      }
      if (i === 30) boss.sound("WARDEN_SONIC_CHARGE", 3, 0.8);
      // Wer in Reichweite steht, liest, ob seine Deckung hält (in Java erfährt er es erst, wenn es ihn trifft)
      if (i >= 16 && i % 8 === 0) for (const e of this.fighters()) {
        if (!isPlayer(e) || !this.reached(e)) continue;
        const safe = this.covered(eye, e);
        actionbar(e, safe ? "§a" : "§c", t(safe ? "kaw.fury.covered" : "kaw.fury.open"));
      }
      return true;
    }
    if (i === end) {
      wave(dimension, this.center, 1, NOVA_RADIUS + 1, 15, { color: this.color, sprite: this.element, height: 3 });
      blast(dimension, eye, true);
      boom(dimension, eye);
      burst(dimension, this.element, eye, { n: 90, radius: 2, speed: 18, size: 0.6, ticks: 24, drag: 0.6 });
      boss.sound("GENERIC_EXPLODE", 4, 0.6);
      boss.sound("WARDEN_SONIC_BOOM", 3, 0.8);
      boss.shake(50, 1, 20);
      for (const e of this.fighters()) {
        if (!this.reached(e)) continue;
        if (this.covered(eye, e)) {
          burst(dimension, "star", middle(e), { n: 10, speed: 3 });
          continue;
        }
        this.strike(e, DAMAGE.nova);
        this.knock(e, boss.pos, 1.6, 0.5);
      }
    }
    return i < end + 4;
  }

  // ------------------------------------------------------------------------------------------------------------ Werkzeuge
  /** Reicht die Vernichtung bis zu ihm? */
  reached(e) {
    const { pos, body } = this.boss, l = e.location;
    return Math.hypot(l.x - pos.x, l.y - pos.y, l.z - pos.z) <= NOVA_RADIUS + body.width * 0.5;
  }
  /** Liegen Blöcke zwischen dem Boss und ihm (an Augen und Brust)? */
  covered(eye, e) {
    return !clear(this.boss.dimension, eye, middle(e, 0.9)) && !clear(this.boss.dimension, eye, middle(e, 0.5));
  }
  /** Höchstens zehn, die nächsten zuerst. */
  fighters() {
    const { boss } = this;
    return boss.foes.all().filter(e => flat(e.location, boss.pos) < RANGE && Math.abs(e.location.y - boss.pos.y) < 24 && (!isPlayer(e) || fighter(e)))
      .sort((a, b) => flat(a.location, boss.pos) - flat(b.location, boss.pos)).slice(0, 10);
  }
  over(e, at, radius, tall) {
    const y = e.location.y - at.y;
    return y > -1.5 && y < tall && caught(e, l => flat(l, at) <= radius + width(e) * 0.5);
  }
  strike(e, damage) {
    this.hurt(e, damage);
    afflict(this.element, e);
  }
  /** Zornangriffe treffen mit festen Zahlen: Weder Wut noch Phase steigern sie (nur Schwierigkeit und Härte). */
  hurt(e, damage) {
    this.boss.hurt(e, damage / (this.boss.power ?? 1));
  }
  knock(e, from, power, lift) {
    const d = toward(from, e.location);
    impulse(e, { x: d.x * power, y: 0.25 + lift, z: d.z * power });
  }
  along(d, far, up) {
    return { x: this.center.x + d.x * far, y: this.center.y + up, z: this.center.z + d.z * far };
  }
  ground(at, depth) {
    if (!at) return undefined;
    const y = groundY(this.boss.dimension, at, 1.5, depth), { sea } = this.boss.data;
    if ((y ?? -1e9) < sea && at.y > sea - 16) return { x: at.x, y: sea, z: at.z };          // auf dem Wasser (siehe Boss.ground)
    return y === undefined ? undefined : { x: at.x, y, z: at.z };
  }
  announce(...text) {
    const { boss } = this;
    for (const player of boss.dimension.getPlayers({ location: boss.pos, maxDistance: RANGE + 16 })) actionbar(player, ...text);
  }
}


