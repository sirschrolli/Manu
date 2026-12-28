// Meer: Der Hai umkreist seine Beute, stößt zu und dreht ab; der Anglerfisch lauert und schnappt; Quallen pumpen sich durchs Wasser und nesseln; bei
// einem Mantarochen schwimmt man mit der Gunst des Delfins, und manchmal springt er aus dem Wasser.
import { system } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { afterDamage } from "../../core/damage.js";
import { apply } from "../../core/effects.js";
import { all, kind } from "../../core/kinds.js";
import { later } from "../../core/time.js";
import { chance, clamp, dist, norm, rand, sub } from "../../core/vec.js";
import { beast } from "../fight.js";
import { foeOf, nearestDistance } from "../foes.js";
import { dust, own, sparks } from "../fx.js";
import { deal, halfWidth, middle } from "../strike.js";
import { effect, glide, headFor } from "./lib.js";

const water = (dimension, at) => /water|kelp|seagrass|bubble/.test(dimension.getBlock(at)?.typeId ?? "");
const bubbles = (mob, count) => sparks(mob.dimension, middle(mob), 0xbfe8ff, { count, wide: 0.4, high: 0.4, rise: 1.5, size: 0.6 });
const swims = foe => foe?.isValid && foe.isInWater;
/** Blut im Wasser riecht er doppelt so weit. */
function smells(mob, foe) {
  const life = foe?.getComponent("minecraft:health");
  return swims(foe) && dist(mob.location, foe.location) < (life && life.currentValue < life.effectiveMax / 2 ? 28 : 14);
}
/** Ist kein Schwimmer da, jagt er Fische (Java: etwa alle vier Sekunden sieht er sich nach einem um). */
function fish(f) {
  const { mob, data } = f;
  if (swims(data.prey) && dist(data.prey.location, mob.location) < 24) return data.prey;
  data.prey = mob.isInWater && chance(0.075) ? f.dimension.getEntities({ families: ["fish"], location: mob.location, maxDistance: 16, closest: 1 })[0] : undefined;
  return swims(data.prey) ? data.prey : undefined;
}

beast("kingdomsatwar:shark", {
  peaceful: true, might: 6,
  foe(f) {
    const foe = foeOf(f.mob, 28, { sure: true });
    return smells(f.mob, foe) ? foe : fish(f);
  },
  start: f => void (f.data.turn = "circle"),
  arts: {
    circle: {
      windup: 1, cooldown: [0, 0], reach: [0, 40], longest: 130, ready: f => f.data.turn === "circle",
      begin(f) {
        const at = f.target.location;
        f.a = Math.atan2(f.mob.location.z - at.z, f.mob.location.x - at.x);
        f.b = chance(0.5) ? 1 : -1;
        f.d = rand(4.5, 7);
        // um einen Fisch macht er nicht viel Aufhebens
        f.n = f.target.typeId !== "minecraft:player" ? (f.data.met ? 15 : 20) : f.data.met ? 40 + Math.random() * 50 : 60 + Math.random() * 60;
        f.data.met = true;
      },
      act(f, t) {
        if (!swims(f.target) || !f.mob.isInWater) return false;
        f.a += f.b * 0.05;
        const at = f.target.location, to = { x: at.x + Math.cos(f.a) * f.d, y: at.y + 0.2, z: at.z + Math.sin(f.a) * f.d };
        if (!water(f.dimension, to)) f.b = -f.b, (f.a += f.b * 0.3);
        else headFor(f.mob, to, clamp(dist(f.mob.location, to) * 0.25, 0.05, 0.3));
        if (t < f.n) return true;
        f.data.turn = "strike";
        return false;
      },
    },
    strike: {
      windup: 1, cooldown: [0, 0], reach: [0, 40], longest: 62, ready: f => f.data.turn === "strike",
      act(f, t) {
        if (!swims(f.target) || !f.mob.isInWater) return (f.data.turn = "circle"), false;
        headFor(f.mob, middle(f.target), 0.46);
        if (dist(f.mob.location, middle(f.target)) < halfWidth(f.mob) + halfWidth(f.target) + 1.1) {
          bubbles(f.mob, 12);
          play(f.mob, "attack", { quiet: true });                    // (den Biss hört man, wenn er trifft)
          f.strike(f.target);
          f.data.turn = "retreat";
          return false;
        }
        if (t < 60) return true;
        f.data.turn = "circle";
        return false;
      },
    },
    retreat: {
      windup: 1, cooldown: [0, 0], reach: [0, 60], longest: 26, ready: f => f.data.turn === "retreat",
      act(f, t) {
        const way = f.target?.isValid ? norm({ ...sub(f.mob.location, f.target.location), y: 0 }) : { x: 1, y: 0, z: 0 }, at = f.mob.location;
        headFor(f.mob, { x: at.x + way.x * 7, y: at.y, z: at.z + way.z * 7 }, 0.32);
        if (t < 24) return true;
        f.data.turn = "circle";
        return false;
      },
    },
  },
  think(f, foe) {
    if (!foe) f.data.met = false;
  },
});

