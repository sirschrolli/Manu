// Die Bewohner der fremden Dörfer: Jeder hat einen Beruf, ein Bett und einen Arbeitsplatz und lebt nach der Uhr. Am Morgen steht er auf, tagsüber
// arbeitet er an seiner Werkbank (mit Pausen), am Nachmittag trifft sich das Dorf auf dem Platz, abends geht jeder heim und schläft in seinem Bett –
// die Leute der Vampirdörfer umgekehrt, bei Tag und im Sarg. Bei Regen stellt er sich unter, vor Ungeheuern flieht er, und wer ihn angreift, bekommt
// es mit den Wachen zu tun. An Festtagen feiert das ganze Dorf.
//
// Woher Bett und Arbeitsplatz kommen: Die Bauwerke (world/places.js) sagen es mit der Nachricht „person_placed“. Am Wesen steht es als „kaw:folk“:
//   { v: 1, job, look, village: Name des Dorfs, center, bed, work: [x, y, z], i: Nummer im Bauwerk }
import { system } from "@minecraft/server";
import { look, lookKeys } from "../core/body.js";
import { answer, ask, on } from "../core/bus.js";
import { alive, culprit } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { bodyOf, everyBody, face, go, mind, nudge, rethink, stroll } from "../core/mind.js";
import { clear } from "../core/ray.js";
import { openSky, weatherNow } from "../core/sky.js";
import { t, tell } from "../core/text.js";
import { pick } from "../core/vec.js";
import { RUN, STROLL, standNear, standable } from "../core/walk.js";
import { callHelp } from "../events/vampire/villages.js";
import { placeById, placesNear } from "../world/places.js";
import { doorsteps, reach } from "./doorsteps.js";
import { besideBed, chat, freeFromWall, gesture, hold, menace, say, serve, serving, sleepIn } from "./people.js";
import { addReputation } from "./reputation.js";
import { A, P, clock, townAt } from "./state.js";
import { folkName, newTownName } from "./types.js";

export const VILLAGER = "kingdomsatwar:villager";
const VAMPIRE = "kaw_vampire", GUARD = "kaw_village_guard", RADIUS = 48, MURDER = 40;
const TIME = { work: 1000, gather: 9000, home: 11500, sleep: 12500, wake: 23500, late: 18000 }, FEAST = { from: 1000, until: 17500 };
const now = () => system.currentTick, rand = n => Math.floor(Math.random() * n);
const M = "minecraft:";

/** Berufe: Werkbank (dorthin sieht er bei der Arbeit), was er in der Hand hält, Geräusch, Funken; Tagelöhner arbeiten kürzer und handeln nicht. */
const FORGE = { bench: ["blast_furnace", "anvil", "smithing_table", "grindstone"], tool: `${M}mace`, spark: "crit" };
export const CRAFTS = {
  peasant: { bench: ["crafting_table"] },
  farmer: { bench: ["composter"], tool: `${M}iron_hoe`, work: "work_farmer", gesture: "hoe" },
  fisher: { bench: ["barrel"], tool: `${M}fishing_rod`, work: "work_fisherman" },
  shepherd: { bench: ["loom"], tool: `${M}shears`, work: "work_shepherd" },
  fletcher: { bench: ["fletching_table"], tool: `${M}arrow`, work: "work_fletcher" },
  scribe: { bench: ["lectern"], tool: `${M}writable_book`, work: "work_librarian" },
  cartographer: { bench: ["cartography_table"], tool: `${M}empty_map`, work: "work_cartographer" },
  herbalist: { bench: ["brewing_stand", "cauldron"], tool: `${M}potion`, work: "work_cleric" },
  armorer: { ...FORGE, work: "work_armorer" },
  weaponsmith: { ...FORGE, work: "work_weaponsmith" },
  toolsmith: { ...FORGE, work: "work_toolsmith" },
  butcher: { bench: ["smoker"], tool: `${M}iron_axe`, work: "work_butcher", spark: "smoke" },
  tanner: { bench: ["cauldron", "barrel"], tool: `${M}leather`, work: "work_leatherworker" },
  mason: { bench: ["stonecutter_block"], tool: `${M}iron_pickaxe`, work: "work_mason", spark: "stone" },
  baker: { bench: ["smoker", "furnace"], tool: `${M}bread`, work: "work_butcher", spark: "smoke" },
  innkeeper: { bench: ["barrel"], tool: "kingdomsatwar:ale" },
  merchant: { bench: ["barrel"] },
};
const ANY = ["crafting_table", "barrel", "furnace", "smoker", "lectern", "cartography_table"];

