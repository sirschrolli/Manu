// Eigene Drachen (DragonEntity): schlüpfen, wachsen in fünf Stufen, gehorchen, tragen einen Panzer, ihren Herrn und seinen Zorn.
//   Antippen mit Fleisch oder Drachenfutter   heilt und lässt schneller wachsen
//   Antippen                                  ausgewachsen: aufsitzen; vorher: Befehl wechseln
//   geduckt antippen                          Befehl wechseln: folgen, sitzen, umherstreifen
//   im Sattel in die Luft schlagen            Odem
import { ItemStack, world } from "@minecraft/server";
import { play } from "../../core/body.js";
import { emit } from "../../core/bus.js";
import { alive, heal, health } from "../../core/combat.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { sound } from "../../core/fx.js";
import { kind } from "../../core/kinds.js";
import { slipped } from "../../core/menu.js";
import { onUse } from "../../core/press.js";
import { lookedAt } from "../../core/ray.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every, guard, later, now, report, soon } from "../../core/time.js";
import { chance, clamp, dist, rand, randInt } from "../../core/vec.js";
import { bond, companionButton, feelings, forget, isAlly, nameOf, note, onCall, ownerId, ownerOf } from "../bond.js";
import { touches } from "../inputs.js";
import { flyingMount, mountOf, passengers, resume, ridingOn } from "../ride.js";
import { onTarget } from "../targets.js";
import { consume, touch } from "../touch.js";
import { forgetFlight } from "../wings.js";
import { startBreath, stopBreath, tickBreath } from "./breath.js";
import { ARMOR, DRAGONS, FOLLOW, ROAM, SIT, allStates, dropState, flies, isDragon, keep, ridden, setLage, stageOf, stateOf, toOrders } from "./data.js";
import { onHatch, sparks } from "./egg.js";
import { leaveLand } from "./errand.js";
import { act, face, roar, showBite, think } from "./mind.js";
import { isEnemy } from "./war.js";
import "./compass.js";
import "./scales.js";

const say = (state, name, volume = 1) => sound(state.dragon.dimension, `kaw.entity.${name}`, state.dragon.location, { volume, pitch: stageOf(state).pitch + rand(-0.05, 0.05) });
/** Ruf, Schmerz und Tod in der Stimme seines Elements und nach dem Alter gestimmt: Der Schlüpfling zirpt noch, der Älteste grollt tief. (Das Spiel selbst kennt nur
 *  eine Stimmlage je Art; darum schweigt es bei den eigenen Drachen – tools/kaw/voices.py.) */
export const speak = (state, name) => say(state, name === "ambient" && state.saved.stage <= 2 ? "dragon.baby_ambient" : `${state.element}_dragon.${name}`, name === "death" ? 3 : 0.8 + stageOf(state).scale);

// ------------------------------------------------------------------------------------------- Wachsen
/** Setzt die Wachstumsstufe: Größe, Leben, Biss, Sattelplatz. `full`: danach ist er bei voller Gesundheit. */
export function setStage(state, stage, full = true) {
  const { dragon } = state, before = health(dragon), share = before ? before.currentValue / Math.max(1, before.effectiveMax) : 1;
  state.saved.stage = clamp(stage, 1, 5);
  dragon.triggerEvent(`kaw:stage_${state.saved.stage}`);
  keep(state);
  soon(() => {
    const h = dragon.isValid && health(dragon);
    if (h) h.setCurrentValue(full ? h.effectiveMax : Math.max(1, h.effectiveMax * share));
  }, "Leben nach dem Wachsen");
  if (state.lage === "follow" || state.lage === "shy") {
    state.lage = undefined;
    toOrders(state);
  }
}

/** Was sein Herr jetzt mit ihm anfangen kann (nach dem Schlüpfen und nach jedem Wachsen, das etwas Neues bringt). */
function explain(state) {
  const { dragon } = state, owner = dragon.isValid && ownerOf(dragon), { stage } = state.saved;
  if (owner) tell(owner, "§7", t(`kaw.begleiter.dragon.hint.${Math.max(1, stage === 2 ? 1 : stage)}`));
}

