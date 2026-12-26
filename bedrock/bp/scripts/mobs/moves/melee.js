// Die Nahkampf-Künste der Monster (Java: entity/combat/moves/MeleeMoves). Fristen, Reichweiten, Stärken und Halbmesser kommen aus data/combat.js.
import { over } from "../../core/body.js";
import { effect, heal, health } from "../../core/combat.js";
import { apply } from "../../core/effects.js";
import { clamp, dist, flat, lerp, norm, rand, sub, yawTo } from "../../core/vec.js";
import { RULES } from "../../data/combat.js";
import { arts } from "../fight.js";
import { crack, crit, dust, groundDust, shock, slash, snd, sparks, spinSlash, voice, warnRing } from "../fx.js";
import { fling, halfWidth, height, leap, middle, propel } from "../strike.js";
import { pace } from "../pace.js";
import { breakShield, disableShield } from "../shield.js";

/** Wer das Wesen gerade berührt (sein Leib, ringsum um `reach` größer). */
export function contacts(f, reach) {
  const at = f.mob.location, half = halfWidth(f.mob), tall = height(f.mob);
  return f.victims(at, half + reach + 0.6).filter(v => {
    const to = v.location;
    return Math.max(Math.abs(to.x - at.x), Math.abs(to.z - at.z)) <= half + halfWidth(v) + reach && to.y <= at.y + tall + reach && to.y + height(v) >= at.y - reach;
  });
}

/** Wo ein Schlag auf den Boden vor dem Wesen einschlägt. */
export function impact(f) {
  const p = f.beside(0, 0.9, 0);
  return { x: p.x, y: f.mob.location.y, z: p.z };
}
const eyes = f => f.mob.getHeadLocation();
const chest = (e, share = 0.6) => middle(e, share);

