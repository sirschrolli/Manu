// Was ein Treffer unserer Geschosse außer Schaden bewirkt, und was danach mit ihnen geschieht: stecken bleiben, aufheben, zerbrechen, zurückkehren.
//
// Nur für Geschosse, die ein Spieler wirft oder schießt (und für herrenlose). Monster und Bosse werfen dieselben Wesen, bestimmen aber selbst, was
// sie anrichten; für sie gibt es hier einzelne Wirkungen zum Benutzen: snare, spin, gust, chill, entangle.
//
// Sturmdreizack: `throwTrident(player, geschwindigkeit)`. Er kehrt von selbst zurück und sagt es an: emit("trident_back", { owner, trident }).
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { stash } from "../core/coins.js";
import { alive, around, effect, hurt, push } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { give } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { kind } from "../core/kinds.js";
import { placeForAWhile } from "../core/temporary.js";
import { guard, later } from "../core/time.js";
import { add, dist, floor, len, mul, norm, rand, sub } from "../core/vec.js";
import { momentum, mountBelow } from "../core/riding.js";
import { chill as freeze, freeze as frozen } from "../mobs/frost.js";
import { pack, unpack } from "./stack.js";

const MOD = "kingdomsatwar:";
/** Geworfene Waffen: Gegenstand und wie oft er beim Treffer zerbricht. */
const THROWN = {
  [`${MOD}thrown_knife`]: { item: `${MOD}throwing_knife`, breaks: 0.08 },
  [`${MOD}thrown_axe`]: { item: `${MOD}throwing_axe`, breaks: 0.06 },
  [`${MOD}thrown_javelin`]: { item: `${MOD}javelin`, breaks: 0.04 },
  [`${MOD}thrown_frost_spear`]: { item: `${MOD}frost_spear`, breaks: 0 },
  [`${MOD}thrown_bola`]: { item: `${MOD}bola`, breaks: 0.25 },
};
/** Pfeile und was man aufhebt (der Brandsatz ist verbrannt, es bleibt ein gewöhnlicher Pfeil). */
const ARROWS = {
  [`${MOD}steel_arrow_shot`]: `${MOD}steel_arrow`, [`${MOD}silver_arrow_shot`]: `${MOD}silver_arrow`, [`${MOD}barbed_arrow_shot`]: `${MOD}barbed_arrow`,
  [`${MOD}fire_arrow_shot`]: "minecraft:arrow", [`${MOD}star_arrow`]: "minecraft:arrow", [`${MOD}tipped_arrow_shot`]: "minecraft:arrow",
};
const TRIDENT = `${MOD}storm_trident`;
const NOTE = "kaw:stack";
const STUCK = `${MOD}stuck`;
const LIES = 1200;                    // so lange (Ticks) liegt etwas herum, wie ein Pfeil in Java
const BOLA_TICKS = 80;

const isPlayer = entity => entity?.typeId === "minecraft:player";
const ownerOf = shot => {
  const owner = shot.isValid ? shot.getComponent("minecraft:projectile")?.owner : undefined;
  return owner?.isValid ? owner : undefined;
};
const ours = shot => {
  const owner = ownerOf(shot);
  return !owner || isPlayer(owner);
};
const height = entity => entity.getAABB().extent.y * 2;
const middle = (entity, share = 0.5) => add(entity.location, { x: 0, y: height(entity) * share, z: 0 });

// ------------------------------------------------------------------------------------------------ Einzelne Wirkungen
/** Was Silber fürchtet: Untote, Werwesen und Schattenwesen (die Merkmale `undead`, `werebeasts` und `shadow_creatures` der Java-Mod; dem Wither fehlt in Bedrock die Familie). */
const BANE = new Set(["minecraft:wither", ...["werewolf", "shade_stalker", "crystal_crawler", "night_wing", "shadow_archivist"].map(id => MOD + id)]);
export const isBane = entity => BANE.has(entity.typeId) || !!entity.getComponent("minecraft:type_family")?.hasTypeFamily("undead");

