// Räuber, die sich ergeben (Java: entity/soldier/BanditEntity, der Teil „Gefangen“): Schwer verwundet streckt mancher die Waffen – jeder zweite, ein Hauptmann
// nur, wenn keiner seiner Leute mehr steht. Mit Fesseln gebunden folgt er an der Kette, im Kerker sitzt er auf einer Pritsche (jail.js). Wen niemand
// fesselt, der macht sich nach zwei Minuten davon; wer einen Gefangenen erschlägt, verliert Ansehen.
//
// Der Zustand steht am Wesen (Eigenschaft „kaw:captive“): { s: 1 ergeben, 2 gefesselt, 3 im Kerker, until, yaw, at (seit wann), ledger, bunk }. Was er tut,
// steckt in Verhaltensgruppen (tools/kaw/bounty.py): kaw:wild kämpft und streift umher, kaw:yielded und kaw:bound tun es nicht mehr.
import { world } from "@minecraft/server";
import { pose } from "../../core/body.js";
import { alive, health, nearestPlayer } from "../../core/combat.js";
import { gameTime } from "../../core/clock.js";
import { onDamage } from "../../core/damage.js";
import { everyone } from "../../core/everyone.js";
import { particle, sound } from "../../core/fx.js";
import { all, kind } from "../../core/kinds.js";
import { clear } from "../../core/ray.js";
import { read, write } from "../../core/store.js";
import { actionbar, entityName, t, tell } from "../../core/text.js";
import { later, soon } from "../../core/time.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { ring, setState, gangOf, BROKEN, CAPTURED, CLOSED } from "./gangs.js";
import { gangIdOf } from "./hideout.js";
import { arm, hands } from "../blows.js";
import { giveReputation } from "../links.js";
import { consume, touch } from "../touch.js";

const S = "kingdomsatwar:", KEY = "kaw:captive", QUEST = "kaw_quest_gang";
export const BANDITS = [`${S}bandit`, `${S}bandit_archer`, `${S}bandit_captain`], CAPTAIN = `${S}bandit_captain`;
export const YIELDED = 1, BOUND = 2, JAILED = 3;
const WOUNDED = 0.3, YIELDS = 0.5, WAITS = 2400, LEASH = 3.2, LOST = 24;

const states = new Map();
/** Der Zustand eines Räubers, wenn er gefangen ist. */
export function captiveOf(entity) {
  if (!states.has(entity.id)) states.set(entity.id, read(entity, KEY, undefined));
  return states.get(entity.id);
}
function mark(entity, state) {
  states.set(entity.id, state);
  write(entity, KEY, state);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => void states.delete(removedEntityId));
/** Wie er heißt: der Name des Hauptmanns oder seine Art. */
export const nameOf = entity => (entity.nameTag ? { text: entity.nameTag.replace(/§./g, "") } : entityName(entity.typeId));
const smoke = entity => particle(entity.dimension, "poof", { ...entity.location, y: entity.location.y + 1 }, { count: 12, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.02 });
export function leave(entity) {
  smoke(entity);
  entity.remove();
}
const say = (entity, key) => {
  for (const player of everyone()) if (player.dimension.id === entity.dimension.id && Math.hypot(player.location.x - entity.location.x, player.location.z - entity.location.z) < 32) tell(player, "§6", t("bounty.kingdomsatwar.shout", nameOf(entity), t(`bounty.kingdomsatwar.shout.${key}.${Math.floor(Math.random() * 3)}`)));
};