// ------------------------------------------------------------------------------------------------ Wer er ist
const read = entity => {
  try {
    return JSON.parse(entity.getDynamicProperty("kaw:folk") ?? "null");
  } catch {
    return null;
  }
};
/** Der Name eines Dorfs; beim ersten Mal wird er erfunden. */
export function villageName(place) {
  if (!place.data.name) {
    place.data.name = newTownName();
    place.save();
  }
  return place.data.name;
}

/** Richtet einen Bewohner ein: Beruf, Gesicht, Name, Dorf, Bett, Arbeitsplatz. */
export function setup(entity, { job, variant = 0, place, details = {}, i, name }) {
  if (!CRAFTS[job]) job = "peasant";
  const home = details.home, folk = { v: 1, job, look: variant % 3, i, center: home ? [home.x, home.y + 1, home.z] : A(entity.location) };
  if (details.bed) folk.bed = A(details.bed);
  if (details.work) folk.work = A(details.work);
  if (place) folk.village = villageName(place);
  look(entity, `${job}/${folk.look}`);
  // im selben Dorf heißen keine zwei gleich: Jeder bekommt den nächsten Namen der Reihe
  entity.nameTag = name ?? folkName(folk.look, place ? nextOf(place, folk.look) : rand(1000));
  entity.setDynamicProperty("kaw:folk", JSON.stringify(folk));
  return folk;
}
function nextOf(place, look) {
  const own = place.data, slot = look === 2 ? "women" : "men";
  own[slot] = (own[slot] ?? rand(1000)) + 5;
  place.save();
  return own[slot];
}

on("person_placed", ({ entity, place, occasion, details = {} }) => {
  if (entity.typeId !== VILLAGER) return;
  setup(entity, { job: occasion?.replace("beruf:", ""), variant: details.variant, place: place?.data && place, details, i: numberOf(entity, place) });
  rethink(entity);
});
/** Die wievielte Person des Bauwerks er ist (nach der Stelle, an der er steht). */
function numberOf(entity, place, taken = []) {
  const p = entity.location, all = place?.people?.() ?? [];
  let best = -1, near = 1e9;
  all.forEach((one, i) => {
    const d = (one.x - p.x) ** 2 + (one.z - p.z) ** 2 + (one.y - p.y) ** 2;
    if (one.id === VILLAGER && !taken.includes(i) && d < near) best = i, near = d;
  });
  return best;
}
/** Er steht schon länger im Dorf, weiß aber noch nichts von Bett und Beruf (eine Welt aus einer früheren Fassung): Das Bauwerk weiß es. */
function recover(entity) {
  const id = entity.getDynamicProperty("kaw:place"), place = id && placeById(id);
  if (!place) return undefined;
  const taken = everyBody(VILLAGER).filter(b => b.entity.getDynamicProperty("kaw:place") === id).map(b => b.folk.i), i = numberOf(entity, place, taken), one = place.people()[i];
  return one && setup(entity, { job: one.occasion?.replace("beruf:", ""), variant: one.details.variant, place, details: one.details, i });
}
/** Aus einem Ei oder per Befehl: ein zufälliger Bewohner, der hier zu Hause ist. */
const stranger = entity => setup(entity, { job: lookKeys(entity)[0]?.startsWith("peasant") ? pick(Object.keys(CRAFTS)) : lookKeys(entity)[0]?.split("/")[0], variant: rand(3) });

