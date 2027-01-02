// Was alle Zombies gemeinsam haben (seit 2.0; Java: ZombieMotor): Sie holen aus, bevor sie treffen, taumeln unter harten Schlägen, verlieren Arme und Beine, kriechen ohne
// Beine weiter und fallen auf verschiedene Arten. Die Bewegungen spielt das Gerät, sobald ihm die Eigenschaft „zug“ ihre Nummer nennt (tools/kaw/untote.py); hier steht, was
// dabei geschieht. Ihr Leben und ihr Tempo stehen im Verhalten (tools/kaw/untote_minds.py), ihre Attacken in moves.js.
import { system, world } from "@minecraft/server";
import { alive, fallen, finish, health } from "../../core/combat.js";
import { countHit, onDamage } from "../../core/damage.js";
import { particle } from "../../core/fx.js";
import { late, waiting } from "../../core/lag.js";
import { dismount, mountBelow } from "../../core/riding.js";
import { read, write } from "../../core/store.js";
import { every, guard, later, report, soon } from "../../core/time.js";
import { chance, facing, flat, norm, pick, sub, yawTo } from "../../core/vec.js";
import { CLIPS, ROW, SKINS } from "../../data/untote.js";
import { STYLE, beast } from "../fight.js";
import { remember, valid } from "../foes.js";
import { dust, groundDust, snd } from "../fx.js";
import { HITS, raiseTo } from "../hardness.js";
import { pace } from "../pace.js";
import { deal, easier, fling, halfWidth, height, touch } from "../strike.js";
import { drop } from "./limbs.js";

/** Was ihm fehlt (Bits der Eigenschaft „lost“) */
export const ARM_R = 1, ARM_L = 2, LEGS = 4, HEAD = 8;
/** Unter diesem Anteil seines Lebens kann er einen Arm verlieren, darunter die Beine; ab so viel Schaden taumelt er, höchstens alle so viele Ticks, und steht so lange still. */
const ARM_BELOW = 0.6, LEGS_BELOW = 0.35, STAGGER_AT = 3, REST = 64, STIFF = 13;
/** So lange bleibt er nach dem Fallen liegen. Sein Tempo ohne Beine und wenn er einem Ruf folgt (der Weg wächst mit dem Quadrat: halb so schnell, fast anderthalbmal). */
const LIES = 14, CRAWL = 0.72, HURRY = 1.2;
/** Von diesem Augenblick an liegt er beim Umwerfen flach am Boden, bis zu diesem. */
const FLAT = [CLIPS.umwerfen[2].hit[0], 46];
const P = name => `kingdomsatwar:${name}`, LOST = P("lost"), ZUG = P("zug"), LOOK = P("look");
/** Am Wesen gespeichert: Es ist schon eins von den neuen; es fällt gerade; es folgt einem Ruf. */
const KNOWN = "kaw:untot", FALLING = "kaw:faellt", CALLED = "kaw:gerufen";
/** Schlagwort an der Beute, zu der gerufen wurde (kaw:gerufen in tools/kaw/untote_minds.py) */
const PREY = "kaw_beute";
/** Daran stirbt er auf der Stelle. */
const AT_ONCE = new Set(["void", "override", "selfDestruct", "none"]);
export const IDS = Object.keys(SKINS);
const VILLAGER = "minecraft:zombie_villager_v2", PIGLIN = "minecraft:zombie_pigman";
/** Kennung -> [Stöhnen, Todesschrei] */
const VOICES = { "minecraft:zombie": ["mob.zombie.say", "mob.zombie.death"], "minecraft:husk": ["mob.husk.ambient", "mob.husk.death"], "minecraft:drowned": ["mob.drowned.say", "mob.drowned.death"],
  [VILLAGER]: ["mob.zombie_villager.say", "mob.zombie_villager.death"], [PIGLIN]: ["mob.zombiepig.zpig", "mob.zombiepig.zpigdeath"] };

