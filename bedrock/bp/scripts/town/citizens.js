// Die Bürger: wer sie sind (ein Eintrag in der Siedlung und ein Wesen in der Welt) und wie ihr Tag aussieht. Morgens essen sie, dann gehen sie an
// die Arbeit (jobs/*.js), nach Feierabend treffen sie sich am Banner oder beim Wirt, abends gehen sie nach Hause und schlafen.
import { ItemStack, system } from "@minecraft/server";
import { look, pose } from "../core/body.js";
import { ask } from "../core/bus.js";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { bodyOf, everyBody, face, go, mind, nudge, quit, rethink, stroll } from "../core/mind.js";
import { kind } from "../core/kinds.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { clear } from "../core/ray.js";
import { openSky, raining } from "../core/sky.js";
import { report, wait } from "../core/time.js";
import { dist, flat, pick } from "../core/vec.js";
import { HURRY, RUN, STROLL, seen, standNear } from "../core/walk.js";
import { G } from "../data/town_glyphs.js";
import { NotNow, withLoaded } from "../world/load.js";
import { settle } from "./beds.js";
import { reach } from "./doorsteps.js";
import { alarm, food, meal, pace, raiseAlarm } from "./life.js";
import { besideBed, chat, freeFromWall, gesture, heal, hold, menace, rest, say, serve, serving, sleepIn } from "./people.js";
import { bounds, planOf, spot } from "./plans.js";
import { addReputation } from "./reputation.js";
import { A, P, awake, clock, contains, count, dimensionOf, hasWork, having, key, nextNumber, now, person, radius, rules, rulersOnline, same, save, tier, today, town as townById, towns, workplaceOf,
  freeBeds, freeWorkplace } from "./state.js";
import { sign, signed, unsign } from "./signs.js";
import { eat, eaten, pantry, storeAll } from "./storage.js";
import { puff } from "./strokes.js";
import { CAMP, DAY, GAIN, JOBS, jobName, newName } from "./types.js";

export { gesture, hold, rest, say } from "./people.js";
export const CITIZEN = "kingdomsatwar:citizen";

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
  const entity = embody(town, me, at);
  settle(town);
  particle(dimension, "happy_villager", { ...at, y: at.y + 1 }, { count: 14, spread: { x: 0.4, y: 0.6, z: 0.4 } });
  say({ entity, woman: me.look === 2 }, "yes", 0.8);
  return me;
}
/** Er geht: Zurück bleibt eine kleine Wolke. */
const vanish = (entity, count, high, tall) => puff(entity.dimension, { ...entity.location, y: entity.location.y + high }, count, { x: 0.3, y: tall, z: 0.3 }, 0.02);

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
  if (!all.length) return;
  if (awake(town)) return bringIn(town, all, at);
  // (aus der Ferne entlassen, oder er fiel weit draußen: Es kommt ins Lager, sobald wieder jemand dort ist – gatherStrays)
  (town.life.owed ??= []).push(...all);
  save();
}
function bringIn(town, all, at) {
  for (const [id, n] of storeAll(town, all, at)) {
    for (let left = n; left > 0;) {
      const stack = new ItemStack(id);
      stack.amount = Math.min(left, stack.maxAmount);
      if (!(stack.amount > 0)) break;                                     // Luft: siehe storeAll
      left -= stack.amount;
      dimensionOf(town).spawnItem(stack, { x: at.x, y: at.y + 0.5, z: at.z });
    }
  }
}

/** Entlassen: Er geht sofort – oder, wenn er gerade nicht geladen ist, sobald man ihn wieder sieht. */
export function dismiss(town, me) {
  const body = bodyOfPerson(me);
  unload(town, me, body?.entity.location ?? P(town.banner));
  town.people.splice(town.people.indexOf(me), 1);
  if (body) {
    vanish(body.entity, 10, 1, 0.5);
    body.entity.remove();
  }
  settle(town);
}