function adopt(entity) {
  const folk = read(entity) ?? recover(entity) ?? stranger(entity);
  entity.setProperty("kingdomsatwar:rest", 0);
  return { folk, woman: folk.look === 2, held: null, resting: 0, vampire: entity.hasTag(VAMPIRE), restUntil: 0, peer: 0 };
}

// ------------------------------------------------------------------------------------------------ Der Tag
/** Seine Tageszeit: Wer im Vampirdorf wohnt, lebt um einen halben Tag versetzt. */
export const timeOf = body => (body.vampire ? (clock() + 12000) % 24000 : clock());
/** Heute ist Fest, und er feiert mit (die Vampire nicht). */
const feast = body => !body.vampire && body.folk.village && ask("festival");
let bloodMoon = false;
on("blood_moon", ({ phase }) => void (bloodMoon = phase === "start"));

function decide(body) {
  const { entity, folk } = body, time = timeOf(body);
  body.vampire ||= entity.hasTag(VAMPIRE);
  freeFromWall(body);
  watch(body);
  if (body.fear > now()) return ["fliehen", flee];
  if (serving(body)) return ["bedienen", serve];
  if (body.errand) return ["besorgung", body.errand];
  const party = feast(body);
  if (party ? time >= FEAST.until || time < 0 : time >= TIME.home && time < TIME.wake) return ["schlafen", sleep];
  if (party && time >= FEAST.from) return ["feiern", gather];
  if (body.since && body.doing === "unterstellen" ? weatherNow() !== "Clear" : wet(body)) return ["unterstellen", shelter];
  if (time >= TIME.gather && time < TIME.home) return ["dorfplatz", gather];
  if (time >= TIME.work && time < TIME.gather) return !folk.work || now() < body.restUntil ? ["pause", idle] : ["arbeit", work];
  return ["morgen", idle];
}
mind(VILLAGER, { adopt, decide });

/** Regen auf dem Kopf – und es gibt ein Dach, unter das er kann. */
function wet(body) {
  const { entity, folk } = body;
  return weatherNow() !== "Clear" && entity.dimension.id === "minecraft:overworld" && (folk.bed || folk.work) && openSky(entity.dimension, entity.getHeadLocation());
}

function* sleep(body) {
  const { entity, folk } = body, center = P(folk.center);
  if (folk.bed) return yield* sleepIn(body, P(folk.bed), { walk: reach, clock: () => timeOf(body), from: TIME.sleep, late: TIME.late, awake: () => bloodMoon && !body.vampire });
  // ohne Bett (die Händler vom Markt) verbringt er die Nacht am Dorfplatz – oder so nah dabei, wie er kommt
  hold(body, undefined);
  yield* go(body, standNear(entity.dimension, center, { to: 4, up: 3, down: 4 }) ?? center, { speed: STROLL * 1.3, reach: 2, jump: false });
  while (true) yield 200;
}

function* shelter(body) {
  const { entity, folk } = body, { dimension } = entity;
  hold(body, undefined);
  const work = folk.work && P(folk.work), roofed = work && !openSky(dimension, { ...work, y: work.y + 1 });
  const goal = roofed ? { x: work.x + 0.5, y: work.y, z: work.z + 0.5 } : folk.bed && besideBed(dimension, P(folk.bed));
  if (goal) yield* reach(body, goal, { speed: STROLL * 1.6, reach: 1.2 });
  yield 200;
}

