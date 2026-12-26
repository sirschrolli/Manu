// Anni der Troll: riesig, bucklig und kaputt – er haust in einer Fehlerzone und glitcht wie ein Spielfehler. Er hängt mitten im Hieb fest, springt durch
// den Raum, läuft durch Wände, und manche Treffer werden „nicht registriert“. Unter halber Kraft stürzt er ab und startet im Fehlermodus neu; statt zu
// sterben, lädt er seine Sicherung und kommt als Anni 2.0 wieder. (AnniTrollEntity)
import { attack, bossCard, defineBoss, fx, give, groundY, over, setBar, toward } from "../core/index.js";
import { CLIPS } from "../../data/looks.js";
import { join, t, title } from "../../core/text.js";
import { flat, rand, randInt } from "../../core/vec.js";
import { SKY, STEADY, conceal, count, flash, groundWave, reveal } from "./common.js";
import { clearProps, prop, propsOf } from "./props.js";

const VOICE = "kingdomsatwar:entity.anni_troll", MAGENTA = 0xf800f8, CYAN = 0x20e8ff, RED = 0xff2040;
const PIXELS = [0xff3040, 0x40ff70, 0x4080ff, 0xf040c8, 0x30e0f0, 0xffd400];
CLIPS.anni_troll.hieb ??= 18;                             // der Hieb aus der erhobenen Haltung (rp/animations/bosse2.patch.json)
/** 1: wie er ist, 2: Fehlermodus (nach dem Absturz), 3: Anni 2.0. */
const version = boss => (boss.data.keep?.v2 ? 3 : boss.data.keep?.crashed ? 2 : 1);
const by = (boss, a, b, c) => [a, b, c][version(boss) - 1];
const scaled = (boss, damage) => damage * by(boss, 1, 1.2, 1.4);
const text = name => t(`entity.kingdomsatwar.anni_troll.${name}`);

/** Kleine Pixel stieben auseinander, halb Magenta, halb Cyan. */
function pixels(dimension, at, n = 24, radius = 0.9, speed = 3) {
  for (const color of [MAGENTA, CYAN]) fx.burst(dimension, "pixel", at, { n: n / 2, radius, speed, size: 0.2, ticks: 20, lift: -1, color, glow: true });
}
/** Pixel strömen von allen Seiten auf einen Punkt zu (laden, wiederherstellen). */
const stream = (dimension, at, n) => [MAGENTA, CYAN].forEach(color => fx.burst(dimension, "pixel", at, { n, radius: 9, speed: -11, drag: 0, size: 0.24, ticks: 15, color, glow: true }));
const lagging = (boss, on) => {
  boss.pose("lagging", on);
  boss.data.wheel?.remove();
  boss.data.wheel = on ? prop(boss, "ladekreis", boss.point(0, 4.9, 0), { kind: "ladekreis", life: 60, tick: p => p.go(boss.point(0, 4.9, 0)) }) : undefined;
  if (on) boss.say("lag", 1.6, 1);
};
/** Ein Nachbild bleibt kurz stehen. */
const ghost = (boss, life = 12) => {
  if (propsOf(boss, "nachbild").length < 6) prop(boss, "anni_nachbild", boss.pos, { kind: "nachbild", life, yaw: boss.yaw })?.look(randInt(0, 4));
};
/** Ein flackernder Sprung: Nachbild, Pixel – und er steht woanders. */
function hop(boss, at) {
  ghost(boss, 14);
  pixels(boss.dimension, boss.center, 20);
  at = boss.apart(at);
  const y = groundY(boss.dimension, { ...at, y: at.y + 0.5 }, 3, 8);
  boss.place({ x: at.x, y: y ?? boss.pos.y, z: at.z });
  pixels(boss.dimension, boss.center, 20);
  boss.say("teleport", 2, rand(0.9, 1.2));
}
const notRegistered = (boss, at) => boss.after(1, () => {
  pixels(boss.dimension, at, 10, 0.25, 2);
  boss.sound(`${VOICE}.miss`, 1.2, rand(0.9, 1.2), at);
});

const art = (name, n, ticks, { start, ...more }) => attack({
  name, clip: `attack_${n}`, ticks, cooldown: 0, steady: true, again: false, weight: 1, turn: ticks, turnRate: 10,
  start(boss, target, run) {
    count(boss, name);
    start?.(boss, target, run);
  },
}, more);
const near = (w, far) => (boss, target, d) => (d < 7 ? w : far);

