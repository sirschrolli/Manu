// Wesen der Schattenwelt: Nachtwidder (stürmt geradeaus, prallt gegen Wände), Schattenpirscher (kommt, wenn man wegsieht), Kristallkrabbler (wer ihn
// schlägt, schneidet sich) und Seelenreiher (Schnabelstoß, Schwingenschlag, Sturzflug).
import { system } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { clear } from "../../core/ray.js";
import { chance, dist, facing, flat, norm, rand, sub, yawTo } from "../../core/vec.js";
import { beast } from "../fight.js";
import { players } from "../foes.js";
import { crit, dust, groundDust, own, shock, slash, snd, sparks, spike, warnRing } from "../fx.js";
import { pace } from "../pace.js";
import { deal, fling, middle } from "../strike.js";
import { due, effect, often, propel, slow } from "./lib.js";

beast("kingdomsatwar:night_ram", {
  passing: ["lowered"],
  arts: {
    charge: {
      windup: 30, recover: 10, cooldown: [110, 60], first: 40, reach: [5, 16], level: 3, ground: true, sight: true, lock: 6, longest: 90,
      begin(f) {
        pose(f.mob, "lowered", true);
        play(f.mob, "prepare", { quiet: true });
        own(f.mob, "bleat", 2.2, 0.85);
      },
      // scharrt zweimal: Erde und Frost fliegen hinter ihm auf
      warn(f, t) {
        if (t !== 9 && t !== 21) return;
        own(f.mob, "scrape", 1.4, rand(0.9, 1.1));
        groundDust(f.dimension, f.beside(180, 0.2, 0), 22, 0.3, 1.6);
        sparks(f.dimension, middle(f.mob), 0xe0f4ff, { count: 6, wide: 0.4, high: 0.3, speed: 0.3 });
      },
      act(f, t) {
        if (t === 0) own(f.mob, "charge", 2.4, 1), (f.a = f.mob.location);
        if (f.n) {                                                  // benommen: steht und taumelt, Sterne kreisen um den Kopf
          const at = f.mob.location, ahead = facing(f.yaw), a = system.currentTick * 0.35;
          if (t % 4 === 0) crit(f.dimension, { x: at.x + ahead.x * 1.1 + Math.cos(a) * 0.5, y: at.y + 1.8, z: at.z + ahead.z * 1.1 + Math.sin(a) * 0.5 }, 1);
          return t < f.n;
        }
        const blocked = f.run(0.62);
        if (t % 2 === 0) groundDust(f.dimension, f.mob.location, 4, 0.3, 0.8);
        for (const victim of f.within(f.beside(0, 0.4, 0), 1.2)) {
          if (!f.strike(victim, [9 / 7])) continue;
          fling(victim, facing(f.yaw).x * 1.9, 0.55, facing(f.yaw).z * 1.9);
          own(f.mob, "impact", 2, 1.1);
          play(f.mob, "butt");
          return false;
        }
        if (blocked && t > 2) {
          f.n = t + 50;
          f.data.dazed = system.currentTick + 50;
          pose(f.mob, "lowered", false);
          play(f.mob, "stun", { quiet: true });
          own(f.mob, "impact", 2.4, 0.7);
          crit(f.dimension, f.beside(0, 0.3, 0.8), 16);
          return true;
        }
        return t < 40 && dist(f.a, f.mob.location) < 16;
      },
      end: f => pose(f.mob, "lowered", false),
    },
    stomp: {
      clip: "stomp", windup: 14, recover: 10, cooldown: [96, 60], reach: [0, 3.4], ground: true, ready: () => often(0.25),
      begin(f) {
        own(f.mob, "bleat", 1.8, 1.1);
        warnRing(f.dimension, f.mob.location, 3.6, 14, 0xa070ff);
      },
      act(f) {
        own(f.mob, "stomp", 2.4, 1);
        shock(f.dimension, f.mob.location, 0xa070ff, { radius: 0.5, growth: 0.4, ticks: 9 });
        for (let i = 0; i < 8; i++) {
          const way = facing(i * 45);
          spike(f.dimension, { x: f.mob.location.x + way.x * 2.4, y: f.mob.location.y, z: f.mob.location.z + way.z * 2.4 }, 0.8, 0xa070ff, true);
        }
        for (const victim of f.within(f.mob.location, 3.6)) {
          if (!victim.isOnGround && victim.location.y - f.mob.location.y > 0.6) continue;
          if (f.burn(victim, 5)) slow(victim, 60, 1), fling(victim, 0, 0.45, 0);
        }
        return false;
      },
    },
  },
  guard: (f, hit) => void ((f.data.dazed ?? 0) > system.currentTick && (hit.amount *= 1.5)),
  struck(f, victim) {
    if (f.phase !== "idle") return;
    play(f.mob, "butt");
    f.knock(victim, 0, 0.13);
  },
});

