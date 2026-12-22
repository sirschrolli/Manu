// Wie jede Art kämpft: Schwert, Spieß und Kolben im Nahkampf, Bogen und Armbrust auf Abstand, Schild und Herausforderung, Anritt mit der Lanze.
// Alle Zahlen wie in SoldierEntity (Java).
import { system } from "@minecraft/server";
import { push } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { chance, randInt } from "../../core/vec.js";
import { blow, friendInLine, gap, gesture, sees, shoot, within } from "../blows.js";
import { everyFighter, stats } from "../fighter.js";
import { go, halt, turnTo } from "../march.js";
import { allNear } from "../scene.js";
import { allied, kindOf } from "../sides.js";
import { giveUp, isFoe } from "./brain.js";
import { hands } from "./men.js";
import { HOLD, pace } from "./types.js";
import { charge } from "./steed.js";

const ARM = 0.85, SPIKE = 2.3, PAUSE = 20;
const heavy = new Set(["man_at_arms"]);

export function fight(f, now) {
  const { type } = f;
  if (type.mounted && f.mount?.isValid) return charge(f, now);
  if (type.ranged) return type.crossbow ? crossbow(f, now) : bow(f, now);
  return melee(f, now);
}

// ------------------------------------------------------------------------------------------------ Nahkampf
function melee(f, now) {
  const { target, type } = f, reach = type.spear ? SPIKE : ARM;
  if (type.shielded) shield(f, now);
  if (type.id === "shieldbearer") taunt(f, now);
  if (within(f, target, reach) && (now < (f.cool ?? 0) || sees(f.entity, target))) {
    halt(f);
    turnTo(f, target.location);
    if (now < f.cool) return;
    f.cool = now + PAUSE;
    if (f.shield > now) lower(f, now, type.id === "shieldbearer" ? 8 + randInt(0, 7) : 20 + randInt(0, 19));      // Schild runter zum Zuschlagen
    strike(f, target);
    return;
  }
  const near = reach + (kindOf(f.entity).wide + kindOf(target).wide) / 2 - 0.15;
  // wer den Schild hebt, geht langsamer
  if (go(f, target.location, { speed: pace(type.speed, f.shield > now ? 0.75 : 1.15), reach: near, up: 1.6 }) === "stuck") giveUp(f);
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
  if (!blow(f, target, { factor: bonus, plus, clip: f.type.spear ? "stab" : heavy.has(f.type.id) ? "smash" : "slash" })) return false;
  if (bonus > 1) particle(f.entity.dimension, "crit", { ...at, y: at.y + 1.1 }, { count: 10, spread: 0.3, speed: 0.25 });
  if (heavy.has(f.type.id)) cleave(f, target);
  return true;
}

/** Waffenknecht: Der Streitkolben trifft auch die Gegner neben dem Ziel – mit halber Wucht – und wirft sie zurück. */
function cleave(f, target) {
  const at = target.location, { dimension } = f.entity;
  let any = false;
  for (const seen of allNear(dimension, at, 2.6, seen => seen.id !== target.id && seen.id !== f.id && (isFoe(f, seen) || targeting(seen.e, f)))) {
    if (!blowAside(f, seen.e)) continue;
    push(seen.e, f.entity.location, 0.55, 0.2);
    any = true;
  }
  sound(dimension, "mace.smash_ground", at, { volume: 0.55, pitch: 0.9 + Math.random() * 0.2 });
  if (any) sound(dimension, "game.player.attack.sweep", f.entity.location, { volume: 0.9, pitch: 0.8 });
}
const blowAside = (f, target) => target.isValid && target.applyDamage(stats(f).attack * 0.5, { cause: "entityAttack", damagingEntity: f.entity });
/** Kämpft dieser Kämpfer gerade gegen einen der Unseren? */
const targeting = (entity, f) => {
  for (const other of everyFighter()) if (other.id === entity.id) return !!other.target && allied(f.side, other.side) === false;
  return false;
};

