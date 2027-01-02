// Der Kampf eines Monsters: Es wartet, bis eine seiner Künste passt, kündigt sie an, führt sie aus und erholt sich (Java: entity/combat/Fight).
// Jedes Monster hat ein Temperament und genau eine besondere Kunst seiner Familie; beides wird beim ersten Erscheinen ausgewürfelt und am Wesen
// gespeichert. Besondere Wesen (beasts/) bringen dazu eigene Künste mit. Gedacht wird nur alle paar Ticks und nur in der Nähe von Spielern;
// jeden Tick laufen nur die Künste, die gerade ausgeführt werden.
import { system, world } from "@minecraft/server";
import { ARCHERS, ARMED, FAMILIES, MEMBERS, MOVES, ODD, RULES, STEADY, TEMPERS } from "../data/combat.js";
import { hasPose, play, pose } from "../core/body.js";
import { alive, fallen, health } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { kind } from "../core/kinds.js";
import { late, waiting } from "../core/lag.js";
import { read, write } from "../core/store.js";
import { every, guard, later, report } from "../core/time.js";
import { clamp, dist, facing, pick, randInt, yawTo } from "../core/vec.js";
import { foeOf, forget, isEnemy, nearestDistance, sees, valid } from "./foes.js";
import { dust, javaName, snd, sparks, voice } from "./fx.js";
import { toughen } from "./hardness.js";
import { halt } from "./beasts/lib.js";
import { forgetPace, keepPace, ownPace, pace, renewPace } from "./pace.js";
import { isArtArrow } from "./shots.js";
import { deal, dealing, height, knock, might, propel, touch, victims } from "./strike.js";

/** Eigenschaft am Wesen: sein Temperament und seine Kunst (die trägt jedes Monster) */
export const STYLE = "kaw:style";
const THINK = 6;
const NEAR = 52;
/** Kennung -> Kampf aller geladenen Monster, die schon einmal gedacht haben. */
export const fights = new Map();
/** Kämpfe, in denen gerade eine Kunst läuft. */
const active = new Set();
/** Kunst (Name wie in MoveKind) -> ihr Ablauf; die Zahlen dazu stehen in data/combat.js. Gefüllt von moves/*.js. */
export const ARTS = {};
/** Kennung -> eigene Künste und Eigenheiten eines besonderen Wesens. Gefüllt von beasts/*.js. */
const beasts = new Map();

const turn = angle => ((angle % 360) + 540) % 360 - 180;
const per = (table, family) => (typeof table === "object" && !Array.isArray(table) ? table[family] ?? table[""] : table);

/** Meldet Abläufe zu den Künsten der Java-Mod an: `arts({ LUNGE: { begin, warn, act, end } })`. */
export function arts(entries) {
  for (const [name, steps] of Object.entries(entries)) {
    if (!MOVES[name]) report("Kunst", `${name} gibt es in der Java-Mod nicht`);
    else ARTS[name] = { name, ...MOVES[name], ...steps };
  }
}

/**
 * Meldet ein besonderes Wesen an: `beast("kingdomsatwar:werewolf", { arts: { pounce: {…} }, think(f, foe), hurt(f, hit), struck(f, victim) })`.
 * Eigene Künste haben dieselben Felder wie die der Familien (windup, recover, cooldown, reach, ground, sight …), dazu `clip` (Geste) und
 * `first` (Wartezeit nach dem Erscheinen). Sie warten nur auf ihre eigene Abklingzeit. `foe(f)` sucht sein Ziel selbst aus (für Wesen, die nicht
 * auf Spieler losgehen), `might` ist sein Hieb (für Friedliche, die nicht in der Liste der Feinde stehen), `flies`: Es schwebt und muss bei Künsten,
 * die es festhalten, auch in der Luft stehen bleiben. `instead(f, victim)`: Gibt es wahr zurück, unterbleibt der gewöhnliche Hieb (noch vor dem Schaden:
 * hier nichts verändern, nur mit `soon` etwas beginnen). `passing`: Haltungen, die ihm nur eine Kunst oder ein Augenblick gibt – frisch geladen hat es keine davon.
 * `haste`: So viel von dem, was Temperament und Raserei an seinem Tempo ändern, gilt für es (Zombies bleiben langsam: die Hälfte).
 */
