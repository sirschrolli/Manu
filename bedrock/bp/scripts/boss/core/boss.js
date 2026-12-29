// Ein Boss im Kampf: Zustand, Phasen, Ziel, Angriffe, Bewegung. Das Wesen selbst hat keinen eigenen Verstand (tools/kaw/bosses.py) – hier wird es
// jeden Tick bewegt, gedreht und zum Angriff gebracht. Angelegt wird ein Boss mit defineBoss (define.js); wie, steht in boss/README.md.
import { world } from "@minecraft/server";
import { BODIES } from "../../data/bosses.js";
import { CLIPS } from "../../data/looks.js";
import { pose, short } from "../../core/body.js";
import { ask, emit } from "../../core/bus.js";
import { alive, heal, hurt } from "../../core/combat.js";
import { fightersOf } from "../../core/credit.js";
import { late, waiting } from "../../core/lag.js";
import { read, write } from "../../core/store.js";
import { actionbar, join, t, title } from "../../core/text.js";
import { report } from "../../core/time.js";
import { clamp, dist, flat, rand, randInt } from "../../core/vec.js";
import { hideBar, showBar } from "./bar.js";
import { bossCard } from "./card.js";
import { Foes, fighter, impulse, isPlayer, middle, push } from "./foes.js";
import { Fury } from "./fury.js";
import { blast, burst, chatColor, COLORS, ring, shake, sound } from "./fx.js";
import { ALONE, HOMING } from "./home.js";
import { barOf, lifeOf } from "./mettle.js";
import { MOTION } from "./motion.js";
import { stay } from "./parting.js";
import { near, owner as ownerOf, rescale } from "./party.js";
import { reward } from "./reward.js";
import { vacate } from "./seat.js";
import { clearShots } from "./shots.js";
import { SkyWard } from "./sky.js";
import { bodyPoint, clampBox, clear, forward, onGround, wrap, yawOf } from "./space.js";
import { unveil } from "./unveil.js";

/** So viele Ticks braucht jemand, bis er auf das reagiert, was er sieht (und einen, bis er läuft); höchstens um diesen Anteil holt ein Boss langsamer aus. */
const REACT = 7, SLOWEST = 0.65;
const KEY = "kaw:boss";
/** Was die Welt selbst antut – Frost, Glut, Wasser, eine Wand –, hat in Java keinen Verursacher: Weder „Schwer“ noch die Härte steigern es, und keine Rüstung hilft. */
const WORLDLY = new Set(["freezing", "fireTick", "drowning", "flyIntoWall"]);
const lerp = (f, a, b) => a + (b - a) * clamp(f, 0, 1);
const EMPTY = { health: 100, armor: 0, toughness: 0, speed: 0.25, attack: 6, width: 1, height: 2, eye: 1.7, step: 1, follow: 32 };

/** In die große Schrift passen etwa zwanzig Zeichen: Wer „Verdantis, die Hüterin des Hains“ heißt, steht dort als „Verdantis“ (rp/texts/bosse.*.lang), der Beiname darunter. */
const BIG = new Set(["earth", "fire", "ice", "lightning", "nature", "water", "shadow", "forge", "ignara", "moth", "phasmor", "quetzara", "reef", "robber_knight", "sordin", "star", "ventor",
  "crypt_king", "cyclops", "gorrak", "minotaur", "necromancer", "troll_father"]);
const lastPart = name => /([a-z_]+?)(?:\.name)?$/.exec(name)?.[1];
const epithet = name => BIG.has(lastPart(name));
const bigName = name => t(epithet(name) ? `kaw.boss.big.${lastPart(name)}` : name);