/** Netz um die Füße (bei Großen auch um den Leib). Festhalten kann ein eigener Block in Bedrock niemanden, das übernimmt die Langsamkeit. */
export function snare(victim, ticks = 70) {
  const feet = floor(victim.location);
  let held = placeForAWhile(victim.dimension, feet, `${MOD}gladiator_net`, ticks);
  if (height(victim) > 1.2) held = placeForAWhile(victim.dimension, { ...feet, y: feet.y + 1 }, `${MOD}gladiator_net`, ticks) || held;
  effect(victim, "slowness", ticks, held ? 5 : 3);
  try {
    victim.clearVelocity();
  } catch {
    // Spieler lassen sich nicht anhalten; das Netz tut es
  }
  sound(victim.dimension, `${MOD}item.gladiator_net.snare`, victim.location, { volume: 1.6 });
}

/** Spannt Sternennetz in die Luft um eine Stelle; nach ein paar Sekunden zerfällt es. */
export function spin(dimension, at) {
  const p = floor(at);
  for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) for (let y = 0; y <= 1; y++) {
    if ((Math.abs(x) + Math.abs(z) === 2 && Math.random() < 0.5) || (y && Math.random() < 0.67)) continue;
    placeForAWhile(dimension, { x: p.x + x, y: p.y + y, z: p.z + z }, `${MOD}star_web`, 120 + Math.floor(Math.random() * 30), { "kaw:temporary": true });
  }
}

/** Die Böe des Sturmdreizacks: Wer nah steht, nimmt Schaden und fliegt. */
export function gust(dimension, at, owner, damage = 4, radius = 2.6) {
  sound(dimension, `${MOD}item.storm_trident.burst`, at, { volume: 2 });
  particle(dimension, "minecraft:wind_explosion_emitter", add(at, { x: 0, y: 0.3, z: 0 }));
  for (const victim of around(dimension, at, radius + 0.5, owner, e => !(isPlayer(owner) && isPlayer(e)))) {
    if (Math.abs(victim.location.y - at.y) > 3) continue;
    hurt(victim, damage, owner, "entityExplosion");
    push(victim, at, 0.8, 0.55);
  }
}

const hits = new Map();
/** Der Frostspeer: jeder Treffer macht langsam, jeder dritte am selben Gegner friert ihn für einige Augenblicke ein. */
export function chill(victim) {
  effect(victim, "slowness", 60, 1);
  particle(victim.dimension, "SNOWFLAKE", middle(victim, 0.6), { count: 10, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.02 });
  const count = (hits.get(victim.id) ?? 0) + 1;
  if (count < 3) return void hits.set(victim.id, count);
  hits.delete(victim.id);
  if (hits.size > 512) hits.clear();
  effect(victim, "slowness", 70, 5);
  effect(victim, "mining_fatigue", 70, 2);
  effect(victim, "weakness", 70, 1);
  frozen(victim, 140);                                                    // die Kälte beißt noch eine Weile
  particle(victim.dimension, "BLOCK", middle(victim, 0.5), { count: 30, spread: { x: 0.35, y: 0.6, z: 0.35 }, speed: 0.1, block: "minecraft:packed_ice" });
  sound(victim.dimension, "POWDER_SNOW_BREAK", victim.location, { volume: 1.2, pitch: 0.6 });
  sound(victim.dimension, "GLASS_BREAK", victim.location, { volume: 0.6, pitch: 1.6 });
}

/** Die Bola: ein paar Sekunden fast kein Vorankommen, auch für das Reittier. */
export function entangle(victim) {
  for (const entity of [victim, mountBelow(victim)]) if (entity) effect(entity, "slowness", BOLA_TICKS, 4);
}

// ------------------------------------------------------------------------------------------------ Treffer
/** Das Silber zählt doppelt, noch bevor der Treffer sitzt. */
onDamage("Silberpfeil", 20, hit => {
  if (hit.projectile?.typeId === `${MOD}silver_arrow_shot` && isBane(hit.target)) hit.amount *= 2;
});

