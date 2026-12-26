// Was alle Menschen der Mod können – Bürger, Dorfbewohner, Reisende: etwas in die Hand nehmen, sich setzen und hinlegen, winken und reden, ins
// Bett gehen (und ganz spät notfalls hineinspringen), einen Kunden bedienen, ins Freie treten, wenn sie jemand einmauert.
// `body` ist ein Kopf aus core/mind.js; `body.woman` bestimmt die Stimme.
import { system } from "@minecraft/server";
import { hurt } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { face, go } from "../core/mind.js";
import { ownerId } from "../core/owner.js";
import { german } from "../core/text.js";
import { dist, flat } from "../core/vec.js";
import { HURRY, RUN, standNear, standable, stopWalk, walkTo } from "../core/walk.js";
import { TITLES } from "../data/town_goods.js";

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
/** Eine Handbewegung: „work“ (hacken, hämmern, setzen), „hoe“, „eat“, „wave“, „talk“, „nod“. */
export function gesture(entity, name) {
  try {
    entity.playAnimation(`animation.kaw.people.${name}`, { blendOutTime: 0.1, controller: "kaw_people" });
  } catch {
    // zu weit weg
  }
}
/** Seine Stimme: „ambient“, „yes“, „no“, „hurt“, „death“. */
export const voiceOf = (woman, sort) => `kaw.entity.human_${woman ? "female" : "male"}.${sort}`;
export const say = (body, sort, volume = 0.7) => sound(body.entity.dimension, voiceOf(body.woman, sort), body.entity.location, { volume, pitch: 0.95 + Math.random() * 0.1 });

/** „Pilger Konrad“ über seinem Kopf. Namen über Wesen kann das Spiel nicht übersetzen, darum in der Sprache dessen, der in der Nähe ist. */
export function titled(entity, kind, woman, name, color = "") {
  const near = everyone().find(p => p.isValid && p.dimension.id === entity.dimension.id);
  const title = TITLES[kind]?.[woman ? 1 : 0]?.[near && !german(near) ? 1 : 0] ?? "%s";
  entity.nameTag = color + title.replace(/%(1\$)?s/, name);
}

/** Geht auf jemanden los: hinlaufen, und sobald er nah genug ist, alle `pause` Ticks ein Hieb. */
export function attack(body, foe, { damage, pause = 20, reach = 1.9, speed = RUN }) {
  const { entity } = body, wide = Math.max(0, foe.getAABB().extent.x - 0.3);
  if (flat(foe.location, entity.location) - wide > reach || Math.abs(foe.location.y - entity.location.y) > 2.2) return void walkTo(entity, foe.location, { speed, reach: reach + wide - 0.4, jump: false });
  stopWalk(entity);
  face(entity, foe.location);
  if (system.currentTick < (body.swing ?? 0)) return;
  body.swing = system.currentTick + pause;
  gesture(entity, "work");
  sound(entity.dimension, "game.player.attack.strong", entity.location, { volume: 0.7, pitch: 0.9 + Math.random() * 0.2 });
  hurt(foe, damage, entity);
}

/** Steckt sein Kopf in einem Block (jemand hat ihn eingemauert)? Dann tritt er auf den nächsten freien Platz. */
export function freeFromWall(body) {
  const { entity } = body, p = entity.location, head = entity.dimension.getBlock({ x: p.x, y: p.y + 1.5, z: p.z });
  if (body.resting || !head || head.isAir || standable(entity.dimension, { x: p.x, y: Math.floor(p.y + 0.3), z: p.z })) return;
  const feet = entity.dimension.getBlock({ x: p.x, y: p.y + 0.3, z: p.z });
  if (feet?.isAir && standable(entity.dimension, { x: p.x, y: Math.floor(p.y) - 1, z: p.z })) return;
  const spot = standNear(entity.dimension, p, { to: 4, up: 4, down: 3 });
  if (spot) entity.teleport(spot);
}

/** Das nächste Ungeheuer, vor dem man sich fürchten muss: keines, das jemandem gehört (der zahme Höllenhund des Herrn), und keines, das sich ergeben hat. */
export function menace(entity, range, more = {}) {
  let near, least = Infinity;
  for (const one of entity.dimension.getEntities({ location: entity.location, maxDistance: range, families: ["monster"], ...more })) {
    const far = one.isValid ? dist(one.location, entity.location) : Infinity;
    if (far < least && ownerId(one) === undefined && one.getDynamicProperty("kaw:captive") === undefined) near = one, least = far;
  }
  return near;
}

