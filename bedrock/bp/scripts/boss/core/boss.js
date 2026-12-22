// Ein Boss im Kampf: Zustand, Phasen, Ziel, Angriffe, Bewegung. Das Wesen selbst hat keinen eigenen Verstand (tools/kaw/bosses.py) – hier wird es
// jeden Tick bewegt, gedreht und zum Angriff gebracht. Angelegt wird ein Boss mit defineBoss (define.js); wie, steht in boss/README.md.
import { system, world } from "@minecraft/server";
import { BODIES } from "../../data/bosses.js";
import { CLIPS } from "../../data/looks.js";
import { pose, short } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { alive, heal, hurt } from "../../core/combat.js";
import { read, write } from "../../core/store.js";
import { actionbar, join, t, title } from "../../core/text.js";
import { report } from "../../core/time.js";
import { clamp, dist, flat, rand, randInt } from "../../core/vec.js";
import { hideBar, showBar, updateBar } from "./bar.js";
import { Foes, fighter, height, isPlayer, middle, push } from "./foes.js";
import { Fury } from "./fury.js";
import { blast, burst, chatColor, COLORS, ring, shake, sound } from "./fx.js";
import { rescale } from "./party.js";
import { reward } from "./reward.js";
import { SkyWard } from "./sky.js";
import { approach, bodyPoint, clear, forward, groundY, onGround, spin, toward, turn, unit, wrap, yawOf } from "./space.js";

const KEY = "kaw:boss";
const lerp = (f, a, b) => a + (b - a) * clamp(f, 0, 1);
const EMPTY = { health: 100, armor: 0, toughness: 0, speed: 0.25, attack: 6, width: 1, height: 2, eye: 1.7, step: 1, follow: 32 };

export class Boss {
  constructor(entity, def) {
    this.entity = entity;
    this.def = def;
    this.id = def.id;
    this.name = short(entity);
    this.body = { ...EMPTY, ...BODIES[this.name] };
    this.color = def.color ?? COLORS[def.element] ?? 0xffffff;
    this.age = 0;
    this.state = "sleep";
    this.stateTicks = 0;
    this.phase = 1;
    this.lastStand = false;
    this.pos = entity.location;
    this.yaw = this.head = entity.getRotation().y;
    this.pitch = 0;
    this.mode = "ground";
    this.vel = { x: 0, y: 0, z: 0 };
    this.fall = 0;
    this.home = undefined;
    this.lair = undefined;
    this.target = undefined;
    this.threat = new Map();
    this.members = new Map();
    this.minions = new Set();
    this.tough = 1;
    this.foes = new Foes(this);
    this.attack = undefined;
    this.run = {};
    this.t = 0;
    this.carry = 0;
    this.pace = 1;
    this.ready = new Map();
    this.idle = 40;
    this.modeTicks = this.lonely = this.retarget = this.blocked = this.transition = 0;
    this.circleAngle = Math.random() * Math.PI * 2;
    this.jobs = [];
    this.lastHurt = -1000;
    this.stage = 0;
    this.act = 0;
    this.data = {};
    if (def.fury) this.fury = new Fury(this, def.fury);
    if (def.sky) this.sky = new SkyWard(this, def.sky);
  }

