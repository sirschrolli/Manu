// Sandgrab (Skarabäus, Sandgespenst), Spinnennest (Spinnling, Netzweberin), Pilzhöhle (Sporenbovist, Pilzwandler) und Uhrwerk (Aufziehsoldat,
// Zahnradroller).
import { play, pose } from "../../../core/body.js";
import { heal } from "../../../core/combat.js";
import { refuse } from "../../../core/effects.js";
import { all } from "../../../core/kinds.js";
import { placeForAWhile } from "../../../core/temporary.js";
import { chance, dist, yawTo } from "../../../core/vec.js";
import { remember, valid } from "../../foes.js";
import { crit, dust, groundDust, own, shock, snd, sparks, spinSlash } from "../../fx.js";
import { gravity, lead, lob, shoot } from "../../shots.js";
import { middle } from "../../strike.js";
import { zone } from "../../zones.js";
import { behind, due, effect, hop, leapAt, slow, touching } from "../lib.js";
import { dungeon, num } from "./lib.js";

/** Was ihnen nichts anhaben kann, nehmen sie gar nicht erst an (Java: canBeAffected): Spinnen und ein Uhrwerk kennen kein Gift, den Pilzen schaden ihre Sporen nicht. */
const kindOf = (...names) => (kinds => entity => kinds.has(entity.typeId))(new Set(names.map(name => `kingdomsatwar:${name}`)));
refuse(["poison", "fatal_poison"], kindOf("spiderling", "web_weaver", "clockwork_soldier", "gear_roller", "spore_puffer", "shroom_walker"));
refuse(["nausea"], kindOf("spore_puffer", "shroom_walker"));

// ------------------------------------------------------------------------------------------- Schwärme
const kin = (f, reach) => all(f.mob.typeId).filter(e => e.id !== f.id && e.dimension.id === f.dimension.id && dist(e.location, f.mob.location) <= reach);
/** Ruft alle seiner Art herbei; sie werden kurz schneller. */
const rally = (reach, color) => ({
  control: false,
  act(f) {
    for (const mate of [f.mob, ...kin(f, reach)]) {
      effect(mate, "speed", 80, 0, false);
      if (f.target?.isValid && mate !== f.mob) remember(mate, f.target);
    }
    dust(f.dimension, { ...f.mob.location, y: f.mob.location.y + 0.2 }, color, { count: 12, wide: 0.4, high: 0.1, speed: 1 });
    own(f.mob, "ambient", 1.4, f.mob.typeId.endsWith("scarab") ? 0.85 : 1.2);
    return false;
  },
});
/** Wird einer geschlagen, kommen die anderen. */
const avenge = (f, hit) => hit.attacker?.isValid && kin(f, 10).forEach(mate => remember(mate, hit.attacker));

dungeon("scarab", {
  leap: leapAt({ speed: d => Math.min(1.25, 0.35 + d * 0.13), up: 0.42, start: f => snd(f.mob, "mob.bee.aggressive", 0.9, 1.5) }),
  swarm: rally(16, 0xd8c38a),
}, { struck: (f, victim) => chance(1 / 3) && effect(victim, "hunger", 100), hurt: avenge });

dungeon("spiderling", {
  pounce: leapAt({ speed: d => Math.min(1.1, 0.3 + d * 0.12), up: 0.38, start: f => own(f.mob, "ambient", 0.6, 1.15) }),
  brood: rally(14, 0xe8e8e4),
}, { struck: (f, victim) => chance(1 / 3) && effect(victim, "poison", 40), hurt: avenge });

