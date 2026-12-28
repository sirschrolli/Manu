// Was alle sechs Erzmagier gemeinsam haben (MageBossEntity, MageGifts in Java): Sie meditieren in der Spitze ihres Turms, ziehen jeden, der ihren Saal
// betritt, in die Arkane Sphäre (tower.js), schweben, halten Abstand, werfen magische Geschosse (missiles.js), blinzeln, rufen Spiegelbilder (images.js),
// hüllen sich in einen Schild und erneuern ihre Kraft. Ein Magier ist dann `defineBoss("kingdomsatwar:fire_mage", mage("fire", { … }))`:
//
//   spell(boss, target), reach      der Zauber seines Elements auf der Stufe seiner Phase, und wie weit er reicht
//   sign(boss, target, ticks)       zeigt so viele Ticks vorher am Boden, wo er trifft
//   strike, trap                    seine beiden Meisterzauber: { name, ticks, tick(boss, target, t, run), … }
//   ultimate                        sein großer Zauber (ab der zweiten Phase, in der letzten oft)
//   tick(boss)                      seine Eigenheit, jeden Kampftick
//   struck(boss, hit, damage)       ein Treffer kommt an: gibt zurück, was davon durchkommt (hier darf die Welt noch nicht verändert werden: `soon`)
//   immune, fury, more, blinkRest   wogegen er gefeit ist, seine Zornangriffe, weitere Angriffe, Ruhe zwischen zwei Sprüngen
import { everyoneIn } from "../../core/everyone.js";
import { t as text, tell } from "../../core/text.js";
import { clamp, dist, flat, rand, randInt } from "../../core/vec.js";
import { attack, blink, clear, fx, groundY, middle, phased, raise, skyOf, unit } from "../core/index.js";
import { imagesOf, mirror } from "./images.js";
import { missile } from "./missiles.js";
import { seal } from "./seal.js";
import { CLIP, gather, TAU, tip } from "./tools.js";
import { pull, room } from "./tower.js";

/** Bei allem, was er tut, behält er sein Ziel im Blick und steht fast still. */
const CALM = { where: "any", turn: 999, turnRate: 12, steady: true };
const says = key => `boss.kingdomsatwar.mage.${key}`;

/** Ein freier Platz im Saal, mindestens `far` Blöcke vom Ziel. */
export function place(boss, target, far = 5) {
  const c = boss.arena, wide = room(boss) - 1.5;
  for (let i = 0; i < 24; i++) {
    const a = rand(0, TAU), r = rand(1.5, wide), at = { x: c.x + Math.cos(a) * r, y: boss.pos.y, z: c.z + Math.sin(a) * r };
    if (target && flat(at, target.location) < far) continue;
    const y = groundY(boss.dimension, at, 0.6, 3);
    if (y !== undefined && clear(boss.dimension, { ...at, y: y + 0.2 }, { ...at, y: y + 2.7 })) return { ...at, y: y + 0.55 };
  }
  return { ...boss.pos };
}
const jump = (boss, at) => blink(boss, at, { sprite: boss.def.element, sound: ["ENDERMAN_TELEPORT", 1, 1.5] });

// ------------------------------------------------------------------------------------------------------------ Was jeder von ihnen kann
/** Geschosse aus reiner Magie, eines nach dem anderen, die ihr Ziel verfolgen. */
const missiles = attack({
  name: "missiles", clip: CLIP.missiles, ticks: boss => 22 + boss.phase * 6, cooldown: 50, weight: 3, ...CALM,
  tick(boss, target, t) {
    const i = (t - 8) / 6;
    if (i < 0 || !Number.isInteger(i) || i >= 3 + boss.phase) return;
    const from = tip(boss), m = middle(target), d = unit({ x: m.x - from.x, y: m.y - from.y, z: m.z - from.z }), s = rand(-0.45, 0.45);
    missile(boss, target, from, { x: d.x - d.z * s, y: d.y + 0.35 * s, z: d.z + d.x * s }, 0.55, 4.5);
    if (!i) boss.say("cast", 1.4, 1);
    boss.sound("AMETHYST_BLOCK_CHIME", 1.2, rand(1.2, 1.5), from);
  },
});