  // ------------------------------------------------------------------------------------------------------------ Auskunft
  get location() {
    return this.pos;
  }
  get dimension() {
    return this.entity.dimension;
  }
  /** So weit um sein Heim sucht er Gegner. */
  get reach() {
    return this.def.reach ?? 40;
  }
  get valid() {
    return this.entity.isValid;
  }
  get health() {
    return this.entity.getComponent("minecraft:health");
  }
  /** Anteil des Lebens, 0 bis 1. */
  get share() {
    const h = this.health;
    return h ? h.currentValue / h.effectiveMax : 0;
  }
  get fighting() {
    return this.state === "fight";
  }
  get flying() {
    return this.mode === "air";
  }
  /** Wut: 0 bei vollem Leben … 1 kurz vor dem Tod. */
  get rage() {
    return this.fighting ? clamp(1 - this.share, 0, 1) : 0;
  }
  /** Schaden aller Angriffe: bis zu 70 % mehr (samt Zorn). */
  get power() {
    const base = this.def.power ? this.def.power(this) : 1 + 0.55 * this.rage + (this.phase >= 3 ? 0.15 : 0);
    return base * (this.fury?.enraged ? 1.12 : 1);
  }
  /** Tempo neuer Angriffe. */
  get tempo() {
    return this.def.tempo ? this.def.tempo(this) : 1 + 0.32 * this.rage + (this.phase >= 3 ? 0.08 : 0);
  }
  /** Laufen, Schwimmen und Fliegen. */
  get speed() {
    return (1 + 0.3 * this.rage) * (this.fury?.enraged ? 1.12 : 1);
  }
  /** Name als Text (mit Namensschild: dieser). */
  get title() {
    return this.data.name ?? t(this.def.name);
  }
  get forward() {
    return forward(this.yaw);
  }
  /** Punkt am Körper: x links, y oben, z vorn. */
  point(x, y, z) {
    return bodyPoint(this.pos, this.yaw, x, y, z);
  }
  get center() {
    return { x: this.pos.x, y: this.pos.y + this.body.height * 0.5, z: this.pos.z };
  }
  /** Das Maul (oder die Hand, der Stab: `mouth` in tools/kaw/bosses): Es folgt dem Blick. */
  get mouth() {
    const { mouth, neck, eye } = this.body;
    if (!mouth) return { x: this.pos.x, y: this.pos.y + eye, z: this.pos.z };
    const base = this.point(0, neck?.[1] ?? 0, neck?.[2] ?? 0);
    const far = mouth[2] - (neck?.[2] ?? 0) + (this.data.lunge ?? 0);
    const a = this.yaw + wrap(this.head - this.yaw) * 0.6;
    const d = forward(a);
    return { x: base.x + d.x * far, y: this.pos.y + mouth[1] + (this.data.rise ?? 0), z: base.z + d.z * far };
  }
  /** Winkel (Grad) zwischen Blickrichtung des Körpers und einem Punkt: 0 voraus, 180 dahinter. */
  angleTo(point) {
    return Math.abs(wrap(yawOf({ x: point.x - this.pos.x, z: point.z - this.pos.z }) - this.yaw));
  }
  /** Mitte des Kampfplatzes: das Nest, sonst er selbst. */
  get arena() {
    return this.home ?? this.pos;
  }
  ground(at, up, depth) {
    return onGround(this.dimension, at, up ?? 6, depth ?? 40, this.home?.y ?? at.y);
  }
  /** Hält einen Punkt im Kampfplatz. */
  inside(p, radius) {
    const c = this.arena, d = flat(p, c);
    return d <= radius ? p : { x: c.x + (p.x - c.x) * radius / d, y: p.y, z: c.z + (p.z - c.z) * radius / d };
  }
  sees(entity) {
    return clear(this.dimension, { x: this.pos.x, y: this.pos.y + this.body.eye, z: this.pos.z }, middle(entity, 0.8));
  }
  known(id) {
    try {
      const e = world.getEntity(id);
      return alive(e) ? e : undefined;
    } catch {
      return undefined;
    }
  }
  around(center, radius, tall) {
    return this.foes.around(center, radius, tall);
  }
  cone(origin, dir, range, half) {
    return this.foes.cone(origin, dir, range, half);
  }
  /** Alle Spieler in der Nähe (auch im Kreativmodus) – für Ansagen. */
  players(radius = this.reach * 1.5) {
    return this.dimension.getPlayers({ location: this.arena, maxDistance: radius });
  }

  // ------------------------------------------------------------------------------------------------------------ Schaden und Zeichen
  /** Fügt Schaden zu (Rüstung und Schild zählen wie bei jedem Schlag); `cause`: magic, fire, entityExplosion … */
  hurt(target, damage, cause = "entityAttack") {
    if (!alive(target)) return false;
    if (isPlayer(target)) this.join(target);
    const done = hurt(target, damage * this.power, this.entity, cause);
    if (done) this.data.hits = (this.data.hits ?? 0) + 1;
    return done;
  }
  push(target, from = this.pos, strength = 1, up = 0.35) {
    push(target, from, strength, up);
  }
  sound(id, volume = 2, pitch = 1, at = this.pos) {
    sound(this.dimension, id, at, volume, pitch);
  }
  /** Seine Stimme: „roar“, „hurt“, „death“, „ambient“ … (def.voice: Anfang der Klangnamen). */
  say(kind, volume = 6, pitch = 1) {
    if (this.def.voice) this.sound(`${this.def.voice}.${kind}`, volume, pitch, this.center);
  }
  shake(radius, strength, ticks) {
    shake(this.dimension, this.pos, radius, strength, ticks);
  }
  heal(amount) {
    if (this.valid) heal(this.entity, amount);
  }
  /** Meldung über der Schnellleiste aller, die dabei sind. */
  announce(...text) {
    for (const player of this.players()) actionbar(player, ...text);
  }
  /** Läuft `ticks` Ticks lang mit (auch über den Angriff hinaus): `tick(i)` je Tick, `end()` am Schluss. Endet mit dem Boss. */
  during(ticks, tick, end) {
    this.jobs.push({ i: 0, ticks, tick, end });
  }
  after(ticks, fn) {
    this.jobs.push({ i: 0, ticks, tick: undefined, end: fn });
  }

