// Waffen, die man antippt: Schlangenstoß, Aschenschritt, Zeitsprung, Kristallspur, Resonanz, Schmetterschlag, Phasenhieb, Peitsche, Hexentinte,
// Seelenkette, Ankerkette, Zauberkarten, Basiliskenblick – und der Kriegshammer, den man hebt und niederfahren lässt. Zahlen wie in Java.
import { alive } from "../core/combat.js";
import { give, level as effectLevel } from "../core/effects.js";
import { blockColor } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { later } from "../core/time.js";
import { beam, crystal, flash, flatOf, lineOf, ringOf, shake, shock } from "../magic/fx.js";
import { guardFor } from "./guard.js";
import { attackOf, ahead, aimed, away, body, boss, burn, cone, count, eyes, firm, foe, fx, ground, hostile, inflict, leap, lined, near, pierce, prolong, roll, sees, shove, sight, snd, strike, target, through, under, wet } from "./lib.js";
import { stall } from "./time.js";
import { shoot } from "./shots.js";
import { gearItem, miss } from "./use.js";

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
/** Zieht ein Wesen zum Spieler hin (stark wie in Java, je weiter desto kräftiger). `grip`, `up`: Anteil der Standfestigkeit, der Zug und Hub kürzt. */
function drag(player, entity, base, perBlock, most, lift, { least = 1.5, grip = 0, up: held = 0 } = {}) {
  const x = player.location.x - entity.location.x, z = player.location.z - entity.location.z, d = Math.hypot(x, z);
  if (d <= least || boss(entity)) return;
  const still = grip || held ? firm(entity) : 0, k = Math.min(most, base + d * perBlock) * (1 - grip * still);
  if (k <= 0.01) return;
  entity.clearVelocity();
  shove(entity, x * k / d, lift * (1 - held * still), z * k / d);
}

// ------------------------------------------------------------------------------------------- Schlangenzahn
const venom = (entity, amplifier) => {
  prolong(entity, "poison", 80, amplifier);
  fx(entity.dimension, "dust", body(entity, 0.6), 6, 0.27, 0, { color: 0x7cff4a, size: 0.9 });
};
gearItem("serpent_fang", {
  bonus: (hit, { target: victim }) => victim.getEffect("poison") && (hit.amount *= 1.25),
  hit: ({ target: victim }) => alive(victim) && venom(victim, 1),
  use({ player, stack, dimension, wear }) {
    const look = ahead(player);
    shove(player, look.x * 1.15, player.isOnGround ? 0.28 : 0.08, look.z * 1.15);
    const from = eyes(player);
    let victim, least = Infinity;
    for (const other of near(dimension, player.location, 6.5, 4, e => foe(player, e))) {
      const c = body(other), x = c.x - from.x, z = c.z - from.z, flat = Math.hypot(x, z), d = Math.hypot(flat, c.y - from.y);
      if (d > 5.7 || d >= least || flat > 0.2 && (x * look.x + z * look.z) / flat < Math.cos(Math.PI / 6) || !sees(player, other)) continue;
      [victim, least] = [other, d];
    }
    if (victim && strike(victim, attackOf(player, stack) * 1.5, player)) {
      venom(victim, 2);
      shove(victim, look.x * 0.4, 0.15, look.z * 0.4);
      fx(dimension, "CRIT", body(victim, 0.6), 12, 0.3, 0.3);
    }
    lineOf(dimension, "glow", up(player.location, 0.9), up(aimed(player.location, look, 3), 0.9), { color: 0x7cff4a, n: 14, spread: 0.2, size: 0.2, ticks: 9 });
    snd(dimension, "kingdomsatwar:entity.quetzara.strike", player.location, 1.1, roll(1.25, 0.1));
    wear(2);
    return 120;
  },
});