/** Lag-Hieb: Er holt aus und hängt fest, mal kurz, mal lang. Verschwindet der Ladekreis, kracht der Hammer herab, und eine Welle läuft los (springen!). */
const smash = art("smash", 2, 60, {
  weight: near(2, 0), turn: 0,
  tick(boss, target, i, run) {
    if (!run.free) boss.turnTo(target.location, 14);
    if (i === 1) boss.say("windup", 2, 1);
    if (i === 12) {
      run.free = 0;
      run.until = i + by(boss, randInt(5, 18), randInt(3, 11), randInt(2, 8));
      lagging(boss, true);
      fx.circle(boss.dimension, boss.ground(boss.point(0, 1, 3.4)), 2.8, run.until - i + 2, { color: MAGENTA });
    }
    if (i === run.until) {
      run.free = 1;
      lagging(boss, false);
      boss.gesture("hieb");
    }
    if (i === run.until + 2) {
      const at = boss.ground(boss.point(0, 1, 3.4)), hit = new Set();
      boss.say("smash", 3.5, 0.9);
      boss.shake(30, 0.7, 12);
      fx.blast(boss.dimension, { ...at, y: at.y + 0.5 });
      pixels(boss.dimension, { ...at, y: at.y + 0.5 }, 50, 1.2, 6);
      boss.hit(boss.around(at, 3, 2.6), { damage: scaled(boss, 22), push: [1, 0.55], from: at, once: hit });
      groundWave(boss, at, { from: 1.5, to: by(boss, 7, 7, 9.5), speed: 0.7, damage: scaled(boss, 12), up: 0.7, out: 0, hit, color: CYAN, sprite: "pixel" });
    }
    if (i >= run.until + 16) boss.endAttack();
  },
  stop: boss => lagging(boss, false),
});

/** Gummiband: Er flackert und steht woanders, drei-, vier-, fünfmal um sein Ziel herum – dann direkt daneben, und der Hammer fegt. */
const rubber = art("rubberband", 3, 56, {
  weight: near(0, 2), turnRate: 30,
  tick(boss, target, i) {
    const hops = by(boss, 3, 4, 5), step = 16 / (hops - 1), k = (i - 6) / step, l = target.location;
    if (i >= 6 && i <= 22 && Math.floor(k) !== Math.floor((i - 7) / step)) {
      const a = rand(0, Math.PI * 2), r = rand(5, 7.5);
      hop(boss, boss.inside({ x: l.x + Math.cos(a) * r, y: l.y, z: l.z + Math.sin(a) * r }, boss.reach - 3));
    }
    if (i === 27) {
      const d = toward(l, boss.pos, boss.forward);
      hop(boss, { x: l.x + d.x * 2.6, y: l.y, z: l.z + d.z * 2.6 });
      boss.turnTo(l, 360);
      boss.say("windup", 2, 1.3);
      fx.fan(boss.dimension, boss.pos, boss.forward, 78, 5, 9, { color: MAGENTA });
    }
    if (i !== 35) return;
    boss.say("smash", 2.5, 1.2);
    fx.sector(boss.dimension, "cloud", { ...boss.pos, y: boss.pos.y + 1.1 }, ...arc(boss, 75), 1.5, 4.8, { n: 30, ticks: 8, size: 0.5, grow: 4 });
    pixels(boss.dimension, boss.point(0, 1, 2.5), 30, 1, 4);
    boss.hit(boss.around(boss.pos, 4.8, 3.4).filter(e => flat(e.location, boss.pos) < 1.2 || boss.angleTo(e.location) < 78), { damage: scaled(boss, 18), push: [1.3, 0.45] });
  },
});
/** Winkel (Bogenmaß, wie atan2(z, x)) eines Bogens vor ihm. */
const arc = (boss, half) => {
  const f = boss.forward, a = Math.atan2(f.z, f.x), h = half * Math.PI / 180;
  return [a - h, a + h];
};

/** Fehler-Klone: Die Farben laufen auseinander – Kopien rennen los und „stürzen ab“, wenn sie dich erreichen. Ein Treffer lässt sie vorher zerplatzen. */
const clones = art("clones", 4, 44, {
  weight: boss => (propsOf(boss, "klon").length > 2 ? 0 : 1),
  tick(boss, target, i) {
    if (i === 2) boss.say("clone", 2.5, 1);
    if (i < 14 && i % 4 === 0) pixels(boss.dimension, boss.center, 12, 1.3, 1);
    if (i === 22) boss.say("laugh", 2.5, 1.1);
    if (i !== 14) return;
    const n = by(boss, 3, 5, 6);
    pixels(boss.dimension, boss.center, 40, 1.4, 5);
    for (let k = 0; k < n; k++) {
      const s = (k / (n - 1) - 0.5) * 2;
      clone(boss, target, boss.point(-s * 2.6, 0.2, 0.6), k % 5, boss.point(-s * 7, 0, 3));
    }
  },
});
const TINT = [0xff3040, 0x40ff70, 0x4080ff, 0xf040c8, 0x30e0f0];
function clone(boss, target, at, color, aside) {
  const pop = (p, loud) => {
    pixels(p.dimension, { ...p.at, y: p.at.y + 1.5 }, loud ? 40 : 16, 0.8, 4);
    if (loud) boss.sound(`${VOICE}.clone_pop`, 1.5, 1.2, p.at);
    p.remove();
  };
  const crash = p => {
    const c = { ...p.at, y: p.at.y + 1.2 };
    pixels(p.dimension, c, 60, 1.2, 7);
    flash(p.dimension, c, TINT[color], 3.2);
    boss.sound(`${VOICE}.clone_crash`, 2, rand(0.9, 1.1), c);
    boss.hit(boss.around(p.at, 3.4, 2.6), { damage: scaled(boss, 10), push: [0.8, 0.4], from: c, cause: "magic" });
    p.remove();
  };
  // Sie erscheinen nie im Gesicht des Spielers und stürzen drei Blöcke vor ihm ab: So sieht man, was da rennt
  [at, aside] = [boss.apart(at, 3.4), boss.apart(aside, 3.4)];
  const c = prop(boss, "glitch_clone", at, {
    kind: "klon", life: 70, yaw: boss.yaw, end: crash,
    tick(p, i) {
      if (!target.isValid) return pop(p);
      const goal = i < 9 ? aside : target.location, d = toward(p.at, goal, boss.forward), speed = i < 9 ? 0.55 : 0.36;
      let next = { x: p.at.x + d.x * speed, y: p.at.y, z: p.at.z + d.z * speed };
      if (i < 9) next = boss.apart(next, 3);                // beim Ausschwärmen um den Spieler herum
      next.y = groundY(p.dimension, next, 1.4, 5) ?? p.at.y;
      p.go({ ...next, y: p.at.y + Math.max(-0.5, Math.min(0.6, next.y - p.at.y)) });
      p.face(Math.atan2(-d.x, d.z) * 180 / Math.PI, 0);
      if (i > 8 && boss.foes.all().some(e => flat(e.location, p.at) < 2.8 && Math.abs(e.location.y - p.at.y) < 2.4)) crash(p);
    },
    hit: p => pop(p, true),
  });
  c?.look(color);
}

