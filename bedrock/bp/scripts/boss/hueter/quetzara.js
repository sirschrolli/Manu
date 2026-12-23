// Quetzara, die Gefiederte Schlange: Sie schläft um den Altar in der Grube des Schlangentempels gerollt. Der Boss selbst ist ihr Kopf; dreizehn Glieder folgen
// seiner Bahn, vorn richtet sich der Hals auf. Biss, Gift, Federn, der Hieb mit dem Schwanz – und sie schlingt sich um ihr Opfer. Bei halbem Leben streift sie
// ihre Haut ab und verschwindet; was da liegt, platzt. Zahlen und Ablauf wie in Java (QuetzaraEntity, VenomGlobEntity, ShedSkinEntity).
import { alive, hurt } from "../../core/combat.js";
import { clamp, dist } from "../../core/vec.js";
import { attack, defineShot, fx, groundY, shoot, skyOf, spin, toward, wallAt } from "../core/index.js";
import { guardian } from "./guardian.js";
import { Limb, limbsOf } from "./limbs.js";
import { flat, footing, hold, ill, middle, play, rand, reel, sparks } from "./tools.js";

const JADE = 0x3fd98a, VENOM = 0xa8e83a, ARENA = 21, DEG = Math.PI / 180, UP = 0.65;
const say = (kind, volume = 2.5, pitch = 1) => [`kingdomsatwar:entity.quetzara.${kind}`, volume, pitch];
const DROPS = { sprite: "drop", color: VENOM }, LEAF = { sprite: "leaf", color: JADE };
/** Dicke der Glieder vom Hals zum Schwanz, ihr Abstand, wie hoch der Hals im Liegen und ein Glied über dem Boden sitzt. */
const GIRTH = [0.82, 0.9, 0.98, 1, 1, 1, 0.97, 0.9, 0.82, 0.73, 0.64, 0.55, 0.48], LAST = GIRTH.length - 1, LIE = 0.62, BODY_Y = 0.72, FORK = 7;
const OFFSET = GIRTH.reduce((sum, g, i) => [...sum, i ? sum[i - 1] + 1.3 * (GIRTH[i - 1] + g) / 2 : 0.75], []);
const LONG = OFFSET[LAST] + 3, GRAIN = 0.12, INNER = 1.4, OUTER = 2.85;
const wild = boss => boss.phase > 1;
const more = (boss, plain, extra = 2) => plain + (wild(boss) ? extra : 0);
const smooth = x => {
  const c = clamp(x, 0, 1);
  return c * c * (3 - 2 * c);
};
/** Wohin der Kopf blickt (mit Neigung). */
const gaze = boss => {
  const y = boss.yaw * DEG, p = boss.pitch * DEG;
  return { x: -Math.sin(y) * Math.cos(p), y: -Math.sin(p), z: Math.cos(y) * Math.cos(p) };
};