// ------------------------------------------------------------------------------------------------ Sich ergeben
const rolls = new Map();
/** Streckt er die Waffen? Einmal gewürfelt; ein Hauptmann erst, wenn er allein dasteht. */
function yields(entity) {
  if (entity.typeId === CAPTAIN) {
    if (entity.hasTag(QUEST)) return false;
    return !BANDITS.some(id => all(id).some(mate => mate.id !== entity.id && mate.dimension.id === entity.dimension.id && !captiveOf(mate) && alive(mate) && Math.hypot(mate.location.x - entity.location.x, mate.location.z - entity.location.z) < 16));
  }
  if (!rolls.has(entity.id)) rolls.set(entity.id, entity.getDynamicProperty("kaw:yields") ?? Math.random() < YIELDS);
  if (rolls.size > 200) rolls.clear();
  return rolls.get(entity.id);
}
onDamage("Ergeben", 240, hit => {
  const { target, attacker } = hit;
  if (!BANDITS.includes(target.typeId) || attacker?.typeId !== "minecraft:player" || captiveOf(target)) return;
  const life = health(target), left = hit.health - hit.amount;
  if (!life || left > life.effectiveMax * WOUNDED || !yields(target)) return;
  hit.amount = Math.max(0, Math.min(hit.amount, hit.health - 2));
  states.set(target.id, { s: YIELDED, pending: true });                    // ein zweiter Hieb im selben Tick soll ihn nicht doch noch töten
  soon(() => target.isValid && surrender(target, attacker), "Ergeben");
});
/** Von selbst geht er keinen Schritt mehr (sein letzter Weg liefe sonst noch zu Ende); an der Kette führt ihn core/walk.js. */
function still(entity) {
  const legs = entity.getComponent("minecraft:movement");
  if (legs && legs.currentValue > 0) legs.setCurrentValue(0);
}
export function surrender(entity, player) {
  const p = entity.location, yaw = player?.isValid ? Math.atan2(p.x - player.location.x, player.location.z - p.z) * 180 / Math.PI : entity.getRotation().y;
  mark(entity, { s: YIELDED, until: gameTime() + WAITS, yaw });
  entity.triggerEvent("kaw:yielded");
  still(entity);
  arm(entity, "main");
  arm(entity, "off");
  pose(entity, "kneel", true);
  hands({ entity }, 6);
  sound(entity.dimension, "armor.equip_chain", p, { volume: 1, pitch: 0.8 });
  if (player?.isValid) actionbar(player, "§6", t("bounty.kingdomsatwar.surrender", nameOf(entity)));
  if (entity.typeId === CAPTAIN) say(entity, "surrender");
}
/** Legt ihm Fesseln an und nimmt ihn an die Kette. */
export function bind(entity, player) {
  mark(entity, { s: BOUND, at: gameTime() });
  entity.triggerEvent("kaw:bound");
  pose(entity, "kneel", false);
  hands({ entity }, 7);
  sound(entity.dimension, "block.chain.place", entity.location, { volume: 1 });
  actionbar(player, "§6", t("bounty.kingdomsatwar.bound", nameOf(entity)));
  if (entity.typeId === CAPTAIN) setState(gangOf(gangIdOf(entity)), CAPTURED);
  lead(entity, player);
}
/** Löst die Kette. Das Spiel ließe dabei eine Leine fallen – es war aber keine: Was eben erst dazukam, ist gleich wieder fort. */
function unchain(entity) {
  const leash = entity.getComponent("minecraft:leashable");
  if (!leash?.isLeashed) return;
  const { dimension } = entity, near = { type: "minecraft:item", location: entity.location, maxDistance: 6 }, before = new Set(dimension.getEntities(near).map(e => e.id));
  leash.unleash();
  const tidy = () => {
    for (const e of dimension.getEntities(near)) if (!before.has(e.id) && e.getComponent("minecraft:item")?.itemStack.typeId === "minecraft:lead") e.remove();
  };
  tidy();
  later(1, tidy, "Kette");
}
/** Nimmt einen Gefesselten (wieder) an die Kette. */
export function lead(entity, player) {
  later(2, () => {
    const leash = entity.isValid && entity.getComponent("minecraft:leashable");
    if (leash && player.isValid && !leash.isLeashed) leash.leashTo(player);
  }, "Kette");
  mark(entity, { ...captiveOf(entity), lead: player.id });
}
touch(BANDITS, ({ entity, player, item }) => {
  const state = captiveOf(entity);
  if (state?.s === YIELDED) {
    if (item?.typeId !== `${S}shackles`) return void actionbar(player, "§6", t("bounty.kingdomsatwar.surrender", nameOf(entity)));
    consume(player);
    bind(entity, player);
  } else if (state?.s === BOUND) {
    sound(entity.dimension, "block.chain.hit", entity.location, { volume: 0.8, pitch: 1.2 });
    if (state.lead === player.id) {
      // er soll hier warten
      unchain(entity);
      mark(entity, { ...state, lead: undefined });
      actionbar(player, "§7", t("kaw.bounty.waits", nameOf(entity)));
    } else lead(entity, player);
  } else return false;
  return undefined;
}, { before: ({ entity }) => !!captiveOf(entity) && captiveOf(entity).s !== JAILED });