/** Fehlende Textur: Unter dir wird der Boden zu Magenta und Schwarz – erst blinkt nur der Rand, dann hält er dich fest und schadet dir. */
const missing = art("missing", 5, 40, {
  turnRate: 12,
  tick(boss, target, i) {
    if (i === 2) boss.say("windup", 2, 0.8);
    if (i !== 16) return;
    const v = version(boss), l = target.location, at = boss.ground(boss.point(0, 1, 2.8)), f = boss.forward;
    boss.say("smash", 2.5, 0.7);
    boss.shake(24, 0.4, 8);
    pixels(boss.dimension, { ...at, y: at.y + 0.4 }, 30, 1, 5);
    const spots = [l];
    if (v > 1) {
      const other = boss.foes.all().find(e => e.id !== target.id && flat(e.location, l) < 20);
      spots.push(other?.location ?? { x: l.x + (Math.random() < 0.5 ? 7 : -7), y: l.y, z: l.z + (Math.random() < 0.5 ? 6 : -6) });
    }
    if (v > 2) {
      const s = target.getVelocity(), lead = { x: l.x + s.x * 30, y: l.y, z: l.z + s.z * 30 };
      spots.push(flat(lead, l) < 4 ? { x: l.x - f.x * 8, y: l.y, z: l.z - f.z * 8 } : lead);
    }
    propsOf(boss, "zone").slice(0, -3).forEach(p => p.remove());
    for (const spot of spots) zone(boss, boss.ground(spot, 2, 8), v > 1 ? 5 : 4, scaled(boss, 4));
    boss.say("missing", 2.5, 1);
  },
});
/** Ein Feld fehlender Textur, `half`: halbe Kantenlänge ohne den mittleren Block (1, 4 oder 5). */
function zone(boss, at, half, damage, life = 150) {
  const c = { x: Math.floor(at.x) + 0.5, y: at.y + 0.03, z: Math.floor(at.z) + 0.5 }, h = half + 0.5;
  const p = prop(boss, "fehlfeld", c, {
    kind: "zone", life,
    tick(p, i) {
      if (i === 12) {
        p.stage(1);
        boss.sound(`${VOICE}.missing`, 1.6, 1.3, c);
      }
      if (i % 9 === 0) for (const [x, z] of [[h, rand(-h, h)], [rand(-h, h), -h]]) fx.burst(p.dimension, "pixel", { x: c.x + x, y: c.y + 0.2, z: c.z + z }, { n: 2, radius: 0.2, speed: 0.4, lift: 0.8, size: 0.18, color: MAGENTA, glow: true });
      if (i < 12 || (i - 12) % 10) return;
      boss.hit(boss.foes.all().filter(e => Math.abs(e.location.x - c.x) < h && Math.abs(e.location.z - c.z) < h && e.location.y > c.y - 1 && e.location.y < c.y + 2.5),
        { damage, cause: "magic", afflict: e => give(e, "slowness", 30, 2) && give(e, "mining_fatigue", 30, 1) });
    },
    end: p => pixels(p.dimension, { ...c, y: c.y + 0.3 }, 24, half * 0.7, 1),
  });
  p?.look([1, 4, 5].indexOf(half));
}

