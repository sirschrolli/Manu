// Wie gekämpft wird: Schwert, Spieß und Kolben im Nahkampf, Bogen und Armbrust auf Abstand, Schild und Herausforderung, Anritt mit der Lanze. Gilt für alle
// Kämpfer – Soldaten, Krieger der Reiche, Banden. Alle Zahlen wie in der Java-Mod. Was ein Kämpfer dafür mitbringt:
//
//   f.type    { id, speed, ranged, crossbow, spear, shielded, bearer (hält den Schild fast immer oben und fordert heraus), heavy (Streitkolben), mounted }
//   f.mind    { near(f, ort, radius) – seine Feinde dort, giveUp(f) – dorthin kommt er nicht, holds(f) – schießt er, ohne zu weichen? }
//   f.shot    { bow, bolt (Schaden), aim (Streuung ×), pause (Pause ×) }; fehlt etwas, gilt das Übliche
import { push } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { chance, randInt } from "../core/vec.js";
import { blow, friendInLine, gap, gesture, hands, sees, shoot, within } from "./blows.js";
import { FIGHT, fighterOf, stats } from "./fighter.js";
import { go, halt, pace, turnTo } from "./march.js";
import { kindOf } from "./sides.js";

const ARM = 0.85, SPIKE = 2.3, PAUSE = 20;
/** Bis zum nächsten Hieb oder Schuss – aber nie länger, als ein Kämpfer im Kampf ruht. */
const until = (now, then) => Math.max(2, Math.min(FIGHT, then - now));

/** Gibt die Ticks bis zum nächsten Nachdenken zurück. */
export function fight(f, now) {
  const { type } = f;
  if (type.mounted && f.mount?.isValid) return riding.charge(f, now);
  if (type.ranged) return type.crossbow ? crossbow(f, now) : bow(f, now);
  return melee(f, now);
}

/** Den Anritt liefert army/steed.js. */
export const riding = { charge: melee };

// ------------------------------------------------------------------------------------------------ Nahkampf
function melee(f, now) {
  const { target, type } = f, reach = type.spear ? SPIKE : ARM;
  if (type.shielded) shield(f, now);
  if (type.bearer) taunt(f, now);
  if (within(f, target, reach) && (now < (f.cool ?? 0) || sees(f.entity, target))) {
    halt(f);
    turnTo(f, target.location);
    if (now < f.cool) return until(now, f.cool);
    f.cool = now + PAUSE;
    if (f.shield > now) lower(f, now, type.bearer ? 8 + randInt(0, 7) : 20 + randInt(0, 19));      // Schild runter zum Zuschlagen
    strike(f, target);
    return FIGHT;
  }
  const near = reach + (kindOf(f.entity).wide + kindOf(target).wide) / 2 - 0.15;
  // wer den Schild hebt, geht langsamer
  if (go(f, target, { speed: pace(type.speed, f.shield > now ? 0.75 : 1.15), reach: near, up: 1.6 }) === "stuck") f.mind.giveUp(f);
  return FIGHT;
}

/** Der Spieß trifft Reiter, Pferde und große Ungetüme besonders hart. */
export function spearBonus(f, target) {
  if (!f.type.spear) return 1;
  const kind = kindOf(target), big = kind.big || kind.horse || target.hasComponent("minecraft:riding") || (target.getComponent("minecraft:rideable")?.getRiders().length ?? 0) > 0;
  return !big ? 1 : f.type.id === "spearman" ? 1.75 : 1.3;
}
/** Zuschläge anderer Regeln auf den Hieb eines Soldaten (gestohlene Kriegspläne): `fn(soldat, ziel)` -> Faktor. */
export const edges = [];

export function strike(f, target, plus = 0) {
  const bonus = spearBonus(f, target) * edges.reduce((product, fn) => product * (fn(f, target) ?? 1), 1), at = target.location;
  if (!blow(f, target, { factor: bonus, plus, clip: f.type.spear ? "stab" : f.type.heavy ? "smash" : "slash" })) return false;
  if (bonus > 1) particle(f.entity.dimension, "crit", { ...at, y: at.y + 1.1 }, { count: 10, spread: 0.3, speed: 0.25 });
  if (f.type.heavy) cleave(f, target);
  return true;
}