/** Der Leib: Der Boden unter ihrem Hals (`at`) kriecht umher, die Glieder folgen seiner Spur, der Kopf schwebt auf dem aufgerichteten Hals. */
class Serpent {
  constructor(boss) {
    this.boss = boss;
    this.limbs = GIRTH.map(girth => ({ girth, at: undefined, body: undefined }));
    [this.rear, this.goal, this.step, this.quick] = [0.95, 0.95, { x: 0, z: 0 }, false];
    this.hidden = false;
    // Wird sie versetzt (heim an den Altar, auf den Prüfstand), liegt sie dort lang ausgestreckt
    const { place } = boss;
    boss.place = (at, yaw) => (place.call(boss, at, yaw), this.seat());
    this.seat();
  }
  seat() {
    const { boss } = this, d = boss.forward, at = { x: boss.pos.x - d.x * 1.15, y: boss.pos.y, z: boss.pos.z - d.z * 1.15 };
    this.floor = groundY(boss.dimension, { ...at, y: at.y + 0.5 }, 1, 8);
    this.at = { ...at, y: this.floor ?? at.y };
    this.step = { x: 0, z: 0 };
    this.line();
  }
  /** Haltung: wie hoch der Kopf, wie weit Federkranz und Rachen offen. */
  pose(rear, ruff, jaw) {
    this.goal = rear;
    const { boss } = this, set = (key, v) => {
      if (boss.data[key] === v) return;
      boss.data[key] = v;
      boss.entity.setProperty(`kingdomsatwar:${key}`, v);
    };
    set("kamm", ruff);
    set("maul", jaw);
  }
  /** Gerade hinter ihr. */
  line() {
    this.whole = false;
    const f = this.boss.forward;
    this.trail = Array.from({ length: Math.ceil(LONG / GRAIN) }, (_, i) => ({ x: this.at.x - f.x * i * GRAIN, y: this.at.y, z: this.at.z - f.z * i * GRAIN }));
  }
  /** Um den Altar gerollt: eine Spirale von innen nach außen; `f`: vom Altar zu ihr. */
  coil(f) {
    this.whole = false;
    const c = { x: this.at.x - f.x * INNER, z: this.at.z - f.z * INNER }, first = Math.atan2(f.z, f.x), k = (OUTER - INNER) / OFFSET[LAST], turns = Math.log(OUTER / INNER) / k;
    this.trail = Array.from({ length: Math.ceil(LONG / GRAIN) }, (_, i) => {
      const s = i * GRAIN, r = Math.min(OUTER, INNER + k * s), a = first - (s <= OFFSET[LAST] ? Math.log(r / INNER) / k : turns + (s - OFFSET[LAST]) / OUTER);
      return { x: c.x + Math.cos(a) * r, y: this.at.y, z: c.z + Math.sin(a) * r };
    });
    this.rear = 0.95;
  }
  /** Punkt der Spur, `d` Blöcke hinter dem Hals (die Punkte liegen gleich weit auseinander). */
  back(d) {
    const { trail, at } = this, first = Math.hypot(at.x - trail[0].x, at.z - trail[0].z), i = (d - first) / GRAIN;
    if (i <= 0) {
      const f = first > 1e-6 ? d / first : 0;
      return { x: at.x + (trail[0].x - at.x) * f, y: at.y, z: at.z + (trail[0].z - at.z) * f };
    }
    const k = Math.min(trail.length - 2, Math.floor(i)), f = Math.min(1, i - k), a = trail[k], b = trail[k + 1];
    return { x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f, z: a.z + (b.z - a.z) * f };
  }
  /** Ein Tick: kriechen, aufrichten, Kopf und Glieder an ihren Platz. */
  move() {
    const { boss } = this, { dimension } = boss;
    // von fremder Hand versetzt
    if (this.due && flat(boss.pos, this.due) > 6) this.seat();
    const { step, trail } = this, far = Math.hypot(step.x, step.z);
    if (far > 0.001) {
      const d = { x: step.x / far, y: 0, z: step.z / far };
      // vor einer Mauer hält sie an
      if (boss.age % 2 || wallAt(dimension, { x: this.at.x, y: this.at.y + 0.8, z: this.at.z }, d, far * 2 + 0.9) === undefined) {
        this.at.x += step.x;
        this.at.z += step.z;
      }
    }
    if (boss.age % 3 === 0 && (far > 0.001 || this.floor === undefined)) this.floor = groundY(dimension, { x: this.at.x, y: this.at.y + 0.4, z: this.at.z }, 1, 6) ?? this.at.y;
    this.at.y += clamp((this.floor ?? this.at.y) - this.at.y, -0.5, 0.5);
    // die Spur in gleichen Abständen verlängern
    for (let i = 0; i < 12; i++) {
      const x = this.at.x - trail[0].x, z = this.at.z - trail[0].z, l = Math.hypot(x, z);
      if (l < GRAIN) break;
      trail.unshift({ x: trail[0].x + x / l * GRAIN, y: this.at.y, z: trail[0].z + z / l * GRAIN });
      trail.pop();
    }
    // liegt sie still, bleiben auch die Glieder, wo sie sind
    const calm = far < 0.001 && Math.abs(this.goal - this.rear) < 0.004 && boss.yaw === this.yaw && !this.whip && this.whole && boss.age % 40 && this.limbs.every(({ body, gone }) => gone || body?.still) && Math.abs((this.floor ?? this.at.y) - this.at.y) < 0.001;
    this.rear += (this.goal - this.rear) * (this.quick ? 0.5 : 0.2);
    if (!calm) this.lay();
    this.yaw = boss.yaw;
    const g = gaze(boss), { joint } = this, to = { x: joint.x + g.x * 1.15, y: joint.y + g.y * 1.15 - UP, z: joint.z + g.z * 1.15 };
    boss.vel = { x: to.x - boss.pos.x, y: to.y - boss.pos.y, z: to.z - boss.pos.z };
    this.due = to;
  }
  /** Der Hals steigt in einem Bogen vom Boden zum Kopf (Bézier), dahinter liegt der Leib auf der Spur. */
  lay() {
    this.whole = !this.whip;
    const { boss, at, rear } = this, e = Math.max(0, rear - LIE), foot = this.back(Math.min(e * 0.5, 2.3)), up = clamp(e / 1.6, 0, 1), f = boss.forward;
    const joint = (this.joint = { x: at.x, y: at.y + rear, z: at.z }), base = { x: foot.x, y: foot.y + BODY_Y * GIRTH[0], z: foot.z }, along = toward(foot, at, f), span = dist(joint, base);
    const p1 = { x: joint.x - f.x * (1 - up) * span * 0.5, y: joint.y - up * span * 0.5, z: joint.z - f.z * (1 - up) * span * 0.5 }, p2 = { x: base.x + along.x * span * 0.45, y: base.y, z: base.z + along.z * span * 0.45 };
    const curve = [[0, joint]];
    for (let k = 1; k <= 8; k++) {
      const t = k / 8, u = 1 - t, a = u * u * u, b = 3 * u * u * t, c = 3 * u * t * t, d = t * t * t;
      const p = { x: a * joint.x + b * p1.x + c * p2.x + d * base.x, y: a * joint.y + b * p1.y + c * p2.y + d * base.y, z: a * joint.z + b * p1.z + c * p2.z + d * base.z };
      curve.push([curve[k - 1][0] + dist(p, curve[k - 1][1]), p]);
    }
    const arc = e < 0.02 ? 0 : curve[8][0], behind = Math.min(e * 0.5, 2.3);
    let k = 1, ahead = joint, raw, out;
    this.limbs.forEach((limb, i) => {
      const d = OFFSET[i];
      let p;
      if (d <= arc) {
        while (k < 8 && curve[k][0] < d) k++;
        const [[s0, a], [s1, b]] = [curve[k - 1], curve[k]], t = s1 - s0 < 1e-6 ? 0 : (d - s0) / (s1 - s0);
        p = { x: a.x + (b.x - a.x) * t, y: a.y + (b.y - a.y) * t, z: a.z + (b.z - a.z) * t };
      } else {
        p = this.back(behind + d - arc);
        p.y += BODY_Y * limb.girth;
      }
      // der Schwanz schlägt aus: Glied um Glied weiter gedreht
      if (this.whip && i >= FORK) {
        const share = (i - FORK + 1) / (LAST - FORK + 1), a = this.whip.angle * share, x = p.x - raw.x, z = p.z - raw.z, c = Math.cos(a), s = Math.sin(a);
        raw = p;
        out = p = { x: out.x + x * c - z * s, y: p.y + this.whip.lift * share * 0.25, z: out.z + x * s + z * c };
      } else raw = out = p;
      this.put(limb, i, p, ahead);
      ahead = p;
    });
  }
  put(limb, i, p, ahead) {
    limb.at = p;
    if (limb.gone) return;
    const foot = { x: p.x, y: p.y - 0.6, z: p.z }, { boss } = this;
    if (!limb.body || limb.body.gone) {
      this.whole = false;
      if (boss.age < (limb.again ?? 0)) return;
      limb.again = boss.age + 20;
      try {
        limb.body = new Limb(boss, i === LAST ? "schlangenschwanz" : "schlangenglied", foot, { struck: (body, hit) => this.struck(hit, i === LAST ? 0.6 : 0.5) });
      } catch {
        return;                                               // dort ist gerade nicht geladen
      }
      if (i < LAST) limb.body.entity.setProperty("kingdomsatwar:size", limb.girth);
      if (this.skin) limb.body.look(this.skin);
    }
    limb.body.go(foot, { x: ahead.x - p.x, y: ahead.y - p.y, z: ahead.z - p.z });
  }
  /** Ein Treffer am Leib zählt halb. */
  struck({ attacker, amount, cause }, share) {
    const { boss } = this;
    if (!attacker.isValid) return;
    if (boss.state === "sleep") return void boss.wake(attacker);
    this.body = true;
    hurt(boss.entity, amount * share, attacker, cause, { quiet: true });
    this.body = false;
  }
  /** Aussehen der Glieder: getarnt nicht zu sehen, nach der Häutung im neuen Schuppenkleid. */
  get skin() {
    return this.hidden ? 2 : this.boss.data.molted ? 3 : 0;
  }
  hide(on) {
    const { boss } = this;
    this.hidden = on;
    boss.entity.setProperty("kingdomsatwar:look", boss.data.molted ? 1 : 0);
    for (const { body } of this.limbs) body?.look(this.skin);
    if (on) this.boss.entity.addEffect("invisibility", 200, { amplifier: 0, showParticles: false });
    else this.boss.entity.removeEffect("invisibility");
  }
  /** Die Schnauze. */
  get snout() {
    const g = gaze(this.boss), j = this.joint;
    return { x: j.x + g.x * 2.1, y: j.y + g.y * 2.1, z: j.z + g.z * 2.1 };
  }
}
const leib = boss => (boss.data.leib ??= new Serpent(boss));
const still = boss => void (leib(boss).step = { x: 0, z: 0 });
/** Zieht den Kopf zu einem Punkt (Grad je Tick). */
function look(boss, point, turn = 14) {
  const j = leib(boss).joint ?? boss.pos, x = point.x - j.x, y = point.y - j.y, z = point.z - j.z, l = Math.hypot(x, z);
  boss.turnTo({ x: boss.pos.x + x, y: 0, z: boss.pos.z + z }, turn);
  const want = clamp(-Math.atan2(y, l) / DEG, -35, 60);
  boss.pitch += clamp(want - boss.pitch, -turn * 0.6, turn * 0.6);
}
/** Kriecht in Schlangenlinien auf einen Punkt zu. */
function slither(boss, goal, speed) {
  const s = leib(boss), d = toward(s.at, goal, boss.forward), w = spin(d, Math.sin(boss.age * 0.16) * 0.7), left = Math.hypot(goal.x - s.at.x, goal.z - s.at.z), k = Math.min(speed, left);
  s.step = { x: w.x * k, z: w.z * k };
}
const venom = (boss, stage, ticks) => ill("poison", ticks, stage);