/** Pixelregen: Leuchtende Würfel stürzen auf Ringe am Boden, meist dorthin, wo du gleich sein wirst. */
const rain = art("pixel_rain", 6, 80, {
  weight: (boss, target, d) => (d < 7 ? 1 : 2), turnRate: 8,
  tick(boss, target, i) {
    if (i === 4) boss.say("rain", 3, 1);
    if (i < 18 || i > 66 || i % by(boss, 3, 2, 2)) return;
    drop(boss);
    if (version(boss) > 2 && Math.random() < 0.4) drop(boss);
  },
});
const FALL = 16, HEIGHT = 0.25 * FALL + 0.045 * FALL * (FALL + 1);
function drop(boss) {
  const foes = boss.around(boss.pos, 24, 10), a = rand(0, Math.PI * 2), r = rand(3, 14);
  let spot = { x: boss.pos.x + Math.cos(a) * r, y: boss.pos.y, z: boss.pos.z + Math.sin(a) * r };
  if (foes.length && Math.random() < 0.6) {
    const who = foes[randInt(0, foes.length - 1)], l = who.location, v = who.getVelocity();
    spot = { x: l.x + v.x * 14 + rand(-1.5, 1.5), y: l.y, z: l.z + v.z * 14 + rand(-1.5, 1.5) };
  }
  const at = boss.ground(spot, 4, 10), look = randInt(0, 5);
  fx.circle(boss.dimension, at, 1.5, FALL, { color: PIXELS[look] });
  const p = prop(boss, "pixelwurf", { ...at, y: at.y + HEIGHT }, {
    kind: "pixel", life: FALL, yaw: rand(0, 360),
    tick: (p, i) => p.go({ ...at, y: at.y + Math.max(0, HEIGHT - 0.25 * i - 0.045 * i * (i + 1)) }),
    end() {
      const c = { ...at, y: at.y + 0.4 };
      fx.burst(boss.dimension, "pixel", c, { n: 22, radius: 0.5, speed: 5, size: 0.24, color: PIXELS[look], glow: true });
      flash(boss.dimension, c, PIXELS[look], 1.6, 5);
      boss.sound(`${VOICE}.pixel`, 1.4, rand(0.8, 1.3), at);
      boss.hit(boss.around(at, 1.7, 2), { damage: scaled(boss, 7), cause: "magic", push: [0.2, 0.2], from: at });
    },
  });
  if (look) p?.look(look);
}

/** Rückruck: Er merkt sich, wo alle stehen – zwei Sekunden später reißt es sie dorthin zurück, und er stürmt auf den Nächsten los. */
const rollback = art("rollback", 7, 76, {
  turn: 0,
  tick(boss, target, i, run) {
    const { dimension } = boss;
    if (!run.lunge) boss.turnTo(target.location, 10);
    if (i === 2) boss.say("rollback_mark", 2.5, 1);
    if (i === 10) {
      run.marks = boss.around(boss.pos, 24, 12).map(e => ({ e, at: { ...e.location }, look: e.getRotation?.() }));
    }
    // Sein altes Bild steht erst da, wenn er drei Blöcke fort ist: Vorher stünde es genau in seinen Augen (bis dahin zeigt ein Ring am Boden den Ort)
    if (i >= 10 && i < 50 && i % 2 === 0) {
      for (const mark of run.marks) {
        if (mark.shown || !mark.e.isValid || flat(mark.e.location, mark.at) < 3) continue;
        mark.shown = true;
        prop(boss, "rueckbild", mark.at, { kind: "rueckbild", life: 54 - i });
      }
    }
    if (i >= 10 && i < 50 && i % 10 === 0) for (const { at } of run.marks) fx.ring(dimension, "pixel", { ...at, y: at.y + 0.1 }, 0.7, { n: 10, up: 2, ticks: 12, size: 0.16, color: CYAN, glow: true, spin: 200 });
    if (i === 50) {
      boss.say("rollback", 3, 1);
      const back = run.marks.filter(({ e, at }) => boss.foes.is(e) && flat(e.location, at) < 48 && e.dimension.id === dimension.id);
      // Steht er auf einer der Marken, springt er vorher zur Seite – sonst risse es jemanden mitten in seinen Bauch
      const under = back.find(({ at }) => flat(at, boss.pos) < 5);
      if (under) {
        const d = toward(under.at, boss.pos, boss.forward);
        hop(boss, boss.inside({ x: under.at.x + d.x * 6.5, y: boss.pos.y, z: under.at.z + d.z * 6.5 }, boss.reach - 3));
      }
      for (const { e, at, look } of back) {
        pixels(dimension, { ...e.location, y: e.location.y + 1 }, 20, 0.6);
        e.teleport(at, { rotation: e.getRotation?.() ?? look });
        e.clearVelocity?.();
        boss.hit([e], { damage: scaled(boss, 4), cause: "magic", afflict: v => give(v, "nausea", 70, 0) && give(v, "slowness", 20, 1) });
        pixels(dimension, { ...at, y: at.y + 1 }, 20, 0.6);
      }
      boss.announce("§b", text("rollback"));
      run.lunge = back.map(({ at }) => at).sort((a, b) => flat(a, boss.pos) - flat(b, boss.pos))[0];
      if (run.lunge) {
        // Der Ring liegt, wo der Hammer gleich landet: höchstens neun Schritte läuft er auf die Marke zu, fünf Blöcke davor bremst er und rutscht noch ein Stück
        boss.turnTo(run.lunge, 360);
        const steps = Math.max(0, Math.min(9, Math.ceil((flat(run.lunge, boss.pos) - 5) / 0.75)));
        run.blow = boss.ground(boss.point(0, 1, steps * 0.75 + (steps ? 0.65 : 0) + 3.8));
        fx.circle(dimension, run.blow, 3.2, 12, { color: RED });
      }
    }
    if (!run.lunge) return;
    if (i === 52) boss.say("windup", 2, 1.2);
    if (i > 50 && i < 60) {
      boss.turnTo(run.lunge, 30);
      if (flat(run.lunge, boss.pos) > 5) boss.walk(0.75);                    // (näher hinge sein Schopf beim Schlag in fremden Augen)
      else boss.stop();
      if (i % 3 === 0) ghost(boss, 8);
    } else boss.stop();
    if (i !== 62) return;
    const at = boss.ground(boss.point(0, 1, 3.8));
    boss.say("smash", 3, 1);
    boss.shake(26, 0.6, 10);
    fx.blast(dimension, { ...at, y: at.y + 0.5 });
    pixels(dimension, { ...at, y: at.y + 0.5 }, 40, 1.1, 5);
    boss.hit(boss.around(at, 3.2, 2.6), { damage: scaled(boss, 16), push: [0.9, 0.5], from: at });
  },
  holds: false,
});

