// Was volle Rüstungssätze und besondere Kronen können – jede Klasse der Java-Mod hat hier ihren Abschnitt: Drachenschuppen, Wolfspelz, Glutschuppen,
// Aquamarin, Dämmer, Sternwandler, Zeitwächter, Lauscher, Leerwandler, Glutwandler, Zylinder, Splitterkrone. Reine Zahlen je Stück: armor.js.
import { InputButton, system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { gameTime } from "../core/clock.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { dim } from "../core/dark.js";
import { cleanse, clear, refuse } from "../core/effects.js";
import { struck } from "../core/ray.js";
import { actionbar, t } from "../core/text.js";
import { unseen } from "../core/unseen.js";
import { every, guard, later, soon } from "../core/time.js";
import { echo as echoRings, ringOf } from "../magic/fx.js";
import { loseSight } from "../mobs/foes.js";
import { isFirm } from "../world/ground.js";
import { aura, full, whileWorn, worn } from "./armor.js";
import { phaseMark } from "./arts.js";
import { walkOnLava } from "./crust.js";
import { guardFor } from "./guard.js";
import { body, burn, fireproof, fx, gear, isPlayer, near, night, place, ready, realm, resting, roll, snd, spectator, wear } from "./lib.js";
import { markEntity } from "./reveal.js";
import { stall } from "./time.js";

const up = (at, y) => ({ x: at.x, y: at.y + y, z: at.z });
const plays = player => alive(player) && !spectator(player);
const inAir = player => !player.isOnGround && !player.isInWater && !player.isClimbing && !player.isFlying && !player.isGliding && !player.getComponent("minecraft:riding");
const underWater = player => {
  try {
    return player.isInWater && !!player.dimension.getBlock(player.getHeadLocation())?.isLiquid;
  } catch {
    return false;
  }
};
const inLava = player => {
  try {
    return /lava/.test(player.dimension.getBlock(player.getHeadLocation())?.typeId ?? "") || /lava/.test(player.dimension.getBlock(player.location)?.typeId ?? "");
  } catch {
    return false;
  }
};

// ------------------------------------------------------------------------------------------- Zustände des vollen Satzes
/** Satz -> [Zustand, Stufe] */
const SCALES = {
  fire_dragon_scale: ["fire_resistance", 0], ice_dragon_scale: ["speed", 0], lightning_dragon_scale: ["speed", 1], nature_dragon_scale: ["regeneration", 0],
  earth_dragon_scale: ["resistance", 0], water_dragon_scale: ["water_breathing", 0],
};
/** Spieler, die im Schleichen fast verschwinden (Dämmersatz): andere Themen erkennen sie an diesem Merkmal. */
export const HIDDEN = "kaw_hidden";

/** Hüte und Helme, die schon allein etwas können. */
const HEADS = new Set(["dusk_hood", "nightsteel_helmet", "abyssite_helmet", "creator_halo", "listener_helmet", "emberwalker_helmet"]);
// beim Ablegen noch einmal: Dann enden die Zustände
whileWorn("Rüstungssätze", 10, own => HEADS.has(own.head) || !!own.sets.ice_dragon_scale || !!own.sets.dusk || Object.values(own.sets).includes(4), player => plays(player) && dressed(player), dressed);

function dressed(player) {
  const own = worn(player), { dimension } = player, sneaking = player.isSneaking, dark = night(dimension);
  for (const set in SCALES) aura(player, SCALES[set][0], SCALES[set][1], set, own.sets[set] === 4);
  const pelt = own.sets.werewolf_pelt === 4 && dark;
  aura(player, "speed", 0, "werewolf_pelt", pelt);
  aura(player, "night_vision", 0, "werewolf_pelt", pelt);
  aura(player, "fire_resistance", 0, "ember_scale", own.sets.ember_scale === 4);
  const diver = own.sets.aquamarine === 4;
  aura(player, "water_breathing", 0, "aquamarine", diver);
  aura(player, "night_vision", 0, "aquamarine", diver && underWater(player));
  // Dämmer: Die Kapuze sieht im Dunkeln, der ganze Satz macht im Schleichen fast unsichtbar
  aura(player, "night_vision", 0, "dusk_hood", own.head === "dusk_hood" && sneaking);
  const hidden = own.sets.dusk === 4 && sneaking;
  aura(player, "invisibility", 0, "dusk", hidden);
  if (hidden !== player.hasTag(HIDDEN)) hidden ? player.addTag(HIDDEN) : player.removeTag(HIDDEN);
  // jedes Teil: Monster bemerken ihn erst aus 85 Prozent der Entfernung; der ganze Satz im Schleichen drückt sie noch einmal auf zwei Fünftel
  unseen(player, "daemmer", own.sets.dusk ? 0.85 ** own.sets.dusk * (hidden ? 0.4 : 1) : undefined);
  aura(player, "night_vision", 0, "shadow_helmet", (own.head === "nightsteel_helmet" || own.head === "abyssite_helmet") && realm(dimension) === "shadow_world");
  aura(player, "night_vision", 0, "creator_halo", own.head === "creator_halo" && dim(player));
  if (own.head === "listener_helmet" && player.getEffect("darkness") && !bossNear(player)) player.removeEffect("darkness");
  if (own.sets.ice_dragon_scale) clear(player, "chilled");
  lavaSight(player, own.head === "emberwalker_helmet" && inLava(player));
  if (own.sets.listener === 4 && sneaking && ready(player, "listener", 40)) listen(player);
}

/** Die Splitterkrone lässt sanft fallen, sobald er zweieinhalb Blöcke gefallen ist: So schnell ist er dann (Schleichen: normal). */
function sink(player) {
  const falling = worn(player).head === "shattered_crown" && !player.isSneaking && inAir(player) && (player.getVelocity().y < -0.57 || !!player.getEffect("slow_falling"));
  aura(player, "slow_falling", 0, "shattered_crown", falling);
}
// (jeden Tick wie in Java: Ein Sturz aus fünf Blöcken dauert ab da nur noch vier)
whileWorn("Splitterkrone", 1, own => own.head === "shattered_crown", player => plays(player) && sink(player), sink);

// ------------------------------------------------------------------------------------------- Glutwandler
const FOG = "kaw_lava";
const sees = new Set();
/** Der Helm der Glutwandler: In der Lava siehst du weit (Nebel aus rp/fogs/magie_lava.fog.json). */
function lavaSight(player, on) {
  if (on === sees.has(player.id)) return;
  try {
    if (on) player.fogSettings.push("kingdomsatwar:clear_lava", FOG);
    else player.fogSettings.remove(FOG);
    on ? sees.add(player.id) : sees.delete(player.id);
  } catch {
    sees.delete(player.id);
  }
}

// (den Nebel merkt sich das Spiel am Spieler, wir nicht: Wer in der Lava ging, sähe sonst danach überall so)
world.afterEvents.playerSpawn.subscribe(guard("Lavasicht", ({ player, initialSpawn }) => {
  if (!initialSpawn) return;
  sees.delete(player.id);
  player.fogSettings.remove(FOG);
}));

// ------------------------------------------------------------------------------------------- Lauscher
const bossNear = player => near(player.dimension, player.location, 48, 32, e => e.getComponent("minecraft:type_family")?.hasTypeFamily("kaw_boss")).length > 0;
/**
 * Was gar nicht erst ankommt. Helm der Lauscher: die Dunkelheit aus der Tiefe (Tiefenhüter, Kreischer), die der Bosse bleibt. Heiligenschein des Schöpfers:
 * weder Blindheit noch Dunkelheit.
 */
refuse(["blindness", "darkness"], (entity, id) => {
  if (!isPlayer(entity)) return false;
  const { head } = worn(entity);
  return head === "creator_halo" || id === "darkness" && head === "listener_helmet" && !bossNear(entity);
});
/** Ein leiser Ruf, der jedes Wesen im Umkreis von sechzehn Blöcken zeigt – auch durch Wände. */
export function listen(player) {
  const { dimension } = player, at = { ...player.location };
  snd(dimension, "kingdomsatwar:item.listener_armor.echo", at, 0.7, roll(0.95, 0.1));
  echoRings(dimension, at, 16, 20, 0x9cd8ff);
  let found = 0;
  for (const other of dimension.getEntities({ location: at, maxDistance: 16, families: ["mob"] })) {
    if (other.id === player.id || !alive(other)) continue;
    markEntity(player, other, 50, { color: 0x9cd8ff, glyph: "echo" });
    fx(dimension, "SCULK_CHARGE_POP", body(other, 0.6), 4, { x: 0.25, y: 0.4, z: 0.25 }, 0.01);
    found++;
  }
  return found;
}

// ------------------------------------------------------------------------------------------- Leerwandler
/** Wer den Hieb kommen sieht, ist schon fort: vier bis acht Blöcke weit, weg vom Angreifer. */
export function phase(player, attacker) {
  const from = { ...player.location }, base = attacker?.isValid ? Math.atan2(from.z - attacker.location.z, from.x - attacker.location.x) : Math.random() * Math.PI * 2;
  for (let i = 0; i < 16; i++) {
    const a = base + (Math.random() - 0.5) * Math.PI * (i < 8 ? 0.9 : 2), d = 4 + Math.random() * 4;
    const x = from.x + Math.cos(a) * d, z = from.z + Math.sin(a) * d;
    let floor;
    try {
      const hit = struck(player.dimension, { x, y: from.y + 2.5, z }, { x: 0, y: -1, z: 0 }, 6, { liquids: true });
      if (!hit || hit.block.isLiquid) continue;
      floor = hit.point.y;
    } catch {
      continue;
    }
    if (Math.abs(floor - from.y) > 3.5 || !place(player, { x, y: floor, z })) continue;
    phaseMark(player.dimension, from, player.location);
    return true;
  }
  return false;
}
/** Leerwandler bleiben ruhig, wenn man sie ansieht; wer sie schlägt, hat es verdient. */
export const provoked = new Map();
/** Sieht er ihm ins Gesicht? (Java: Kopf im Blick, je näher, desto weiter daneben gilt es noch) */
function stares(player, other) {
  const eye = player.getHeadLocation(), look = player.getViewDirection(), at = other.getHeadLocation(), to = { x: at.x - eye.x, y: at.y - eye.y, z: at.z - eye.z }, far = Math.hypot(to.x, to.y, to.z) || 1;
  return (to.x * look.x + to.y * look.y + to.z * look.z) / far > 0.94;
}
// Auf wen er es abgesehen hat, verrät das Spiel nicht – nur, dass er zornig wurde. Ohne einen Hieb macht ihn das nur, wer ihn ansieht: Sind das lauter
// Träger des ganzen Satzes, beruhigt er sich sofort wieder.
world.afterEvents.dataDrivenEntityTrigger.subscribe(guard("Endermen", ({ entity, eventId }) => {
  if (eventId !== "minecraft:become_angry" || entity.typeId !== "minecraft:enderman") return;
  soon(() => {
    if (!entity.isValid || (provoked.get(entity.id) ?? 0) > system.currentTick) return;
    const lookers = entity.dimension.getPlayers({ location: entity.location, maxDistance: 64 }).filter(player => plays(player) && stares(player, entity));
    if (lookers.length && lookers.every(player => worn(player).sets.voidwalker === 4)) entity.triggerEvent("minecraft:on_calm");
  }, "Endermen");
}));
/**
 * Enderperlen: Wer die Stiefel trägt, landet sanft. Der Schaden (ein Sturz von fünf Punkten) kommt, noch bevor das Spiel den Aufprall meldet – darum
 * merken wir uns, wessen Perle gerade fliegt. Kennung des Spielers -> Kennung der Perle
 */
const pearls = new Map();
world.afterEvents.entitySpawn.subscribe(guard("Enderperle", ({ entity }) => {
  if (!entity?.isValid || entity.typeId !== "minecraft:ender_pearl") return;
  const { owner } = entity.getComponent("minecraft:projectile") ?? {};
  if (isPlayer(owner) && worn(owner).feet === "voidwalker_boots") pearls.set(owner.id, entity.id);
}));
world.afterEvents.entityRemove.subscribe(({ removedEntityId: id }) => {
  if (pearls.size) for (const [player, own] of pearls) if (own === id) pearls.delete(player);
});

// ------------------------------------------------------------------------------------------- Sternwandler
/** Der feste Boden, auf dem ein Träger zuletzt stand, und wie lange er schon in der Luft ist. */
const footing = new Map(), airborne = new Map();
whileWorn("Sternwandler", 2, own => own.sets.starwalker === 4, player => (plays(player) ? starwalk(player) : airborne.delete(player.id)), player => airborne.delete(player.id));
function starwalk(player) {
  const { dimension, location: at } = player;
  if (player.isOnGround && system.currentTick % 10 < 2 && at.y > dimension.heightRange.min && isFirm(dimension.getBlock(up(at, -0.3)))) footing.set(player.id, { dimension: dimension.id, at: { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 } });
  const air = inAir(player) ? (airborne.get(player.id) ?? 0) + 2 : 0;
  airborne.set(player.id, air);
  const depth = ["the_void", "the_abyss"].includes(realm(dimension)) ? -32 : dimension.heightRange.min - 4;
  if (at.y < depth && anchor(player)) return;
  // Sprungtaste in der Luft halten: sanft herabschweben
  if (air < 16 || player.inputInfo.getButtonState(InputButton.Jump) !== "Pressed") return;
  player.addEffect("slow_falling", 10, { showParticles: false });
  if (system.currentTick % 4 < 2) fx(dimension, "dust", up(at, -0.1), 3, { x: 0.3, y: 0.05, z: 0.3 }, 0, { color: 0xb8d4ff, size: 0.7 });
  if (system.currentTick % 10 < 2) fx(dimension, "END_ROD", at, 1, { x: 0.25, y: 0.05, z: 0.25 }, 0.01);
}
const ANCHOR = "kaw:star_anchor";
/** Ein Sturz ins Nichts trägt ihn zurück auf den letzten festen Boden – alle zwei Minuten einmal. */
export function anchor(player) {
  const safe = footing.get(player.id), { dimension } = player;
  if (safe?.dimension !== dimension.id || (player.getDynamicProperty(ANCHOR) ?? 0) > gameTime()) return false;
  player.setDynamicProperty(ANCHOR, gameTime() + 2400);
  if (player.location.y > dimension.heightRange.min) fx(dimension, "END_ROD", up(player.location, 1), 30, { x: 0.4, y: 0.8, z: 0.4 }, 0.05);
  player.teleport(safe.at, { keepVelocity: false });
  player.addEffect("slow_falling", 40, { showParticles: false });
  guardFor(player, 20);
  fx(dimension, "dust", up(safe.at, 0.6), 40, { x: 0.5, y: 0.9, z: 0.5 }, 0, { color: 0xb8d4ff, size: 0.8 });
  fx(dimension, "END_ROD", up(safe.at, 1), 24, { x: 0.4, y: 0.8, z: 0.4 }, 0.04);
  snd(dimension, "AMETHYST_BLOCK_RESONATE", safe.at, 1.2, 0.7);
  snd(dimension, "CHORUS_FRUIT_TELEPORT", safe.at, 0.8, 1.3);
  actionbar(player, "§b", t("message.kingdomsatwar.starwalker_anchor"));
  airborne.delete(player.id);
  return true;
}

// ------------------------------------------------------------------------------------------- Zeitwächter
/** Die letzten drei Sekunden eines Trägers, alle vier Ticks ein Augenblick: { dimension, at, turn, health } */
const past = new Map();
const REWIND = "kaw:rewind", REWIND_TICKS = 60, REWIND_PAUSE = 3600;
const rewindReady = player => (player.getDynamicProperty(REWIND) ?? 0) <= gameTime();
const waiting = new Set();
whileWorn("Zeitwächter", 4, own => own.sets.timewarden === 4, player => {
  if (!plays(player)) return void past.delete(player.id);
  const path = past.get(player.id) ?? past.set(player.id, []).get(player.id);
  path.push({ dimension: player.dimension.id, at: { ...player.location }, turn: player.getRotation(), health: player.getComponent("minecraft:health").currentValue });
  if (path.length > REWIND_TICKS / 4 + 1) path.shift();
  if (!rewindReady(player)) waiting.add(player.id);
  else if (waiting.delete(player.id)) {
    snd(player.dimension, "kingdomsatwar:item.timewarden.ready", player.location, 0.8, 1);
    actionbar(player, "§6", t("message.kingdomsatwar.timewarden_ready"));
  }
}, player => past.delete(player.id));
/** Spult ihn drei Sekunden zurück: Ort, Blick und Leben von damals (mindestens vier Herzen), kein Feuer, kein Gift, drei Sekunden unverwundbar. */
export function rewind(player) {
  if (!player.isValid) return;
  const { dimension } = player, then = past.get(player.id)?.find(moment => moment.dimension === dimension.id), from = { ...player.location };
  past.delete(player.id);
  fx(dimension, "dust", up(from, 1), 40, { x: 0.4, y: 0.8, z: 0.4 }, 0, { color: 0xffb347, size: 0.9 });
  fx(dimension, "REVERSE_PORTAL", up(from, 1), 30, { x: 0.3, y: 0.7, z: 0.3 }, 0.05);
  const life = player.getComponent("minecraft:health");
  life.setCurrentValue(Math.min(life.effectiveMax, Math.max(8, then?.health ?? 8)));
  if (then) player.teleport(then.at, { rotation: then.turn, keepVelocity: false });
  player.extinguishFire(false);
  cleanse(player);
  const at = { ...player.location };
  ringOf(dimension, "glow", up(at, 1), 1.1, { n: 24, spin: 200, color: 0xffb347, size: 0.2, ticks: 20 });
  fx(dimension, "END_ROD", up(at, 1), 16, { x: 0.3, y: 0.6, z: 0.3 }, 0.03);
  fx(dimension, "dust", up(at, 1), 30, { x: 0.4, y: 0.8, z: 0.4 }, 0, { color: 0xffe7a0, size: 0.6 });
  snd(dimension, "kingdomsatwar:item.timewarden.rewind", at, 1.2, 1);
  actionbar(player, "§6", t("message.kingdomsatwar.timewarden_rewind"));
}

// ------------------------------------------------------------------------------------------- Was Schaden abhält
/** Dagegen hilft auch der Zeitwächter nicht (in Java: bypasses_invulnerability). */
const FATE = new Set(["void", "selfDestruct", "override"]);
const TOTEM = /totem/;
const holdsTotem = player => ["Mainhand", "Offhand"].some(slot => TOTEM.test(gear(player).getEquipment(slot)?.typeId ?? ""));

onDamage("Rüstungssätze", 105, hit => {
  if (!isPlayer(hit.target) || hit.amount <= 0) return;
  const player = hit.target, own = worn(player);
  switch (hit.cause) {
    case "fall":
      if (own.feet === "abyssite_boots" || own.chest === "creator_wings" || own.feet === "voidwalker_boots" && hit.amount <= 5 && pearls.has(player.id)) hit.cancel = true;
      return;
    case "flyIntoWall":
      if (own.chest === "creator_wings" || own.chest === "fae_elytra") hit.cancel = true;
      return;
    case "freezing":
      if (own.sets.ice_dragon_scale || own.sets.werewolf_pelt) hit.cancel = true;
      return;
    case "sonicBoom":
      hit.amount *= 1 - 0.2 * (own.sets.listener ?? 0);
      return;
    default:
  }
  const phases = own.sets.voidwalker;
  if (phases && hit.melee && hit.attacker.id !== player.id && resting(player, "voidwalker") === 0 && Math.random() < 0.06 * phases) {
    ready(player, "voidwalker", 60);
    hit.cancel = true;
    const { attacker } = hit;
    soon(() => player.isValid && phase(player, attacker), "Leerwandler");
  }
});
// ganz zuletzt: Was jetzt noch tödlich ist, spult die Zeit zurück (ein Totem in der Hand geht vor)
onDamage("Zeitwächter", 296, hit => {
  if (!isPlayer(hit.target) || FATE.has(hit.cause) || !full(hit.target, "timewarden")) return;
  const player = hit.target;
  if (hit.amount < hit.health || holdsTotem(player) || !rewindReady(player)) return;
  hit.cancel = true;
  guardFor(player, 60);
  player.setDynamicProperty(REWIND, gameTime() + REWIND_PAUSE);
  soon(() => rewind(player), "Zeitwächter");
});

const HAT = "kaw:hat";
afterDamage("Rüstungssätze", hit => {
  const { target: player, attacker, amount } = hit;
  if (attacker?.typeId === "minecraft:player" && player.typeId === "minecraft:enderman") provoked.set(player.id, system.currentTick + 1200);
  if (!isPlayer(player) || amount <= 0 || !alive(player)) return;
  const own = worn(player);
  if (attacker && attacker.id !== player.id && alive(attacker)) {
    if (own.sets.timewarden && Math.random() < 0.08 * own.sets.timewarden) stall(attacker);
    if (own.sets.ember_scale === 4 && hit.melee && !fireproof(attacker) && Math.hypot(attacker.location.x - player.location.x, attacker.location.z - player.location.z) < 5) {
      burn(attacker, 4);
      fx(player.dimension, "FLAME", body(attacker, 0.6), 8, 0.28, 0.02);
    }
  }
  const life = player.getComponent("minecraft:health");
  if (own.head === "mystic_top_hat" && life.currentValue <= life.effectiveMax * 0.3 && (player.getDynamicProperty(HAT) ?? 0) <= gameTime()) vanish(player);
});
/** Der Verschwindetrick des Zylinders: vier Sekunden unsichtbar und schnell, und wer ihn jagt, verliert ihn aus den Augen – alle anderthalb Minuten. */
export function vanish(player) {
  const { dimension } = player, at = { ...player.location };
  player.setDynamicProperty(HAT, gameTime() + 1800);
  player.addEffect("invisibility", 80);
  player.addEffect("speed", 80, { amplifier: 1 });
  loseSight(player);
  unseen(player, "zylinder", 0.21);
  later(80, () => player.isValid && unseen(player, "zylinder"), "Zylinder");
  fx(dimension, "dust", up(at, 1.4), 40, { x: 0.5, y: 0.8, z: 0.5 }, 0.02, { color: 0x6a4a9a, size: 2.4 });
  fx(dimension, "POOF", up(at, 1.1), 16, { x: 0.4, y: 0.6, z: 0.4 }, 0.04);
  fx(dimension, "kingdomsatwar:confetti", up(at, 1.8), 30, { x: 0.4, y: 0.3, z: 0.4 }, 0.2);
  snd(dimension, "kingdomsatwar:item.mystic_top_hat.vanish", at, 1.2, 1);
  actionbar(player, "§d", t("item.kingdomsatwar.mystic_top_hat.vanish"));
  later(1, () => player.isValid && wear(player, 4, "Head"), "Zylinder");
}

whileWorn("Glutstiefel", 2, own => own.feet === "emberwalker_boots", player => plays(player) && walkOnLava(player));
every(600, () => {
  for (const [id, until] of provoked) if (until < system.currentTick) provoked.delete(id);
}, "Endermen");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  for (const map of [sees, pearls, footing, airborne, past, waiting]) map.delete(playerId);
});