const zombies = new Map(), busy = new Set();
export const zombieOf = f => f.data.zombie;
export const isPiglin = mob => mob.typeId === PIGLIN;

const turn = angle => ((angle % 360) + 540) % 360 - 180;
const isPlayer = entity => entity?.typeId === "minecraft:player";
/** Was ihm einmal abfällt, steht von Geburt an fest. */
function fateOf(id) {
  let h = 0x811c9dc5;
  for (let i = 0; i < id.length; i++) h = Math.imul(h ^ id.charCodeAt(i), 0x01000193);
  return Math.imul(h, 0x9e3779b1) >>> 0;
}
/** Woher ein Treffer kam: vom Geschoss, sonst von dem, der schlug. */
const sourceOf = hit => (hit.projectile?.isValid ? hit.projectile : hit.attacker?.isValid ? hit.attacker : undefined)?.location;
const blast = hit => /xplosion/.test(hit.cause);

/** Welche Gestalt er hat (Java: ZombieRenderState.look). Dorfbewohner tragen ihre schon in Beruf, Herkunft und Gesicht. */
function lookOf(mob) {
  const land = name => mob.dimension.getBiome(mob.location)?.id.includes(name);
  try {
    if (mob.typeId === "minecraft:zombie") return pick([0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 1, 2, 2, 2]);
    if (mob.typeId === "minecraft:husk") return chance(0.6) ? 0 : 1;
    if (mob.typeId === "minecraft:drowned") return chance(land("river") ? 0.3 : 0.65) ? 0 : 1;
    if (mob.typeId === PIGLIN) return land("crimson") ? 0 : 1;
  } catch {
    // nicht geladen
  }
  return 0;
}

export class Zombie {
  constructor(f, fresh) {
    const { mob } = f;
    Object.assign(this, { f, mob, id: mob.id, child: mob.hasComponent("minecraft:is_baby"), lost: mob.getProperty(LOST) ?? 0, fate: fateOf(mob.id), row: 0, rest: 0, stiff: 0, hurry: 0, seen: -999 });
    zombies.set(this.id, this);
    // Die Welt hielt an, während er fiel: Dann ist es jetzt um ihn geschehen
    if (read(mob, FALLING)) return void soon(() => mob.isValid && this.perish(), "Zombie fällt");
    if (mob.getProperty(ZUG)) mob.setProperty(ZUG, 0);
    if (!fresh) {
      if (halfWidth(mob) > 0.5) mob.triggerEvent("kaw:steht");
      if (read(mob, CALLED)) this.calm();
    }
    if (this.crawls) pace(mob, "Kriecht", CRAWL);
    if (!read(mob, KNOWN)) this.settle(fresh);
  }

  /** Zum ersten Mal hier: Er bekommt seine Gestalt. Wer aus einer älteren Welt kommt, trägt noch das halbe Leben in sich und eine Attacke, die Zombies nicht mehr haben. */
  settle(fresh) {
    const { mob, f } = this, look = lookOf(mob);
    write(mob, KNOWN, 1);
    if (look) mob.setProperty(LOOK, look);
    if (fresh) return;
    raiseTo(mob, (this.child ? 40 : 80) * (f.style.temper === "ANFUEHRER" ? 1.15 : 1));
    if (f.style.move && !f.family.pool.includes(f.style.move)) this.relearn();
  }

  /** Er lernt eine andere Attacke: eine, die er mit dem, was ihm geblieben ist, noch kann. */
  relearn(not) {
    const { f } = this, choice = f.family.pool.filter(move => move !== not);
    if (!choice.length) return;
    f.style = { ...f.style, move: pick(choice) };
    write(this.mob, STYLE, f.style);
  }

