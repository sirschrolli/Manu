// Werte, die Bedrock für Spieler nicht kennt (in Java sind es Attribute). Wer sie gibt, meldet sie wie alle anderen über core/stats.js an:
// `setStats(player, "zubehoer", { knockback: 0.3, reach: 1 })`. Positiv ist immer gut.
//
//   armor, toughness     Rüstung und Härte zum Getragenen dazu      armor_share  Anteil auf alle Rüstung zusammen (0.1 = +10 %)
//   knockback            so viel weniger Rückstoß (0.3 = 30 %)      blast  dasselbe nur bei Explosionen      push  eigene Hiebe stoßen weiter
//   reach                so viele Blöcke weiter trifft ein Hieb      build  so viele Blöcke weiter reicht die Hand (hebt Liegendes von dort auf)
//   sweep                Anteil des Schadens, den ein Schwerthieb auch denen daneben tut (einen Punkt tut er immer)      thorns  Anteil, den ein Angreifer zurückbekommt
//   burn                 so viel kürzer brennt man                  safe_fall  so viele Blöcke tiefer fällt man ohne Schaden
//   step                 so viel höher steigt der Fuß (ab 0.4 ganze Blöcke, ohne zu springen)      surefoot  Seelensand und Honig bremsen weniger
//   efficiency           wie Effizienz an jedem Werkzeug             submerged  unter Wasser abbauen (0.8 = wie an Land)
//   oxygen               so viel länger reicht der Atem (1 = doppelt so lang)      swim  schneller im Wasser (0.5 = halb so schnell wie an Land dazu)
//   night_vision         Nachtsicht      magnet  Umkreis, aus dem Liegendes heranfliegt      heal  Heilung wirkt stärker
//   natural_heal         Anteil auf die natürliche Erholung (−0.5 = halb so viel)      cure  Anteil auf alle andere Heilung (Tränke, Äpfel, Quellen)
//
// Rüstung rechnet Bedrock seit 1.26 wie Java, samt Härte (core/armor.js); darum lässt sich genau ausrechnen, was mehr davon ausmacht.
import { EntityDamageCause as Cause, EntityHealCause, EquipmentSlot, GameMode, system, world } from "@minecraft/server";
import { ARMORED, dented, through, unarmored, warded, wornBy } from "./armor.js";
import { ask } from "./bus.js";
import { alive, blow, healFactor, hurt } from "./combat.js";
import { afterDamage, onDamage } from "./damage.js";
import { dim } from "./dark.js";
import { everyone } from "./everyone.js";
import { particle, sound } from "./fx.js";
import { belongs } from "./owner.js";
import { several } from "./several.js";
import { jumpSteps, setStats, stat, swingOf } from "./stats.js";
import { every, guard, later } from "./time.js";
import { clamp, norm, sub } from "./vec.js";

export { ARMORED, through, unarmored };
const isPlayer = entity => entity?.typeId === "minecraft:player";
const plays = player => alive(player) && player.getGameMode() !== GameMode.Spectator;

/** Was sich diese Datei je Spieler merkt. */
const states = new Map();
const state = player => {
  let found = states.get(player.id);
  if (!found) states.set(player.id, (found = { hit: -1, fire: 0, breath: 0, sees: false, swims: false }));
  return found;
};
world.afterEvents.playerLeave.subscribe(event => states.delete(event.playerId));
// Wer im Dunkeln ging, kommt mit unserer Nachtsicht wieder (kein Trank hält so lange, und die eines Befehls meist noch länger): Ob sie ihm noch zusteht, zeigt der nächste Blick
world.afterEvents.playerSpawn.subscribe(guard("Werte: Umgebung", ({ player, initialSpawn }) => {
  const left = initialSpawn ? player.getEffect("night_vision")?.duration ?? 0 : 0;
  if (left > 20 * 60 * 60 && left <= LONG) state(player).sees = true;
}));