const blinking = rest => attack({
  name: "blink", ticks: 16, cooldown: rest, weight: (boss, target, d) => (d < 4 ? 5 : 1), ...CALM,
  start(boss, target, run) {
    run.to = place(boss, target);
    boss.sound("ILLUSIONER_MIRROR_MOVE", 1.6, 1);
  },
  tick(boss, target, t, run) {
    if (t < 6 && t % 2 === 0) fx.burst(boss.dimension, "glow", boss.center, { n: 10, radius: 0.7, speed: -1, size: 0.3, color: boss.color });
    if (t === 6) jump(boss, run.to);
  },
});

/** Zwei (in der letzten Phase drei) Spiegelbilder – und er selbst springt zwischen sie. */
const images = attack({
  name: "images", clip: CLIP.summon, ticks: 30, cooldown: 420, phase: 2, weight: boss => (imagesOf(boss) ? 0 : 3), ...CALM,
  tick(boss, target, t) {
    if (t === 2) boss.sound("ILLUSIONER_PREPARE_MIRROR", 2, 1);
    if (t !== 16) return;
    for (let i = 0; i < (boss.phase >= 3 ? 3 : 2); i++) mirror(boss, place(boss, target));
    jump(boss, place(boss, target));
    boss.sound("ILLUSIONER_MIRROR_MOVE", 2, 0.8);
  },
});

/** Schild aus zwei Runenringen und einem Schleier (`mantle`): hält vier Schläge ab oder verglimmt nach sechs Sekunden. */
const shield = attack({
  name: "shield", clip: CLIP.shield, ticks: 22, cooldown: 380, phase: 2, weight: boss => (boss.shielded ? 0 : 2.5), ...CALM,
  at: {
    8(boss) {
      boss.sound("AMETHYST_BLOCK_RESONATE", 2, 0.6);
      boss.sound("BEACON_POWER_SELECT", 1.4, 1.6);
      raise(boss, { last: 120, hits: 4, stun: 0, shatter: ["GLASS_BREAK", 2, 0.7], drawn: true });
    },
  },
});

/** Erneuerung: Vier Sekunden lang sammelt er Lebenskraft. Wer ihm so lange genug Schaden zufügt, bricht das Ritual, und er taumelt schutzlos. */
const RENEW = 80, PULSE = 0.012, BREAK = 0.05;
export const STAGGER = 50;
const renew = attack({
  name: "renew", clip: CLIP.shield, ticks: RENEW, cooldown: 700, ...CALM,
  weight: boss => ((boss.data.renewals ?? 0) >= 2 || boss.share >= 0.7 ? 0 : boss.share < 0.45 ? 6 : 2.5),
  start(boss) {
    boss.data.renewals = (boss.data.renewals ?? 0) + 1;
    boss.data.renewHurt = 0;
    boss.sound("BEACON_ACTIVATE", 2, 1.3);
    boss.say("chant", 1.6, 1.05);
    boss.announce("§d", text(says("renew"), boss.title));
  },
  tick(boss, target, t) {
    const { dimension, health } = boss;
    if (t % 20 === 0) {
      const foot = boss.ground(boss.pos, 1, 5);
      fx.flat(dimension, "circle", foot, 2.6, 3, 24, { color: boss.color, spin: 60, alpha: 0.5 + t / 160 });
      fx.pillar(dimension, foot, 0.95, 5.5, 24, boss.color);
    }
    if (t % 3 === 0) fx.burst(dimension, boss.def.element, boss.center, { n: 8, radius: 3, speed: -4, size: 0.3, ticks: 14, drag: 0 });
    if (t >= 10 && t % 5 === 0) {
      boss.heal(health.effectiveMax * PULSE);
      fx.burst(dimension, "star", boss.center, { n: 5, radius: 0.6, speed: 1, lift: 1.5, color: boss.color });
      if (t % 10 === 0) boss.sound("AMETHYST_BLOCK_CHIME", 2, 0.7 + t / RENEW * 0.8);
    }
    if (boss.data.renewHurt >= health.effectiveMax * BREAK) {
      boss.endAttack();
      shatter(boss, says("renew_broken"));
    } else if (t === RENEW - 1) boss.sound("BEACON_POWER_SELECT", 1.8, 1.4);
  },
});
/** Zerbrochen: Er taumelt und nimmt ein Viertel mehr Schaden. */
export function shatter(boss, message) {
  boss.stun(STAGGER);
  boss.sound("GLASS_BREAK", 2, 0.6);
  boss.say("hurt", 1.6, 0.9);
  fx.burst(boss.dimension, "star", boss.center, { n: 50, radius: 1, speed: 6, color: boss.color });
  boss.announce("§6", text(message, boss.title));
}