  lacks(part) {
    return (this.lost & part) !== 0;
  }
  get crawls() {
    return this.lacks(LEGS);
  }
  get bothArms() {
    return !this.lacks(ARM_R | ARM_L);
  }
  /** Steht er auf eigenen Beinen am Boden und hat die Hände frei für eine seiner Attacken? */
  get ready() {
    const { mob } = this;
    return !this.child && !this.crawls && !this.dying && system.currentTick >= this.stiff && mob.isOnGround && !mob.isInWater && !mountBelow(mob);
  }
  /** Die Nummer seines Bilds (an allem, was ihm abfällt, und an seinen Händen). */
  get skin() {
    const { mob } = this, [first] = SKINS[mob.typeId], n = part => mob.getComponent(`minecraft:${part}`)?.value ?? 0;
    if (mob.typeId !== VILLAGER) return first + (mob.getProperty(LOOK) ?? 0);
    const job = n("variant"), skin = n("skin_id");
    return first + (job < 14 ? job * 3 + skin % 3 : 42 + (skin + n("mark_variant")) % 9);
  }
  /** Nummer seiner Art (Shambler.Kind). */
  get kind() {
    return SKINS[this.mob.typeId][1];
  }

  /** Hält er etwas? Das Spiel verrät es nur auf einem Umweg: „Lege Luft hinein, falls nichts darin ist“ gelingt nur bei leerer Hand (gemessen auf 1.26.71). */
  hands() {
    const now = system.currentTick;
    if (now - this.seen > 60) {
      const full = slot => !this.mob.runCommand(`replaceitem entity @s slot.weapon.${slot} 0 keep air`).successCount;
      Object.assign(this, { seen: now, armed: full("mainhand"), laden: full("offhand") });
    }
    return this;
  }

  // ----------------------------------------------------------------------------------------- Bewegungen
  play(clip) {
    const [number, ticks] = CLIPS[clip], now = system.currentTick;
    this.row ^= 1;
    Object.assign(this, { clip, began: now, ends: now + ticks, prey: undefined });
    this.mob.setProperty(ZUG, number + this.row * ROW);
    busy.add(this);
  }
  /** Bricht sie ab (nur wenn es noch diese ist): Das Gerät blendet zurück in Stehen und Gehen. */
  halt(clip = this.clip) {
    if (!this.clip || this.clip !== clip) return;
    this.clip = this.prey = undefined;
    if (this.mob.isValid) this.mob.setProperty(ZUG, 0);
  }
  groan(volume = 1, pitch = 1) {
    snd(this.mob, VOICES[this.mob.typeId][0], volume, pitch * (0.94 + Math.random() * 0.12));
  }

  /** Jeder Tick, solange etwas an ihm geschieht; falsch: nichts mehr. */
  tick(now) {
    const { mob } = this;
    if (!mob.isValid) return false;
    if (this.dying) return this.sink(now);
    if (!alive(mob)) return false;
    if (this.prey) this.swing(now);
    if (this.clip && now >= this.ends) this.halt();
    const t = now - this.began, lies = this.clip === "umwerfen" && t >= FLAT[0] && t < FLAT[1];
    if (lies !== !!this.flat) {
      this.flat = lies;
      mob.triggerEvent(lies ? "kaw:liegt" : "kaw:steht");
    }
    if (this.stiff && now >= this.stiff) {
      this.stiff = 0;
      pace(mob, "Taumeln");
    }
    if (this.hurry) {
      if (now >= this.hurry) this.calm();
      else if ((this.hurry - now) % 9 === 0) particle(mob.dimension, "angry_villager", { ...mob.location, y: mob.location.y + height(mob) + 0.2 });
    }
    return !!(this.clip || this.stiff || this.hurry || this.flat);
  }