/** Sieht ihn gerade jemand an (und steht nichts dazwischen)? */
function watched(mob) {
  const at = middle(mob, 0.6);
  return players().some(p => {
    if (!p.fair || p.dimension !== mob.dimension.id || !p.player.isValid || dist(p.at, mob.location) >= 32) return false;
    const eyes = p.player.getHeadLocation(), look = p.player.getViewDirection(), to = norm(sub(at, eyes));
    return look.x * to.x + look.y * to.y + look.z * to.z > 0.86 && clear(mob.dimension, eyes, at);
  });
}
/** Wie deutlich man ihn sieht: 0 durchscheinend, 1 fast unsichtbar (auf der Jagd), 2 ganz (das Aussehen dazu: tools/kaw/entity_table.py). */
const SIGHT = "kingdomsatwar:sight";
beast("kingdomsatwar:shade_stalker", {
  sure: true,
  think(f, foe) {
    const { mob } = f, seen = foe && watched(mob);
    pace(mob, "Blick", !foe ? 1 : seen ? 0.45 : 1.45);
    const sight = !foe ? 0 : seen ? 2 : 1;
    if (sight !== f.data.sight) mob.setProperty(SIGHT, (f.data.sight = sight));
    if (seen && due(f, "rauch", 12)) dust(mob.dimension, middle(mob, 0.5), 0x2a2438, { count: 5, wide: 0.4, high: 0.7 });
  },
  struck(f, victim) {
    effect(victim, "darkness", 70);
    if (f.phase === "idle") play(f.mob, "attack");
  },
});

beast("kingdomsatwar:crystal_crawler", {
  hurt(f, hit) {
    if (!hit.melee || !hit.attacker?.isValid || dist(hit.attacker.location, f.mob.location) > 3 || !chance(0.25)) return;
    deal(f.mob, hit.attacker, 2, { cause: "thorns" });
    snd(f.mob, "minecraft:block.amethyst_cluster.break", 1, 1.2);
    spike(f.dimension, f.mob.location, 0.5, 0x9adfff, true);
  },
  struck: f => void (f.phase === "idle" && play(f.mob, "attack")),
});

beast("kingdomsatwar:soul_heron", {
  range: 24, sure: true, passing: ["flying"],
  arts: {
    buffet: {
      clip: "buffet", windup: 10, recover: 8, cooldown: [82, 60], reach: [0, 2.4], ready: () => often(1 / 3),
      act(f) {
        own(f.mob, "wings", 2, 0.8);
        for (const victim of f.within(f.mob.location, 3.4)) {
          if (!f.inFront(victim, 100)) continue;
          if (f.burn(victim, 3)) effect(victim, "blindness", 45);
          f.knock(victim, 1.15, 0.2);
        }
        slash(f.dimension, f.beside(0, 1, 0.5), 0x9affd8, 1.6);
        return false;
      },
    },
    stab: {
      clip: "stab", windup: 9, recover: 9, cooldown: [6, 14], reach: [0, 3.6],
      act(f) {
        own(f.mob, "stab", 1.4, rand(0.9, 1.1));
        if (f.distance <= 4.2 && f.inFront(f.target, 60) && f.strike(f.target)) slow(f.target, 50, 1), crit(f.dimension, middle(f.target, 0.6), 10);
        return false;
      },
    },
    flight: {
      windup: 4, recover: 8, cooldown: [180, 80], reach: [7, 20], sight: true, ground: true, ready: () => often(0.1), longest: 90,
      begin(f) {
        pose(f.mob, "flying", true);
        own(f.mob, "call", 2.4, 1);
        own(f.mob, "wings", 1.6, 1.1);
        sparks(f.dimension, f.mob.location, 0x4ad8e0, { count: 16, wide: 0.8, high: 0.2, speed: 0.8, rise: 1 });
      },
      act(f, t) {
        const { mob, target } = f;
        if (!target?.isValid) return false;
        const at = target.location, here = mob.location;
        if (!f.n && t % 7 === 6) own(mob, "wings", 0.9, rand(1.2, 1.4));
        if (t < 18) return propel(mob, 0, 0.3, 0), true;
        if (!f.n) {
          // über das Opfer hinweg, dann stößt er herab
          const far = flat(here, at), way = norm({ x: at.x - here.x, y: 0, z: at.z - here.z });
          propel(mob, way.x * 0.55, Math.max(-0.1, Math.min(0.2, (at.y + 5 - here.y) * 0.2)), way.z * 0.55);
          mob.setRotation({ x: 0, y: yawTo(here, at) });
          if (far < 5 || t > 58) f.n = t, own(mob, "call", 2.6, 0.8), play(mob, "dive", { quiet: true });
          return true;
        }
        const to = norm(sub(middle(target), here));
        propel(mob, to.x * 1.15, to.y * 1.15, to.z * 1.15);
        if (dist(here, middle(target)) < 2) {
          own(mob, "stab", 1.8, 0.8);
          if (f.strike(target, [11 / 8])) f.knock(target, 1, 0.13), crit(f.dimension, middle(target, 0.6), 14);
          return false;
        }
        return t - f.n < 26 && !(mob.isOnGround && t - f.n > 6);
      },
      end: f => pose(f.mob, "flying", false),
    },
  },
  think(f, foe) {
    // Ein Revierwächter: Nur wer ihm auf zwölf Blöcke nahe kommt (oder ihn schlägt), wird gejagt
    if (foe && dist(f.mob.location, foe.location) > 12 && !f.data.angry) return false;
    if (foe) f.data.angry = true;
    else f.data.angry = false;
    if (foe && f.phase === "idle") {
      const far = f.mob.location, at = foe.location, d = flat(far, at);
      if (d > 3 && f.mob.isOnGround) propel(f.mob, (at.x - far.x) / d * 0.22, 0.1, (at.z - far.z) / d * 0.22);
    }
    return undefined;
  },
  hurt: f => void (f.data.angry = true),
});