// ------------------------------------------------------------------------------------------- Seelensense
gearItem("soul_scythe", {
  hit({ target: victim, dimension }) {
    inflict(victim, "weakness", 60);
    burn(victim, 3);
    fx(dimension, "SOUL_FIRE_FLAME", body(victim, 0.6), 12, { x: 0.3, y: 0.4, z: 0.3 }, 0.02);
    fx(dimension, "SOUL", body(victim, 0.8), 2, 0.2, 0.02);
  },
  use({ player, dimension, wear }) {
    const way = leap(player, 7, 2);
    if (!way) return miss(player, "room");
    const haze = { x: 0.35, y: 0.7, z: 0.35 };
    fx(dimension, "WHITE_ASH", up(way.from, 1), 60, haze, 0.05);
    fx(dimension, "LARGE_SMOKE", up(way.from, 0.9), 12, { x: 0.3, y: 0.6, z: 0.3 }, 0.02);
    snd(dimension, "kingdomsatwar:entity.ash_wraith.fade", way.from, 1, 1.2);
    player.addEffect("invisibility", 16, { showParticles: false });
    guardFor(player, 16);
    fx(dimension, "WHITE_ASH", up(way.to, 1), 40, haze, 0.02);
    fx(dimension, "SOUL_FIRE_FLAME", up(way.to, 1), 10, { x: 0.3, y: 0.5, z: 0.3 }, 0.02);
    wear(2);
    return 140;
  },
});

// ------------------------------------------------------------------------------------------- Minutenzeiger
const amber = (dimension, at, n, spread) => fx(dimension, "dust", at, n, spread, 0, { color: 0xffb347, size: 0.9 });
gearItem("minute_hand", {
  hit({ player, target: victim, dimension, sharp }) {
    const minutes = count(player, "minute_hand", 12);
    if (minutes === 11) actionbar(player, "§6", t("item.kingdomsatwar.minute_hand.ready"));
    if (minutes) return;
    // der zwölfte Treffer schlägt die Stunde
    const at = { ...victim.location };
    snd(dimension, "kingdomsatwar:item.minute_hand.hour", at, 2, 1);
    shock(dimension, at, 0.6, 0.4, 10, 0xffb347);
    flash(dimension, up(at, 1), 0xffb347);
    amber(dimension, up(at, 1), 30, { x: 1.2, y: 0.6, z: 1.2 });
    for (const other of near(dimension, at, 4, 2.5, e => foe(player, e))) {
      strike(other, 8 + 1.5 * sharp, player);
      stall(other);
    }
  },
  use({ player, dimension, wear }) {
    const way = leap(player, 8, 1.5);
    if (!way) return miss(player, "room");
    snd(dimension, "kingdomsatwar:item.minute_hand.jump", way.from, 1.2, 1);
    amber(dimension, up(way.from, 1), 30, { x: 0.3, y: 0.7, z: 0.3 });
    fx(dimension, "REVERSE_PORTAL", up(way.from, 1), 20, { x: 0.3, y: 0.7, z: 0.3 }, 0.05);
    guardFor(player, 10);
    ringOf(dimension, "glow", up(way.to, 0.15), 0.9, { n: 24, color: 0xffb347, size: 0.2, ticks: 14 });
    wear(1);
    return 120;
  },
});

// ------------------------------------------------------------------------------------------- Hammer des Steinhüters
gearItem("keeper_maul", {
  use({ player, dimension, sharp, wear }) {
    if (!player.isOnGround) return miss(player, "ground");
    const dir = ahead(player), damage = 7 + 0.75 * sharp, seen = new Set();
    let at = aimed(player.location, dir, 1.7);
    const erupt = step => {
      const floor = player.isValid && ground(dimension, at, 1.6, 3);
      if (!floor) return;
      crystal(dimension, floor, 0.62 * roll(0.85, 0.3), 24);
      const block = under(dimension, floor);
      if (block && !block.isAir) fx(dimension, "BLOCK", up(floor, 0.2), 14, { x: 0.5, y: 0.15, z: 0.5 }, 0.12, { block });
      fx(dimension, "BLOCK", up(floor, 0.8), 6, { x: 0.3, y: 0.5, z: 0.3 }, 0.1, { block: "kingdomsatwar:moonstone_block" });
      if (step % 2 === 0) snd(dimension, "kingdomsatwar:entity.stone_keeper.crystal", floor, 1.4, roll(0.85, 0.3));
      for (const other of near(dimension, up(floor, 1), 1.3, 1.8, e => !seen.has(e.id) && foe(player, e))) {
        seen.add(other.id);
        if (!strike(other, damage, player)) continue;
        shove(other, dir.x * 0.25, 0.22, dir.z * 0.25);          // mit dem Rückstoß des Treffers so hoch wie in Java (0,62)
        inflict(other, "slowness", 40, 1);
      }
      at = { x: floor.x + dir.x * 1.5, y: floor.y, z: floor.z + dir.z * 1.5 };
      if (step < 6) later(2, () => erupt(step + 1), "Kristallspur");
    };
    snd(dimension, "kingdomsatwar:entity.stone_keeper.smash", player.location, 1.2, 1.3);
    fx(dimension, "BLOCK", up(at, 0.2), 20, { x: 0.5, y: 0.1, z: 0.5 }, 0.15, { block: "kingdomsatwar:moonstone_block" });
    erupt(0);
    wear(1);
    return 120;
  },
});

