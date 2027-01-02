// Kunststücke (wie `Feats` in Java): nicht dass, sondern wie jemand ein Ungeheuer besiegt – und die Enden der Welt.
import { EntityDamageCause, EquipmentSlot, MoonPhase, system, world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { culprit, fellAt } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { owner } from "../core/owner.js";
import { every, guard, later } from "../core/time.js";
import { dist, flat } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { isMonster } from "../mobs/foes.js";
import { hasShield } from "../mobs/shield.js";
import { STORY } from "../data/story.js";
import { grant } from "./engine.js";
import { add } from "./store.js";

const give = (player, id) => grant(player, id, { amount: 0 });
const isPlayer = entity => entity?.isValid && entity.typeId === "minecraft:player";
const family = (entity, name) => !!entity.getComponent("minecraft:type_family")?.hasTypeFamily(name);
let bosses;
const boss = entity => (bosses ??= new Set(Object.values(STORY.bosses ?? {}).flat())).has(entity.typeId) || family(entity, "kaw_boss");
const monster = entity => isMonster(entity) || boss(entity);
const mountOf = player => mountBelow(player);
const under = entity => {
  try {
    return entity.dimension.getBlock(entity.getHeadLocation())?.typeId === "minecraft:water";
  } catch {
    return false;
  }
};
const armor = player => [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet].filter(slot => player.getComponent("minecraft:equippable").getEquipment(slot));

const kills = new Map();       // Spieler -> Ticks der letzten zehn Siege
const struck = new Map();      // Wesen -> { player, at }: wer es zuletzt getroffen hat (fünf Sekunden lang)
const duels = new Map();       // Boss -> Spieler, die er in diesem Kampf schon getroffen hat

function strike(player, victim, source) {
  const shot = source.damagingProjectile?.typeId ?? "";
  if (/javelin|spear|knife|trident|bola|thrown|hatchet/.test(shot)) give(player, "hunt/thrown");
  else if (/arrow|bolt/.test(shot)) {
    give(player, "hunt/arrow");
    const range = dist(player.location, victim.location);
    if (range >= 40) give(player, "hunt/long_shot");
    if (range >= 80) give(player, "hunt/sniper");
    if (family(victim, "skeleton")) give(player, "hunt/own_medicine");
  } else if (shot || source.cause === EntityDamageCause.magic) give(player, "hunt/spell");
  else if (source.cause === EntityDamageCause.entityAttack && !player.getComponent("minecraft:equippable").getEquipment(EquipmentSlot.Mainhand)) give(player, "hunt/fist");
  if (victim.getComponent("minecraft:onfire")) give(player, "hunt/fire");
  const mount = mountOf(player);
  if (mount && !/boat|raft|minecart/.test(mount.typeId)) give(player, "hunt/saddle");
  if (player.isGliding) give(player, "hunt/gliding");
  if (under(player) && under(victim)) give(player, "hunt/diving");
  if ((player.getComponent("minecraft:health")?.currentValue ?? 20) < 2) give(player, "hunt/last_heart");
  const time = world.getTimeOfDay();
  if (victim.typeId === "kingdomsatwar:werewolf" && time > 12500 && time < 23500 && world.getMoonPhase() === MoonPhase.FullMoon) give(player, "hunt/full_moon");
  const mine = [system.currentTick, ...(kills.get(player.id) ?? [])].slice(0, 10);
  kills.set(player.id, mine);
  if (mine[0] - (mine[2] ?? -Infinity) <= 20) give(player, "hunt/triple");
  if (mine[0] - (mine[9] ?? -Infinity) <= 200) give(player, "hunt/rampage");
  if (boss(victim)) {
    if (!duels.get(victim.id)?.has(player.id)) give(player, "hunt/untouched_boss");
    if (!armor(player).length) give(player, "hunt/naked_boss");
  }
}

/** Er fiel durch `killer`: den Spieler selbst oder einen, der ihm folgt. */
function felled(killer, victim, source) {
  if (isPlayer(killer)) return strike(killer, victim, source);
  const lord = killer?.isValid && owner(killer);
  return lord && give(lord, family(killer, "kaw_soldier") ? "hunt/soldier" : "hunt/companion");
}
world.afterEvents.entityDie.subscribe(guard("Kunststücke", ({ deadEntity: victim, damageSource: source }) => {
  if (!victim.isValid || victim.typeId === "minecraft:player") return;
  const killer = source.damagingEntity, last = struck.get(victim.id), foe = monster(victim), hunter = last?.player.isValid && fellAt(victim) - last.at <= 100 ? last.player : undefined;
  // Verbrennt, stürzt oder ertrinkt es kurz nach seinem Hieb, oder kommt ihm ein Gefolgsmann zuvor, hat doch er es erlegt (Java: `getKillCredit`)
  if (hunter && culprit(source)?.id !== hunter.id) emit("credited", { player: hunter, id: victim.typeId, foe });
  // (ging der letzte Hieb durch das Trefferfenster eines anderen, weiß nur `struck`, womit er fiel: core/combat.js)
  if (foe && killer?.isValid) felled(killer, victim, source.cause === EntityDamageCause.override ? last ?? source : source);
  else if (foe && hunter && source.cause === EntityDamageCause.fall) give(hunter, "hunt/fall");
  struck.delete(victim.id);
  duels.delete(victim.id);
}));

afterDamage("Kunststücke", hit => {
  const { target, attacker, amount } = hit;
  if (isPlayer(attacker)) {
    struck.set(target.id, { player: attacker, at: system.currentTick, cause: hit.cause, damagingProjectile: hit.projectile && { typeId: hit.projectile.typeId } });
    const thrown = /^kingdomsatwar:thrown_(knife|axe|javelin|bola|frost_spear)$/.exec(hit.projectile?.typeId ?? "")?.[1];
    if (thrown) grant(attacker, "kingdoms/thrown");
    if (thrown === "knife" && dist(attacker.location, target.location) >= 20) grant(attacker, "kingdoms/bullseye");
    if (hit.melee && !hit.projectile) {
      if (amount >= 50) give(attacker, "hunt/big_hit");
      if (amount >= 150) give(attacker, "hunt/huge_hit");
    }
  } else if (isPlayer(target) && attacker?.isValid && boss(attacker)) {
    if (!duels.has(attacker.id)) duels.set(attacker.id, new Set());
    duels.get(attacker.id).add(target.id);
  }
});
on("boss_defeated", ({ boss: victim, players = [], killer }) => {
  // Bosse sterben nicht wie andere Wesen (sie spielen ihren Tod aus und verschwinden): Womit er fiel, sagt der letzte Treffer
  if (victim?.isValid) {
    felled(killer, victim, struck.get(victim.id) ?? {});
    struck.delete(victim.id);
    duels.delete(victim.id);
  }
  if (players.length >= 2) for (const player of players) if (player.isValid) give(player, "settlement/group_boss");
});

// Mit dem Schild abgefangen: Bedrock sagt nicht, wie viel – es zählt der Hieb, der keinen Schaden machte (fünf Punkte)
const hurtAt = new Map();
afterDamage("Schild", hit => void (isPlayer(hit.target) && hurtAt.set(hit.target.id, system.currentTick)));
const shielded = player => player.isSneaking && hasShield(player);
const blow = player => {
  if (!isPlayer(player) || !shielded(player)) return;
  later(1, () => player.isValid && system.currentTick - (hurtAt.get(player.id) ?? -100) > 2 && add(player, "blocked", 5), "Schild");
};
world.afterEvents.entityHitEntity.subscribe(guard("Schild", ({ hitEntity }) => blow(hitEntity)));
world.afterEvents.projectileHitEntity.subscribe(guard("Schild", event => blow(event.getEntityHit()?.entity)));

// ------------------------------------------------------------------------------------------------------------------ Die Enden der Welt
every(100, () => {
  const spawn = world.getDefaultSpawnLocation();
  for (const player of everyone()) {
    if (player.dimension.id !== "minecraft:overworld") continue;
    const { x, y, z } = player.location;
    if (y > 250) give(player, "explorer/height");
    if (y <= player.dimension.heightRange.min + 5) give(player, "explorer/bottom");
    if (y <= 37 && under(player) && /ocean/.test(player.dimension.getBiome(player.location)?.id ?? "")) give(player, "explorer/deep_dive");
    const far = flat({ x, z }, spawn);
    if (far >= 10000) give(player, "explorer/far_out");
    if (far >= 50000) give(player, "explorer/very_far");
  }
}, "Enden der Welt");
world.afterEvents.playerLeave.subscribe(({ playerId }) => [kills, hurtAt].forEach(map => map.delete(playerId)));
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => [struck, duels].forEach(map => map.delete(removedEntityId)));

// ------------------------------------------------------------------------------------------------------------------ Was andere Themen ohnehin ansagen
const started = ({ phase = "start" }) => phase === "start";
const near = players => players ?? everyone().filter(player => player.dimension.id === "minecraft:overworld");
for (const event of ["eclipse", "eruption", "wild_hunt", "wildfire", "meteor_shower"]) on(event, data => void (started(data) && near(data.players).forEach(player => give(player, `adventure/${event}`))));
on("blood_moon", data => void (data.phase === "end" && near(data.players).forEach(player => give(player, "adventure/blood_moon"))));
on("dungeon_entered", ({ player }) => player && give(player, "adventure/dungeon"));
on("dungeon_cleared", ({ players = [] }) => players.forEach(player => grant(player, "adventure/dungeon_boss")));
on("cooked", ({ player, quality = 0 }) => {
  grant(player, "kingdoms/first_dish");
  if (quality >= 5) grant(player, "kingdoms/masterful_dish");
});
on("castle_taken", ({ player }) => player && give(player, "settlement/castles_1"));