/** Zeilenfehler: Eine leuchtende Zeile kreist um ihn – die rote tief (springen!), dann die blaue in Kopfhöhe (ducken!). */
const SCAN = 14;
const scanline = art("scanline", 8, 96, {
  turnRate: 6,
  tick(boss, target, i) {
    if (i === 2) boss.say("windup", 2, 0.9);
    if (i !== 12 && i !== 36) return;
    const low = i === 12, l = target.location, to = Math.atan2(l.z - boss.pos.z, l.x - boss.pos.x) * 180 / Math.PI, dir = low ? 1 : -1, speed = by(boss, 8, 11, 11) * dir;
    boss.say("smash", 2.2, low ? 0.8 : 1.1);
    boss.say("scan", 3, low ? 0.9 : 1.15);
    boss.shake(20, 0.4, 6);
    line(boss, low, to - dir * rand(100, 160), speed);
    if (!low && version(boss) > 2) line(boss, true, to + rand(100, 160) * (Math.random() < 0.5 ? 1 : -1) + 180, -speed * 0.85);
  },
});
/** Eine Zeile: `start` und `speed` in Grad (Winkel wie atan2(z, x)); acht Ticks blass, dann fegt sie einmal ganz herum. */
export function line(boss, low, start, speed) {
  // Wen eine Zeile eben hochgeworfen hat, der kann weder springen noch sich ducken: Bis er wieder steht, lässt ihn die nächste aus (in Java trifft sie ihn im Flug)
  const thrown = (boss.data.thrown ??= new Map()), flying = e => !e.isOnGround && boss.age - (thrown.get(e.id) ?? -1e9) < 24;
  const c = boss.ground(boss.pos), up = low ? 0.45 : 1.62, hit = new Set(), sweep = Math.ceil(360 / Math.abs(speed)), damage = scaled(boss, 12);
  const p = prop(boss, "zeile", { ...c, y: c.y + up }, {
    kind: "zeile", life: 8 + sweep + fx.DELAY, yaw: start - 90,
    tick(p, i) {
      if (i <= 8) return;
      if (i === 9) p.stage(speed > 0 ? 1 : 2);
      p.face(start + speed * Math.min(i - 8, sweep) - 90, 0);
      if (i < 9 + fx.DELAY) return;
      const a0 = start + speed * (i - 9 - fx.DELAY), a1 = a0 + speed;            // (sie trifft, wo man sie sieht)
      for (const e of boss.around(c, SCAN + 0.4, 3)) {
        const l = e.location, d = flat(l, c), tall = e.isSneaking ? 1.5 : e.getAABB().extent.y * 2;
        if (hit.has(e.id) || d < 0.5 || (low ? over(e, c.y, up) : c.y + up < l.y || c.y + up > l.y + tall) || flying(e)) continue;
        const wide = Math.atan2(0.45, d) * 180 / Math.PI, lo = Math.min(a0, a1) - wide, at = Math.atan2(l.z - c.z, l.x - c.x) * 180 / Math.PI;
        if ((((at - lo) % 360) + 360) % 360 > Math.abs(speed) + 2 * wide) continue;
        const s = (at + (speed > 0 ? 90 : -90)) * Math.PI / 180;
        boss.hit([e], { damage, once: hit, cause: "magic", afflict: v => give(v, "slowness", 30, 1) });
        thrown.set(e.id, boss.age);
        boss.fling(e, { x: Math.cos(s) * 0.5, y: 0.25, z: Math.sin(s) * 0.5 });
      }
    },
  });
  if (!low) p?.look(1);
}

/** Er wirft den Kopf zurück und lacht – eine kurze Pause für alle. */
const laugh = art("laugh", 10, 30, { weight: boss => (version(boss) === 1 && Math.random() < 0.3 ? 1 : 0), at: { 3: boss => boss.say("laugh", 3, rand(0.95, 1.05)) } });

