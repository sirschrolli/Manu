// Die Reisenden der Herbergen: Pilger, Kaufmann und Söldner. Geht die Sonne unter, kommen an jedem Gästebuch in der Nähe eines Spielers bis zu drei die
// Straße herauf (einmal je Abend, nie mehr, als Betten frei sind), sitzen in der Schankstube, schlafen in einem Gästebett und ziehen am Morgen weiter.
// Wer sie anspricht, erfährt etwas: von einem Ort in der Nähe, von den Reichen, von Räubern (news.js). Gegen Münzen zeichnen sie den Ort auf eine Karte,
// sie verkaufen Reiseware, und den Söldner kann man für einen Tag anheuern: Er folgt seinem Herrn und kämpft für ihn.
import { BlockVolume, system, world } from "@minecraft/server";
import { isFoe, mayFight } from "../companions/bond.js";
import { onFight } from "../companions/targets.js";
import { look, lookKeys } from "../core/body.js";
import { answer, ask, emit } from "../core/bus.js";
import { alive, health } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { kind } from "../core/kinds.js";
import { bodyOf, everyBody, face, go, mind, quit, rethink, stroll } from "../core/mind.js";
import { clear } from "../core/ray.js";
import { book } from "../core/store.js";
import { actionbar, join, t, tell } from "../core/text.js";
import { every, job } from "../core/time.js";
import { dist, flat, pick } from "../core/vec.js";
import { HURRY, RUN, STROLL, WALK, standNear, standable, stopWalk, walkAlong, walkTo } from "../core/walk.js";
import { mapTo } from "../finds/maps.js";
import { talk } from "../craft/talk.js";
import { eagerly } from "../world/climate.js";
import { LEAP, shelter } from "../war/fuse.js";
import { groundAt } from "../world/ground.js";
import { attack, gesture, hold, rest, say, serve, serving, sleepIn, titled, welcome } from "./people.js";
import { beds, claims, free, RANGE, REGISTER, registers } from "./inn.js";
import { tidings } from "./news.js";
import { openShop, traderOf } from "./shop.js";
import { A, clock, key, now, P, same } from "./state.js";
import { busy } from "./traders.js";
import { DAY, folkName } from "./types.js";

export const TRAVELER = "kingdomsatwar:traveler";
export const KINDS = ["pilgrim", "merchant", "mercenary"];
/** So nah muss ein Spieler sein; ab wann sie kommen, bis wann die Straße herauf und bis wann überhaupt (danach sitzen sie schon drinnen). */
const NEAR = 64, FROM = 11000, ROAD = 12400, UNTIL = 21000;
/** So weit vom Gästebuch tauchen sie auf, so viele sind es höchstens, so weit entfernen sie sich drinnen von ihm. */
const AWAY = [16, 30], MOST = 3, HOME = 7;
/** Schlafenszeit; am Morgen brechen sie zwischen diesen Zeiten auf. */
const SLEEP = 12500, WAKE = 23500, LATE = 14000, LEAVE = [600, 1800];
/** Der Söldner: so lange dient er, das kostet er, so viel hält er aus, so hart schlägt er zu. */
const SERVICE = 24000, HIRE = 27, MAP = { pilgrim: 30, merchant: 40, mercenary: 30 }, ARMOR = 6, SWORD = 6;
/** Er schlägt schneller zu als ein Ungeheuer: Eines allein besiegt er sicher, gegen drei braucht er seinen Herrn. */
const SWING = 14;
const STATE = "kaw:trip";

/** Gästebuch „x,y,z“ -> an welchem Tag zuletzt Reisende einkehrten */
const inns = book("kaw:inns", () => ({ days: {} }));

// ------------------------------------------------------------------------------------------------ Wer er ist
/** { v, kind, look (0–2; 2: eine Frau), name, at: Gästebuch, bed, leave: wann er weiterzieht, gone, news, lord, until } */
const read = entity => JSON.parse(entity.getDynamicProperty(STATE) ?? "null");
export const keep = body => body.entity.setDynamicProperty(STATE, JSON.stringify(body.trip));