export function beast(ids, definition) {
  for (const id of [ids].flat()) {
    beasts.set(id, definition);
    for (const [name, art] of Object.entries(definition.arts ?? {})) definition.arts[name] = { name, control: true, root: true, windup: 10, recover: 0, cooldown: [100, 0], reach: [0, 999], ...art, own: true };
    if (!MEMBERS[id]) enlist(id);
  }
}

// ------------------------------------------------------------------------------------------- Kampfstil
function rollStyle(family, ranged) {
  let r = randInt(1, Object.values(TEMPERS).reduce((sum, [weight]) => sum + weight, 0));
  let temper = "UNGESTUEM";
  for (const [name, [weight]] of Object.entries(TEMPERS)) {
    r -= weight;
    if (r <= 0) {
      temper = name;
      break;
    }
  }
  const { pool = [], ranged: far } = FAMILIES[family] ?? {};
  const choice = ranged && far ? far : pool;
  return { temper, move: choice.length ? pick(choice) : null, tempo: Math.round((0.82 + Math.random() * 0.4) * 100) / 100 };
}

/** Trägt es Bogen oder Armbrust? (Bei Wesen von Minecraft gibt nur der Selektor Auskunft.) */
function armedFromAfar(mob, family) {
  if (ARCHERS.includes(family) || mob.typeId === "kingdomsatwar:bandit_archer") return true;
  if (!FAMILIES[family]?.ranged) return false;
  try {
    return ["crossbow", "bow"].some(item => mob.runCommand(`testfor @s[hasitem={item=minecraft:${item},location=slot.weapon.mainhand}]`).successCount > 0);
  } catch {
    return false;
  }
}

/** Kleine Schleime haben nichts Besonderes. */
const big = mob => !/slime|magma_cube/.test(mob.typeId) || (mob.getComponent("minecraft:variant")?.value ?? 1) >= 2;

export class Fight {
  constructor(mob) {
    this.mob = mob;
    this.id = mob.id;
    this.familyName = MEMBERS[mob.typeId];
    this.family = FAMILIES[this.familyName] ?? { color: 0x8a8a8a, kind: "MELEE", pool: [], own: true };
    this.beast = beasts.get(mob.typeId) ?? {};
    this.color = this.beast.color ?? this.family.color;
    this.overlay = this.family.kind === "OVERLAY";
    this.phase = "idle";
    this.t = 0;
    this.next = {};
    this.power = 1;
    this.frenzied = false;
    this.dodgeAt = 0;
    this.data = {};
    const now = system.currentTick;
    this.global = now + RULES.FIRST_DELAY;
    for (const art of Object.values(this.beast.arts ?? {})) this.next[art.name] = now + (typeof art.first === "function" ? art.first(this) : art.first ?? 0);
    let style = read(mob, STYLE, undefined);
    const fresh = !style;
    if (fresh) {
      style = this.familyName && big(mob) ? rollStyle(this.familyName, armedFromAfar(mob, this.familyName)) : { temper: null, move: null, tempo: 1 };
      write(mob, STYLE, style);
      ownPace(mob);
    }
    this.setStyle(style);
    if (fresh) toughen(mob, style.temper === "ANFUEHRER" ? 1.15 : 1);              // (in Java addiert: das Doppelte und noch drei Zehntel)
    else this.recover();
    this.beast.start?.(this, fresh);
  }

  /** Eben geladen: Endete die Welt mitten in einer Kunst, ist es gespeichert, wie es da gerade stand – festgehalten, mit gesenktem Kopf, im Panzer –, und die Kunst, die es wieder freigäbe, gibt es
   *  nicht mehr. */
  recover() {
    renewPace(this.mob);
    for (const name of this.beast.passing ?? []) if (hasPose(this.mob, name)) pose(this.mob, name, false);
  }

  setStyle(style) {
    this.style = style;
    this.steady = STEADY.includes(this.mob.typeId);
    pace(this.mob, "Temperament", this.steady ? 1 : 1 + ({ UNGESTUEM: 0.15, LAUERND: 0.06, ZAEH: -0.08 }[style.temper] ?? 0) * (this.beast.haste ?? 1));
    this.power = style.temper === "ANFUEHRER" ? 1.15 : 1;
  }