// ------------------------------------------------------------------------------------------------ Rüstung und Härte
/** Rüstung und Härte, wie sie wirklich zählen: { armor, toughness } mit allem, { worn, hard } nur vom Getragenen. Höchstens 60 und 20: Die Java-Mod hebt Minecrafts Grenze von 30 (RangedAttributeMixin). */
export function armorOf(player) {
  const [worn, hard] = wornBy(player);
  return { worn, hard, armor: clamp((worn + stat(player, "armor")) * (1 + stat(player, "armor_share")), 0, 60), toughness: clamp(hard + stat(player, "toughness"), 0, 20) };
}

// Was ein Treffer kostet, rechnet Java so: erst alle Regeln der Mod (LivingIncomingDamageEvent), dann die Rüstung, dann Schutzzauber und Widerstandskraft. Das Spiel hat das alles schon
// gerechnet, ehe wir gefragt werden. Darum nehmen wir es als Allererstes wieder zurück: Die Regeln des Angreifers wie des Getroffenen (bis 159) sehen den Hieb, wie er kam. Danach legen
// wir die Rüstung wieder an, mit allem, was von uns dazukommt. (Nicht vor der Null: Was die Fledermaus an ihren Vampir weiterreicht, zählt erst ab dort – `hit.handed`.)
onDamage("Rüstung ab", 0, hit => {
  if (!isPlayer(hit.target) || !ARMORED.has(hit.cause)) return;
  const own = armorOf(hit.target), kept = warded(hit.target, hit.cause);
  if (own.worn <= 0 && own.armor <= 0 && kept >= 1 || kept <= 0) return;
  const full = unarmored(hit.amount / kept, own.worn, own.hard);
  hit.plate = { ...own, kept, was: hit.amount, full };
  hit.amount = full;
});
onDamage("Rüstung an", 160, hit => {
  const { plate } = hit;
  if (!plate) return;
  const [armor, hard] = dented(hit, plate.armor, plate.toughness);
  // (hat niemand etwas geändert, bleibt es genau der Wert des Spiels: core/damage.js schreibt nur Geändertes zurück)
  if (hit.amount === plate.full && armor === plate.worn && hard === plate.hard && !hit.breach) hit.amount = plate.was;
  else hit.amount *= through(hit.amount, armor, hard, hit.breach) * plate.kept;
});

onDamage("Sicherer Fall", 110, hit => {
  if (hit.cause !== Cause.fall || !isPlayer(hit.target)) return;
  hit.amount -= stat(hit.target, "safe_fall");
  if (hit.amount <= 0.01) hit.cancel = true;
});

// ------------------------------------------------------------------------------------------------ Rückstoß, Dornen, Rundschlag
const BLAST = new Set([Cause.entityExplosion, Cause.blockExplosion]);
afterDamage("Standfest", ({ target, attacker, cause }) => {
  if (!isPlayer(target)) return;
  const blast = BLAST.has(cause);
  const share = clamp(stat(target, "knockback") + (blast ? stat(target, "blast") : 0), 0, 1);
  if (share > 0 && (attacker || blast)) steady(target, attacker?.location, share);
});
/** Nimmt dem Rückstoß eines eben gefallenen Treffers diesen Anteil. `from`: wo der Angreifer steht (ohne: woher auch immer er kam). */
export function steady(target, from, share) {
  const away = from && norm({ ...sub(target.location, from), y: 0 });
  // Gemessen: Einen Tick nach dem Treffer fliegt er schon 0,4 Blöcke weit, davon bleibt nach der Reibung am Boden gut die Hälfte (in der Luft neun
  // Zehntel). Den Rest kürzen wir so, dass er landet, wo er in Java landet – kommt der Stoß erst später an, dann eben einen Tick später.
  const kept = target.isOnGround ? 0.546 : 0.91;
  const hold = again => {
    if (!alive(target)) return;
    const v = target.getVelocity(), dir = away ?? norm({ x: v.x, y: 0, z: v.z }), along = v.x * dir.x + v.z * dir.z;
    if (along < 0.05) return void (again && later(1, () => hold(false), "Standfest"));
    const back = along * kept * Math.min(1.1, 1.3 * share);
    target.applyImpulse({ x: -dir.x * back, y: v.y > 0 ? -v.y * 0.78 * share : 0, z: -dir.z * back });
  };
  later(1, () => hold(true), "Standfest");
}
afterDamage("Stoß", ({ target, attacker, melee, scripted }) => {
  if (scripted || !melee || !isPlayer(attacker)) return;
  const more = stat(attacker, "push");
  if (more <= 0) return;
  const away = norm({ ...sub(target.location, attacker.location), y: 0 });
  later(2, () => alive(target) && target.applyImpulse({ x: away.x * more * 0.5, y: 0.1 * more, z: away.z * more * 0.5 }), "Stoß");
});
afterDamage("Dornen", ({ target, attacker, melee, amount, quiet }) => {
  if (quiet || !melee || !isPlayer(target) || attacker.id === target.id || !alive(attacker)) return;
  const share = stat(target, "thorns");
  if (share > 0) hurt(attacker, Math.max(1, amount * share), target, Cause.thorns, { quiet: true });
});

