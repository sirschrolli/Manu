// Vögel (SoaringBird in Java): Rabe, Eule, Brieftaube, Sturmmöwe, Flamingo – und der Greif, der genauso fliegt, nur größer.
// Wild kreisen sie in weiten Bögen, landen nach einer Weile an einem guten Platz, picken, fliegen wieder auf – und fliehen vor jedem, der ihnen
// aufrecht zu nahe kommt. Zahm bleiben sie bei ihrem Herrn: zu Fuß, wenn er nah ist, sonst fliegen sie nach, kreisen über ihm, solange er selbst
// in der Luft ist, und landen neben ihm. Wer mit ihm kämpft, den fliegen sie an.
//
//   bird(ids, { cruise, radius, height, air: [min, spread], ground: [min, spread],   Tempo (Blöcke je Tick), Kreise, wie lange oben und unten
//     flee, follow, flight, landing, circle, turn, spot: (typ, block) => Wert,        Abstände (Blöcke), Wende (Grad je Tick), guter Landeplatz
//     treetops, high, water, flap: [klang, lautstärke], cry, peck, beak: [schaden, pause],  Wipfel, lieber erhöht, Wasser, Klänge und Gesten, Schnabelhieb
//     busy: state => bool, task: state => bool });                                    eigene Vorhaben (jeden Tick in der Luft; wahr: übernommen)
import { world } from "@minecraft/server";
import { play, pose, hasPose } from "../core/body.js";
import { alive, hurt } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { every, report } from "../core/time.js";
import { chance, dist, facing, flat, norm, rand } from "../core/vec.js";
import { footing } from "../world/ground.js";
import { isTame, mayFight, ownerId, presentOwner } from "./bond.js";
import { creatureOf, intruder } from "./creatures.js";
import { FOLLOW, SIT, isYoung, modeOf } from "./pets.js";
import { mountOf, passengers, ridingOn } from "./ride.js";
import { onFight } from "./targets.js";
import { forgetFlight, groundAt, onFloor, seldom, settle, steer } from "./wings.js";

const kinds = new Map();
/** Wer gerade in der Luft ist: nur sie rechnen jeden Tick. */
const flying = new Map();

export const isBird = entity => kinds.has(entity?.typeId);
const kindOf = state => kinds.get(state.pet.typeId);
export function bird(ids, k) {
  for (const id of [ids].flat()) kinds.set(id, { turn: 12, flee: 5, follow: 5, flight: 10, landing: 1.6, circle: 2.2, ease: 0.14, ...k });
}
/** Heller Tag – für einen Vogel, der sonst döst oder ruht. */
export const isDay = () => {
  const time = world.getTimeOfDay();
  return time < 12600 || time > 23400;
};

const budget = ([min, spread]) => min + Math.random() * spread;
const call = (state, volume = 0) => {
  const { cry } = kindOf(state);
  if (cry) play(state.pet, cry, volume ? {} : {});
};
export const cry = call;
const SONG = { raven: "caw", owl: "hoot", carrier_pigeon: "coo" };
/** Er pickt den Bissen aus der Hand und gibt dabei leise und hell Laut (Java: CompanionBird.eatFromHand). */
export function pecks({ pet }) {
  const name = pet.typeId.split(":")[1];
  play(pet, "peck", { quiet: true });
  if (SONG[name]) sound(pet.dimension, `entity.${name}.${SONG[name]}`, pet.location, { volume: 0.5, pitch: rand(0.96, 1.44) });
}