/** So weit weg vom Banner und von allen Häusern kommt keiner von selbst zurück. */
const astray = (town, p) => flat(p, P(town.banner)) > 128 && !town.buildings.some(b => flat(p, P(b.at)) < 128);
const fetching = new Set();
/** Das Lager ist weit fort gezogen, und jemand steht noch am alten Platz, wo niemand mehr ist: Für ein paar Sekunden ist er geladen, dann kommt er nach (so macht es auch Java). */
function fetch(town, { x, z }) {
  if (fetching.has(town.id)) return;
  fetching.add(town.id);
  const missing = me => astray(town, bodyOfPerson(me)?.entity.location ?? P(me.at ?? town.banner));
  withLoaded(dimensionOf(town), { x0: x - 24, z0: z - 24, x1: x + 24, z1: z + 24 }, async () => {
    for (let i = 0; i < 12 && town.people.some(missing); i++) {
      await wait(20);
      gatherStrays(town);
    }
  }, "umzug").catch(error => error instanceof NotNow || report("Umzug", error)).finally(() => fetching.delete(town.id));
}
// Bürger, deren Wesen verschwunden ist (Befehl, Absturz), bekommen einen neuen Körper; wer zu weit weg ist, wird geholt.
export function gatherStrays(town) {
  if (!town.up || !awake(town)) return;
  const dimension = dimensionOf(town), { owed } = town.life;
  if (owed) {
    delete town.life.owed;
    bringIn(town, owed, P(town.banner));
    save();
  }
  for (const me of town.people) {
    const body = bodyOfPerson(me);
    if (body) {
      me.gone = 0;
      if (astray(town, body.entity.location)) body.entity.teleport(besideBanner(town));
      me.at = A(body.entity.location);
      continue;
    }
    const last = me.at ? P(me.at) : P(town.banner);
    if (!dimension.isChunkLoaded(last)) {
      if (astray(town, last)) fetch(town, last);
      continue;
    }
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
  return { me, town, woman: me.look === 2, held: null, resting: 0 };
}

/** Was ihm fehlt, sieht man über seinem Kopf, sobald man näher kommt: etwas zu essen, ein Bett, Arbeit, ein Baum, Platz im Lager. */
const WOES = { hungry: G.bread, no_bed: G.bed, no_workplace: G.work, no_tree: G.tree, full: G.full };
function showWoe(body) {
  // (hungrig sind auch der Bauer und der Baumeister, die trotzdem arbeiten – und wer auf Baustoffe wartet, zeigt schon den, der fehlt: jobs/builder.js)
  const { me } = body, why = body.resting === 1 || me.rebel || signed(`lack ${body.id}`) ? undefined : me.hungry ? "hungry" : idleReason(body.town, me, body);
  if (WOES[why]) sign(`woe ${body.id}`, body.entity, join("§e", t(`entity.kingdomsatwar.citizen.woe.${why}`)), { ticks: 50, distance: 16, scale: 0.7, picture: WOES[why] });
  else if (body.woe) unsign(`woe ${body.id}`);
  body.woe = !!WOES[why];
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
  showWoe(body);
  if (me.rebel) return ["aufstand", rebel];
  watch(body);
  if (body.fear > system.currentTick) return ["fliehen", flee];
  const at = clock();
  // (Wer nachts schon am eigenen Bett ist, legt sich trotz Alarm hin – im Haus ist er sicher; aufgescheucht wird kein Schläfer.)
  if (body.hurtUntil > system.currentTick || alarm(town) && !(at >= DAY.sleep && at < DAY.wake && me.bed && dist(P(me.bed), entity.location) < 3)) return ["verstecken", hide];
  if (body.ceremony > system.currentTick) return ["krönung", attend];
  if (serving(body)) return ["bedienen", serve];
  if (body.errand) return ["besorgung", body.errand];                     // ein Einkauf am Marktstand (stall.js)
  const aloft = body.aloft && body.doing === "arbeit builder" && at < DAY.sleep;   // noch oben auf dem Gerüst: Er klettert erst herunter
  if (bedtime(at) && !aloft) return ["schlafen", sleep];
  breakfast(body);
  if (workHours(me, at) && !tooHungry(me) || aloft) return [`arbeit ${me.job}`, jobTasks[me.job] ?? idleAbout];
  if (at >= workUntil(me)) return ["feierabend", gather];
  return ["pause", idleAbout];
}
mind(CITIZEN, { adopt, decide });

/** die Farbe der Brotkrümel */
const BREAD = 0xc48e3f;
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
    const p = body.entity.location;
    sound(body.entity.dimension, "random.eat", p, { volume: 0.6 });
    particle(body.entity.dimension, "item", { ...p, y: p.y + 1.42 }, { color: BREAD, count: 6, spread: { x: 0.15, y: 0.1, z: 0.15 }, speed: 0.03 });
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
  return besideBed(dimensionOf(town), at);
}