const effects = {
  silver_arrow_shot(victim) {
    if (!isBane(victim)) return;
    give(victim, "glowing", 60, 0, { quiet: true });
    particle(victim.dimension, "end_rod", middle(victim, 0.6), { count: 18, spread: { x: 0.3, y: 0.45, z: 0.3 }, speed: 0.05 });
    particle(victim.dimension, "dust", middle(victim, 0.6), { color: 0xe6eeff, size: 1.3, count: 10, spread: { x: 0.35, y: 0.5, z: 0.35 } });
    sound(victim.dimension, "chime.amethyst_block", victim.location, { volume: 1.2, pitch: 1.5 });
  },
  barbed_arrow_shot: victim => give(victim, "bleeding", 95, 0, { quiet: true }),
  fire_arrow_shot: victim => victim.setOnFire(8, true),
  star_arrow(victim, shot) {
    if (shot.look !== 1) return;
    effect(victim, "slowness", 50, 5);
    give(victim, "glowing", 50, 0, { quiet: true });
    const at = middle(victim), wide = { x: 0.4, y: 0.6, z: 0.4 };
    particle(victim.dimension, "end_rod", at, { count: 16, spread: wide, speed: 0.02 });
    particle(victim.dimension, "dust", at, { color: 0xe4f0ff, size: 1.2, count: 20, spread: wide });
  },
  thrown_axe: (victim, shot) => push(victim, sub(victim.location, shot.way), 0.45, 0.12),
  thrown_frost_spear: chill,
  thrown_bola: entangle,
  ice_chunk: victim => (effect(victim, "slowness", 60), freeze(victim, 100)),
  gladiator_net: victim => snare(victim),
};

/** Klänge beim Auftreffen, für die Bedrock im Wesen selbst kein Ereignis kennt: am Ziel, am Boden – je [Klang, Lautstärke, Tonhöhe] wie in Java. */
const STRIKES = {
  thrown_bola: [["SoundEvents.WOOL_HIT", 1, 1.1], ["SoundEvents.WOOL_PLACE", 0.6, 1.2]],
  ice_chunk: [[`${MOD}entity.ice_chunk.shatter`, 0.8, 1.32], [`${MOD}entity.ice_chunk.shatter`, 0.8, 1.32]],
  gladiator_net: [undefined, [`${MOD}item.gladiator_net.snare`, 1.2, 1.2]],
};
function strike({ type }, { dimension, location }, place) {
  const [id, volume, pitch] = STRIKES[type]?.[place] ?? [];
  if (id) sound(dimension, id, location, { volume, pitch });
}

/** Wo ein Brandpfeil einschlägt, fängt alles daneben Feuer (nicht der Schütze, nie ein Block). */
function flare(dimension, at, owner, victim) {
  for (const near of around(dimension, at, 1.5, owner)) if (near.id !== victim?.id) near.setOnFire(4, true);
  particle(dimension, "flame", at, { count: 16, spread: { x: 0.35, y: 0.25, z: 0.35 }, speed: 0.04 });
  particle(dimension, "large_smoke", { ...at, y: at.y + 0.2 }, { count: 4, spread: { x: 0.2, y: 0.1, z: 0.2 }, speed: 0.02 });
  sound(dimension, "FIRECHARGE_USE", at, { volume: 0.6, pitch: 1.3 });
}

/** Er zündet wie jeder brennende Pfeil, was er trifft: Lagerfeuer, Kerzen und TNT. */
export function kindle(block) {
  if (!block?.isValid) return;
  const { typeId, permutation, dimension } = block;
  if (/^minecraft:(soul_)?campfire$/.test(typeId)) {
    if (!block.isWaterlogged && permutation.getState("extinguished")) block.setPermutation(permutation.withState("extinguished", false));
  } else if (/^minecraft:(\w+_)?candle(_cake)?$/.test(typeId)) {
    if (!block.isWaterlogged && !permutation.getState("lit")) block.setPermutation(permutation.withState("lit", true));
  } else if (typeId === "minecraft:tnt") {
    const at = block.bottomCenter();
    block.setType("minecraft:air");
    dimension.spawnEntity("minecraft:tnt", at);
    sound(dimension, "random.fuse", at);
  }
}