  // ----------------------------------------------------------------------------------------- Zuschlagen: erst ausholen, dann treffen
  /** Minecraft lässt ihn zuschlagen, mit `amount` Schaden: Er holt erst aus. (Taumelt er noch oder holt er gerade aus, fällt dieser Schlag aus.) */
  blow(victim, amount) {
    const { mob, f } = this, now = system.currentTick;
    if (this.prey || this.dying || now < this.stiff || f.phase !== "idle" || !mob.isValid || !alive(mob) || !victim.isValid) return;
    const clip = this.choose();
    this.play(clip);
    this.prey = { victim, amount: amount * (clip === "doppelhieb" ? 1.25 : 1), at: now + CLIPS[clip][2].hit[0], late: late(victim) };
  }
  choose() {
    const right = !this.lacks(ARM_R), left = !this.lacks(ARM_L), { armed } = this.hands();
    if (this.crawls) return right && (armed || !left || chance(0.5)) ? "kriecht_hieb" : "kriecht_hieb_l";
    if (armed && right) return "hieb";
    const r = Math.random();
    if (r < 0.24) return "biss";
    if (r < 0.44 && left && right && !mountBelow(this.mob)) return "doppelhieb";
    return right && (!left || chance(0.5)) ? "hieb" : "hieb_l";
  }
  swing(now) {
    const { mob, prey: { victim, amount, at, late: wait } } = this;
    if (!victim.isValid || !valid(victim)) return void (this.prey = undefined);
    if (now === at - 4 && mob.isOnGround && !mountBelow(mob) && flat(mob.location, victim.location) > 1.1) {
      // er wirft sich in den Schlag
      const way = norm({ ...sub(victim.location, mob.location), y: 0 }), speed = this.crawls ? 0.1 : 0.16;
      mob.applyImpulse({ x: way.x * speed, y: 0, z: way.z * speed });
    }
    // Der Schlag gilt erst, wenn sein Ziel ihn bei sich sieht (über einen Realm ein paar Ticks später; siehe Fight.start)
    if (now < at + wait) return;
    const { clip } = this;
    this.prey = undefined;
    if (!this.reaches(victim)) return void snd(mob, "game.player.attack.nodamage", 0.7, 0.6);
    if (!waiting(wait, () => deal(mob, victim, amount))) return;
    touch(mob, victim);
    if (clip === "biss") snd(mob, "random.eat", 0.8, 0.6);
    // (wie bei Minecraft: Wer brennt und mit bloßen Händen schlägt, steckt an)
    const hard = { Easy: 1, Normal: 2, Hard: 3 }[world.getDifficulty()] ?? 2;
    if (!this.armed && mob.getComponent("minecraft:onfire") && chance(0.3 * hard)) victim.setOnFire(2 * hard, true);
  }
  /** Ist das Opfer noch da, wo der Schlag hingeht? */
  reaches(victim) {
    const at = this.mob.location, to = victim.location, far = flat(at, to), wide = halfWidth(victim);
    const near = Math.max(Math.abs(to.x - at.x), Math.abs(to.z - at.z)) <= halfWidth(this.mob) + 0.83 + wide && to.y < at.y + height(this.mob) + 0.1 && to.y + height(victim) > at.y - 0.1;
    if (!near && (far > 1.35 + wide || Math.abs(to.y - at.y) > 1.4)) return false;
    return far < 0.7 || Math.abs(turn(yawTo(at, to) - this.mob.getRotation().y)) < 85;
  }