  /** Faktor auf alle Wartezeiten der Künste seiner Familie. */
  get tempo() {
    return this.style.tempo * (TEMPERS[this.style.temper]?.[1] ?? 1) * (this.frenzied ? 0.6 : 1);
  }

  get dimension() {
    return this.mob.dimension;
  }

  get controlled() {
    return !!this.art?.control && !(this.overlay && !this.art.own);
  }

  /** Hält gerade eine Kunst seine Bewegung und seinen Hieb fest? */
  get busy() {
    return this.phase !== "idle" && this.controlled;
  }

  /** Waagerechte Richtung, die das Wesen bei dieser Kunst einhält. */
  get forward() {
    return facing(this.yaw);
  }

  get distance() {
    return this.target?.isValid ? dist(this.mob.location, this.target.location) : Infinity;
  }

  distanceTo(entity) {
    return dist(this.mob.location, entity.location);
  }

  /** Richtung (Grad), die von jemandem wegführt. */
  yawFrom(entity) {
    return yawTo(entity.location, this.mob.location);
  }

  get now() {
    return system.currentTick;
  }

  /** Schaden seines gewöhnlichen Hiebs (vor Härte). */
  get might() {
    return this.beast.might ?? might(this.mob);
  }

  // ----------------------------------------------------------------------------------------- Denken (alle paar Ticks)
  think() {
    const { mob } = this;
    const near = nearestDistance(mob);
    if (near > NEAR) {
      this.lastFoe = undefined;
      return;
    }
    keepPace(mob);
    const now = system.currentTick;
    if (this.frenzied && now % 12 < THINK) dust(this.dimension, { ...mob.location, y: mob.location.y + height(mob) * 0.7 }, 0xd01010, { count: 3, wide: 0.35, high: 0.3, size: 1.2 });
    if (this.phase !== "idle") return;
    const foe = this.beast.foe ? this.beast.foe(this) : foeOf(mob, this.range, { sure: this.beast.sure });
    if (foe?.id !== this.lastFoe) {
      this.lastFoe = foe?.id;
      this.since = now;
    }
    this.foe = foe;
    if (this.beast.think?.(this, foe, near) === false || this.phase !== "idle" || !foe) return;
    this.choose(foe, now);
  }

  get range() {
    return this.beast.range ?? (this.familyName === "QUALLE" ? 48 : 32);
  }

  choose(foe, now) {
    this.target = foe;
    const far = this.distance;
    for (const art of Object.values(this.beast.arts ?? {})) {
      if (now >= this.next[art.name] && this.able(art, far)) return this.start(art, foe);
    }
    const art = ARTS[this.style.move];
    if (!art || now < this.global || now < (this.next[art.name] ?? 0) || now - this.since < RULES.FIRST_DELAY) return undefined;
    if (this.beast.busy?.(this) || !this.able(art, far) || this.mob.getComponent("minecraft:riding")) return void (this.global = now + 6);
    return this.start(art, foe);
  }

  /** Wartet eine andere seiner eigenen Künste darauf, dass diese (ein Umkreisen, ein Treiben) endet? */
  get waiting() {
    const far = this.distance, now = system.currentTick;
    return Object.values(this.beast.arts ?? {}).some(art => art !== this.art && now >= this.next[art.name] && this.able(art, far));
  }

  /** Passt die Kunst jetzt (Abstand, Boden, Sicht, Höhe)? */
  able(art, far) {
    const { mob, target } = this;
    const [from, to] = per(art.reach, this.familyName);
    if (far < from || far > to || (art.ground && !mob.isOnGround)) return false;
    if (art.level && Math.abs(target.location.y - mob.location.y) >= art.level) return false;
    if (art.big && !big(mob)) return false;
    if (art.calm && this.lit && system.currentTick - this.litAt < 40) return false;      // die Lunte brennt schon
    if (art.ready && !art.ready(this, far)) return false;
    return !art.sight || sees(mob, target);
  }