// ------------------------------------------------------------------------------------------- Sandgespenst
const SAND = 0xd8c38a;
dungeon("sand_wraith", {
  sand_blast(f) {
    const { mob, dimension } = f, way = f.forward, at = mob.location, reach = num("sand_wraith", "BLAST_RANGE");
    for (let k = 1; k <= 6; k++) dust(dimension, { x: at.x + way.x * k * 1.1, y: at.y + 1.2, z: at.z + way.z * k * 1.1 }, SAND, { count: 9, wide: 0.25 + k * 0.12, high: 0.35, speed: 1, size: 1.3 });
    snd(mob, "dig.sand", 1.6, 0.6);
    snd(mob, "mob.breeze.shoot", 1, 0.7);
    for (const victim of f.within(at, reach)) {
      if (!f.inFront(victim, 35) || !f.burn(victim, 3)) continue;
      effect(victim, "blindness", 60);
      f.knock(victim, 0.7, 0.1);
    }
    return false;
  },
  dissolve(f) {
    const { mob, dimension, target } = f, at = mob.location, spot = target?.isValid && behind(target, 2.2);
    if (!spot || !hop(mob, spot, target.location)) return false;
    for (const place of [at, spot]) dust(dimension, { ...place, y: place.y + 0.9 }, SAND, { count: 34, wide: 0.4, high: 0.9, speed: 0.8, rise: -1, size: 1.4 });
    snd(mob, "fall.sand", 1.4, 0.6);
    return false;
  },
}, { struck: (f, victim) => slow(victim, 50) });

// ------------------------------------------------------------------------------------------- Netzweberin
dungeon("web_weaver", {
  web_spit(f) {
    const { mob, target } = f;
    if (!target?.isValid) return false;
    const from = f.beside(0, 0.3, 0.75);
    shoot(mob, "WEB", from, lob(from, lead(target, 0, 0.4), Math.max(8, Math.round(f.distance * 1.3)), gravity("WEB")), 2);
    own(mob, "ambient", 1, 0.95);
    snd(mob, "place.cloth", 0.9, 1.4);
    return false;
  },
  web_trap(f) {
    const { mob, dimension, target } = f;
    if (!target?.isValid) return false;
    const at = target.location;
    let placed = 0;
    for (let dx = -1; dx <= 1; dx++) for (let dz = -1; dz <= 1; dz++) for (let dy = 0; dy <= 1; dy++) {
      if ((dx || dz) && chance(1 / 3)) continue;
      if (placeForAWhile(dimension, { x: at.x + dx, y: at.y + dy, z: at.z + dz }, "minecraft:web", num("web_weaver", "TRAP_TICKS"))) placed++;
    }
    dust(dimension, middle(target), 0xf0f0f0, { count: 24, wide: 0.8, high: 0.6, speed: 0.6 });
    own(mob, "ambient", 1.2, 0.85);
    if (placed) snd(target, "place.cloth", 1, 0.8);
    return false;
  },
}, { stay: [4, 10] });

// ------------------------------------------------------------------------------------------- Pilzhöhle
const SPORES = 0x9a7a4a;
function spores(mob, at, radius, ticks, who) {
  zone(mob, at, {
    who,
    radius, ticks, every: 10, height: 2.2, grow: -radius / (ticks * 2),
    show: (z, t) => t % 8 === 0 && dust(z.dimension, { ...z.at, y: z.at.y + 0.7 }, SPORES, { count: 14, wide: z.radius * 0.6, high: 0.5, speed: 0.2, rise: 0.2, size: 2, life: 1.2 }),
    touch: victim => (effect(victim, "nausea", 140), effect(victim, "poison", 40)),
  });
}
dungeon("spore_puffer", {
  spore_cloud(f) {
    const way = f.forward, at = f.mob.location;
    spores(f.mob, { x: at.x + way.x * 0.8, y: at.y, z: at.z + way.z * 0.8 }, num("spore_puffer", "CLOUD_RADIUS"), 100);
    snd(f.mob, "mob.dolphin.blowhole", 1.4, 0.6);
    return false;
  },
  spore_burst(f) {
    const { mob, dimension } = f;
    dust(dimension, f.beside(0, 0.6, 0.6), SPORES, { count: 30, wide: 0.4, high: 0.3, speed: 2, size: 2.2 });
    snd(mob, "mob.dolphin.blowhole", 1.2, 0.9);
    for (const victim of f.within(mob.location, 3.5)) {
      if (!f.burn(victim, 3)) continue;
      f.knock(victim, 1.1, 0.08);
      effect(victim, "blindness", 30);
    }
    return false;
  },
}, {
  // platzt im Tod und hinterlässt noch eine kleine Wolke
  hurt(f, hit) {
    const life = f.mob.isValid && f.mob.getComponent("minecraft:health");
    if (!life || life.currentValue > 0 || f.data.burst) return;
    f.data.burst = true;
    // er selbst ist gleich fort: Die Wolke gehört dem, der ihn erschlug, und trifft jeden Spieler darin
    if (hit.attacker?.isValid) spores(hit.attacker, f.mob.location, 2, 60, z => z.dimension.getPlayers({ location: z.at, maxDistance: 4 }).filter(valid));
    snd(f.mob, "mob.dolphin.blowhole", 1, 1.2);
  },
});