  // ----------------------------------------------------------------------------------------- Getroffen werden
  /** Er hat Leben verloren und lebt noch. */
  struck(hit) {
    const { mob, f } = this, now = system.currentTick;
    if (!(hit.amount > 0) || this.child || this.dying || !mob.isValid || !alive(mob)) return;
    const from = sourceOf(hit);
    if (this.sheds(hit, from) || hit.amount < STAGGER_AT || !from || now < this.rest || this.crawls || f.phase !== "idle" || mountBelow(mob)) return;
    this.rest = now + REST;
    this.stiffen(STIFF);
    const side = this.side(from), aside = Math.abs(side);
    this.play(aside < 50 ? "taumelt_vorn" : aside > 130 ? "taumelt_hinten" : side > 0 ? "taumelt_rechts" : "taumelt_links");
  }
  /** Aus welcher Richtung (Grad, 0: von vorn, positiv: von seiner Rechten) etwas kommt. */
  side(from) {
    return turn(yawTo(this.mob.location, from) - this.mob.getRotation().y);
  }
  /** Er steht so viele Ticks still und schlägt nicht zu. */
  stiffen(ticks) {
    const now = system.currentTick;
    this.stiff = Math.max(this.stiff, now + ticks);
    pace(this.mob, "Taumeln", 0);
    this.f.global = Math.max(this.f.global, now + ticks + 8);
    busy.add(this);
  }
  /** Fällt etwas ab? Jedem zweiten ein Arm, knapp jedem zweiten die Beine – wem, steht fest (`fate`). Eine Explosion reißt sie immer ab. */
  sheds(hit, from) {
    const { mob, f, fate } = this, life = health(mob), share = life.currentValue / life.effectiveMax, torn = blast(hit);
    if (!this.crawls && !mountBelow(mob) && (share < LEGS_BELOW && (fate >>> 16 & 255) < 118 || torn && share < 0.75)) {
      if (f.phase !== "idle") f.stop(true);
      this.lose(LEGS, from);
      return true;
    }
    if (this.bothArms && f.phase === "idle" && (share < ARM_BELOW && (fate >>> 8 & 255) < 132 || torn)) {
      this.seen = -999;
      const { armed, laden } = this.hands(), arm = !armed && (fate & 64 || laden) ? ARM_R : !laden ? ARM_L : 0;      // (der Arm, in dem er etwas hält, bleibt)
      if (arm) return this.lose(arm, from), true;
    }
    return false;
  }
  put(part) {
    this.lost |= part;
    this.mob.setProperty(LOST, this.lost);
  }
  /** Ihm fällt etwas ab: ein Arm oder die Beine (dann kriecht er weiter). `from`: woher der Schlag kam. */
  lose(part, from) {
    if (this.lacks(part)) return;
    const { mob } = this;
    this.put(part);
    let away = from ? norm({ ...sub(mob.location, from), y: 0 }) : { x: 0, z: 0 };
    if (!away.x && !away.z) away = facing(mob.getRotation().y + 180);
    if (part === LEGS) {
      dismount(mob);
      mob.triggerEvent("kaw:kriecht");
      pace(mob, "Kriecht", CRAWL);
      this.play("beine_ab");
      this.stiffen(CLIPS.beine_ab[1]);
      drop(this, "bein_r", away);
      drop(this, "bein_l", away);
    } else {
      this.play(part === ARM_R ? "arm_ab_r" : "arm_ab_l");
      this.stiffen(8);
      drop(this, part === ARM_R ? "arm_r" : "arm_l", away);
      if (this.f.style.move === "ARM_THROW") this.relearn("ARM_THROW");
    }
    this.rest = system.currentTick + REST;
    this.tear(part === LEGS ? 0.35 : 0.72);
  }
  /** Er hat sich den linken Arm selbst ausgerissen und hält ihn in der Hand. */
  rip() {
    this.put(ARM_L);
    this.tear(0.72);
  }
  /** Fetzen und das Geräusch dazu. */
  tear(share) {
    const { mob } = this, at = { ...mob.location, y: mob.location.y + 1.9 * share };
    dust(mob.dimension, at, 0x7a2f22, { count: 14, wide: 0.2, high: 0.15, speed: 1.8, rise: -6, size: 1.1, life: 0.8 });
    dust(mob.dimension, at, 0xe6dcc0, { count: 5, wide: 0.15, high: 0.1, speed: 1.5, rise: -6, size: 0.9, life: 0.8 });
    snd(mob, "dig.bone_block", 1.1, 0.75);
    snd(mob, "mob.slime.squish", 0.9, 0.6);
  }

  // ----------------------------------------------------------------------------------------- Der Ruf der Horde
  /** Er hört den Ruf eines anderen: dasselbe Ziel, auch wenn er es nicht sieht, und eine Weile schneller. */
  answer(target, ticks) {
    const { mob } = this;
    if (this.dying || !valid(target)) return;
    remember(mob, target, ticks);
    this.hurry = system.currentTick + ticks;
    pace(mob, "Gerufen", HURRY);
    write(mob, CALLED, 1);
    mob.triggerEvent("kaw:kommt");
    busy.add(this);
  }
  calm() {
    this.hurry = 0;
    pace(this.mob, "Gerufen");
    write(this.mob, CALLED, undefined);
    this.mob.triggerEvent("kaw:ruht");
  }