  // ----------------------------------------------------------------------------------------- Ablauf
  /** Beginnt eine Kunst (auch erzwungen, etwa in Proben). */
  start(art, target) {
    if (this.phase !== "idle") this.stop(true);
    Object.assign(this, { art, target, t: 0, n: 0, d: 0, a: undefined, b: undefined, held: undefined, parried: false, taken: 0, phase: "windup" });
    this.hit = new Set();
    this.was = undefined;
    const at = this.mob.location;
    this.windup = Math.max(1, typeof art.windup === "function" ? art.windup(this) : per(art.windup, this.familyName));
    // Der Schlag gilt erst, wenn sein Ziel ihn bei sich sieht: Über einen Realm träfe er sonst auch den, der auf seinem Bild rechtzeitig fort war. Im eigenen Spiel ist
    // das sofort. (Was wie der Fluchkreis eine Sekunde lang am Boden glüht und das Monster nicht festhält, wartet nicht; und was ohne Ausholen beginnt – kreisen, reiten,
    // zupacken –, kündigt nichts an: Dort stünde es nur jedes Mal kurz still.)
    this.late = this.windup > 1 && (art.control || art.own) ? late(target) : 0;
    this.yaw = target?.isValid ? yawTo(at, target.location) : this.mob.getRotation().y;
    if (this.controlled && art.root) {
      pace(this.mob, "Kunst", 0);
      if (this.beast.flies) halt(this.mob);
    }
    active.add(this);
    this.step("begin");
    if (art.clip) play(this.mob, art.clip, { quiet: true });              // (ihren Laut spielt die Kunst selbst, wenn es so weit ist)
    else if (art.pose && art.pose !== "NONE") this.pose(art.name.toLowerCase());
    return this;
  }

  step(name, ...args) {
    try {
      return this.art[name]?.(this, ...args);
    } catch (error) {
      report(`${this.mob.typeId}, Kunst ${this.art.name}.${name}`, error);
      return false;
    }
  }

  pose(name) {
    const who = javaName(this.mob);
    const id = name === "none" ? "animation.kaw.combat.none" : ARMED.includes(who) ? `animation.kaw.${who}.c_${name}` : `animation.kaw.combat.${name}_${this.windup}${ODD.includes(who) ? `_${who}` : ""}`;
    this.mob.playAnimation(id, { blendOutTime: 0.2, controller: "kaw_combat" });
  }

  tick() {
    const { mob, art, target } = this;
    if (!mob.isValid || !alive(mob)) return this.stop(true);
    // Ein Enderman, der sich mitten in der Kunst von selbst entrückt, bricht sie ab
    if (this.was && dist(this.was, mob.location) > 6) return this.stop(true);
    // Sein Ziel ist verschwunden (gestorben und fort, aus dem Spiel gegangen, in einer anderen Welt): Die Kunst bricht ab
    if (target && (!target.isValid || target.dimension.id !== mob.dimension.id)) return this.stop(true);
    if (this.beast.flies && art.root && this.controlled) mob.clearVelocity();
    if (this.phase === "windup") {
      if (target && !valid(target)) return this.stop(true);
      this.face(art.lock === undefined || this.t < this.windup - art.lock);
      if (this.step("warn", this.t) === "stop") return this.stop(true);
      if (++this.t >= this.windup + this.late) [this.phase, this.t] = ["act", 0];
    } else if (this.phase === "act") {
      const go = waiting(this.late, () => this.step("act", this.t++));
      if (!go || this.t > (art.longest ?? 200)) {
        const rest = typeof art.recover === "function" ? art.recover(this) : art.recover;
        this.rest = Array.isArray(rest) ? rest[this.n ? 1 : 0] : rest;
        [this.phase, this.t] = ["recover", 0];
      }
    } else if (++this.t >= this.rest) this.stop(false);
    this.was = mob.isValid ? mob.location : undefined;
    return undefined;
  }