/** Darf ein Rundschlag dieses Wesen treffen? Nie Spieler, nie die Eigenen, keine Rüstungsständer. */
const LIFELESS = new Set(["minecraft:armor_stand", "kingdomsatwar:spell_fx", "kingdomsatwar:table_fx"]);
const near = (player, entity) => alive(entity) && !isPlayer(entity) && !LIFELESS.has(entity.typeId) && entity.getComponent("minecraft:health") && !belongs(entity, player);
/** Diese schwingen auch in Java nicht zur Seite: Hellebarde, Kriegshammer, Großschwert und Dolche können dafür etwas anderes. (Den Khopesch schwingt gear/blades.js.) */
const STRAIGHT = /:(steel_halberd|draconium_warhammer|abyssite_greatsword|khopesh|\w+_dagger)$/;
/** Friedlich, solange ihnen niemand etwas tut: Ein Bogen, der einem anderen gilt, reizt sie nicht. */
const CALM = /:(zombie_pigman|enderman)$/;
/** Schneller als so (Ticks) holt niemand wieder voll aus. */
const SWING = 10;
/**
 * Wie in Java schwingt ein voller Schwerthieb im Stehen weiter und trifft, was daneben steht: ein Punkt Schaden, mit Schwungschaden (Talent, Khopesch …)
 * dazu dessen Anteil. Kein Sprinten, kein Sprungschlag. Anders als in Java bleibt verschont, was nur zufällig danebensteht: Ohne Schwungschaden trifft es
 * Ungeheuer und die Artgenossen des Ziels, und Endermen wie Schweinezombies reizt er nie nebenbei.
 */
afterDamage("Rundschlag", hit => {
  const { attacker: player, target, melee, scripted, now } = hit;
  if (scripted || !melee || !isPlayer(player) || player.isSprinting || !player.isOnGround || !hit.weapon?.hasTag("minecraft:is_sword") || STRAIGHT.test(hit.weapon.typeId)) return;
  const own = state(player), share = stat(player, "sweep"), { dimension } = player;
  if (now - (own.swept ?? -SWING) < SWING) return;
  own.swept = now;
  const others = dimension.getEntities({ location: target.location, maxDistance: 1.8 })
    .filter(e => e.id !== target.id && near(player, e) && (e.typeId === target.typeId || !CALM.test(e.typeId) && (share > 0 || e.matches({ families: ["monster"] }))));
  // Sein Teil vom bloßen Hieb: Lage, Legende und Kräfte rechnet jeder dieser Treffer für sein Ziel selbst (wie in Java)
  const damage = share > 0 ? 1 + share * swingOf(player) : 1;
  for (const other of others.slice(0, 6)) hurt(other, damage, player, Cause.entityAttack, { quiet: true });
  const yaw = player.getRotation().y * Math.PI / 180, { x, y, z } = player.location;
  particle(dimension, "sweep_attack", { x: x - Math.sin(yaw), y: y + 1, z: z + Math.cos(yaw) });
  sound(dimension, "SoundEvents.PLAYER_ATTACK_SWEEP", player.location, { volume: 0.7 });
});