// ------------------------------------------------------------------------------------------- Stimmgabel
/** Ein Schallschlag durch Stein und Rüstung; nur Wolle hält ihn auf. */
gearItem("tuning_fork", {
  use({ player, dimension, sharp, wear }) {
    const from = eyes(player), dir = player.getViewDirection();
    let reach = 16;
    for (let d = 0.5; d < 16; d += 0.5) {
      try {
        if (/wool|carpet/.test(dimension.getBlock(aimed(from, dir, d))?.typeId ?? "")) {
          reach = d;
          break;
        }
      } catch {
        break;
      }
    }
    snd(dimension, "kingdomsatwar:item.tuning_fork.resonate", player.location, 1.6, roll(0.95, 0.1));
    for (let d = 1.5; d < reach; d += 1.5) fx(dimension, "SONIC_BOOM", aimed(from, dir, d));
    fx(dimension, "dust", up(aimed(from, dir, 0.8), -0.3), 12, 0.15, 0, { color: 0x9cd8ff, size: 1.1 });
    for (const other of dimension.getEntities({ location: aimed(from, dir, reach / 2), maxDistance: reach / 2 + 2 })) {
      if (!foe(player, other) || lined(player, other, from, dir, reach + 0.5, 0.9) === undefined) continue;
      if (strike(other, 8 + 1.5 * sharp, player, "sonicBoom")) shove(other, dir.x * 0.8, 0.25, dir.z * 0.8);
    }
    wear(2);
    return 120;
  },
});

// ------------------------------------------------------------------------------------------- Morgenstern
gearItem("morning_star", {
  use({ player, dimension, sharp, wear }) {
    const dir = ahead(player), from = { ...player.location };
    snd(dimension, "kingdomsatwar:item.morning_star.smash", from, 1.6, roll(0.9, 0.15));
    const block = under(dimension, from), yaw = Math.atan2(dir.z, dir.x) * 180 / Math.PI;
    const color = block && !block.isAir ? hex(blockColor(block)) : 0x8a8378;
    for (let i = 1; i <= 5; i++) ringOf(dimension, "dust", up(from, 0.1), i, { n: 4 + i * 4, a0: yaw - 45, span: 90, color, up: 2.4, ticks: 6 + i * 2, size: 0.34, height: 0.1 });
    if (block && !block.isAir) for (const d of [1.5, 3, 4.5]) fx(dimension, "BLOCK", up(aimed(from, dir, d), 0.1), 16, { x: 0.3 * d, y: 0.05, z: 0.3 * d }, 0.15, { block });
    flatOf(dimension, "cracks", aimed(from, dir, 2.6), 0.6, 2.6, 24, { color: 0x3a3028, glow: false });
    fx(dimension, "CRIT", up(aimed(from, dir, 1.2), 0.2), 12, { x: 0.3, y: 0.1, z: 0.3 }, 0.2);
    shake(dimension, from, 7, 0.7, 6);
    for (const other of near(dimension, from, 5, 2.5, e => foe(player, e))) {
      const x = other.location.x - from.x, z = other.location.z - from.z, d = Math.hypot(x, z);
      if (d > 0.8 && (x * dir.x + z * dir.z) / d < Math.cos(Math.PI / 4)) continue;
      if (!strike(other, 9 + 1.5 * sharp, player)) continue;
      away(other, from, 0.9, 0.45, dir);
      inflict(other, "slowness", 50, 1);
    }
    wear(2);
    return 160;
  },
});
const hex = ({ red, green, blue }) => (Math.round(red * 255) << 16) | (Math.round(green * 255) << 8) | Math.round(blue * 255);