  // ------------------------------------------------------------------------------------------------------------ Gesten
  /** Spielt eine Geste (in der Luft die Luftfassung) im Tempo des Angriffs, bis `rest()` oder zur nächsten. */
  gesture(clip, tempo = 1) {
    const clips = CLIPS[this.name] ?? {};
    const name = this.flying && clips[`${clip}_air`] ? `${clip}_air` : clip;
    if (!clips[name]) return;
    this.act = (this.act + 2) % 64;
    this.entity.setProperty("kingdomsatwar:act", this.act);
    this.entity.setProperty("kingdomsatwar:tempo", clamp(tempo, 0.5, 2));
    this.entity.playAnimation(`animation.kaw.${this.name}.${name}`, { controller: "kaw_act", blendOutTime: 0.2, stopExpression: `query.property('kingdomsatwar:act') == ${this.act + 1}` });
    this.data.gesture = name;
  }
  rest() {
    if (this.data.gesture === undefined) return;
    this.data.gesture = undefined;
    this.entity.setProperty("kingdomsatwar:act", this.act + 1);
  }
  pose(name, on = true) {
    pose(this.entity, name, on);
  }

  // ------------------------------------------------------------------------------------------------------------ Bewegung
  /** ground: Schwerkraft und Stufen; air, water: frei schwebend; ghost: durch Blöcke hindurch. */
  setMode(mode) {
    if (this.mode === mode && this.modeSet) return;
    this.modeSet = true;
    this.mode = mode;
    this.modeTicks = 0;
    this.fall = 0;
    this.entity.triggerEvent(mode === "ground" ? "kaw:boden" : mode === "ghost" ? "kaw:geist" : "kaw:luft");
    if (this.def.flies) this.pose("air", mode === "air");
    this.facing = undefined;
  }
  /** Setzt ihn sofort an einen Ort. */
  place(at, yaw = this.yaw) {
    this.yaw = yaw;
    this.entity.teleport(at, { rotation: { x: 0, y: yaw } });
    this.pos = { x: at.x, y: at.y, z: at.z };
    this.vel = { x: 0, y: 0, z: 0 };
    this.fall = 0;
  }
  turnTo(point, step = 6) {
    const d = { x: point.x - this.pos.x, z: point.z - this.pos.z };
    if (d.x * d.x + d.z * d.z > 1e-3) this.yaw = turn(this.yaw, yawOf(d), step);
  }
  /** Kopf (und Hals) zum Ziel, höchstens 70 Grad zur Seite. */
  lookAt(target) {
    const from = this.mouth, to = middle(target, 0.85);
    const d = { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z };
    this.head = turn(this.head, this.yaw + clamp(wrap(yawOf(d) - this.yaw), -70, 70), 8);
    this.pitch = approach(this.pitch, clamp(-Math.atan2(d.y, Math.hypot(d.x, d.z)) * 180 / Math.PI, -50, 60), 5);
  }
  stop() {
    const f = this.mode === "air" ? 0.8 : 0.5;
    this.vel = { x: this.vel.x * f, y: this.mode === "ground" ? 0 : this.vel.y * f, z: this.vel.z * f };
  }
  /** Geht in Blickrichtung, `speed` in Blöcken je Tick. */
  walk(speed) {
    const d = this.forward;
    this.vel = { x: d.x * speed, y: 0, z: d.z * speed };
  }
  jump(up = 0.5) {
    this.fall = up;
    this.jumping = true;
  }
  /** Schwebt weich auf einen Punkt zu (Blöcke je Tick) und blickt in Flugrichtung. */
  flyTo(point, speed, accel = 0.08, { floor = 3, turnRate = 5 } = {}) {
    const d = { x: point.x - this.pos.x, y: point.y - this.pos.y, z: point.z - this.pos.z }, l = Math.hypot(d.x, d.y, d.z);
    if (l < 0.01) return;
    const f = Math.min(speed, l * 0.2) / l;
    const v = this.vel;
    v.x += (d.x * f - v.x) * accel;
    v.y += (d.y * f - v.y) * accel;
    v.z += (d.z * f - v.z) * accel;
    if (floor && this.age % 2 === 0) {
      const g = groundY(this.dimension, this.pos, 1, 12);
      this.low = g !== undefined && this.pos.y < g + floor;
    }
    if (floor && this.low) v.y = Math.max(v.y, 0.25);
    if (v.x * v.x + v.z * v.z > 0.01 && turnRate) this.turnTo({ x: this.pos.x + v.x, y: 0, z: this.pos.z + v.z }, turnRate);
  }
  circle(center, radius, up, speed) {
    speed *= this.speed;
    this.circleAngle += speed / radius;
    const at = { x: center.x + Math.cos(this.circleAngle) * radius, y: center.y, z: center.z + Math.sin(this.circleAngle) * radius };
    const g = groundY(this.dimension, { x: at.x, y: center.y + 8, z: at.z }, 6, 30);
    this.flyTo({ x: at.x, y: Math.max(center.y, g ?? center.y) + up, z: at.z }, speed);
  }

