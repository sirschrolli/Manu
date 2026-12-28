// Drachen im Krieg (DragonWar): Das Drachenhorn schickt alle eigenen Drachen in Hörweite, die fliegen können und niemanden tragen –
//   auf einen Gegner gezeigt    Angriff: Sturzflüge mit dem Odem, danach die Gegner gleich daneben
//   auf einen Ort gezeigt       Luftangriff: über dem Ort kreisen und auf jeden Gegner im Umkreis herabstoßen (höchstens zwei Minuten)
//   in den Himmel, oder geduckt Rückkehr
// Für das Thema „war“: `attack`, `strike`, `recallAll`, `defend(dimension, besitzer, ort, ticks)`; `enemyRule(fn)` sagt, welche Krieger Feinde sind.
import { wave } from "../../core/arm.js";
import { everyone } from "../../core/everyone.js";
import { alive } from "../../core/combat.js";
import { particle, sound } from "../../core/fx.js";
import { onUse, stillHeld } from "../../core/press.js";
import { struck } from "../../core/ray.js";
import { actionbar, t, tell } from "../../core/text.js";
import { guard, now, soon } from "../../core/time.js";
import { add, dist, mul } from "../../core/vec.js";
import { isAlly, isFamily, isFoe, nameOf, note, ownerOf } from "../bond.js";
import { keys } from "../inputs.js";
import { bossOf } from "../../boss/core/define.js";
import { FOLLOW, allStates, flies, isDragon, keep, ridden, setLage, stageOf, toOrders } from "./data.js";
import { recall, roar, takeOff } from "./mind.js";

export const HORN = "kingdomsatwar:dragon_horn";
/** So weit hören Drachen das Horn. */
export const HORN_RANGE = 160;
export const STRIKE_RADIUS = 20, STRIKE_TICKS = 2400, ATTACK_TICKS = 2400, IDLE_TICKS = 600, RETREAT_HEALTH = 0.25, DEFEND_RADIUS = 30;

/** Kann dieser Drache in den Krieg ziehen (gehört jemandem, fliegt schon, trägt niemanden, lebt)? */
export const canWar = state => alive(state.dragon) && state.saved.owner !== undefined && stageOf(state).fly && !ridden(state);

/** Die kampffähigen Drachen eines Spielers im Umkreis. */
export const warDragons = (dimension, owner, at, range = HORN_RANGE) =>
  [...allStates()].filter(s => s.dragon.isValid && s.saved.owner === owner && canWar(s) && s.dragon.dimension.id === dimension.id && dist(s.dragon.location, at) < range);

const enemyRules = [];
/** `fn(kennungDesHerrn, wesen)`: Ist dieser Krieger eines Reichs gerade ein Feind? */
export const enemyRule = fn => void enemyRules.push(fn);

/** Gegner: Monster und Banditen (keine Creeper, nichts Neutrales), Krieger der Reiche im Krieg – nie Spieler, Drachen oder Verbündete. */
export function isEnemy(state, entity) {
  if (!alive(entity) || entity.typeId === "minecraft:player" || isDragon(entity) || isAlly(state.dragon, entity)) return false;
  if (isFamily(entity, "kaw_realm") || isFamily(entity, "kaw_soldier")) return enemyRules.some(rule => rule(state.saved.owner, entity));
  return isFoe(entity);
}
/** Schläft dieser Boss noch an seinem Platz? Ihn weckt ein Drache nur, wenn sein Herr mit dem Horn auf ihn zeigt (wie in Java 1.1). */
const asleep = entity => bossOf(entity)?.state === "sleep";
export function nearestEnemy(state, at, radius, also) {
  return state.dragon.dimension.getEntities({ location: at, maxDistance: radius }).filter(e => isEnemy(state, e) && !asleep(e) && (!also || also(e)))
    .sort((a, b) => dist(a.location, state.dragon.location) - dist(b.location, state.dragon.location))[0];
}

export function retreat(state) {
  const owner = ownerOf(state.dragon);
  if (owner) actionbar(owner, "§c", t("message.kingdomsatwar.dragon_retreat", nameOf(state.dragon)));
}

/** Er folgt seinem Herrn wieder (und so steht es auch im Menü der Gefährten). */
function heel(state) {
  if (state.saved.mode === FOLLOW) return;
  state.saved.mode = FOLLOW;
  keep(state);
  note(state.dragon, FOLLOW);
}
function order(state, more) {
  heel(state);
  state.foe = undefined;
  state.order = { phase: "approach", ticks: 0, side: Math.random() < 0.5 ? 1 : -1, orbit: Math.random() * 6.28, roar: 0, idle: 0, struck: new Set(), ...more };
  if (!takeOff(state)) setLage(state, "flying");
}

/** Angriff auf ein Ziel. */
export function attack(states, target, player) {
  for (const state of states) {
    order(state, { target: target.id, left: ATTACK_TICKS });
    state.foe = target;
  }
  const { x, y, z } = target.location, high = target.getAABB().extent.y * 2 + 0.5;
  for (let i = 0; i < 4; i++) particle(target.dimension, "minecraft:villager_angry", { x: x + Math.random() - 0.5, y: y + high, z: z + Math.random() - 0.5 });
  if (player) actionbar(player, "§6", t(states.length === 1 ? "kaw.begleiter.dragon.attack_one" : "message.kingdomsatwar.dragon_horn.attack", states.length, nameOf(target)));
  return "attack";
}