/** Kennung -> { type, owner, way, look, stack, landed }: Ein Geschoss, das beim Treffer verschwindet, kennt man danach nur noch hieraus. */
const flights = new Map();
const used = new Map();
world.beforeEvents.itemUse.subscribe(({ source, itemStack }) => void used.set(source.id, itemStack));

/** So klingt ein Wurf in Java, über Minecrafts allgemeinem Wurflaut: [Klang, Lautstärke, tiefste und höchste Tonhöhe] */
const spear = ["TRIDENT_THROW", 0.8, 0.9, 1.15], toss = ["WITCH_THROW", 0.8, 0.9, 1.15];
const CASTS = {
  thrown_javelin: spear, thrown_frost_spear: spear, thrown_axe: ["PLAYER_ATTACK_SWEEP", 0.8, 0.9, 1.15], thrown_knife: toss, thrown_bola: toss,
  gladiator_net: [`${MOD}entity.ventor.net`, 0.8, 1.3, 1.3], ice_chunk: ["SNOWBALL_THROW", 0.7, 0.35, 0.45],
};
function begin(shot) {
  if (!shot.isValid || !ours(shot)) return;
  const owner = ownerOf(shot), thrown = THROWN[shot.typeId];
  const flight = { type: shot.typeId.slice(MOD.length), owner, way: owner ? owner.getViewDirection() : { x: 0, y: 0, z: 1 }, look: shot.getProperty(`${MOD}look`), born: system.currentTick };
  flights.set(shot.id, flight);
  if (flight.type === "fire_arrow_shot") shot.setOnFire(100, false);                    // der Brandsatz brennt schon im Flug
  // (nur, wer es wirklich in der Hand hatte: Künste, die dieselben Geschosse benutzen, haben ihre eigenen Klänge)
  const cast = CASTS[flight.type];
  if (cast && owner && used.get(owner.id)?.typeId === (thrown?.item ?? shot.typeId)) sound(shot.dimension, cast[0], owner.location, { volume: cast[1], pitch: rand(cast[2], cast[3]) });
  if (thrown && owner && !shot.getDynamicProperty("kaw:back")) {          // (was ein Spiegelschild zurückwarf, bleibt das Stück dessen, der es warf: gear/shields.js)
    const stack = used.get(owner.id);
    if (stack?.typeId === thrown.item) {
      const note = pack(stack);
      if (Object.keys(note).length > 1) shot.setDynamicProperty(NOTE, JSON.stringify(note));
    }
    if (owner.getGameMode() === "Creative") shot.setDynamicProperty("kaw:free", true);
  }
}

world.afterEvents.projectileHitEntity.subscribe(guard("Treffer", event => {
  const victim = event.getEntityHit()?.entity, flight = flights.get(event.projectile?.id);
  if (!flight || flight.struck || !victim?.isValid || victim.id === flight.owner?.id) return;
  flight.struck = true;
  strike(flight, event, 0);
  if (alive(victim)) effects[flight.type]?.(victim, flight);
  if (flight.type === "fire_arrow_shot") flare(event.dimension, event.location, flight.owner, victim);
  if (flight.type === "storm_trident") land(event.projectile, flight, event.location);
  const thrown = THROWN[MOD + flight.type], shot = event.projectile;
  if (!shot.isValid) return;
  if (ARROWS[shot.typeId]) return void later(2, () => shot.isValid && shot.remove());          // er steckt im Ziel (den Schaden teilt core/damage.js im nächsten Tick aus)
  if (!thrown) return;
  if (flight.type === "thrown_bola") {
    flight.legs = { victim, until: system.currentTick + BOLA_TICKS };
    shot.setProperty(`${MOD}wrapped`, Math.min(4, Math.max(0.75, victim.getAABB().extent.x * 3)));
  } else if (Math.random() < thrown.breaks && !shot.getDynamicProperty("kaw:free")) shatter(shot);
}));