  stop(aborted) {
    const { art, mob } = this;
    if (this.phase === "idle" || !art) return;
    if (mob.isValid) {
      this.step("end", aborted);
      pace(mob, "Kunst");
      if (art.pose && art.pose !== "NONE") this.pose("none");
    }
    active.delete(this);
    this.phase = "idle";
    this.art = this.target = this.held = undefined;
    const now = system.currentTick;
    const [base, more] = art.cooldown;
    const wait = (base + Math.random() * more) * (art.own ? 1 : this.tempo) * (aborted ? 0.25 : 1);
    this.next[art.name] = now + Math.round(wait);
    if (!art.own) this.global = now + Math.round((aborted ? 20 : 46 + Math.random() * 44) * this.tempo);
  }

  /** Dreht das Wesen zum Ziel oder hält es in der Richtung, die feststeht (sein Kopf folgt dem Ziel sonst um 30 Grad je Tick). */
  face(track) {
    const { mob, target } = this;
    if (!this.controlled || !mob.isValid) return;
    const goal = target?.isValid ? yawTo(mob.location, target.location) : this.yaw;
    if (track) {
      this.yaw = goal;
      const now = mob.getRotation().y;
      mob.setRotation({ x: 0, y: now + clamp(turn(goal - now), -24, 24) });
    } else mob.setRotation({ x: 0, y: this.yaw - clamp(turn(goal - this.yaw), -30, 30) });
  }

  /** Dreht die feste Richtung höchstens `step` Grad weiter zum Ziel (lenkt einen Ansturm). */
  steer(step) {
    if (this.target?.isValid) this.yaw += clamp(turn(yawTo(this.mob.location, this.target.location) - this.yaw), -step, step);
  }

  // ----------------------------------------------------------------------------------------- Werkzeuge der Künste
  /** Hieb mit dem eigenen Angriff: `[Stärke, Stoß, Ersatzschaden]`, dazu was der Hieb dieser Art sonst noch anrichtet. */
  strike(victim, [factor, shove = 0, fallback = 3] = this.art?.strike ?? [1]) {
    const base = this.might;
    const hurt = deal(this.mob, victim, (base > 0 ? base : fallback) * factor);
    if (hurt) {
      touch(this.mob, victim);
      if (shove > 0) this.knock(victim, shove);
    }
    return hurt;
  }

  /** Schaden mit fester Zahl (Zauber, Feuer): Temperament und Raserei ändern ihn nicht. */
  burn(victim, amount, options) {
    this.flat = true;
    try {
      return deal(this.mob, victim, amount, options);
    } finally {
      this.flat = false;
    }
  }

  knock(victim, power, lift = 0) {
    knock(this.mob.location, victim, power, lift, this.forward);
  }

  victims(at, radius) {
    return victims(this.mob, at, radius, this.target);
  }

  /** Alle, deren Füße höchstens `radius` Blöcke von `at` entfernt sind (wie `distanceTo` in Java). */
  within(at, radius) {
    return this.victims(at, radius).filter(victim => dist(victim.location, at) <= radius);
  }

  /** Steht jemand höchstens `degrees` Grad neben der Blickrichtung? */
  inFront(victim, degrees) {
    const at = this.mob.location, to = victim.location;
    if (Math.hypot(to.x - at.x, to.z - at.z) < 0.8) return true;
    return Math.abs(turn(yawTo(at, to) - this.yaw)) <= degrees;
  }

  /** Punkt neben dem Wesen: `side` Grad nach rechts von der Blickrichtung, `reach` vor dem Leib, `share` seiner Höhe. */
  beside(side, reach, share) {
    const way = facing(this.yaw + side), at = this.mob.location;
    const far = (this.half ??= this.mob.getAABB().extent.x) + reach;
    return { x: at.x + way.x * far, y: at.y + (this.tall ??= height(this.mob)) * share, z: at.z + way.z * far };
  }

  /** Springt in seine Richtung ab. Manche Wesen hüpfen von selbst und nähmen den Schwung gleich wieder fort: Dann noch einmal. */
  leapTo(speed, up) {
    const way = this.forward, { mob } = this;
    propel(mob, way.x * speed, up, way.z * speed);
    for (const ticks of [1, 2]) {
      later(ticks, () => {
        if (!mob.isValid || this.phase !== "act") return;
        const v = mob.getVelocity();
        if (v.x * way.x + v.z * way.z < speed * 0.25) propel(mob, way.x * speed, Math.max(v.y, up - 0.1 * ticks), way.z * speed);
      }, "Absprung");
    }
  }