beast("kingdomsatwar:anglerfish", {
  sure: true, range: 14,
  arts: {
    snap: {
      windup: 1, recover: 4, cooldown: [45, 20], reach: [0, 4.5], longest: 13, ready: f => swims(f.target),
      act(f, t) {
        const { mob, target } = f;
        if (!target?.isValid) return false;
        if (t === 0) {
          const way = norm(sub({ ...target.location, y: target.location.y + 1.4 }, middle(mob)));
          headFor(mob, target.location, 0.1);
          glide(mob, { x: way.x * 0.75, y: way.y * 0.75, z: way.z * 0.75 });
          own(mob, "snap", 1);
          play(mob, "attack", { quiet: true });
          bubbles(mob, 10);
        }
        if (dist(mob.location, middle(target)) >= halfWidth(mob) + halfWidth(target) + 1.1) return t < 12;
        f.strike(target);
        const v = mob.getVelocity();
        glide(mob, { x: -v.x * 0.3, y: -v.y * 0.3, z: -v.z * 0.3 });
        return false;
      },
    },
    stalk: {
      windup: 1, cooldown: [6, 0], reach: [3, 14], longest: 20, ready: f => swims(f.target),
      act: (f, t) => swims(f.target) && (headFor(f.mob, middle(f.target), 0.1), t < 16),
    },
  },
  think: (f, foe) => (swims(foe) ? undefined : false),
});

const JELLY = "kingdomsatwar:glow_jellyfish", pulses = new Map(), stings = new Map();
kind(JELLY, {
  every: 10,
  tick(mob) {
    const now = system.currentTick, { dimension, location: at } = mob;
    if (nearestDistance(mob) > 40) return;
    if (!mob.isInWater) return void mob.applyImpulse({ x: 0, y: -0.12, z: 0 });
    if (now >= (pulses.get(mob.id) ?? 0)) {
      pulses.set(mob.id, now + 40 + Math.random() * 50);
      const a = rand(0, Math.PI * 2), side = rand(0.35, 0.7), up = !water(dimension, { ...at, y: at.y + 2 }) ? -0.25 : !water(dimension, { ...at, y: at.y - 2 }) ? 1 : rand(0.55, 1);
      const way = norm({ x: Math.cos(a) * side, y: up, z: Math.sin(a) * side });
      mob.applyImpulse({ x: way.x * 0.3, y: way.y * 0.3, z: way.z * 0.3 });
      pose(mob, "since_pulse", true);
      later(14, () => mob.isValid && pose(mob, "since_pulse", false), "Qualle");
    }
    if (now < (stings.get(mob.id) ?? 0)) return;
    for (const player of dimension.getPlayers({ location: middle(mob), maxDistance: 1.3 })) {
      if (!deal(mob, player, 1)) continue;
      effect(player, "poison", 60);
      own(mob, "sting", 0.8);
      sparks(dimension, middle(player), 0x9ad8ff, { count: 6, wide: 0.3, high: 0.3 });
      stings.set(mob.id, now + 30);
    }
  },
  die: mob => (pulses.delete(mob.id), stings.delete(mob.id)),
});

