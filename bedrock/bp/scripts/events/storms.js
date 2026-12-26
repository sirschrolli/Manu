// Sandstürme und Schneestürme (wie Sandstorm und Snowstorm in der Java-Mod): Regnet es anderswo, weht in Wüste und Tafelbergen der Sand und auf den
// Gipfeln der Schnee. Die Sicht reicht in den Böen keine zehn Blöcke weit, Körner schießen mit dem Wind vorbei, der Wind schiebt, und Tiere wie
// Monster verirren sich. Jeder Spieler hat seinen eigenen Sturm: am Rand der Wüste dünner, unter Dach und Fels fast still.
import { system, world } from "@minecraft/server";
import { answer, emit } from "../core/bus.js";
import { particle } from "../core/fx.js";
import { every } from "../core/time.js";
import { clamp, rand } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { clock, wind } from "./clock.js";
import { overworldPlayers } from "./frame.js";
import { biomeAt, FROSTY, openness, overworld, peaks, redSand, sandy, temperatureAt } from "./land.js";
import { isMonster } from "./monsters.js";
import { ground } from "./spirit.js";
import { fog, veil } from "./veil.js";
import { raining, thundering } from "./weather.js";

/** Ab so viel Leben (Wächter, Endgegner, Golems) verirrt sich niemand. */
const BOSS_HEALTH = 80, REACH = 48, SIGHT = 8;

/** Böen von 0 (Pause) bis 1: im Schnee etwas rascher als im Sand. */
export function gust(kind, t = clock()) {
  const wave = kind === "sand" ? 0.28 * Math.sin(t / 173) + 0.14 * Math.sin(t / 61 + 1.3) + 0.08 * Math.sin(t / 23 + 0.7) : 0.3 * Math.sin(t / 131) + 0.13 * Math.sin(t / 47 + 0.4) + 0.07 * Math.sin(t / 19 + 1.9);
  return clamp(0.5 + wave, 0, 1);
}
const isSnowy = (biome, y) => peaks(biome) && temperatureAt(biome, y) < FROSTY;
/** Vom Spielleiter gerufen: tobt eine Weile überall, gleich in welcher Landschaft und bei welchem Wetter. */
let called;
export const callStorm = (kind, ticks = 2400) => void (called = kind && { kind, until: system.currentTick + ticks });
const forced = () => (called && called.until > system.currentTick ? called.kind : (called = undefined));
/** Tobt hier ein Sturm? „sand“, „snow“ oder nichts. */
export function stormAt(dimension, at) {
  if ((!raining() && !forced()) || dimension.id !== overworld().id) return undefined;
  const biome = biomeAt(dimension, at);
  const kind = forced() ?? (sandy(biome) ? "sand" : isSnowy(biome, at.y) ? "snow" : undefined);
  return kind && at.y >= ground(dimension, at.x, at.z) - 3 ? kind : undefined;
}
answer("storm", ({ dimension, at }) => stormAt(dimension, at));

/** Spieler -> { sand, snow: Stärke 0 bis 1, red, stage, name } */
const views = new Map();
world.afterEvents.playerLeave.subscribe(({ playerId }) => views.delete(playerId));
export const stormOf = player => views.get(player.id) ?? { sand: 0, snow: 0, red: 0 };

/** Wie stark er um diesen Spieler toben müsste. */
function wanted(player) {
  const found = { sand: 0, snow: 0, red: 0 };
  if (!raining() && !forced()) return found;
  const { dimension } = player, eye = player.getHeadLocation();
  if (forced()) found[forced()] = 1;
  let red = 0;
  for (let dx = -12; dx <= 12 && !forced(); dx += 12) {
    for (let dz = -12; dz <= 12; dz += 12) {
      const biome = biomeAt(dimension, { x: eye.x + dx, y: eye.y, z: eye.z + dz });
      if (sandy(biome)) {
        found.sand += 1 / 9;
        if (redSand(biome)) red += 1 / 9;
      } else if (isSnowy(biome, eye.y)) found.snow += 1 / 9;
    }
  }
  if (!found.sand && !found.snow) return found;
  const deep = clamp((ground(dimension, eye.x, eye.z) - eye.y - 3) / 8, 0, 1), share = (0.2 + 0.8 * openness(player)) * (1 - deep);
  return { sand: found.sand * share, snow: found.snow * share, red: found.sand ? red / found.sand : 0 };
}