/** Luftangriff auf einen Ort. */
export function strike(states, at, player, radius = STRIKE_RADIUS, ticks = STRIKE_TICKS) {
  for (const state of states) order(state, { at: { ...at }, radius, left: ticks });
  if (player) {
    for (let i = 0; i < 24; i++) {
      const a = i / 24 * Math.PI * 2;
      particle(player.dimension, "minecraft:basic_flame_particle", add(at, { x: Math.cos(a) * 1.6, y: 0.3, z: Math.sin(a) * 1.6 }));
    }
    actionbar(player, "§6", t(states.length === 1 ? "kaw.begleiter.dragon.strike_one" : "message.kingdomsatwar.dragon_horn.strike", states.length));
  }
  return "strike";
}

/** Alle zurück zum Herrn, wie es auf dem Horn steht – auch die sitzenden und die umherstreifenden. (In Java blieben sie, wo sie waren, und er las trotzdem „kehrt zu dir zurück“.) */
export function recallAll(states, player) {
  for (const state of states) {
    recall(state);
    heel(state);
    if (!flies(state)) toOrders(state);
  }
  if (player) actionbar(player, "§6", t(states.length === 1 ? "kaw.begleiter.dragon.recall_one" : "message.kingdomsatwar.dragon_horn.recall", states.length));
  return "recall";
}

/** Ein Heerhaufen zieht gegen die Siedlung von `owner` (Kennung): Seine Drachen in der Nähe, auch die sitzenden, verteidigen den Ort. */
export function defend(dimension, owner, at, ticks = STRIKE_TICKS) {
  const states = warDragons(dimension, owner, at);
  strike(states, at, undefined, DEFEND_RADIUS, ticks);
  states.forEach(roar);
  const player = everyone().find(p => p.id === owner);
  if (states.length && player) tell(player, "§6", t(states.length === 1 ? "kaw.begleiter.dragon.defend_one" : "message.kingdomsatwar.dragon_defend", states.length));
  return states.length;
}

/** Worauf zeigt der Spieler? Auf einen Gegner, einen Ort – oder in den Himmel (nichts). */
function aimed(player, state) {
  const eye = player.getHeadLocation(), look = player.getViewDirection(), { dimension } = player;
  const block = struck(dimension, eye, look, HORN_RANGE, { liquids: true }), far = block?.far ?? HORN_RANGE;
  let best;
  for (const entity of dimension.getEntities({ location: add(eye, mul(look, far / 2)), maxDistance: far / 2 + 2 })) {
    if (!isEnemy(state, entity)) continue;
    const { center, extent } = entity.getAABB(), way = { x: center.x - eye.x, y: center.y - eye.y, z: center.z - eye.z };
    const along = way.x * look.x + way.y * look.y + way.z * look.z;
    if (along < 0 || along > far + 1.5) continue;
    const off = Math.hypot(way.x - look.x * along, way.y - look.y * along, way.z - look.z * along);
    if (off < Math.max(extent.x, extent.y) + 1 + along * 0.02 && (!best || along < best.along)) best = { along, entity };
  }
  if (best) return { entity: best.entity };
  if (block) return { at: block.block.above()?.location ?? block.block.location };
  return undefined;
}

const PAUSE = 30;
const blown = new Map();
/** Bläst das Horn: je nachdem, wohin der Spieler zeigt. */
export function horn(player) {
  if (now() - (blown.get(player.id) ?? -PAUSE) < PAUSE) return "wait";
  blown.set(player.id, now());
  player.startItemCooldown("kaw_dragon_horn", PAUSE);
  wave(player);
  sound(player.dimension, "horn.call.5", player.location, { volume: 4, pitch: 0.75 });
  const states = warDragons(player.dimension, player.id, player.location);
  if (!states.length) {
    // (vielleicht steht er daneben und schaut ihn an, nur fliegen kann er noch nicht: „Kein Drache hört das Horn“ verstünde niemand)
    const young = [...allStates()].some(({ dragon, saved }) => dragon.isValid && saved.owner === player.id && saved.stage < 3 && dragon.dimension.id === player.dimension.id && dist(dragon.location, player.location) < HORN_RANGE);
    actionbar(player, "§7", t(young ? "kaw.begleiter.dragon.horn_young" : "message.kingdomsatwar.dragon_horn.none"));
    return "none";
  }
  const aim = player.isSneaking || keys(player).sneak ? undefined : aimed(player, states[0]);
  if (aim?.entity) return attack(states, aim.entity, player);
  if (aim?.at) return strike(states, { x: aim.at.x + 0.5, y: aim.at.y, z: aim.at.z + 0.5 }, player);
  return recallAll(states, player);
}
// Ein langer Druck ist ein Befehl: Wer das Horn festhielt und dabei den Kopf hob, rief seine Drachen nach anderthalb Sekunden gleich wieder zurück. Solange es ruht, meldet
// das Spiel die Taste nicht – darum gilt auch, was gleich nach der Pause kommt, noch als festgehalten (`stillHeld` sieht nur die letzten acht Ticks).
const STILL = 8;
onUse(guard("Drachenhorn", ({ source, itemStack }) => {
  if (itemStack.typeId !== HORN || source.typeId !== "minecraft:player" || source.getComponent("minecraft:riding") || stillHeld(source)) return;
  if (now() - (blown.get(source.id) ?? -Infinity) > PAUSE + STILL) soon(() => horn(source));
}));