export function setup(entity, { kind: sort = pick(KINDS), face: variant = Math.floor(Math.random() * 3), name, register, bed, leave } = {}) {
  const trip = { v: 1, kind: sort, look: variant, name: name ?? folkName(variant, Math.floor(Math.random() * 1000)), at: register && A(register), bed, leave: leave ?? now() + DAY.length };
  entity.setDynamicProperty(STATE, JSON.stringify(trip));
  look(entity, `${sort}/${variant}`);
  if (sort === "mercenary") entity.triggerEvent("kaw:mercenary");
  rethink(entity);
  return trip;
}
/** Über dem Angeheuerten steht sein Name in Gold, immer zu sehen. */
const label = ({ entity, trip }) => {
  titled(entity, `traveler.${trip.kind}`, trip.look === 2, trip.name, trip.lord ? "§6" : "");
  entity.triggerEvent(trip.lord ? "kaw:hired" : "kaw:free");
};
const titleOf = ({ trip }) => t(`entity.kingdomsatwar.traveler.${trip.kind}.titled${trip.look === 2 ? "_female" : ""}`, trip.name);
const says = (player, body, line) => tell(player, t("message.kingdomsatwar.villager.says", join("§6", titleOf(body), "§r"), join("§f", line)));

function adopt(entity) {
  let trip = read(entity);
  if (!trip) {
    // aus einem Ei oder per Befehl: Er bleibt einen Tag – an dem Gästebuch in seiner Nähe, wenn es eines gibt
    const [sort, variant] = (lookKeys(entity).find(name => name.includes("/")) ?? "").split("/");
    const near = [...entity.dimension.getBlocks(cube(entity.location, RANGE), { includeTypes: [REGISTER] }, true).getBlockLocationIterator()][0];
    system.run(() => entity.isValid && setup(entity, { kind: entity.getProperty("kingdomsatwar:look") ? sort : undefined, face: Number(variant) || undefined, register: near }));
    return undefined;
  }
  const body = { entity, trip, woman: trip.look === 2, held: null, resting: 0, since: system.currentTick };
  label(body);
  return body;
}
const cube = (at, r, h = r) => new BlockVolume({ x: Math.floor(at.x) - r, y: Math.floor(at.y) - h, z: Math.floor(at.z) - r }, { x: Math.floor(at.x) + r, y: Math.floor(at.y) + h, z: Math.floor(at.z) + r });

// ------------------------------------------------------------------------------------------------ Tageslauf
/** Sieht ihn gerade jemand (nah dran oder mit freiem Blick)? Vor aller Augen taucht niemand auf und verschwindet niemand. */
export const visible = (dimension, at) => everyone().some(player => {
  if (!player.isValid || player.dimension.id !== dimension.id || player.getGameMode() === "Spectator") return false;
  const far = dist(player.location, at);
  return far < 16 || far < 80 && clear(dimension, player.getHeadLocation(), { x: at.x, y: at.y + 1.2, z: at.z });
});
const night = () => clock() >= SLEEP && clock() < WAKE;
const lordOf = ({ trip, entity }) => {
  const player = trip.lord && everyone().find(p => p.id === trip.lord);
  return player?.isValid && player.dimension.id === entity.dimension.id && alive(player) && player.getGameMode() !== "Spectator" ? player : undefined;
};

/** Er zieht weiter: Das Bett wird frei, er geht die Straße hinunter und ist bald fort. */
function depart(body) {
  body.trip.gone = true;
  delete body.trip.bed;
  keep(body);
}
function innGone({ entity, trip }) {
  if (!trip.at || !entity.dimension.isChunkLoaded(P(trip.at))) return false;
  const there = entity.dimension.getBlock(P(trip.at))?.typeId;
  return !!there && there !== REGISTER;
}

function decide(body) {
  const { entity, trip } = body, time = now();
  if (trip.lord) return time >= trip.until || time < trip.until - SERVICE - 200 ? ["abschied", farewell] : ["dienst", service];
  if (serving(body) && body.resting !== 1) return ["bedienen", serve];
  if (trip.gone) return ["weiter", leave];
  // lange nicht geladen gewesen: längst weitergezogen
  if (time > trip.leave + 12000 && !visible(entity.dimension, entity.location)) return ["fort", vanish];
  if (innGone(body) || time >= trip.leave && body.resting !== 1) {
    depart(body);
    return ["weiter", leave];
  }
  if (night() && trip.bed && time < trip.leave) return ["schlafen", sleep];
  return ["schänke", linger];
}
mind(TRAVELER, { adopt, decide });
claims.push((dimension, bed) => everyBody(TRAVELER).some(({ entity, trip }) => trip.bed && entity.dimension.id === dimension.id && same(trip.bed, bed)));