const ease = s => s * s * (3 - 2 * s);
const EDGES = [48, 30, 19, 12.5];
every(10, () => {
  for (const player of overworldPlayers()) {
    const goal = wanted(player), was = views.get(player.id);
    if (!was && !goal.sand && !goal.snow) continue;
    const view = was ?? { sand: 0, snow: 0, red: goal.red, stage: 0, on: undefined };
    views.set(player.id, view);
    for (const kind of ["sand", "snow"]) view[kind] += (goal[kind] - view[kind]) * 0.335;
    if (goal.sand) view.red += (goal.red - view.red) * 0.4;
    const kind = view.sand >= view.snow ? "sand" : "snow", strength = view[kind];
    if (strength < 0.03) {
      if (view.stage) fog(player, "storm");
      veil(player, "storm");
      if (view.on) emit(view.on, { phase: "end", player });
      views.delete(player.id);
      continue;
    }
    // die Sicht: harmonisch überblendet, schon ein halber Sturm nimmt den größten Teil
    const [calm, blast] = kind === "sand" ? [22, 10] : [24, 10];
    const sight = (calm + (blast - calm) * gust(kind)) * (thundering() ? 0.75 : 1), s = ease(clamp(strength, 0, 1));
    const reach = 1 / ((1 - s) / 128 + s / sight);
    let stage = 1 + EDGES.filter(edge => reach < edge).length;
    // nicht an der Grenze zwischen zwei Stufen flackern
    if (view.stage && Math.abs(stage - view.stage) === 1 && Math.abs(reach - EDGES[Math.min(stage, view.stage) - 1]) < EDGES[Math.min(stage, view.stage) - 1] * 0.06) stage = view.stage;
    const colour = kind === "sand" ? (view.red > 0.5 ? "sandstorm_red" : "sandstorm") : "snowstorm";
    view.stage = stage;
    fog(player, "storm", `${colour}_${stage}`, 40);
    veil(player, "storm", strength > 0.55 ? (kind === "snow" ? "schnee" : view.red > 0.5 ? "sandrot" : "sand") : undefined, 20);
    const name = kind === "sand" ? "sandstorm" : "snowstorm";
    if (strength > 0.3 && view.on !== name) {
      if (view.on) emit(view.on, { phase: "end", player });
      view.on = name;
      emit(name, { phase: "start", player });
    }
    push(player, kind, strength);
  }
}, "Stürme");

/** In den Böen schiebt der Wind – wer sich duckt, hält stand. */
function push(player, kind, strength) {
  const force = strength * (gust(kind) - 0.55);
  if (force <= 0.05 || player.isSneaking || player.isFlying || openness(player) < 0.6 || player.getGameMode() === "Spectator" || mountBelow(player)) return;
  const angle = wind() + rand(-0.2, 0.2);
  player.applyImpulse({ x: Math.cos(angle) * force * 0.22, y: 0, z: Math.sin(angle) * force * 0.22 });
}