/** Waffenknecht: Der Streitkolben trifft auch die Gegner neben dem Ziel – mit halber Wucht – und wirft sie zurück. */
function cleave(f, target) {
  const at = target.location, { dimension } = f.entity;
  let any = false;
  for (const seen of f.mind.near(f, at, 2.6)) {
    if (seen.id === target.id || !blowAside(f, seen.e)) continue;
    push(seen.e, f.entity.location, 0.55, 0.2);
    any = true;
  }
  sound(dimension, "mace.smash_ground", at, { volume: 0.55, pitch: 0.9 + Math.random() * 0.2 });
  if (any) sound(dimension, "SoundEvents.PLAYER_ATTACK_SWEEP", f.entity.location, { volume: 0.9, pitch: 0.8 });
}
const blowAside = (f, target) => target.isValid && target.applyDamage(stats(f).attack * 0.5, { cause: "entityAttack", damagingEntity: f.entity });

// ------------------------------------------------------------------------------------------------ Schild
/** Ritter heben ihn, wenn Pfeile fliegen oder ein Gegner heranrückt; Schildträger halten ihn fast immer oben und senken ihn nur für den eigenen Hieb. */
function shield(f, now) {
  const { target } = f, { bearer } = f.type, near = gap(f.entity, target);
  if (f.shield > now) {
    if (!bearer && near < 2.6) lower(f, now, 20 + randInt(0, 19));
    return;
  }
  if (f.hands === 1) lower(f, now, bearer ? 6 + randInt(0, 7) : 20 + randInt(0, 19));
  if (now < (f.unshield ?? 0)) return;
  if (bearer ? near < 16 : kindOf(target).ranged && near < 20 || near > 5 && near < 9 && chance(0.13)) raise(f, now, bearer ? 60 + randInt(0, 39) : 40 + randInt(0, 19));
}
export function raise(f, now, ticks) {
  f.shield = now + ticks;
  hands(f, 1);
}
function lower(f, now, pause) {
  f.shield = 0;
  f.unshield = now + pause;
  hands(f, 0);
}

/** Schildträger: schlägt mit dem Schwert auf den Schild und zieht die Gegner in der Nähe, die seine Leute angreifen, auf sich. */
function taunt(f, now) {
  if (now < (f.dare ?? 0)) return;
  f.dare = now + 20;
  const here = f.entity.location, { dimension } = f.entity;
  let drawn = 0;
  for (const seen of f.mind.near(f, here, 10)) {
    if (seen.kind.player) continue;
    const p = seen.e.location, far = Math.hypot(p.x - here.x, p.z - here.z);
    // wer nah ist, kann die Herausforderung nicht überhören; weiter weg folgt nicht jeder
    if (far > 6 && !chance(0.6) || !lure(seen.e, f)) continue;
    particle(dimension, "angry_villager", { x: p.x, y: p.y + seen.kind.tall + 0.4, z: p.z });
    drawn++;
  }
  if (!drawn) return;
  f.dare = now + 80 + randInt(0, 39);
  gesture(f.entity, "slash");
  sound(dimension, "item.shield.block", here, { volume: 1, pitch: 0.75 });
}
/** Lenkt einen Gegner auf den Schildträger: Kämpfer dieses Themas hören sofort, ein Ungeheuer bekommt einen Stups (so sucht sich das Spiel sein Ziel). */
function lure(entity, f) {
  const other = fighterOf(entity);
  if (other) {
    if (other.target?.id === f.id) return false;
    other.target = f.entity;
    return true;
  }
  if (f.lured?.has(entity.id) && chance(0.7)) return false;
  (f.lured ??= new Set()).add(entity.id);
  if (f.lured.size > 40) f.lured.clear();
  return entity.applyDamage(0.5, { cause: "entityAttack", damagingEntity: f.entity });
}

