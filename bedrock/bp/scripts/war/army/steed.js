// Der Lanzenreiter und sein Schlachtross: aufsitzen, zum Ross zurückgehen, anreiten mit gesenkter Lanze, wenden, wieder anreiten. Je schneller das
// Ross, desto härter der Stoß. Fällt der Reiter, bleibt das Ross seinem Herrn.
import { world } from "@minecraft/server";
import { look } from "../../core/body.js";
import { on } from "../../core/bus.js";
import { alive, push } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { groundY } from "../../core/ray.js";
import { mountBelow } from "../../core/riding.js";
import { every, soon } from "../../core/time.js";
import { fighterOf } from "../fighter.js";
import { go, halt, pace } from "../march.js";
import { gap, hands } from "../blows.js";
import { sideOf, allied } from "../sides.js";
import { giveBeast } from "../links.js";
import { ARMY_CLOTH, drape } from "../knight/cloth.js";
import { giveUp } from "./brain.js";
import { riding, strike } from "../fight.js";
import { roster, save } from "./roster.js";

export const HORSE = "kingdomsatwar:warhorse";
const RIDER = "kaw:rider", WALK = 0.34;

const riders = horse => horse.getComponent("minecraft:rideable")?.getRiders() ?? [];
/** Platz für Ross und Reiter (gut drei Blöcke hoch, anderthalb breit)? */
export function roomToRide(dimension, { x, y, z }) {
  for (const [dx, dz] of [[-0.6, -0.6], [0.6, -0.6], [-0.6, 0.6], [0.6, 0.6]]) {
    for (let h = 0; h < 3; h++) {
      const block = dimension.getBlock({ x: x + dx, y: y + h + 0.1, z: z + dz });
      if (!block || !block.isAir && !block.isLiquid && !/grass|flower|fern|carpet|snow_layer|dandelion|poppy/.test(block.typeId)) return false;
    }
  }
  return true;
}

/** Ein neues Ross aus den Ställen, gesattelt und geharnischt; ein Rappe oder ein Schimmel, je nach Gesicht des Reiters. */
export function saddleUp(dimension, at, { yaw = 0, face = 0, armor = 2, lord, breed } = {}) {
  const horse = dimension.spawnEntity(HORSE, at, { initialRotation: yaw, initialPersistence: true });
  look(horse, breed ?? (face % 2 ? "schimmel" : "friese"));
  horse.setProperty("kingdomsatwar:armor", armor);
  horse.triggerEvent("kaw:saddle");
  if (lord) {
    horse.setDynamicProperty("kaw:owner", lord);
    drape(horse, ARMY_CLOTH);
  }
  return horse;
}
export function mount(rider, horse) {
  if (!horse.getComponent("minecraft:rideable")?.addRider(rider)) return false;
  horse.triggerEvent("kaw:ridden");
  horse.setDynamicProperty(RIDER, rider.id);
  sound(horse.dimension, "mob.horse.leather", horse.location, { volume: 0.8 });
  return true;
}

/** Sorgt für sein Ross; wahr, solange er damit beschäftigt ist. */
export function tend(f, now) {
  const { me, entity } = f;
  if (now < (f.stable ?? 0)) return false;
  f.stable = now + 12;
  const riding = mountBelow(entity);
  if (riding?.isValid && riding.typeId === HORSE) {
    f.mount = riding;
    f.unhorsed = undefined;
    if (me.st !== riding.id && me.n) me.st = riding.id, save();
    return false;
  }
  f.mount = undefined;
  if (f.side.guard || !me.n) return false;
  const steed = me.st && world.getEntity(me.st);
  if (!steed?.isValid || !alive(steed)) {
    // Steht es noch in entladenem Land (sein Herr zog weiter, und er allein kam nach), bekommt er ein anderes, und jenes verschwindet, sobald es wieder da ist. (Wäre es gefallen,
    // wüsste er nichts mehr von ihm, siehe unten; und wird beider Land eben erst geladen, kommt es vielleicht nur ein paar Ticks nach ihm)
    const left = me.st && !f.target && now - (f.unhorsed ??= now) > 100;
    if (!me.sw && !left || !roomToRide(entity.dimension, entity.location)) return false;
    const horse = saddleUp(entity.dimension, entity.location, { yaw: entity.getRotation().y, face: me.f, lord: me.o });
    particle(entity.dimension, "poof", { ...entity.location, y: entity.location.y + 0.8 }, { count: 10, spread: 0.5, speed: 0.02 });
    halt(f);
    if (mount(entity, horse)) f.mount = horse;
    if (me.st) me.os = [...(me.os ?? []), me.st].slice(-12);
    me.st = horse.id;
    delete me.sw;
    save();
    return true;
  }
  f.unhorsed = undefined;
  if (steed.dimension.id !== entity.dimension.id || riders(steed).length) return false;
  const p = entity.location, q = steed.location, far = Math.hypot(p.x - q.x, p.y - q.y, p.z - q.z);
  if (far > 24) {
    // im Gefolge kam nur der Reiter mit: Das Ross kommt nach
    if (!f.target && roomToRide(entity.dimension, p)) steed.teleport(p);
    return false;
  }
  if (far < 2.6) {
    if (roomToRide(steed.dimension, q) || roomToRide(entity.dimension, p) && steed.tryTeleport(p)) {
      halt(f);
      if (mount(entity, steed)) f.mount = steed;
    }
    return true;
  }
  if (f.target) return false;
  go(f, q, { speed: pace(f.type.speed, 1.2), reach: 1.8 });
  return true;
}
/** Hat er sein Ross verloren (am Feldherrentisch gibt es ein neues)? */
export const needsSteed = f => f.type.mounted && !f.mount?.isValid && !f.me.sw && !(f.me.st && world.getEntity(f.me.st)?.isValid);
export function provideSteed(f) {
  f.me.sw = true;
  save();
}