// ------------------------------------------------------------------------------------------- Körner, Flocken und Schwaden
every(3, () => {
  if (!views.size) return;
  const angle = wind(), wx = Math.cos(angle), wz = Math.sin(angle);
  for (const player of overworldPlayers()) {
    const view = views.get(player.id);
    if (!view || openness(player) < 0.3) continue;
    const kind = view.sand >= view.snow ? "sand" : "snow", strength = view[kind];
    if (strength < 0.05) continue;
    const g = gust(kind), eye = player.getHeadLocation(), look = player.getViewDirection();
    // dort, wohin man blickt, und ein Stück gegen den Wind: So zieht es durchs Bild
    const speed = rand(0.5, 0.8) + g * 0.3, d = rand(3, 7);
    const at = { x: eye.x + look.x * d - wx * 3.5, y: eye.y + look.y * d * 0.6 + 0.2, z: eye.z + look.z * d - wz * 3.5 };
    particle(player, kind === "sand" ? "sand_grain" : "snow_flurry", at, { mere: true, count: Math.round(strength * (14 + 14 * g)), spread: { x: 2.6, y: 1.5, z: 2.6 }, motion: { x: wx * speed, y: rand(-0.03, 0.03), z: wz * speed } });
    // Schwaden sind meterbreit: Wenige dichte ein Stück vor ihm verdecken so viel wie viele dünne dicht am Auge, kosten das Gerät aber nur halb so viel Fläche
    if (Math.random() < strength * (0.45 + 0.52 * g)) {
      const slow = rand(0.14, 0.26) + g * 0.12, far = rand(4.5, 9);
      particle(player, kind === "sand" ? "sand_cloud" : "snow_drift", { x: eye.x + look.x * far - wx * 4, y: eye.y - 0.4 + rand(-1, 1.4), z: eye.z + look.z * far - wz * 4 }, { mere: true, count: 1, spread: { x: 2, y: 0.8, z: 2 }, motion: { x: wx * slow, y: 0, z: wz * slow } });
    }
  }
}, "Stürme: Körner");

// ------------------------------------------------------------------------------------------- Verirrte
/** Zahme, Angeleinte, Reittiere und Leute verirren sich nicht. */
const kept = mob => mob.getComponent("minecraft:is_tamed") || mob.getComponent("minecraft:leashable")?.isLeashed || mountBelow(mob) || mob.getComponent("minecraft:rideable")?.getRiders().length;
const wanders = mob => isMonster(mob) || mob.getComponent("minecraft:type_family")?.hasTypeFamily("animal") || mob.getComponent("minecraft:breedable");
/** Wen es gerade verweht: Kennung -> { mob, until, angle } */
const drifting = new Map();

/**
 * Ein Wesen im Sturm: Ein Monster, das weiter als acht Blöcke vom nächsten Spieler weg ist, findet ihn nicht mehr – der Wind treibt es fort (wen es
 * jagt, verrät Bedrock nicht, darum zählt der Abstand). Tiere irren ab und zu mit dem Wind umher.
 */
export function lose(mob, players = overworldPlayers(), angle = wind() + rand(-1.1, 1.1)) {
  const health = mob.getComponent("minecraft:health");
  if (!health || health.effectiveMax >= BOSS_HEALTH || !wanders(mob) || kept(mob)) return false;
  const { x, z } = mob.location;
  if (isMonster(mob)) {
    if (players.some(player => Math.hypot(player.location.x - x, player.location.z - z) <= SIGHT)) return false;
    mob.addEffect("slowness", 40, { amplifier: 3, showParticles: false });
  } else if (Math.random() > 0.34) return false;
  drifting.set(mob.id, { mob, left: 8, angle });
  return true;
}
every(20, () => {
  if (!views.size) return;
  const seen = new Set(), players = overworldPlayers();
  for (const player of players) {
    if (!views.has(player.id)) continue;
    for (const mob of player.dimension.getEntities({ location: player.location, maxDistance: REACH, excludeTypes: ["minecraft:player", "minecraft:item", "minecraft:xp_orb"], excludeFamilies: ["inanimate"] })) {
      // wen es gerade treibt, den lässt es erst einmal in dieser Richtung ziehen
      if (seen.has(mob.id) || drifting.has(mob.id)) continue;
      seen.add(mob.id);
      if (stormAt(mob.dimension, mob.location)) lose(mob, players);
    }
  }
}, "Stürme: Verirrte");
every(4, () => {
  for (const [id, drift] of drifting) {
    if (!drift.mob.isValid || --drift.left < 0) drifting.delete(id);
    else if (drift.mob.isOnGround) drift.mob.applyImpulse({ x: Math.cos(drift.angle) * 0.13, y: 0, z: Math.sin(drift.angle) * 0.13 });
  }
}, "Stürme: Drift");