/** Absturz (einmal, unter halber Kraft): „Anni.exe reagiert nicht.“ Er erstarrt, wird neu gestartet, und eine Welle aus Pixeln rollt los (springen!). */
const crashed = art("crash", 9, 110, {
  weight: 0, turn: 0,
  tick(boss, target, i) {
    if (i === 1) {
      boss.say("crash", 4, 1);
      boss.announce("§c", text("crash"));
    }
    if (i < 70 && i % 5 === 0) pixels(boss.dimension, boss.point(rand(-1.5, 1.5), rand(1, 4), rand(-1.5, 1.5)), 10, 0.5, 2);
    if (i === 70) {
      boss.say("restart", 4, 1);
      boss.announce("§b", text("restart"));
      fx.circle(boss.dimension, boss.ground(boss.pos), 3, 10, { color: CYAN });
    }
    if (i === 80) {
      (boss.data.keep ??= {}).crashed = 1;
      boss.dirty = true;
      boss.pose("glitch_mode");
      boss.say("smash", 4, 0.6);
      boss.shake(50, 0.9, 20);
      flash(boss.dimension, boss.center, CYAN, 5);
      groundWave(boss, boss.ground(boss.pos), { from: 1.5, to: 16, damage: 18, up: 0.9, out: 0.8, cause: "magic", color: CYAN, sprite: "pixel", tall: 1.4 });
    }
    if (i === 90) boss.say("laugh", 4, 0.8);
  },
});

/** Speedhack (nur Anni 2.0): Er zielt, eine Spur aus Farbpunkten zeigt die Bahn – und rast dreimal geradeaus, schneller als jedes Pferd. */
const speedhack = art("speedhack", 12, 98, {
  turn: 0, holds: false, weight: (boss, target, d) => (version(boss) < 3 ? 0 : d > 6 ? 2 : 1),
  tick(boss, target, i, run) {
    const k = Math.floor((i - 6) / 26), p = (i - 6) % 26, { dimension, pos } = boss;
    if (i < 6 || k >= 3) {
      boss.turnTo(target.location, 20);
      if (i === 86) boss.say("laugh", 2.5, 1.15);
      return boss.stop();
    }
    if (p === 0) {
      lagging(boss, true);
      run.hit = new Set();
      run.done = false;
    }
    if (p < 10) {
      const y = boss.ground(pos).y, on = s => ({ x: pos.x + run.dir.x * s, y, z: pos.z + run.dir.z * s });
      if (p < 6) {
        boss.turnTo(target.location, 40);
        run.dir = toward(pos, target.location, boss.forward);
        if (p % 3 === 1) fx.line(dimension, "pixel", { ...on(2), y: y + 0.3 }, { ...on(15), y: y + 0.3 }, { n: 18, color: CYAN, size: 0.24, ticks: 5, spread: 0.3, glow: true });
      } else if (p === 6) fx.lane(dimension, on(1), on(16), 2.2, 15, { color: RED });       // Hier rast er gleich entlang: zur Seite!
      return boss.stop();
    }
    if (p === 10) {
      lagging(boss, false);
      boss.say("teleport", 2.5, 0.6);
      boss.say("windup", 2, 1.4);
    }
    if (p >= 22 || run.done) {
      boss.turnTo(target.location, 12);
      return boss.stop();
    }
    boss.turnTo({ x: pos.x + run.dir.x * 5, z: pos.z + run.dir.z * 5 }, 360);
    boss.vel = { x: run.dir.x * 1.15, y: 0, z: run.dir.z * 1.15 };
    if (p % 3 === 0) ghost(boss, 10);
    if (p % 4 === 1) zone(boss, boss.ground(pos), 1, scaled(boss, 3), 60);
    for (const e of boss.around(pos, 2.4, 3.6)) {
      if (run.hit.has(e.id)) continue;
      const side = (e.location.x - pos.x) * -run.dir.z + (e.location.z - pos.z) * run.dir.x < 0 ? -1 : 1;
      boss.hit([e], { damage: scaled(boss, 15), once: run.hit });
      boss.fling(e, { x: -run.dir.z * 1.2 * side + run.dir.x * 0.5, y: 0.55, z: run.dir.x * 1.2 * side + run.dir.z * 0.5 });
      pixels(dimension, { ...e.location, y: e.location.y + 1 }, 24, 0.7, 4);
    }
    if (p > 11 && run.last && flat(run.last, pos) < 0.3) {     // gegen etwas geprallt
      run.done = true;
      boss.say("smash", 2, 1.3);
      pixels(dimension, boss.point(0, 1.6, 1.4), 30, 1, 5);
    }
    run.last = pos;
  },
  stop: boss => lagging(boss, false),
});