// ------------------------------------------------------------------------------------------------ Reichweite
/** Aus so vielen Blöcken trifft das Spiel selbst (im Kreativmodus weiter). */
const REACH = 3;
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: player }) => {
  if (isPlayer(player)) state(player).hit = system.currentTick;
});
world.afterEvents.playerSwingStart.subscribe(guard("Reichweite", ({ player, swingSource, heldItemStack }) => {
  const more = stat(player, "reach");
  if (more <= 0 || swingSource !== "Attack" || state(player).hit === system.currentTick || !plays(player)) return;
  // Der Hieb ging ins Leere: Steht dort, wo er hinschaut, jemand gerade außer Reichweite?
  const [found] = player.getEntitiesFromViewDirection({ maxDistance: REACH + more + 0.5 }).filter(({ entity }) => near(player, entity));
  if (!found) return;
  blow(found.entity, ask("weapon_damage", { player, stack: heldItemStack }, 1), player);
}));

// ------------------------------------------------------------------------------------------------ Heilung (das Glück rechnet core/effects.js)
const cured = player => Math.max(0, 1 + stat(player, "heal")) * Math.max(0, 1 + stat(player, "cure"));
healFactor(target => (isPlayer(target) ? cured(target) : 1));
world.beforeEvents.entityHeal.subscribe(guard("Heilung", event => {
  const player = event.healedEntity;
  if (!isPlayer(player)) return;
  const factor = event.healSource.cause === EntityHealCause.SelfHeal ? Math.max(0, 1 + stat(player, "heal")) * Math.max(0, 1 + stat(player, "natural_heal")) : cured(player);
  if (factor !== 1) event.healing *= factor;
}));

// ------------------------------------------------------------------------------------------------ Umgebung: Werkzeug, Wasser, Boden, Feuer, Licht
const SPEEDS = [["golden", 12], ["netherite", 9], ["diamond", 8], ["iron", 6], ["copper", 5], ["stone", 4], ["wooden", 2]];
const TOOLS = ["pickaxe", "axe", "shovel", "hoe"];
/** Wie schnell dieses Werkzeug abbaut (0: kein Werkzeug). */
export function toolSpeed(stack) {
  if (!stack || !TOOLS.some(tool => stack.hasTag(`minecraft:is_${tool}`))) return 0;
  return SPEEDS.find(([tier]) => stack.hasTag(`minecraft:${tier}_tier`))?.[1] ?? 6;
}
/** Boden, der bremst: welcher Anteil des Tempos bleibt. */
const SLOW = { "minecraft:soul_sand": 0.4, "minecraft:honey_block": 0.4, "minecraft:powder_snow": 0.5, "minecraft:mud": 0.8 };
const FLAMES = new Set(["minecraft:fire", "minecraft:soul_fire", "minecraft:lava", "minecraft:flowing_lava", "minecraft:campfire", "minecraft:soul_campfire"]);
const wet = block => !!block && (block.typeId === "minecraft:water" || block.typeId === "minecraft:flowing_water" || block.isWaterlogged);
const quiet = { showParticles: false };
const LONG = 20 * 60 * 60 * 10;

/** Was er in der Hand hält – erst nachgesehen, wenn es jemand wissen will. */
const holding = player => ({
  player,
  get stack() {
    const stack = player.getComponent("minecraft:equippable")?.getEquipment(EquipmentSlot.Mainhand);
    Object.defineProperty(this, "stack", { value: stack });
    return stack;
  },
});

/** `more`: was andere Themen (Talente) mit diesem Werkzeug schneller machen. */
function mining(player, own, hand, more) {
  const efficiency = stat(player, "efficiency");
  const speed = efficiency > 0 ? toolSpeed(hand.stack) : 0, base = stat(player, "mining") - (own.around?.mining ?? 0);
  let factor = 1;
  if (speed) factor *= 1 + efficiency / speed;
  if (own.under && stat(player, "submerged") > 0) factor *= Math.min(1, 0.2 + stat(player, "submerged")) / 0.2;
  return factor === 1 && !more ? 0 : (1 + base) * (1 + more) * factor - 1 - base;
}