// ------------------------------------------------------------------------------------------------ Anritt
const NEAR = 11, AWAY = 13, TURN = 50, GALLOP = pace(WALK, 1.42), CANTER = pace(WALK, 1.15);
/** Anreiten: heran, die Lanze einlegen, hindurch, ein Stück fort, wenden – und von vorn. */
export function charge(f, now) {
  const { target, mount: horse } = f, p = horse.location, q = target.location, dx = q.x - p.x, dz = q.z - p.z, far = Math.hypot(dx, dz) || 1, r = f.ride ??= { phase: "far" };
  const last = r.at, speed = last && now > r.t ? Math.hypot(p.x - last.x, p.z - last.z) / (now - r.t) * 20 : 0;
  r.at = p;
  r.t = now;
  r.speed = speed;
  if (r.phase === "far") {
    hands(f, far < 20 ? 5 : 0);
    if (far <= NEAR && far > 4) Object.assign(r, { phase: "charge", until: now + 60, goal: beyond(f, q, dx / far, dz / far), struck: false });
    else if (far <= 4) flee(f, r, p, q, now);
    else if (go(f, target, { speed: CANTER, reach: NEAR - 1 }) === "stuck") giveUp(f, true);
    return far > NEAR + 6 ? 8 : 3;
  }
  if (r.phase === "charge") {
    hands(f, 5);
    // das Ziel weicht aus: ein wenig nachlenken, solange es noch vor ihm ist
    if (!r.struck && far > 2.5) r.goal = beyond(f, q, dx / far, dz / far);
    const state = go(f, r.goal, { speed: GALLOP, reach: 1.5 });
    if (!r.struck && gap(horse, target) < 2.4 && Math.abs(q.y - p.y) < 2.5) {
      r.struck = true;
      lance(f, target, Math.max(speed, 5));
    }
    if (state !== "going" || now > r.until) flee(f, r, p, q, now);
    return 3;                                                              // so schnell, dass er sonst vorbeireitet
  }
  hands(f, 0);
  if (go(f, r.goal, { speed: CANTER, reach: 1.8 }) !== "going" || now > r.until) r.phase = "far";
  return 8;
}
riding.charge = charge;
/** Wohin er reitet, wenn er durch sein Ziel hindurchreitet. */
function beyond(f, q, ux, uz) {
  const goal = { x: q.x + ux * 7, y: q.y, z: q.z + uz * 7 };
  return groundY(f.entity.dimension, goal, 3, 7) === undefined ? { x: q.x + ux * 2, y: q.y, z: q.z + uz * 2 } : goal;
}
/** Hindurch und ein Stück fort, dorthin, wo auch Boden ist – sonst suchte das Ross einen Weg, den es nicht gibt. */
function flee(f, r, p, q, now) {
  const dx = p.x - q.x, dz = p.z - q.z, d = Math.hypot(dx, dz) || 1, { dimension } = f.entity;
  let goal;
  for (let i = 0; i < 6; i++) {
    const a = (Math.random() - 0.5) * (1.2 + i * 1.2), ux = dx / d * Math.cos(a) - dz / d * Math.sin(a), uz = dx / d * Math.sin(a) + dz / d * Math.cos(a), long = i < 4 ? AWAY : AWAY / 2;
    goal = { x: q.x + ux * long, y: p.y, z: q.z + uz * long };
    if (groundY(dimension, goal, 3, 7) !== undefined) break;
  }
  Object.assign(r, { phase: "away", until: now + TURN, goal });
}
/** Der Stoß: Grundschaden und 1,3 Punkte je Block in der Sekunde; ab 5,5 stößt er zurück, ab 8 wirft er aus dem Sattel. */
export function lance(f, target, speed) {
  if (!strike(f, target, Math.floor(speed * 1.3))) return false;
  sound(f.entity.dimension, "item.spear.hit", target.location, { volume: 1 });
  if (speed > 5.5) push(target, f.entity.location, 0.9, 0.35);
  if (speed > 8) mountBelow(target)?.getComponent("minecraft:rideable")?.ejectRider(target);
  return true;
}