const SOIL = /:(?:mycelium|moss_block|podzol|dirt_with_roots|coarse_dirt)$/;
dungeon("shroom_walker", {
  cap_slam(f) {
    const { mob, dimension } = f, reach = num("shroom_walker", "SLAM_RADIUS"), at = f.beside(0, 0.6, 0.15);
    dust(dimension, at, 0xc8a878, { count: 40, wide: 1, high: 0.3, speed: 1.2, rise: 0.6, size: 1.8 });
    snd(mob, "block.mud.break", 1.4, 0.6);
    snd(mob, "mob.slime.squish", 1, 0.6);
    for (const victim of f.within(mob.location, reach + 0.5)) {
      if (!f.inFront(victim, 80) || !f.burn(victim, 6)) continue;
      slow(victim, 50, 1);
      f.knock(victim, 0.6, 0.03);
    }
    return false;
  },
  root_grab: {
    begin(f) {
      f.a = f.target?.location;
      if (f.a) groundDust(f.dimension, f.a, 10, 0.5, 0.8);
    },
    // Die Wurzeln brechen dort hervor, wo sie sich ankündigten: Wer weitergeht, dem tun sie nichts
    warn(f, t) {
      if (t < 10 && f.target?.isValid) f.a = f.target.location;
      if (f.a && t % 3 === 0) groundDust(f.dimension, f.a, 6, 0.5, 0.8);
    },
    act(f) {
      const { mob, dimension, target } = f;
      if (!f.a || !target?.isValid) return false;
      dust(dimension, { ...f.a, y: f.a.y + 0.4 }, 0x6a4a2e, { count: 36, wide: 0.5, high: 0.4, speed: 1.2, rise: 1.6, size: 1.4 });
      snd(mob, "break.dirt_with_roots", 1.6, 0.7);
      if (dist(target.location, f.a) > 1.3 || !f.burn(target, 3)) return false;
      slow(target, 50, 4);
      snd(target, "dig.roots", 1.2, 0.6);
      return false;
    },
  },
}, { think(f) {
  if (!due(f, "Erde", 40)) return;
  // auf Myzel, Moos oder Erde wächst er langsam nach
  const { mob } = f, life = mob.getComponent("minecraft:health"), { x, y, z } = mob.location;
  if (life.currentValue < life.effectiveMax && SOIL.test(f.dimension.getBlock({ x, y: Math.floor(y + 0.1) - 1, z })?.typeId ?? "")) heal(mob, 1);
} });

// ------------------------------------------------------------------------------------------- Uhrwerk
const gears = (mob, what, volume, pitch) => own(mob, what, volume, pitch, "hour_warden");