/** Eine Lache aus Gift. */
function pool(boss, at, radius, ticks) {
  const p = footing(boss, at, 1, 4) ?? at, { dimension } = boss;
  play(boss, say("splash", 1.6, rand(0.9, 1.1)), p);
  fx.burst(dimension, "drop", { ...p, y: p.y + 0.3 }, { n: 22, radius: radius * 0.4, speed: 3, color: VENOM, lift: -6 });
  fx.flat(dimension, "ink", p, radius, radius * 0.7, ticks, { color: VENOM, alpha: 0.75, glow: false });
  boss.during(ticks, i => {
    if (i % 20 === 0) fx.disc(dimension, "cloud", { ...p, y: p.y + 0.2 }, radius, { n: 10, up: 0.6, ticks: 22, size: 0.4, color: VENOM });
    if (i % 10 === 5) for (const e of boss.around(p, radius * (1 - 0.4 * i / ticks), 1.6)) venom(boss, 1, 80)(e);
  });
}
defineShot("giftklumpen", { entity: "kingdomsatwar:venom_glob", size: 0.7, radius: 1.1, falls: 0.035, direct: true, trail: "drop", push: 0.2, burst: ({ boss }, at) => pool(boss, at, 2.6, 120), after: (e, shot) => venom(shot.boss, 1, 100)(e) });
defineShot("gifttropfen", { entity: "kingdomsatwar:venom_glob", size: 0.6, radius: 1.3, falls: 0.035, direct: true, trail: "drop", push: 0.1, burst: ({ boss }, at) => pool(boss, at, 1.6, 70), after: (e, shot) => venom(shot.boss, 1, 100)(e) });
defineShot("schlangenfeder", { entity: "kingdomsatwar:quetzara_feather", size: 0.4, radius: 0.9, direct: true, push: 0.2, trail: "leaf", sound: say("feather_hit", 1.2), burst: ({ boss }, at) => sparks(boss, LEAF, at, { n: 8, radius: 0.2, speed: 2 }), after: (e, shot) => venom(shot.boss, 0, 70)(e) });