  // ----------------------------------------------------------------------------------------- Sterben
  /** Der letzte Treffer richtet ihn nicht gleich: Er fällt erst, wie er fällt, hängt davon ab, woher der Schlag kam. (Noch vor dem Schaden: Hier darf sich an der Welt nichts ändern.) */
  falls(hit) {
    hit.cancel = true;
    if (this.dying) return;
    const from = sourceOf(hit), { attacker: by, cause, projectile } = hit, heavy = hit.amount >= 12 || blast(hit);
    this.dying = { by, cause };
    fallen.add(this.id);
    soon(() => {
      if (!this.mob.isValid) return;
      countHit(hit);
      this.drops(this.end(from, heavy, !!projectile || cause === "projectile"), from);
    }, "Zombie fällt");
  }
  end(from, heavy, shot) {
    const { mob } = this;
    if (this.crawls) return "tod_kriecht";
    const headless = !this.child && mob.typeId !== VILLAGER && Math.random() < (heavy ? 0.3 : 0.1);
    if (headless && mob.runCommand("replaceitem entity @s slot.armor.head 0 keep air").successCount) return "tod_kopf";
    const r = Math.random();
    if (shot && r < 0.4) return "tod_dreh";
    if (!from) return r < 0.35 ? "tod_knie" : r < 0.7 ? "tod_vorn" : "tod_dreh";
    if (Math.abs(this.side(from)) > 100) return r < 0.65 ? "tod_vorn" : "tod_knie";
    return r < 0.45 ? "tod_hinten" : r < 0.72 ? "tod_knie" : r < 0.9 ? "tod_dreh" : "tod_vorn";
  }
  drops(end, from) {
    const { mob, f } = this;
    if (this.over) return;
    f.stop(true);
    write(mob, FALLING, 1);
    health(mob)?.setCurrentValue(1);
    dismount(mob);
    mob.extinguishFire(false);
    this.yaw = mob.getRotation().y;
    mob.triggerEvent("kaw:tot");
    pace(mob, "Tod", 0);
    if (end === "tod_kopf") {
      this.put(HEAD);
      drop(this, "kopf", facing(this.yaw + 130 + Math.random() * 100));
      this.tear(0.85);
    }
    this.play(end);
    this.ends += LIES;
    this.marks = [...(CLIPS[end][2].fall ?? [])];
    snd(mob, VOICES[mob.typeId][1], 1, 0.8 + Math.random() * 0.4);
    if (from) {
      const away = norm({ ...sub(mob.location, from), y: 0 });
      fling(mob, away.x * 0.3, 0.2, away.z * 0.3);
    }
  }
  sink(now) {
    const { mob } = this;
    if (!this.marks) return true;                                                         // (`drops` kommt erst noch: Bis dahin läuft, was er eben tat)
    mob.setRotation({ x: 0, y: this.yaw });                                               // er sieht niemandem mehr nach
    if (this.marks.length && now - this.began >= this.marks[0]) {
      this.marks.shift();
      groundDust(mob.dimension, mob.location, 9, 0.4, 0.8);
      snd(mob, "damage.fallsmall", 0.45, 0.75);
    }
    if (now < this.ends) return true;
    this.perish();
    return false;
  }
  /** Erst jetzt ist er tot: Beute und Erfahrung. (Sein Bild vergeht im selben Augenblick – Minecraft legte ihn sonst noch einmal auf die Seite.) */
  perish() {
    if (this.over) return;
    const { mob, dying: { by, cause } = {} } = this;
    this.over = true;
    this.dying ??= {};
    fallen.delete(this.id);
    particle(mob.dimension, "poof", { ...mob.location, y: mob.location.y + 0.3 }, { count: 14, spread: { x: 0.6, y: 0.15, z: 0.6 }, speed: 0.02 });
    finish(mob, 1e7, by?.isValid ? by : undefined, cause);
    later(2, () => mob.isValid && (health(mob)?.currentValue ?? 0) > 0 && mob.kill(), "Zombie fort");
  }
}