/** Ist sein Kopf unter Wasser? (Über der Welt gibt es keinen Block, danach zu fragen wäre ein Fehler.) */
function dives(player) {
  try {
    return player.isInWater && wet(player.dimension.getBlock(player.getHeadLocation()));
  } catch {
    return false;
  }
}

function around(player, turn, hand, more) {
  const own = state(player), { dimension } = player;
  // Atem: Er reicht so viel länger, wie `oxygen` sagt; wer auftaucht, holt wieder Luft
  const air = 300 * stat(player, "oxygen");
  own.under = (air > 0 || stat(player, "submerged") > 0) && dives(player);
  if (own.under && air > 0) {
    own.breath += 5;
    // erst erneuern, wenn sie gleich endet: Jede Gabe ist eine Nachricht an sein Gerät (beim Tauchen waren es zweieinhalb je Sekunde)
    if (own.breath < air && (player.getEffect("water_breathing")?.duration ?? 0) <= 10) player.addEffect("water_breathing", Math.min(100, air - own.breath + 5), quiet);
  } else if (own.breath) own.breath = Math.max(0, own.breath - 40);
  // Schwimmen
  const swim = stat(player, "swim");
  if (swim > 0 || own.swims) {
    const movement = player.getComponent("minecraft:underwater_movement");
    const value = 0.02 + 0.04 * Math.min(1.5, swim);
    if (movement && Math.abs(movement.currentValue - value) > 0.0005) movement.setCurrentValue(value);
    own.swims = swim > 0;
  }
  // was vom Werkzeug, vom Wasser und vom Boden abhängt
  const values = {}, faster = mining(player, own, hand, more);
  if (Math.abs(faster) > 0.01) values.mining = Math.round(faster * 100) / 100;
  if (stat(player, "surefoot") > 0) {
    const slow = SLOW[player.getBlockStandingOn()?.typeId] ?? SLOW[dimension.getBlock(player.location)?.typeId];
    if (slow) values.speed = Math.round(((slow + (1 - slow) * Math.min(1, stat(player, "surefoot"))) / slow - 1) * 100) / 100;
  }
  if (own.around || Object.keys(values).length) setStats(player, "umgebung", values);
  own.around = Object.keys(values).length ? values : undefined;
  // Feuer: brennt kürzer (solange er nicht mehr darin steht)
  const less = stat(player, "burn"), fire = less > 0 ? player.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0 : 0;
  if (less > 0 && fire > own.fire + 5 && !FLAMES.has(dimension.getBlock(player.location)?.typeId)) {
    const seconds = Math.round((fire * Math.max(0, 1 - less)) / 20);
    player.extinguishFire(false);
    if (seconds > 0) player.setOnFire(seconds, false);
    own.fire = seconds * 20;
  } else own.fire = less > 0 ? Math.max(0, fire) : 0;
  // Nachtsicht
  if (turn % 4) return;
  const sees = stat(player, "night_vision") > 0 && dim(player);
  if (sees) {
    const now = player.getEffect("night_vision");
    if (!now || now.duration < 1200) player.addEffect("night_vision", LONG, quiet);
  } else if (own.sees) {
    const now = player.getEffect("night_vision");
    if (now && now.duration > 20 * 60 * 60) player.removeEffect("night_vision");
  }
  own.sees = sees;
}
/** Nur wer einen dieser Werte hat oder eben noch hatte, wird nachgesehen – alle anderen kosten nichts. */
const NEEDS = ["oxygen", "swim", "efficiency", "submerged", "surefoot", "burn", "night_vision"];
function cares(player) {
  const own = states.get(player.id);
  return !!own && (own.around || own.breath || own.swims || own.sees) || NEEDS.some(name => stat(player, name) > 0);
}
const look = guard("Werte: Umgebung", around);
let turn = 0;
every(5, () => {
  turn++;
  for (const player of everyone()) {
    const hand = holding(player), more = ask("tool_speed", hand, 0);
    if ((more || cares(player)) && plays(player)) look(player, turn, hand, more);
  }
}, "Werte: Umgebung");