// ------------------------------------------------------------------------------------------------ Bogen
const BOW = 18, DRAW = 20;
function bow(f, now) {
  const { target, entity } = f, far = gap(entity, target), clear = now < (f.clearUntil ?? 0) ? f.clear : (f.clearUntil = now + 8, f.clear = sees(entity, target));
  footwork(f, now, far, clear, BOW);
  turnTo(f, target.location);
  if (f.drawn) {
    if (!clear && now - f.drawn > 60) {
      f.drawn = 0;
      hands(f, 0);
      return FIGHT;
    }
    if (now - f.drawn < DRAW) return until(now, f.drawn + DRAW);
    if (!clear || far > BOW) return FIGHT;
    f.drawn = 0;
    hands(f, 0);
    f.cool = now + Math.round(20 * (f.shot?.pause ?? 1));
    if (friendInLine(f, target)) return FIGHT;                            // lieber nicht schießen
    shoot(f, target, { speed: 1.7, amount: (f.shot?.bow ?? 4) + (Math.random() < 0.4 ? 1 : 0), spread: 3 * (f.shot?.aim ?? 1), rise: 0.2 });
    sound(entity.dimension, "random.bow", entity.location, { volume: 1, pitch: 1 / (Math.random() * 0.4 + 0.8) });
  } else if (now >= f.cool && far <= BOW && clear) {
    f.drawn = now;
    hands(f, 2);
  } else if (now < f.cool) return until(now, f.cool);
  return FIGHT;
}

// ------------------------------------------------------------------------------------------------ Armbrust
const CROSSBOW = 24, CHARGE = 25;
function crossbow(f, now) {
  const { target, entity } = f, far = gap(entity, target), clear = now < (f.clearUntil ?? 0) ? f.clear : (f.clearUntil = now + 8, f.clear = sees(entity, target));
  if ((far > CROSSBOW * 0.86 || !clear) && !f.mind.holds(f)) {
    if (go(f, target, { speed: pace(f.type.speed, f.drawn ? 0.6 : 1), reach: 3 }) === "stuck") return f.mind.giveUp(f), FIGHT;
  } else halt(f);
  turnTo(f, target.location);
  if (f.loaded) {
    hands(f, 4);
    if (now < f.cool) return until(now, f.cool);
    if (!clear || far > CROSSBOW || friendInLine(f, target)) return FIGHT;
    f.loaded = false;
    hands(f, 0);
    shoot(f, target, { speed: 2.6, amount: f.shot?.bolt ?? 8, spread: 1.2 * (f.shot?.aim ?? 1), fall: 0.025, height: 0.4 });
    sound(entity.dimension, "crossbow.shoot", entity.location, { volume: 1, pitch: 1 / (Math.random() * 0.4 + 0.8) });
  } else if (f.drawn) {
    if (now - f.drawn < CHARGE) return until(now, f.drawn + CHARGE);
    f.drawn = 0;
    f.loaded = true;
    f.cool = now + Math.round((10 + randInt(0, 13)) * (f.shot?.pause ?? 1));                                   // anlegen und zielen
    sound(entity.dimension, "crossbow.loading.end", entity.location, { volume: 1, pitch: 1 });
    hands(f, 4);
  } else {
    f.drawn = now;
    sound(entity.dimension, "crossbow.loading.start", entity.location, { volume: 0.7, pitch: 1 });
    hands(f, 3);
  }
  return FIGHT;
}

/** Schützen halten Abstand: näher heran, wenn es zu weit ist, zurück, wenn ihnen einer auf den Leib rückt, sonst ein paar Schritte zur Seite. */
function footwork(f, now, far, clear, range) {
  const { entity, target } = f, p = entity.location, q = target.location, hold = f.mind.holds(f);
  if (far > range * 0.9 || !clear) {
    if (hold && f.type.posted) return void halt(f);                       // auf dem Wehrgang bleibt er, wo er steht
    if (go(f, target, { speed: pace(f.type.speed), reach: 3, face: target }) === "stuck") f.mind.giveUp(f);
    return;
  }
  if (hold) return void halt(f);
  if (now >= (f.sway ?? 0)) {
    f.sway = now + 20;
    if (chance(0.3)) f.left = !f.left;
    const d = Math.hypot(p.x - q.x, p.z - q.z) || 1, ux = (p.x - q.x) / d, uz = (p.z - q.z) / d, side = f.left ? 1 : -1, back = far < range * 0.35 ? 3 : far > range * 0.8 ? -1 : 0;
    f.step = { x: p.x + ux * back - uz * side * 2, y: p.y, z: p.z + uz * back + ux * side * 2 };
  }
  if (f.step && go(f, f.step, { speed: pace(f.type.speed, 0.65), reach: 0.6, face: target }) !== "going") f.step = undefined;
}