// ------------------------------------------------------------------------------------------- Anmelden
/** Was der Hieb war, bevor die Schwierigkeit ihn änderte: Beim Zuschlagen rechnet das Spiel sie noch einmal dazu. */
const plain = (victim, amount) => (isPlayer(victim) ? easier(amount) : amount);

beast(IDS, {
  haste: 0.5,
  start(f, fresh) {
    f.data.zombie = new Zombie(f, fresh);
  },
  think(f, foe) {
    const z = zombieOf(f), now = system.currentTick;
    if (z.dying) return false;
    if (!foe || now < (z.looks ?? 0)) return undefined;
    z.looks = now + 200;                                                     // (er hebt auf, was er findet: Hält er jetzt einen Speer?)
    f.mob.triggerEvent("kaw:hand");
    return undefined;
  },
  instead(f, victim, hit) {
    // Mit einem Speer nimmt er Anlauf wie bei Minecraft: Diesen Stoß führt das Spiel selbst. Und was ein Script in seinem Namen austeilt, ist kein Hieb
    if (hit.scripted || f.mob.getProperty("kingdomsatwar:spear")) return false;
    const amount = plain(victim, hit.amount) * (HITS[f.mob.typeId] ?? 1);
    soon(() => zombieOf(f).blow(victim, amount), "Zombie holt aus");
    return true;
  },
  hurt: (f, hit) => zombieOf(f).struck(hit),
  gone(f) {
    const z = zombieOf(f);
    zombies.delete(f.id);
    fallen.delete(f.id);
    busy.delete(z);
  },
});

// Als Letzter: Was ihn noch rettet (der Untote Wächter im Dungeon), kommt vorher
onDamage("Zombie fällt", 299.5, hit => {
  const z = zombies.get(hit.target.id);
  if (!z || z.over) return;
  if (z.dying) hit.cancel = true;
  else if (!hit.cancel && hit.amount >= hit.health && !AT_ONCE.has(hit.cause)) z.falls(hit);
});

every(1, () => {
  const now = system.currentTick;
  for (const z of busy) {
    try {
      if (!z.tick(now)) busy.delete(z);
    } catch (error) {
      busy.delete(z);
      report(`Zombie ${z.clip}`, error);
      if (z.dying && z.mob.isValid) z.perish();
    }
  }
}, "Zombies");

/** Er wirft seinen Dreizack: Das Spiel sagt es uns erst, wenn der fliegt. */
world.afterEvents.entitySpawn.subscribe(guard("Dreizack der Ertrunkenen", ({ entity }) => {
  if (!entity.isValid || entity.typeId !== "minecraft:thrown_trident") return;
  const z = zombies.get(entity.getComponent("minecraft:projectile")?.owner?.id);
  if (z && !z.dying && !z.clip) z.play("dreizack_wurf");
}));

// ------------------------------------------------------------------------------------------- Die Beute eines Rufs
/** Kennung des Opfers -> bis wann sie noch hinter ihm her sind */
const hunted = new Map();
export function hunt(target, ticks) {
  target.addTag(PREY);
  hunted.set(target.id, { target, until: system.currentTick + ticks });
}
every(20, () => {
  for (const [id, { target, until }] of hunted) {
    if (target.isValid && system.currentTick < until) continue;
    hunted.delete(id);
    if (target.isValid) target.removeTag(PREY);
  }
}, "Beute");
world.afterEvents.playerSpawn.subscribe(guard("Beute", ({ player, initialSpawn }) => void (initialSpawn && player.removeTag(PREY))));

/** Alle geladenen Zombies, die noch stehen (oder kriechen). */
export const everyZombie = () => [...zombies.values()].filter(z => z.mob.isValid && !z.dying);