// ------------------------------------------------------------------------------------------- Phasenklinge
/** Was man sieht, wenn jemand durch den Raum phast (auch die Rüstung der Leerwandler). */
export function phaseMark(dimension, from, to) {
  const half = { x: 0.2, y: 0.55, z: 0.2 };
  fx(dimension, "dust", up(from, 0.9), 40, half, 0, { color: 0x3fe6cc, size: 1.3 });
  fx(dimension, "GLOW", up(from, 0.9), 14, half, 0.02);
  fx(dimension, "PORTAL", up(from, 0.9), 30, { x: 0.3, y: 0.7, z: 0.3 }, 0.6);
  fx(dimension, "REVERSE_PORTAL", up(to, 0.9), 26, half, 0.05);
  fx(dimension, "GLOW", up(to, 0.9), 8, half, 0.02);
  snd(dimension, "ENDERMAN_TELEPORT", from, 0.8, 1.2);
  snd(dimension, "ENDERMAN_TELEPORT", to, 0.6, 1.45);
}
gearItem("phase_blade", {
  use({ player, dimension, sharp, wear }) {
    const start = { ...player.location };
    const way = leap(player, 7, 1);
    if (!way) return miss(player, "room");
    phaseMark(dimension, start, way.to);
    lineOf(dimension, "glow", up(start, 1), up(way.to, 1), { color: 0x3fe6cc, n: way.length * 6, spread: 0.3, size: 0.28, ticks: 12 });
    snd(dimension, "kingdomsatwar:item.phase_blade.dash", way.to, 1.4, roll(0.95, 0.1));
    for (const other of dimension.getEntities({ location: aimed(up(start, 1), way.dir, way.length / 2), maxDistance: way.length / 2 + 2.5 })) {
      if (!foe(player, other) || through(other, up(start, 1), way.dir, way.length, 0.6) === undefined) continue;
      if (!strike(other, 7 + 1.5 * sharp, player)) continue;
      fx(dimension, "SWEEP_ATTACK", body(other));
      shove(other, way.dir.x * 0.4, 0.2, way.dir.z * 0.4);
    }
    wear(2);
    return 100;
  },
});

// ------------------------------------------------------------------------------------------- Flammenpeitsche
const handOf = (player, share = 0.62) => {
  const dir = ahead(player);
  return { x: player.location.x + dir.x * 0.4 - dir.z * 0.3, y: player.location.y + 1.8 * share, z: player.location.z + dir.z * 0.4 + dir.x * 0.3 };
};
gearItem("flame_whip", {
  hit: ({ target: victim }) => burn(victim, 4),
  use({ player, dimension, sharp, wear }) {
    const victim = target(player, 10, { grow: 0.5 }), from = eyes(player), look = player.getViewDirection();
    const tip = victim ? body(victim, 0.55) : aimed(from, look, sight(dimension, from, look, 10).d), hand = handOf(player);
    beam(dimension, hand, tip, 0xff7a1e, 0.16, 6);
    lineOf(dimension, "flame", hand, tip, { spread: 0.06, size: 0.24, ticks: 10, up: 0.4 });
    fx(dimension, "LAVA", tip, 2, 0.1);
    snd(dimension, "kingdomsatwar:item.flame_whip.crack", tip, 1.6, roll(0.95, 0.1));
    if (victim && strike(victim, 9 + 1.5 * sharp, player)) {
      burn(victim, 5);
      drag(player, victim, 0.25, 0.07, 1.1, 0.32, { least: 2 });
    }
    wear(1);
    return 30;
  },
});