/** Vor dem, was ihn erschreckt hat, davon – im Zweifel nach Hause. */
function* flee(body) {
  const { entity, folk, foe } = body, { dimension } = entity, p = entity.location;
  hold(body, undefined);
  let goal;
  if (foe?.isValid) {
    const q = foe.location, d = Math.hypot(p.x - q.x, p.z - q.z) || 1, away = 10;
    for (const turn of [0, 0.7, -0.7, 1.4, -1.4]) {
      const a = Math.atan2(p.z - q.z, p.x - q.x) + turn;
      goal = standNear(dimension, { x: p.x + Math.cos(a) * away, y: p.y, z: p.z + Math.sin(a) * away }, { to: 2, up: 3, down: 4 });
      if (goal && Math.hypot(goal.x - folk.center[0], goal.z - folk.center[2]) < RADIUS && d < 24) break;
      goal = undefined;
    }
  }
  // nachts nach Hause: Hinter der Tür ist er sicherer als draußen im Dunkeln
  const time = timeOf(body), home = folk.bed && P(folk.bed);
  if (home && (time >= TIME.home || time < TIME.wake) && Math.hypot(home.x - p.x, home.z - p.z) > 4) goal = besideBed(dimension, home) ?? goal;
  goal ??= folk.bed && besideBed(dimension, P(folk.bed)) || standNear(dimension, P(folk.center), { to: 5, up: 3, down: 4 });
  if (goal) yield* go(body, goal, { speed: RUN, reach: 1.2, jump: false, patience: 160 });
  if (foe?.isValid) face(entity, foe.location);
  yield 20;
}
/** Sieht er ein Ungeheuer? (Alle zwei Sekunden, jeder zu seiner Zeit.) */
function watch(body) {
  if (now() < body.peer || body.resting) return;
  body.peer = now() + 40;
  const { entity } = body, near = menace(entity, 10, body.vampire ? { excludeFamilies: ["vampire"], excludeTypes: ["kingdomsatwar:vampire"] } : {});
  // durch eine Wand hindurch erschrickt ihn nichts – wer im Haus ist, bleibt darin
  if (near && clear(entity.dimension, entity.getHeadLocation(), near.getHeadLocation())) scare(body, near, 60);
}
export function scare(body, foe, ticks) {
  body.foe = foe;
  body.fear = now() + ticks;
  nudge(body);
}

/** Zeit zwischen der Arbeit: ein paar Schritte um den Arbeitsplatz oder hinüber zum Platz. */
function* idle(body) {
  const { entity, folk } = body, center = P(folk.center);
  hold(body, undefined);
  if (Math.random() < 0.4 && timeOf(body) < TIME.home) yield* gather(body, 1);
  else yield* stroll(body, folk.village && folk.work ? P(folk.work) : folk.village ? entity.location : center, 7, { pauses: [100, 300], ok: at => Math.hypot(at.x - center.x, at.z - center.z) < RADIUS });
}

/** Auf dem Dorfplatz: Jeder sucht sich eine Stelle, schwatzt mit dem Nachbarn, sucht sich eine neue. An Festtagen wird gejubelt. */
function* gather(body, rounds = Infinity) {
  const { entity, folk } = body, center = P(folk.center), { dimension } = entity;
  hold(body, undefined);
  for (let i = 0; i < rounds; i++) {
    const a = Math.random() * Math.PI * 2, r = 3 + Math.random() * 5;
    const at = standNear(dimension, { x: center.x + 0.5 + Math.cos(a) * r, y: center.y, z: center.z + 0.5 + Math.sin(a) * r }, { to: 2, up: 3, down: 3 });
    if (at) yield* go(body, at, { speed: STROLL, reach: 1.5, jump: false, patience: 900 });
    if (feast(body) && Math.random() < 0.6) cheer(body);
    yield* chat(body, () => everyBody(VILLAGER), 300 + rand(300));
  }
}
function cheer(body) {
  const { entity } = body, p = entity.location;
  entity.applyImpulse({ x: 0, y: 0.35, z: 0 });
  gesture(entity, "wave");
  say(body, "yes", 0.9);
  particle(entity.dimension, "happy_villager", { ...p, y: p.y + 2.1 }, { count: 4, spread: 0.3 });
}

// ------------------------------------------------------------------------------------------------ Arbeit
/** Die Werkbank in der Nähe seines Arbeitsplatzes. */
function benchOf(dimension, at, names) {
  let other;
  for (let r = 0; r <= 3; r++) {
    for (let dx = -r; dx <= r; dx++) {
      for (let dz = -r; dz <= r; dz++) {
        if (Math.max(Math.abs(dx), Math.abs(dz)) !== r) continue;
        for (let dy = -1; dy <= 2; dy++) {
          const block = dimension.getBlock({ x: at.x + dx, y: at.y + dy, z: at.z + dz }), id = block?.typeId.slice(block.typeId.indexOf(":") + 1);
          if (!id || id === "air") continue;
          if (names.includes(id) || names.includes("anvil") && id.endsWith("anvil")) return { x: at.x + dx + 0.5, y: at.y + dy, z: at.z + dz + 0.5 };
          if (!other && ANY.includes(id)) other = { x: at.x + dx + 0.5, y: at.y + dy, z: at.z + dz + 0.5 };
        }
      }
    }
  }
  return other;
}