/** Lässt den Drachen wachsen (Zeit und Futter). */
export function grow(state, ticks) {
  const stage = stageOf(state);
  if (stage.growth < 0) return;
  state.saved.growth += ticks;
  if (state.saved.growth < stage.growth) return;
  state.saved.growth = 0;
  setStage(state, state.saved.stage + 1);
  const { dragon, element } = state, { x, y, z } = dragon.location, size = stageOf(state).scale;
  say(state, "dragon.grow", 1.5);
  for (let i = 0; i < 16; i++) sparks(dragon.dimension, element, { x: x + rand(-1.4, 1.4) * size, y: y + rand(0.3, 2) * size, z: z + rand(-1.4, 1.4) * size }, 2);
  // Beim Wachsen fallen alte Schuppen ab
  dragon.dimension.spawnItem(new ItemStack(`kingdomsatwar:${element}_dragon_scale`, randInt(1, state.saved.stage)), { x, y: y + 1, z });
  const owner = ownerOf(dragon);
  if (owner) actionbar(owner, "§6", t("message.kingdomsatwar.dragon_grew", nameOf(dragon), t(`dragon.kingdomsatwar.stage.${state.saved.stage}`)));
  later(5, () => dragon.isValid && roar(state), "Brüllen");
  if (state.saved.stage > 2) later(30, () => explain(state), "Was er jetzt kann");
  emit("dragon_grew", { player: owner, entity: dragon, element, stage: state.saved.stage });
}
export const growthShare = state => (stageOf(state).growth < 0 ? 1 : clamp(state.saved.growth / stageOf(state).growth, 0, 1));

// ------------------------------------------------------------------------------------------- Schlüpfen und gehören
/** Einem Spieler gehören (Schlüpfen, Spawn-Ei, Füttern): folgt ihm ab sofort. */
export function bondWith(state, player) {
  const { dragon } = state;
  dragon.getComponent("minecraft:tameable")?.tame(player);
  Object.assign(state.saved, { owner: player.id, ownerName: player.name });
  bond(dragon, player, FOLLOW);
  command(state, FOLLOW, undefined);
  feelings(dragon, true);
}

/** Lässt an `at` einen Schlüpfling zur Welt kommen. */
export function hatch(element, dimension, at, player) {
  const dragon = dimension.spawnEntity(`kingdomsatwar:${element}_dragon`, at, { initialPersistence: true, initialRotation: rand(-180, 180) });
  const state = stateOf(dragon);
  state.fresh = false;
  setStage(state, 1);
  if (player) {
    bondWith(state, player);
    dragon.lookAt(player.location);
    actionbar(player, "§6", t("message.kingdomsatwar.dragon_hatched", nameOf(dragon)));
    emit("dragon_hatched", { player, entity: dragon, element });
    later(30, () => explain(state), "Was er jetzt kann");
  }
  say(state, "dragon.baby_ambient");
  return state;
}
onHatch(hatch);

// ------------------------------------------------------------------------------------------- Befehle
export const MODE_TEXT = ["message.kingdomsatwar.dragon_mode.0", "message.kingdomsatwar.dragon_mode.1", "message.kingdomsatwar.dragon_mode.2"];
/** Folgen, sitzen oder umherstreifen. */
export function command(state, mode, player) {
  const { dragon } = state;
  state.saved.mode = mode;
  state.foe = state.order = state.path = undefined;
  if (mode === ROAM) state.saved.home = { x: Math.round(dragon.location.x), y: Math.round(dragon.location.y), z: Math.round(dragon.location.z) };
  keep(state);
  // In der Luft landet er dafür erst
  if (!ridden(state) && !flies(state)) toOrders(state);
  if (player) actionbar(player, t(MODE_TEXT[mode], nameOf(dragon)));
  note(dragon, mode);
}