// ------------------------------------------------------------------------------------------- Stab der Meerhexe
gearItem("sea_witch_staff", {
  use({ player, dimension, sharp, wear }) {
    const look = player.getViewDirection(), from = up(aimed(eyes(player), look, 0.8), -0.15), prey = target(player, 32, { grow: 0.5 });
    for (let i = 0; i < 3; i++) {
      const wide = i ? 0.12 : 0, speed = 0.7 + i * 0.04;
      const dir = { x: look.x + (Math.random() - 0.5) * wide, y: look.y + (Math.random() - 0.5) * wide * 0.5, z: look.z + (Math.random() - 0.5) * wide };
      const long = Math.hypot(dir.x, dir.y, dir.z);
      // kurz nacheinander: Gleichzeitig an einem Ort träfen sie einander
      later(i * 2 + 1, () => player.isValid && inkBolt(player, from, { x: dir.x / long, y: dir.y / long, z: dir.z / long }, speed, prey, 6 + 0.5 * sharp), "Hexentinte");
    }
    snd(dimension, "kingdomsatwar:entity.sea_witch.ink", player.location, 1, 1.2);
    fx(dimension, "GLOW_SQUID_INK", from, 6, 0.2, 0.03);
    wear(1);
    return player.isInWater && isUnder(player) ? 30 : 50;
  },
});
const isUnder = player => {
  try {
    return !!player.dimension.getBlock(player.getHeadLocation())?.isLiquid;
  } catch {
    return false;
  }
};
function inkBolt(player, from, dir, speed, prey, damage) {
  const splash = (at, dimension = player.dimension) => {
    fx(dimension, "SQUID_INK", up(at, 0.15), 14, 0.3, 0.06);
    fx(dimension, "GLOW_SQUID_INK", up(at, 0.15), 5, 0.25, 0.04);
    snd(dimension, "kingdomsatwar:entity.sea_witch.ink_hit", at, 1, roll(0.9, 0.3));
  };
  shoot("kingdomsatwar:ink_bolt", player, from, { x: dir.x * speed, y: dir.y * speed, z: dir.z * speed }, {
    life: 70, gravity: 0, inertia: 1,
    steer(shot, now, t) {
      if (t <= 3 || !prey?.isValid || !alive(prey)) return undefined;
      const c = body(prey), want = { x: c.x - shot.location.x, y: c.y - shot.location.y, z: c.z - shot.location.z };
      const w = Math.hypot(want.x, want.y, want.z) || 1, n = Math.hypot(now.x, now.y, now.z) || 1;
      const next = { x: now.x / n + (want.x / w - now.x / n) * 0.07, y: now.y / n + (want.y / w - now.y / n) * 0.07, z: now.z / n + (want.z / w - now.z / n) * 0.07 };
      const l = Math.hypot(next.x, next.y, next.z) || 1;
      return { x: next.x / l * speed, y: next.y / l * speed, z: next.z / l * speed };
    },
    trail: (at, shot) => fx(shot.dimension, "SQUID_INK", up(at, 0.15), 2, 0.08),
    strike(victim, shot, at) {
      if (strike(victim, damage, player, "magic")) inflict(victim, "blindness", 30);
      splash(at, victim.dimension);
    },
    ground: (at, block) => splash(at, block?.dimension),
    end: (at, shot) => splash(at, shot.dimension),
  });
}

// ------------------------------------------------------------------------------------------- Hirtenstab
gearItem("shepherd_crook", {
  use({ player, dimension, sharp, wear }) {
    const victim = target(player, 16, { grow: 0.5 });
    if (!victim) return miss(player, "target");
    const from = up(aimed(eyes(player), player.getViewDirection(), 0.8), -0.25), to = body(victim);
    beam(dimension, from, to, 0x6fe8d8, 0.12, 10);
    lineOf(dimension, "flame", from, to, { color: 0x6fe8d8, spread: 0.05, size: 0.2, ticks: 12 });
    fx(dimension, "SOUL_FIRE_FLAME", body(victim, 0.6), 10, { x: 0.3, y: 0.4, z: 0.3 }, 0.04);
    snd(dimension, "kingdomsatwar:entity.soul_shepherd.hook", player.location, 1, 1.25);
    strike(victim, 4 + 0.5 * sharp, player);
    if (alive(victim)) {
      inflict(victim, "slowness", 40, 1);
      drag(player, victim, 0.45, 0.09, 1.8, 0.32, { grip: 1, up: 1 });
    }
    wear(1);
    return 60;
  },
});