function* sleep(body) {
  const { me, town, entity } = body;
  hold(body, undefined);
  // (steht sein Haus gerade nicht in der geladenen Welt, geht er nicht ins Leere, sondern bleibt beim Banner)
  const outside = () => !me.bed || !entity.dimension.isChunkLoaded(P(me.bed));
  if (outside()) {
    // im Lager schläft man am Banner auf dem Boden
    const at = besideCamp(town, me);
    yield* go(body, at, { speed: HURRY, reach: 0.8 });
    while (clock() < DAY.sleep) yield 40;
    try {
      rest(body, "sit");
      while (outside()) yield* heal(body, 100);
    } finally {
      if (entity.isValid) rest(body);
    }
  }
  yield* sleepIn(body, P(me.bed), { clock, from: DAY.sleep, late: DAY.late, awake: () => ask("sleepless", {}, false), lost: () => nudgeBeds(town), walk: reach });
}
function nudgeBeds(town) {
  system.runTimeout(() => settle(town), 20);
}
/** Wer noch kein Haus hat, lagert rund um das Banner – jeder an seinem Platz. */
function besideCamp(town, me) {
  const i = town.people.indexOf(me), a = i * 2.4, at = P(town.banner);
  return standNear(dimensionOf(town), { x: at.x + 0.5 + Math.cos(a) * 2.8, y: at.y, z: at.z + 0.5 + Math.sin(a) * 2.8 }, { to: 3, up: 2, down: 3 }) ?? besideBanner(town);
}

function* hide(body) {
  const { me, town, entity } = body;
  hold(body, undefined);
  // im Schacht ist ein Bergmann sicher
  const work = workplaceOf(town, me);
  if (me.job === "miner" && work && entity.location.y < work.at[1] - 3) {
    while (true) yield* heal(body, 100);
  }
  yield* reach(body, bedside(town, me) ?? besideBanner(town), { speed: RUN, reach: 1.2 });
  while (true) yield* heal(body, 60);
}

const SIGHT = 10, AT_WORK = 5, CREEPER = 7.5, IN_THE_HOUSE = 3.5;
/**
 * Kommt ihm ein Ungeheuer zu nahe? Bei der Arbeit lässt er sich nicht von jedem verjagen, das am Waldrand steht: erst, wenn es wirklich nah ist oder auf ihn
 * zukommt (wen es jagt, verrät das Spiel einem Script nicht). Wer nachts oder bei Alarm daheim ist, bleibt im Haus, solange es nicht selbst darin steht; auf dem
 * Gerüst und unten im Schacht ist er sicher.
 */
