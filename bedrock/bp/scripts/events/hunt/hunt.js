// Eine Wilde Jagd: der Jäger mit seinen Reitern und Hunden. Sie zieht über das Land (ride), hetzt ihr Wild (hunt) oder zieht davon (leave); aus dem
// Ei gerufen, schwebt der Jäger an seinem Platz und wartet (idle).
import { emit } from "../../core/bus.js";
import { play, pose } from "../../core/body.js";
import { alive, effect, heal, hurt, push } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { actionbar, t as text } from "../../core/text.js";
import { chance, dist, facing, flat, mul, norm, pick, randInt } from "../../core/vec.js";
import { between } from "../clock.js";
import { feat, fighters, overworldPlayers } from "../frame.js";
import { underSky } from "../land.js";
import { beam, toward } from "../signs.js";
import { above, ground, Spirit, vanish } from "../spirit.js";
import { thundering } from "../weather.js";
import { ARTS, COLOR, farFrom } from "./arts.js";
import { bar } from "./bar.js";
import { isPrey, sees, sweep } from "./prey.js";

export const LORD = "kingdomsatwar:wild_huntsman", RIDER = "kingdomsatwar:ghost_rider", HOUND = "kingdomsatwar:ghost_hound";
const COVER = 200, NOTICE = 26;
/** Für Proben: tut so, als wäre es eine Gewitternacht (true) oder keine (false). */
export const storm = { forced: undefined };
const night = () => between(13000, 23000);
export const stormNight = () => storm.forced ?? (thundering() && night());

const say = (player, code, key, ...args) => actionbar(player, code, text(`message.kingdomsatwar.wild_hunt.${key}`, ...args));
const lyingLow = player => player.isSneaking || player.isSwimming;
/** Lässt einen Geist erscheinen – dort oder, wo nichts geladen ist, an der zweiten Stelle. */
const spawn = (dimension, id, places, yaw) => {
  for (const at of places) {
    try {
      return Object.assign(new Spirit(dimension.spawnEntity(id, at)), { yaw });
    } catch {
      // dort ist nichts geladen
    }
  }
  return undefined;
};

export class Hunt {
  constructor(dimension, lord) {
    this.dimension = dimension;
    this.lord = lord;
    this.riders = [];
    this.hounds = [];
    this.phase = "idle";
    this.home = { ...lord.at };
    this.storm = false;
    this.awake = this.enraged = false;
    this.cover = this.melee = this.haste = this.lonely = this.slot = this.calm = 0;
    this.pause = 40;
    this.rest = {};
    this.passed = new Set();
    this.seen = new Set();
    this.art = undefined;
    this.held = undefined;
  }

  /** Der Zug beginnt: von `from` nach `to` über den Himmel. */
  ride(from, to, { storm = true, riders = 2, hounds = 3 } = {}) {
    Object.assign(this, { phase: "ride", from, to, storm });
    this.lord.yaw = Math.atan2(-(to.x - from.x), to.z - from.z) * 180 / Math.PI;
    for (let i = 0; i < riders; i++) {
      const rider = spawn(this.dimension, RIDER, [this.formation(i, false), this.lord.at], this.lord.yaw);
      if (rider) this.adopt(rider);
    }
    for (let i = 0; i < hounds; i++) this.addHound(this.formation(i, true));
  }
  addHound(at) {
    const hound = spawn(this.dimension, HOUND, [at, this.lord.at], this.lord.yaw);
    if (hound) this.adopt(hound);
    return hound;
  }
  /** Ein Reiter oder Hund reiht sich ein. */
  adopt(spirit) {
    if (spirit.entity.typeId === HOUND) this.hounds.push(Object.assign(spirit, { slot: this.slot++, bite: 20 }));
    else this.riders.push(Object.assign(spirit, { slot: this.riders.length, dive: undefined, next: 70 }));
  }
  /** Wo einer im Zug reitet: die Reiter hinter dem Jäger, die Hunde voraus und etwas tiefer. */
  formation(slot, hound) {
    const row = Math.floor(slot / 2), side = slot % 2 ? -1 : 1;
    return hound ? this.lord.beside(5 + row * 2.2, side * (1.6 + row * 0.6), -1.6 + row * 0.3) : this.lord.beside(-(4.5 + row * 4), side * (3 + row), 0.6 + row * 0.8);
  }

