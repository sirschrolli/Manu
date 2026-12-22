// Die Bürger: wer sie sind (ein Eintrag in der Siedlung und ein Wesen in der Welt) und wie ihr Tag aussieht. Morgens essen sie, dann gehen sie an
// die Arbeit (jobs/*.js), nach Feierabend treffen sie sich am Banner oder beim Wirt, abends gehen sie nach Hause und schlafen.
import { system } from "@minecraft/server";
import { look, pose } from "../core/body.js";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { bodyOf, everyBody, face, go, mind, nudge, quit, rethink, stroll } from "../core/mind.js";
import { kind } from "../core/kinds.js";
import { actionbar, t, tell } from "../core/text.js";
import { raining } from "../core/sky.js";
import { dist, flat, pick } from "../core/vec.js";
import { HURRY, RUN, STROLL, seen, standNear, standable } from "../core/walk.js";
import { settle } from "./beds.js";
import { alarm, food, meal, pace, raiseAlarm } from "./life.js";
import { bounds, planOf, spot } from "./plans.js";
import { addReputation } from "./reputation.js";
import { A, P, awake, clock, contains, count, dimensionOf, hasWork, having, key, nextNumber, now, person, rules, rulersOnline, same, save, tier, today, town as townById, towns, workplaceOf,
  freeBeds, freeWorkplace } from "./state.js";
import { eat, eaten, pantry, storeAll } from "./storage.js";
import { CAMP, DAY, GAIN, JOBS, jobName, newName } from "./types.js";

export const CITIZEN = "kingdomsatwar:citizen";