const MEAT = /^(minecraft:(cooked_)?(beef|porkchop|mutton|chicken|rabbit)|minecraft:rotten_flesh|kingdomsatwar:(cooked_)?venison|kingdomsatwar:(raw_)?sausage)$/;
export const FOOD = "kingdomsatwar:dragon_food";
const eats = item => !!item && (item.typeId === FOOD || MEAT.test(item.typeId));
const mine = (entity, player) => ownerId(entity) === player.id;
const armorOf = entity => entity.getProperty("kingdomsatwar:armor");

function feed(state, player, item) {
  const { dragon } = state, good = item.typeId === FOOD, h = health(dragon);
  // ein Drache ohne Herrn schließt sich dem an, der ihn füttert
  if (state.saved.owner === undefined) bondWith(state, player);
  heal(dragon, h.effectiveMax * (good ? 0.25 : 0.08));
  grow(state, good ? 3000 : 600);
  keep(state);
  say(state, "dragon.eat");
  play(dragon, flies(state) ? "bite_air" : "bite", { quiet: true });
  feelings(dragon, true);
  consume(player);
  const stage = stageOf(state);
  actionbar(player, nameOf(dragon), `  §c${Math.ceil(h.currentValue)}/${Math.ceil(h.effectiveMax)} §r`, stage.growth < 0 ? "" : t("kaw.begleiter.dragon.growth", Math.floor(growthShare(state) * 100)));
}

const stateFor = entity => stateOf(entity);
/** Damit tut das Spiel selbst etwas mit ihm: Namensschild und Leine (bis 1.0.11 wechselte beides nur den Befehl – ein junger Drache ließ sich nicht benennen). */
const TOOLS = new Set(["minecraft:name_tag", "minecraft:lead"]);
/** Uralt und unverletzt braucht er nichts mehr: Wer dann mit Fleisch in der Hand auf ihn klickt, will in den Sattel (statt Stück für Stück sein Essen zu verlieren). */
const hungry = entity => ownerId(entity) === undefined || entity.getProperty("kingdomsatwar:stage") < 5 || health(entity).currentValue < health(entity).effectiveMax;
touch(DRAGONS, [
  { name: "feed", when: ({ entity, item }) => eats(item) && hungry(entity), run: ({ entity, player, item }) => eats(item) && feed(stateFor(entity), player, item) },
  { // Schlüpflinge ohne Herrn lassen sich selten mit Edelsteinen gewinnen
    name: "gem", when: ({ entity, item }) => ownerId(entity) === undefined && item?.typeId === "kingdomsatwar:gemstone" && entity.getProperty("kingdomsatwar:stage") <= 2,
    run: ({ entity, player }) => {
      consume(player);
      if (chance(0.25)) bondWith(stateFor(entity), player);
      else feelings(entity, false);
    },
  },
  {
    name: "armor", when: ({ entity, player, item }) => mine(entity, player) && !!ARMOR[item?.typeId],
    run: ({ entity, player, item }) => {
      const state = stateFor(entity);
      if (!stageOf(state).ride) return actionbar(player, t("message.kingdomsatwar.dragon_armor_too_young", nameOf(entity)));
      if (state.saved.armor || !ARMOR[item?.typeId]) return undefined;
      state.saved.armor = { id: item.typeId, damage: item.getComponent("minecraft:durability")?.damage ?? 0, name: item.nameTag };
      entity.setProperty("kingdomsatwar:armor", ARMOR[item.typeId].look);
      keep(state);
      consume(player);
      sound(entity.dimension, item.typeId.includes("steel") ? "armor.equip_iron" : "armor.equip_netherite", entity.location, { volume: 1.4, pitch: 0.7 });
      emit("dragon_armored", { player, entity, id: item.typeId });
      return undefined;
    },
  },
  {
    name: "shear", when: ({ entity, player, item }) => mine(entity, player) && item?.typeId === "minecraft:shears" && armorOf(entity) > 0 && !passengers(entity).length,
    run: ({ entity }) => dropArmor(stateFor(entity)),
  },
  {
    name: "repair", when: ({ entity, player, item }) => mine(entity, player) && armorOf(entity) > 0 && !!item && Object.values(ARMOR).some(a => a.look === armorOf(entity) && a.repair === item.typeId),
    run: ({ entity, player }) => {
      const state = stateFor(entity), { armor } = state.saved, plate = ARMOR[armor?.id];
      if (!armor?.damage || !plate) return;
      armor.damage = Math.max(0, armor.damage - Math.floor(plate.durability / 4));
      keep(state);
      consume(player);
      sound(entity.dimension, "random.anvil_use", entity.location, { volume: 0.6, pitch: 1.2 });
    },
  },
  {
    name: "command", when: ({ entity, player, item, sneaking }) => mine(entity, player) && !TOOLS.has(item?.typeId) && (sneaking || entity.getProperty("kingdomsatwar:stage") < 4),
    run: ({ entity, player }) => {
      const state = stateFor(entity);
      command(state, (state.saved.mode + 1) % 3, player);
    },
  },
  { // Fremde Drachen lassen niemanden in den Sattel – ein zweiter Reiter darf hinter den Herrn
    name: "stranger", when: ({ entity, player }) => ownerId(entity) !== undefined && !mine(entity, player) && !passengers(entity).some(r => r.id === ownerId(entity)),
    run: ({ entity, player }) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(entity), entity.getDynamicProperty("kaw:owner_name") ?? "?")),
  },
]);