/**
 * An seinen Arbeitsplatz: genau dorthin, sonst an den nächsten freien Platz daneben, zu dem ein Weg führt. (Mancher Platz liegt hinter einer Theke oder,
 * wo das Dorf an den Hang gebaut ist, eine Stufe zu tief.) Den gefundenen merkt er sich.
 */
function* standAt(body, at, speed) {
  const { dimension } = body.entity, middle = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  for (let again = true; again && !body.stand;) {
    const found = [];
    for (let dx = -2; dx <= 2; dx++) {
      for (let dz = -2; dz <= 2; dz++) {
        const y = [0, 1, -1, 2].map(dy => at.y + dy).find(height => standable(dimension, { x: at.x + dx, y: height, z: at.z + dz }));
        if (y !== undefined) found.push({ x: at.x + dx + 0.5, y, z: at.z + dz + 0.5, far: Math.hypot(dx, dz) + Math.abs(y - at.y) * 0.5 });
      }
    }
    found.sort((a, b) => a.far - b.far);
    // (drei Fragen genügen: genau dorthin, gleich daneben, in der Nähe. Zu jedem Platz einzeln einen Weg zu suchen, den es nicht gibt, dauerte zehn Sekunden,
    // und so lange stand er da und überlegte)
    for (const [to, close, up] of found.length ? [[found[0], 0.7, 1.6], [middle, 1.7, 1.6], [middle, 2.7, 2.2]] : []) {
      if (!(yield* go(body, to, { speed, reach: close, up, jump: false, strict: true, patience: 1600 }))) continue;
      const { x, y, z } = close < 1 ? to : body.entity.location;
      body.stand = { x, y, z };
      return;
    }
    again = found.length > 0 && (yield* doorsteps(dimension, found[0]));
  }
  if (yield* reach(body, body.stand ?? middle, { speed, reach: 0.9 })) return;
  // (nicht einmal zur Not: Dann arbeitet er heute, so nah es ging, und morgen versucht er es noch einmal)
  body.stand = { ...body.entity.location };
  body.makeshift = true;
}
function* work(body) {
  const { entity, folk, woman } = body, { dimension } = entity, craft = CRAFTS[folk.job], at = P(folk.work);
  const helper = folk.job === "peasant", end = now() + (helper ? 600 + rand(900) : 1800 + rand(1800)), bench = benchOf(dimension, at, craft.bench);
  let spot;
  while (now() < end) {
    if (spot) yield* go(body, spot, { speed: STROLL * 1.2, reach: 1.1, wait: 60, fields: true });
    else yield* standAt(body, at, STROLL * 1.2);
    if (bench && !spot) face(entity, bench);
    hold(body, craft.tool);
    yield 50 + rand(70);
    if (helper) continue;
    gesture(entity, craft.gesture ?? "work");
    if (craft.work && Math.random() < 1 / 3) sound(dimension, `entity.villager.${craft.work}`, entity.location, { volume: 0.55, pitch: 0.9 + Math.random() * 0.2 });
    if (bench && craft.spark) spark(dimension, craft.spark, { ...bench, y: bench.y + 1.05 });
    if (folk.job !== "farmer") continue;
    if (spot) tend(dimension, spot);
    spot = nextRow(dimension, at) ?? spot;
  }
  hold(body, undefined);
  if (body.makeshift) body.stand = body.makeshift = undefined;
  if (Math.random() < 0.1) say({ ...body, woman }, "ambient", 0.4);
  body.restUntil = now() + 600 + rand(900);
}
function spark(dimension, sort, at) {
  if (sort === "crit") particle(dimension, "crit", at, { count: 5, spread: 0.15, speed: 0.12 });
  else if (sort === "stone") particle(dimension, "block", at, { block: `${M}stone`, count: 6, spread: 0.2 });
  else particle(dimension, "smoke", at, { count: 2, spread: 0.1, speed: 0.01 });
}
const CROPS = { wheat: 7, carrots: 7, potatoes: 7, beetroot: 7 };
const crop = block => CROPS[block?.typeId.slice(10)];
/** Die nächste Stelle im Feld, höchstens fünf Blöcke von seinem Platz. */
function nextRow(dimension, at) {
  for (let i = 0; i < 12; i++) {
    const x = at.x + rand(11) - 5, z = at.z + rand(11) - 5;
    for (let y = at.y + 1; y >= at.y - 2; y--) {
      const block = dimension.getBlock({ x, y, z });
      if (block?.typeId === `${M}farmland`) break;
      if (crop(block) && dimension.getBlock({ x, y: y - 1, z })?.typeId === `${M}farmland`) return { x: x + 0.5, y, z: z + 0.5 };
    }
  }
  return undefined;
}
/** Hier und da erntet er eine reife Frucht und sät gleich wieder (es fällt nichts heraus). */
function tend(dimension, at) {
  const block = dimension.getBlock(at), ripe = crop(block);
  if (!ripe || block.permutation.getState("growth") < ripe || Math.random() > 0.25) return;
  particle(dimension, "block", { ...at, y: at.y + 0.3 }, { block, count: 10, spread: 0.25 });
  sound(dimension, "dig.grass", at, { volume: 0.6 });
  block.setPermutation(block.permutation.withState("growth", 0));
}