// ------------------------------------------------------------------------------------------------ Schild
/** Ritter heben ihn, wenn Pfeile fliegen oder ein Gegner heranrückt; Schildträger halten ihn fast immer oben und senken ihn nur für den eigenen Hieb. */
function shield(f, now) {
  const { target } = f, bearer = f.type.id === "shieldbearer", near = gap(f.entity, target);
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
  for (const seen of allNear(dimension, here, 10, seen => !seen.kind.player && seen.id !== f.id && isFoe(f, seen))) {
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
  for (const other of everyFighter()) {
    if (other.id !== entity.id) continue;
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
    if (!clear && now - f.drawn > 60) return void (f.drawn = 0, hands(f, 0));
    if (now - f.drawn < DRAW || !clear || far > BOW) return;
    f.drawn = 0;
    hands(f, 0);
    f.cool = now + 20;
    if (friendInLine(f, target)) return;                                  // lieber nicht schießen
    shoot(f, target, { speed: 1.7, amount: 4 + (Math.random() < 0.4 ? 1 : 0) + f.me.r * 0.5, spread: 3, rise: 0.2 });
    sound(entity.dimension, "random.bow", entity.location, { volume: 1, pitch: 1 / (Math.random() * 0.4 + 0.8) });
  } else if (now >= f.cool && far <= BOW && clear) {
    f.drawn = now;
    hands(f, 2);
  }
}

// ------------------------------------------------------------------------------------------------ Armbrust
const CROSSBOW = 24, CHARGE = 25;
function crossbow(f, now) {
  const { target, entity } = f, far = gap(entity, target), clear = now < (f.clearUntil ?? 0) ? f.clear : (f.clearUntil = now + 8, f.clear = sees(entity, target));
  if (far > CROSSBOW * 0.86 || !clear) {
    if (go(f, target.location, { speed: pace(f.type.speed, f.drawn ? 0.6 : 1), reach: 3 }) === "stuck") giveUp(f);
  } else halt(f);
  turnTo(f, target.location);
  if (f.loaded) {
    hands(f, 4);
    if (now < f.cool || !clear || far > CROSSBOW || friendInLine(f, target)) return;
    f.loaded = false;
    hands(f, 0);
    shoot(f, target, { speed: 2.6, amount: 8 + f.me.r * 0.5, spread: 1.2, fall: 0.025, height: 0.4 });
    sound(entity.dimension, "crossbow.shoot", entity.location, { volume: 1, pitch: 1 / (Math.random() * 0.4 + 0.8) });
  } else if (f.drawn) {
    if (now - f.drawn < CHARGE) return;
    f.drawn = 0;
    f.loaded = true;
    f.cool = now + 10 + randInt(0, 13);                                   // anlegen und zielen
    sound(entity.dimension, "crossbow.loading.end", entity.location, { volume: 1, pitch: 1 });
    hands(f, 4);
  } else {
    f.drawn = now;
    sound(entity.dimension, "crossbow.loading.start", entity.location, { volume: 0.7, pitch: 1 });
    hands(f, 3);
  }
}

/** Schützen halten Abstand: näher heran, wenn es zu weit ist, zurück, wenn ihnen einer auf den Leib rückt, sonst ein paar Schritte zur Seite. */
function footwork(f, now, far, clear, range) {
  const { entity, target } = f, p = entity.location, q = target.location, hold = f.me.m === HOLD;
  if (far > range * 0.9 || !clear) {
    if (go(f, q, { speed: pace(f.type.speed), reach: 3, face: q }) === "stuck") giveUp(f);
    return;
  }
  if (hold) return void halt(f);
  if (now >= (f.sway ?? 0)) {
    f.sway = now + 20;
    if (chance(0.3)) f.left = !f.left;
    const d = Math.hypot(p.x - q.x, p.z - q.z) || 1, ux = (p.x - q.x) / d, uz = (p.z - q.z) / d, side = f.left ? 1 : -1, back = far < range * 0.35 ? 3 : far > range * 0.8 ? -1 : 0;
    f.step = { x: p.x + ux * back - uz * side * 2, y: p.y, z: p.z + uz * back + ux * side * 2 };
  }
  if (f.step && go(f, f.step, { speed: pace(f.type.speed, 0.65), reach: 0.6, face: q }) !== "going") f.step = undefined;
}
export { system };