  /** Läuft geradeaus: so viele Blöcke in diesem Tick; sagt, ob es gegen etwas stößt. */
  run(speed) {
    // (wer in der Luft ist, muss dabei fallen: Der neue Schwung löschte sonst die Schwere)
    const at = this.mob.location, way = this.forward, fall = this.mob.isOnGround ? 0 : Math.min(-0.16, this.mob.getVelocity().y);
    const last = this.ran;
    this.ran = { at, tick: system.currentTick };
    propel(this.mob, way.x * speed, fall, way.z * speed);
    return last?.tick === system.currentTick - 1 && (at.x - last.at.x) * way.x + (at.z - last.at.z) * way.z < speed * 0.25;
  }

  // ----------------------------------------------------------------------------------------- Temperament
  /** Ein Rasender wird unter halber Kraft schneller, stärker und angriffslustiger. */
  frenzy() {
    const { mob } = this;
    this.frenzied = true;
    this.power *= 1 + RULES.FRENZY_DAMAGE_BONUS;
    if (!this.steady) pace(mob, "Raserei", 1 + RULES.FRENZY_SPEED_BONUS * (this.beast.haste ?? 1));
    const at = { ...mob.location, y: mob.location.y + height(mob) / 2 };
    dust(this.dimension, at, 0xe01818, { count: 26, wide: 0.5, high: 0.6, speed: 1.2, size: 1.7 });
    voice(mob, 1.2, 0.75);
    if (!this.family.own) snd(mob, "mob.ravager.roar", 0.6, 1.7);
    this.global = Math.min(this.global, system.currentTick + 10);
  }
}

// ------------------------------------------------------------------------------------------- Anmelden und antreiben
/** Der Kampf eines Monsters (wird beim ersten Mal angelegt); undefined für alle, die keinen haben. */
export function fightOf(mob) {
  const known = fights.get(mob?.id);
  if (known) return known;
  if (!mob?.isValid || !(MEMBERS[mob.typeId] || beasts.has(mob.typeId)) || !isEnemy(mob) && !beasts.get(mob.typeId)?.peaceful) return undefined;
  const fight = new Fight(mob);
  fights.set(mob.id, fight);
  return fight;
}

function enlist(id) {
  kind(id, {
    every: THINK,
    tick: mob => fightOf(mob)?.think(),
    spawn: mob => later(1, () => mob.isValid && fightOf(mob), "Kampfstil"),
  });
}
for (const id of Object.keys(MEMBERS)) enlist(id);

every(1, () => {
  for (const fight of active) {
    try {
      fight.tick();
    } catch (error) {
      active.delete(fight);
      fight.phase = "idle";
      report(`Kampf ${fight.art?.name}`, error);
    }
  }
}, "Kampf");

world.afterEvents.entityRemove.subscribe(guard("Kampf Ende", event => {
  const id = event.removedEntityId;
  const fight = fights.get(id);
  if (fight) {
    active.delete(fight);
    fight.beast.gone?.(fight);
  }
  fights.delete(id);
  forget(id);
  forgetPace(id);
}));

// ------------------------------------------------------------------------------------------- Treffer
/** Solange eine Kunst läuft, ruht der gewöhnliche Hieb – und manche tun statt seiner etwas anderes (`instead`). */
onDamage("Kampfstile: Ruhe", 3, hit => {
  if (!hit.melee || dealing()) return;
  const fight = fights.get(hit.attacker.id);
  if (fight?.busy || fight?.beast.instead?.(fight, hit.target, hit)) hit.cancel = true;
});
onDamage("Kampfstile: Angreifer", 25, hit => {
  const fight = fights.get(hit.attacker?.id);
  if (fight && hit.melee && !fight.flat && !dealing()?.shot) hit.amount *= fight.power;
});
onDamage("Kampfstile: Ziel", 110, hit => {
  const fight = fights.get(hit.target.id);
  if (!fight) return;
  if (fight.phase !== "idle") fight.art.guard?.(fight, hit);
  fight.beast.guard?.(fight, hit);
});