const spelling = (spell, reach, sign) => attack({
  name: "spell", clip: CLIP.cast, ticks: 26, cooldown: 70, weight: (boss, target, d) => (d < reach ? 3 : 0), ...CALM,
  tick(boss, target, t) {
    if (t === 2) sign?.(boss, target, 11);
    if (t === 4) boss.say("cast", 1.5, 1);
    if (t < 12) return gather(boss, t);
    if (t !== 12) return;
    boss.turnTo(target.location, 360);
    fx.flat(boss.dimension, "circle", boss.ground(boss.pos, 1, 5), 0.7, 1.1 + boss.phase * 0.2, 14, { color: boss.color, spin: 90 });
    spell(boss, target);
  },
});
const greatest = own => attack({
  name: "ultimate", clip: CLIP.ultimate, cooldown: boss => (boss.phase >= 3 ? 320 : 520), phase: 2, weight: boss => (boss.phase >= 3 ? 6 : 2), ...CALM,
  tick(boss, target, t) {
    if (t === 0) {
      boss.say("chant", 2.4, 0.95);
      boss.sound("BEACON_POWER_SELECT", 2, 0.6);
    }
    if (t < 16) gather(boss, t);
  },
}, own);

// ------------------------------------------------------------------------------------------------------------ Bewegung
/** Hält Abstand (sechs bis elf Blöcke), umkreist das Ziel und bleibt im Saal. */
function drift(boss, target) {
  const { data, pos } = boss, l = target.location, c = boss.arena;
  if (!(--data.sideFor > 0)) {
    data.sideFor = randInt(40, 99);
    data.side = Math.random() < 0.5 ? 1 : -1;
  }
  const d = Math.max(flat(l, pos), 1e-3), x = (l.x - pos.x) / d, z = (l.z - pos.z) / d, near = d > 11 ? 1 : d < 6 ? -1 : 0, side = 0.6 * data.side;
  let ox = x * near - z * side, oz = z * near + x * side;
  const far = flat(pos, c);
  if (far > room(boss) - 1.5) {
    ox -= (pos.x - c.x) / far * 1.5;
    oz -= (pos.z - c.z) / far * 1.5;
  }
  const w = Math.max(Math.hypot(ox, oz), 1e-3);
  boss.vel = { x: boss.vel.x * 0.7 + ox / w * 0.11, y: boss.vel.y, z: boss.vel.z * 0.7 + oz / w * 0.11 };
  boss.turnTo(l, 12);
  // wer ihm zu nahe kommt und zuschlägt, den lässt er nicht lange gewähren
  if (boss.age - (data.pressed ?? 0) > 60) data.pressure = 0;
  if (data.pressure >= 3 && (boss.ready.get("blink") ?? 0) <= boss.age) {
    data.pressure = 0;
    boss.force("blink", target);
  }
}
/**
 * Was ihn umhüllt, zeichnet das Gerät (tools/kaw/mages.py): das Siegel aus Licht unter ihm (meditiert er, ist es heller), die Runenringe und den Schleier seines Schilds und
 * Isoldes Eisklingen (`data.blades`: so viele hält ihr Frostpanzer noch). Gesagt wird es ihm nur, wenn sich etwas ändert.
 */