// ------------------------------------------------------------------------------------------- Auf und nieder
const goGround = (state, mode = modeOf(state.pet)) => state.pet.triggerEvent(!isTame(state.pet) ? "kaw:be_wild" : mode === SIT ? "kaw:be_sit" : "kaw:be_follow");
/** Schwingt sich auf. `leap`: wie kräftig er abspringt. */
export function takeOff(state, leap = 0.42) {
  const { pet } = state, k = kindOf(state);
  if (state.air || isYoung(pet)) return false;
  const ahead = facing(pet.getRotation().y);
  Object.assign(state, { air: true, airTicks: 0, airBudget: budget(k.air), spot: undefined, tries: 0 });
  pet.triggerEvent("kaw:be_flying");
  pose(pet, "fly", true);
  if (k.rest) pose(pet, k.rest, false);
  k.stirred?.(state);
  forgetFlight(state);
  state.v = { x: ahead.x * 0.15, y: leap, z: ahead.z * 0.15 };
  pet.applyImpulse(state.v);
  if (!state.anchor || flat(state.anchor, pet.location) > 64) state.anchor = { ...pet.location };
  state.circle = undefined;
  flying.set(pet.id, state);
  if (k.flap) sound(pet.dimension, k.flap[0], pet.location, { volume: k.flap[1], pitch: rand(0.95, 1.15) });
  return true;
}
/** Setzt auf. */
export function land(state) {
  const { pet } = state, k = kindOf(state);
  Object.assign(state, { air: false, groundTicks: 0, groundBudget: budget(k.ground), spot: undefined, foe: undefined });
  flying.delete(pet.id);
  forgetFlight(state);
  pose(pet, "fly", false);
  goGround(state);
  if (k.rest && isTame(pet)) pose(pet, k.rest, modeOf(pet) === SIT);
  k.landed?.(state);
}
/** Für `load`: War er beim Speichern in der Luft? */
export function wake(state) {
  const k = kindOf(state);
  Object.assign(state, { air: false, groundTicks: 0, groundBudget: budget(k.ground) });
  if (!hasPose(state.pet, "fly") || passengers(state.pet).length) return;
  Object.assign(state, { air: true, airTicks: 0, airBudget: budget(k.air), anchor: { ...state.pet.location } });
  flying.set(state.pet.id, state);
}
/** Für `order`: Befehl eines Herrn – in der Luft landet er dafür erst. */
export function birdOrder(state, mode) {
  if (state.seldom) state.seldom.owner = state.seldom.tame = undefined;
  if (state.air) state.pet.setProperty("kingdomsatwar:mode", mode);
  else goGround(state, mode);
}

/** Setzt er auf? Er zählt ein paar Ticks, damit ein Streifen über den Boden noch keine Landung ist. */
function touches(state, gap = 0.2) {
  state.touch = onFloor(state.pet, gap, state) || state.pet.isInWater && kindOf(state).water ? (state.touch ?? 0) + 1 : 0;
  return state.touch > 1;
}
const go = (state, target, factor, more) => {
  const k = kindOf(state);
  return steer(state.pet, state, target, k.cruise * factor, { turn: k.turn, ease: k.ease, slow: 3, lowest: 0.25, ...more });
};

// ------------------------------------------------------------------------------------------- Wild in der Luft
/** Weite Kreise um einen Mittelpunkt, der ab und zu wandert. */
function soar(state) {
  const { pet } = state, k = kindOf(state), c = state.anchor;
  if (!state.circle) state.circle = { a: Math.atan2(pet.location.z - c.z, pet.location.x - c.x), r: k.radius * rand(0.7, 1.3), h: k.height * rand(0.8, 1.3), way: chance(0.5) ? 1 : -1 };
  const { circle } = state;
  circle.a += circle.way * k.cruise / Math.max(4, circle.r) * 1.1;
  const x = c.x + Math.cos(circle.a) * circle.r, z = c.z + Math.sin(circle.a) * circle.r;
  if (state.airTicks % 5 === 0 || circle.floor === undefined) circle.floor = Math.max(groundAt(pet.dimension, { x, y: pet.location.y, z }), groundAt(pet.dimension, pet.location));
  go(state, { x, y: Math.max(circle.floor + circle.h * 0.6, c.y + circle.h) + Math.sin(circle.a * 2) * 1.5, z }, 1);
  if (chance(1 / 600)) {
    state.anchor = { x: c.x + rand(-18, 18), y: c.y, z: c.z + rand(-18, 18) };
    circle.r = k.radius * rand(0.7, 1.3);
  }
}