// ------------------------------------------------------------------------------------------------ Körper
/** Was jemand in der Hand hält (Kennung oder undefined). */
export function hold(body, id) {
  if (body.held === id) return;
  body.held = id;
  body.entity.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${id ?? "air"}`);
}
/** Liegen, sitzen oder aufstehen: „lie“, „sit“, undefined. */
export function rest(body, how) {
  const n = how === "lie" ? 1 : how === "sit" ? 2 : 0;
  if (body.resting === n) return;
  body.resting = n;
  body.entity.setProperty("kingdomsatwar:rest", n);
}
/** Eine Handbewegung: „work“ (hacken, hämmern, setzen), „eat“, „wave“. */
export function gesture(entity, name) {
  try {
    entity.playAnimation(`animation.kaw.people.${name}`, { blendOutTime: 0.1, controller: "kaw_people" });
  } catch {
    // zu weit weg
  }
}
export const say = (body, sort, volume = 0.7) => {
  const woman = body.me?.look === 2;
  sound(body.entity.dimension, `kaw.entity.human_${woman ? "female" : "male"}.${sort}`, body.entity.location, { volume, pitch: 0.95 + Math.random() * 0.1 });
};

/** Alle wachen Bürger einer Siedlung. */
export const citizensOf = town => everyBody(CITIZEN).filter(b => b.town?.id === town.id);
export const bodyOfPerson = me => everyBody(CITIZEN).find(b => b.me?.id === me.id);

// ------------------------------------------------------------------------------------------------ Kommen und Gehen
export const besideBanner = town => {
  const at = P(town.banner);
  return standNear(dimensionOf(town), at, { from: 1, to: 5, up: 2, down: 3 }) ?? { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 };
};

/** Ein neuer Bürger; `undefined`, wenn das Banner nicht geladen ist. */
export function spawnCitizen(town, job) {
  if (!town.up || !awake(town)) return undefined;
  const lookNumber = Math.floor(Math.random() * 3), at = besideBanner(town), dimension = dimensionOf(town);
  const me = { id: nextNumber(), job, look: lookNumber, name: newName(lookNumber, town.people.map(p => p.name)), fed: today() };
  const place = JOBS[job].place && freeWorkplace(town, job);
  if (place) me.work = key(place.at);
  town.people.push(me);
  embody(town, me, at);
  settle(town);
  for (let i = 0; i < 8; i++) particle(dimension, "minecraft:villager_happy", { x: at.x + Math.random() - 0.5, y: at.y + 0.5 + Math.random() * 1.2, z: at.z + Math.random() - 0.5 });
  return me;
}

/** Gibt einem Eintrag (wieder) einen Körper. */
function embody(town, me, at) {
  const entity = dimensionOf(town).spawnEntity(CITIZEN, at, { initialRotation: Math.random() * 360 });
  me.e = entity.id;
  entity.nameTag = me.name;
  entity.setDynamicProperty("kaw:town", town.id);
  entity.setDynamicProperty("kaw:citizen", me.id);
  look(entity, `${me.job}/${me.look}`);
  save();
  rethink(entity);
  return entity;
}

/** Was er bei sich trägt, kommt ins Lager (oder fällt vor seine Füße). */
export function unload(town, me, at) {
  const goods = Object.entries(me.bag ?? {}).filter(([, n]) => n > 0), mat = me.mat ?? [0, 0, 0];
  delete me.bag;
  delete me.mat;
  const all = [...goods, ["minecraft:oak_planks", mat[0]], ["minecraft:cobblestone", mat[1]], ["minecraft:iron_ingot", mat[2]]].filter(([, n]) => n > 0);
  if (all.length && awake(town)) storeAll(town, all, at);
}

/** Entlassen: Er geht sofort – oder, wenn er gerade nicht geladen ist, sobald man ihn wieder sieht. */
export function dismiss(town, me) {
  const body = bodyOfPerson(me);
  unload(town, me, body?.entity.location ?? P(town.banner));
  town.people.splice(town.people.indexOf(me), 1);
  if (body) {
    const at = body.entity.location;
    for (let i = 0; i < 8; i++) particle(body.entity.dimension, "minecraft:basic_smoke_particle", { x: at.x + Math.random() - 0.5, y: at.y + Math.random() * 1.8, z: at.z + Math.random() - 0.5 });
    body.entity.remove();
  }
  settle(town);
}

// Bürger, deren Wesen verschwunden ist (Befehl, Absturz), bekommen einen neuen Körper; wer zu weit weg ist, wird geholt.
export function gatherStrays(town) {
  if (!town.up || !awake(town)) return;
  const dimension = dimensionOf(town);
  for (const me of town.people) {
    const body = bodyOfPerson(me);
    if (body) {
      me.gone = 0;
      const p = body.entity.location;
      if (flat(p, P(town.banner)) > 128 && !town.buildings.some(b => flat(p, P(b.at)) < 128)) body.entity.teleport(besideBanner(town));
      me.at = A(p);
      continue;
    }
    const last = me.at ? P(me.at) : P(town.banner);
    if (!dimension.isChunkLoaded(last)) continue;
    // sein letzter Ort ist geladen, aber er ist nicht da: nach einer Minute gilt er als verschwunden
    me.gone = (me.gone ?? 0) + 1;
    if (me.gone > 6) {
      me.gone = 0;
      embody(town, me, besideBanner(town));
    }
  }
}

// ------------------------------------------------------------------------------------------------ Der Tag
/** Beruf -> Aufgabe: jobs/*.js melden sich hier an. */
export const jobTasks = {};

export const workUntil = me => (me.job === "builder" ? DAY.builderEnd : DAY.end);
export const workHours = (me, at = clock()) => at >= DAY.work && at < workUntil(me);
export const bedtime = (at = clock()) => at >= DAY.home && at < DAY.wake;
/** Wer hungert, arbeitet nicht; nur der Bauer erntet weiter, und der Baumeister baut langsamer. */
export const tooHungry = me => !!me.hungry && me.job !== "farmer" && me.job !== "builder";

/** Warum er gerade nicht arbeitet (Schlüssel wie in Java) oder undefined. */
export function idleReason(town, me, body = bodyOfPerson(me)) {
  if (me.rebel) return undefined;
  if (body?.hurtUntil > system.currentTick) return "wounded";
  if (alarm(town)) return "alarm";
  if (tooHungry(me)) return "hungry";
  if (!workHours(me)) return !me.bed && bedtime() && tier(town) !== CAMP ? "no_bed" : "off";
  if (!me.work && JOBS[me.job].place) return "no_workplace";
  if (me.job === "builder" && !town.sites.length) return "no_project";
  return body?.idle;
}

function adopt(entity) {
  const town = townById(entity.getDynamicProperty("kaw:town")), me = town && person(town, entity.getDynamicProperty("kaw:citizen"));
  if (!town) return { me: undefined, town: undefined };                   // aus einem Ei: Er gehört niemandem und spaziert nur
  if (!me || me.e && me.e !== entity.id && bodyOfPerson(me)) {
    system.run(() => entity.isValid && entity.remove());                  // entlassen, oder es gibt ihn schon
    return undefined;
  }
  me.e = entity.id;
  entity.setProperty("kingdomsatwar:rest", 0);
  entity.setProperty("kingdomsatwar:poses", 0);
  return { me, town, held: null, resting: 0 };
}

function decide(body) {
  const { me, town, entity } = body;
  if (!me) return ["spazieren", function* () { yield* stroll(body, entity.location, 8); }];
  if (!town.people.includes(me)) {
    system.run(() => entity.isValid && entity.remove());
    return ["fort", function* () { yield 200; }];
  }
  body.pace = pace(town, me);
  freeFromWall(body);
  if (me.rebel) return ["aufstand", rebel];
  if (body.hurtUntil > system.currentTick || alarm(town)) return ["verstecken", hide];
  if (body.ceremony > system.currentTick) return ["krönung", attend];
  if (body.customer?.until > system.currentTick) return ["bedienen", serve];
  const at = clock();
  if (bedtime(at)) return ["schlafen", sleep];
  breakfast(body);
  if (workHours(me, at) && !tooHungry(me)) return [`arbeit ${me.job}`, jobTasks[me.job] ?? idleAbout];
  if (at >= workUntil(me)) return ["feierabend", gather];
  return ["pause", idleAbout];
}
mind(CITIZEN, { adopt, decide });

/** Steckt sein Kopf in einem Block (jemand hat ihn eingemauert)? Dann tritt er auf den nächsten freien Platz. */
function freeFromWall(body) {
  const { entity } = body, p = entity.location, head = entity.dimension.getBlock({ x: p.x, y: p.y + 1.5, z: p.z });
  if (body.resting || !head || head.isAir || standable(entity.dimension, { x: p.x, y: Math.floor(p.y + 0.3), z: p.z })) return;
  const feet = entity.dimension.getBlock({ x: p.x, y: p.y + 0.3, z: p.z });
  if (feet?.isAir && standable(entity.dimension, { x: p.x, y: Math.floor(p.y) - 1, z: p.z })) return;
  const spot = standNear(entity.dimension, p, { to: 4, up: 4, down: 3 });
  if (spot) entity.teleport(spot);
}

/** Jeder nimmt sich am Morgen eine Mahlzeit aus dem Lager. */
function breakfast(body) {
  const { me, town } = body, day = today();
  if (me.fed === undefined || me.fed > day) me.fed = day;
  if (me.fed >= day) {
    if (me.hungry) delete me.hungry, save();
    return;
  }
  if (body.nextMeal > system.currentTick) return;
  body.nextMeal = system.currentTick + 100;
  const need = meal(town);
  if (pantry(town) >= need && eat(town, need) >= need) {
    eaten(town, need);
    me.fed = day;
    delete me.hungry;
    sound(body.entity.dimension, "random.eat", body.entity.location, { volume: 0.6 });
    gesture(body.entity, "eat");
    save();
  } else if (!me.hungry) {
    me.hungry = true;
    save();
  }
}

/** Neben dem eigenen Bett (oder undefined). */
export function bedside(town, me) {
  if (!me.bed) return undefined;
  const at = P(me.bed);
  return standNear(dimensionOf(town), at, { from: 1, to: 2, up: 0, down: 1 });
}

function* sleep(body) {
  const { me, town, entity } = body;
  hold(body, undefined);
  if (!me.bed) {
    // im Lager schläft man am Banner auf dem Boden
    const at = besideCamp(town, me);
    yield* go(body, at, { speed: HURRY, reach: 0.8 });
    while (clock() < DAY.sleep) yield 40;
    try {
      rest(body, "sit");
      while (true) yield* heal(body, 100);
    } finally {
      if (entity.isValid) rest(body);
    }
  }
  const bed = P(me.bed), side = bedside(town, me);
  // sehr spät noch unterwegs: Dann kommt er gleich ins Bett
  if (clock() >= DAY.late && side) entity.teleport(side);
  else yield* go(body, side ?? bed, { speed: HURRY, reach: side ? 0.6 : 1.8 });
  while (clock() < DAY.sleep) {
    yield 40;
  }
  const block = entity.dimension.getBlock(bed);
  if (block?.typeId !== "minecraft:bed") {
    nudgeBeds(town);
    while (true) yield 100;
  }
  // auf die Mitte des Betts, den Kopf auf dem Kissen: Das Kopfteil steht in Richtung der Nummer (0 Süden, 1 Westen, 2 Norden, 3 Osten)
  const direction = block.permutation.getState("direction") ?? 0, [dx, dz] = [[0, 1], [-1, 0], [0, -1], [1, 0]][direction];
  const lying = { x: bed.x + 0.5 - dx * 0.5, y: bed.y + 0.5625, z: bed.z + 0.5 - dz * 0.5 }, yaw = Math.atan2(dx, -dz) * 180 / Math.PI;
  try {
    entity.teleport(lying, { rotation: { x: 0, y: yaw } });
    rest(body, "lie");
    while (true) {
      yield* heal(body, 60);
      if (dist(entity.location, lying) > 0.6) entity.teleport(lying, { rotation: { x: 0, y: yaw } });
    }
  } finally {
    if (entity.isValid) {
      rest(body);
      const up = bedside(town, me);
      if (up) entity.teleport(up);
    }
  }
}
function nudgeBeds(town) {
  system.runTimeout(() => settle(town), 20);
}
/** Wer noch kein Haus hat, lagert rund um das Banner – jeder an seinem Platz. */
function besideCamp(town, me) {
  const i = town.people.indexOf(me), a = i * 2.4, at = P(town.banner);
  return standNear(dimensionOf(town), { x: at.x + 0.5 + Math.cos(a) * 2.8, y: at.y, z: at.z + 0.5 + Math.sin(a) * 2.8 }, { to: 3, up: 2, down: 3 }) ?? besideBanner(town);
}

function* heal(body, ticks) {
  const health = body.entity.getComponent("minecraft:health");
  if (health && health.currentValue < health.effectiveMax) health.setCurrentValue(Math.min(health.effectiveMax, health.currentValue + 1));
  yield ticks;
}

function* hide(body) {
  const { me, town, entity } = body;
  hold(body, undefined);
  // im Schacht ist ein Bergmann sicher
  const work = workplaceOf(town, me);
  if (me.job === "miner" && work && entity.location.y < work.at[1] - 3) {
    while (true) yield* heal(body, 100);
  }
  yield* go(body, bedside(town, me) ?? besideBanner(town), { speed: RUN, reach: 1.2 });
  while (true) yield* heal(body, 60);
}

/** Bei der Krönung seines Herrn steht jeder an seinem Platz. */
function* attend(body) {
  yield* go(body, body.ceremonySpot, { speed: HURRY, reach: 0.8 });
  face(body.entity, { x: body.ceremonySpot.x, y: 0, z: body.ceremonySpot.z + 8 });
  while (true) yield 20;
}

function* serve(body) {
  while (body.customer?.until > system.currentTick) {
    const { player } = body.customer;
    if (!player.isValid || flat(player.location, body.entity.location) > 8) break;
    face(body.entity, player.location);
    yield 10;
  }
  body.customer = undefined;
}

function* idleAbout(body) {
  hold(body, undefined);
  yield* stroll(body, P(body.town.banner), 6);
}

function* gather(body) {
  const { me, town, entity } = body;
  hold(body, undefined);
  const rain = raining(entity);
  let place = (rain || Math.random() < 0.25) && inTavern(town);
  if (!place && rain) place = bedside(town, me);
  if (!place) {
    const a = Math.random() * Math.PI * 2, r = 3 + Math.random() * 4, at = P(town.banner);
    place = standNear(entity.dimension, { x: at.x + 0.5 + Math.cos(a) * r, y: at.y, z: at.z + 0.5 + Math.sin(a) * r }, { to: 2, up: 2, down: 2 });
  }
  if (place) yield* go(body, place, { speed: STROLL, reach: 1.2 });
  // ein Schwatz mit dem Nächsten
  const other = citizensOf(town).filter(b => b !== body && dist(b.entity.location, entity.location) < 4)[0];
  if (other) {
    face(entity, other.entity.location);
    if (Math.random() < 0.3) gesture(entity, "wave");
  }
  yield 300 + Math.floor(Math.random() * 300);
}

function inTavern(town) {
  const tavern = having(town, "tavern")[0];
  if (!tavern) return undefined;
  const work = planOf(tavern).work, at = spot(tavern, work), dimension = dimensionOf(town), box = bounds(tavern);
  if (!dimension.isChunkLoaded(at)) return undefined;
  const target = { x: at.x + Math.floor(Math.random() * 7) - 3, y: at.y, z: at.z + Math.floor(Math.random() * 7) - 3 };
  return standNear(dimension, target, { to: 2, up: 0, down: 0, ok: (x, y, z) => x > box.x0 && x < box.x1 && z > box.z0 && z < box.z1 });
}

/** Im Aufstand: siehe reign.js. */
export const uprising = { task: function* () { yield 100; } };
function* rebel(body) {
  yield* uprising.task(body);
}

// ------------------------------------------------------------------------------------------------ Schaden: Ungeheuer und Unfälle töten keinen Bürger
const REST = 1200;
const ENEMIES = ["kaw_realm", "kaw_bandit", "kaw_soldier"];

onDamage("Bürger", 280, event => {
  const { target } = event;
  if (target?.typeId !== CITIZEN) return;
  const body = bodyOf(target), attacker = event.attacker;
  if (event.cause === "suffocation" || event.cause === "contact") event.cancel = true;     // eingemauert: decide setzt ihn gleich ins Freie
  if (!body?.me || event.cancel) return;
  if (attacker?.isValid && attacker !== target) system.run(() => raiseAlarm(body.town, target, attacker));
  if (body.me.rebel) return;
  const mortal = attacker?.isValid && (attacker.typeId === "minecraft:player" || ENEMIES.some(family => attacker.matches({ families: [family] })));
  if (mortal || event.amount < event.health) return;
  event.cancel = true;
  system.run(() => escape(body));
});

/** Schwer verletzt: Er rettet sich nach Hause und arbeitet nach einer Minute weiter. */
function escape(body) {
  const { entity, me, town } = body;
  if (!entity.isValid) return;
  const at = entity.location;
  for (let i = 0; i < 10; i++) particle(entity.dimension, "minecraft:basic_smoke_particle", { x: at.x + Math.random() - 0.5, y: at.y + Math.random() * 1.6, z: at.z + Math.random() - 0.5 });
  entity.extinguishFire(false);
  entity.getComponent("minecraft:health")?.setCurrentValue(4);
  quit(body);
  body.hurtUntil = system.currentTick + REST;
  entity.teleport(bedside(town, me) ?? besideBanner(town));
  entity.addEffect("regeneration", REST, { amplifier: 0, showParticles: false });
  nudge(body);
  if (!(body.told > system.currentTick)) {
    body.told = system.currentTick + REST;
    for (const player of rulersOnline(town)) tell(player, "§6", t("message.kingdomsatwar.town.citizen_wounded", me.name, jobName(me.job)));
  }
}

kind(CITIZEN, {
  die(entity, event) {
    const town = townById(entity.getDynamicProperty("kaw:town")), me = town && person(town, entity.getDynamicProperty("kaw:citizen"));
    if (!me) return;
    town.people.splice(town.people.indexOf(me), 1);
    unload(town, me, entity.location);
    town.life.griefDay = today();
    settle(town);
    for (const player of rulersOnline(town)) tell(player, "§c", t("message.kingdomsatwar.town.citizen_died", me.name, jobName(me.job), town.name));
    const killer = event.damageSource.damagingEntity;
    if (killer?.typeId === "minecraft:player" && rules(town, killer.id)) addReputation(killer, GAIN.murder);
  },
});

/** Was er gerade tut, als Satz für die Leiste über dem Inventar. */
export function status(body) {
  const { me, town, doing } = body, reason = idleReason(town, me, body);
  const activity = reason && doing !== "schlafen" ? t(`citizen.kingdomsatwar.idle.${reason}`) : t(`citizen.kingdomsatwar.activity.${doing === "schlafen" ? "sleeping" : me.hungry ? "hungry" : doing?.startsWith("arbeit") ? "working" : "idle"}`);
  return t("message.kingdomsatwar.citizen.status", me.name, jobName(me.job), town.name, activity);
}

export { actionbar, contains, count, food, freeBeds, hasWork, now, pick, pose, same, seen, towns };