/** Die abgestreifte Haut: Sie liegt da wie sie selbst. Wer danach schlägt, dem platzt sie voller Gift ins Gesicht. */
function shed(boss) {
  const { limbs } = leib(boss), parts = [], mid = { ...limbs[4].at }, g = gaze(boss);
  let burst = false;
  const pop = () => {
    if (burst) return;
    burst = true;
    play(boss, say("skin_burst", 2), mid);
    pool(boss, mid, 2.6, 120);
    parts.forEach((p, i) => boss.after(i * 2, () => {
      if (!p.gone) sparks(boss, { sprite: "leaf", color: 0xd9d0ae }, { ...p.at, y: p.at.y + 0.5 }, { n: 8, radius: 0.5, speed: 2 });
      p.remove();
    }));
  };
  const put = (name, at, dir, size) => {
    try {
      const p = new Limb(boss, name, at, { struck: pop, kind: "haut" });
      if (size && name === "schlangenglied") p.entity.setProperty("kingdomsatwar:size", size);
      p.look(1);
      p.go(at, dir);
      parts.push(p);
    } catch {
      // dort ist gerade nicht geladen
    }
  };
  // dann und wann zischt sie wie Quetzara selbst; nach einer Dreiviertelminute zerfällt sie
  boss.during(900, i => {
    if (i % 70 === 35 && !burst) play(boss, say("hiss", 1.4, 1.15), mid);
    return !burst;
  }, () => !burst && parts.forEach(p => p.remove()));
  put("schlangenhaut", { ...boss.pos }, g);
  limbs.forEach((limb, i) => {
    const next = limbs[i - 1]?.at ?? boss.center;
    put(i === LAST ? "schlangenschwanz" : "schlangenglied", { x: limb.at.x, y: limb.at.y - 0.6, z: limb.at.z }, { x: next.x - limb.at.x, y: next.y - limb.at.y, z: next.z - limb.at.z }, limb.girth);
  });
}
/** Sie zeigt sich wieder. */
function reveal(boss) {
  if (!boss.data.camo) return;
  boss.data.camo = 0;
  boss.data.ambush = false;
  leib(boss).hide(false);
  sparks(boss, LEAF, boss.center, { n: 40, radius: 1, speed: 3 });
}

/** Je nachdem, wie weit das Ziel von der Schnauze ist. Schleicht sie getarnt heran, beißt sie; steht jemand am Schwanz, schlägt sie damit. */
const pick = (near, center, far, extra) => (boss, target) => {
  const d = flat(target.location, leib(boss).at);
  if (boss.data.ambush && d < 7) return 0;
  if (tailed(boss, target, d)) return 0;
  return (d < 4.5 ? near : d < 9 ? center : far) + (extra?.(boss, target, d) ?? 0);
};
const tailed = (boss, target, d) => boss.lastAttack !== "whip" && d > 3 && leib(boss).limbs.some((limb, i) => i >= FORK && limb.at && flat(limb.at, target.location) < 3.4);
const coils = (boss, target) => boss.age - (boss.data.coiled ?? -400) > 360 && target.isOnGround && !target.isInWater;
const end = boss => leib(boss).pose(1.5, 0.25, 0);

