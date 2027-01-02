// Das Pendelbeil: Unter dem Deckenstein mit seinem Bronzelager hängt eine eiserne Stange mit einer sichelförmigen Klinge und schwingt unablässig quer über den
// Gang. Wen sie streift, den verletzt sie und stößt ihn zur Seite. Mit Redstone steht sie still. Die Klinge ist ein eigenes Wesen; jeden Schwung (56 Ticks)
// stößt der Block selbst an (bp/blocks/dungeon.patch.json), auf den Bildschirmen und hier im selben Augenblick; getroffen wird, wo man sie sieht (`apart`).
import { system, world } from "@minecraft/server";
import { block } from "../core/components.js";
import { particle, sound } from "../core/fx.js";
import { late } from "../core/lag.js";
import { guard } from "../core/time.js";
import { isFirm } from "../world/ground.js";
import { floorMod } from "./java.js";
import { springs } from "./temple.js";
import { trapHurt } from "./traps.js";

const BLOCK = "kingdomsatwar:pendulum", BLADE = "kingdomsatwar:pendulum_blade", NOTE = "kaw:lager";
/** Ein Schwung hin und zurück (Ticks), Ausschlag (Bogenmaß), so weit liegt das Lager unter dem Block und die Mitte der Klinge über dem Ende der Stange. */
export const PERIOD = 56, AMPLITUDE = 0.72;
const DROP = 0.2, INSET = 0.45, DAMAGE = 6;
const key = (dimension, { x, y, z }) => `${dimension.id} ${x} ${y} ${z}`;
const state = (b, name) => b.permutation.getState(`kaw:${name}`);
/** Lager -> { dimension, at, axis, reach, start (Tick, in dem der Schwung begann), blade } */
const swings = new Map();
let running;

/** Die Klinge zu diesem Lager (sie hängt so tief, dass ihr Licht von dort kommt, wo man sie sieht). */
function bladeOf(dimension, at, axis, length) {
  const spot = { x: at.x + 0.5, y: at.y - length, z: at.z + 0.5 };
  let found;
  for (const other of dimension.getEntities({ type: BLADE, location: spot, maxDistance: 7.5 })) {
    if (other.getDynamicProperty(NOTE) !== `${at.x} ${at.y} ${at.z}`) continue;
    if (found) other.remove();
    else found = other;
  }
  found ??= dimension.spawnEntity(BLADE, spot, { initialPersistence: true });
  found.setDynamicProperty(NOTE, `${at.x} ${at.y} ${at.z}`);
  if (found.getProperty("kingdomsatwar:length") !== length) found.setProperty("kingdomsatwar:length", length);
  if (Math.hypot(found.location.x - spot.x, found.location.y - spot.y, found.location.z - spot.z) > 0.01 || Math.abs(found.getRotation().y - (axis === "x" ? 0 : 90)) > 1) found.teleport(spot, { rotation: { x: 0, y: axis === "x" ? 0 : 90 } });
  return found;
}
/** Benachbarte Pendel schwingen nicht im Gleichtakt. */
export const phase = ({ x, y, z }) => floorMod((Math.imul(x, 73428767) ^ Math.imul(y, 9122271) ^ Math.imul(z, 438289)) >>> 5, PERIOD);
/** Ein Schwung beginnt. */
export function swing(b) {
  if (b?.typeId !== BLOCK) return;
  const { dimension } = b, at = { x: b.location.x, y: b.location.y, z: b.location.z }, axis = state(b, "axis"), length = state(b, "length"), blade = bladeOf(dimension, at, axis, length);
  if (state(b, "powered")) return void swings.delete(key(dimension, at));
  swings.set(key(dimension, at), { dimension, at, axis, reach: length - INSET, start: system.currentTick, blade });
  blade.playAnimation("animation.kaw.pendulum_blade.swing", { blendOutTime: 0, controller: "kaw_pendel" });
  running ??= system.runInterval(guard("Pendelbeile", cut), 2);
}
/** Wo die Mitte der Klinge gerade ist: { x, y, z, sign (Richtung des Schwungs) }. */
export function bladeAt({ at, axis, reach, start }, now = system.currentTick) {
  const turn = ((now - start) / PERIOD) * Math.PI * 2, angle = AMPLITUDE * Math.sin(turn), along = Math.sin(angle) * reach;
  return { x: at.x + 0.5 + (axis === "x" ? along : 0), y: at.y - DROP - Math.cos(angle) * reach, z: at.z + 0.5 + (axis === "z" ? along : 0), sign: Math.cos(turn) >= 0 ? 1 : -1, angle };
}
/** Wie weit jemand von der Klinge weg ist: entlang ihres Schwungs, quer dazu, und so hoch stehen seine Füße über ihr. Ein Spieler weicht der Klinge aus, die er SIEHT – das ist
 *  die von eben (core/lag.js): Unten ist sie bis zu einem halben Block je Tick schnell, über einen Realm also längst woanders. */