// ------------------------------------------------------------------------------------------- Panzer
function dropArmor(state, broken = false) {
  const { dragon, saved } = state, { armor } = saved;
  if (!armor) return;
  saved.armor = undefined;
  if (dragon.isValid) dragon.setProperty("kingdomsatwar:armor", 0);
  keep(state);
  if (broken) return void sound(dragon.dimension, "random.break", dragon.location, { volume: 1.2, pitch: 0.7 });
  const item = new ItemStack(armor.id);
  const durability = item.getComponent("minecraft:durability");
  if (durability) durability.damage = Math.min(armor.damage, durability.maxDurability - 1);
  if (armor.name) item.nameTag = armor.name;
  dragon.dimension.spawnItem(item, { ...dragon.location, y: dragon.location.y + 1.2 });
  sound(dragon.dimension, "mob.sheep.shear", dragon.location, { volume: 1, pitch: 0.8 });
}

/** Was Rüstung nicht aufhält (Java: bypasses_armor). */
const THROUGH = new Set(["fall", "magic", "wither", "drowning", "starve", "void", "suffocation", "sonicBoom", "freezing", "fireTick", "flyIntoWall", "none", "override", "selfDestruct"]);
/** Schaden nach Rüstung, wie Minecraft ihn rechnet. */
export function absorbed(amount, armor, toughness = 0) {
  const kept = clamp(armor - amount / (2 + toughness / 4), armor * 0.2, 20);
  return amount * (1 - kept / 25);
}
onDamage("Drache: eigene Leute", 8, hit => {
  if (hit.attacker && isDragon(hit.attacker) && isAlly(hit.attacker, hit.target)) hit.cancel = true;
});
// Wird er in einem niedrigen Stall uralt, steckt sein Kopf in der Decke: Daran stürbe er in einer Minute (gemessen: vier Leben je Sekunde), und sein Herr fände nur noch Schuppen
onDamage("Drache: im engen Stall", 9, hit => {
  if (hit.cause === "suffocation" && isDragon(hit.target) && ownerId(hit.target) !== undefined) hit.cancel = true;
});
onDamage("Drache: Schuppen und Panzer", 130, hit => {
  if (!isDragon(hit.target) || THROUGH.has(hit.cause)) return;
  const state = stateOf(hit.target), plate = ARMOR[state.saved.armor?.id];
  hit.amount = absorbed(hit.amount, Math.min(30, stageOf(state).armor + (plate?.armor ?? 0)), plate?.toughness ?? 0);
});
afterDamage("Drache", hit => {
  const { target, attacker } = hit;
  if (isDragon(target)) {
    const state = stateOf(target), { armor } = state.saved, plate = ARMOR[armor?.id];
    if (alive(target) && now() - (state.cried ?? -10) >= 10) {
      state.cried = now();
      speak(state, "hurt");
    }
    if (plate && !THROUGH.has(hit.cause) && !(plate.fireproof && ["fire", "lava", "magma"].includes(hit.cause))) {   // Treffer nutzen den Panzer ab
      armor.damage += Math.max(1, Math.floor(hit.amount / 4));
      if (armor.damage >= plate.durability) dropArmor(state, true);
      else state.dirty = true;
    }
    if (attacker?.isValid) {
      face(state, attacker);
      // Wer einen angreift, hat auch die anderen Drachen seines Herrn gegen sich
      for (const other of allStates()) if (other !== state && other.saved.owner !== undefined && other.saved.owner === state.saved.owner && !other.foe && other.dragon.isValid && dist(other.dragon.location, target.location) < 32) face(other, attacker);
    }
  }
  if (!attacker?.isValid) return;
  // Wer den Herrn angreift oder mit wem er kämpft, der bekommt es mit seinen Drachen zu tun
  for (const [player, foe] of [[target, attacker], [attacker, target]]) {
    if (player.typeId !== "minecraft:player") continue;
    for (const state of allStates()) {
      if (state.saved.owner === player.id && state.saved.mode === FOLLOW && !state.foe && state.dragon.isValid && alive(foe) && dist(state.dragon.location, player.location) < 40) face(state, foe);
    }
  }
});
/** Spieler -> wann er zuletzt mit der Hand jemanden traf */
const struckAt = new Map();
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity, hitEntity }) => {
  if (!damagingEntity.isValid) return;
  if (damagingEntity.typeId === "minecraft:player") struckAt.set(damagingEntity.id, now());
  else if (isDragon(damagingEntity) && !flies(stateOf(damagingEntity))) showBite(stateOf(damagingEntity), hitEntity);
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => struckAt.delete(playerId));
// Wen sich das Verhalten selbst zum Ziel nimmt
onTarget(DRAGONS, (dragon, foe) => face(stateOf(dragon), foe));