export class Boss {
  constructor(entity, def) {
    this.entity = entity;
    this.entityId = entity.id;                              // (bleibt ihm auch, wenn er entladen und wieder geladen wird)
    this.def = def;
    this.id = def.id;
    this.name = short(entity);
    this.bar = def.bar ?? this.name;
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
    /** Nur dieses Wesen: Faktor für Leben und Schaden ({ health, damage }), und der Raum, den er nicht verlässt ({ min, max }); siehe summonBoss. */
    this.strength = this.room = undefined;
    /** Aus dem Ei, über das Spielleiter-Menü oder mit einem Befehl gerufen: Er bleibt wach, solange irgendein Spieler in der Nähe ist (home.js, `appear`). */
    this.called = false;
    this.foes = new Foes(this);
    this.attack = undefined;
    this.run = {};
    this.t = 0;
    this.carry = 0;
    this.pace = 1;
    this.slowed = 0;
    this.ready = new Map();
    this.idle = 40;
    this.modeTicks = this.lonely = this.alone = this.retarget = this.blocked = this.transition = 0;
    this.circleAngle = Math.random() * Math.PI * 2;
    this.jobs = [];
    this.lastHurt = -1000;
    this.stage = 0;
    this.shielded = false;
    this.shieldLeft = 0;
    this.scene = undefined;
    this.dazed = 0;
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
    return this.here ?? this.entity.dimension;              // (einmal je Tick gefragt, siehe think)
  }
  /** So weit um sein Heim sucht er Gegner. */
  get reach() {
    return this.def.reach ?? 40;
  }
  get valid() {
    return this.entity.isValid;
  }
  get health() {
    return (this.heart ??= this.entity.getComponent("minecraft:health"));      // (jede Frage ans Spiel kostet, und nach seinem Leben fragt er oft)
  }
  /** Anteil des Lebens, 0 bis 1 (einmal je Tick gefragt). */
  get share() {
    if (this.sharedAt === this.age) return this.shared;
    const h = this.health;
    this.sharedAt = this.age;
    return (this.shared = h ? h.currentValue / h.effectiveMax : 0);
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
  /** Schaden aller Angriffe: bis zu 70 % mehr. Der Zorn legt nur bei denen 12 % darauf, die ihren Schaden in Java aus dem Attribut lesen (`keen`: Kraken, Karkinos, der König). */
  get power() {
    const base = this.def.power ? this.def.power(this) : 1 + 0.55 * this.rage + (this.phase >= 3 ? 0.15 : 0);
    return base * (this.def.keen && this.fury?.enraged ? 1.12 : 1) * (this.strength?.damage ?? 1);
  }
  /** Tempo neuer Angriffe. */
  get tempo() {
    return this.def.tempo ? this.def.tempo(this) : 1 + 0.32 * this.rage + (this.phase >= 3 ? 0.08 : 0);
  }
  /** Laufen, Schwimmen und Fliegen: Drachen eilen mit der Wut immer mehr; alle anderen (`even`) nur im Zorn (12 % mehr Tempo, und wer läuft, legt in Java das Quadrat davon zurück). */
  get speed() {
    const angry = this.fury?.enraged ? 1.12 : 1;
    return this.def.even ? angry * angry : (1 + 0.3 * this.rage) * angry;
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
  /** Der Boden unter einem Punkt. Wer im Wasser lebt, merkt sich in `data.sea` die Höhe des Wasserspiegels – darüber geschieht alles auf dem Wasser. */
  ground(at, up, depth) {
    const spot = onGround(this.dimension, at, up ?? 6, depth ?? 40, this.home?.y ?? at.y), { sea } = this.data;
    return spot.y < sea ? { ...spot, y: sea } : spot;
  }
  /** Seine Füße – beim Schwimmen der Wasserspiegel über ihm. */
  get feet() {
    const { sea } = this.data;
    return this.pos.y < sea ? { ...this.pos, y: sea } : this.pos;
  }
  /** Hält einen Punkt im Kampfplatz. */
  inside(p, radius) {
    const c = this.arena, d = flat(p, c);
    const near = d <= radius ? p : { x: c.x + (p.x - c.x) * radius / d, y: p.y, z: c.z + (p.z - c.z) * radius / d };
    return this.room ? clampBox(this.room, near, this.body.width * 0.5 + 0.3) : near;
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
  /** Fügt Schaden zu; `cause` (Vorgabe: def.cause): Bei entityAttack zählt die Rüstung, magic geht hindurch, WORLDLY trifft in niemandes Namen. */
  hurt(target, damage, cause = this.def.cause ?? "entityAttack") {
    if (this.state === "dying" || !alive(target)) return false;         // (ein Sterbender tut niemandem mehr etwas)
    if (isPlayer(target)) this.join(target);
    const done = hurt(target, damage * this.power, WORLDLY.has(cause) ? undefined : this.entity, cause);
    if (done) this.data.hits = (this.data.hits ?? 0) + 1;
    return done;
  }
  /**
   * Trifft alle aus der Liste: `damage`, `push` [weg, hoch] von `from`, `afflict(gegner, boss)` für Brand, Gift … Mit `once` (Set) jeden nur einmal.
   */
  hit(foes, { damage = 0, push: [away, up] = [0, 0], from = this.pos, afflict, once, cause } = {}) {
    if (this.state === "dying") return 0;
    let n = 0;
    for (const e of foes) {
      if (once?.has(e.id)) continue;
      once?.add(e.id);
      if (damage) this.hurt(e, damage, cause);
      if (away || up) this.push(e, from, away, up);
      afflict?.(e, this);
      n++;
    }
    return n;
  }
  push(target, from = this.pos, strength = 1, up = 0.35) {
    push(target, from, strength, up);
  }
  /** Wirft ihn in eine Richtung (Blöcke je Tick). */
  fling(target, v) {
    impulse(target, v);
  }
  /** Nichts dringt mehr durch: `{ left: Schaden, der ihn zerbricht }` oder `{ hits: so viele Treffer }`, ohne: fort mit dem Schild. Siehe `ward` und `raise`. */
  shield(state) {
    this.shielded = !!state;
    this.shieldHits = !!state?.hits;
    if (state) this.shieldLeft = state.hits ?? state.left ?? Infinity;
  }
  /** Ein Panzer, der viel abhält (der Schutz selbst steht in `guard`): Die Leiste zeigt ihn wie einen Schild. */
  armor(on) {
    this.armored = on;
  }
  /** So viele Ticks steht er benommen da und tut nichts. */
  stun(ticks) {
    if (this.attack) this.endAttack();
    this.dazed = Math.max(this.dazed, ticks);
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
    if (!this.valid) return;
    heal(this.entity, amount, { plain: true });
  }
  /** Heilt so viele Lebenspunkte wie in Java: Dort zählen sie auf sein ganzes Leben mit Härte und Mitstreitern, höchstens 1024. Wer Anteile heilt, nimmt `heal`. */
  mend(points) {
    this.heal(points / barOf(this) * this.health.effectiveMax);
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

  /**
   * Eine Szene mitten im Kampf (Wiedergeburt, Kokon): `ticks` lang tut er nichts anderes – `tick(boss, i)`, `end(boss, ganz)` –, und jeder Treffer geht an
   * `hurt(boss, hit)`, das zurückgibt, wie viel davon durchkommt (ohne: nichts). `endScene()` bricht sie ab.
   */
  perform(scene) {
    if (this.attack) this.endAttack();
    this.scene = { i: 0, ...scene };
    if (scene.clip) this.gesture(scene.clip);
  }
  endScene(whole = false) {
    const { scene } = this;
    this.scene = undefined;
    if (!scene) return;
    this.rest();
    this.idle = 10;
    try {
      scene.end?.(this, whole);
    } catch (error) {
      report(`Boss ${this.name}: Ende der Szene`, error);
    }
  }
  plays() {
    const { scene } = this;
    this.stop();
    try {
      scene.tick?.(this, scene.i);
    } catch (error) {
      report(`Boss ${this.name}: Szene`, error);
    }
    if (this.scene === scene && ++scene.i >= scene.ticks) this.endScene(true);
  }

  // ------------------------------------------------------------------------------------------------------------ Gesten
  /** Spielt eine Geste (in der Luft die Luftfassung) im Tempo des Angriffs, bis `rest()` oder zur nächsten. `def.clips`: leiht sie sich von diesem Wesen. */
  gesture(clip, tempo = 1) {
    const from = this.def.clips ?? this.name, clips = CLIPS[from] ?? {};
    const name = this.flying && clips[`${clip}_air`] ? `${clip}_air` : clip;
    if (!clips[name]) return;
    this.act = (this.act + 2) % 64;
    this.entity.setProperty("kingdomsatwar:act", this.act);
    this.entity.setProperty("kingdomsatwar:tempo", clamp(tempo, 0.5, 2));
    this.entity.playAnimation(`animation.kaw.${from}.${name}`, { controller: "kaw_act", blendOutTime: 0.2, stopExpression: `query.property('kingdomsatwar:act') == ${this.act + 1}` });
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

  // ------------------------------------------------------------------------------------------------------------ Zustände
  setState(state) {
    // gerufen, und es ist noch jemand da: Er legt sich nicht schlafen, sondern wartet wach an seinem Platz
    if (state === "slumber" && this.awaited) state = "fight";
    this.state = state;
    this.stateTicks = 0;
    this.dirty = true;
  }

  /** Lässt ihn erwachen: Leiste, Titel, Beben – und seine eigene Erweckung (def.awaken). */
  awaken(home = this.home ?? this.pos) {
    this.home = { x: home.x, y: home.y, z: home.z };
    this.setState("awakening");
    this.alone = 0;
    const near = this.players(this.reach * 1.4).filter(fighter);
    this.tough = this.hardness();
    // Drachen, Erzmagier und Schrolli zählen beim Erwachen, wie viele sich ihnen stellen; alle anderen wachsen mit jedem, der wirklich mitkämpft (`join`) –
    // ebenso jeder gerufene: Da steht oft nur einer im Kreativmodus dabei, und die Gegner kommen erst danach
    rescale(this, true, this.counts ? near.length : this.members.size);
    this.health.resetToMaxValue();
    const code = chatColor(this.color);
    for (const player of this.players(110)) {
      title(player, join(code, this.data.name ?? bigName(this.def.name)), this.def.title || epithet(this.def.name) ? join("§7", t(this.def.title ?? this.def.name)) : undefined, { fadeIn: 20, stay: 70, fadeOut: 30, draw: bossCard(this.bar) });
    }
    showBar(this);
    emit("boss_started", { boss: this.entity, id: this.id, players: near, home: this.home, lair: this.lair, music: this.def.music });
    this.call("awaken", "start");
    if (!this.def.awaken?.ticks) this.begin();
    else unveil(this, near);
  }
  /** Zählt er seine Gegner nur einmal, beim Erwachen? */
  get counts() {
    return this.def.party === "awaken" && !this.called;
  }
  hardness() {
    const byDifficulty = this.def.difficulty;
    return byDifficulty ? byDifficulty[world.getDifficulty()] ?? 1 : 1;
  }
  begin() {
    this.rest();
    if (this.state === "awakening") this.health.resetToMaxValue();
    this.setState("fight");
    this.idle = 20;
    this.modeTicks = 0;
    this.call("awaken", "end");
    if (this.mode === "ghost") this.setMode(this.still);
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
    this.here = this.entity.dimension;
    if (this.state !== "sleep") this.life = this.health?.currentValue;      // (so viel hatte er zuletzt: Bei ungeheuren Treffern weiß es das Spiel selbst nicht mehr, core/damage.js)
    this.works();
    if (this.age % 10 === 0 && this.home && (this.fighting ? !this.scene && this.transition <= 0 : this.state === "returning") && this.astray) this.comeBack();      // (home.js)
    switch (this.state) {
      case "sleep": this.sleeps(); break;
      case "awakening":
        this.call("awaken", "tick", this.stateTicks);
        if (this.gone || this.state !== "awakening") break;
        if (this.stateTicks >= (this.def.awaken?.ticks ?? 0)) this.begin();
        // dabei füllt sich seine Leiste
        else if (this.stateTicks % 4 === 0) this.health.setCurrentValue(Math.max(1, this.health.effectiveMax * this.stateTicks / this.def.awaken.ticks));
        break;
      case "fight": this.fights(); break;
      case "returning": this.returns(); break;
      case "slumber":
        this.stop();
        if (this.stateTicks === 1) this.gesture("state_slumber");
        this.call("slumber", "tick", this.stateTicks);
        if (this.stateTicks >= (this.def.slumber?.ticks ?? 60)) this.slumbers();
        break;
      case "dying":
        this.dies();
        break;
    }
    if (this.gone) return false;                            // (verschwinden kann er bis zum nächsten Tick nur durch sich selbst: `leave`)
    try {
      this.def.tick?.(this);
    } catch (error) {
      report(`Boss ${this.name}.tick`, error);
    }
    if (this.gone) return false;
    if (this.state !== "sleep") {
      if (this.state !== "dying") {
        this.fury?.tick();
        this.sky?.tick();
      }
      this.move();
      if (this.age % 3 === 0 && !this.scene) this.makeRoom();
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
    const wake = this.def.wake, { home, pos } = this;
    // (fließendes Wasser trüge ihn fort: In der Zerbrochenen Welt stürzt es von den Weltensplittern mitunter genau auf den Uhrturm, und der Stundenwächter läge irgendwann unten im Nichts)
    if (home && this.still === "ground" && flat(pos, home) > 0.05 && this.entity.isInWater) this.entity.teleport({ x: home.x, y: pos.y, z: home.z });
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
    if (this.state !== "sleep" || this.busy || !this.valid) return;
    if (this.def.wake?.run) return void this.def.wake.run(this, player);
    this.awaken();
    this.target = player;
  }

  // ------------------------------------------------------------------------------------------------------------ Kampf
  fights() {
    if (this.scene) return this.plays();
    this.phases();
    this.modeTicks++;
    if (this.transition > 0) return this.transits();
    this.call("hazards", "tick");
    if (--this.retarget <= 0 || !(this.age % 4 ? this.target?.isValid : this.goodTarget(this.target))) {      // (die vielen Fragen an das Ziel nur alle vier Ticks)
      this.target = this.pickTarget();
      this.retarget = 60 + randInt(0, 60);
    }
    const target = this.target;
    if (!target) {
      this.alone++;
      if (this.attack) this.endAttack();
      this.lonely = this.awaited ? 0 : this.lonely + 1;
      if (this.lonely > (this.called ? ALONE : this.def.patience ?? 200)) return this.giveUp();
      if (this.def.linger) this.def.linger(this);
      else if (this.flying && this.home) this.circle(this.home, 22, this.def.flies?.height ?? 18, 0.5);
      else {
        this.stop();
        if (this.called) this.regard();
      }
      return;
    }
    this.lonely = this.alone = 0;
    // An der Leine: Drachen brechen den Kampf ab und fliegen heim, alle anderen stehen gleich wieder an ihrem Platz (in Java verlieren sie dort nur ihr Ziel, bis sie zurück sind)
    if (this.home && this.def.leash && flat(this.pos, this.home) > this.def.leash) return this.def.even ? this.comeBack() : this.giveUp();
    if (this.dazed > 0) {
      this.dazed--;
      this.stop();
      if (this.dazed % 10 === 0) ring(this.dimension, "star", this.point(0, this.body.height + 0.3, 0), 0.8, { n: 6, spin: 240, ticks: 10, size: 0.22, color: 0xffe08a });
      return;
    }
    const at = target.location;
    this.lookAt(target, at);
    if (this.attack) {
      const attack = this.attack;
      if (this.t < (attack.turn ?? 0)) this.turnTo(at, attack.turnRate ?? 6);
      this.carry += this.pace;
      while (this.carry >= 1 && this.attack === attack) {
        this.carry -= 1;
        this.stepAttack(attack, target);
      }
      if (this.attack === attack && attack.holds !== false) this.stop();
      return;
    }
    if (this.def.move) this.def.move(this, target);
    else this.moves(at);
    if (--this.idle <= 0) this.choose(target);
  }

  /** So bewegt er sich zwischen den Angriffen, wenn def.move nichts anderes sagt. */
  moves(at) {
    if (this.flying) return this.circle(at, this.def.flies?.radius ?? 26, this.def.flies?.height ?? 18, this.def.flies?.speed ?? 0.65);
    const d = flat(at, this.pos);
    const value = v => (typeof v === "function" ? v(this, d) : v);
    this.chase(at, { stopAt: Math.max(value(this.def.stopAt) ?? 1.2 + this.body.width * 0.5, this.berth && this.berth + 0.3), speed: value(this.def.stride) ?? 2.16 * this.body.speed * this.body.speed, turnRate: this.def.turnRate ?? 9 });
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
    emit("boss_phase", { boss: this.entity, id: this.id, lair: this.lair, phase });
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
    if (!this.foes.is(target) || target.dimension.id !== this.dimension.id) return false;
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
    const { flies, attacks, even } = this.def;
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
      if (w > 0 && !even && (attack.phase ?? 1) > 1) w *= 1 + this.rage;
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

  /**
   * Um so viele Ticks holt er langsamer aus (samt Bewegung und Zeichen am Boden): Was sich nur durch seine Bewegung ankündigt – ein Biss, ein Stoß (`lands`: in diesem Tick
   * trifft es zum ersten Mal) –, träfe über einen Realm sonst, bevor hier überhaupt eine Taste ankommen kann. Sie braucht den Weg des Ziels und die Zeit, bis es sie drückt.
   * Wer lange genug vorher sieht, was kommt, und im eigenen Spiel jeder, bekommt es so schnell wie in Java. (Beim Treffer zählt es als gewartet, siehe `ahead` in core/lag.js.)
   */
  slower({ lands }, target) {
    const far = lands ? late(target) : 0;
    return far && clamp(far + REACT - lands / this.pace, 0, Math.min(far, lands / this.pace * SLOWEST));
  }
  startAttack(attack, target = this.target) {
    if (this.attack) this.endAttack();
    this.attack = attack;
    this.lastAttack = attack.name;
    this.run = {};
    this.t = 0;
    this.carry = 0;
    this.pace = attack.steady ? 1 : this.tempo;
    this.slowed = this.slower(attack, target);
    if (this.slowed) this.pace = attack.lands / (attack.lands / this.pace + this.slowed);
    this.data.lunge = attack.lunge ?? 0;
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
      waiting(this.slowed, () => {
        attack.at?.[this.t]?.(this, target, this.run);
        if (this.attack === attack) attack.tick?.(this, target, this.t, this.run);
      });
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
    this.data.lunge = 0;
    this.rest();
    try {
      attack.stop?.(this, this.run);
    } catch (error) {
      report(`Boss ${this.name}: Ende von ${attack.name}`, error);
    }
    const { even, recharge } = this.def, rage = even ? 0 : this.rage;      // (nur bei Drachen werden Pausen und Abklingzeiten mit der Wut immer kürzer)
    const rest = typeof attack.cooldown === "function" ? attack.cooldown(this) : attack.cooldown ?? 60;
    this.ready.set(attack.name, this.age + Math.round(rest * (1 - 0.5 * rage) * (recharge?.(this) ?? 1)));
    const { pause } = this.def, [low, high] = (typeof pause === "function" ? pause(this) : pause) ?? [16, 30];
    this.idle = Math.round(lerp(rage, low, low * 0.2) + rand(0, lerp(rage, high - low, (high - low) * 0.35)));
    const chain = even || this.def.chain === false ? 0 : this.phase >= 3 ? 0.45 : this.phase === 2 ? 0.2 : 0;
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

  // ------------------------------------------------------------------------------------------------------------ Mitstreiter
  join(player, quiet = false) {
    if (this.members.has(player.id) || !isPlayer(player) || !fighter(player)) return;           // (auch Drachen und Soldaten werden gefangen)
    this.members.set(player.id, player.name);
    this.dirty = true;
    if (!this.counts && this.state !== "dying") rescale(this, quiet);
  }

  // ------------------------------------------------------------------------------------------------------------ Tod
  /** Der letzte Treffer: Er stirbt nicht sofort, sondern spielt seinen Tod aus. */
  collapse(killer) {
    if (this.state === "dying") return;
    if (this.def.refuseDeath?.(this, killer) || ask("boss_dies", { boss: this }, false)) return;      // (ein Fluch des Dungeons lässt den Wächter noch einmal aufstehen)
    if (this.attack) this.endAttack();
    this.scene = undefined;
    this.fury?.stop();
    this.killer = killer;
    this.setState("dying");
    this.vel = { x: 0, y: 0, z: 0 };
    if (this.mode === "air" || this.mode === "ghost") this.setMode(this.still);
    this.health.setCurrentValue(1);
    hideBar(this, { fallen: true });
    const victor = ownerOf(killer);
    this.fell = !victor ? undefined : victor.id === killer.id ? "player" : "follower";      // (wer ihn fällte: davon hängt die Heldenerfahrung aller ab)
    this.slayer = victor?.id;
    if (victor) this.join(victor, true);                                 // (fiel er gleich beim ersten Treffer, stünde der Sieger noch nicht auf der Liste)
    // Wer mitgekämpft hat und jetzt noch steht, hat gewonnen – auch wenn er noch stirbt oder heimreist, ehe die Beute fällt (wer nur zusah, geht wie in Java leer aus)
    this.victors = new Set(near(this).map(player => player.id));
    this.fighters = new Set(fightersOf(this.entity).map(player => player.id));      // (wer ihn selbst traf: Ihm zählt er ganz, gleich wer ihn fällte)
    stay(this);
    clearShots(this);
    this.shake(90, 0.9, 60);
    this.gesture("death");
    this.def.onFall?.(this, killer);
  }
  dies() {
    const ticks = this.def.death?.ticks ?? 20;
    if (this.mode === "ground") this.stop();
    this.call("death", "tick", this.stateTicks);
    if (this.stateTicks % 10 === 0) this.dirty = true;                   // (hält der Server gerade jetzt an, stirbt er danach dort weiter: Was dabei herabfällt, fiele sonst zweimal)
    if (this.valid && this.stateTicks >= ticks) this.finish();
  }
  finish() {
    this.dismiss();
    this.killer ??= this.known(this.slayer);                             // (inzwischen aus dem Speicher geladen: Dann weiß er es nur noch der Kennung nach)
    const players = reward(this);
    this.call("death", "end", players);
    emit("boss_defeated", { boss: this.entity, id: this.id, life: barOf(this), players, killer: this.killer, home: this.home, lair: this.lair, at: this.pos, dimension: this.dimension, music: this.def.music });
    this.shake(90, 0.6, 20);
    this.leave();
  }
  /** Verschwindet aus der Welt (ohne Beute). */
  leave() {
    hideBar(this);
    this.fury?.stop();
    this.dismiss();
    this.gone = true;
    vacate(this);
    if (this.valid) this.entity.remove();
  }

  // ------------------------------------------------------------------------------------------------------------ Merken
  save() {
    if (!this.valid) return;
    this.dirty = false;
    const dying = this.state === "dying";
    write(this.entity, KEY, { state: this.state, ticks: dying ? this.stateTicks : 0, mode: this.mode, phase: this.phase, last: this.lastStand, home: this.home, lair: this.lair,
      tough: Math.round(this.tough * 1e4) / 1e4, hard: 1, members: [...this.members], keep: this.data.keep, strength: this.strength, room: this.room, called: this.called || undefined,
      minions: this.minions.size ? [...this.minions] : undefined, won: dying ? { by: this.slayer, as: this.fell, all: [...(this.victors ?? [])], own: [...(this.fighters ?? [])] } : undefined });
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
    this.strength = saved.strength;
    // ein Kampf aus der Zeit, ehe die Härte galt: Was ihm an Zähigkeit fehlt, kommt dazu (der Anteil seines Lebens und die Mitstreiter bleiben)
    if (!saved.hard && saved.state !== "sleep") this.tough += lifeOf(this, 0) / this.health.effectiveMax;
    this.room = saved.room;
    this.called = !!saved.called;
    this.minions = new Set(saved.minions ?? []);
    const awake = saved.state !== "sleep";
    this.setState(saved.state === "dying" ? "dying" : awake ? (saved.state === "returning" ? "returning" : "fight") : "sleep");
    if (saved.state === "dying") {
      this.stateTicks = saved.ticks ?? 0;
      const { by, as, all, own } = saved.won ?? {};
      [this.slayer, this.fell, this.victors, this.fighters] = [by, as, all && new Set(all), own && new Set(own)];
    }
    this.setMode(saved.mode === "air" || saved.mode === "water" ? saved.mode : "ground");
    if (saved.state === "awakening") this.health.resetToMaxValue();
    if (awake && saved.state !== "dying") {
      showBar(this);
      this.fury?.resume();
    } else hideBar(this);
    this.def.onLoad?.(this);
    return true;
  }
}

for (const part of [MOTION, HOMING]) Object.defineProperties(Boss.prototype, Object.getOwnPropertyDescriptors(part));

/** Druckwelle und Gebrüll beim Phasenwechsel, wie bei allen Drachen (für def.transition). */
export function uproar({ sprite, afflict, clip = "roar" } = {}) {
  return {
    ticks: 44, clip,
    tick(boss, tick, phase) {
      if (tick !== 12) return;
      const { feet } = boss, radius = phase >= 3 ? 14 : 11;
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