  /** Am Boden auf das Ziel zu, Hindernisse umgehend; `stopAt`: so nah genügt es. `speed` in Blöcken je Tick. */
  chase(target, { stopAt = 1.5 + this.body.width * 0.5, speed = 0.2, turnRate = 9, angle = 60 } = {}) {
    const to = target.location ?? target, d = flat(to, this.pos);
    if (this.detour && (--this.detour.ticks <= 0 || flat(this.detour.at, this.pos) < 1)) this.detour = undefined;
    const goal = this.detour?.at ?? to;
    this.turnTo(goal, turnRate * (1 + 0.5 * this.rage));
    if ((d > stopAt || this.detour) && this.angleTo(goal) < angle) {
      this.walk(speed * this.speed);
      this.progress(to);
    } else {
      this.stop();
      this.blocked = 0;
      this.walkedFrom = undefined;
    }
    return d;
  }
  /** Kommt er nicht voran, sucht er einen Weg herum, springt oder fliegt. */
  progress(to) {
    if (this.age % 10) return;
    if (this.walkedFrom && flat(this.walkedFrom, this.pos) < 0.6) {
      this.blocked += 10;
      if (!this.def.flies || this.blocked >= 20) this.way(to);
      if (this.blocked >= 20 && this.entity.isOnGround && !this.def.flies) this.jump(0.52);
    } else this.blocked = 0;
    this.walkedFrom = this.pos;
  }
  way(to) {
    const from = { x: this.pos.x, y: this.pos.y + this.body.step + 0.4, z: this.pos.z };
    const dir = toward(this.pos, to, this.forward);
    const far = this.body.width + 5;
    for (const a of [0.6, -0.6, 1.1, -1.1, 1.7, -1.7, 2.4, -2.4]) {
      const d = spin(dir, a);
      const at = { x: from.x + d.x * far, y: from.y, z: from.z + d.z * far };
      if (clear(this.dimension, from, at) && groundY(this.dimension, at, 1, 5) !== undefined) {
        this.detour = { at, ticks: 30 };
        return;
      }
    }
  }