/** Wiederherstellung (statt zu sterben): Er zerfällt in Pixel, eine Sicherung wird gefunden, seine Leiste füllt sich – und Anni 2.0 steht auf. */
const BAR = k => "█".repeat(Math.round(k * 10)) + "░".repeat(10 - Math.round(k * 10));
const revive = art("revive", 13, 150, {
  weight: 0, turn: 0,
  start(boss) {
    boss.fury?.stop();
    boss.fury?.hold(260);
  },
  tick(boss, target, i) {
    const { dimension, health } = boss, c = boss.point(0, 2, 0);
    if (i === 1) {
      boss.say("revive", 4, 1);
      boss.announce("§c", text("fatal"));
    }
    if (i < 30 && i % 3 === 0) pixels(dimension, boss.point(0, 0.8 + i / 9, 0), 6 + i / 2, 1.1, 2);
    if (i === 30) {
      conceal(boss);
      pixels(dimension, c, 120, 1.8, 8);
      flash(dimension, c, RED, 5);
      boss.announce("§7", text("searching"));
    }
    if (i > 30 && i < 112 && i % 4 === 0) stream(dimension, c, i > 48 ? 14 : 5);
    if (i === 48) boss.announce("§b", text("found"));
    if (i >= 56 && i <= 104) {
      const k = (i - 56) / 48;
      health.setCurrentValue(Math.max(1, health.effectiveMax * k));
      if ((i - 56) % 8 === 0) boss.announce("§b", t("entity.kingdomsatwar.anni_troll.restoring", `${BAR(k)} ${Math.round(k * 100)} %`));
    }
    if (i === 112) {
      upgrade(boss);
      health.resetToMaxValue();
      conceal(boss, "all", false);
      boss.say("teleport", 3, 0.6);
      flash(dimension, c, RED, 5);
      pixels(dimension, c, 90, 1.7, 7);
      for (const player of boss.players(64)) title(player, join("§c", t("boss.kingdomsatwar.anni2")), join("§7", t("boss.kingdomsatwar.anni2.title")), { fadeIn: 6, stay: 60, fadeOut: 20, draw: bossCard("anni2") });
    }
    if (i > 112) boss.turnTo(target.location, 10);
    if (i === 118) {
      const at = boss.ground(boss.pos);
      boss.say("smash", 4, 0.55);
      boss.shake(50, 1, 22);
      fx.blast(dimension, { ...at, y: at.y + 0.6 }, true);
      groundWave(boss, at, { from: 1.5, to: 18, damage: 20, up: 0.9, out: 0.8, cause: "magic", color: RED, sprite: "pixel", tall: 1.4 });
    }
    if (i === 130) boss.say("laugh", 4, 0.75);
  },
  stop: boss => conceal(boss, "all", false),
});
/** Die Sicherung ist geladen: rote Augen, eigene Leiste – sie fasst nur 60 % seiner Kraft. */
function upgrade(boss) {
  const keep = (boss.data.keep ??= {});
  if (!keep.v2) boss.tough *= keep.vigor = 0.6;
  keep.v2 = keep.crashed = 1;
  dress(boss);
  boss.dirty = true;
}
function dress(boss) {
  const v = version(boss);
  boss.pose("glitch_mode", v > 1);
  boss.pose("version2", v > 2);
  boss.data.name = v > 2 ? t("boss.kingdomsatwar.anni2") : undefined;
  setBar(boss, v > 2 ? "anni2" : "anni");
}

/** Auf sein Ziel zu, stampfend, mit Rucklern: Alle paar Sekunden hängt er fest und ruckt dann ein Stück vor. Steckt er fest, läuft er durch die Wand. */
function stalk(boss, target) {
  const { data } = boss, l = target.location, d = flat(l, boss.pos);
  if (data.clip > 0) {
    data.clip--;
    const to = toward(boss.pos, l, boss.forward);
    boss.turnTo(l, 12);
    boss.vel = { x: to.x * 0.3, y: Math.max(-0.2, Math.min(0.3, (l.y - boss.pos.y) * 0.2)), z: to.z * 0.3 };
    if (d < 3 && data.clip > 1) data.clip = 1;
    if (data.clip > 0) return;
    const y = groundY(boss.dimension, boss.pos, 5, 8);
    boss.setMode("ground");
    if (y !== undefined) boss.place({ ...boss.pos, y });
    pixels(boss.dimension, boss.center, 24);
    return;
  }
  if (data.stutter > 0) {
    boss.stop();
    if (--data.stutter) return;
    lagging(boss, false);
    if (d > 4) {
      const to = toward(boss.pos, l, boss.forward), step = Math.min(by(boss, 3.5, 3.5, 5), d - 3);
      hop(boss, { x: boss.pos.x + to.x * step, y: boss.pos.y, z: boss.pos.z + to.z * step });
    }
    return;
  }
  data.nextStutter = (data.nextStutter ?? 160) - 1;
  if (data.nextStutter <= 0) {
    data.nextStutter = by(boss, 140, 70, 50) + randInt(0, by(boss, 80, 80, 60));
    data.stutter = randInt(6, 12);
    return lagging(boss, true);
  }
  boss.chase(target, { stopAt: 3.4, speed: by(boss, 0.2, 0.25, 0.29) });
  if (boss.age % 10 === 0) data.behind = d > 5 && !boss.sees(target) ? (data.behind ?? 0) + 10 : 0;
  if (boss.blocked < 40 && !(data.behind >= 50)) return;
  boss.blocked = data.behind = 0;
  data.clip = 40;
  boss.setMode("ghost");
  boss.say("teleport", 1.5, 0.6);
  pixels(boss.dimension, boss.center, 24, 1.2);
}