// ------------------------------------------------------------------------------------------------ Tritt: steigt von selbst auf ganze Blöcke
const solid = block => !!block && !block.isAir && !block.isLiquid && block.typeId !== "minecraft:snow_layer" && !block.hasTag("plant");
function climb(player) {
  if (stat(player, "step") < 0.4 || !player.isOnGround || player.isSneaking || !plays(player)) return;
  const move = player.inputInfo.getMovementVector();
  const size = Math.hypot(move.x, move.y);
  if (size < 0.3) return;
  const yaw = (player.getRotation().y * Math.PI) / 180;
  const dir = { x: (-Math.sin(yaw) * move.y + Math.cos(yaw) * move.x) / size, z: (Math.cos(yaw) * move.y + Math.sin(yaw) * move.x) / size };
  const v = player.getVelocity();
  if (v.x * dir.x + v.z * dir.z > 0.08) return;                          // er kommt voran
  const { x, y, z } = player.location, ahead = { x: x + dir.x * 0.6, y: y + 0.1, z: z + dir.z * 0.6 };
  const at = up => player.dimension.getBlock({ ...ahead, y: ahead.y + up });
  if (!solid(at(0)) || solid(at(1)) || solid(at(2)) || solid(player.dimension.getBlock({ x, y: y + 2.1, z }))) return;
  player.applyImpulse({ x: dir.x * 0.1, y: 0.42, z: dir.z * 0.1 });
}
every(2, () => everyone().forEach(guard("Tritt", climb)), "Tritt");

// ------------------------------------------------------------------------------------------------ Sprung
/** Sprungkraft kennt Bedrock nur in ganzen Stufen (jede hebt einen Zehntelblock je Tick schneller ab). Ein kleiner Rest – fünf Prozent Sprungkraft, ein Zehntel
 *  weniger Schwerkraft – kommt darum beim Absprung als Ruck dazu. */
const STEP = 0.1, standing = new Set();
function spring(player, more) {
  if (player.isOnGround) return void standing.add(player.id);
  if (standing.delete(player.id) && player.isJumping && player.getVelocity().y > 0.1) player.applyImpulse({ x: 0, y: STEP * more, z: 0 });
}
const leap = guard("Sprung", spring);
every(1, () => {
  for (const player of everyone()) {
    const more = stat(player, "jump") - jumpSteps(player);
    if (more >= 0.05) leap(player, more);
  }
}, "Sprung");
world.afterEvents.playerLeave.subscribe(event => standing.delete(event.playerId));

// ------------------------------------------------------------------------------------------------ Magnet und lange Hand
/** Was jemand gerade selbst weggeworfen hat, bleibt erst einmal liegen: Gegenstand -> Tick */
const thrown = new Map();
world.afterEvents.entityItemDrop.subscribe(guard("Weggeworfen", ({ entity, items }) => {
  if (isPlayer(entity)) for (const item of several(items)) thrown.set(item.id, system.currentTick + 60);
}));
function pull(player) {
  const radius = stat(player, "magnet") + stat(player, "build");
  if (radius <= 0 || player.isSneaking || !plays(player)) return;
  const target = { x: player.location.x, y: player.location.y + 0.7, z: player.location.z };
  for (const item of player.dimension.getEntities({ type: "minecraft:item", location: target, maxDistance: radius + (stat(player, "magnet") > 0 ? 0 : 1) })) {
    if ((thrown.get(item.id) ?? 0) > system.currentTick) continue;
    const way = sub(target, item.location), far = Math.hypot(way.x, way.y, way.z);
    if (far < 0.25) continue;
    const near = Math.max(0, 1 - far / radius), force = 0.12 + near * near * 0.3, v = item.getVelocity();
    item.applyImpulse({ x: (way.x / far) * force - v.x * 0.5, y: (way.y / far) * force - v.y * 0.3 + 0.03, z: (way.z / far) * force - v.z * 0.5 });
  }
}
every(3, () => everyone().forEach(guard("Magnet", pull)), "Magnet");
every(200, () => {
  for (const [id, until] of thrown) if (until < system.currentTick) thrown.delete(id);
}, "Weggeworfen");