const LEAVES = /leaves|_log$|_wood$|mushroom_block/;
/** Ein Platz zum Landen: jeden Tick zwei Versuche, nach einem Dutzend der beste. */
function seek(state) {
  const { pet } = state, k = kindOf(state), r = 14, { dimension } = pet;
  for (let i = 0; i < 2; i++) {
    const x = Math.floor(pet.location.x + rand(-r, r)), z = Math.floor(pet.location.z + rand(-r, r));
    try {
      // (`getTopmostBlock` sähe durch Laub und Wasser hindurch: Dann fände keine Eule einen Wipfel und kein Flamingo einen Teich)
      let ground = footing(dimension, { x, y: Math.min(dimension.heightRange.max - 1, Math.floor(pet.location.y) + 24), z }, 120);
      if (!k.treetops) for (let n = 0; ground && n < 24 && LEAVES.test(ground.typeId); n++) ground = ground.below();
      if (!ground || ground.isAir) continue;
      const value = k.spot(ground.typeId, ground);
      if (value === undefined) continue;
      const score = value - dist(ground.location, pet.location) ** 2 * 0.01 + Math.random() + (k.high ? (ground.y - groundAt(dimension, pet.location)) * k.high : 0);
      if (!state.best || score > state.best.score) state.best = { score, x: x + 0.5, y: ground.y + (ground.isLiquid ? 0.9 : 1), z: z + 0.5 };
    } catch {
      // dort ist nichts geladen
    }
  }
  if (++state.tries < 12) return;
  state.spot = state.best;
  state.best = undefined;
  state.tries = 0;
  if (state.spot) state.airTicks = state.airBudget;
  else state.airBudget += 100;
}
function glideDown(state) {
  const { pet, spot } = state, far = flat(spot, pet.location);
  if (far > 3) go(state, { x: spot.x, y: spot.y + Math.min(8, 2 + far * 0.4), z: spot.z }, 0.9);
  else go(state, { x: spot.x, y: spot.y - 0.1, z: spot.z }, 0.45, { slow: 1.2, lowest: 0.4 });
  if (far < 3 && touches(state) || (state.airTicks > state.airBudget + 560)) land(state);
}

// ------------------------------------------------------------------------------------------- Beim Herrn
export const aloft = owner => !owner.isOnGround && !owner.isInWater && (owner.isGliding || owner.isFlying || !!mountOf(ridingOn(owner))?.air);

/** Holt ihn zu seinem Herrn (er war weit weg). */
export function comeTo(state, owner) {
  const { pet } = state, back = facing(owner.getRotation().y);
  const x = owner.location.x - back.x * 4, z = owner.location.z - back.z * 4;
  const y = Math.max(owner.location.y + 4, groundAt(owner.dimension, { x, y: owner.location.y + 4, z }) + 2);
  if (!pet.tryTeleport({ x, y, z }, { checkForBlocks: true })) pet.tryTeleport(owner.location, { checkForBlocks: true });
  forgetFlight(state);
  if (!state.air) takeOff(state, 0.1);
}
function accompany(state, owner) {
  const { pet } = state, k = kindOf(state), up = seldom(state, "aloft", 5, () => aloft(owner)), far = dist(pet.location, owner.location), to = owner.location;
  if (far > 48) return comeTo(state, owner);
  state.around ??= Math.atan2(pet.location.z - to.z, pet.location.x - to.x);
  if (!up && far < k.flight * 0.65) {                                        // neben ihm landen
    const x = to.x + Math.cos(state.around) * k.landing, z = to.z + Math.sin(state.around) * k.landing;
    go(state, { x, y: seldom(state, "beside", 4, () => groundAt(pet.dimension, { x, y: to.y + 1, z })) - 0.1, z }, 0.6, { slow: 2, lowest: 0.35 });
    if (state.airTicks > 12 && touches(state)) {
      state.around = undefined;
      land(state);
    }
    return undefined;
  }
  state.around += 0.18 / Math.max(1, k.circle);
  const r = k.circle * (up ? 1.5 : 1), x = to.x + Math.cos(state.around) * r, z = to.z + Math.sin(state.around) * r;
  return go(state, { x, y: Math.max(to.y + (up ? 1 : r + 1), seldom(state, "round", 5, () => groundAt(pet.dimension, { x, y: to.y + 3, z })) + 2), z }, far > 16 ? 1.8 : 1.1);
}
function comeDown(state) {
  const { pet } = state;
  go(state, { ...pet.location, y: seldom(state, "below", 5, () => groundAt(pet.dimension, pet.location)) - 0.1 }, 0.5);
  if (touches(state) || state.airTicks > 900) land(state);
}