function* sleep(body) {
  const { trip, entity } = body, start = clock();
  yield* sleepIn(body, P(trip.bed), {
    clock, from: SLEEP, late: Math.max(LATE, start + 600), awake: () => ask("sleepless", {}, false),
    lost() {
      delete trip.bed;
      if (entity.isValid) keep(body);
    },
  });
}

/** Abends und morgens bleibt er in der Schankstube beim Gästebuch: ein paar Schritte, ein Schluck, ein Wort. */
function* linger(body) {
  const { entity, trip } = body, { dimension } = entity;
  hold(body, undefined);
  if (!trip.at) return yield* stroll(body, entity.location, 5);
  const register = P(trip.at), middle = { x: register.x + 0.5, y: register.y, z: register.z + 0.5 };
  if (flat(entity.location, middle) > HOME || Math.abs(entity.location.y - middle.y) > 3) {
    if (yield* go(body, middle, { speed: HURRY, reach: 3.2, jump: false, patience: 1200 })) return;
    // findet er nicht hinein (jemand hat gebaut), steht er bald drinnen – ungesehen
    const inside = standNear(dimension, middle, { from: 1, to: 4, up: 0, down: 1 });
    if (inside && !visible(dimension, entity.location) && !visible(dimension, inside)) entity.teleport(inside);
    yield 40;
    return;
  }
  const a = Math.random() * Math.PI * 2, r = 1.5 + Math.random() * (HOME - 2.5);
  const spot = standNear(dimension, { x: middle.x + Math.cos(a) * r, y: middle.y, z: middle.z + Math.sin(a) * r }, { to: 1, up: 0, down: 1 });
  if (spot) yield* go(body, spot, { speed: STROLL, reach: 0.7, jump: false, strict: true, patience: 300 });
  hold(body, "minecraft:potion");
  for (let i = 0; i < 4; i++) {
    const other = everyBody(TRAVELER).find(b => b !== body && b.entity.isValid && !b.resting && dist(b.entity.location, entity.location) < 5)?.entity ?? dimension.getPlayers({ location: entity.location, maxDistance: 6, closest: 1 })[0];
    if (other) face(entity, other.location);
    gesture(entity, Math.random() < 0.5 ? "eat" : other ? "talk" : "nod");
    yield 60 + Math.floor(Math.random() * 60);
  }
}

/** Die Straße hinunter, fort von der Herberge – und wenn niemand mehr hinsieht, ist er weg. */
function* leave(body) {
  const { entity, trip } = body, { dimension } = entity, start = system.currentTick;
  hold(body, undefined);
  for (;;) {
    const from = trip.at ? P(trip.at) : entity.location, a = Math.random() * Math.PI * 2;
    const x = Math.floor(from.x + Math.cos(a) * 40), z = Math.floor(from.z + Math.sin(a) * 40), ground = groundAt(dimension, x, z);
    const goal = ground && !ground.water ? { x: x + 0.5, y: ground.y + 1, z: z + 0.5 } : undefined;
    const walk = goal && go(body, goal, { speed: WALK, reach: 3, up: 3, jump: false, patience: 900 });
    for (let step = walk?.next(); step && !step.done; step = walk.next()) {
      const time = system.currentTick - start;
      if (time > 3600 || time > 400 && !visible(dimension, entity.location)) {
        walk.return();
        entity.remove();
        return;
      }
      yield step.value;
    }
    yield 20;
    const time = system.currentTick - start;
    if (time > 3600 || time > 400 && !visible(dimension, entity.location)) return void entity.remove();
  }
}
function* vanish({ entity }) {
  entity.remove();
}