  /** Ein Tick; falsch, wenn die Jagd vorbei ist. */
  tick() {
    const { lord } = this;
    if (this.phase === "leave") return this.tickLeave();
    if (!lord.valid) {
      this.phase = "leave";
      this.away = 0;
      return true;
    }
    const age = lord.age;
    if (this.melee > 0) this.melee--;
    if (this.haste > 0) this.haste--;
    if (this.storm && age % 20 === 0 && !stormNight()) {
      this.leave(night() ? "calm" : "dawn");
      return true;
    }
    if (this.phase === "ride") this.tickRide(age);
    else if (this.phase === "hunt") this.tickHunt(age);
    else this.tickIdle(age);
    if (this.phase === "leave") return true;
    if (age % 40 === 0 && Math.hypot(lord.v.x, lord.v.z) > 0.25) sound(this.dimension, "entity.wild_hunt.gallop", lord.at, { volume: 1.3, pitch: 0.9 + Math.random() * 0.2 });
    if (age % 5 === 0) {
      this.trail(age);
      for (const player of overworldPlayers()) {
        if (this.seen.has(player.id) || dist(player.location, lord.at) > 48) continue;
        this.seen.add(player.id);
        feat(player, "adventure/wild_hunt");
      }
    }
    lord.move();
    const prey = this.phase === "hunt" ? this.prey : undefined;
    this.riders = this.riders.filter(rider => rider.valid && this.tickRider(rider, prey));
    this.hounds = this.hounds.filter(hound => hound.valid && this.tickHound(hound, prey));
    return true;
  }

  /** Geisterlicht hinter den Reitern. */
  trail(age) {
    for (const spirit of [this.lord, ...this.riders]) {
      if (!spirit.valid || (age / 5 + spirit.age) % 2 < 1) continue;
      const back = { x: spirit.at.x - spirit.v.x * 2, y: spirit.at.y + 0.8, z: spirit.at.z - spirit.v.z * 2 };
      particle(this.dimension, chance(0.3) ? "soul_fire_flame" : "white_ash", back, { count: 3, spread: { x: 0.6, y: 0.5, z: 0.6 }, speed: 0.01 });
    }
    for (const spirit of [this.lord, ...this.riders, ...this.hounds]) {
      if (spirit.valid) pose(spirit.entity, "gallop", Math.hypot(spirit.v.x, spirit.v.z) > 0.12);
    }
  }

  tickIdle(age) {
    const { lord, home } = this;
    lord.steer({ ...home, y: home.y + Math.sin(age * 0.05) * 0.4 }, 0.2, 0.1);
    if (age % 10) return;
    const near = fighters().find(p => dist(p.location, lord.at) < 11 && Math.abs(p.location.y - lord.at.y) < 8 && sees(lord, p));
    if (near) this.notice(near);
  }

  tickRide(age) {
    const { lord, from, to } = this, dir = norm({ x: to.x - from.x, y: 0, z: to.z - from.z }), at = lord.at;
    const ahead = { x: at.x + dir.x * 4, z: at.z + dir.z * 4 };
    lord.steer({ ...ahead, y: Math.max(from.y, ground(this.dimension, ahead.x, ahead.z) + 12) }, 0.8, 0.25);
    lord.faceMotion();
    if ((at.x - to.x) * dir.x + (at.z - to.z) * dir.z > 0) {
      for (const player of overworldPlayers()) {
        if (!this.passed.has(player.id)) continue;
        feat(player, "adventure/lie_low");
        say(player, "§7", "passed");
      }
      return this.leave();
    }
    if (age % 4) return;
    for (const player of fighters()) {
      if (flat(player.location, at) > NOTICE || Math.abs(player.location.y - at.y) > 40) continue;
      if (underSky(player) && !lyingLow(player)) return this.notice(player);
      this.passed.add(player.id);
    }
  }