  move() {
    const e = this.entity, v = this.vel;
    if (this.mode === "ground") {
      const moving = Math.abs(v.x) + Math.abs(v.z) > 1e-3;
      if (moving || this.jumping || this.fall) {
        this.fall = this.jumping ? this.fall : e.isOnGround ? 0 : (this.fall - 0.08) * 0.98;
        this.jumping = false;
        e.clearVelocity();
        e.applyImpulse({ x: v.x, y: this.fall, z: v.z });
      }
    } else {
      e.clearVelocity();
      if (Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z) > 1e-4) e.applyImpulse(v);
    }
    if (this.pitch !== this.sentPitch || this.yaw !== this.sentYaw || this.pitch) {
      e.setRotation({ x: this.pitch, y: this.yaw });
      [this.sentPitch, this.sentYaw] = [this.pitch, this.yaw];
    }
    if (this.age % 3 === 0) {
      const neck = clamp(wrap(this.head - this.yaw), -75, 75);
      if (Math.abs(neck - (this.sentNeck ?? 0)) > 3) {
        this.sentNeck = neck;
        e.setProperty("kingdomsatwar:neck", neck);
      }
      if (this.body.zones) {
        const step = ((Math.round(this.yaw / 45) % 8) + 8) % 8;
        const name = `kaw:dreh_${step}${this.flying && this.body.zones.some(z => z.air) ? "_luft" : ""}`;
        if (name !== this.facing) {
          this.facing = name;
          e.triggerEvent(name);
        }
      }
    }
  }

  // ------------------------------------------------------------------------------------------------------------ Zustände
  setState(state) {
    this.state = state;
    this.stateTicks = 0;
    this.dirty = true;
  }

  /** Lässt ihn erwachen: Leiste, Titel, Beben – und seine eigene Erweckung (def.awaken). */
  awaken(home = this.home ?? this.pos) {
    this.home = { x: home.x, y: home.y, z: home.z };
    this.setState("awakening");
    const near = this.players(this.reach * 1.4).filter(fighter);
    for (const player of near) this.join(player, true);
    this.tough = this.hardness();
    if (this.def.party !== "join") rescale(this);
    this.health.resetToMaxValue();
    const code = chatColor(this.color);
    for (const player of this.players(110)) {
      title(player, join(code, this.title), this.def.title ? join("§7", t(this.def.title)) : undefined, { fadeIn: 20, stay: 70, fadeOut: 30 });
    }
    showBar(this);
    emit("boss_started", { boss: this.entity, id: this.id, players: near, home: this.home, music: this.def.music });
    this.call("awaken", "start");
    if (!this.def.awaken?.ticks) this.begin();
  }
  hardness() {
    const byDifficulty = this.def.difficulty;
    return byDifficulty ? byDifficulty[world.getDifficulty()] ?? 1 : 1;
  }
  begin() {
    this.rest();
    this.setState("fight");
    this.idle = 20;
    this.modeTicks = 0;
    this.call("awaken", "end");
    if (this.mode === "ghost") this.setMode("ground");
  }

  call(part, name, ...args) {
    try {
      return this.def[part]?.[name]?.(this, ...args);
    } catch (error) {
      report(`Boss ${this.name}.${part}.${name}`, error);
      return undefined;
    }
  }

  think() {
    if (!this.valid) return false;
    this.age++;
    this.stateTicks++;
    this.pos = this.entity.location;
    this.works();
    switch (this.state) {
      case "sleep": this.sleeps(); break;
      case "awakening":
        this.call("awaken", "tick", this.stateTicks);
        if (this.valid && this.state === "awakening" && this.stateTicks >= (this.def.awaken?.ticks ?? 0)) this.begin();
        break;
      case "fight": this.fights(); break;
      case "returning": this.returns(); break;
      case "slumber":
        this.stop();
        this.call("slumber", "tick", this.stateTicks);
        if (this.stateTicks >= (this.def.slumber?.ticks ?? 60)) this.slumbers();
        break;
      case "dying":
        this.dies();
        break;
    }
    if (!this.valid) return false;
    try {
      this.def.tick?.(this);
    } catch (error) {
      report(`Boss ${this.name}.tick`, error);
    }
    if (!this.valid) return false;
    if (this.state !== "sleep") {
      if (this.state !== "dying") {
        this.fury?.tick();
        this.sky?.tick();
      }
      this.move();
      if (this.age % 10 === 0) updateBar(this);
    }
    if (this.age % 20 === 0) this.recover();
    if (this.dirty || this.age % 200 === 0) this.save();
    return true;
  }

  works() {
    if (!this.jobs.length) return;
    const jobs = this.jobs;
    this.jobs = [];
    for (const job of jobs) {
      try {
        const go = job.tick?.(job.i);
        if (++job.i < job.ticks && go !== false) this.jobs.push(job);
        else job.end?.();
      } catch (error) {
        report(`Boss ${this.name}: Nachwirkung`, error);
      }
    }
  }

  /** Schläft er, weckt ihn, wer nah genug kommt (def.wake) oder ihn trifft. */
  sleeps() {
    const wake = this.def.wake;
    if (this.age % 10 || !wake) return;
    this.home ??= this.pos;
    for (const player of this.dimension.getPlayers({ location: this.pos, maxDistance: wake.radius ?? 11 })) {
      if (!fighter(player) || Math.abs(player.location.y - this.pos.y) > (wake.height ?? 8)) continue;
      if (wake.sight !== false && dist(player.location, this.pos) > 5 && !this.sees(player)) continue;
      if (wake.allow && !wake.allow(this, player)) continue;
      this.wake(player);
      return;
    }
  }
  wake(player) {
    if (this.state !== "sleep" || this.busy) return;
    if (this.def.wake?.run) return void this.def.wake.run(this, player);
    this.awaken();
    this.target = player;
  }

  // ------------------------------------------------------------------------------------------------------------ Kampf
  fights() {
    this.phases();
    this.modeTicks++;
    if (this.transition > 0) return this.transits();
    this.call("hazards", "tick");
    if (--this.retarget <= 0 || !this.goodTarget(this.target)) {
      this.target = this.pickTarget();
      this.retarget = 60 + randInt(0, 60);
    }
    const target = this.target;
    if (!target) {
      if (this.attack) this.endAttack();
      if (++this.lonely > (this.def.patience ?? 200)) return this.giveUp();
      if (this.def.linger) this.def.linger(this);
      else if (this.flying && this.home) this.circle(this.home, 22, this.def.flies?.height ?? 18, 0.5);
      else this.stop();
      return;
    }
    this.lonely = 0;
    if (this.home && this.def.leash && flat(this.pos, this.home) > this.def.leash) return this.giveUp();
    this.lookAt(target);
    if (this.attack) {
      const attack = this.attack;
      if (this.t < (attack.turn ?? 0)) this.turnTo(target.location, attack.turnRate ?? 6);
      this.carry += this.pace;
      while (this.carry >= 1 && this.attack === attack) {
        this.carry -= 1;
        this.stepAttack(attack, target);
      }
      if (this.attack === attack && attack.holds !== false) this.stop();
      return;
    }
    if (this.def.move) this.def.move(this, target);
    else this.moves(target);
    if (--this.idle <= 0) this.choose(target);
  }

  /** So bewegt er sich zwischen den Angriffen, wenn def.move nichts anderes sagt. */
  moves(target) {
    if (this.flying) return this.circle(target.location, this.def.flies?.radius ?? 26, this.def.flies?.height ?? 18, this.def.flies?.speed ?? 0.65);
    const d = flat(target.location, this.pos);
    const pace = this.def.stride ?? 2.16 * this.body.speed * this.body.speed;
    this.chase(target, { stopAt: this.def.stopAt ?? 1.2 + this.body.width * 0.5, speed: typeof pace === "function" ? pace(this, d) : pace, turnRate: this.def.turnRate ?? 9 });
  }

  phases() {
    const limits = this.def.phases ?? [0.6, 0.3];
    const share = this.share;
    let phase = 1;
    for (const limit of limits) if (share <= limit) phase++;
    if (phase > this.phase) {
      this.phase = phase;
      this.dirty = true;
      this.change(phase);
    } else if (this.def.lastStand && !this.lastStand && share < this.def.lastStand && this.transition <= 0) {
      this.lastStand = true;
      this.change(limits.length + 2);
    }
  }
  change(phase) {
    this.stage = phase;
    if (this.attack) this.endAttack();
    updateBar(this);
    emit("boss_phase", { boss: this.entity, id: this.id, phase });
    this.def.onPhase?.(this, phase);
    const transition = this.def.transition;
    if (!transition) return;
    this.transition = transition.ticks ?? 44;
    this.gesture(transition.clip ?? "roar");
    if (transition.text) this.announce(phase >= 3 ? "§c" : "§6", t(transition.text(phase), this.title));
  }
  transits() {
    const { transition } = this.def;
    const tick = (transition.ticks ?? 44) - this.transition--;
    this.stop();
    if (alive(this.target)) {
      this.lookAt(this.target);
      if (tick < 10) this.turnTo(this.target.location);
    }
    try {
      transition.tick?.(this, tick, this.stage);
    } catch (error) {
      report(`Boss ${this.name}: Phasenwechsel`, error);
    }
    if (this.transition > 0) return;
    this.rest();
    this.idle = 2;
    const name = this.def.signature?.(this, this.stage);
    const attack = name && this.def.attacks.find(a => a.name === name);
    if (attack && alive(this.target) && this.fits(attack)) this.startAttack(attack, this.target);
  }

  goodTarget(target) {
    if (!alive(target) || target.dimension.id !== this.dimension.id || !this.foes.is(target)) return false;
    const c = this.arena, l = target.location;
    return flat(l, c) < this.reach && Math.abs(l.y - c.y) < (this.def.tall ?? 48);
  }
  /** Spieler zuerst, dann wer viel Schaden macht und wer nah ist. */
  pickTarget() {
    let best, most = -Infinity;
    for (const e of this.foes.all()) {
      if (!this.goodTarget(e)) continue;
      const score = (isPlayer(e) ? 40 : 12) + (this.threat.get(e.id) ?? 0) * 0.4 - dist(e.location, this.pos) * 0.7 + Math.random() * 6;
      if (score > most) [best, most] = [e, score];
    }
    return best;
  }

  /** Passt der Angriff dazu, wo er gerade ist? („ground“ heißt: nicht in der Luft) */
  fits(attack) {
    const where = attack.where ?? "ground";
    return where === "any" || (where === "ground" ? this.mode !== "air" : this.mode === where);
  }
  choose(target) {
    const { flies, attacks } = this.def;
    if (flies) {
      const high = target.location.y - this.pos.y > 6 && target.isOnGround;
      if (this.mode === "ground" && this.entity.isOnGround && (this.modeTicks > (this.groundTime ??= randInt(...flies.ground)) || this.blocked >= 40 || high)) {
        this.blocked = 0;
        this.groundTime = undefined;
        return this.startAttack(flies.takeOff, target);
      }
      if (this.mode === "air" && this.modeTicks > (this.airTime ??= randInt(...flies.air))) {
        this.airTime = undefined;
        return this.startAttack(flies.land, target);
      }
    }
    const d = flat(target.location, this.pos), angle = this.angleTo(target.location);
    const options = [];
    let total = 0;
    for (const attack of attacks) {
      if ((this.ready.get(attack.name) ?? 0) > this.age || (attack.phase ?? 1) > this.phase || !this.fits(attack) || attack.name === this.lastAttack && attack.again === false) continue;
      let w = 0;
      try {
        w = typeof attack.weight === "function" ? attack.weight(this, target, d, angle) : attack.weight ?? 1;
      } catch (error) {
        report(`Boss ${this.name}: Gewicht ${attack.name}`, error);
      }
      if (w > 0 && (attack.phase ?? 1) > 1) w *= 1 + this.rage;
      if (w > 0) {
        options.push([attack, w]);
        total += w;
      }
    }
    if (!options.length) return void (this.idle = 5);
    let roll = Math.random() * total;
    for (const [attack, w] of options) {
      roll -= w;
      if (roll <= 0) return this.startAttack(attack, target);
    }
    this.startAttack(options[options.length - 1][0], target);
  }

  startAttack(attack, target = this.target) {
    if (this.attack) this.endAttack();
    this.attack = attack;
    this.lastAttack = attack.name;
    this.run = {};
    this.t = 0;
    this.carry = 0;
    this.pace = attack.steady ? 1 : this.tempo;
    if (attack.clip) this.gesture(attack.clip, this.pace);
    try {
      attack.start?.(this, target, this.run);
    } catch (error) {
      report(`Boss ${this.name}: ${attack.name}`, error);
      this.endAttack();
    }
  }
  stepAttack(attack, target) {
    try {
      attack.at?.[this.t]?.(this, target, this.run);
      if (this.attack === attack) attack.tick?.(this, target, this.t, this.run);
    } catch (error) {
      report(`Boss ${this.name}: ${attack.name}, Tick ${this.t}`, error);
      if (this.attack === attack) this.endAttack();
      return;
    }
    this.t++;
    if (this.attack === attack && this.t >= (typeof attack.ticks === "function" ? attack.ticks(this) : attack.ticks)) this.endAttack();
  }
  endAttack() {
    const attack = this.attack;
    this.attack = undefined;
    if (!attack) return;
    this.rest();
    try {
      attack.stop?.(this, this.run);
    } catch (error) {
      report(`Boss ${this.name}: Ende von ${attack.name}`, error);
    }
    const rage = this.rage;
    this.ready.set(attack.name, this.age + Math.round((attack.cooldown ?? 60) * (1 - 0.5 * rage)));
    const [low, high] = this.def.pause ?? [16, 30];
    this.idle = Math.round(lerp(rage, low, low * 0.2) + rand(0, lerp(rage, high - low, (high - low) * 0.35)));
    const chain = this.def.chain === false ? 0 : this.phase >= 3 ? 0.45 : this.phase === 2 ? 0.2 : 0;
    if (!attack.steady && Math.random() < chain) this.idle = randInt(0, 2);
  }
  /** Beginnt einen Angriff sofort (Proben, Zauber, die einander rufen). */
  force(name, target = this.target ?? this.pickTarget()) {
    const { flies, attacks } = this.def;
    const attack = [...attacks, flies?.takeOff, flies?.land].find(a => a?.name === name);
    if (!attack || !target) return false;
    this.target = target;
    this.retarget = 200;
    this.startAttack(attack, target);
    return true;
  }

  // ------------------------------------------------------------------------------------------------------------ Heimkehr
  giveUp() {
    if (this.attack) this.endAttack();
    this.target = undefined;
    this.lonely = 0;
    this.setState("returning");
    emit("boss_left", { boss: this.entity, id: this.id });
  }
  returns() {
    if (!this.home) return this.setState("slumber");
    const target = this.pickTarget();
    if (target && (!this.def.leash || flat(this.pos, this.home) < this.def.leash - 8)) {
      this.target = target;
      return this.setState("fight");
    }
    if (this.age % 20 === 0) this.heal(this.health.effectiveMax * 0.02);
    if (this.def.goHome) return this.def.goHome(this);
    const d = flat(this.pos, this.home);
    if (this.def.flies && this.mode === "ground" && d > 12 && this.entity.isOnGround) {
      this.setMode("air");
      this.vel = { x: 0, y: 0.8, z: 0 };
    }
    if (this.flying) {
      this.flyTo({ x: this.home.x, y: this.home.y + (d > 10 ? 10 : 0), z: this.home.z }, 0.6, 0.08, { floor: d > 10 ? 3 : 0 });
      if (d < 4 && this.pos.y - this.home.y < 3) this.setMode("ground");
    } else if (d > 3 && this.stateTicks < 1200) {
      this.chase(this.home, { stopAt: 1, speed: this.def.stride?.(this, d) ?? 2.16 * this.body.speed * this.body.speed });
    } else {
      this.stop();
      if (this.share >= 0.99) this.setState("slumber");
    }
  }
  /** Eingeschlafen: Der Kampf ist vergessen. Nester räumen ihn fort (def.slumber.vanish), andere schlafen an ihrem Platz weiter. */
  slumbers() {
    hideBar(this);
    this.dismiss();
    this.call("slumber", "end");
    if (this.def.slumber?.vanish) {
      emit("boss_asleep", { id: this.id, lair: this.lair, home: this.home });
      this.leave();
      return;
    }
    if (this.home) this.place(this.home);
    this.reset();
  }
  /** Alles auf Anfang: heil, erste Phase, schlafend. */
  reset() {
    if (this.attack) this.endAttack();
    this.rest();
    this.setMode("ground");
    this.setState("sleep");
    this.phase = 1;
    this.stage = 0;
    this.lastStand = false;
    this.tough = 1;
    this.transition = 0;
    this.threat.clear();
    this.members.clear();
    this.jobs = [];
    this.fury?.reset();
    this.health.resetToMaxValue();
    hideBar(this);
    this.def.onReset?.(this);
    this.save();
  }
  /** Zwei von hundert je Sekunde, wenn zehn Sekunden niemand trifft und keiner in der Nähe ist (HardCombat). */
  recover() {
    if (!this.fighting || this.age - this.lastHurt < 200 || this.share >= 1) return;
    if (this.dimension.getPlayers({ location: this.pos, maxDistance: 32 }).some(fighter)) return;
    this.heal(this.health.effectiveMax * 0.02);
  }
  dismiss() {
    for (const id of this.minions) {
      const e = this.known(id);
      if (e) {
        burst(e.dimension, "cloud", middle(e), { n: 10 });
        e.remove();
      }
    }
    this.minions.clear();
  }
  /** Ruft einen Diener herbei, der mit ihm vergeht. */
  summon(id, at, setup) {
    try {
      const e = this.dimension.spawnEntity(id, at);
      this.minions.add(e.id);
      setup?.(e);
      return e;
    } catch (error) {
      report(`Boss ${this.name}: Diener ${id}`, error);
      return undefined;
    }
  }
  minionCount() {
    for (const id of this.minions) if (!this.known(id)) this.minions.delete(id);
    return this.minions.size;
  }

  // ------------------------------------------------------------------------------------------------------------ Mitstreiter
  join(player, quiet = false) {
    if (this.members.has(player.id) || !fighter(player)) return;
    this.members.set(player.id, player.name);
    this.dirty = true;
    if (this.def.party === "join") rescale(this, quiet);
  }

  // ------------------------------------------------------------------------------------------------------------ Tod
  /** Der letzte Treffer: Er stirbt nicht sofort, sondern spielt seinen Tod aus. */
  collapse(killer) {
    if (this.state === "dying") return;
    if (this.def.refuseDeath?.(this, killer)) return;
    if (this.attack) this.endAttack();
    this.fury?.stop();
    this.killer = killer;
    this.setState("dying");
    this.vel = { x: 0, y: 0, z: 0 };
    if (this.mode === "air" || this.mode === "ghost") this.setMode("ground");
    this.health.setCurrentValue(1);
    hideBar(this);
    for (const player of this.players(this.reach * 1.5)) if (fighter(player)) this.join(player, true);
    this.shake(90, 0.9, 60);
    this.gesture("death");
    this.def.onFall?.(this, killer);
  }
  dies() {
    const ticks = this.def.death?.ticks ?? 20;
    if (this.mode === "ground") this.stop();
    this.call("death", "tick", this.stateTicks);
    if (this.valid && this.stateTicks >= ticks) this.finish();
  }
  finish() {
    this.dismiss();
    const players = reward(this);
    this.call("death", "end", players);
    emit("boss_defeated", { boss: this.entity, id: this.id, players, killer: this.killer, home: this.home, lair: this.lair, at: this.pos, dimension: this.dimension, music: this.def.music });
    this.shake(90, 0.6, 20);
    this.leave();
  }
  /** Verschwindet aus der Welt (ohne Beute). */
  leave() {
    hideBar(this);
    this.fury?.stop();
    this.dismiss();
    this.gone = true;
    if (this.valid) this.entity.remove();
  }

  // ------------------------------------------------------------------------------------------------------------ Merken
  save() {
    if (!this.valid) return;
    this.dirty = false;
    write(this.entity, KEY, { state: this.state, ticks: this.state === "dying" ? this.stateTicks : 0, mode: this.mode, phase: this.phase, last: this.lastStand, home: this.home, lair: this.lair,
      tough: Math.round(this.tough * 1e4) / 1e4, members: [...this.members], keep: this.data.keep });
  }
  /** Nach dem Laden geht ein unterbrochenes Erwachen oder Einschlafen als Kampf weiter. */
  load() {
    const saved = read(this.entity, KEY, undefined);
    if (!saved) return false;
    this.home = saved.home;
    this.lair = saved.lair;
    this.phase = saved.phase ?? 1;
    this.stage = this.phase;
    this.lastStand = !!saved.last;
    this.tough = saved.tough ?? 1;
    this.members = new Map(saved.members ?? []);
    this.data.keep = saved.keep;
    const awake = saved.state !== "sleep";
    this.setState(saved.state === "dying" ? "dying" : awake ? (saved.state === "returning" ? "returning" : "fight") : "sleep");
    if (saved.state === "dying") this.stateTicks = saved.ticks ?? 0;
    this.setMode(saved.mode === "air" || saved.mode === "water" ? saved.mode : "ground");
    this.pose("sleep", false);
    if (awake && saved.state !== "dying") showBar(this);
    else hideBar(this);
    this.def.onLoad?.(this);
    return true;
  }
}