// ------------------------------------------------------------------------------------------------ Ankunft
/** Meist einer oder zwei, manchmal drei, selten keiner. */
function roll() {
  const r = Math.floor(Math.random() * 20);
  return r < 2 ? 0 : r < 9 ? 1 : r < 16 ? 2 : 3;
}
export const guests = register => everyBody(TRAVELER).filter(({ trip }) => trip.at && same(trip.at, A(register)) && !trip.gone && !trip.lord);
const GROUND = /:(grass_block|dirt|coarse_dirt|dirt_with_roots|podzol|mycelium|sand|red_sand|stone|granite|diorite|andesite|snow|clay|hardened_clay|mud|moss_block)$/;
const STREET = /:(grass_path|gravel|cobblestone|mossy_cobblestone|stone_bricks|packed_mud|coarse_dirt|\w*cobble\w*|\w*paving\w*|\w*path\w*)$/;

/** Ein Platz ein Stück die Straße hinunter: draußen auf festem Grund, nicht zu hoch oder zu tief, am liebsten auf einem Weg. */
function onTheRoad(dimension, register, anywhere) {
  let best;
  for (let i = 0; i < 40; i++) {
    const a = Math.random() * Math.PI * 2, r = AWAY[0] + Math.random() * (AWAY[1] - AWAY[0]), x = Math.floor(register.x + Math.cos(a) * r), z = Math.floor(register.z + Math.sin(a) * r);
    const found = groundAt(dimension, x, z), at = found && { x: x + 0.5, y: found.y + 1, z: z + 0.5 };
    if (!at || found.water || Math.abs(at.y - register.y) > 10 || !(GROUND.test(found.id) || STREET.test(found.id)) || !standable(dimension, at) || !anywhere && visible(dimension, at)) continue;
    if (STREET.test(found.id)) return at;
    best ??= at;
  }
  return best;
}
/** Ein Platz in der Schankstube nahe beim Gästebuch. */
function inTheInn(dimension, register, anywhere) {
  const spots = [];
  for (let dx = -4; dx <= 4; dx++) {
    for (let dz = -4; dz <= 4; dz++) {
      const y = [0, -1].map(dy => register.y + dy).find(height => standable(dimension, { x: register.x + dx, y: height, z: register.z + dz }));
      if (y === undefined || !dx && !dz) continue;
      const at = { x: register.x + dx + 0.5, y, z: register.z + dz + 0.5 };
      if (anywhere || !visible(dimension, at)) spots.push(at);
    }
  }
  return pick(spots);
}
const loaded = (dimension, at, r) => [[-r, -r], [-r, r], [r, -r], [r, r]].every(([x, z]) => dimension.isChunkLoaded({ x: at.x + x, y: at.y, z: at.z + z }));

/**
 * Lässt an diesem Gästebuch Reisende einkehren, einmal je Abend: `count` viele (sonst, wie es der Zufall will), nie mehr, als Betten frei sind.
 * `road`: Sie kommen die Straße herauf, sonst stehen sie schon in der Schankstube; beides nur, wo es niemand sieht (`anywhere`: überall). Findet keiner
 * einen Platz, wird es später noch einmal versucht. Gibt die Neuen zurück.
 */
export function arrive(dimension, register, { count = roll(), anywhere = false, road = clock() < ROAD } = {}) {
  const id = key(A(register)), { days } = inns.data, day = Math.floor(now() / DAY.length);
  if ((days[id] ?? -1) >= day || !loaded(dimension, register, road ? AWAY[1] + 2 : RANGE) || dimension.getBlock(register)?.typeId !== REGISTER) return [];
  const staying = guests(register), open = beds(dimension, register).filter(bed => free(dimension, bed)), arrived = [];
  const wanted = Math.min(count, open.length, MOST - staying.length);
  // möglichst verschiedene – auch neben denen, die schon da sind
  const sorts = KINDS.filter(sort => !staying.some(({ trip }) => trip.kind === sort)).sort(() => Math.random() - 0.5);
  const off = (day + 1) * DAY.length + LEAVE[0] + Math.floor(Math.random() * LEAVE[1]);
  for (let i = 0; i < wanted; i++) {
    const at = road ? onTheRoad(dimension, register, anywhere) : inTheInn(dimension, register, anywhere);
    if (!at) break;
    const entity = dimension.spawnEntity(TRAVELER, at, { initialPersistence: true });
    face(entity, { x: register.x + 0.5, y: at.y, z: register.z + 0.5 });
    setup(entity, { kind: sorts[i] ?? pick(KINDS), register, bed: open.splice(Math.floor(Math.random() * open.length), 1)[0], leave: off });
    arrived.push(entity);
  }
  if (wanted > 0 && !arrived.length && !anywhere) return arrived;
  for (const [other, last] of Object.entries(days)) if (last < day - 1) delete days[other];
  days[id] = day;
  inns.touch();
  return arrived;
}
export const forgetArrivals = () => (inns.data.days = {}, inns.touch());