  /** Die Jagd wittert jemanden und wendet sich gegen ihn. */
  notice(target) {
    if (this.phase === "leave") return;
    Object.assign(this, { phase: "hunt", prey: target, cover: 0 });
    this.passed.delete(target.id);
    if (target.typeId === "minecraft:player") {
      say(target, "§b§l", "noticed");
      emit("wild_hunt", { phase: "noticed", player: target });
    }
    if (this.awake) return;
    this.awake = true;
    bar(this.lord.entity, "wild_huntsman", { enraged: this.enraged });
    sound(this.dimension, "entity.wild_hunt.horn", this.lord.at, { volume: 4, pitch: 1 });
    particle(this.dimension, "soul", { ...this.lord.at, y: this.lord.at.y + 2.3 }, { count: 20, spread: { x: 0.8, y: 0.6, z: 0.8 }, speed: 0.03 });
    emit("boss_started", { boss: this.lord.entity, id: LORD, players: this.near(48) });
  }
  near(radius) {
    return overworldPlayers().filter(player => dist(player.location, this.lord.valid ? this.lord.at : this.last) < radius);
  }

  tickHunt(age) {
    const { lord, prey } = this;
    if (!isPrey(prey) || dist(prey.location, lord.at) > 80) return this.lose();
    this.last = lord.at;
    const life = lord.entity.getComponent("minecraft:health");
    // zehn Sekunden kein Treffer und kein Kämpfer in seiner Nähe: Er heilt je Sekunde zwei von hundert, wie jeder Boss (HardCombat)
    if (++this.calm > 200 && age % 20 === 0 && !fighters().some(player => dist(player.location, lord.at) < 32)) heal(lord.entity, life.effectiveMax * 0.02);
    if (!this.enraged && life.currentValue <= life.effectiveMax * 0.4) this.rage();
    if (underSky(prey)) this.cover = Math.max(0, this.cover - 2);
    else if (++this.cover > COVER) return this.leave("lost");
    if (this.art) return this.tickArt();
    const angle = age * 0.04, ring = { x: prey.location.x + Math.cos(angle) * 9, y: prey.location.y + 6.5, z: prey.location.z + Math.sin(angle) * 9 };
    lord.steer(above(this.dimension, ring, 5), 0.5, 0.18);
    lord.faceMotion();
    if (this.melee <= 0 && farFrom(lord, prey) < 3.4 && underSky(prey)) {
      play(lord.entity, "attack");
      sound(this.dimension, "PLAYER_ATTACK_SWEEP", lord.at, { volume: 1, pitch: 0.7 });
      if (hurt(prey, 8, lord.entity)) push(prey, lord.at, 0.7, 0.3);
      this.melee = 30;
    }
    for (const name of Object.keys(this.rest)) if (this.rest[name] > 0) this.rest[name]--;
    if (--this.pause > 0) return;
    const far = farFrom(lord, prey), ready = Object.entries(ARTS).filter(([name, art]) => !(this.rest[name] > 0) && (!art.rage || this.enraged) && art.ready(this, prey, far));
    if (!ready.length) return void (this.pause = 10);
    this.begin(pick(ready.flatMap(([name, art]) => Array(art.weight).fill(name))));
  }
  begin(name) {
    this.art = { name, t: 0, own: {} };
    if (name === "horn" || name === "bolt") play(this.lord.entity, "attack", { quiet: true });
  }
  tickArt() {
    const { name, own } = this.art, art = ARTS[name], t = this.art.t++;
    art.tick(this, this.prey, t, own);
    if (this.phase === "hunt" && this.art && (t >= art.ticks || art.over?.(t, own))) this.finish();
  }
  finish() {
    const { name } = this.art, art = ARTS[name];
    this.art = undefined;
    art.stop?.(this);
    this.rest[name] = Math.round(art.rest() * (this.enraged ? 2 / 3 : 1));
    this.pause = (this.enraged ? 22 : 36) + randInt(0, 23);
  }
  rage() {
    this.enraged = true;
    this.pause = Math.min(this.pause, 10);
    bar(this.lord.entity, "wild_huntsman", { enraged: true });
    for (const player of this.near(48)) actionbar(player, "§c§l", text("miniboss.kingdomsatwar.enraged", text(`entity.${LORD}.name`)));
    sound(this.dimension, "entity.wild_hunt.horn", this.lord.at, { volume: 4, pitch: 0.8 });
    particle(this.dimension, "soul_fire_flame", { ...this.lord.at, y: this.lord.at.y + 2.3 }, { count: 24, spread: { x: 0.8, y: 0.6, z: 0.8 }, speed: 0.05 });
  }
  release() {
    const victim = this.held;
    this.held = undefined;
    if (victim?.isValid) victim.removeEffect("levitation");
  }
  /** Getroffen: Wer in seinem Griff zuschlägt, kommt los; wer den Vorbeireitenden trifft, den wittert er. */
  struck(attacker) {
    this.calm = 0;
    if (this.held && attacker?.id === this.held.id) {
      this.release();
      if (this.art) this.finish();
    }
    if (attacker && isPrey(attacker) && (this.phase === "ride" || this.phase === "idle")) this.notice(attacker);
  }
  /** Niemand mehr da: Mit dem Sturm gekommen, zieht sie weiter; aus dem Ei gerufen, ruht er wieder an seinem Platz. */
  lose() {
    if (this.storm) return this.leave();
    this.release();
    this.art = this.prey = undefined;
    this.phase = "idle";
    this.awake = this.enraged = false;
    heal(this.lord.entity, 1000);
    bar(this.lord.entity, "wild_huntsman", { on: false });
  }