// ------------------------------------------------------------------------------------------- Reiten
/** Tempo mit Reiter: ausgewachsen gut 25 Blöcke je Sekunde, uralt knapp 29; im Sturzflug anderthalbmal so schnell. */
const RIDDEN_SPEED = { 4: 0.117, 5: 0.133 };
flyingMount(DRAGONS, {
  flap: "kaw.entity.dragon.flap",
  may: (dragon, player) => ownerId(dragon) === player.id || ownerId(dragon) === undefined,
  refuse: (dragon, player) => actionbar(player, "§7", t("kaw.begleiter.not_yours", nameOf(dragon), dragon.getDynamicProperty("kaw:owner_name") ?? "?")),
  canFly: dragon => stageOf(stateOf(dragon)).fly,
  size: dragon => stageOf(stateOf(dragon)).scale,
  speed: dragon => RIDDEN_SPEED[stateOf(dragon).saved.stage] ?? 0.1,
  lage: (dragon, lage) => setLage(stateOf(dragon), lage),
  on(dragon, player) {
    const state = stateOf(dragon);
    state.foe = state.order = state.path = undefined;
    state.saved.mode = FOLLOW;
    keep(state);
    note(dragon, FOLLOW);
    actionbar(player, t(touches(player) ? "kaw.begleiter.dragon.ride_hint_touch" : "kaw.begleiter.dragon.ride_hint"));
  },
  // Am Handy fehlt im Sattel ein Knopf zum Zuschlagen: Dort speit er von selbst, sobald sein Reiter einen Feind ansieht
  tick(dragon, player, mount) {
    if (mount.age % 8 || !touches(player)) return;
    const state = stateOf(dragon);
    if (state.breath || state.cooldown || !stageOf(state).range) return;
    const seen = player.getEntitiesFromViewDirection({ maxDistance: stageOf(state).range * 1.5 + 4 }).find(({ entity }) => entity.id !== dragon.id && alive(entity) && isEnemy(state, entity));
    if (seen) startBreath(state, player.getViewDirection());
  },
  off(dragon, player, air) {
    const state = stateOf(dragon);
    forgetFlight(state);
    stopBreath(state);
    if (air) setLage(state, "flying");
    else toOrders(state);
  },
});