/** Druckwelle und Gebrüll beim Phasenwechsel, wie bei allen Drachen (für def.transition). */
export function uproar({ sprite, afflict, clip = "roar" } = {}) {
  return {
    ticks: 44, clip,
    tick(boss, tick, phase) {
      if (tick !== 12) return;
      const feet = boss.pos, radius = phase >= 3 ? 14 : 11;
      boss.say("roar", 8, 0.92);
      boss.sound("GENERIC_EXPLODE", 3, 0.5);
      boss.shake(70, phase >= 3 ? 1 : 0.7, 30);
      for (let r = 3; r <= radius; r += 4) ring(boss.dimension, sprite, { ...feet, y: feet.y + 0.4 }, r, { grow: 8, ticks: 12 });
      burst(boss.dimension, sprite, { ...feet, y: feet.y + 4 }, { n: 60, radius: 3, speed: 8, size: 0.5 });
      blast(boss.dimension, { ...feet, y: feet.y + 1 });
      for (const e of boss.around(feet, radius, 8)) {
        const f = Math.max(0.35, 1 - flat(e.location, feet) / radius);
        boss.hurt(e, 6 * f);
        boss.push(e, feet, 2.2 * f, 0.7 * f);
        afflict?.(e, boss);
      }
    },
  };
}

export { height, middle, unit };
