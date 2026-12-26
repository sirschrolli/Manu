// Was ein Block dem antut, der darin steckt oder darauf steht: Dornen stechen, Schlote verbrennen, Treibsand zieht hinab, Boviste stauben,
// Schwebe- und Hubkristalle heben, die Sprungfeder schleudert hinauf. Spieler werden alle vier Ticks geprüft, Tiere und Monster in ihrer Nähe einmal je Sekunde.
import { system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { alive, effect, hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { every, guard } from "../core/time.js";
import { chance, facing } from "../core/vec.js";
import { creative, family, fireproof, isPlayer, spectator } from "../gear/lib.js";
import { fling } from "../mobs/strike.js";
import { brick, look, quietly } from "./careful.js";
import { hatch } from "./nest.js";
import { around } from "./sparkle.js";
import { set, short } from "./ground.js";

const THORNPROOF = new Set(["thorn_wight", "moth_queen", "moon_moth", "miss_mystik", "mystik_image", "thorn_queen"]);
const immune = e => THORNPROOF.has(short(e.typeId));
const cool = e => !fireproof(e) && !e.getEffect("minecraft:fire_resistance");

/** Kennung -> wann er zuletzt Schaden nahm: Mehr als einmal je halber Sekunde tut nichts weh. */
const last = new Map();
function harm(entity, amount, cause, death) {
  if (isPlayer(entity) && (creative(entity) || spectator(entity)) || system.currentTick - (last.get(entity.id) ?? -20) < 10) return false;
  last.set(entity.id, system.currentTick);
  return hurt(entity, amount, undefined, cause, { death });
}
const slow = (e, amplifier, ticks = 10) => effect(e, "slowness", ticks, amplifier, false);
const moves = e => {
  const v = e.getVelocity();
  return v.x * v.x + v.z * v.z > 1e-4;
};

/** Steckt er darin: Kennung -> (Wesen, Block, bewegt er sich?) */
const INSIDE = {
  bramble(e, b, moving) {
    if (family(e, "kaw_dragon", "kaw_boss")) return;
    slow(e, 1);
    if (moving) harm(e, 1.5, "contact");
  },
  thorn_hedge(e, b, moving) {
    if (!immune(e) && (moving || chance(0.05))) harm(e, 1, "contact");
  },
  star_web(e) {
    if (!family(e, "kaw_boss") && !family(e, "arthropod")) {
      slow(e, 5);
      effect(e, "slow_falling", 10, 0, false);
    }
  },
  quicksand: sink,
};
INSIDE.thornbriar = INSIDE.dragon_thorn = INSIDE.bramble;
INSIDE.quagmire = INSIDE.quicksand;

/** Treibsand: langsam hinab – schneller, wer stillhält –, mit Springen mühsam wieder hinauf; wer bis über die Augen darin steckt, erstickt. */
function sink(e, b, moving) {
  slow(e, 4);
  const deep = look(b.dimension, e.getHeadLocation());
  if (deep && INSIDE[short(deep.typeId)] === sink) harm(e, 1, "suffocation", short(deep.typeId));
  if (!isPlayer(e) || e.isFlying) return;
  effect(e, "slow_falling", 10, 0, false);
  const struggling = e.inputInfo.getButtonState("Jump") === "Pressed";
  // Wer eben erst hineinfällt, wird aufgefangen – sonst wäre er bis zum ersten Zug schon anderthalb Blöcke tief
  if (!stuck.has(e.id)) e.applyKnockback({ x: 0, z: 0 }, Math.max(0, Math.min(0.5, -e.getVelocity().y / 2)));
  stuck.set(e.id, { player: e, until: system.currentTick + 5 });
  tug ??= system.runInterval(guard("Treibsand", pull), 1);
  if ((struggling || moving) && chance(0.4)) {
    particle(b.dimension, "block", { x: e.location.x, y: b.y + 1, z: e.location.z }, { block: b.typeId, count: 4, spread: 0.25 });
    if (chance(0.3)) sound(b.dimension, "step.sand", e.location, { volume: 0.5, pitch: 0.7 });
  }
}
/** An diesen Ranken klettert man in Java wie an einer Leiter (Merkmal „climbable“). Den Baustein minecraft:climbable gibt es in 1.26.70 nur in Welten mit Versuchen
 *  (upcoming_creator_features); sobald er ohne geht, ersetzt er `climb`. */
const VINES = /^(?:star|glimmer|glow|\w+_wisteria)_vines(?:_plant)?$/;
const hangs = (player, b) => b && !b.isAir && VINES.test(short(b.typeId)) && !player.isFlying && !player.isGliding && !player.getComponent("minecraft:riding") && !spectator(player);
/** Wer fällt, wird sofort aufgefangen: Bis zum nächsten Rundgang wäre er schon einen Block tief. */
every(1, () => {
  for (const player of everyone()) {
    if (player.isOnGround || stuck.has(player.id)) continue;
    const b = look(player.dimension, player.location);
    if (b && INSIDE[short(b.typeId)] === sink) sink(player, b, false);
    else if (hangs(player, b)) {
      stuck.set(player.id, { player, until: Infinity, vine: { soft: 0, hold: undefined } });
      tug ??= system.runInterval(guard("Treibsand", pull), 1);
    }
  }
}, "Treibsand: auffangen");

/** Klettern wie in Java: springen (oder gegen die Wand dahinter laufen) hinauf, 0,13 Blöcke je Tick; geduckt hält man sich fest; sonst höchstens 0,15 hinab. */
const RISE = 0.13, SLIDE = -0.14;
/** Für die Proben: Diese halten die Sprungtaste (ein simulierter Spieler hat keine Tasten). */
export const jumping = new Set();
/** Läuft jeden Tick, aber nur für den, der gerade in einer Ranke hängt. `vine`: { soft: bis wann er langsam fällt, hold: auf welcher Höhe er sich geduckt festhält } */
function climb(player, vine) {
  // (langsamer Fall: Wer sich an einer Ranke fängt, nimmt unten keinen Schaden)
  if (system.currentTick >= vine.soft) {
    effect(player, "slow_falling", 10, 0, false);
    vine.soft = system.currentTick + 5;
  }
  const { x, y } = player.inputInfo.getMovementVector(), v = player.getVelocity();
  let push = v.y < -0.15 ? SLIDE : undefined;
  if (player.isJumping || player.inputInfo.getButtonState("Jump") === "Pressed" || jumping.has(player.id) || (x || y) && v.x * v.x + v.z * v.z < 1e-4) {
    push = RISE;
    vine.hold = undefined;
  } else if (player.isSneaking) {
    // (ein kleiner fester Zug hält ihn nicht: Bis 0,01 verschluckt ihn das Spiel, gemessen sank er 0,01 je Tick. Darum bis zu der Höhe hinauf, auf der er zugriff.)
    vine.hold ??= player.location.y;
    const low = vine.hold - player.location.y;
    push = low > 0.01 ? Math.min(0.12, 0.03 + low / 2) : undefined;
  } else vine.hold = undefined;
  if (push !== undefined) player.applyKnockback({ x: 0, z: 0 }, push);
}

/** Wer gerade versinkt: jeden Tick ein kleiner Zug, damit es gleichmäßig geht (gemessen: 0,017 Blöcke je Tick, in Bewegung 0,005, beim Springen hinauf 0,04). */
const stuck = new Map(), STILL = -0.003, MOVING = 0.002, STRUGGLE = 0.058;
/** … und wer in der Blasensäule einer heißen Quelle schwimmt, den trägt sie hinauf (geduckt taucht man darin hinab). */
const COLUMN = 0.17;
let tug;
function pull() {
  for (const [id, { player, until, vent, vine }] of stuck) {
    if (!player.isValid || system.currentTick > until || vine && (player.isOnGround || !hangs(player, look(player.dimension, player.location)))) {
      stuck.delete(id);
      continue;
    }
    if (vine) {
      climb(player, vine);
      continue;
    }
    if (vent) {
      const { x, z } = player.location;
      if (player.isInWater && !player.isSneaking && Math.abs(vent.x + 0.5 - x) < 0.8 && Math.abs(vent.z + 0.5 - z) < 0.8) player.applyKnockback({ x: 0, z: 0 }, COLUMN);
      continue;
    }
    const { x, y } = player.inputInfo.getMovementVector();
    player.applyKnockback({ x: 0, z: 0 }, player.inputInfo.getButtonState("Jump") === "Pressed" ? STRUGGLE : x || y ? MOVING : STILL);
  }
  if (stuck.size) return;
  system.clearRun(tug);
  tug = undefined;
}

/** Steht er darauf (und schleicht nicht)? */
const UNDER = {
  ember_vent(e) {
    if (cool(e) && harm(e, 2, "magma") && chance(0.2)) e.setOnFire(2, true);
  },
  hydrothermal_vent(e) {
    if (cool(e)) harm(e, 2, "magma");
  },
  glowing_volcanic_rock(e) {
    if (cool(e)) harm(e, 1, "magma");
  },
  charged_stormstone(e) {
    if (!chance(0.1) || !harm(e, 1, "lightning")) return;
    particle(e.dimension, "electric_spark", { ...e.location, y: e.location.y + 0.2 }, { count: 8, spread: 0.3, speed: 0.2 });
    sound(e.dimension, "LIGHTNING_BOLT_IMPACT", e.location, { volume: 0.4, pitch: 1.8 });
  },
  puffball: (e, b) => puff(b),
  spring_plate: (e, b) => spring(b, e),
};

const check = quietly((e, wide) => {
  const { x, y, z } = e.location, { dimension } = e, moving = moves(e), seen = new Set();
  // in einer Hecke steckt nur der Rand: Darum auch an den Seiten schauen
  for (const [dx, dz] of wide ? [[0, 0], [0.36, 0], [-0.36, 0], [0, 0.36], [0, -0.36]] : [[0, 0]]) {
    for (const dy of [0.1, 1]) {
      const b = look(dimension, { x: x + dx, y: y + dy, z: z + dz });
      if (!b || b.isAir) continue;
      const name = short(b.typeId), act = INSIDE[name];
      if (!act || seen.has(name) || dx + dz !== 0 && name !== "thorn_hedge") continue;
      seen.add(name);
      act(e, b, moving);
    }
  }
  if (e.isSneaking) return;
  const under = look(dimension, { x, y: y - 0.08, z });
  if (under && !under.isAir) UNDER[short(under.typeId)]?.(e, under);
});

every(4, () => {
  for (const player of everyone()) if (alive(player) && !spectator(player)) check(player, true);
}, "Blöcke spüren");

every(20, () => {
  const done = new Set();
  for (const player of everyone()) {
    if (!player.isValid) continue;
    const crystals = around(player).filter(({ id }) => id === FLOAT || id === HOIST);
    for (const e of player.dimension.getEntities({ location: player.location, maxDistance: 18, closest: 24, excludeTypes: ["minecraft:item", "minecraft:xp_orb", "minecraft:player"] })) {
      if (done.has(e.id) || !e.getComponent("minecraft:health")) continue;
      done.add(e.id);
      check(e, false);
      if (crystals.length) buoy(e, crystals);
    }
    if (!spectator(player)) lift(player);
  }
  if (last.size > 400) last.clear();
}, "Blöcke spüren (Tiere)");

// ------------------------------------------------------------------------------------------- Was in der Nähe wirkt: Schwebe- und Hubkristalle, Spinneneier
const FLOAT = "kingdomsatwar:float_crystal", HOIST = "kingdomsatwar:lift_crystal";
/** Im Umkreis eines Schwebekristalls ist alles leicht; über einem Hubkristall steigt man auf (geduckt sinkt man wieder). */
function lift(player) {
  const { x, y, z } = player.location;
  for (const { id, at } of around(player)) {
    if (id === "kingdomsatwar:spider_eggs") {
      hatch(player, player.dimension, at);
      continue;
    }
    const dx = at.x + 0.5 - x, dy = at.y + 0.5 - (y + 0.9), dz = at.z + 0.5 - z;
    if (id === "kingdomsatwar:hydrothermal_vent") {
      if (dy < 0 && dx * dx + dz * dz < 2.5 && player.isInWater && !stuck.has(player.id)) {
        stuck.set(player.id, { player, until: system.currentTick + 22, vent: at });
        tug ??= system.runInterval(guard("Treibsand", pull), 1);
      }
      continue;
    }
    if (id === FLOAT && dx * dx + dy * dy + dz * dz <= 49) {
      effect(player, "slow_falling", 30, 0, false);
      effect(player, "jump_boost", 30, 3, false);
    } else if (id === HOIST && dx * dx + dz * dz <= 6.25 && dy <= 1.5) {
      if (player.isSneaking) {
        player.removeEffect("levitation");
        effect(player, "slow_falling", 30, 0, false);
      } else effect(player, "levitation", 24, 2, false);
    }
  }
}
/** Was von selbst fliegt, dem gilt die Schwerkraft ohnehin nicht. */
const FLYING = ["can_fly", "flying_speed", "movement.fly", "movement.hover", "movement.glide"].map(name => `minecraft:${name}`);
/**
 * Dieselbe Schwerkraft gilt allem, was in der Nähe eines Spielers lebt (Java GravityField): In der Kugel des Schwebekristalls sinkt es sacht und springt hoch, in der Säule
 * des Hubkristalls (bis zwanzig Blöcke darüber) steigt es; die Säule geht vor. Bosse bewegen sich selbst und legen solche Zustände gleich wieder ab (boss/core/home.js).
 */
function buoy(e, crystals) {
  const { x, y, z } = e.location, top = e.getHeadLocation().y, middle = (y + top) / 2;
  let up = false, light = false;
  for (const { id, at } of crystals) {
    const flat = (at.x + 0.5 - x) ** 2 + (at.z + 0.5 - z) ** 2, high = at.y + 0.5;
    if (id === HOIST) up ||= flat <= 6.25 && top >= high - 1.5 && y <= high + 20;
    else light ||= flat + (high - middle) ** 2 <= 49;
  }
  if (!up && !light || e.isInWater || family(e, "kaw_boss", "inanimate") || FLYING.some(name => e.hasComponent(name))) return;
  if (up) return effect(e, "levitation", 30, 2, false);
  effect(e, "slow_falling", 30, 0, false);
  effect(e, "jump_boost", 30, 3, false);
}

// ------------------------------------------------------------------------------------------- Sprungfeder
const SPRING = "kingdomsatwar:spring_plate", LAUNCH = 0.92, FORWARD = 0.55, RELOAD = 12;
/** Wer darauf tritt und nicht schleicht, fliegt rund fünf Blöcke hinauf und ein Stück voran; dann steht sie hoch, bis sie wieder gespannt ist. Die Herren der Dungeons wirft sie nicht. */
export function spring(b, e) {
  if (!alive(e) || !e.getComponent("minecraft:health") || e.isSneaking || family(e, "kaw_boss") || (isPlayer(e) && (spectator(e) || e.isFlying)) || b.permutation.getState("kaw:sprung") !== false) return false;
  set(b, { "kaw:sprung": true });
  b.scheduleNamedTick("kaw_reload", RELOAD);
  const v = e.getVelocity(), flat = Math.hypot(v.x, v.z), way = flat > 0.01 ? { x: v.x / flat, z: v.z / flat } : facing(e.getRotation().y), at = b.center(), { dimension } = b;
  fling(e, way.x * FORWARD, LAUNCH, way.z * FORWARD);
  sound(dimension, "PISTON_EXTEND", at, { volume: 0.8, pitch: 1.5 });
  sound(dimension, "CROSSBOW_SHOOT", at, { volume: 0.6, pitch: 0.6 });
  particle(dimension, "crit", at, { count: 8, spread: { x: 0.3, y: 0.1, z: 0.3 }, speed: 0.1 });
  return true;
}
brick("kingdomsatwar:spring", {
  onStepOn: ({ block: b, entity }) => entity?.isValid && void spring(b, entity),
  onNamedTick({ block: b, name }) {
    if (name === "kaw_reload" && set(b, { "kaw:sprung": false })) sound(b.dimension, "CROSSBOW_LOADING_END", b.center(), { volume: 0.5, pitch: 0.8 });
  },
});
// Wer auf sie fällt, den fängt sie ab
onDamage("Sprungfeder", 110.5, hit => {
  if (hit.cause !== "fall" || !hit.target.isValid) return;
  const { dimension, location: { x, y, z } } = hit.target;
  if ([0.1, -0.4].some(dy => look(dimension, { x, y: y + dy, z })?.typeId === SPRING)) hit.cancel = true;
});

// ------------------------------------------------------------------------------------------- Bovist
const CLOUD = 3, REGROW = 240;
/** Er platzt: Eine Wolke Sporen macht allen ringsum schwindlig; nach zwölf Sekunden ist er wieder rund. */
export function puff(b) {
  if (b.permutation.getState("kaw:puffed") !== false) return;
  set(b, { "kaw:puffed": true });
  b.scheduleNamedTick("kaw_regrow", REGROW);
  const at = b.center(), { dimension } = b;
  particle(dimension, "dust", { ...at, y: at.y + 0.3 }, { color: 0x9a7a4a, size: 2.2, count: 40, spread: { x: 1.1, y: 0.6, z: 1.1 } });
  particle(dimension, "white_ash", at, { count: 24, spread: 1.1 });
  sound(dimension, "PUFFER_FISH_BLOW_OUT", at, { volume: 1.2, pitch: 0.6 });
  for (const e of dimension.getEntities({ location: at, maxDistance: CLOUD })) {
    if (!alive(e) || !e.getComponent("minecraft:health") || isPlayer(e) && (creative(e) || spectator(e))) continue;
    effect(e, "nausea", 140);
    effect(e, "slowness", 60);
  }
}
brick("kingdomsatwar:puffs", {
  onStepOn: ({ block: b, entity }) => entity?.isValid && !(isPlayer(entity) && creative(entity)) && puff(b),
  onNamedTick({ block: b, name }) {
    if (name === "kaw_regrow" && set(b, { "kaw:puffed": false })) sound(b.dimension, "PUFFER_FISH_BLOW_UP", b.center(), { volume: 0.8, pitch: 0.7 });
  },
});
world.afterEvents.projectileHitBlock.subscribe(guard("Bovist", quietly(event => {
  const b = event.getBlockHit()?.block;
  if (b?.typeId === "kingdomsatwar:puffball") puff(b);
})));
world.afterEvents.entityHitBlock.subscribe(guard("Bovist", ({ hitBlock: b, damagingEntity: e }) => {
  if (b?.isValid && b.typeId === "kingdomsatwar:puffball" && !(isPlayer(e) && creative(e))) puff(b);
}));