world.afterEvents.projectileHitBlock.subscribe(guard("Einschlag", event => {
  const shot = event.projectile, flight = flights.get(shot?.id);
  if (!flight || flight.landed) return;
  flight.landed = true;
  if (!flight.struck) strike(flight, event, 1);
  if (flight.type === "fire_arrow_shot" && !flight.struck) {
    flare(event.dimension, event.location, flight.owner);
    kindle(event.getBlockHit()?.block);
    later(80, () => shot.isValid && shot.extinguishFire(false), "Brandpfeil");          // im Boden glimmt er nur noch ein paar Sekunden
  }
  if (flight.type === "gladiator_net" && !flight.struck) {          // daneben: Es bleibt als Falle liegen
    const { block, face } = event.getBlockHit();
    const step = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], West: [-1, 0, 0], East: [1, 0, 0] }[face];
    placeForAWhile(event.dimension, { x: block.x + step[0], y: block.y + step[1], z: block.z + step[2] }, `${MOD}gladiator_net`, 200, { "kaw:trap": true });
  }
  if (flight.type === "storm_trident") land(shot, flight, event.location);
  if (shot.isValid && (THROWN[shot.typeId] || ARROWS[shot.typeId] || shot.typeId === TRIDENT)) shot.setProperty(STUCK, true);
}));

function shatter(shot) {
  sound(shot.dimension, "random.break", shot.location, { volume: 0.8, pitch: 1.1 });
  for (let i = 0; i < 4; i++) particle(shot.dimension, "minecraft:critical_hit_emitter", shot.location);
  shot.remove();
}

// ------------------------------------------------------------------------------------------------ Danach: liegen, aufheben, um die Beine hängen
const lying = new Map();

/** Aufheben kann es, wer es fast berührt: Java macht die Gestalt des Spielers dafür einen Block breiter und einen halben höher. (Gemessen ab seinen Füßen wäre, was in Kopfhöhe in der Wand steckt, unerreichbar.) */
const touches = ({ location: { x, y, z } }, { location: at }) => Math.abs(x - at.x) <= 1.5 && Math.abs(z - at.z) <= 1.5 && at.y >= y - 1 && at.y <= y + 2.3;
/** Steckt es, darf jeder es aufheben; nach einer Minute ist es fort. */
function lie(shot, item) {
  if (!shot.getProperty(STUCK)) return;
  const since = lying.get(shot.id) ?? lying.set(shot.id, system.currentTick).get(shot.id), age = system.currentTick - since;
  if (age > LIES) return void shot.remove();
  if (age < 8) return;
  const near = shot.dimension.getPlayers({ location: shot.location, maxDistance: 3.2 }).find(player => alive(player) && touches(player, shot));
  if (!near) return;
  if (!shot.getDynamicProperty("kaw:free")) {
    const note = shot.getDynamicProperty(NOTE);
    if (stash(near.getComponent("minecraft:inventory").container, unpack(note ? JSON.parse(note) : { id: item }))) return;          // kein Platz
  }
  sound(shot.dimension, "random.pop", near.location, { volume: 0.3, pitch: 1.4 });
  shot.remove();
}

/**
 * Er kommt aus dem Speicher: Sein Land wurde entladen, während er flog (am Rand des geladenen Landes bleibt er in der Luft stehen, und dann ging der Letzte fort), und von seinem Flug
 * weiß niemand mehr. Ohne das hier stünde er danach für immer dort, und keiner könnte ihn aufheben. Fliegt er noch, geht es weiter; rührt er sich nicht, steckt er.
 */
function resume(shot) {
  if (flights.has(shot.id) || shot.getProperty(STUCK)) return;
  const type = shot.typeId.slice(MOD.length);
  flights.set(shot.id, { type, owner: ownerOf(shot), way: { x: 0, y: 0, z: 1 }, look: shot.getProperty(`${MOD}look`), born: system.currentTick });
  if (type === "thrown_bola") shot.setProperty(`${MOD}wrapped`, 0);
  later(20, () => shot.isValid && len(shot.getVelocity()) < 0.01 && shot.setProperty(STUCK, true), "Geschoss aus dem Speicher");
}

for (const [id, { item }] of Object.entries(THROWN)) kind(id, { every: 5, spawn: begin, load: resume, tick: shot => lie(shot, item) });
for (const [id, item] of Object.entries(ARROWS)) kind(id, { every: 5, spawn: begin, load: resume, tick: shot => lie(shot, item) });
kind([`${MOD}ice_chunk`, `${MOD}gladiator_net`, TRIDENT], { spawn: begin });