const MANTA = "kingdomsatwar:manta_ray", leaps = new Map();
kind(MANTA, {
  every: 20,
  tick(mob) {
    const now = system.currentTick, { dimension, location: at } = mob;
    if (nearestDistance(mob) > 48) return;
    if (!leaps.has(mob.id)) leaps.set(mob.id, now + 300 + Math.random() * 900);
    for (const player of dimension.getPlayers({ location: at, maxDistance: 5 })) if (player.isInWater) apply(player, "dolphins_grace", 50, 0, { quiet: true });
    if (mob.isInWater && !water(dimension, { ...at, y: at.y - 1.2 }) && water(dimension, { ...at, y: at.y + 2 })) mob.applyImpulse({ x: 0, y: 0.22, z: 0 });
    // springt schräg aus dem Wasser, wenn die Oberfläche nah genug ist
    if (now < leaps.get(mob.id) || !mob.isInWater) return;
    let up = 1;
    while (up < 14 && water(dimension, { ...at, y: at.y + up })) up++;
    leaps.set(mob.id, now + 900 + Math.random() * 1500);
    if (up >= 14 || up < 3) return;
    const v = mob.getVelocity(), way = norm({ x: v.x || 0.1, y: 0, z: v.z });
    for (let t = 0; t < 14 + up * 2; t++) {
      later(t + 1, () => {
        if (!mob.isValid) return;
        const inside = mob.isInWater;
        glide(mob, inside ? { x: way.x * 0.24, y: 0.42, z: way.z * 0.24 } : { x: way.x * 0.32, y: Math.max(-0.6, mob.getVelocity().y - 0.06), z: way.z * 0.32 });
      }, "Mantasprung");
    }
    later(up * 2 + 4, () => mob.isValid && (own(mob, "leap", 1.2), dust(dimension, mob.location, 0xd8f0ff, { count: 40, wide: 1.4, speed: 2, rise: -5 })), "Mantasprung");
    later(up * 2 + 24, () => mob.isValid && (own(mob, "splash", 1.6), dust(dimension, mob.location, 0xd8f0ff, { count: 50, wide: 1.6, speed: 2.4, rise: -5 })), "Mantasprung");
  },
  hurt(mob, event) {
    const from = event.damageSource.damagingEntity?.location;
    if (!from) return;
    const way = norm({ ...sub(mob.location, from), y: 0 });
    for (let t = 0; t < 60; t += 2) later(t + 1, () => mob.isValid && mob.isInWater && glide(mob, { x: way.x * 0.3, y: 0, z: way.z * 0.3 }), "Mantaflucht");
  },
  die: mob => void leaps.delete(mob.id),
});

// Riesenkrabbe: friedlich, bis man eine schlägt – dann kommen alle ringsum mit ihren Scheren. Ab und zu klappert sie.
const CRAB = "kingdomsatwar:giant_crab", ANGER = 300, clacks = new Map(), calms = new Map();
kind(CRAB, {
  every: 20,
  tick(mob) {
    const now = system.currentTick;
    if (calms.has(mob.id) && now >= calms.get(mob.id)) calms.delete(mob.id), mob.triggerEvent("kaw:calm");
    if (!clacks.has(mob.id)) clacks.set(mob.id, now + rand(200, 600));
    if (now < clacks.get(mob.id) || calms.has(mob.id) || nearestDistance(mob) > 32) return;
    clacks.set(mob.id, now + rand(240, 740));
    play(mob, "special");
    own(mob, "clack", 0.7);
  },
  hurt(mob, event) {
    if (event.damageSource.damagingEntity?.typeId !== "minecraft:player") return;
    for (const mate of all(CRAB)) {
      if (mate.dimension.id !== mob.dimension.id || dist(mate.location, mob.location) > 16 || mate.hasComponent("minecraft:is_baby")) continue;
      if (!calms.has(mate.id)) mate.triggerEvent("kaw:anger");
      calms.set(mate.id, system.currentTick + ANGER);
    }
  },
  // (endete die Welt, während sie zornig war, wüsste niemand mehr, dass sie sich beruhigen soll, und sie griffe für immer jeden an)
  load: mob => void (calms.has(mob.id) || mob.triggerEvent("kaw:calm")),
  die: mob => (clacks.delete(mob.id), calms.delete(mob.id)),
});
afterDamage("Riesenkrabbe", hit => hit.melee && hit.attacker?.isValid && hit.attacker.typeId === CRAB && play(hit.attacker, "attack"));