// ------------------------------------------------------------------------------------------------ Schlafen
const COFFIN = "kingdomsatwar:coffin", STRAW = "minecraft:straw_bed", STEPS = { north: [0, -1], south: [0, 1], east: [1, 0], west: [-1, 0] }, BED = [[0, 1], [-1, 0], [0, -1], [1, 0]];
/** Das Bett (auch eines aus Stroh, auch ein Sarg), von dem hier ein Teil steht: { lying, yaw, foot } – wo der Schläfer liegt und wohin er schaut; undefined: kein Bett. */
export function bedAt(dimension, at) {
  const block = dimension.getBlock(at), p = block?.permutation;
  if (!["minecraft:bed", STRAW, COFFIN].includes(block?.typeId)) return undefined;
  const coffin = block.typeId === COFFIN, [dx, dz] = coffin || block.typeId === STRAW ? STEPS[p.getState("minecraft:cardinal_direction")] ?? STEPS.north : BED[p.getState("direction") ?? 0];
  const foot = coffin ? (p.getState("minecraft:multi_block_part") ?? 0) === 0 : !p.getState("head_piece_bit"), x = at.x + (foot ? dx : 0), z = at.z + (foot ? dz : 0);
  // auf die Mitte, den Kopf auf dem Kissen: Das Kopfteil steht in Richtung (dx, dz)
  return { lying: { x: x + 0.5 - dx * 0.5, y: at.y + (coffin ? 0.4 : 0.5625), z: z + 0.5 - dz * 0.5 }, yaw: Math.atan2(dx, -dz) * 180 / Math.PI, head: { x, y: at.y, z } };
}
/** Ein Platz zum Stehen neben dem Bett. */
export const besideBed = (dimension, at) => standNear(dimension, at, { from: 1, to: 2, up: 0, down: 1 });

export function* heal(body, ticks) {
  const health = body.entity.getComponent("minecraft:health");
  if (health && health.currentValue < health.effectiveMax) health.setCurrentValue(Math.min(health.effectiveMax, health.currentValue + 1));
  yield ticks;
}

/**
 * Geht ins Bett und schläft, bis die Aufgabe abgebrochen wird. `clock()`: seine Tageszeit, `from`: ab dann wird geschlafen (vorher wartet er
 * daneben), `late`: Wer da noch unterwegs ist, kommt auf der Stelle hinein. `awake()`: Findet er keinen Schlaf (Blutmond)? `lost()`: Das Bett ist weg.
 */
export function* sleepIn(body, at, { clock, from, late, awake, lost, walk = go }) {
  const { entity } = body, { dimension } = entity, side = besideBed(dimension, at), goal = side ?? { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
  hold(body, undefined);
  if (clock() < late && !(yield* walk(body, goal, { speed: HURRY, reach: side ? 0.6 : 1.8, patience: Math.max(200, late - clock()) })) || clock() >= late && dist(entity.location, goal) > 2.5) entity.teleport(goal);
  for (;;) {
    while (clock() < from || awake?.()) yield 40;
    const bed = bedAt(dimension, at);
    if (!bed) {
      lost?.();
      while (true) yield 100;
    }
    try {
      entity.teleport(bed.lying, { rotation: { x: 0, y: bed.yaw } });
      rest(body, "lie");
      while (!awake?.()) {                                                // geht der Blutmond auf, steht auch auf, wer schon liegt
        yield* heal(body, 60);
        if (dist(entity.location, bed.lying) > 0.6) entity.teleport(bed.lying, { rotation: { x: 0, y: bed.yaw } });
      }
    } finally {
      if (entity.isValid) {
        rest(body);
        const up = besideBed(dimension, at);
        if (up) entity.teleport(up);
      }
    }
  }
}

// ------------------------------------------------------------------------------------------------ Miteinander
/** Solange jemand mit ihm handelt oder spricht, bleibt er stehen und schaut ihn an. */
export const welcome = (body, player, ticks = 400) => void (body.customer = { player, until: system.currentTick + ticks }, body.ask = body.wake = 0);
export const serving = body => body.customer?.until > system.currentTick;
export function* serve(body) {
  while (serving(body)) {
    const { player } = body.customer;
    if (!player.isValid || player.dimension.id !== body.entity.dimension.id || flat(player.location, body.entity.location) > 8) break;
    face(body.entity, player.location);
    yield 10;
  }
  body.customer = undefined;
}

/** Ein Schwatz mit dem Nächsten: Sie sehen einander an, einer redet mit den Händen, der andere nickt. */
export function* chat(body, others, ticks) {
  const { entity } = body, end = system.currentTick + ticks;
  while (system.currentTick < end) {
    const other = others().find(b => b !== body && b.entity.isValid && !b.resting && dist(b.entity.location, entity.location) < 4);
    if (other) {
      face(entity, other.entity.location);
      const roll = Math.random();
      if (roll < 0.35) gesture(entity, "talk");
      else if (roll < 0.55) gesture(entity, "nod");
      else if (roll < 0.6) gesture(entity, "wave");
      if (roll < 0.12) say(body, "ambient", 0.4);
    }
    yield 60 + Math.floor(Math.random() * 60);
  }
}