function watch(body) {
  const { me, town, entity } = body, now = system.currentTick;
  if (now < (body.peer ?? 0) || body.resting || body.aloft) return;
  body.peer = now + 40;
  const p = entity.location, near = menace(entity, SIGHT);
  if (!near) return void (body.spied = undefined);
  const far = dist(near.location, p), coming = body.spied?.id === near.id && body.spied.far - far > 2, work = workplaceOf(town, me), home = me.bed && dist(P(me.bed), p) < 5 && !openSky(entity.dimension, entity.getHeadLocation());
  body.spied = { id: near.id, far };
  if (me.job === "miner" && work && p.y < work.at[1] - 3) return;
  if (body.doing?.startsWith("arbeit") && !coming && far > (near.typeId === "minecraft:creeper" ? CREEPER : AT_WORK)) return;
  if (home && (bedtime() || alarm(town)) && far > IN_THE_HOUSE) return;
  if (!clear(entity.dimension, entity.getHeadLocation(), near.getHeadLocation())) return;
  body.foe = near;
  body.fear = now + 60;
}
function* flee(body) {
  const { me, town, entity, foe } = body, { dimension } = entity, p = entity.location, banner = P(town.banner);
  hold(body, undefined);
  let goal;
  if (foe?.isValid) {
    const away = Math.atan2(p.z - foe.location.z, p.x - foe.location.x);
    for (const turn of [0, 0.7, -0.7, 1.4, -1.4]) {
      goal = standNear(dimension, { x: p.x + Math.cos(away + turn) * SIGHT, y: p.y, z: p.z + Math.sin(away + turn) * SIGHT }, { to: 2, up: 3, down: 4 });
      if (goal && flat(goal, banner) < radius(town)) break;
      goal = undefined;
    }
  }
  // nachts nach Hause: Hinter der Tür ist er sicherer als draußen im Dunkeln
  if (bedtime() && me.bed && dist(P(me.bed), p) > 4) goal = bedside(town, me) ?? goal;
  yield* go(body, goal ?? bedside(town, me) ?? besideBanner(town), { speed: RUN, reach: 1.2, jump: false, patience: 160 });
  if (foe?.isValid) face(entity, foe.location);
  yield 20;
}

/** Bei der Krönung seines Herrn steht jeder an seinem Platz. */
function* attend(body) {
  yield* go(body, body.ceremonySpot, { speed: HURRY, reach: 0.8 });
  face(body.entity, { x: body.ceremonySpot.x, y: 0, z: body.ceremonySpot.z + 8 });
  while (true) yield 20;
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
  // (wohin kein Weg führt, etwa hinter den Schanktisch, da geht er auch nicht hin)
  if (place) yield* go(body, place, { speed: STROLL, reach: 1.2, jump: false, strict: true });
  yield* chat(body, () => citizensOf(town), 300 + Math.floor(Math.random() * 300));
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
  body.struck = system.currentTick;
  if (body.me.rebel) return;
  if (attacker?.isValid && attacker !== target) system.run(() => raiseAlarm(body.town, target, attacker));
  const mortal = attacker?.isValid && (attacker.typeId === "minecraft:player" || ENEMIES.some(family => attacker.matches({ families: [family] })));
  if (mortal || event.amount < event.health) return;
  event.cancel = true;
  system.run(() => escape(body));
});

/** Wer verletzt ist, kommt auch am Tag wieder zu Kräften: langsam, solange er satt ist und ihn zehn Sekunden lang nichts getroffen hat. Alle fünf Sekunden (tick.js); im Bett
 *  geht es schneller (people.js, heal). Vorher blieb, wen ein Zombie erwischt hatte, den ganzen Tag angeschlagen. */
export function recover(town) {
  for (const { me, entity, resting, struck = -Infinity } of citizensOf(town)) {
    if (me.rebel || me.hungry || resting === 1 || system.currentTick - struck < 200) continue;
    const health = entity.getComponent("minecraft:health");
    if (health && health.currentValue < health.effectiveMax) health.setCurrentValue(Math.min(health.effectiveMax, health.currentValue + 0.25));
  }
}

/** Schwer verletzt: Er rettet sich nach Hause und arbeitet nach einer Minute weiter. */
function escape(body) {
  const { entity, me, town } = body;
  if (!entity.isValid) return;
  vanish(entity, 12, 0.8, 0.6);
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
