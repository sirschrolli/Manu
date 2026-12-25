// Wesen des Ends und der Leere: Rissjäger (Phasensprung, Geheul), Chorusschlund (Ranken, Speien, wurzelt um), Zerrling (blinzelt), Splitterwächter
// (ruht, bis jemand kommt, und kehrt danach an seinen Platz zurück) und Leerenschlund (saugt ein und beißt).
import { system, world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { read, write } from "../../core/store.js";
import { guard, later } from "../../core/time.js";
import { chance, dist, facing, norm, rand, sub } from "../../core/vec.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { beast, fights } from "../fight.js";
import { ground, dust, own, shock, slash, sparks } from "../fx.js";
import { pace } from "../pace.js";
import { lead, lob, shoot } from "../shots.js";
import { knock, middle } from "../strike.js";
import { behind, drag, due, effect, glide, hop, slow } from "./lib.js";

const rift = (mob, count = 24) => dust(mob.dimension, middle(mob), 0x9a5af0, { count, wide: 0.5, high: 0.7, speed: 1.2 });

beast("kingdomsatwar:rift_hound", {
  arts: {
    howl: {
      clip: "howl", windup: 8, recover: 24, cooldown: [500, 300], first: 60, reach: [5, 24],
      begin: f => own(f.mob, "howl", 1.8),
      act(f) {
        for (const player of f.dimension.getPlayers({ location: f.mob.location, maxDistance: 16 })) effect(player, "darkness", 70);
        for (const mate of f.dimension.getEntities({ type: f.mob.typeId, location: f.mob.location, maxDistance: 24 })) effect(mate, "speed", 200);
        return false;
      },
    },
    phase: {
      windup: 10, recover: 4, cooldown: [110, 50], reach: [6, 20], ready: () => chance(1 / 8), untouchable: true,
      begin(f) {
        own(f.mob, "phase", 1.3);
        rift(f.mob);
        effect(f.mob, "invisibility", 12, 0, false);
      },
      act(f) {
        const { mob, target } = f, to = target?.isValid && behind(target, 2.2, { clear: 1 });
        mob.removeEffect("invisibility");
        if (to && hop(mob, to, target.location)) {
          rift(mob);
          own(mob, "phase", 1.2, 1.2);
          if (f.distance < 3.2) {
            play(mob, "bite");
            if (f.strike(target)) slow(target, 40);
          }
        }
        return false;
      },
      end: f => f.mob.removeEffect("invisibility"),
    },
  },
  guard: (f, hit) => void (f.art?.untouchable && f.phase === "windup" && (hit.cancel = true)),
  struck(f, victim) {
    slow(victim, 40);
    if (f.phase === "idle") play(f.mob, "bite"), own(f.mob, "bite", 1);
  },
});
// Rissjäger weichen jedem zweiten Geschoss durch die Leere aus
world.afterEvents.entitySpawn.subscribe(guard("Rissjäger", ({ entity }) => {
  if (!entity.isValid || !entity.hasComponent("minecraft:projectile")) return;
  const hounds = [...fights.values()].filter(f => f.mob.typeId === "kingdomsatwar:rift_hound" && f.lastFoe && (f.data.slips ?? 0) < system.currentTick);
  if (!hounds.length) return;
  later(1, () => {
    if (!entity.isValid) return;
    const from = entity.location, v = entity.getVelocity(), speed = Math.hypot(v.x, v.y, v.z);
    for (const f of hounds) {
      if (!f.mob.isValid || speed < 0.4 || f.mob.dimension.id !== entity.dimension.id) continue;
      const rel = sub(middle(f.mob), from), along = (rel.x * v.x + rel.y * v.y + rel.z * v.z) / speed;
      if (along < 0 || along > 40 || Math.hypot(rel.x - v.x * along / speed, rel.y - v.y * along / speed, rel.z - v.z * along / speed) > 1.3 || !chance(0.5)) continue;
      f.data.slips = system.currentTick + 60;
      const side = facing(f.mob.getRotation().y + (chance(0.5) ? 90 : -90)), at = f.mob.location, spot = ground(f.dimension, { x: at.x + side.x * 3, y: at.y + 1, z: at.z + side.z * 3 }, 4);
      rift(f.mob, 14);
      if (spot) hop(f.mob, spot);
    }
  }, "Rissjäger");
}));

const lash = side => ({
  clip: `lash_${side}`, windup: 6, recover: 6, cooldown: [24, 12], reach: [0, 4.8], ready: () => chance(0.5),
  begin: f => own(f.mob, "lash", 1),
  act(f) {
    if (f.distance < 5.4 && f.inFront(f.target, 75) && f.strike(f.target)) drag(f.target, f.mob.location, 0.45, 0.12);
    slash(f.dimension, f.beside(side === "left" ? -30 : 30, 1.6, 0.5), 0xb070ff, 1.4);
    return false;
  },
});
beast("kingdomsatwar:chorus_maw", {
  sure: true, range: 18,
  arts: {
    bite: {
      clip: "bite", windup: 5, recover: 5, cooldown: [22, 10], reach: [0, 2.6],
      begin: f => own(f.mob, "bite", 1.2),
      act: f => (f.distance < 3.2 && f.strike(f.target, [8 / 6]), false),
    },
    lash_left: lash("left"), lash_right: lash("right"),
    spit: {
      clip: "spit", windup: 8, recover: 8, cooldown: [70, 40], reach: [4.5, 16], sight: true,
      begin: f => own(f.mob, "spit", 1),
      act(f) {
        const from = f.beside(0, 0.2, 0.9), to = middle(f.target), ticks = Math.max(6, Math.round(dist(from, to) / 0.8));
        shoot(f.mob, "CHORUS", from, lob(from, to, ticks), 3, {
          hit(victim) {
            // eine Chorusfrucht im Gesicht: irgendwohin im Umkreis von fünf Blöcken
            effect(victim, "nausea", 80);
            for (let i = 0; i < 8; i++) {
              const at = victim.location, spot = ground(victim.dimension, { x: at.x + rand(-5, 5), y: at.y + 3, z: at.z + rand(-5, 5) }, 8);
              if (spot && hop(victim, spot)) break;
            }
          },
        });
        return false;
      },
    },
  },
  think(f, foe, near) {
    const open = near <= 14;
    if (open !== !!f.data.open) {
      f.data.open = open;
      pose(f.mob, "open", open);
      if (open) own(f.mob, "open", 1.2);
    }
    return open ? undefined : false;
  },
  hurt(f, hit) {
    const life = f.mob.getComponent("minecraft:health"), now = system.currentTick;
    if (!hit.attacker || !life || life.currentValue > life.effectiveMax / 2 || now < (f.data.moves ?? 0) || !chance(0.5)) return;
    // wurzelt um: verschwindet und wächst ein paar Blöcke weiter wieder heraus
    for (let i = 0; i < 10; i++) {
      const at = f.mob.location, spot = ground(f.dimension, { x: at.x + rand(-6, 6), y: at.y + 3, z: at.z + rand(-6, 6) }, 8);
      if (!spot || !/end_stone|nylium|moss|stone/.test(f.dimension.getBlock({ ...spot, y: spot.y - 0.5 })?.typeId ?? "")) continue;
      rift(f.mob);
      if (!hop(f.mob, spot)) continue;
      f.data.moves = now + 300;
      own(f.mob, "teleport", 1.2);
      rift(f.mob);
      return;
    }
  },
});

/** Blinzelt an einen Ort; mit Riss davor und danach. */
function blink(mob, spot, look) {
  rift(mob, 16);
  if (!hop(mob, spot, look)) return false;
  own(mob, "blink", 1);
  rift(mob, 16);
  pose(mob, "since_blink", true);
  later(8, () => mob.isValid && pose(mob, "since_blink", false), "Zerrling");
  return true;
}
beast("kingdomsatwar:distortling", {
  arts: {
    blink: {
      windup: 4, recover: 3, cooldown: [60, 50], reach: [4.5, 24], ready: () => chance(1 / 8), root: false,
      act(f) {
        const spot = behind(f.target, 1.8);
        if (spot) blink(f.mob, spot, f.target.location);
        return false;
      },
    },
  },
  hurt(f) {
    if (!chance(0.45) || !due(f, "flucht", 15)) return;
    const at = f.mob.location;
    for (let i = 0; i < 8; i++) {
      const way = facing(rand(0, 360)), far = rand(4, 8), spot = ground(f.dimension, { x: at.x + way.x * far, y: at.y + 2, z: at.z + way.z * far }, 6);
      if (spot && blink(f.mob, spot)) return;
    }
  },
  struck: (f, victim) => void slow(victim, 50, 1),
});

// Der Splitterwächter ruht wie eine Statue, bis ihm jemand nahe kommt oder ihn schlägt. Ist der Kampf vorbei, geht er an seinen Platz zurück und ruht wieder.
const HOME = "kaw:home", WAKE = 9, STARS = 0xe8dcff, MARBLE = 0xcfc8e0;
/** Wer ruht, hat keine Ziele, dreht auch den Kopf nicht und lässt sich nicht schieben (Gruppe kaw:awake, tools/kaw/minds/shard_warden.json). */
function wake(f, awake) {
  const { mob } = f;
  Object.assign(f.data, { awake, quiet: undefined });
  mob.triggerEvent(awake ? "kaw:wake" : "kaw:rest");
  pose(mob, "open", awake);
  if (awake) pace(mob, "Schlaf");
  else pace(mob, "Schlaf", 0);
}
const awaken = {
  clip: "awaken", windup: 34, cooldown: [0, 0], ready: () => false,
  begin(f) {
    wake(f, true);
    own(f.mob, "awaken", 1.6);
    const at = middle(f.mob, 0.9);
    sparks(f.dimension, at, STARS, { count: 24, wide: 0.6, high: 0.8, speed: 1.2 });
    dust(f.dimension, middle(f.mob), MARBLE, { count: 30, wide: 0.7, high: 1, speed: 1, rise: -2 });
  },
  act: () => false,
};
beast("kingdomsatwar:shard_warden", {
  sure: true, range: 28,
  arts: {
    awaken,
    slam: {
      clip: "slam", windup: 15, recover: 11, cooldown: [70, 40], reach: [0, 3.6], ground: true,
      begin: f => own(f.mob, "charge", 1.2, 0.7),
      act(f) {
        const at = f.beside(0, 0.45, 0);
        own(f.mob, "slam", 2, 0.75);
        shock(f.dimension, at, 0xb060ff, { radius: 0.5, growth: 0.45, ticks: 9 });
        sparks(f.dimension, at, STARS, { count: 30, wide: 1.8, high: 0.2, speed: 2.4 });
        for (const victim of f.within(at, 4.5)) {
          const share = Math.max(0.4, 1 - dist(victim.location, at) / 5);
          if (victim.isOnGround || victim.location.y <= at.y + 1.5) f.strike(victim, [1.1 * share]) && knock(at, victim, 1.1 * share, 0.55 * share - 0.22);
        }
        return false;
      },
    },
    // Drei Splitter aus der erhobenen Hand; ein gut gezielter Schlag schickt sie zurück (../shots.js)
    volley: {
      clip: "volley", windup: 20, recover: 8, cooldown: [80, 40], reach: [5, 22], sight: true, longest: 12,
      begin: f => own(f.mob, "charge", 1.4),
      act(f, t) {
        if (t % 5) return true;
        if (!f.target?.isValid) return false;
        const nth = t / 5, from = f.beside(61, 0.5, 1.07), to = lead(f.target, dist(from, f.target.location) / 1.15 * 0.8, 0.7), way = sub(to, from);
        const loose = 0.045 * Math.hypot(way.x, way.y, way.z) * (nth ? 1 : 0.2), some = () => rand(-0.5, 0.5) * loose;
        const go = norm({ x: way.x + some(), y: way.y + some() / 2, z: way.z + some() });
        shoot(f.mob, "SHARD", from, { x: go.x * 1.15, y: go.y * 1.15, z: go.z * 1.15 }, 6);
        own(f.mob, "shoot", 1.4, 0.9 + nth * 0.12);
        return t < 10;
      },
    },
  },
  start(f) {
    const { mob } = f, at = mob.location;
    if (!read(mob, HOME)) write(mob, HOME, { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 });
    // (schlief die Welt ein, während er unterwegs war, geht er jetzt erst einmal heim)
    wake(f, dist(at, read(mob, HOME)) > 2.5);
  },
  think(f, foe) {
    const { mob, data } = f;
    if (!data.awake) {
      if (foe && f.distanceTo(foe) <= WAKE) f.start(f.beast.arts.awaken, foe);
      return false;
    }
    if (foe) {
      data.quiet = undefined;
      stopWalk(mob);
      return undefined;
    }
    const calm = system.currentTick - (data.quiet ??= system.currentTick), home = read(mob, HOME);
    if (calm > 40 && dist(mob.location, home) > 2) walkTo(mob, home, { speed: 0.09, reach: 1, wait: 400 });
    else if (calm > 200) {
      stopWalk(mob);
      own(mob, "awaken", 0.7, 0.6);
      wake(f, false);
    }
    return undefined;
  },
  // Ein Ruhender hat eine harte Schale; wer ihn schlägt, weckt ihn
  guard: (f, hit) => void (!f.data.awake && (hit.amount *= 0.5)),
  hurt(f, hit) {
    if (!f.data.awake && f.phase === "idle") f.start(f.beast.arts.awaken, hit.attacker);
  },
  struck(f, victim) {
    if (f.phase !== "idle") return;
    play(f.mob, "attack");
    own(f.mob, "slam", 0.8, 1.3);
    if (victim.isValid) victim.applyImpulse({ x: 0, y: 0.35, z: 0 });
  },
});

beast("kingdomsatwar:void_maw", {
  sure: true, range: 28,
  arts: {
    bite: {
      clip: "attack", windup: 4, recover: 8, cooldown: [24, 10], reach: [0, 2.4],
      begin: f => own(f.mob, "bite", 1.4),
      act(f) {
        if (f.distance < 3 && f.strike(f.target)) effect(f.target, "hunger", 120, 1), slow(f.target, 30, 1);
        return false;
      },
    },
    inhale: {
      windup: 10, recover: 16, cooldown: [90, 60], reach: [2.5, 11], sight: true, longest: 51,
      begin(f) {
        pose(f.mob, "open", true);
        own(f.mob, "inhale", 1.6);
      },
      act(f, t) {
        const victim = f.target, mouth = middle(f.mob, 0.52);
        if (!victim?.isValid || f.taken >= 6) return false;                     // wer zuschlägt, unterbricht den Sog
        const d = sub(mouth, middle(victim)), far = Math.hypot(d.x, d.y, d.z);
        if (far > 0.5 && far <= 11) {
          const pull = 0.075 * (1.15 - far / 11) * (victim.isSneaking ? 0.3 : 1);
          victim.applyImpulse({ x: d.x * pull / far, y: d.y * pull / far * 0.8 + 0.006, z: d.z * pull / far });
        }
        if (t % 3 === 0) {
          const way = { x: rand(-5, 5), y: rand(-2, 3), z: rand(-5, 5) };
          sparks(f.dimension, { x: mouth.x + way.x, y: mouth.y + way.y, z: mouth.z + way.z }, 0x9a5af0, { count: 3, wide: 0.3 });
        }
        if (far < 2.2) {
          play(f.mob, "attack");
          if (f.strike(victim)) effect(victim, "hunger", 120, 1), slow(victim, 30, 1);
          return false;
        }
        return t < 50;
      },
      end: f => pose(f.mob, "open", false),
    },
    // treibt pumpend auf sein Opfer zu
    drift: {
      windup: 1, cooldown: [0, 0], reach: [2, 28], longest: 22,
      act(f, t) {
        if (!f.target?.isValid) return false;
        const to = sub(middle(f.target), middle(f.mob, 0.52)), far = Math.hypot(to.x, to.y, to.z) || 1, beat = 0.05 + 0.13 * Math.max(0, Math.sin(system.currentTick * 0.16));
        glide(f.mob, { x: to.x / far * beat, y: to.y / far * beat, z: to.z / far * beat });
        return t < 18;
      },
    },
  },
});