afterDamage("Kampfstile", hit => {
  const hurt = fights.get(hit.target.id);
  if (hurt && !fallen.has(hurt.id)) {                                        // (wer schon fällt, wird nicht mehr zornig)
    hurt.taken += hit.amount;
    if (hurt.style.temper === "RASEND" && !hurt.frenzied) {
      const life = health(hurt.mob);
      if (life && life.currentValue > 0 && life.currentValue < life.effectiveMax * RULES.FRENZY_AT) hurt.frenzy();
    }
    hurt.beast.hurt?.(hurt, hit);
  }
  const fight = fights.get(hit.attacker?.id);
  if (fight && hit.melee && !dealing()?.shot) {
    fight.beast.struck?.(fight, hit.target, hit);
    fight.lurk?.(hit.target);
  }
});

/** Ein Lauernder springt nach einem Treffer oft gleich wieder zurück. */
Fight.prototype.lurk = function (victim) {
  const { mob } = this;
  if (this.style.temper !== "LAUERND" || this.phase !== "idle" || this.family.kind !== "MELEE" || !mob.isOnGround || Math.random() > 0.4) return;
  const at = mob.location, from = victim.location, far = Math.hypot(at.x - from.x, at.z - from.z);
  if (far < 0.01) return;
  propel(mob, (at.x - from.x) / far * 0.62, 0.3, (at.z - from.z) / far * 0.62);
  dust(this.dimension, at, 0xd8d8d0, { count: 5, wide: 0.2, speed: 0.6 });
};

// Lauernde sehen Geschosse kommen: Sobald eines losfliegt, wird einmal gerechnet, an wem es vorbeikommt.
const SHOTS = /arrow|trident|snowball|egg|bolt|fireball|charge|thrown|javelin|shot|missile/;
world.afterEvents.entitySpawn.subscribe(guard("Geschosse sehen", ({ entity }) => {
  if (!entity.isValid || !SHOTS.test(entity.typeId)) return;
  if (entity.typeId === "minecraft:arrow" && active.size && !isArtArrow(entity.id)) {
    // Der gewöhnliche Schuss ruht, solange eine Kunst läuft
    const shooter = entity.getComponent("minecraft:projectile")?.owner;
    if (shooter && fights.get(shooter.id)?.busy) return void entity.remove();
  }
  if (![...fights.values()].some(f => f.style.temper === "LAUERND" && f.lastFoe)) return;
  later(1, () => {
    if (!entity.isValid) return;
    const from = entity.location, v = entity.getVelocity(), speed = Math.hypot(v.x, v.y, v.z);
    const owner = entity.getComponent("minecraft:projectile")?.owner;
    if (speed < 0.4 || (owner && isEnemy(owner))) return;
    for (const f of fights.values()) {
      const { mob } = f;
      if (f.style.temper !== "LAUERND" || !f.lastFoe || !mob.isValid || system.currentTick < f.dodgeAt || mob.dimension.id !== entity.dimension.id) continue;
      const at = mob.location, rel = { x: at.x - from.x, y: at.y + 0.9 - from.y, z: at.z - from.z };
      const along = (rel.x * v.x + rel.y * v.y + rel.z * v.z) / speed;
      if (along <= 0 || along > 60 || Math.hypot(rel.x - v.x * along / speed, rel.y - v.y * along / speed, rel.z - v.z * along / speed) > 1.6) continue;
      f.dodgeAt = system.currentTick + 50;
      if (Math.random() > 0.65) continue;
      const side = Math.random() < 0.5 ? 1 : -1, flat = Math.hypot(v.x, v.z) || 1;
      later(Math.max(1, Math.round((along - 6) / speed)), () => {
        if (!mob.isValid || f.phase !== "idle" || !mob.isOnGround) return;
        propel(mob, -v.z / flat * 0.75 * side, 0.32, v.x / flat * 0.75 * side);
        sparks(mob.dimension, mob.location, 0xf0f0f0, { count: 6, wide: 0.25, speed: 0.5 });
        snd(mob, "mob.breeze.jump", 0.5, 1.4);
      }, "Ausweichen");
    }
  }, "Ausweichen");
}));