// ------------------------------------------------------------------------------------------- An der Seite des Herrn kämpfen
/** Fliegt den an, mit dem sein Herr kämpft: heran, zuhacken, ein Stück fort, wieder heran. */
export function face(state, foe) {
  const { pet } = state, k = kindOf(state);
  if (!k.beak || !isTame(pet) || modeOf(pet) !== FOLLOW || isYoung(pet) || state.foe || !mayFight(pet, foe) || passengers(pet).length) return;
  state.foe = foe;
  state.retreat = 0;
  takeOff(state);
  call(state);
}
function harass(state) {
  const { pet, foe } = state, k = kindOf(state), [damage, pause] = k.beak, box = foe.getAABB();
  const head = { x: foe.location.x, y: foe.location.y + box.extent.y * 1.7, z: foe.location.z };
  if (state.retreat > 0) {
    state.retreat--;
    const away = flat(pet.location, head) < 0.01 ? { x: 1, z: 0 } : norm({ x: pet.location.x - head.x, y: 0, z: pet.location.z - head.z });
    return go(state, { x: head.x + away.x * 3, y: head.y + 1.6, z: head.z + away.z * 3 }, 1.2, { look: head, direct: 6 });
  }
  go(state, head, 1.5, { slow: 1.5, direct: 5 });
  const reach = pet.getAABB().extent.x + box.extent.x + 0.7;
  if (dist(pet.location, head) < reach && state.airTicks - (state.hit ?? -99) >= pause) {
    state.hit = state.airTicks;
    state.retreat = 14;
    if (k.peck) play(pet, k.peck);
    hurt(foe, damage, pet);
    k.pecked?.(state, foe);
  }
  return undefined;
}
onFight((player, foe) => {
  for (const pet of player.dimension.getEntities({ location: player.location, maxDistance: 24, families: ["kaw"] })) {
    if (isBird(pet) && ownerId(pet) === player.id && pet.id !== foe.id) face(creatureOf(pet), foe);
  }
});

// ------------------------------------------------------------------------------------------- Der Takt
/** Alle paar Ticks am Boden (für `tick` der Art): fliehen, auffliegen, picken, dem Herrn nachfliegen. */
export function perch(state, owner, step = 10) {
  const { pet } = state, k = kindOf(state);
  if (state.air || passengers(pet).length) return;
  state.groundTicks = (state.groundTicks ?? 0) + step;
  if (isTame(pet)) {
    if (!owner || modeOf(pet) !== FOLLOW || isYoung(pet)) return;
    const far = dist(pet.location, owner.location);
    if (far > 48) return comeTo(state, owner);
    if (far > k.flight || aloft(owner) || owner.location.y - pet.location.y > 4) takeOff(state);
    return;
  }
  if (k.busy?.(state) || isYoung(pet)) return;
  if (k.flee && intruder(pet, k.flee)) {
    if (takeOff(state)) call(state);
    return;
  }
  if (state.groundTicks > (state.groundBudget ??= budget(k.ground)) && (pet.isOnGround || pet.isInWater)) return void takeOff(state);
  if (state.pecks > 0) {
    state.pecks--;
    if (k.peck) play(pet, k.peck);
  } else if (k.peck && pet.isOnGround && chance(step / 200)) state.pecks = 2 + Math.floor(Math.random() * 3);
}

/** Ist niemand da, der ihn sieht? Dann genügt jeder vierte Tick. */
const unseen = state => seldom(state, "unseen", 20, () => !isTame(state.pet) && !everyone().some(p => p.dimension.id === state.pet.dimension.id && dist(p.location, state.pet.location) < 56));
/** Jeden Tick in der Luft. */
function flight(state) {
  const { pet } = state, k = kindOf(state);
  if (unseen(state)) {
    state.skip = ((state.skip ?? 0) + 1) % 4;
    if (state.skip) return;
    state.airTicks += 3;
  }
  if (passengers(pet).length || !alive(pet)) return;
  state.airTicks++;
  if (k.task?.(state)) return;
  if (pet.isInWater) {
    if (k.water && state.airTicks > 20) return void land(state);              // (vom Wasser aus muss er erst einmal hochkommen)
    return go(state, { ...pet.location, y: pet.location.y + 4 }, 1);
  }
  if (seldom(state, "tame", 20, () => isTame(pet))) {
    if (state.foe) {
      if (alive(state.foe) && state.foe.dimension.id === pet.dimension.id && dist(state.foe.location, pet.location) < 32) return harass(state);
      state.foe = undefined;
    }
    const owner = seldom(state, "owner", 8, () => (modeOf(pet) === FOLLOW ? presentOwner(pet) : undefined));
    if (owner?.isValid) return accompany(state, owner);
    return comeDown(state);
  }
  if (state.spot) return glideDown(state);
  if (state.airTicks >= state.airBudget) seek(state);
  return soar(state);
}
every(1, () => {
  for (const [id, state] of flying) {
    if (!state.pet.isValid) {
      flying.delete(id);
      continue;
    }
    try {
      flight(state);
    } catch (error) {
      report("Vogelflug", error);
      if (state.pet.isValid) settle(state.pet, state);
    }
  }
}, "Vögel");