  tickRider(rider, prey) {
    if (!prey) {
      rider.dive = undefined;
      rider.steer(this.formation(rider.slot, false), 0.8, 0.3);
      rider.face(this.lord.yaw, 10);
    } else if (rider.dive) this.tickDive(rider);
    else {
      const angle = rider.age * 0.05 + rider.slot * 2.1, r = 7 + rider.slot * 1.5;
      rider.steer(above(this.dimension, { x: prey.location.x + Math.cos(angle) * r, y: prey.location.y + 4.5 + rider.slot, z: prey.location.z + Math.sin(angle) * r }, 4), this.haste ? 0.66 : 0.55, 0.2);
      rider.faceMotion();
      if (--rider.next <= 0 && underSky(prey) && farFrom(rider, prey) < 26) {
        const aim = { ...prey.location, y: prey.location.y + 0.9 }, from = { ...rider.at, y: rider.at.y + 1 }, dir = toward(from, aim);
        rider.dive = { t: 0, aim, hit: new Set() };
        beam(this.dimension, from, { x: aim.x + dir.x * 5, y: aim.y + dir.y * 5, z: aim.z + dir.z * 5 }, { color: COLOR, ticks: 16, width: 0.5 });
        sound(this.dimension, "HORSE_ANGRY", rider.at, { volume: 1.4, pitch: 0.7 });
      }
    }
    rider.move();
    return true;
  }
  tickDive(rider) {
    const { aim, hit } = rider.dive, t = rider.dive.t++;
    if (t < 12) {
      rider.slow(0.7);
      rider.faceTo(aim, 30);
      return;
    }
    if (t === 12) {
      rider.dive.dir = toward({ ...rider.at, y: rider.at.y + 1 }, aim);
      sound(this.dimension, "entity.wild_hunt.charge", rider.at, { volume: 1.8, pitch: 1.15 });
      play(rider.entity, "attack", { quiet: true });
    }
    if (t < 28) {
      rider.v = mul(rider.dive.dir, 1.1);
      rider.faceMotion();
      sweep(rider, hit, { reach: 1.2, damage: 6, knock: 0.9 });
      return;
    }
    rider.dive = undefined;
    rider.next = randInt(90, 150);
  }