/** Welche Spalten (16 × 16) heute Abend schon nach Gästebüchern durchsucht sind. Sie stehen in Dörfern, in Siedlungen und wo jemand eines hinstellt. */
const looked = new Set();
let evening = -1;
function* survey() {
  const today = Math.floor(now() / DAY.length);
  if (evening !== today) {
    evening = today;
    looked.clear();
  }
  for (const player of everyone()) {
    if (!player.isValid || player.dimension.id !== "minecraft:overworld" || player.getGameMode() === "Spectator") continue;
    const { dimension, location: at } = player, low = Math.max(-60, Math.floor(at.y) - 28), high = Math.min(300, Math.floor(at.y) + 28);
    for (let x = (Math.floor(at.x) - NEAR) >> 4; x <= (Math.floor(at.x) + NEAR) >> 4; x++) {
      for (let z = (Math.floor(at.z) - NEAR) >> 4; z <= (Math.floor(at.z) + NEAR) >> 4; z++) {
        const id = `${x},${z},${low >> 4}`;
        if (looked.has(id) || !dimension.isChunkLoaded({ x: x * 16 + 8, y: at.y, z: z * 16 + 8 })) continue;
        looked.add(id);
        for (const found of dimension.getBlocks(new BlockVolume({ x: x * 16, y: low, z: z * 16 }, { x: x * 16 + 15, y: high, z: z * 16 + 15 }), { includeTypes: [REGISTER] }, true).getBlockLocationIterator()) registers.set(key(A(found)), found);
        yield;
      }
    }
    for (const [id, register] of registers) {
      if (!player.isValid) break;
      if (Math.max(Math.abs(register.x - player.location.x), Math.abs(register.z - player.location.z)) > NEAR) continue;
      const there = dimension.isChunkLoaded(register) && dimension.getBlock(register)?.typeId;
      if (there && there !== REGISTER) registers.delete(id);
      else arrive(dimension, register);
      yield;
    }
  }
}
let surveying = false;
every(100, () => {
  const time = clock();
  if (surveying || time < FROM || time >= UNTIL || !world.gameRules.doMobSpawning) return;
  surveying = true;
  job(evenings(), "Herbergen");
}, "Herbergen");
function* evenings() {
  try {
    yield* survey();
  } finally {
    surveying = false;
  }
}

// ------------------------------------------------------------------------------------------------ Ansprechen und Handeln
traderOf(TRAVELER, entity => {
  const body = bodyOf(entity);
  if (!body) return undefined;
  const { trip, woman } = body;
  return {
    kind: `traveler/${trip.kind}`, name: trip.name, sort: t(`entity.kingdomsatwar.traveler.${trip.kind}${woman ? ".female" : ""}`), woman,
    first() {
      const own = [];
      if (trip.news?.goal) own.push({ special: "rumor_map", get: ["minecraft:filled_map", 1], pay: MAP[trip.kind], earn: 0, name: t("item.kingdomsatwar.map.rumor", trip.news.place), icon: "textures/items/map_filled" });
      if (trip.kind === "mercenary" && !trip.lord) own.push({ special: "hire", get: ["minecraft:iron_sword", 1], pay: HIRE, earn: 0, name: t("traveler.kingdomsatwar.hire.offer"), icon: "textures/items/iron_sword" });
      return own;
    },
    make({ player, offer }) {
      if (offer.special === "rumor_map") {
        emit("feat", { player, id: "adventure/inn_rumor" });
        return mapTo("rumor", trip.news.goal, { label: trip.news.place });
      }
      const no = hireRefusal(body, player);
      if (no) return void says(player, body, no);
      Object.assign(trip, { lord: player.id, until: now() + SERVICE });    // (sofort: Im selben Augenblick fragt vielleicht noch jemand, und beide hätten bezahlt)
      system.run(() => hire(body, player));
      return true;
    },
  };
});