// ------------------------------------------------------------------------------------------------ Geworfene Waffen sind Einzelstücke (Java: ThrownGear)
/** Minecrafts eigener Dreizack verrät nicht, was an ihm hängt (Name, Verzauberungen, Abnutzung): Wir merken es uns beim Wurf. */
const PLAIN = "minecraft:thrown_trident";
/** So schnell (Blöcke je Tick) prallt er höchstens ab: Treffen kann er seinen Werfer hier nicht, und mit den vier, mit denen er kommt, flöge er vierzig Blöcke weit über ihn hinaus. */
const BOUNCE = 1.4;
kind(PLAIN, {
  spawn(shot) {
    const owner = ownerOf(shot), stack = isPlayer(owner) ? used.get(owner.id) : undefined;
    if (stack?.typeId !== "minecraft:trident") return;
    if (owner.getGameMode() === "Creative") shot.setDynamicProperty("kaw:free", true);
    else shot.setDynamicProperty(NOTE, JSON.stringify(pack(stack)));
  },
});
/**
 * Das Stück, das in dieser geworfenen Waffe steckt – oder nichts: ein Pfeil, eine Waffe aus der Hand eines Gegners, eine aus dem Kreativmodus. Wer den Ort aufräumt, an dem sie noch
 * steckt (eine Kampfwelt nach dem Sieg), gibt sie damit ihrem Werfer zurück. Der Sturmdreizack kehrt von selbst heim (gear/thrown.js).
 */
export function thrownGear(shot) {
  const mine = THROWN[shot.typeId], item = mine?.item ?? (shot.typeId === PLAIN ? "minecraft:trident" : undefined);
  if (!item || !shot.isValid || shot.getDynamicProperty("kaw:free")) return undefined;
  const note = shot.getDynamicProperty(NOTE);
  return note || mine && shot.getProperty(STUCK) || isPlayer(ownerOf(shot)) ? unpack(note ? JSON.parse(note) : { id: item }) : undefined;
}
/** Ein Geschoss, wie es gerade ist: Im nächsten Tick ist es vielleicht schon fort. */
export function glimpseOf(shot) {
  const v = shot.getVelocity();
  return { entity: shot, type: shot.typeId, thrower: isPlayer(ownerOf(shot)), speed: len(v), own: Object.fromEntries(shot.getDynamicPropertyIds().map(id => [id, shot.getDynamicProperty(id)])) };
}
/**
 * Ein abgelenktes Geschoss (`glimpseOf`) fliegt von `from` aus in Richtung `dir` davon: Das getroffene ist fort, ein gleiches fliegt los und gehört nun `by`. Eine geworfene Waffe bleibt
 * dabei die ihres Werfers: Unsere nehmen mit, was an ihnen hängt; Minecrafts Dreizack fliegt selbst zurück (ein neuer hätte weder Namen noch Verzauberungen, und einer mit Treue käme
 * beim Falschen an).
 */
export function deflect(shot, by, from, dir, speed) {
  const { entity } = shot;
  if (shot.type === PLAIN && shot.thrower) {
    if (!entity.isValid) return entity;
    entity.teleport(from, { keepVelocity: false });
    entity.clearVelocity();
    entity.applyImpulse(mul(dir, Math.min(speed, BOUNCE)));
    return entity;
  }
  if (entity.isValid) entity.remove();
  const back = by.dimension.spawnEntity(shot.type, from), flight = back.getComponent("minecraft:projectile");
  // (es bleibt, was es war: der Speer des Werfers, nicht der, den der Ablenkende zuletzt selbst warf)
  for (const [id, value] of Object.entries({ ...shot.own, "kaw:back": true })) back.setDynamicProperty(id, value);
  if (flight) {
    flight.owner = by;
    flight.shoot(mul(dir, speed));
  } else back.applyImpulse(mul(dir, speed));
  return back;
}