/** So lange (Ticks) gilt ein Schlag, der zu früh kam: Der Drache speit, sobald er wieder Luft hat. */
const EAGER = 20;
/** Der Reiter lässt ihn speien. */
export function riderBreath(player) {
  const dragon = ridingOn(player);
  if (!dragon || !isDragon(dragon) || mountOf(dragon)?.rider.id !== player.id) return false;
  const state = stateOf(dragon);
  if (startBreath(state, player.getViewDirection())) return true;
  if (state.breath) return false;
  if (state.cooldown <= EAGER) state.eager = now() + EAGER + 1;
  else actionbar(player, "§7", t("kaw.begleiter.dragon.breathless", Math.ceil(state.cooldown / 20)));
  return false;
}
/** Steht jemand so nah vor ihm, dass der Schlag auch ihm gelten kann? */
const someoneNear = player => player.getEntitiesFromViewDirection({ maxDistance: 5 }).some(({ entity }) => entity.id !== ridingOn(player)?.id && entity.id !== player.id);
world.afterEvents.playerSwingStart.subscribe(guard("Odem", ({ player, swingSource }) => {
  if (swingSource !== "Attack" && swingSource !== "None" || !player.isValid || slipped(player)) return;       // (der zweite Klick eines Doppelklicks im Fenster)
  const dragon = ridingOn(player), mount = isDragon(dragon) && mountOf(dragon);
  if (!mount || !mount.air && lookedAt(player, 5)) return;                   // (am Boden gilt der Schlag vielleicht einem Block)
  if (!someoneNear(player)) return void riderBreath(player);
  // Trifft der Hieb niemanden – zwischen Klinge und Feind liegt der lange Hals –, speit der Drache
  later(2, () => player.isValid && now() - (struckAt.get(player.id) ?? -10) > 3 && riderBreath(player), "Odem");
}));
onUse(guard("Odem mit dem Horn", ({ source, itemStack }) => {
  if (itemStack.typeId === "kingdomsatwar:dragon_horn" && source.typeId === "minecraft:player" && ridingOn(source)) riderBreath(source);
}));

// ------------------------------------------------------------------------------------------- Leben und Sterben
function wake(dragon) {
  const state = stateOf(dragon);
  if (state.saved.owner !== undefined && ownerId(dragon) === undefined) dragon.setDynamicProperty("kaw:owner", state.saved.owner);
  stopBreath(state);
  if (passengers(dragon).length) resume(dragon);
  else if (dragon.getProperty("kingdomsatwar:flying")) setLage(state, "flying");
  else toOrders(state);
}

