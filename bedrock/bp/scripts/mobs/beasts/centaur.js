// Zentauren (3.4.6), das Reitervolk der Steppen: Menschen tun sie nichts, aber die Monster der Steppe jagen sie – im weiten Kreis um ihr Ziel, im Galopp
// schießend; wer ihnen zu nahe kommt, den treten die Vorderhufe. Wer einen angreift, hat den ganzen Trupp gegen sich. Eine goldene Karotte macht einen
// zum Freund des Trupps: Dann schießen sie auf alles, was ihn angreift und womit er kämpft.
import { system, world } from "@minecraft/server";
import { touch, consume } from "../../companions/touch.js";
import { play, pose } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { afterDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { particle } from "../../core/fx.js";
import { all } from "../../core/kinds.js";
import { read, write } from "../../core/store.js";
import { guard } from "../../core/time.js";
import { chance, clamp, dist, facing, flat, rand, randInt, yawTo } from "../../core/vec.js";
import { beast, fightOf } from "../fight.js";
import { forget, isEnemy, knownFoe, remember, sees, valid } from "../foes.js";
import { ground, groundDust, own, snd } from "../fx.js";
import { arrow } from "../shots.js";
import { height } from "../strike.js";
import { due } from "./lib.js";

const CENTAUR = "kingdomsatwar:centaur", FRIENDS = "kaw:friends", BAND = 24, HUNT = 20, FAR = 48, RADIUS = 11, DRAW = 20, REST = 30, KICK = 3, KICK_REST = 50;
/** Neutrale lassen sie in Ruhe, Bosse auch (die stehen nicht in der Liste der Feinde). */
const CALM = /enderman|zombie_pigman|piglin$|slime|magma_cube/;
const friends = mob => read(mob, FRIENDS, []);
export const isFriend = (mob, player) => player?.typeId === "minecraft:player" && friends(mob).includes(player.id);
const band = (mob, reach = BAND) => all(CENTAUR).filter(c => c.dimension.id === mob.dimension.id && dist(c.location, mob.location) <= reach);

/** Nichts von den Seinen darf in der Schusslinie stehen. */
function clearShot(mob, target) {
  const from = mob.getHeadLocation(), to = target.location, d = { x: to.x - from.x, z: to.z - from.z }, far = d.x * d.x + d.z * d.z || 1;
  const pals = [...band(mob, 30).filter(c => c.id !== mob.id), ...everyone().filter(p => p.isValid && p.id !== target.id && isFriend(mob, p))];
  return !pals.some(({ location: at }) => {
    const share = clamp(((at.x - from.x) * d.x + (at.z - from.z) * d.z) / far, 0, 1);
    return share > 0.02 && share < 0.98 && Math.hypot(at.x - from.x - d.x * share, at.z - from.z - d.z * share) < 1.3;
  });
}

function shoot(f) {
  const { mob, target } = f;
  if (!clearShot(mob, target)) return false;
  const from = { ...mob.getHeadLocation() }, v = target.getVelocity(), at = target.location, ticks = f.distance / 2.2;
  const to = { x: at.x + v.x * ticks, y: at.y + height(target) / 3, z: at.z + v.z * ticks }, dx = to.x - from.x, dz = to.z - from.z, wide = Math.hypot(dx, dz) || 1;
  const dy = to.y - from.y + wide * 0.2 * (1.6 / 1.8) ** 2, len = Math.hypot(dx, dy, dz), spread = () => rand(-0.02, 0.02);
  // aus der Bogenhand, vor dem eigenen Leib
  const hand = { x: from.x + dx / wide * 0.9, y: from.y - 0.1, z: from.z + dz / wide * 0.9 };
  arrow(mob, hand, { x: (dx / len + spread()) * 1.8, y: (dy / len + spread()) * 1.8, z: (dz / len + spread()) * 1.8 }, 4.5);
  snd(mob, "random.bow", 1, rand(0.85, 1.2));
  return true;
}

const ride = {
  windup: 1, root: false, cooldown: [0, 0], reach: [0, FAR], longest: 120,
  begin(f) {
    f.a = f.b = undefined;
    f.data.turn ??= chance(0.5) ? 1 : -1;
    f.n = f.data.sees = 1;
  },
  act(f, t) {
    const { mob, target } = f;
    if (!valid(target) || target.dimension.id !== mob.dimension.id || isFriend(mob, target)) return false;
    const at = mob.location, to = target.location, far = f.distance;
    if (t % 5 === 0) f.data.sees = sees(mob, target);
    // Tritt mit den Vorderhufen
    if (f.b !== undefined) {
      if (t < f.b) return true;
      f.b = undefined;
      if (far < KICK + 1) f.strike(target, [1, 0.5]);
    } else if (far < KICK && f.now >= (f.data.kickAt ?? 0)) {
      f.data.kickAt = f.now + KICK_REST;
      f.b = t + 7;
      f.draw = undefined;
      pose(mob, "aim", false);
      mob.setRotation({ x: 0, y: yawTo(at, to) });
      play(mob, "kick");
      return true;
    }
    // im weiten Kreis um das Ziel, ab und zu andersherum
    if (!f.a || t >= f.n || flat(at, f.a) < 1.5) {
      f.n = t + randInt(8, 16);
      if (chance(0.1)) f.data.turn = -f.data.turn;
      const a = Math.atan2(at.z - to.z, at.x - to.x) + f.data.turn * 0.75;
      f.a = !f.data.sees || far > BAND ? { ...to } : { x: to.x + Math.cos(a) * RADIUS, y: to.y, z: to.z + Math.sin(a) * RADIUS };
    }
    const want = yawTo(at, f.a), off = ((want - f.yaw) % 360 + 540) % 360 - 180;
    f.yaw += clamp(off, -14, 14);
    mob.setRotation({ x: 0, y: f.yaw });
    if (f.run(far < 6 ? 0.34 : far > BAND ? 0.3 : 0.25) && t > 2) f.data.turn = -f.data.turn, (f.a = undefined);
    if (t % 6 === 0 && mob.isOnGround) groundDust(f.dimension, at, 3, 0.3, 0.8);
    // spannt im Galopp und schießt
    if (f.draw === undefined) {
      if (f.data.sees && far < 26 && f.now >= (f.data.shootAt ?? 0)) f.draw = f.now + DRAW, pose(mob, "aim", true);
    } else if (!f.data.sees) f.draw = undefined, pose(mob, "aim", false);
    else if (f.now >= f.draw) {
      shoot(f);
      f.draw = undefined;
      f.data.shootAt = f.now + REST;
      pose(mob, "aim", false);
    }
    return true;
  },
  end(f) {
    f.draw = undefined;
    pose(f.mob, "aim", false);
  },
};

// Der Anführer reitet hin und wieder weit über die Steppe hinaus, die anderen galoppieren ihm nach (Java: RideOutGoal, FollowBandGoal). Wer führt, steht nicht am
// Wesen: Es ist der Älteste des Trupps – fällt er, führt von selbst der nächste.
const LEAD = 40, OUT = 26, turn = angle => ((angle % 360) + 540) % 360 - 180;
export const leaderOf = mob => band(mob, LEAD).reduce((a, b) => (b.id < a.id ? b : a), mob);
const roam = {
  windup: 1, root: false, cooldown: [0, 0], ready: () => false, longest: 180,
  act(f, t) {
    const { mob } = f, at = mob.location;
    // unterwegs hält ihn auf, was es zu jagen gibt, Wasser und ein Abgrund
    if (!f.a || flat(at, f.a) < 3.5 || mob.isInWater || (t % 10 === 9 && f.beast.foe(f))) return false;
    f.yaw += clamp(turn(yawTo(at, f.a) - f.yaw), -12, 12);
    const way = facing(f.yaw);
    if (t % 4 === 0 && !ground(f.dimension, { x: at.x + way.x * 2.5, y: at.y + 1.2, z: at.z + way.z * 2.5 }, 4)) return false;
    mob.setRotation({ x: 0, y: f.yaw });
    if (f.run(flat(at, f.a) > 14 ? 0.34 : 0.25) && t > 2) {
      if (++f.n > 4) return false;
      f.yaw += chance(0.5) ? 55 : -55;
    }
    if (t % 6 === 0 && mob.isOnGround) groundDust(f.dimension, at, 3, 0.3, 0.8);
    return true;
  },
};
/** Losreiten zu einem Ort (auch für Proben; sonst tut es der Anführer von selbst). */
export function rideOut(mob, to) {
  const f = fightOf(mob);
  f.start(roam);
  f.a = to;
}
function wander(f) {
  const { mob } = f, now = system.currentTick, leader = leaderOf(mob), at = mob.location;
  if (leader.id === mob.id) {
    f.data.outAt ??= now + 300;
    if (now < f.data.outAt || band(mob, LEAD).length < 2) return;
    f.data.outAt = now + randInt(400, 1000);
    const way = facing(rand(0, 360)), to = ground(f.dimension, { x: at.x + way.x * OUT, y: at.y + 7, z: at.z + way.z * OUT }, 14);
    if (to) rideOut(mob, to);
  } else if (flat(at, leader.location) > 14) {
    const to = leader.location;
    rideOut(mob, { x: to.x + rand(-4, 4), y: to.y, z: to.z + rand(-4, 4) });
  }
}

/** Alle des Trupps wenden sich gegen jemanden; einer bläst das Kriegshorn. */
function alarm(mob, foe) {
  for (const mate of band(mob)) if (!isFriend(mate, foe)) remember(mate, foe, 600);
  if (!due({ data: horns }, mob.dimension.id, 200)) return;
  own(mob, "horn", 3);
}
const horns = {};

beast(CENTAUR, {
  peaceful: true, range: FAR, might: 6, arts: { ride, roam }, passing: ["aim"],
  think: (f, foe) => void (!foe && !f.mob.getComponent("minecraft:leashable")?.isLeashed && due(f, "trupp", 20) && wander(f)),
  foe(f) {
    const { mob } = f, known = knownFoe(mob, FAR);
    if (known && !isFriend(mob, known)) return known;
    if (known) forget(mob.id);
    if (due(f, "beute", 40)) {
      f.data.prey = f.dimension.getEntities({ families: ["monster"], location: mob.location, maxDistance: HUNT, closest: 6 })
        .find(e => isEnemy(e) && !CALM.test(e.typeId) && !e.isInWater && valid(e) && sees(mob, e));
    }
    return f.data.prey?.isValid && valid(f.data.prey) && f.distanceTo(f.data.prey) < HUNT * 1.4 ? f.data.prey : (f.data.prey = undefined);
  },
  hurt(f, hit) {
    const { attacker } = hit;
    if (!attacker?.isValid || attacker.typeId === CENTAUR) return;
    // Wer einen von ihnen schlägt, ist nicht länger ihr Freund
    if (attacker.typeId === "minecraft:player") for (const mate of band(f.mob, BAND * 1.5)) if (isFriend(mate, attacker)) write(mate, FRIENDS, friends(mate).filter(id => id !== attacker.id));
    alarm(f.mob, attacker);
  },
});

// ------------------------------------------------------------------------------------------- Freund der Steppe
touch(CENTAUR, [{
  name: "gift",
  when: ({ entity, player, item }) => item?.typeId === "minecraft:golden_carrot" && knownFoe(entity, FAR)?.id !== player.id,
  run({ entity, player }) {
    consume(player);
    for (const mate of band(entity)) {
      write(mate, FRIENDS, [...new Set([...friends(mate), player.id])].slice(-24));
      if (knownFoe(mate, FAR)?.id === player.id) forget(mate.id);
      for (let i = 0; i < 4; i++) particle(mate.dimension, "minecraft:heart_particle", { x: mate.location.x + rand(-0.8, 0.8), y: mate.location.y + rand(1.6, 2.8), z: mate.location.z + rand(-0.8, 0.8) });
    }
    own(entity, "gift", 1.2);
    emit("feat", { player, id: "adventure/centaur_friend" });
  },
}]);

/** Wer ihren Freund angreift (nie Spieler) und womit er kämpft, darauf schießen sie. */
afterDamage("Zentauren", hit => {
  const { attacker, target } = hit;
  if (!attacker?.isValid || !target.isValid || !all(CENTAUR).length) return;
  const [friend, foe] = target.typeId === "minecraft:player" ? [target, attacker] : attacker.typeId === "minecraft:player" && isEnemy(target) ? [attacker, target] : [];
  if (!friend || foe.typeId === "minecraft:player" || foe.typeId === CENTAUR) return;
  for (const mob of all(CENTAUR)) if (mob.dimension.id === friend.dimension.id && dist(mob.location, friend.location) < BAND && isFriend(mob, friend)) remember(mob, foe, 300);
});
/** Rückendeckung: Sie erlegen etwas, das es auf ihren Freund abgesehen hatte. */
world.afterEvents.entityDie.subscribe(guard("Zentaur erlegt", ({ deadEntity, damageSource }) => {
  const mob = damageSource.damagingEntity;
  if (!mob?.isValid || mob.typeId !== CENTAUR || !deadEntity.isValid) return;
  const prey = knownFoe(deadEntity, 64);
  if (isFriend(mob, prey)) emit("feat", { player: prey, id: "adventure/centaur_rescue" });
}));