function mantle(boss) {
  const { data, entity, state } = boss, worn = (data.blades ?? 0) + (boss.shielded ? 8 : 0) + (state === "sleep" ? 16 : 0) + (state === "dying" ? 32 : 0);
  if (data.worn !== worn) entity.setProperty("kingdomsatwar:huelle", (data.worn = worn));
  if (boss.age % 5) return;
  const floor = groundY(boss.dimension, boss.pos, 0.5, 4), up = clamp(floor === undefined ? 0.55 : boss.pos.y - floor, 0, 4);
  if (Math.abs(up - (data.up ?? 0.55)) > 0.16) entity.setProperty("kingdomsatwar:boden", (data.up = Math.round(up * 20) / 20));
}
/** Schwebt eine Handbreit über dem Boden, sanft auf und ab. */
function hover(boss) {
  const { data } = boss;
  if (boss.age % 3 === 0 || data.floor === undefined) data.floor = groundY(boss.dimension, boss.pos, 0.5, 4.5) ?? boss.pos.y - 0.4;
  boss.vel.y = clamp((data.floor + 0.55 + Math.sin(boss.age * 0.08) * 0.12 - boss.pos.y) * 0.15, -0.25, 0.25);
}

// ------------------------------------------------------------------------------------------------------------ Der Magier
export function mage(element, { spell, sign, reach = 30, strike, trap, ultimate, more = [], fury, tick, struck, immune, blinkRest = 120, ...rest }) {
  return {
    element, name: `entity.kingdomsatwar:${element}_mage.name`, title: `boss.kingdomsatwar.mage_${element}.title`, bar: `mage_${element}`, music: "magic", voice: `kingdomsatwar:entity.${element}_mage`,
    clips: "mage_image", cause: "magic", start: "sleep", floats: true, difficulty: { Peaceful: 0.75, Easy: 0.75, Normal: 1, Hard: 1.3 }, others: 0.4, party: "awaken", perAlly: 0.4, xp: 400,
    reach: 28, tall: 12, patience: 160, phases: [0.66, 0.33], power: boss => [1.1, 1.35, 1.6][boss.phase - 1] ?? 1.6, tempo: () => 1, even: true, pause: phased([10, 26], [8, 21], [6, 16]), recharge: phased(1, 0.8, 0.62),
    sky: skyOf(element), fury: { element, attacks: fury, voice: "cast", pitch: 0.85 }, wake: { radius: 10, height: 5, run: pull },
    attacks: [
      missiles, spelling(spell, reach, sign), blinking(blinkRest), images, shield, renew, greatest(ultimate),
      attack({ clip: CLIP.cast, cooldown: 130, weight: 5, ...CALM }, strike), attack({ clip: CLIP.cast, cooldown: 190, weight: boss => (boss.phase >= 2 ? 5 : 2), ...CALM }, trap), ...more.map(own => attack(CALM, own)),
    ],
    move: drift,

    awaken: {
      ticks: 50,
      start(boss) {
        Object.assign(boss.data, { dozes: false, renewals: 0, pressure: 0 });
        boss.data.keep = undefined;
        boss.pose("dormant", false);
        boss.setMode("water");
        seal(boss);
        boss.gesture(CLIP.awaken);
        boss.say("chant", 2, 1);
        boss.sound("BEACON_ACTIVATE", 2, 0.7);
      },
      tick(boss, t) {
        const near = boss.pickTarget();
        if (near) boss.turnTo(near.location, 6);
        if (t % 4 === 0) fx.helix(boss.dimension, element, { ...boss.pos, y: boss.pos.y + 0.1 }, { height: 0.6 + t * 0.05, r0: 2.4 - t * 0.03, r1: 1.4 - t * 0.012, n: 14, angle: t * 0.35, ticks: 9, size: 0.3 });
        if (t !== 42) return;
        boss.say("cast", 2, 0.95);
        fx.burst(boss.dimension, element, boss.center, { n: 50, radius: 1, speed: 6 });
        boss.shake(20, 0.4, 12);
      },
    },
    transition: {
      ticks: 30, clip: CLIP.change, text: phase => `boss.kingdomsatwar.mage_${element}.phase${phase}`,
      tick(boss, t) {
        const foot = { ...boss.pos, y: boss.pos.y - 0.3 };
        if (t === 0) {
          boss.say("chant", 2.2, 0.95);
          boss.sound("BEACON_POWER_SELECT", 2, 0.5);
        }
        if (t % 3 === 0) fx.ring(boss.dimension, "glow", foot, 0.6 + t * 0.25, { n: 16 + t, ticks: 10, size: 0.3, color: boss.color });
        if (t !== 12) return;
        boss.hit(boss.around(boss.pos, 7, 4), { damage: 4, push: [1.4, 0.5] });
        fx.burst(boss.dimension, element, boss.center, { n: 70, radius: 1, speed: 9 });
        fx.flat(boss.dimension, "glow", foot, 2, 8, 10, { color: boss.color });
        boss.sound("GENERIC_EXPLODE", 1.6, 1.2);
        boss.shake(24, 0.6, 16);
      },
    },

    tick(boss) {
      mantle(boss);
      if (boss.state === "sleep") {
        if (!boss.data.dozes) {
          boss.data.dozes = true;
          boss.pose("dormant", true);
        }
        // (dass er seine Formeln raunt, macht das Spiel selbst: tools/kaw/voices.py, moods)
        if (boss.age % 12 === 0 && everyoneIn(boss.dimension.id).some(p => dist(p.location, boss.pos) < 32)) fx.burst(boss.dimension, "glow", boss.center, { n: 3, radius: 0.9, speed: 0.2, lift: 0.4, ticks: 26, size: 0.18, color: boss.color });
        return;
      }
      if (boss.state === "dying") return;
      hover(boss);
      if (boss.age % 6 === 0) fx.burst(boss.dimension, "glow", boss.center, { n: 3, radius: 0.8, speed: 0.3, lift: 0.5, size: 0.2, color: boss.color });
      if (boss.fighting && boss.transition <= 0) tick?.(boss);
    },
    guard(boss, hit) {
      if (immune?.test(hit.cause)) return 0;
      const damage = hit.amount * (boss.dazed > 0 ? 1.25 : 1);
      return struck ? struck(boss, hit, damage) : damage;
    },
    onHurt(boss, hit) {
      const { data } = boss;
      data.renewHurt = (data.renewHurt ?? 0) + hit.amount;
      if (!hit.attacker || hit.projectile || dist(hit.attacker.location, boss.pos) > 4) return;
      data.pressure = (data.pressure ?? 0) + 1;
      data.pressed = boss.age;
    },
    comeBack: boss => jump(boss, boss.home),
    // Niemand mehr da: zurück an seinen Platz, geheilt, wieder in Meditation
    goHome(boss) {
      if (dist(boss.pos, boss.home) > 1.5) jump(boss, boss.home);
      boss.setState("slumber");
    },
    slumber: { ticks: 1 },
    onReset(boss) {
      boss.data.keep = undefined;
    },

    onFall: boss => boss.pose("dying", true),
    death: {
      ticks: 70,
      tick(boss, t) {
        boss.vel = { x: 0, y: 0.03, z: 0 };
        if (t === 1) boss.say("death", 2, 1);
        if (t % 3 === 0) {
          fx.burst(boss.dimension, "glow", boss.center, { n: 12, radius: 0.6, speed: 1.4, lift: 1, color: boss.color });
          fx.burst(boss.dimension, element, boss.center, { n: 5, radius: 0.7, speed: 1.6 });
        }
      },
      end(boss, players) {
        const { dimension, center } = boss;
        fx.blast(dimension, center, true);
        fx.burst(dimension, element, center, { n: 90, radius: 1.4, speed: 9, ticks: 26 });
        fx.burst(dimension, "star", center, { n: 60, radius: 1, speed: 7, color: boss.color, ticks: 30 });
        boss.sound("GENERIC_EXPLODE", 2, 1.3);
        boss.sound("BEACON_DEACTIVATE", 2, 0.8);
        for (const player of players) tell(player, "§7", text(says("defeated"), boss.title));
      },
    },
    ...rest,
  };
}