kind(DRAGONS, {
  every: 10,
  spawn(dragon) {
    // Aus dem Spawn-Ei: Der Schlüpfling gehört dem, der daneben steht
    later(2, () => {
      if (!dragon.isValid) return;
      const state = stateOf(dragon);
      if (!state.fresh) return;
      state.fresh = false;
      setStage(state, state.saved.stage);
      const player = dragon.dimension.getPlayers({ location: dragon.location, maxDistance: 12, closest: 1 }).filter(p => p.getGameMode() !== "Spectator")[0];
      if (player && state.saved.owner === undefined) bondWith(state, player);
      else toOrders(state);
    }, "neuer Drache");
  },
  load: wake,
  tick(dragon) {
    const state = stateOf(dragon);
    if (!alive(dragon)) return;
    if (state.lage === undefined && !state.fresh) wake(dragon);
    state.age = (state.age ?? 0) + 10;
    if ((state.call = (state.call ?? randInt(120, 320)) - 10) <= 0) {
      state.call = randInt(240, 320);
      if (!state.breath && !state.foe) speak(state, "ambient");
    }
    grow(state, 10);
    if (state.age % 200 === 0 || state.dirty) {
      state.dirty = false;
      keep(state);
    }
    think(state);
  },
  die(dragon) {
    const state = stateOf(dragon);
    speak(state, "death");
    // zusätzlich zur Beutetabelle: Schuppen, je älter, desto mehr – und der Panzer
    let left = state.saved.stage * 2 + randInt(0, 2);
    dragon.dimension.spawnItem(new ItemStack(`kingdomsatwar:${state.element}_dragon_scale`, left), dragon.location);
    left = 0;
    dropArmor(state);
    if (state.saved.owner !== undefined) forget(state.saved.owner, dragon.id);
  },
});
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => {
  dropState(removedEntityId);
  leaveLand(removedEntityId);
});

// Jeder Tick, aber nur für die, die gerade fliegen, kämpfen oder speien
every(1, () => {
  for (const state of allStates()) {
    // mit Reiter lenkt companions/ride.js; dann bleibt hier nur der Odem
    if (state.fresh || !state.breath && !state.cooldown && !state.foe && !state.order && (!flies(state) || ridden(state))) continue;
    const { dragon } = state;
    try {
      if (!alive(dragon)) continue;
      const mount = mountOf(dragon);
      if (!mount) act(state);
      if (state.breath || state.cooldown) tickBreath(state, mount?.rider, state.foe);
    } catch (error) {
      report("Drache", error);
      state.foe = state.order = undefined;
    }
  }
}, "Drachen");

// Kleine Launen in ruhigen Momenten: Schnauben, Kopfschütteln, Schwanzschlagen, Flügel lockern, Umsehen, Gähnen
const MOODS = [1, 1, 2, 3, 3, 4, 5, 5, 6], SITTING = [5, 5, 6, 3, 1, 4], ALOFT = [5, 2, 1], CARRYING = [1, 2, 3];
every(20, () => {
  for (const state of allStates()) {
    if (!state.dragon.isValid || state.foe || state.breath || state.order || now() < (state.mood ?? 0)) continue;
    state.mood = now() + randInt(100, 240);
    const list = ridden(state) ? CARRYING : flies(state) ? ALOFT : state.saved.mode === SIT ? SITTING : MOODS;
    const mood = list[randInt(0, list.length - 1)];
    play(state.dragon, `mood_${mood}`, { quiet: true });
    if (mood === 1) {
      const { x, y, z } = state.dragon.location, size = stageOf(state).scale;
      later(4, () => state.dragon.isValid && sparks(state.dragon.dimension, state.element, { x, y: y + 1.6 * size, z }, 0.8), "Schnauben");
    }
  }
}, "Launen");

// ------------------------------------------------------------------------------------------- Im Menü der Gefährten
onCall(dragon => {
  if (!isDragon(dragon)) return;
  const state = stateOf(dragon);
  forgetFlight(state);
  state.lage = undefined;
  command(state, FOLLOW);
});
companionButton(entity => {
  if (!isDragon(entity)) return undefined;
  const state = stateOf(entity), stage = t(`dragon.kingdomsatwar.stage.${state.saved.stage}`);
  return [
    { line: stageOf(state).growth < 0 ? stage : t("kaw.begleiter.dragon.state", stage, Math.floor(growthShare(state) * 100)) },      // (nach der letzten kommt keine mehr)
    ...[FOLLOW, SIT, ROAM].filter(mode => mode !== state.saved.mode).map(mode => ({ text: t(["kaw.begleiter.do.follow", "kaw.begleiter.do.sit", "kaw.begleiter.do.roam"][mode]), run: player => command(state, mode, player) })),
  ];
});