// ------------------------------------------------------------------------------------------- Gezeitenanker
gearItem("tide_anchor", {
  bonus: (hit, { player, extra }) => wet(player) && extra(3),
  use({ player, dimension, wear }) {
    const damp = wet(player), range = damp ? 16 : 12, from = up(eyes(player), -0.35), look = player.getViewDirection();
    const victim = target(player, range, { grow: 0.5 });
    const to = victim ? body(victim) : aimed(eyes(player), look, sight(dimension, eyes(player), look, range).d);
    lineOf(dimension, "drop", from, to, { spread: 0.05, size: 0.26, ticks: 9, color: 0x9fd8f0 });
    lineOf(dimension, "glow", from, to, { spread: 0.02, size: 0.1, ticks: 7, color: 0x5a6a78 });
    snd(dimension, "CHAIN_PLACE", player.location, 1, 0.6);
    snd(dimension, "TRIDENT_THROW", player.location, 0.8, 0.5);
    if (!victim) return 20;
    strike(victim, 4 + (damp ? 3 : 0), player);
    if (alive(victim)) {
      inflict(victim, "slowness", 40, 1);
      drag(player, victim, 0.35, 0.11, 1.8, 0.32, { grip: 0.7 });
    }
    snd(dimension, "CHAIN_BREAK", victim.location, 1, 0.7);
    snd(dimension, "GENERIC_SPLASH", victim.location, 0.6, 0.8);
    fx(dimension, "SPLASH", body(victim, 0.6), 24, { x: 0.4, y: 0.5, z: 0.4 }, 0.1);
    wear(1);
    return damp ? 40 : 80;
  },
});

// ------------------------------------------------------------------------------------------- MissMystiks Karten
gearItem("mystic_deck", {
  use({ player, dimension, wear }) {
    const ace = !count(player, "mystic_deck", 5), n = ace ? 5 : 3, damage = ace ? 9 : 6, spread = ace ? 10 : 7;
    const look = player.getViewDirection(), yaw = Math.atan2(look.z, look.x), flat = Math.hypot(look.x, look.z), eye = eyes(player);
    for (let i = 0; i < n; i++) {
      const a = yaw + ((i / (n - 1) - 0.5) * 2 * spread * Math.PI) / 180;
      const dir = { x: Math.cos(a) * flat, y: look.y, z: Math.sin(a) * flat }, side = (i - (n - 1) / 2) * 0.5;
      card(player, { x: eye.x + dir.x * 0.7 - Math.sin(yaw) * side, y: eye.y - 0.15 + dir.y * 0.7, z: eye.z + dir.z * 0.7 + Math.cos(yaw) * side }, dir, damage);
    }
    if (ace) {
      actionbar(player, "§e", t("item.kingdomsatwar.mystic_deck.ace"));
      fx(dimension, "kingdomsatwar:confetti", eye, 16, 0.27, 0.15);
    }
    snd(dimension, "kingdomsatwar:item.mystic_deck.throw", player.location, 1, ace ? 1.25 : roll(1, 0.15));
    wear(1);
    return 14;
  },
});
function card(player, from, dir, damage) {
  const poof = (at, dimension) => {
    fx(dimension, "ENCHANTED_HIT", at, 6, 0.1, 0.15);
    fx(dimension, "kingdomsatwar:fae_spark", at, 4, 0.15, 0.02);
  };
  shoot("kingdomsatwar:magic_card", player, from, { x: dir.x * 1.5, y: dir.y * 1.5, z: dir.z * 1.5 }, {
    life: 70, gravity: 0, inertia: 1, look: Math.floor(Math.random() * 4),
    trail: (at, shot) => fx(shot.dimension, "kingdomsatwar:fae_spark", up(at, 0.1)),
    strike(victim, shot, at) {
      if (pierce(victim, damage, player, shot)) shove(victim, dir.x * 0.25, 0.08, dir.z * 0.25);
      snd(victim.dimension, "kingdomsatwar:entity.miss_mystik.card_hit", at, 0.9, roll(1, 0.3));
      poof(at, victim.dimension);
    },
    ground: (at, block) => poof(at, block?.dimension ?? player.dimension),
    end: (at, shot) => poof(at, shot.dimension),
  });
}