guardian("quetzara", {
  color: JADE, element: "poison", music: "beast", xp: 450, floats: true, arena: ARENA + 4, leash: ARENA + 6, wakeAt: 12.5, patience: 300, dust: LEAF, sound: { away: say("slither", 2, 0.8) }, turnRate: 14,
  wake: { radius: 12.5, height: 4.5, sight: false },                  // (wer oben am Rand der Grube steht, weckt sie nicht)
  pause(boss) {
    const k = wild(boss) ? 0.65 : 1, long = boss.lastAttack === "feathers" || boss.lastAttack === "constrict" ? 10 : 0;
    return [14 * k + long, 32 * k + long];
  },
  fury: { element: "poison", attacks: ["sectors", "beams"], voice: "screech" },
  sky: skyOf("nature", { tier: 2, color: JADE, sprite: "spore", rider: (victim, boss) => (ill("poison", 120, 1)(victim), ill("slowness", 80, 1)(victim), reel(boss, victim, 0.9)) }),
  move(boss, target) {
    const s = leib(boss), d = flat(target.location, s.at), { goal } = boss.data;
    // frisch gehäutet schleicht sie erst einmal davon
    if (goal && boss.age < goal.until && flat(s.at, goal) > 1) {
      slither(boss, goal, 0.34);
      look(boss, { ...goal, y: s.at.y + 1 });
      boss.idle = Math.max(boss.idle, 2);
      return;
    }
    boss.data.goal = undefined;
    look(boss, middle(target, 0.85));
    s.pose(d > 7 ? 1.1 : 1.7, 0.25, 0);
    if (d > 3.2) slither(boss, boss.inside(target.location, ARENA), wild(boss) ? 0.26 : 0.19);
    else still(boss);
  },
  // findet sie niemanden mehr, kriecht sie zum Altar zurück
  linger(boss) {
    const s = leib(boss);
    s.pose(1.1, 0.15, 0);
    if (flat(s.at, boss.home) < 2) return still(boss);
    slither(boss, boss.home, 0.2);
    return look(boss, { ...boss.home, y: s.at.y + 1 });
  },
  // betäubt nach dem Würgen: Am Kopf zählt jeder Treffer anderthalbfach; umschlungen spürt sie jeden Hieb
  guard(boss, hit) {
    if (boss.data.holding) boss.data.sore = (boss.data.sore ?? 0) + hit.amount;
    return boss.attack?.name === "stun" && !leib(boss).body ? hit.amount * 1.5 : undefined;
  },
  onReset(boss) {
    Object.assign(boss.data, { camo: 0, ambush: false, holding: false, coiled: undefined, curled: false, goal: undefined, molted: false });
    for (const skin of limbsOf(boss)) if (skin.kind === "haut") skin.remove();
    leib(boss).hide(false);
  },
  onLoad(boss) {
    boss.data.molted = boss.state !== "sleep" && boss.phase > 1;
    leib(boss).hide(false);
  },
  tick(boss) {
    const { data, age, state } = boss, s = leib(boss);
    if (state === "sleep" || state === "slumber") {
      // sie rollt sich um den Altar, sobald sie weiß, wo er ist
      if (!data.curled && boss.home) {
        data.curled = true;
        const yaw = (data.keep?.yaw ?? boss.yaw) * DEG, f = { x: -Math.sin(yaw), z: Math.cos(yaw) };
        Object.assign(s.at, boss.home);
        s.floor = boss.home.y;
        s.coil(f);
        boss.yaw = boss.head = (data.keep?.yaw ?? boss.yaw) + 32;
        boss.pitch = 8;
        s.pose(0.95, 0, 0);
      }
      still(boss);
      if (age % 60 === 0) sparks(boss, LEAF, boss.center, { n: 3, radius: 0.6, speed: 0.4, lift: 0.4, ticks: 26, size: 0.2 });
    } else data.curled = false;
    if (state !== "fight" && state !== "awakening") still(boss);
    if (data.camo && age >= data.camo) reveal(boss);
    if (state !== "dying") s.quick = boss.attack?.name === "bite" && boss.t >= 11 && boss.t <= 18 || boss.attack?.name === "spit" && boss.t >= 12 && boss.t <= 16;
    boss.head = boss.yaw;
    s.move();
    if (state === "sleep") boss.move();
    // ihr Leib schiebt zur Seite, wer darin steht
    if (age % 2 || state === "sleep" || data.holding) return;
    for (const e of boss.foes.all()) {
      const l = e.location, limb = s.limbs.find(p => p.at && !p.gone && Math.abs(l.y + 0.8 - p.at.y) < 1.4 && flat(p.at, l) < 0.75 * p.girth + 0.3);
      if (!limb) continue;
      const d = toward(limb.at, l);
      boss.fling(e, { x: d.x * 0.12, y: 0, z: d.z * 0.12 });
    }
  },
  awaken: {
    ticks: 100, clip: "none",
    tick(boss, i) {
      const s = leib(boss), near = boss.foes.all()[0];
      if (near && i > 8) look(boss, middle(near, 0.85), 6);
      if (i === 1) s.pose(1.4, 0, 0), play(boss, say("awaken", 3));
      if (i === 18) s.pose(4.6, 0.4, 0.2);
      if (i === 38) {
        s.pose(4.6, 1, 0.9);
        play(boss, say("screech", 3.5));
        boss.shake(36, 0.6, 20);
        sparks(boss, LEAF, boss.center, { n: 50, radius: 1.2, speed: 4 });
        fx.wave(boss.dimension, s.at, 1, 10, 16, { color: JADE, sprite: "leaf" });
      }
      if (i === 70) s.pose(2.2, 0.5, 0), play(boss, say("rattle", 2.5));
      if (i === 99) s.pose(1.6, 0.3, 0);
    },
  },
  // Sie streift ihre Haut ab und verschwindet
  rage: {
    ticks: 36, clip: "none", text: "boss.kingdomsatwar.quetzara.molt",
    tick(boss, i) {
      const s = leib(boss);
      if (i === 1) s.pose(1.2, 0, 0.6), play(boss, say("molt", 3));
      still(boss);
      if (i < 34) {
        if (i % 3 === 0) sparks(boss, { sprite: "leaf", color: 0xd9d0ae }, s.limbs[Math.floor(rand(0, LAST + 1))].at, { n: 5, radius: 0.6, speed: 1 });
        return;
      }
      if (i > 34) return;
      shed(boss);
      boss.data.molted = true;
      s.hide(true);
      boss.data.camo = boss.age + 140;
      boss.data.ambush = true;
      play(boss, say("molt", 2.5, 1.3));
      s.pose(1, 0, 0);
      const c = boss.arena, away = boss.target?.isValid ? toward(boss.target.location, c, boss.forward) : boss.forward;
      boss.data.goal = { ...boss.inside({ x: c.x + away.x * 8, y: c.y, z: c.z + away.z * 8 }, ARENA - 2), until: boss.age + 52 };
    },
  },
  attacks: [
    // Biss: Der Kopf schnellt vor
    attack({
      name: "bite", ticks: 34, cooldown: 0, turn: 0, holds: false, again: false, weight: (boss, target) => (boss.data.ambush && flat(target.location, leib(boss).at) < 7 ? 100 : pick(3, 2, 0)(boss, target)),
      start: (boss, target, run) => void (run.once = new Set()),
      tick(boss, target, t, run) {
        const s = leib(boss);
        still(boss);
        if (t === 1) s.pose(2.7, 0.6, 0.35), play(boss, say("hiss", 2, 1.2));
        if (t < 16) look(boss, middle(target), 28);
        if (t === 5) {
          const f = toward(s.at, target.location, boss.forward), a = Math.atan2(f.z, f.x);
          fx.sector(boss.dimension, "glow", { ...s.at, y: s.at.y + 0.15 }, a - 0.4, a + 0.4, 2, 6.4, { n: 30, color: JADE, ticks: 9, size: 0.18 });
        }
        if (t === 12) s.pose(0.95, 0.8, 1), play(boss, say("strike", 2));
        if (t >= 12 && t < 16) {
          const d = toward(s.at, target.location, boss.forward), k = clamp(flat(target.location, s.at) - 1.4, 0.6, 4.2) / 4;
          s.step = { x: d.x * k, z: d.z * k };
        }
        if (t >= 12 && t <= 18) {
          const m = s.snout, bitten = boss.foes.all().filter(e => !run.once.has(e.id) && dist(middle(e), m) < 2.2);
          for (const e of bitten) {
            run.once.add(e.id);
            const g = gaze(boss);
            boss.hit([e], { damage: more(boss, 13) * (boss.data.ambush ? 1.5 : 1), afflict: venom(boss, wild(boss) ? 2 : 1, 120) });
            boss.fling(e, { x: g.x * 0.5, y: 0.25, z: g.z * 0.5 });
          }
          if (bitten.length) play(boss, say("bite", 2)), sparks(boss, DROPS, m, { n: 14, radius: 0.3, speed: 3 }), reveal(boss);
        }
        if (t === 19) s.pose(1.4, 0.35, 0);
      },
      stop: end,
    }),
    // Giftspucke: eine Lache bleibt liegen
    attack({
      name: "spit", ticks: 36, cooldown: 0, turn: 0, holds: false, again: false, weight: pick(1, 1, 2),
      tick(boss, target, t) {
        const s = leib(boss);
        still(boss);
        if (t === 1) s.pose(3.1, 0.7, 0.5), play(boss, say("rattle", 2, 1.2));
        if (t <= 14) look(boss, middle(target, 0.85), 18);
        if (t > 4 && t < 14 && t % 3 === 0) sparks(boss, DROPS, s.snout, { n: 5, radius: 0.3, speed: -1 });
        if (t === 14) {
          s.pose(2.4, 0.7, 1);
          play(boss, say("spit", 2.2));
          const m = s.snout, l = target.location, v = target.getVelocity(), n = wild(boss) ? 3 : 1;
          for (let k = 0; k < n; k++) {
            const to = { x: l.x + v.x * 8 - m.x, y: l.y - m.y, z: l.z + v.z * 8 - m.z }, far = Math.hypot(to.x, to.z) || 1, off = (k - (n - 1) / 2) * 1.6;
            shoot(boss, "giftklumpen", m, { x: to.x - to.z / far * off, y: to.y + far * 0.22, z: to.z + to.x / far * off }, clamp(0.55 + far * 0.06, 0.7, 1.6), 7);
          }
        }
        if (t === 20) s.pose(1.6, 0.35, 0);
      },
      stop: end,
    }),
    // Giftregen: Sie speit in die Höhe, Kreise zeigen, wo es niedergeht
    attack({
      name: "rain", ticks: 44, cooldown: 0, turn: 0, holds: false, again: false, weight: pick(0, 1, 2),
      tick(boss, target, t, run) {
        const s = leib(boss), f = boss.forward;
        still(boss);
        if (t === 1) s.pose(4.6, 1, 0.3), play(boss, say("rattle", 2.6, 0.8));
        if (t < 8) look(boss, middle(target), 14);
        else if (t < 27) look(boss, { x: s.joint.x + f.x * 2, y: s.joint.y + 8, z: s.joint.z + f.z * 2 }, 12);
        if (t === 14) {
          s.pose(4.8, 1, 1);
          const near = boss.around(s.at, 24, 10).sort((a, b) => (a.id === target.id ? -1 : b.id === target.id ? 1 : 0)).slice(0, 3), turn = rand(0, 6);
          run.spots = near.map(e => footing(boss, e.location) ?? { ...e.location });
          for (let i = near.length; near.length && i < (wild(boss) ? 12 : 8); i++) {
            const l = near[i % near.length].location, a = turn + i * 2.4, r = rand(2.6, 5), p = { x: l.x + Math.cos(a) * r, y: l.y + 0.5, z: l.z + Math.sin(a) * r };
            run.spots.push(footing(boss, p) ?? p);
          }
        }
        const b = [14, 17, 20, 23].indexOf(t);
        if (b >= 0) {
          play(boss, say("spit", 2.2, 0.8 + b * 0.1));
          for (let i = b; i < run.spots.length; i += 4) {
            const at = run.spots[i], m = s.snout, free = wallAt(boss.dimension, m, { x: 0, y: 1, z: 0 }, 9) ?? 9, apex = Math.max(1, Math.min(7, free - 1.2)), g = 0.035;
            const up = Math.sqrt(2 * g * apex), ticks = Math.max(8, Math.round(up / g + Math.sqrt(2 * (apex + Math.max(0, m.y - at.y)) / g))), way = { x: (at.x - m.x) / ticks, y: up, z: (at.z - m.z) / ticks };
            fx.circle(boss.dimension, at, 1.5, ticks, { color: VENOM });
            shoot(boss, "gifttropfen", m, way, Math.hypot(way.x, way.y, way.z), 5);
          }
        }
        if (t === 29) s.pose(1.6, 0.35, 0);
      },
      stop: end,
    }),
    // Federsturm: Fächer aus Federn, drei (vier) hintereinander
    attack({
      name: "feathers", ticks: 66, cooldown: 0, turn: 0, holds: false, again: false, weight: pick(0, 1, 2, boss => (wild(boss) ? 0.5 : 0)),
      tick(boss, target, t) {
        const s = leib(boss);
        still(boss);
        if (t === 1) s.pose(4.3, 1, 0.6), play(boss, say("rattle", 2.5, 0.9));
        look(boss, middle(target, 0.85), 10);
        if (t < 20 && t % 5 === 0) sparks(boss, LEAF, s.joint, { n: 10, radius: 1.4, speed: -2, ticks: 12 });
        const v = [20, 30, 40, ...(wild(boss) ? [50] : [])].indexOf(t);
        if (v < 0) return void (t === (wild(boss) ? 56 : 46) && s.pose(1.6, 0.3, 0));
        play(boss, say("feathers", 2.4, 0.9 + v * 0.08));
        const n = wild(boss) ? 7 : 5, m = middle(target), j = s.joint, to = { x: m.x - j.x, y: m.y - j.y, z: m.z - j.z }, far = Math.hypot(to.x, to.z), apart = 64 / (n - 1);
        for (let k = 0; k < n; k++) {
          const d = spin(to, ((k - (n - 1) / 2) * apart + (v % 2 ? apart / 2 : 0)) * DEG), l = Math.hypot(d.x, d.y, d.z) || 1;
          shoot(boss, "schlangenfeder", { x: j.x + d.x / l * 1.4, y: j.y + d.y / l * 1.4, z: j.z + d.z / l * 1.4 }, { x: d.x, y: d.y + far * 0.1 * 0.12, z: d.z }, 1.35, 5);
        }
      },
      stop: end,
    }),
    // Schwanzhieb: Wer hinter ihr steht, den fegt er fort
    attack({
      name: "whip", ticks: 38, cooldown: 0, turn: 0, holds: false, again: false, weight(boss, target) {
        const d = flat(target.location, leib(boss).at);
        return !(boss.data.ambush && d < 7) && tailed(boss, target, d) ? 100 : 0;
      },
      start(boss, target, run) {
        const { limbs } = leib(boss), a = limbs[FORK - 1].at, b = limbs[LAST].at, l = target.location;
        run.once = new Set();
        run.side = (b.x - a.x) * (l.z - a.z) - (b.z - a.z) * (l.x - a.x) > 0 ? 1 : -1;
      },
      tick(boss, target, t, run) {
        const s = leib(boss);
        still(boss);
        look(boss, middle(target), 8);
        if (t === 1) s.pose(1.8, 0.5, 0.3), play(boss, say("rattle", 2.2, 1.3));
        const angle = t < 12 ? -0.7 * smooth(t / 12) : t < 19 ? -0.7 + 3.1 * smooth((t - 12) / 7) : 2.4 * (1 - smooth((t - 19) / 17));
        s.whip = t < 36 ? { angle: angle * run.side, lift: Math.sin(Math.PI * t / 36) } : undefined;
        if (t === 3) fx.circle(boss.dimension, { ...s.limbs[FORK].at, y: s.at.y }, 5.4, 9, { color: JADE });
        if (t === 12) play(boss, say("whip"));
        if (t < 12 || t > 20) return;
        const pivot = s.limbs[FORK - 1].at;
        for (const e of boss.foes.all()) {
          const m = middle(e);
          if (run.once.has(e.id) || !s.limbs.some((limb, i) => i > FORK && dist(limb.at, m) < 0.75 * limb.girth + 1.6)) continue;
          run.once.add(e.id);
          const d = toward(pivot, e.location, boss.forward);
          boss.hit([e], { damage: more(boss, 11) });
          boss.fling(e, { x: d.x * 1.7, y: 0.55, z: d.z * 1.7 });
        }
      },
      stop(boss) {
        leib(boss).whip = undefined;
        end(boss);
      },
    }),
    // Umschlingen: Sie kreist um ihr Opfer, dann drückt sie zu – wer ihr hart genug zusetzt, kommt frei
    attack({
      name: "constrict", ticks: 220, cooldown: 0, turn: 0, holds: false, steady: true, again: false, weight: pick(0, 0, 0, (boss, target, d) => (d < 6.5 && coils(boss, target) ? (d < 4.5 ? 2 : 1) : 0)),
      start(boss, target, run) {
        const s = leib(boss), c = (run.c = { ...target.location });
        boss.data.coiled = boss.age;
        boss.data.sore = 0;
        run.angle = Math.atan2(s.at.z - c.z, s.at.x - c.x);
        const f = boss.forward;
        run.sign = -f.x * Math.sin(run.angle) + f.z * Math.cos(run.angle) >= 0 ? 1 : -1;
        run.turned = run.held = 0;
        s.pose(0.7, 0.2, 0.3);
        play(boss, say("hiss", 2.2, 0.9));
        fx.circle(boss.dimension, footing(boss, c) ?? c, 3.3, 26, { color: JADE });
      },
      tick(boss, target, t, run) {
        const s = leib(boss), { c } = run;
        if (!alive(target)) return void (boss.t = 220);
        if (!run.held) {
          const l = target.location;
          for (const k of ["x", "y", "z"]) c[k] += (l[k] - c[k]) * 0.2;
          if (flat(l, c) > 3.35 || t > 60) {
            play(boss, say("hiss", 1.8, 0.7));
            boss.t = 220;
            return;
          }
          ill("slowness", 12, 3)(target);
          run.angle += 0.34 * run.sign;
          run.turned += 0.34;
          const x = c.x + Math.cos(run.angle) * 1.75 - s.at.x, z = c.z + Math.sin(run.angle) * 1.75 - s.at.z, far = Math.hypot(x, z), k = far > 1.1 ? 1.1 / far : 1;
          s.step = { x: x * k, z: z * k };
          look(boss, middle(target, 0.85), 30);
          if (run.turned < Math.PI * 2.2) return;
          run.held = t;
          boss.data.holding = true;
          s.pose(2.5, 0.8, 0.4);
          play(boss, say("squeeze", 2.4, 0.8));
          run.grip = hold(boss, target, 102, { follow: () => ({ x: c.x, y: target.location.y, z: c.z }), until: () => boss.attack?.name !== "constrict" });
          return;
        }
        still(boss);
        look(boss, middle(target, 0.85), 20);
        const i = t - run.held;
        if (i % 20 === 0 && i < 100) {
          boss.hit([target], { damage: 5 });
          play(boss, say("squeeze", 2, rand(0.9, 1.1)));
        }
        if (boss.data.sore >= 40) {
          play(boss, say("hurt", 2.6, 0.7));
          boss.startAttack(boss.def.attacks.find(a => a.name === "stun"), target);
          return;
        }
        if (i === 90) s.pose(1.4, 1, 1);
        if (i < 100) return;
        boss.hit([target], { damage: 12, afflict: venom(boss, wild(boss) ? 2 : 1, 120) });
        play(boss, say("bite", 2.2, 0.9));
        run.grip.free = true;
        const d = toward(s.at, target.location, boss.forward);
        boss.after(1, () => boss.fling(target, { x: d.x * 1.2, y: 0.6, z: d.z * 1.2 }));
        boss.t = 220;
      },
      stop(boss, run) {
        boss.data.holding = false;
        if (run.grip) run.grip.free = true;
        still(boss);
        end(boss);
      },
    }),
    // Freigekämpft: Sie liegt benommen da
    attack({
      name: "stun", ticks: 44, cooldown: 0, weight: 0, turn: 0, holds: false, steady: true,
      tick(boss, target, t) {
        still(boss);
        if (t === 1) leib(boss).pose(0.65, 0, 0.25);
        boss.pitch += clamp(15 - boss.pitch, -4, 4);
        if (t % 8 === 0) fx.ring(boss.dimension, "star", { ...boss.center, y: boss.center.y + 1.1 }, 0.8, { n: 6, spin: 240, ticks: 10, size: 0.22, color: 0xffe08a });
      },
      stop: end,
    }),
  ],
  death: {
    ticks: 90,
    tick(boss, i) {
      const s = leib(boss);
      if (i === 1) {
        s.hide(false);
        s.whip = undefined;
        for (const skin of limbsOf(boss)) if (skin.kind === "haut") skin.remove();
        s.pose(3, 1, 1);
        play(boss, say("death", 4));
      }
      if (i < 30) boss.yaw = boss.head = boss.yaw + Math.sin(i * 0.9) * 18;
      if (i === 30) s.pose(0.55, 0, 0.7), play(boss, say("slither", 2, 0.6));
      if (i <= 40 || i % 3) return;
      const limb = s.limbs[LAST - (i - 42) / 3];
      if (!limb || limb.gone) return;
      limb.gone = true;
      sparks(boss, LEAF, limb.at, { n: 20, radius: 0.6, speed: 3 });
      sparks(boss, { sprite: "star", color: 0xf2c230 }, limb.at, { n: 6, radius: 0.4, speed: 3 });
      limb.body?.remove();
    },
    end(boss) {
      sparks(boss, LEAF, boss.center, { n: 90, radius: 1.2, speed: 6, ticks: 30 });
      sparks(boss, { sprite: "star", color: 0xf2c230 }, boss.center, { n: 40, radius: 0.8, speed: 6 });
    },
  },
});