/** Wen dieser Spieler gerade an der Kette führt. */
export const ledBy = player => BANDITS.flatMap(id => all(id)).filter(e => captiveOf(e)?.s === BOUND && captiveOf(e).lead === player.id && e.dimension.id === player.dimension.id && alive(e));
/** Sperrt ihn ein: auf die Pritsche. */
export function lockUp(entity, ledger, bunk, yaw) {
  unchain(entity);
  stopWalk(entity);
  mark(entity, { s: JAILED, at: gameTime(), ledger, bunk, yaw });
  entity.triggerEvent("kaw:jailed");
  hands({ entity }, 0);
  entity.setProperty("kingdomsatwar:rest", 2);
  entity.teleport({ x: bunk.x + 0.5, y: bunk.y + 0.57, z: bunk.z + 0.5 }, { rotation: { x: 0, y: yaw } });
}
// ------------------------------------------------------------------------------------------------ Was er tut, der Hauptmann und seine Bande
const shouted = new Set();
kind(BANDITS, {
  every: 10,
  tick(entity) {
    const state = captiveOf(entity);
    if (!state) return void (entity.typeId === CAPTAIN && watch(entity));
    if (state.pending) return;
    still(entity);
    const p = entity.location;
    if (state.s === YIELDED) {
      entity.setRotation({ x: 0, y: state.yaw });
      if (gameTime() > state.until) leave(entity);
    } else if (state.s === BOUND) {
      const holder = state.lead && everyone().find(player => player.id === state.lead), far = holder?.dimension.id === entity.dimension.id ? Math.hypot(holder.location.x - p.x, holder.location.y - p.y, holder.location.z - p.z) : Infinity;
      if (state.lead && far > LOST) {
        mark(entity, { ...state, lead: undefined });
        unchain(entity);
      }
      if (far > LEASH && far <= LOST) walkTo(entity, holder.location, { speed: far > 6 ? 0.21 : 0.16, reach: 2 });
      else stopWalk(entity);
    } else if (state.bunk && Math.hypot(p.x - state.bunk.x - 0.5, p.z - state.bunk.z - 0.5) > 0.4 && entity.dimension.isChunkLoaded(state.bunk)) entity.teleport({ x: state.bunk.x + 0.5, y: state.bunk.y + 0.57, z: state.bunk.z + 0.5 }, { rotation: { x: 0, y: state.yaw ?? 0 } });
  },
  die(entity, { damageSource }) {
    const state = captiveOf(entity), by = damageSource?.damagingEntity, gang = gangOf(gangIdOf(entity));
    if (state && !state.pending && by?.typeId === "minecraft:player") {
      giveReputation(by, -2, "captive");
      tell(by, "§c", t("bounty.kingdomsatwar.slain_captive", nameOf(entity)));
    }
    if (entity.typeId !== CAPTAIN) return;
    say(entity, "death");
    if (!gang || gang.s === CLOSED) return;
    entity.dimension.spawnItem(ring(gang), { ...entity.location, y: entity.location.y + 0.5 });
    setState(gang, BROKEN);
  },
});
/** Sieht der Hauptmann den Kopfgeldjäger, ruft er seine Leute – einmal. */
function watch(entity) {
  if (shouted.has(entity.id)) return;
  const player = nearestPlayer(entity.dimension, entity.location, 18);
  if (!player || ["Creative", "Spectator"].includes(player.getGameMode()) || !clear(entity.dimension, entity.getHeadLocation(), player.getHeadLocation())) return;
  shouted.add(entity.id);
  if (shouted.size > 200) shouted.clear();
  say(entity, "spotted");
}
/** Der Nächste, der noch frei ist, in der Nähe eines Orts (für Proben). */
export const freeBandits = (dimension, at, far) => BANDITS.flatMap(id => all(id)).filter(e => e.dimension.id === dimension.id && !captiveOf(e) && Math.hypot(e.location.x - at.x, e.location.z - at.z) < far);