// ------------------------------------------------------------------------------------------- Basiliskenauge
gearItem("basilisk_eye", {
  use({ player, dimension, wear }) {
    const from = up(aimed(eyes(player), player.getViewDirection(), 0.6), -0.1);
    for (const other of cone(player, 12, 0.8, e => hostile(e) && foe(player, e) && !boss(e) && !/basilisk|stone_statue/.test(e.typeId) && !effectLevel(e, "petrified"))) {
      if (!sees(player, other)) continue;
      give(other, "petrified", 70);
      other.clearVelocity();
      fx(dimension, "BLOCK", body(other), 30, { x: 0.3, y: 0.5, z: 0.3 }, 0.05, { block: "minecraft:stone" });
      snd(dimension, "kingdomsatwar:entity.basilisk.petrify", other.location, 1, roll(0.9, 0.2));
      lineOf(dimension, "glow", from, body(other, 0.85), { color: 0xb8f05a, spread: 0.05, size: 0.22, ticks: 9 });
    }
    snd(dimension, "kingdomsatwar:item.basilisk_eye.glare", from, 1, roll(0.95, 0.1));
    wear(1);
    return 200;
  },
});

// ------------------------------------------------------------------------------------------- Draconium-Kriegshammer
gearItem("draconium_warhammer", {
  hold: {
    ready: 16, waves: true,          // er fährt sichtbar nieder (in Java liegt er danach einfach wieder in der Hand)
    tick({ player, dimension }, held) {
      if (held === 16) snd(dimension, "FIRECHARGE_USE", player.location, 0.6, 0.6);
      if (held < 16 || held % 4) return;
      const at = up(aimed(eyes(player), player.getViewDirection(), 0.4), 0.6);
      fx(dimension, "FLAME", at, 2, 0.15, 0.01);
      fx(dimension, "SMALL_FLAME", at, 2, 0.2, 0.01);
    },
    release({ player, dimension, wear }) {
      const at = { ...player.location };
      for (const other of near(dimension, at, 4.5, 2.5, e => foe(player, e))) {
        const d = Math.hypot(other.location.x - at.x, other.location.z - at.z);
        if (!strike(other, 8, player)) continue;
        away(other, at, 1.15 * (1 - 0.45 * Math.min(1, d / 4.5)), 0.55, ahead(player));
        burn(other, 4);
      }
      const block = under(dimension, at), dirt = block && !block.isAir ? block : "minecraft:dirt";
      for (const r of [1.1, 2.2, 3.4, 4.5]) {
        fx(dimension, "BLOCK", up(at, 0.1), 26, { x: r * 0.5, y: 0.05, z: r * 0.5 }, 0.15, { block: dirt });
        ringOf(dimension, "flame", up(at, 0.15), r, { n: 5 + r * 5, up: 0.6, ticks: 14, size: 0.26 });
      }
      flatOf(dimension, "cracks", at, 1, 4.4, 40, { color: 0xff5a1e });
      flatOf(dimension, "wave", at, 0.5, 5, 10, { color: 0xff9a4a });
      ringOf(dimension, "smoke", up(at, 0.2), 4.4, { n: 14, up: 0.8, ticks: 22, size: 0.5 });
      fx(dimension, "EXPLOSION", up(at, 0.3));
      fx(dimension, "LAVA", up(at, 0.3), 12, { x: 1.2, y: 0.2, z: 1.2 }, 0.1);
      shake(dimension, at, 10, 1, 8);
      snd(dimension, "MACE_SMASH_GROUND_HEAVY", at, 1.2, 0.7);
      snd(dimension, "GENERIC_EXPLODE", at, 0.7, 0.6);
      wear(3);
      return 160;
    },
  },
});
export { drag, handOf, isUnder };
