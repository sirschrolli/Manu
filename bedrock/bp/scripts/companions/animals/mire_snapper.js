// Der Moorschnapper (MireSnapperEntity): liegt lange reglos im flachen Wasser auf der Lauer. Wer ihm nahe kommt, den faucht er an, und wer ihm vor die
// Nase gerät – Spieler, Monster, Frosch, Hase, Huhn –, nach dem schnappt er. Getroffen zieht er sich in den Panzer zurück: Dann richtet man kaum etwas aus.
import { play, pose } from "../../core/body.js";
import { alive, hurt, push } from "../../core/combat.js";
import { now } from "../../core/time.js";
import { chance, clamp, dist, facing, flat, randInt, yawTo } from "../../core/vec.js";
import { isFamily } from "../bond.js";
import { creature } from "../creatures.js";
import { isYoung } from "../pets.js";
import { wrap } from "../wings.js";

const SNAPPER = "kingdomsatwar:mire_snapper";
/** Reichweite vom Rand des Panzers, Pause zwischen zwei Bissen, so lange im Panzer, Pause zwischen zwei Mal Fauchen, Biss; so weit wacht er, so rasch dreht er sich (Grad je Tick). */
const REACH = 1.6, PAUSE = 36, HIDE = 60, HISS = 120, BITE = 7, WATCH = 4.5, TURN = 4, EVERY = 5;
const SMALL = new Set(["frog", "rabbit", "chicken"].map(id => `minecraft:${id}`));
const isPrey = e => e.typeId !== SNAPPER && alive(e) && (e.typeId === "minecraft:player" ? ["Survival", "Adventure"].includes(e.getGameMode()) : SMALL.has(e.typeId) || isFamily(e, "monster"));

/** Vor ihm (höchstens 70° zur Seite) und nah genug am Kopf. */
export function inReach(snapper, foe) {
  const a = snapper.location, b = foe.location, far = flat(a, b), look = facing(snapper.getRotation().y);
  if (far < 0.01) return true;
  return far <= snapper.getAABB().extent.x + foe.getAABB().extent.x + REACH && (look.x * (b.x - a.x) + look.z * (b.z - a.z)) / far > 0.342 && Math.abs(a.y - b.y) < 1.8;
}
export function snap(state, foe) {
  const { pet: snapper } = state;
  state.snaps = now() + PAUSE;
  play(snapper, "snap");
  if (!foe || !inReach(snapper, foe)) return false;
  hurt(foe, BITE, snapper);
  push(foe, snapper.location, 0.5, 0.2);
  return true;
}
/** In den Panzer (für so viele Ticks) – oder wieder heraus. */
export function withdraw(state, ticks) {
  const { pet: snapper } = state, on = ticks > 0;
  state.hidden = on ? now() + ticks : 0;
  state.lurks = 0;
  state.stands = false;
  pose(snapper, "withdraw", on);
  snapper.triggerEvent(on ? "kaw:hide" : "kaw:go");
}

creature(SNAPPER, {
  every: EVERY,
  load: state => state.pet.triggerEvent("kaw:go"),
  hurt(state, { damageSource }) {
    if (state.hidden || !alive(state.pet)) return;
    state.foe = damageSource.damagingEntity?.isValid ? damageSource.damagingEntity : undefined;
    withdraw(state, HIDE);
  },
  tick(state) {
    const { pet: snapper } = state, time = now();
    if (state.hidden) {
      if (time < state.hidden) return;
      withdraw(state, 0);
    }
    const wet = snapper.isInWater;
    if (wet !== state.wet) pose(snapper, "submerged", (state.wet = wet));
    if (state.age % 10 < EVERY || state.victim) {
      state.victim = isYoung(snapper) ? undefined : snapper.dimension.getEntities({ location: snapper.location, maxDistance: WATCH }).filter(isPrey).sort((a, b) => dist(a.location, snapper.location) - dist(b.location, snapper.location))[0];
    }
    const { victim } = state;
    if (!!victim !== !!state.stands) {                                       // solange er jemanden im Auge hat, dreht ihn nur das Script
      state.stands = !!victim;
      state.lurks = 0;
      snapper.triggerEvent(victim ? "kaw:halt" : "kaw:go");
    }
    if (victim) {
      const yaw = snapper.getRotation().y;                                   // langsam zum Störenfried drehen
      snapper.setRotation({ x: 0, y: yaw + clamp(wrap(yawTo(snapper.location, victim.location) - yaw), -TURN * EVERY, TURN * EVERY) });
      if (inReach(snapper, victim)) {
        if (time >= (state.snaps ?? 0)) snap(state, victim);
      } else if (time >= (state.hisses ?? 0)) {
        state.hisses = time + HISS;
        play(snapper, "hiss");
      }
      return;
    }
    // Lauern: im Wasser lange, an Land seltener und kürzer
    if (state.lurks) {
      if (time >= state.lurks) {
        state.lurks = 0;
        snapper.triggerEvent("kaw:go");
      }
    } else if (chance(EVERY / (wet ? 40 : 400))) {
      state.lurks = time + (wet ? 600 : 200) + randInt(0, 600);
      snapper.triggerEvent("kaw:halt");
    }
  },
});