dungeon("clockwork_soldier", {
  spring_lunge: leapAt({
    speed: d => Math.min(1.25, 0.45 + d * 0.14), up: 0.22, ticks: 14, start: f => snd(f.mob, "tile.piston.out", 1, 1.4),
    hit(f, victim) {
      snd(f.mob, "item.trident.hit", 1, 1.2);
      if (!f.burn(victim, f.might + 2)) return;
      f.knock(victim, 0.7);
      play(f.mob, "attack");
    },
  }),
  gear_spin(f) {
    const { mob, dimension } = f, reach = num("clockwork_soldier", "SPIN_RADIUS");
    spinSlash(dimension, middle(mob, 0.55), 0xf4e0a0, reach);
    crit(dimension, middle(mob, 0.55), 14);
    own(mob, "ambient", 1.4, 1.15);
    snd(mob, "item.spear.attack_miss", 1, 0.8);
    for (const victim of f.within(mob.location, reach + 0.4)) if (f.burn(victim, 5)) f.knock(victim, 0.8, 0.03);
    return false;
  },
  run_down: {
    recover: 2, longest: 60,
    act(f, t) {
      const { mob } = f, long = num("clockwork_soldier", "RUN_DOWN_TICKS");
      if (t === 0) pose(mob, "flag_blend", true), gears(mob, "gears", 0.8, 0.6);
      if (t % 10 === 0) dust(f.dimension, middle(mob, 0.8), 0x8a8a8a, { count: 3, wide: 0.2, high: 0.2, rise: 0.8 });
      if (t === long - 16) gears(mob, "rewind", 0.9, 1.5);
      return t < long - 2;
    },
    guard: (f, hit) => void (f.phase === "act" && (hit.amount *= num("clockwork_soldier", "RUN_DOWN_DAMAGE"))),
    end: f => pose(f.mob, "flag_blend", false),
  },
});

dungeon("gear_roller", {
  roll_charge: {
    recover: 6, longest: 30,
    begin: f => gears(f.mob, "gears", 1, 1.6),
    act(f, t) {
      const { mob, dimension } = f;
      if (t === 0) {
        if (f.target?.isValid) f.yaw = yawTo(mob.location, f.target.location);
        pose(mob, "flag_blend", true);
        snd(mob, "tile.piston.out", 1.2, 0.7);
      }
      const blocked = f.run(0.62);
      mob.setRotation({ x: 0, y: f.yaw });
      if (t % 2 === 0) sparks(dimension, { ...mob.location, y: mob.location.y + 0.1 }, 0xffc86a, { count: 4, wide: 0.3, high: 0.05, speed: 1, life: 0.4 });
      if (t % 5 === 0) own(mob, "step", 0.8, 1.2);
      for (const victim of f.within(mob.location, 2)) {
        if (f.hit.has(victim.id) || !touching(mob, victim, 0.4)) continue;
        f.hit.add(victim.id);
        if (!f.burn(victim, 6)) continue;
        f.knock(victim, 1, 0.13);
        gears(mob, "gear_hit", 1, 1.3);
      }
      if (!blocked || t < 3) return t < num("gear_roller", "ROLL_TICKS") - 1;
      // gegen die Wand geprallt: Funkenregen, und er ist kurz benommen
      sparks(dimension, f.beside(0, 0.2, 0.5), 0xffc86a, { count: 16, wide: 0.3, high: 0.3, speed: 2, life: 0.5 });
      snd(mob, "random.anvil_land", 0.7, 1.5);
      slow(mob, 30, 3);
      return false;
    },
    end: f => pose(f.mob, "flag_blend", false),
  },
  spark_burst(f) {
    const { mob, dimension } = f, reach = num("gear_roller", "SPARK_RADIUS");
    sparks(dimension, middle(mob), 0xfff0a0, { count: 40, wide: reach * 0.4, high: 0.4, speed: 2, life: 0.5 });
    shock(dimension, mob.location, 0xfff0a0, { radius: 0.5, growth: 0.45, ticks: 6 });
    snd(mob, "ambient.weather.lightning.impact", 0.6, 1.8);
    snd(mob, "block.copper_bulb.turn_on", 1.2, 0.8);
    for (const victim of f.within(mob.location, reach + 0.4)) if (f.burn(victim, 4, { cause: "lightning", free: true })) slow(victim, 40, 2);
    return false;
  },
});