arts({
  // Ansprung: duckt sich, die Füße scharren – dann fliegt es auf das Ziel zu und reißt es um
  LUNGE: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 3 === 0) groundDust(f.dimension, f.mob.location, 6, 0.4, 0.8);
      if (t === f.windup - f.art.lock) dust(f.dimension, chest(f.mob, 0.5), f.color, { count: 8, wide: 0.3, high: 0.3 });
    },
    act(f, t) {
      if (t === 0) {
        f.leapTo(Math.min(1.25, leap(Math.max(0.5, flat(f.mob.location, f.target.location) - 0.8), 12, f.mob.isOnGround)), 0.46);
        snd(f.mob, "mob.breeze.jump", 0.6, 1.2);
        groundDust(f.dimension, f.mob.location, 14, 0.4, 2);
        return true;
      }
      if (!f.hit.size) {
        for (const victim of contacts(f, 0.45)) {
          if (!f.strike(victim)) continue;
          f.hit.add(victim.id);
          snd(f.mob, "game.player.attack.strong", 1, 0.8);
          crit(f.dimension, chest(victim), 10);
          break;
        }
      }
      return !(f.mob.isOnGround && t > 3) && t < 26;
    },
  },

  // Hammerschlag: hebt beide Arme, ein Kreis am Boden zeigt, wo es einschlägt – Wucht im Umkreis, bricht Schilde
  SLAM: {
    begin(f) {
      voice(f.mob);
      if (!f.family.own) snd(f.mob, "mob.ravager.bite", 0.5, 1.4);
    },
    warn(f, t) {
      if (t === f.windup - f.art.lock) {
        // voll ist der Kreis, wenn es gilt; sein Rand bleibt, bis es einschlägt (`late`)
        f.a = impact(f);
        warnRing(f.dimension, f.a, f.art.num.RADIUS, f.art.lock + 1, f.color);
        if (f.late) warnRing(f.dimension, f.a, f.art.num.RADIUS, f.art.lock + 1 + f.late, f.color, false);
      } else if (t < f.windup - f.art.lock && t % 3 === 0) dust(f.dimension, chest(f.mob, 1.1), f.color, { count: 3, wide: 0.25 });
    },
    act(f) {
      const at = f.a ?? impact(f), r = f.art.num.RADIUS;
      for (const victim of f.victims(at, r + 0.6)) {
        if (flat(victim.location, at) > r + halfWidth(victim) || Math.abs(victim.location.y - at.y) > 2) continue;
        breakShield(victim, 5);
        if (f.strike(victim)) f.knock(victim, ...f.art.knock);
      }
      groundDust(f.dimension, at, 46, r * 0.45, 3);
      shock(f.dimension, at, f.color, { radius: 0.5, growth: 0.3, ticks: 9 });
      crack(f.dimension, at, f.color, r * 0.7, 26);
      snd(f.mob, "mace.heavy_smash_ground", 1, rand(0.75, 0.9));
      return false;
    },
  },

  // Wirbelhieb: holt weit aus und dreht sich einmal um sich selbst
  SWEEP: {
    begin(f) {
      voice(f.mob);
      warnRing(f.dimension, f.mob.location, f.art.num.RADIUS, f.windup + 2 + f.late, f.color, false);
    },
    act(f, t) {
      if (t === 0) {
        snd(f.mob, "mace.smash_air", 1, 0.8);
        spinSlash(f.dimension, chest(f.mob, 0.55), 0xf4f4f4, f.art.num.RADIUS * 0.9);
      }
      if (t === 2) {
        const at = f.mob.location, r = f.art.num.RADIUS;
        for (const victim of f.victims(at, r + 0.6)) if (flat(victim.location, at) <= r + halfWidth(victim) && Math.abs(victim.location.y - at.y) < 2.4) f.strike(victim);
      }
      return t < 7;
    },
  },

  // Sturmangriff: scharrt, senkt den Kopf und stürmt los; prallt es gegen eine Wand, ist es benommen
  CHARGE: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 4 === 0) {
        groundDust(f.dimension, f.beside(180, 0.2, 0), 10, 0.25, 1.4);
        snd(f.mob, "mob.ravager.step", 0.7, 1.3);
      }
      if (t === f.windup - f.art.lock) {
        snd(f.mob, "mob.hoglin.angry", 0.7, 1.2);
        dust(f.dimension, eyes(f), f.color, { count: 10, wide: 0.25, high: 0.25, size: 1.2 });
      }
    },
    act(f, t) {
      f.steer(2.5);
      const blocked = f.run(0.62);
      f.mob.setRotation({ x: 0, y: f.yaw });
      if (t % 3 === 0) groundDust(f.dimension, f.mob.location, 8, 0.3, 1);
      if (t % 5 === 0) snd(f.mob, "mob.ravager.step", 0.8, 1.1);
      for (const victim of contacts(f, 0.55)) {
        if (!f.strike(victim)) continue;
        f.knock(victim, ...f.art.knock);
        snd(f.mob, "mob.goat.ram_impact", 1, 0.8);
        crit(f.dimension, chest(victim, 0.5), 14);
        return false;
      }
      if (t > 2 && blocked) {
        f.n = 1;
        snd(f.mob, "mob.ravager.stun", 0.9, 1.3);
        snd(f.mob, "random.anvil_land", 0.3, 0.6);
        const back = f.forward;
        propel(f.mob, -back.x * 0.3, 0.2, -back.z * 0.3);
        dust(f.dimension, chest(f.mob, 1.1), 0xffe36a, { count: 10, wide: 0.4, high: 0.05, size: 1.1, life: 2 });
        return false;
      }
      return t < f.art.num.RUN;
    },
    end: f => f.mob.clearVelocity(),
  },

  // Umklammern: packt zu und hält fest, bis man es kräftig trifft
  GRAB: {
    ready: f => !f.target.getEffect("mining_fatigue"),
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 3 === 0) dust(f.dimension, f.beside(0, 0.4, 0.6), f.color, { count: 3, wide: 0.2, high: 0.2 });
    },
    act(f, t) {
      if (t === 0) {
        if (f.distance > 2.7) {
          snd(f.mob, "game.player.attack.nodamage", 0.8, 0.8);
          return false;
        }
        f.held = f.target;
        snd(f.mob, "game.player.attack.strong", 1, 0.6);
      }
      const { held } = f, broke = f.taken >= health(f.mob).effectiveMax * f.art.num.BREAK_FREE;
      if (!held?.isValid || (health(held)?.currentValue ?? 0) <= 0 || dist(f.mob.location, held.location) > 3.4 || broke) {
        if (broke) snd(f.mob, "game.player.attack.critical", 0.8, 1.2);
        return false;
      }
      const { slowness, mining_fatigue } = f.art.effects;
      if (t % 10 === 0) {
        effect(held, "slowness", ...slowness);
        effect(held, "mining_fatigue", ...mining_fatigue);
      }
      if (t > 0 && t % 20 === 0) f.burn(held, 1.5);
      if (t % 4 === 0) {
        if (dist(f.mob.location, held.location) > 1.4) {
          const pull = norm({ ...sub(f.mob.location, held.location), y: 0 });
          fling(held, pull.x * 0.2, 0, pull.z * 0.2);
        }
        dust(f.dimension, chest(held, 0.5), f.color, { count: 3, wide: 0.3, high: 0.4 });
      }
      return t < f.art.num.HOLD;
    },
    end: f => f.held?.isValid && f.held.removeEffect("mining_fatigue"),
  },

  // Schneller, giftiger Biss
  BITE: {
    begin: f => (f.family.own ? voice(f.mob) : snd(f.mob, "mob.spider.say", 0.9, 1.5)),
    warn(f, t) {
      if (t % 2 === 0) dust(f.dimension, eyes(f), 0x58c030, { count: 2, wide: 0.15, high: 0.1 });
    },
    act(f) {
      const way = f.forward;
      propel(f.mob, way.x * 0.35, 0, way.z * 0.35);
      if (f.distance > 2.8 || !f.strike(f.target)) return false;
      const frost = f.familyName === "KRISTALLKRABBLER";
      if (frost) effect(f.target, "slowness", ...f.art.effects.slowness);
      else effect(f.target, "poison", f.art.effects.poison[0], f.mob.typeId === "minecraft:cave_spider" ? 1 : 0);
      dust(f.dimension, chest(f.target, 0.5), 0x58c030, { count: 8, wide: 0.25, high: 0.25 });
      if (!f.family.own) snd(f.mob, "mob.spider.say", 0.6, 1.7);
      return false;
    },
  },

  // Umkreisen: hält Abstand, schleicht seitwärts herum und stößt aus der Flanke zu
  CIRCLE: {
    begin(f) {
      f.n = 28 + Math.floor(Math.random() * 26);
      f.d = Math.random() < 0.5 ? 1 : -1;
      pace(f.mob, "Kunst", 0);
    },
    act(f, t) {
      if (!f.target?.isValid) return false;
      const at = f.mob.location, to = f.target.location, far = dist(at, to);
      f.yaw = yawTo(at, to);
      f.mob.setRotation({ x: 0, y: f.yaw });
      const way = norm({ ...sub(to, at), y: 0 });
      if (t < f.n) {
        // seitwärts so schnell, wie das Wesen läuft, dabei auf gut dreieinhalb Blöcke Abstand haltend
        const speed = f.mob.getComponent("minecraft:movement").defaultValue * 0.55, forth = clamp((far - 3.6) * 0.45, -0.6, 0.6);
        const last = f.b;
        if (last && t % 5 === 0) {
          if (flat(last, at) < speed * 1.2) f.d = -f.d;
          f.b = at;
        } else f.b ??= at;
        propel(f.mob, (way.x * forth - way.z * 0.75 * f.d) * speed, Math.min(0, f.mob.getVelocity().y), (way.z * forth + way.x * 0.75 * f.d) * speed);
        return true;
      }
      if (t === f.n) {
        propel(f.mob, way.x * 0.72, 0.22, way.z * 0.72);
        snd(f.mob, "mace.smash_air", 0.4, 1.6);
      }
      if (far <= 2 && !f.hit.size && f.strike(f.target)) {
        f.hit.add(f.target.id);
        slash(f.dimension, chest(f.target), 0xf4f4f4, 0.8);
        return false;
      }
      return t < f.n + 12;
    },
    end(f) {
      f.n = 0;
      pace(f.mob, "Kunst");
    },
    recover: 6,
  },

  // Deckung: von vorn kaum verwundbar; wer hineinschlägt, wird zurückgeworfen
  GUARD: {
    begin: f => snd(f.mob, "armor.equip_iron", 0.8, 0.8),
    act(f, t) {
      f.steer(12);
      f.mob.setRotation({ x: 0, y: f.yaw });
      if (t % 6 === 0) sparks(f.dimension, f.beside(0, 0.2, 0.65), 0xc8d0e0, { count: 3, wide: 0.2, high: 0.25, size: 0.7 });
      if (f.n === -1) {
        snd(f.mob, "random.break", 0.6, 1.3);
        return false;
      }
      if (f.parried) {
        snd(f.mob, "item.shield.block", 1, rand(0.8, 1.1));
        crit(f.dimension, f.beside(0, 0.2, 0.6), 14);
        if (f.distance <= 3.4) {
          snd(f.mob, "game.player.attack.strong", 1, 0.8);
          slash(f.dimension, chest(f.target), 0xf4f4f4, 0.9);
          f.strike(f.target);
        }
        return false;
      }
      return t < f.art.num.HOLD;
    },
    guard(f, hit) {
      if (f.phase !== "act" || !(hit.melee || hit.projectile) || !hit.attacker) return;
      if (!f.inFront(hit.projectile ?? hit.attacker, RULES.GUARD_ANGLE)) {
        f.n = -1;
        return;
      }
      hit.amount *= 1 - RULES.GUARD_BLOCK;
      f.parried = true;
    },
  },

  // Bogenstoß: kurzer Stoß, der Abstand schafft
  BASH: {
    act(f) {
      if (f.distance <= 2.9) {
        f.strike(f.target);
        f.knock(f.target, ...f.art.knock);
        snd(f.mob, "game.player.attack.strong", 1, 1.2);
        slash(f.dimension, chest(f.target), 0xf4f4f4, 0.7);
      }
      const way = f.forward;
      propel(f.mob, -way.x * 0.5, 0.25, -way.z * 0.5);
      return false;
    },
  },

  // Schmetterlandung: der Schleim springt hoch hinauf und landet mit Wucht
  BURST: {
    warn(f, t) {
      const hot = f.mob.typeId === "minecraft:magma_cube";
      if (t % 3 === 0) dust(f.dimension, chest(f.mob, 0.2), hot ? 0xff6a00 : 0x7acc5a, { count: 5, wide: halfWidth(f.mob), speed: 0.6 });
    },
    act(f, t) {
      const hot = f.mob.typeId === "minecraft:magma_cube", color = hot ? 0xff6a00 : 0x7acc5a;
      if (t === 0) {
        f.leapTo(Math.min(1, leap(Math.max(0, flat(f.mob.location, f.target.location) - 0.5), 22, f.mob.isOnGround)), 0.92);
        snd(f.mob, hot ? "mob.magmacube.jump" : "mob.slime.jump", 1.2, 0.6);
        return true;
      }
      if (t > 3 && f.mob.isOnGround) {
        const at = f.mob.location, r = 1.4 + (f.mob.getComponent("minecraft:variant")?.value ?? 2) * 0.55;
        for (const victim of f.victims(at, r + 0.8)) {
          if (flat(victim.location, at) <= r + halfWidth(victim) && Math.abs(victim.location.y - at.y) < 2.2 && f.strike(victim)) f.knock(victim, ...f.art.knock);
        }
        dust(f.dimension, { ...at, y: at.y + 0.2 }, color, { count: 40, wide: r * 0.5, high: 0.1, speed: 3, rise: -3, size: 1.6 });
        groundDust(f.dimension, at, 30, r * 0.4, 2.5);
        shock(f.dimension, at, color, { radius: 0.4, growth: r / 8, ticks: 8 });
        snd(f.mob, hot ? "mob.magmacube.big" : "mob.slime.big", 1.6, 0.5);
        snd(f.mob, "mace.smash_ground", 0.8, 0.9);
        return false;
      }
      return t < 40;
    },
  },

  // Fußfeger: fegt dicht über dem Boden – wer springt, dem geschieht nichts
  TRIP: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 2 === 0) for (const side of [-60, -20, 20, 60]) dust(f.dimension, f.beside(side, 1.4, 0.06), f.color, { size: 0.9, wide: 0.05 });
      if (t % 3 === 0) groundDust(f.dimension, f.mob.location, 5, 0.3, 0.6);
    },
    act(f, t) {
      if (t === 0) snd(f.mob, "mace.smash_air", 1, 0.6);
      if (t <= 3) {
        const p = f.beside(-70 + t * 46, 1.3, 0);
        slash(f.dimension, { ...p, y: p.y + 0.3 }, 0xf0ead8, 0.7);
        groundDust(f.dimension, p, 5, 0.2, 1);
      }
      if (t === 1) {
        const at = f.mob.location, r = f.art.num.RADIUS;
        for (const victim of f.victims(at, r + 0.6)) {
          if (over(victim, at.y, Infinity) || Math.abs(victim.location.y - at.y) > 2.4 || flat(victim.location, at) > r + halfWidth(victim) || !f.inFront(victim, 85)) continue;
          f.strike(victim);
          effect(victim, "slowness", f.art.num.STUMBLE, 3);
          groundDust(f.dimension, victim.location, 14, 0.3, 1.6);
          crit(f.dimension, { ...victim.location, y: victim.location.y + 0.3 }, 8);
          snd(victim, "damage.fallsmall", 1, 0.8);
        }
      }
      return t < 5;
    },
  },

  // Rückhand: holt quer vor der Brust aus und schleudert das Ziel weit fort
  BACKHAND: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 2 === 0) dust(f.dimension, f.beside(-75, 0.1, 0.72), f.color, { count: 2, wide: 0.12, high: 0.12 });
      if (t === f.windup - 3) snd(f.mob, "game.player.attack.nodamage", 0.8, 0.6);
    },
    act(f, t) {
      if (t <= 2) slash(f.dimension, f.beside(-60 + t * 60, 1.2, 0.6), 0xf4f4f4, 0.9);
      if (t === 1) {
        snd(f.mob, "game.player.attack.strong", 1.2, 0.6);
        const at = f.mob.location, r = f.art.num.RANGE;
        for (const victim of f.victims(at, r + 0.6)) {
          if (flat(victim.location, at) > r + halfWidth(victim) || Math.abs(victim.location.y - at.y) > 2.6 || !f.inFront(victim, 75) || !f.strike(victim)) continue;
          f.knock(victim, ...f.art.knock);
          crit(f.dimension, chest(victim, 0.55), 14);
          snd(f.mob, "mob.goat.ram_impact", 0.8, 1.25);
        }
      }
      return t < 3;
    },
  },

  // Kopfstoß: scharrt und rammt den Kopf vor – das Ziel taumelt
  HEADBUTT: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 3 === 0) groundDust(f.dimension, f.beside(180, 0.1, 0), 8, 0.2, 1.2);
      if (t === f.windup - f.art.lock) {
        if (!f.family.own) snd(f.mob, "mob.goat.prepare_ram", 0.9, 0.8);
        dust(f.dimension, eyes(f), f.color, { count: 8, wide: 0.2, high: 0.2, size: 1.1 });
      }
    },
    act(f, t) {
      const blocked = f.run(0.7);
      f.mob.setRotation({ x: 0, y: f.yaw });
      if (t % 2 === 0) groundDust(f.dimension, f.mob.location, 5, 0.25, 0.8);
      for (const victim of contacts(f, 0.5)) {
        if (!f.strike(victim)) continue;
        daze(f, victim);
        return false;
      }
      return !(t > 1 && blocked) && t < f.art.num.RUN;
    },
    end: f => f.mob.clearVelocity(),
  },

  // Entwaffnen: ein Hieb gegen die Waffenhand – kraftlose Schläge, der Schild ist eine Weile unbrauchbar
  DISARM: {
    begin: f => voice(f.mob),
    warn(f, t) {
      if (t % 2 === 0) sparks(f.dimension, f.beside(35, 0.1, 1.05), 0xfff2c8, { wide: 0.08, high: 0.08, size: 0.8 });
    },
    act(f) {
      const victim = f.target;
      if (f.distance > 3.2) {
        snd(f.mob, "game.player.attack.nodamage", 0.8, 0.8);
        return false;
      }
      disableShield(victim, 5);
      f.strike(victim);
      effect(victim, "weakness", f.art.num.WEAK, 1);
      const hand = chest(victim, 0.55);
      slash(f.dimension, hand, 0xf4f4f4, 0.8);
      crit(f.dimension, hand, 16);
      snd(f.mob, "game.player.attack.critical", 1, 1.1);
      snd(victim, "random.break", 0.6, 1.5);
      return false;
    },
  },

  // Lebensraub: packt zu und zehrt – was der Treffer nimmt, heilt das Monster
  LEECH: {
    begin(f) {
      voice(f.mob);
      snd(f.mob, "mob.warden.heartbeat", 0.9, 1.3);
    },
    warn(f, t) {
      if (t % 2 === 0) dust(f.dimension, f.beside(0, 0.3, 0.6), 0x8a0e1e, { count: 2, wide: 0.2, high: 0.15 });
    },
    act(f, t) {
      const { mob } = f;
      if (t === 0) {
        const victim = f.target;
        if (f.distance > 3.2) {
          snd(mob, "game.player.attack.nodamage", 0.8, 0.8);
          return false;
        }
        const before = health(victim)?.currentValue ?? 0;
        if (!f.strike(victim)) return false;
        const dealt = Math.max(0, before - (health(victim)?.currentValue ?? 0));
        f.d = Math.min(dealt, health(mob).effectiveMax * f.art.num.MAX_HEAL);
        f.held = victim;
        snd(mob, "particle.soul_escape", 1.2, 0.6);
        return dealt > 0;
      }
      if (!f.held?.isValid) return false;
      const from = chest(f.held, 0.55), to = chest(mob);
      for (let i = 0; i <= 3; i++) dust(f.dimension, lerp(from, to, i / 3), 0x6e0a16, { size: 0.8, life: 0.4 });
      const drop = lerp(from, to, Math.min(1, t / f.art.num.FLOW));
      sparks(f.dimension, { ...drop, y: drop.y + 0.2 }, 0xd0142a, { count: 3, wide: 0.05, high: 0.05, size: 1.3, life: 0.5 });
      if (t < f.art.num.FLOW) return true;
      heal(mob, f.d);
      dust(f.dimension, to, 0xd0142a, { count: 14, wide: 0.35, high: 0.5, size: 1.4 });
      snd(mob, "mob.witch.drink", 0.8, 0.6);
      return false;
    },
  },

  // Rüstungsbrecher: ein Hieb von oben, der Rüstung zerbeult und Schilde bricht
  SUNDER: {
    begin(f) {
      voice(f.mob);
      snd(f.mob, "armor.equip_iron", 0.8, 0.6);
    },
    warn(f, t) {
      if (t % 2 === 0) sparks(f.dimension, chest(f.mob, 1.18), 0xfff2c8, { count: 2, wide: 0.15, high: 0.1, size: 0.8 });
      if (t === f.windup - f.art.lock) warnRing(f.dimension, impact(f), 0.9, f.art.lock + 1, 0xc8d0e0);
    },
    act(f) {
      const victim = f.target, at = impact(f);
      groundDust(f.dimension, at, 16, 0.4, 2);
      snd(f.mob, "game.player.attack.critical", 1, 0.7);
      if (f.distance > 3.4 || !f.inFront(victim, 70)) return false;
      breakShield(victim, 5);
      if (!f.strike(victim)) return false;
      apply(victim, "dented_armor", f.art.num.DENT, 0);
      const c = chest(victim);
      dust(f.dimension, c, 0xb8bec8, { count: 16, wide: 0.25, high: 0.3, speed: 1.4, rise: -4, size: 1.1 });
      crit(f.dimension, c, 10);
      snd(victim, "random.anvil_land", 0.35, 1.7);
      snd(victim, "random.break", 0.7, 0.8);
      return false;
    },
  },
});

/** Benommen: übel, langsam, Sterne um den Kopf. */
export function daze(f, victim) {
  effect(victim, "nausea", ...f.art.effects.nausea);
  effect(victim, "slowness", ...f.art.effects.slowness);
  const top = victim.location.y + height(victim) + 0.25;
  for (let i = 0; i < 5; i++) dust(f.dimension, { x: victim.location.x + Math.cos(i * 1.257) * 0.45, y: top, z: victim.location.z + Math.sin(i * 1.257) * 0.45 }, 0xffe36a, { life: 1.6 });
  crit(f.dimension, chest(victim, 0.7), 12);
  snd(victim, "mob.goat.ram_impact", 1, 0.9);
}
