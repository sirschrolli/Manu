// Wesen des Ends und der Leere: Rissjäger (Phasensprung, Geheul), Chorusschlund (Ranken, Speien, wurzelt um), Zerrling (blinzelt), Splitterwächter
// (ruht, bis jemand kommt, und kehrt danach an seinen Platz zurück) und Leerenschlund (saugt ein und beißt).
import { system } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { read, write } from "../../core/store.js";
import { sound } from "../../core/fx.js";
import { later } from "../../core/time.js";
import { chance, clamp, dist, facing, norm, rand, randInt, sub } from "../../core/vec.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { beast } from "../fight.js";
import { ground, dust, own, shock, slash, sparks } from "../fx.js";
import { sees } from "../foes.js";
import { pace } from "../pace.js";
import { lead, lob, shoot } from "../shots.js";
import { knock, middle } from "../strike.js";
import { behind, drag, due, effect, glide, hop, often, slow } from "./lib.js";

const rift = (mob, count = 24) => dust(mob.dimension, middle(mob), 0x9a5af0, { count, wide: 0.5, high: 0.7, speed: 1.2 });

beast("kingdomsatwar:rift_hound", {
  arts: {
    howl: {
      clip: "howl", windup: 8, recover: 24, cooldown: [468, 300], first: 60, reach: [5, 24],
      begin: f => own(f.mob, "howl", 3, rand(0.9, 1.05)),
      act(f) {
        for (const player of f.dimension.getPlayers({ location: f.mob.location, maxDistance: 16, excludeGameModes: ["Creative", "Spectator"] })) effect(player, "darkness", 70);
        for (const mate of f.dimension.getEntities({ type: f.mob.typeId, location: f.mob.location, maxDistance: 16 })) effect(mate, "speed", 200);
        rift(f.mob, 30);
        return false;
      },
    },
    phase: {
      windup: 10, recover: 4, cooldown: [96, 50], reach: [6, 20], ready: () => often(1 / 8), untouchable: true,
      begin(f) {
        own(f.mob, "phase", 1.6, 1);
        rift(f.mob, 40);
        effect(f.mob, "invisibility", 12, 0, false);
      },
      act(f) {
        const { mob, target } = f, to = target?.isValid && behind(target, 2.2, { clear: 1 });
        mob.removeEffect("invisibility");
        const moved = to && hop(mob, to, target.location);
        own(mob, "phase", 1.6, 0.7);
        rift(mob, 40);
        if (moved) {
          if (f.distance < 3.2) {
            own(mob, "bite", 1.3, rand(0.9, 1.1));
            play(mob, "bite");
            if (f.strike(target)) slow(target, 40);
          }
        }
        return false;
      },
      end: f => f.mob.removeEffect("invisibility"),
    },
  },
  // Zwischen den Welten trifft ihn nichts – und jedem zweiten Geschoss weicht er durch die Leere aus: Gleich darauf steht er hinter dem Schützen
  guard(f, hit) {
    if (f.art?.untouchable && f.phase === "windup") return void (hit.cancel = true);
    const { target: mob, projectile } = hit, { lastFoe, foe } = f;
    if (!projectile || !lastFoe || !foe?.isValid || f.phase !== "idle" || f.next.phase > system.currentTick + 60 || !chance(0.5)) return undefined;
    hit.cancel = true;
    f.next.phase = system.currentTick + 100;
    later(1, () => mob.isValid && foe.isValid && f.phase === "idle" && f.start(f.beast.arts.phase, foe), "Rissjäger");
    return undefined;
  },
  struck(f, victim) {
    slow(victim, 40);
    if (f.phase === "idle") play(f.mob, "bite");
  },
});
/** Abwechselnd links und rechts; beide teilen sich eine Wartezeit. */
const lash = side => ({
  clip: `lash_${side}`, windup: 6, recover: 8, cooldown: [10, 12], reach: [0, 4.8], ready: f => f.now >= (f.data.lashAt ?? 0) && f.data.lashed !== side,
  begin: f => void Object.assign(f.data, { lashed: side, lashAt: f.now + randInt(24, 36) }),
  act(f) {
    own(f.mob, "lash", 1.4, rand(0.9, 1.1));
    if (f.distance < 5.4 && f.inFront(f.target, 75) && f.strike(f.target)) drag(f.target, f.mob.location, 0.9, 0.22), rift(f.target, 12);
    slash(f.dimension, f.beside(side === "left" ? -30 : 30, 1.6, 0.5), 0xb070ff, 1.4);
    return false;
  },
});
beast("kingdomsatwar:chorus_maw", {
  sure: true, range: 18, passing: ["open"],
  arts: {
    bite: {
      clip: "bite", windup: 5, recover: 7, cooldown: [10, 10], reach: [0, 2.6],
      act: f => (own(f.mob, "bite", 1.4, rand(0.9, 1.1)), f.distance < 3.2 && f.strike(f.target, [8 / 6]), false),
    },
    lash_left: lash("left"), lash_right: lash("right"),
    spit: {
      clip: "spit", windup: 8, recover: 8, cooldown: [54, 40], reach: [4.5, 16], sight: true,
      act(f) {
        const from = f.beside(0, 0.2, 0.9), to = lead(f.target, 6), ticks = clamp(Math.round(dist(from, to) * 1.6), 8, 26);
        own(f.mob, "spit", 1.4, rand(0.9, 1.1));
        shoot(f.mob, "CHORUS", from, lob(from, to, ticks), 3, {
          hit(victim) {
            // eine Chorusfrucht im Gesicht: irgendwohin im Umkreis von fünf Blöcken
            effect(victim, "nausea", 80);
            sound(victim.dimension, "minecraft:item.chorus_fruit.teleport", victim.location);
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
      own(f.mob, "open", 1.4, open ? 1 : 0.7);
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
      own(f.mob, "teleport", 1.6, 1);
      rift(f.mob);
      return;
    }
  },
});

/** Blinzelt an einen Ort; mit Riss davor und danach. */
function blink(mob, spot, look) {
  rift(mob, 16);
  if (!hop(mob, spot, look)) return false;
  own(mob, "blink", 1, rand(0.85, 1.15));
  rift(mob, 16);
  pose(mob, "since_blink", true);
  later(8, () => mob.isValid && pose(mob, "since_blink", false), "Zerrling");
  return true;
}
beast("kingdomsatwar:distortling", {
  passing: ["since_blink"],
  arts: {
    blink: {
      windup: 4, recover: 3, cooldown: [57, 50], reach: [4.5, 24], ready: () => often(1 / 8), root: false,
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
    if (victim.isValid) victim.applyImpulse({ x: 0, y: 0.35, z: 0 });
  },
});

// Leerenschlund: kreist über seiner Beute, kommt heran, reißt das Maul auf und saugt; ist sie am Maul, schnappt er zu. Danach hält er wieder Abstand.
beast("kingdomsatwar:void_maw", {
  sure: true, range: 28, passing: ["open"],
  arts: {
    // (für sich allein nur in Proben: Er beißt am Ende des Sogs)
    bite: {
      clip: "attack", windup: 4, recover: 8, cooldown: [24, 10], reach: [0, 2.4], ready: () => false,
      act: f => (f.distance < 3 && snap(f, f.target), false),
    },
    inhale: {
      windup: 1, recover: 1, cooldown: [0, 0], reach: [0, 7.5], sight: true, longest: 52, root: false, ready: f => f.now >= (f.data.rest ??= f.now + 20),
      begin(f) {
        pose(f.mob, "open", true);
        own(f.mob, "inhale", 1.6, rand(0.95, 1.05));
        f.data.rest = f.now + 50 + randInt(50, 80);
      },
      act(f, t) {
        const { mob, target: victim } = f, mouth = middle(mob, 0.52);
        if (!victim?.isValid) return false;
        if (f.taken >= 6) {                                                       // wer zuschlägt, unterbricht den Sog
          own(mob, "hurt", 1, 1.3);
          f.data.rest = f.now + randInt(60, 90);
          return false;
        }
        // er bleibt über seiner Beute schweben, das Maul nach unten
        const at = mob.location, over = { x: victim.location.x - at.x, y: victim.location.y + 1.6 - at.y, z: victim.location.z - at.z }, away = Math.hypot(over.x, over.y, over.z) || 1, step = Math.min(0.09, away * 0.1);
        glide(mob, { x: over.x / away * step, y: over.y / away * step, z: over.z / away * step });
        const d = sub(mouth, middle(victim)), far = Math.hypot(d.x, d.y, d.z);
        if (t % 5 === 0) f.data.sees = sees(mob, victim);
        if (far > 0.5 && far <= 11 && f.data.sees !== false) {
          const pull = 0.075 * (1.15 - far / 11) * (victim.isSneaking ? 0.3 : 1);
          victim.applyImpulse({ x: d.x * pull / far, y: d.y * pull / far * 0.8 + 0.006, z: d.z * pull / far });
        }
        if (t % 3 === 0) {
          const way = { x: rand(-5, 5), y: rand(-2, 3), z: rand(-5, 5) };
          sparks(f.dimension, { x: mouth.x + way.x, y: mouth.y + way.y, z: mouth.z + way.z }, 0x9a5af0, { count: 3, wide: 0.3 });
        }
        if (far < 2.2) {
          play(mob, "attack", { quiet: true });
          snap(f, victim);
          f.data.rest = f.now + randInt(70, 100);
          return false;
        }
        return t < 50 && !(f.data.sees === false && t % 10 === 0 && far > 7.7);
      },
      end: f => pose(f.mob, "open", false),
    },
    // treibt pumpend: über seine Beute, solange er saugen will, sonst im weiten Kreis um sie herum
    drift: {
      windup: 1, cooldown: [0, 0], reach: [0, 28], longest: 22,
      act(f, t) {
        const { mob, target } = f;
        if (!target?.isValid) return false;
        const at = target.location, waits = f.now < (f.data.rest ?? 0), a = f.now * 0.04 + (f.data.turn ??= rand(0, 6.28));
        const to = waits ? { x: at.x + Math.cos(a) * 6, y: at.y + 3.5, z: at.z + Math.sin(a) * 6 } : { x: at.x, y: at.y + 2.6, z: at.z };
        const way = sub(to, mob.location), far = Math.hypot(way.x, way.y, way.z) || 1, beat = Math.min(far * 0.2, 0.05 + 0.13 * Math.max(0, Math.sin(f.now * 0.16)));
        glide(mob, { x: way.x / far * beat, y: way.y / far * beat, z: way.z / far * beat });
        return t < 18 && !(t % 6 === 5 && f.waiting);
      },
    },
  },
});
function snap(f, victim) {
  own(f.mob, "bite", 1.4, rand(0.9, 1.1));
  if (f.strike(victim)) effect(victim, "hunger", 120, 1), slow(victim, 30, 1);
  rift(victim, 10);
}