defineBoss("kingdomsatwar:anni_troll", {
  name: "boss.kingdomsatwar.anni", title: "boss.kingdomsatwar.anni.title", bar: "anni", music: "beast", element: "earth", color: MAGENTA, voice: VOICE,
  reach: 40, tall: 24, leash: 46, phases: [0.5], pause: boss => by(boss, [22, 40], [10, 22], [6, 16]), chain: false, patience: 600, xp: 600, ...STEADY,
  attacks: [smash, rubber, clones, missing, rain, rollback, scanline, laugh, crashed, speedhack, revive],
  move: stalk,
  onPhase: boss => !boss.data.keep?.crashed && boss.after(2, () => boss.force("crash")),
  fury: { element: "earth", attacks: ["rain", "waves"], voice: "laugh" }, sky: SKY.glitch,
  guard(boss, hit) {
    const { attack: now } = boss, at = hit.projectile ? { ...hit.projectile.location } : boss.point(0, 2.2, 0.6);
    if (boss.data.hidden) return 0;
    if (now === revive || (now === crashed && boss.t < 70) || (hit.projectile && Math.random() < by(boss, 0.25, 0.35, 0.35))) {
      notRegistered(boss, at);
      return 0;
    }
    return hit.amount * by(boss, 1, 0.9, 0.85);
  },
  onHurt(boss, { attacker, melee }) {                      // ein Hieb lässt ihn manchmal zur Seite springen
    if (!melee || boss.attack || boss.data.clip > 0 || Math.random() > 0.14) return;
    const d = toward(attacker.location, boss.pos, boss.forward), s = Math.random() < 0.5 ? 3.5 : -3.5;
    boss.after(1, () => !boss.attack && hop(boss, boss.inside({ x: boss.pos.x - d.z * s + d.x * 1.5, y: boss.pos.y, z: boss.pos.z + d.x * s + d.z * 1.5 }, boss.reach - 3)));
  },
  refuseDeath(boss) {                                      // beim ersten Mal lädt er seine Sicherung
    if (boss.data.keep?.v2) return false;
    clearProps(boss);
    boss.health.setCurrentValue(1);
    boss.data.clip = boss.data.stutter = 0;
    boss.setMode("ground");
    lagging(boss, false);
    if (!boss.force("revive", boss.target ?? boss.pickTarget())) upgrade(boss);
    return true;
  },
  onLoad(boss) {
    reveal(boss);
    dress(boss);
    if (boss.data.keep?.v2 === undefined && boss.share < 0.02) upgrade(boss);     // mitten in der Wiederherstellung gespeichert
  },
  onReset(boss) {
    boss.data.keep = undefined;
    boss.data.clip = boss.data.stutter = 0;
    clearProps(boss);
    reveal(boss);
    dress(boss);
  },
  tick(boss) {
    if (boss.state === "sleep" || boss.data.hidden) return;
    if (boss.age % by(boss, 9, 6, 4) === 0) fx.burst(boss.dimension, "pixel", boss.point(rand(-1.3, 1.3), rand(0.4, 4), rand(-0.8, 0.8)), { n: 2, radius: 0.2, speed: 0.3, lift: 0.6, size: 0.18, ticks: 18, color: version(boss) > 2 ? RED : boss.age % 2 ? MAGENTA : CYAN, glow: true });
  },

  // „Lade Anni …“: Pixel strömen herbei und kreisen, dann setzt er sich mit einem Ruck zusammen, reckt den Hammer und lacht
  awaken: {
    ticks: 90,
    start(boss) {
      conceal(boss);
      dress(boss);
      boss.gesture("attack_1");
      boss.say("boot", 4, 1);
      boss.announce("§b", text("loading"));
    },
    tick(boss, i) {
      const c = boss.point(0, 2, 0), { dimension } = boss;
      if (i < 46 && i % 4 === 0) {
        stream(dimension, c, 10);
        fx.ring(dimension, "pixel", { ...boss.pos, y: boss.pos.y + 0.6 + i / 20 }, 1.8, { n: 12, spin: 300, ticks: 9, size: 0.22, color: i % 8 ? MAGENTA : CYAN, glow: true });
      }
      if (i === 46) {
        conceal(boss, "all", false);
        boss.say("teleport", 3, 0.7);
        flash(dimension, c, MAGENTA, 5);
        pixels(dimension, c, 90, 1.6, 7);
      }
      if (i === 64) boss.say("laugh", 4, 1);
      const near = i > 46 && boss.foes.all()[0];
      if (near) boss.turnTo(near.location, 8);
    },
  },
  // „Anni hat die Verbindung verloren.“
  slumber: {
    ticks: 46, vanish: true,
    tick(boss, i) {
      if (i === 1) {
        boss.gesture("attack_9");
        boss.say("disconnect", 3, 1);
        boss.announce("§7", text("disconnect"));
      }
      if (i % 4 === 0) pixels(boss.dimension, boss.point(0, 1 + i / 14, 0), 12, 1, 2);
      if (i === 44) pixels(boss.dimension, boss.point(0, 2, 0), 60, 1.4, 5);
    },
  },
  onFall(boss) {
    clearProps(boss);
    lagging(boss, false);
    boss.gesture("attack_9");
    boss.say("death", 4, 1);
    boss.announce("§d", text("game_over"));
  },
  // GAME OVER: Er erstarrt, flackert und zerfällt in Pixel
  death: {
    ticks: 80,
    tick(boss, i) {
      if (i % 4 === 0) pixels(boss.dimension, boss.point(0, 0.8 + i / 24, 0), 10 + i / 6, 1.1, 2);
      if (i % 13 === 0) boss.pose("lagging", i % 26 === 0);
      if (i !== 74) return;
      pixels(boss.dimension, boss.point(0, 2.2, 0), 160, 1.8, 9);
      flash(boss.dimension, boss.center, MAGENTA, 6);
      conceal(boss);
    },
  },
});