  tickHound(hound, prey) {
    if (hound.bite > 0) hound.bite--;
    if (!prey) {
      hound.steer(this.formation(hound.slot, true), 0.8, 0.3);
      hound.face(this.lord.yaw);
    } else if (!underSky(prey)) {
      // unter einem Dach: Die Meute kreist darüber und bellt
      const angle = hound.age * 0.08 + hound.slot * 1.6, { x, z } = prey.location;
      hound.steer({ x: x + Math.cos(angle) * 3, y: ground(this.dimension, x, z) + 2.5, z: z + Math.sin(angle) * 3 }, 0.4, 0.2);
      hound.faceMotion();
      if (hound.age % 60 === (hound.slot * 7) % 60) sound(this.dimension, "entity.ghost_hound.bay", hound.at, { volume: 1.6, pitch: 0.95 + Math.random() * 0.1 });
    } else {
      const angle = hound.age * 0.06 + hound.slot * 1.7, r = hound.bite > 8 ? 3.5 : 0.4, { x, y, z } = prey.location;
      hound.steer({ x: x + Math.cos(angle) * r, y: y + 0.15, z: z + Math.sin(angle) * r }, this.haste ? 0.58 : 0.48, 0.22);
      const far = dist(hound.at, prey.location);
      if (far < 3) hound.faceTo(prey.location, 25);
      else hound.faceMotion();
      if (hound.bite <= 0 && far < 1.8) {
        play(hound.entity, "attack");
        if (hurt(prey, 3, hound.entity)) effect(prey, "slowness", 30, 0);
        sound(this.dimension, "PHANTOM_BITE", hound.at, { volume: 1, pitch: 0.8 });
        hound.bite = randInt(30, 43);
      }
    }
    hound.move();
    return true;
  }

  /** Die Jagd zieht davon: aufsteigen und verblassen. `why`: lost, dawn, calm – die Meldung dazu. */
  leave(why) {
    if (this.phase === "leave") return;
    this.last = this.lord.at;
    if (this.art) this.finish();
    this.release();
    this.phase = "leave";
    this.away = 0;
    if (this.awake) bar(this.lord.entity, "wild_huntsman", { on: false });
    if (why) for (const player of this.near(64)) say(player, "§7", why);
    sound(this.dimension, "entity.wild_hunt.horn", this.last, { volume: 2, pitch: 0.8 });
  }
  /** Der Jäger ist gefallen. */
  fallen(at, killer) {
    this.last = at;
    this.release();
    this.phase = "leave";
    this.away = 0;
    const players = this.near(64);
    for (const player of players) say(player, "§b", "fallen");
    sound(this.dimension, "LIGHTNING_BOLT_THUNDER", at, { volume: 3, pitch: 0.8 });
    particle(this.dimension, "soul", { ...at, y: at.y + 1.4 }, { count: 40, spread: 1, speed: 0.06 });
    emit("boss_defeated", { boss: this.lord.entity, id: LORD, players, killer, at, dimension: this.dimension });
  }
  tickLeave() {
    const all = [this.lord, ...this.riders, ...this.hounds].filter(spirit => spirit.valid && alive(spirit.entity));
    if (++this.away > 40 || !all.length) {
      for (const spirit of all) vanish(spirit.entity, { height: spirit === this.lord ? 2.9 : 1.8, width: 1.2 });
      this.riders = this.hounds = [];
      return false;
    }
    for (const spirit of all) {
      const f = facing(spirit.yaw);
      spirit.v = { x: spirit.v.x * 0.8 + f.x * 0.14, y: spirit.v.y * 0.8 + 0.08, z: spirit.v.z * 0.8 + f.z * 0.14 };
      spirit.move();
    }
    return true;
  }
  remove() {
    this.release();
    for (const spirit of [this.lord, ...this.riders, ...this.hounds]) if (spirit.valid) spirit.entity.remove();
  }
}

/** Ein Reiter oder Hund ohne Herrn, aus dem Ei gerufen: Er schwebt an seinem Platz und jagt auf eigene Faust, wer ihm nahe kommt. */
export class Stray extends Hunt {
  constructor(dimension, spirit) {
    super(dimension, spirit);
    this.adopt(spirit);
  }
  formation() {
    return { ...this.home, y: this.home.y + 0.5 + Math.sin(this.lord.age * 0.05) * 0.4 };
  }
  tick() {
    const { lord } = this;
    if (!lord.valid) return false;
    if (this.prey && (!isPrey(this.prey) || dist(this.prey.location, lord.at) > 40)) this.prey = undefined;
    if (!this.prey && lord.age % 10 === 0) this.prey = fighters().find(player => dist(player.location, lord.at) < 14 && sees(lord, player));
    if (lord.age % 5 === 0) pose(lord.entity, "gallop", Math.hypot(lord.v.x, lord.v.z) > 0.12);
    return this.hounds.length ? this.tickHound(lord, this.prey) : this.tickRider(lord, this.prey);
  }
  struck(attacker) {
    if (attacker && isPrey(attacker)) this.prey = attacker;
  }
}