/** Er grüßt, erzählt, was er gehört hat (gesucht wird nur beim ersten Mal), und zeigt seine Ware. */
export async function meet(entity, player) {
  const body = bodyOf(entity);
  if (!body || busy(player)) return;
  const { trip } = body;
  if (body.resting === 1) return void actionbar(player, "§7", t("traveler.kingdomsatwar.asleep", trip.name));
  welcome(body, player);
  face(entity, player.location);
  if (!trip.news) {
    // (in neuem Land überlegt er eine Weile, wo er vorbeigekommen ist: Man sieht und hört, dass er dabei ist)
    say(body, "ambient");
    gesture(entity, "nod");
    if (body.thinking) return;
    body.thinking = true;
    try {
      trip.news = await eagerly(tidings(trip.kind, player, entity));
    } finally {
      body.thinking = false;
    }
    if (!entity.isValid || !player.isValid) return;
    keep(body);
    if (player.dimension.id !== entity.dimension.id || dist(player.location, entity.location) > 8) return;      // (inzwischen weitergegangen: Dann springt ihm unterwegs kein Fenster auf)
  }
  says(player, body, trip.news.line);
  gesture(entity, "talk");
  await openShop(player, entity);
}
talk(TRAVELER, (entity, player) => void meet(entity, player));

// ------------------------------------------------------------------------------------------------ Der Söldner im Dienst
function hireRefusal({ trip }, player) {
  if (trip.kind !== "mercenary") return t("traveler.kingdomsatwar.hire.not_for_hire");
  if (trip.lord) return t(`traveler.kingdomsatwar.hire.${trip.lord === player.id ? "already_yours" : "taken"}`);
  return undefined;
}
/** Er folgt seinem Herrn einen Tag lang und kämpft für ihn. */
export function hire(body, player) {
  const { trip, entity } = body;
  Object.assign(trip, { lord: player.id, until: now() + SERVICE, gone: undefined, bed: undefined });
  keep(body);
  label(body);
  body.customer = undefined;
  body.ask = body.wake = 0;
  entity.dimension.playSound("armor.equip_chain", entity.location, { volume: 1, pitch: 0.9 });
  says(player, body, t("traveler.kingdomsatwar.hire.hired"));
  emit("feat", { player, id: "adventure/inn_hire" });
}
/** Der Tag ist um: Er verabschiedet sich und zieht weiter. */
function* farewell(body) {
  const { trip } = body, player = everyone().find(p => p.id === trip.lord);
  if (player?.isValid) says(player, body, t("traveler.kingdomsatwar.hire.farewell"));
  delete trip.lord;
  delete trip.until;
  delete trip.at;                                                          // zurück in die Herberge geht er nicht
  label(body);
  depart(body);
}
answer("owner", ({ entity }) => (entity.typeId === TRAVELER ? bodyOf(entity)?.trip.lord : undefined));