// ------------------------------------------------------------------------------------------------ Gefahr und Tod
onDamage("Dorfbewohner", 270, hit => {
  if (hit.target?.typeId !== VILLAGER) return;
  if (hit.cause === "suffocation" || hit.cause === "contact" || hit.attacker?.isValid && hit.attacker.hasTag(GUARD)) hit.cancel = true;
});
on("village_alarm", ({ player, at, villager }) => {
  for (const body of everyBody(VILLAGER)) {
    const p = body.entity.location;
    if (body.entity.dimension.id === villager.dimension.id && Math.hypot(p.x - at.x, p.z - at.z) < 12 && !body.resting) scare(body, player, 100);
  }
});
kind(VILLAGER, {
  hurt(entity, event) {
    const body = bodyOf(entity), foe = culprit(event.damageSource);
    if (!body || !foe?.isValid || foe.typeId === VILLAGER || !alive(entity)) return;
    scare(body, foe, 120);
    if (foe.typeId === "minecraft:player" && foe.getGameMode() !== "Creative") callHelp(entity, foe);
  },
  die(entity, event) {
    const player = culprit(event.damageSource);
    if (player?.typeId !== "minecraft:player" || player.getGameMode() === "Creative" || entity.hasTag(VAMPIRE) && !ask("vampire", { player })) return;
    addReputation(player, -MURDER);
    tell(player, "§c", t("message.kingdomsatwar.villager.murdered", entity.nameTag || "?", MURDER));
  },
});

// ------------------------------------------------------------------------------------------------ Für andere Themen
/** Das Dorf, in dem diese Stelle liegt (ein `Place`). */
export const villageAt = (dimension, at, radius = 80) => placesNear(dimension, at, radius).find(place => place.kind.startsWith("village_"));
answer("village_name", ({ dimension, at }) => {
  const own = townAt(dimension.id, at);
  if (own) return own.name;
  const place = villageAt(dimension, at);
  return place && villageName(place);
});
/** Der Dorfplatz (in einer Siedlung: das Banner). */
answer("village_square", ({ dimension, at }) => {
  const [x, y, z] = townAt(dimension.id, at)?.banner ?? [], place = x === undefined && villageAt(dimension, at);
  return place ? { x: place.x, y: place.y, z: place.z } : x === undefined ? undefined : { x, y, z };
});