/** Die Bola hängt um die Beine, geht mit und fällt ab (oder reißt). */
kind(`${MOD}thrown_bola`, {
  every: 1,
  tick(shot) {
    const legs = flights.get(shot.id)?.legs;
    if (!legs) return;
    if (alive(legs.victim) && system.currentTick < legs.until) {
      const at = legs.victim.location;
      return void shot.teleport({ x: at.x, y: at.y + Math.min(0.45, height(legs.victim) * 0.25), z: at.z }, { keepVelocity: false });
    }
    flights.get(shot.id).legs = undefined;
    shot.setProperty(`${MOD}wrapped`, 0);
    if (Math.random() < THROWN[shot.typeId].breaks && !shot.getDynamicProperty("kaw:free")) return void shatter(shot);
    shot.setProperty(STUCK, true);          // sie liegt am Boden
  },
});

/** Nach drei Sekunden im Flug erlischt der Sternenpfeil. (Was Pfeile, Dreizack und Eisbrocken hinter sich herziehen, streut das Gerät selbst: tools/kaw/shots.py, TRAILS.) */
kind(`${MOD}star_arrow`, {
  every: 2,
  tick(shot) {
    if (shot.getProperty(STUCK) || system.currentTick - (flights.get(shot.id)?.born ?? 0) <= 60) return;
    particle(shot.dimension, "end_rod", shot.location, { count: 6, spread: 0.1, speed: 0.03 });
    shot.remove();
  },
});

// ------------------------------------------------------------------------------------------------ Sturmdreizack
/** Wirft ihn mit den Zinken voran; Schaden 9, beim Aufschlag die Böe, danach kehrt er heim. Den Gegenstand verwaltet, wer ihn wirft. */
export function throwTrident(player, speed = 2.5) {
  const look = player.getViewDirection(), from = add(player.getHeadLocation(), mul(look, 0.6));
  const trident = player.dimension.spawnEntity(TRIDENT, from), flight = trident.getComponent("minecraft:projectile");
  flight.owner = player;
  begin(trident);
  flight.shoot(add(mul(look, speed), momentum(player)), { uncertainty: 0.4 });
  sound(player.dimension, "item.trident.throw", from, { pitch: 0.9 });
  return trident;
}

function land(trident, flight, at) {
  if (flight.burst) return;
  flight.burst = true;
  gust(trident?.isValid ? trident.dimension : flight.owner.dimension, at, flight.owner);
  flight.home = system.currentTick + 5;
}

kind(TRIDENT, {
  every: 1,
  /** Einer aus dem Speicher gehört niemandem mehr: Wer ihn warf, hat seinen längst wieder (gear/thrown.js). */
  load: trident => flights.has(trident.id) || trident.remove(),
  tick(trident) {
    const flight = flights.get(trident.id);
    if (!flight?.owner) return;
    const age = system.currentTick - flight.born;
    if (!flight.home && age > 200) flight.home = system.currentTick;          // ins Leere geworfen
    if (!flight.home || system.currentTick < flight.home) return;
    const { owner } = flight;
    if (!alive(owner) || owner.dimension.id !== trident.dimension.id) {
      emit("trident_back", { owner, trident, lost: true });
      return void trident.remove();
    }
    if (!flight.back) {
      flight.back = true;
      trident.setProperty(`${MOD}returning`, true);
      sound(trident.dimension, "item.trident.return", trident.location);
    }
    const to = add(owner.location, { x: 0, y: 1.2, z: 0 }), way = sub(to, trident.location), left = dist(to, trident.location);
    if (left < 1.6) {
      emit("trident_back", { owner, trident });
      return void trident.remove();
    }
    const d = norm(way), step = Math.min(left, 1.4);
    trident.teleport(add(trident.location, mul(d, step)), { rotation: { x: Math.asin(d.y) * 180 / Math.PI, y: Math.atan2(d.x, d.z) * 180 / Math.PI }, keepVelocity: false });
  },
});

world.afterEvents.entityRemove.subscribe(({ removedEntityId: id }) => {
  // erst im nächsten Tick: Der Treffer selbst kommt nach dem Verschwinden
  if (flights.has(id)) system.runTimeout(() => flights.delete(id), 2);
  lying.delete(id);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => used.delete(playerId));