/** Herr -> { foe, until }: mit wem er sich gerade schlägt */
const quarrels = new Map();
onFight((player, foe) => void quarrels.set(player.id, { foe, until: system.currentTick + 200 }));
/** Wen er sich vornimmt: mit wem sein Herr kämpft, wer ihn selbst angriff, ein Ungeheuer nahe beim Herrn (seit Java 1.1.4 auch einen Creeper). */
const CREEPER = "minecraft:creeper";
function foeFor(body, lord) {
  const { entity } = body, fits = foe => foe && alive(foe) && foe.dimension.id === entity.dimension.id && foe.id !== entity.id && foe.typeId !== TRAVELER && (foe.typeId === CREEPER || mayFight(entity, foe)) && dist(foe.location, entity.location) < 24;
  const quarrel = quarrels.get(lord.id);
  if (quarrel?.until > system.currentTick && fits(quarrel.foe)) return quarrel.foe;
  if (body.hit?.until > system.currentTick && fits(body.hit.foe)) return body.hit.foe;
  return entity.dimension.getEntities({ location: lord.location, maxDistance: 10, families: ["monster"] })
    .filter(foe => (foe.typeId === CREEPER || isFoe(foe)) && fits(foe) && clear(entity.dimension, entity.getHeadLocation(), foe.getHeadLocation()))
    .sort((a, b) => dist(a.location, entity.location) - dist(b.location, entity.location))[0];
}
/** Neben den Herrn, auf festen Boden. */
function catchUp(body, lord) {
  const at = lord.location, a = Math.random() * Math.PI * 2;
  const spot = standNear(lord.dimension, { x: at.x + Math.cos(a) * 3, y: at.y, z: at.z + Math.sin(a) * 3 }, { to: 3, up: 1, down: 2 });
  if (!spot) return;
  stopWalk(body.entity);
  body.entity.teleport(spot);
}
function* service(body) {
  const { entity } = body;
  rest(body);
  hold(body, "minecraft:iron_sword");
  let foe, look = 0;
  try {
    for (;;) {
      const lord = lordOf(body), tick = system.currentTick;
      if (!lord) {
        yield 40;
        continue;
      }
      if (tick >= look || foe && !alive(foe)) {
        look = tick + 10;
        foe = foeFor(body, lord);
      }
      const far = dist(lord.location, entity.location), danger = shelter(entity, (body.fuse ??= {}), foe && { id: foe.id, at: (body.swing ?? 0) - SWING });
      if (danger) {
        // (ein Creeper zischt: erst fort, dann weiterkämpfen)
        if (danger.way) walkAlong(entity, danger.way, { speed: LEAP, reach: 0.8 });
        else if (danger.spot) walkTo(entity, danger.spot, { speed: LEAP, reach: 0.8, jump: false });
        else {
          stopWalk(entity);
          face(entity, danger.creeper.location);
        }
      } else if (far > 24 || body.lagging && far > 9) {
        catchUp(body, lord);
        body.lagging = false;
      } else if (foe) attack(body, foe, { damage: SWORD, pause: SWING });
      else if (far > (body.near ? 4.5 : 2.8)) {
        body.near = false;
        const state = walkTo(entity, lord.location, { speed: far > 8 ? RUN : HURRY, reach: 2.4, up: 3, jump: false });
        body.lagging = state === "lost";
      } else {
        body.near = true;
        stopWalk(entity);
        if (tick % 40 < 5) face(entity, lord.location);
        const life = health(entity);
        if (tick % 60 < 5 && life.currentValue < life.effectiveMax) life.setCurrentValue(Math.min(life.effectiveMax, life.currentValue + 1));
      }
      yield foe?.typeId === CREEPER || danger ? 2 : foe ? 4 : 5;
    }
  } finally {
    if (entity.isValid) {
      stopWalk(entity);
      hold(body, undefined);
    }
  }
}

/** Unter dem Gambeson trägt er ein Kettenhemd; sein eigener Herr trifft ihn nie. */
onDamage("Söldner", 150, hit => {
  if (hit.target?.typeId !== TRAVELER) return;
  const trip = bodyOf(hit.target)?.trip;
  if (!trip) return;
  if (trip.lord && hit.attacker?.id === trip.lord) hit.cancel = true;
  else if (trip.kind === "mercenary" && !["void", "drowning", "fall", "starve", "magic", "override"].includes(hit.cause)) hit.amount *= 1 - Math.max(ARMOR / 5, ARMOR - hit.amount / 2) / 25;
});
kind(TRAVELER, {
  hurt(entity, { damageSource }) {
    const body = bodyOf(entity), foe = damageSource.damagingEntity;
    if (!body) return;
    if (foe?.isValid && foe.typeId !== "minecraft:player") body.hit = { foe, until: system.currentTick + 200 };
    if (body.resting === 1 && !body.trip.lord) quit(body);
  },
  die(entity) {
    const body = bodyOf(entity), player = body?.trip.lord && everyone().find(p => p.id === body.trip.lord);
    if (player?.isValid) tell(player, "§c", t("traveler.kingdomsatwar.hire.fallen", titleOf(body)));
  },
});