export function apart(own, victim, now = system.currentTick) {
  const blade = bladeAt(own, now - late(victim)), p = victim.location, x = p.x - blade.x, z = p.z - blade.z;
  return { along: Math.abs(own.axis === "x" ? x : z), across: Math.abs(own.axis === "x" ? z : x), high: p.y - blade.y, sign: blade.sign };
}
/** So weit (Anteil der Stange) kommt die Klinge von ihrem tiefsten Punkt fort. */
const WIDE = 0.75;
function cut() {
  for (const [id, own] of swings) {
    const now = system.currentTick, { dimension, axis, at } = own;
    if (now - own.start > PERIOD + 6) {
      swings.delete(id);          // der Block ist fort oder ruht, weil niemand mehr in der Nähe ist
      continue;
    }
    const blade = bladeAt(own), before = bladeAt(own, now - 2);
    if (!dimension.isChunkLoaded(at)) continue;
    // tief unten rauscht sie vorbei, oben am Wendepunkt knarrt die Kette
    if (Math.sign(blade.angle) !== Math.sign(before.angle)) sound(dimension, "PLAYER_ATTACK_SWEEP", blade, { volume: 0.55, pitch: 0.55 });
    else if (blade.sign !== before.sign) sound(dimension, "CHAIN_STEP", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { volume: 0.25, pitch: 0.6 });
    const lowest = { x: at.x + 0.5, y: at.y - DROP - own.reach - 0.6, z: at.z + 0.5 };
    for (const victim of dimension.getEntities({ location: lowest, maxDistance: 2.6 + WIDE * own.reach, excludeTypes: [BLADE, "minecraft:item", "minecraft:xp_orb", "minecraft:arrow"] })) {
      const { along, across, high, sign } = apart(own, victim, now);
      if (along > 1.25 || across > 0.55 || high > 0.35 || high + 1.8 < -0.45 || !springs(victim) || !trapHurt(victim, DAMAGE)) continue;
      const p = victim.location, push = 1.1 * sign;
      if (victim.typeId === "minecraft:player") victim.applyKnockback({ x: axis === "x" ? push : 0, z: axis === "z" ? push : 0 }, 0.32);
      else victim.applyImpulse({ x: axis === "x" ? push : 0, y: 0.32, z: axis === "z" ? push : 0 });
      particle(dimension, "crit", { ...p, y: p.y + 1.1 }, { count: 10, spread: { x: 0.3, y: 0.4, z: 0.3 }, speed: 0.3 });
    }
  }
  if (swings.size) return;
  system.clearRun(running);
  running = undefined;
}
block(BLOCK, {
  // (der Block tickt alle 56 Ticks; der Versatz je Ort kommt dazu)
  onTick({ block: b }) {
    const { dimension } = b, at = { x: b.location.x, y: b.location.y, z: b.location.z };
    system.runTimeout(guard("Pendelbeil", () => dimension.isChunkLoaded(at) && swing(dimension.getBlock(at))), phase(at));
  },
  // quer zum Blick, so lang, wie unten Platz ist
  beforeOnPlayerPlace(event) {
    const { block: b, player, permutationToPlace } = event;
    let free = 0;
    while (free < 8 && !isFirm(b.below(free + 1))) free++;
    const { x, z } = player?.getViewDirection() ?? { x: 0, z: 1 };
    event.permutationToPlace = permutationToPlace.withState("kaw:axis", Math.abs(x) > Math.abs(z) ? "z" : "x").withState("kaw:length", Math.max(2, Math.min(7, free - 1)));
  },
  onRedstoneUpdate({ block: b, powerLevel }) {
    if (state(b, "powered") === powerLevel > 0) return;
    b.setPermutation(b.permutation.withState("kaw:powered", powerLevel > 0));
    if (powerLevel > 0) swings.delete(key(b.dimension, b.location));
  },
});
// Eine Klinge ohne Lager fällt weg (es wurde abgebaut)
world.afterEvents.entityLoad.subscribe(guard("Pendelbeil", ({ entity }) => check(entity)));
function check(blade) {
  if (!blade.isValid || blade.typeId !== BLADE) return;
  const note = blade.getDynamicProperty(NOTE);
  if (!note) return void blade.remove();                                    // (sie weiß nicht mehr, wohin sie gehört: Beim nächsten Schwung hängt der Block eine neue auf)
  const [x, y, z] = note.split(" ").map(Number), b = blade.dimension.getBlock({ x, y, z });
  if (b && b.typeId !== BLOCK) blade.remove();
}
block(`${BLOCK}_gone`, {
  onPlayerBreak: ({ dimension, block: b }) => dimension.getEntities({ type: BLADE, location: b.location, maxDistance: 10 }).forEach(blade => check(blade)),
});
export const active = () => [...swings.values()];