// Das Ross: kein Beschuss aus den eigenen Reihen; wer im Sattel sitzt, erstickt nicht unter einem niedrigen Durchgang
onDamage("Schlachtross", 6, hit => {
  if (hit.cause === "suffocation" && mountBelow(hit.target)?.typeId === HORSE) hit.cancel = true;
  if (hit.target.typeId !== HORSE || !hit.attacker) return;
  const rider = riders(hit.target)[0], side = rider ? sideOf(rider) : sideOf(hit.target);
  if (allied(side, sideOf(hit.attacker))) hit.cancel = true;
});
/** Rosse der fremden Reiche (seit 2.0) -> so lange (Ticks) warten sie schon ohne Reiter. Wer sich in den leeren Sattel schwingt, dem gehört das Ross; nach drei Minuten läuft es davon. */
const FOREIGN = "kaw:foreign", STRAY = 3600, foreign = new Map();
export function conscript(horse, cloth) {
  drape(horse, cloth);
  horse.setDynamicProperty(FOREIGN, true);
  foreign.set(horse, 0);
}
every(60, () => {
  for (const [horse, alone] of foreign) {
    if (!horse.isValid) {
      foreign.delete(horse);                                               // (fort oder nicht geladen: Beim Laden meldet es sich wieder)
      continue;
    }
    const [rider] = riders(horse);
    if (rider?.typeId === "minecraft:player") {
      horse.setDynamicProperty(FOREIGN);
      foreign.delete(horse);
      giveBeast(horse, rider);
    } else if (rider || horse.getComponent("minecraft:leashable")?.isLeashed) foreign.set(horse, 0);
    else if (alone + 60 <= STRAY) foreign.set(horse, alone + 60);
    else {
      particle(horse.dimension, "poof", { ...horse.location, y: horse.location.y + 1 }, { count: 20, spread: 0.7, speed: 0.02 });
      foreign.delete(horse);
      horse.remove();
    }
  }
}, "Herrenlose Rosse");
/** Fällt der Reiter, ist sein Ross wieder ein Pferd wie andere: Es grast, lässt sich lenken und gehört seinem Herrn. */
export function release(horse, lord) {
  if (!horse?.isValid || !alive(horse)) return;
  horse.triggerEvent("kaw:free");
  horse.setDynamicProperty(RIDER);
  const player = lord && world.getEntity(lord);
  if (player?.isValid) giveBeast(horse, player);
}
world.afterEvents.entityDie.subscribe(({ deadEntity }) => {
  const f = fighterOf(deadEntity);
  if (f?.mount?.isValid && (f.me?.o || f.w)) release(f.mount, f.me?.o);
  // (ein gefallenes Ross steht nicht irgendwo und wartet: Ein neues gibt es am Feldherrentisch)
  const rider = deadEntity && Object.values(roster()).find(me => me.st === deadEntity.id);
  if (rider) delete rider.st, save();
});
// Auch wenn er entlassen wird – sonst bliebe es für immer „geritten“: Es graste nicht, flöhe nicht und ließe sich nicht lenken
on("riderless", ({ horse, lord }) => release(horse, lord));
// Es war in entladenem Land: Hat sein Reiter längst ein anderes, ist es fort; gibt es ihn nicht mehr (entlassen, gefallen), ist es wieder ein Pferd wie andere
kind(HORSE, { load(horse) {
  if (horse.getDynamicProperty(FOREIGN)) foreign.set(horse, 0);
  const lord = horse.getDynamicProperty(RIDER) && horse.getDynamicProperty("kaw:owner"), men = lord ? Object.values(roster()) : [], late = men.find(me => me.os?.includes(horse.id));
  if (late) {
    late.os = late.os.filter(id => id !== horse.id);
    if (!late.os.length) delete late.os;
    save();
    soon(() => horse.isValid && horse.remove(), "Überzähliges Ross");       // (nicht gleich: Andere sehen es sich im selben Augenblick noch an)
  } else if (lord && !men.some(me => me.st === horse.id)) release(horse, lord);
} });
