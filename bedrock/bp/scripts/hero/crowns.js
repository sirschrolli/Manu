// Die Kronen im Kampf (HeroCrowns der Java-Mod): Flammenklinge, Blutspur, Kettenblitz, Sternschnuppe, Dornenpanzer, Seelenquell, Goldregen und
// Pfeilhagel. Erzader, Baumfäller und Große Ernte stehen in craft.js, Festmahl und Ewiger Trank in table.js, Wurzelkraft, Kind des Meeres und
// Rudelführer in nature.js.
import { ItemStack, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { alive, heal, health, hurt, push } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { bleeds, give } from "../core/effects.js";
import { mana, addMana } from "../core/mana.js";
import { isNight } from "../core/sky.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { dist, lerp, sub } from "../core/vec.js";
import { CROWN } from "../data/hero.js";
import { foes, is, isMighty, isPlayer } from "./foes.js";
import { arc, body, cloud, dust, sound } from "./light.js";
import { enchantment } from "./level.js";
import { ready, rest } from "./rest.js";
import { has } from "./state.js";

/** Nur für Proben: Was vom Zufall abhängt, gelingt diesen Spielern immer. */
export const lucky = new Set();
export const roll = (player, chance) => lucky.has(player.id) || Math.random() < chance;
/** Schaden einer Kraft, der selbst nichts mehr auslöst. */
export const spark = (target, amount, player, cause = "magic") => hurt(target, amount, player, cause, { quiet: true });

/** Kettenblitz: vom Ziel zu bis zu drei Feinden ringsum. */
function chain(player, first) {
  const { dimension } = player;
  const near = foes(player, first.location, CROWN.CHAIN_RANGE, system.currentTick).filter(e => e.id !== first.id).sort((a, b) => dist(a.location, first.location) - dist(b.location, first.location));
  let from = first;
  for (const to of near.slice(0, CROWN.CHAIN_TARGETS)) {
    arc(dimension, body(from), body(to));
    from = to;
    spark(to, CROWN.CHAIN_DAMAGE, player);
  }
  sound(dimension, "entity.lightning_bolt.impact", first.location, { volume: 0.6, pitch: 1.7 });
  cloud(dimension, "electric_spark", body(first), 12, 0.3, 0.3);
}

/** Sternschnuppe: Ein Stern fällt schräg vom Himmel – er schlägt erst ein, wenn das Ziel wieder getroffen werden kann. */
function star(player, target) {
  const { dimension } = player, to = body(target, 0.5);
  const from = { x: to.x + (Math.random() < 0.5 ? 5 : -5), y: to.y + 16, z: to.z + Math.random() * 4 - 2 };
  sound(dimension, "entity.firework_rocket.launch", to, { volume: 1, pitch: 0.6 });
  for (let i = 2; i <= CROWN.STAR_FALL; i += 2) {
    later(i, () => {
      const at = lerp(from, to, i / CROWN.STAR_FALL);
      cloud(dimension, "end_rod", at, 4, 0.15);
      cloud(dimension, "firework", at, 2, 0.1);
    }, "Stern");
  }
  later(CROWN.STAR_FALL + 1, () => {
    cloud(dimension, "explosion", to);
    cloud(dimension, "firework", to, 40, 0.3, 0.2);
    dust(dimension, to, 0xFFF0B0, 24, 0.7, 1.4);
    sound(dimension, "entity.firework_rocket.large_blast", to, { volume: 1.2, pitch: 0.8 });
    if (alive(player)) for (const foe of foes(player, to, CROWN.STAR_RADIUS + 0.5, system.currentTick)) spark(foe, CROWN.STAR_DAMAGE, player);
  }, "Stern");
}

/** Ein Treffer des Helden hat Schaden getan. */
export function crownsHit(player, { target, melee, projectile, cause }) {
  const there = alive(target), spell = cause === "magic";
  if (there && melee && has(player, "flame_blade") && !target.getComponent("minecraft:fire_immune")) target.setOnFire(CROWN.FLAME_SECONDS, true);
  if (there && (melee || projectile) && has(player, "blood_trail") && bleeds(target)) give(target, "bleeding", CROWN.BLOOD_TICKS);
  if ((melee || spell) && has(player, "chain_lightning") && ready(player, "chain") && roll(player, CROWN.CHAIN_CHANCE)) {
    rest(player, "chain", CROWN.CHAIN_REST);
    chain(player, target);
  }
  if ((melee || projectile) && has(player, "shooting_star") && (isNight(player) || lucky.has(player.id)) && ready(player, "star") && roll(player, CROWN.STAR_CHANCE)) {
    rest(player, "star", CROWN.STAR_REST);
    star(player, target);
  }
}

/** Der Held wurde getroffen: Dornenpanzer und Seelenquell. */
export function crownsHurt(player, { attacker, projectile, amount, cause }) {
  if (has(player, "thorn_armor") && attacker && !projectile && cause !== "magic" && cause !== "thorns" && attacker.id !== player.id && alive(attacker)) {
    spark(attacker, amount * CROWN.THORNS_SHARE, player, "thorns");
    cloud(player.dimension, "crit", body(attacker), 8, 0.3, 0.2);
  }
  if (!has(player, "soul_well") || !alive(player) || !ready(player, "soul")) return;
  const h = health(player);
  if (h.currentValue >= h.effectiveMax * CROWN.SOUL_THRESHOLD || mana(player) < CROWN.SOUL_MANA) return;
  const more = Math.min(h.effectiveMax * 0.5 - h.currentValue, mana(player) / CROWN.SOUL_MANA);
  if (more <= 0) return;
  addMana(player, -more * CROWN.SOUL_MANA);
  heal(player, more);
  rest(player, "soul", CROWN.SOUL_REST);
  cloud(player.dimension, "soul", body(player, 0.5), 24, 0.4, 0.05);
  sound(player.dimension, "particle.soul_escape", player.location, { volume: 1.2, pitch: 0.9 });
  actionbar(player, "§b", t("hero.kingdomsatwar.crown.soul_well"));
}

/** Noch einmal, was dieses Wesen fallen lässt (nur Stapelbares). */
export function dropAgain(entity, weapon) {
  for (const stack of world.getLootTableManager().generateLootFromEntity(entity, weapon) ?? []) {
    if (stack.isStackable) entity.dimension.spawnItem(stack, entity.location);
  }
}

/** Goldregen: Ein erschlagenes Monster (kein Drache, Erzmagier, König) lässt mitunter alles noch einmal fallen, dazu regnen Münzen. `drops`: was ein Boss diesem Spieler schon gab. */
export function goldenRain(player, dead, weapon, drops) {
  if (!has(player, "golden_rain") || isMighty(dead) || !roll(player, CROWN.GOLDEN_CHANCE)) return;
  const { dimension } = dead, at = body(dead, 0.8);
  if (drops) drops.forEach(stack => stack.isStackable && dimension.spawnItem(stack, dead.location));
  else dropAgain(dead, weapon);
  for (let i = 2 + Math.floor(Math.random() * 4); i > 0; i--) {
    const coin = dimension.spawnItem(new ItemStack(Math.random() < 0.2 ? "kingdomsatwar:silver_coin" : "kingdomsatwar:bronze_coin"), at);
    coin.applyImpulse({ x: (Math.random() - 0.5) * 0.25, y: 0.3 + Math.random() * 0.2, z: (Math.random() - 0.5) * 0.25 });
  }
  dust(dimension, at, 0xFFD84A, 20, 0.5);
  sound(dimension, "block.amethyst_cluster.break", at, { volume: 0.8, pitch: 1.6 });
}

// ------------------------------------------------------------------------------------------------ Pfeile: Pfeilhagel und gesparte Pfeile
/** Was vom Bogen fliegt: Minecrafts Pfeil und die der Mod (gear/bows.js tauscht sie gleich nach dem Schuss aus). */
const ARROW = /^minecraft:arrow$|_arrow_shot$|:star_arrow$/, PLAIN = "minecraft:arrow";
/** Pfeile, die niemand aufheben soll (dafür verschwinden sie, wo sie einschlagen) -> { since } und, was der Bogen denen des Fächers mitgibt */
const spare = new Map();
/** Spieler -> Tick seines letzten Schusses: Was gleich danach noch erscheint, sind Zugaben (Mehrfachschuss, Verzauberung, dieser Fächer). */
const loosed = new Map();
const isBow = id => /bow/.test(id ?? "") && !/crossbow/.test(id ?? "");
/** Voll gespannt fliegt ein Pfeil mit drei Blöcken je Tick. */
const FULL = 2.8;
const speed = v => Math.hypot(v.x, v.y, v.z);

function fan(player, from, v, bow) {
  const since = system.currentTick, [power, punch, flame] = ["power", "punch", "flame"].map(id => enchantment(bow, id));
  for (const side of [-1, 1]) {
    const a = (side * CROWN.HAIL_SPREAD * Math.PI) / 180;
    const more = player.dimension.spawnEntity(PLAIN, from), way = { x: v.x * Math.cos(a) - v.z * Math.sin(a), y: v.y, z: v.x * Math.sin(a) + v.z * Math.cos(a) };
    more.addTag("kaw_spare");                                              // gear/bows.js lässt ihn, wie er ist
    spare.set(more.id, { since, power, punch, flame, way });
    const flight = more.getComponent("minecraft:projectile");
    flight.owner = player;
    flight.shoot(way);
  }
}
/** Einen Tick nach dem Schuss steht fest, welcher Pfeil wirklich fliegt. `v`: sein Schwung beim Erscheinen (die der Mod bekommen ihn erst danach). */
function loose(player, first, from, v, bow) {
  if (!alive(player)) return;
  const flying = first.isValid ? first : player.dimension.getEntities({ location: from, maxDistance: 16, excludeTypes: ["minecraft:item"] })
    .find(e => ARROW.test(e.typeId) && !spare.has(e.id) && e.getComponent("minecraft:projectile")?.owner?.id === player.id);
  const way = speed(v) > 0.05 ? v : flying?.getVelocity();
  if (has(player, "hail") && isBow(bow?.typeId) && way && speed(way) >= FULL) fan(player, from, way, bow);
  const save = stat(player, "bow_save"), item = ask("shot_item", { player }, PLAIN);
  if (save <= 0 || !flying || player.getGameMode() === "Creative" || item === PLAIN && enchantment(bow, "infinity") || !roll(player, save)) return;
  if (player.getComponent("minecraft:inventory").container.addItem(new ItemStack(item))) return;      // kein Platz: Dann bleibt er zum Aufheben liegen
  if (flying.typeId === PLAIN) spare.set(flying.id, { since: system.currentTick });
  else flying.setDynamicProperty("kaw:free", true);                                                   // (so hält es items/shots.js)
}
world.afterEvents.entitySpawn.subscribe(guard("Pfeile", ({ entity: arrow }) => {
  if (!arrow.isValid || !ARROW.test(arrow.typeId) || spare.has(arrow.id)) return;
  const player = arrow.getComponent("minecraft:projectile")?.owner;
  if (!isPlayer(player) || !has(player, "hail") && !stat(player, "bow_save")) return;
  const now = system.currentTick;
  if (now - (loosed.get(player.id) ?? -99) < 4) return;
  loosed.set(player.id, now);
  const from = { ...arrow.location }, v = arrow.getVelocity(), bow = player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
  later(1, () => loose(player, arrow, from, v, bow), "Pfeile");
}));
onDamage("Pfeilhagel", 5, hit => {
  const own = hit.projectile && spare.get(hit.projectile.id);
  if (own?.power) hit.amount *= 1.25 + 0.25 * own.power;
});
world.afterEvents.projectileHitEntity.subscribe(guard("Pfeilhagel", event => {
  const own = spare.get(event.projectile?.id), victim = own && event.getEntityHit()?.entity;
  if (!victim?.isValid) return;
  if (own.flame && !victim.getComponent("minecraft:fire_immune")) victim.setOnFire(5, true);
  if (own.punch) push(victim, sub(victim.location, own.way), 0.6 * own.punch, 0.1);
}));
world.afterEvents.projectileHitBlock.subscribe(guard("Kronen", ({ projectile }) => {
  if (!projectile?.isValid || !spare.delete(projectile.id)) return;
  projectile.remove();
}));
every(600, () => {
  for (const [id, { since }] of spare) if (since < system.currentTick - 1200) spare.delete(id);
}, "Pfeile");
world.afterEvents.playerLeave.subscribe(({ playerId }) => loosed.delete(playerId));

/** Ein Monster ist gefallen: Blutrausch und Schatzsucher rechnet strikes.js, hier der Goldregen. */
export const monsterFell = (player, dead, weapon, drops) => is(dead, "E") && goldenRain(player, dead, weapon, drops);
