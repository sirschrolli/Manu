// Der Vampir selbst (wie VampireEntity in der Java-Mod; nur in Welten im Vampir-Modus): Er jagt nachts, jeder Biss stillt ihm die Hälfte des Schadens
// als Leben, und ist sein Opfer einige Schritte entfernt, löst er sich in Schatten auf und taucht hinter ihm wieder auf. Am Tag schläft er im Sarg.
// Wer selbst Vampir ist oder nach Knoblauch riecht, den lässt er in Ruhe; mit seinesgleichen handelt er.
import { BlockVolume, Difficulty, system, world } from "@minecraft/server";
import { play } from "../../core/body.js";
import { gameTime } from "../../core/clock.js";
import { alive, heal, hurt } from "../../core/combat.js";
import { on } from "../../core/bus.js";
import { afterDamage, onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { all, kind } from "../../core/kinds.js";
import { clear } from "../../core/ray.js";
import { book } from "../../core/store.js";
import { tappable } from "../../core/tap.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard, later } from "../../core/time.js";
import { chance, dist, facing, randInt } from "../../core/vec.js";
import { walkTo } from "../../core/walk.js";
import { time } from "../clock.js";
import { fighter, overworldPlayers } from "../frame.js";
import { biomeAt, blockAt, isFirm, overworld, seasonal, surface } from "../land.js";
import { isMonster } from "../monsters.js";
import { near } from "../places.js";
import { COFFIN, keyOf, lid, occupiedBy, partsOf } from "./coffin.js";
import { GARLIC, isVampire, TAG, vampireMode } from "./state.js";
import { openTrade } from "./trade.js";

export const VAMPIRE = "kingdomsatwar:vampire";
/** So oft kommt bei Nacht statt eines anderen Monsters (oder mit ihm) ein Vampir; so viele gehen höchstens um. */
export const odds = { natural: 0.08, crowd: 4, village: 6 };
export const bedtime = (now = time()) => now >= 22300 || now < 13000;

/** Wesen-Kennung -> { step: Ruhe bis zum nächsten Schattenschritt, vanish, to, prey, angry (Tick des letzten Hiebs), coffin, search } */
const minds = new Map();
const mind = entity => {
  let found = minds.get(entity.id);
  if (!found) minds.set(entity.id, (found = { step: 60, vanish: 0, angry: -999, search: 0, tired: false }));
  return found;
};
/** Wer im Sarg schläft: Kopfteil „x,y,z“ -> { name, share: wie heil er war (1: ganz), since } – das Wesen selbst ist solange fort. */
const crypt = book("kaw:crypt", () => ({}));
world.afterEvents.worldLoad.subscribe(guard("Gruft", () => {
  for (const [key, { name }] of Object.entries(crypt.data)) occupiedBy.set(key, name);
}));
const place = key => {
  const [x, y, z] = key.split(",").map(Number);
  return { x, y, z };
};

/** Seine Beute: der nächste Spieler (kein Vampir, ohne Knoblauch), sonst Bewohner und Soldaten. */
function preyOf(entity, reach = 16) {
  const { dimension, location } = entity, own = mind(entity);
  const players = dimension.getPlayers({ location, maxDistance: reach }).filter(p => fighter(p) && ((!p.hasTag(TAG) && !p.hasTag(GARLIC)) || own.foe === p.id));
  if (players.length) return players.sort((a, b) => dist(a.location, location) - dist(b.location, location))[0];
  return dimension.getEntities({ location, maxDistance: reach, closest: 1, families: ["kaw_people"], excludeTags: [TAG] }).concat(dimension.getEntities({ location, maxDistance: reach, closest: 1, families: ["kaw_soldier"] })).find(alive);
}
/** Hat er freie Sicht auf ihn? */
export const sees = (entity, target) => clear(entity.dimension, entity.getHeadLocation(), target.getHeadLocation());
/** Ein freier Platz hinter dem Ziel, auf festem Grund. */
export function behind(target) {
  const { dimension, location: at } = target, back = facing(target.getRotation().y + 180);
  for (const turn of [0, 0.6, -0.6, 1.2, -1.2]) {
    const dir = { x: back.x * Math.cos(turn) - back.z * Math.sin(turn), z: back.x * Math.sin(turn) + back.z * Math.cos(turn) };
    for (const far of [1.6, 2.4]) {
      for (const dy of [0, 1, -1]) {
        const spot = { x: at.x + dir.x * far, y: Math.floor(at.y) + dy, z: at.z + dir.z * far };
        const clear = [0, 1].every(h => { const b = blockAt(dimension, { ...spot, y: spot.y + h }); return b && !isFirm(b) && !b.isLiquid; });
        if (clear && isFirm(blockAt(dimension, { ...spot, y: spot.y - 1 }))) return spot;
      }
    }
  }
  return undefined;
}
function smoke(dimension, { x, y, z }) {
  const at = { x, y: y + 1, z };
  particle(dimension, "large_smoke", at, { count: 14, spread: { x: 0.35, y: 0.6, z: 0.35 }, speed: 0.02 });
  particle(dimension, "squid_ink", at, { count: 14, spread: { x: 0.4, y: 0.7, z: 0.4 }, speed: 0.04 });
  particle(dimension, "dust", at, { count: 14, spread: { x: 0.4, y: 0.7, z: 0.4 }, color: 0x8a0a1a, size: 1.2 });
}
/** Schattenschritt: erst löst er sich auf, dann steht er hinter dem Opfer und beißt zu. */
export function shadowStep(entity, target) {
  const own = mind(entity), to = behind(target);
  if (!to) return void (own.step = 40), false;
  own.vanish = system.currentTick + 8;
  play(entity, "vanish");          // (samt seinem Laut: data/voices.js)
  entity.addEffect("slowness", 10, { amplifier: 10, showParticles: false });
  later(8, () => {
    own.vanish = 0;
    own.step = randInt(140, 239);
    if (!entity.isValid || !target.isValid || !alive(entity)) return;
    const spot = behind(target) ?? to;
    smoke(entity.dimension, entity.location);
    sound(entity.dimension, "BAT_TAKEOFF", entity.location, { volume: 1, pitch: 0.75 });
    entity.teleport(spot, { facingLocation: target.getHeadLocation() });
    smoke(entity.dimension, spot);
    sound(entity.dimension, "PHANTOM_FLAP", spot, { volume: 1.2, pitch: 0.6 });
    play(entity, "appear", { quiet: true });          // (die Fledermaus fliegt dort auf, wo er verschwand)
    later(6, () => entity.isValid && target.isValid && alive(target) && dist(entity.location, target.location) < 2.6 && hurt(target, 6, entity), "Vampir: Biss");
  }, "Schattenschritt");
  return true;
}

kind(VAMPIRE, {
  every: 5,
  tick(entity) {
    const own = mind(entity);
    if (own.step > 0) own.step -= 5;
    if (own.vanish || own.customer?.until > system.currentTick) return;
    // am Tag in den Sarg – es sei denn, man hat ihn eben geweckt
    const quiet = system.currentTick - own.angry > 200;
    if (bedtime() && quiet && entity.dimension.id === overworld().id) return toCoffin(entity, own);
    if (own.tired) rouse(entity, own);
    if (own.step > 0 || !chance(0.5)) return;
    const prey = preyOf(entity);
    if (!prey) return;
    const far = dist(entity.location, prey.location);
    if (far > 4 && far < 16 && sees(entity, prey)) shadowStep(entity, prey);
  },
  hurt(entity, { damageSource }) {
    const own = mind(entity), foe = damageSource.damagingEntity;
    own.angry = system.currentTick;
    if (foe?.isValid) own.foe = foe.id;
  },
});
tappable(VAMPIRE, (entity, player) => {
  if (!isVampire(player)) return;
  const own = mind(entity), prey = system.currentTick - own.angry < 100 && preyOf(entity, 20);
  if (prey && prey.id !== player.id) return actionbar(player, "§4", t("message.kingdomsatwar.vampire.hunting", nameOf(entity)));
  own.customer = { until: system.currentTick + 400 };
  entity.addEffect("slowness", 400, { amplifier: 10, showParticles: false });
  entity.lookAt?.(player.getHeadLocation());
  openTrade(player, entity, nameOf(entity)).finally(() => {
    own.customer = undefined;
    if (entity.isValid) entity.removeEffect("slowness");
  });
});
const nameOf = entity => (entity.nameTag ? entity.nameTag : t(`entity.${VAMPIRE}.name`));
world.afterEvents.entityRemove.subscribe(({ removedEntityId, typeId }) => typeId === VAMPIRE && minds.delete(removedEntityId));

/** Wer eben selbst Vampir wurde oder nach Knoblauch riecht, den vergessen alle, die ihn gerade jagen. */
function forgetPrey({ player }) {
  for (const entity of all(VAMPIRE)) {
    const own = mind(entity);
    if (own.tired || own.foe === player.id || entity.dimension.id !== player.dimension.id || dist(entity.location, player.location) > 48) continue;
    entity.triggerEvent("kaw:muede");
    later(2, () => entity.isValid && !own.tired && entity.triggerEvent("kaw:wach"), "Vampir vergisst");
  }
}
on("vampire_turned", forgetPrey);
on("garlic", forgetPrey);
onDamage("Vampire unter sich", 195, hit => {
  if (hit.attacker?.typeId === VAMPIRE && hit.target.typeId === "minecraft:player" && isVampire(hit.target) && minds.get(hit.attacker.id)?.foe !== hit.target.id) hit.cancel = true;
});

// Der Biss stillt seinen Durst (den Schluck dazu hört man aus ambience/voices.js, wie jeden Trefferklang)
afterDamage("Vampirbiss", hit => {
  const { attacker, target, amount } = hit;
  if (attacker?.typeId !== VAMPIRE || amount <= 0 || !alive(attacker)) return;
  play(attacker, "bite");
  heal(attacker, amount * 0.5);
  if (!target.isValid) return;
  particle(target.dimension, "dust", { ...target.location, y: target.location.y + 1.4 }, { count: 8, spread: { x: 0.2, y: 0.25, z: 0.2 }, color: 0x9a0a1e });
});

// ------------------------------------------------------------------------------------------- Der Sarg
/** Vampirdorf (`place.id`) -> die Särge seiner Bewohner, „x,y,z“ */
const homes = new Map();
function bedsOf(village) {
  if (!homes.has(village.id)) homes.set(village.id, village.people().flatMap(({ details: { bed } }) => (bed ? [keyOf(bed)] : [])));
  return homes.get(village.id);
}
/** Der nächste freie Sarg: keiner, in dem schon jemand liegt, den ein anderer Vampir für sich hat oder in dem ein Bewohner des Dorfs schläft. */
export function findCoffin(entity) {
  const { dimension } = entity, at = entity.location;
  const taken = new Set([...[...minds.values()].map(m => m.coffin).filter(Boolean), ...near(dimension, at, 120, "village_vampire").flatMap(bedsOf)]);
  let best, least = Infinity;
  try {
    const found = dimension.getBlocks(new BlockVolume({ x: at.x - 20, y: at.y - 6, z: at.z - 20 }, { x: at.x + 20, y: at.y + 6, z: at.z + 20 }), { includeTypes: [COFFIN] }, true);
    for (const pos of found.getBlockLocationIterator()) {
      const half = dimension.getBlock(pos), parts = partsOf(half), key = parts && keyOf(parts.head);
      if (!parts || half.permutation.getState("kaw:occupied") || occupiedBy.has(key) || taken.has(key) || taken.has(keyOf(parts.foot))) continue;
      const far = dist(pos, at);
      if (far < least) [best, least] = [key, far];
    }
  } catch {
    // am Rand der geladenen Welt
  }
  return best;
}
function toCoffin(entity, own) {
  if (own.coffin && !partsOf(blockAt(entity.dimension, place(own.coffin)))) own.coffin = undefined;
  if (!own.coffin) {
    if ((own.search -= 5) > 0) return;
    own.search = randInt(100, 140);
    own.coffin = findCoffin(entity);
    if (!own.coffin) return;
  }
  if (!own.tired) {
    own.tired = true;
    entity.triggerEvent("kaw:muede");
  }
  const head = place(own.coffin), state = walkTo(entity, { x: head.x + 0.5, y: head.y, z: head.z + 0.5 }, { reach: 2.2 });
  if (state === "there" || dist(entity.location, head) < 2.4) lay(entity, own);
}
/** Er legt sich hinein: Der Deckel schließt sich, das Wesen ist bis zur Dämmerung fort. */
export function lay(entity, own = mind(entity)) {
  const parts = partsOf(blockAt(entity.dimension, place(own.coffin)));
  if (!parts || occupiedBy.has(own.coffin)) return void (own.coffin = undefined);
  const name = entity.nameTag || t(`entity.${VAMPIRE}.name`), life = entity.getComponent("minecraft:health");
  crypt.data[own.coffin] = { name, tag: entity.nameTag, share: life.currentValue / life.effectiveMax, since: gameTime() };
  crypt.touch();
  occupiedBy.set(own.coffin, name);
  lid(entity.dimension, parts, true);
  minds.delete(entity.id);
  entity.remove();
}
function rouse(entity, own) {
  own.tired = false;
  own.coffin = undefined;
  entity.triggerEvent("kaw:wach");
}
/** Öffnet den Sarg; `foe`: Wer ihn weckt, den nimmt er sich vor. */
export function wake(key, foe) {
  const guest = crypt.data[key], head = place(key), dimension = overworld();
  if (!guest || !blockAt(dimension, head)) return undefined;
  delete crypt.data[key];
  crypt.touch();
  occupiedBy.delete(key);
  const parts = partsOf(blockAt(dimension, head));
  if (parts) lid(dimension, parts, false);
  const entity = dimension.spawnEntity(VAMPIRE, { x: head.x + 0.5, y: head.y + 0.8, z: head.z + 0.5 });
  if (guest.tag) entity.nameTag = guest.tag;
  // So heil, wie er sich hingelegt hat – und im Sarg heilt er wie jedes Monster, das niemand stört: ein halbes Leben je Sekunde.
  // (Ganz da ist sein Leben erst, wenn ihm die Härte das ihre gegeben hat: mobs/hardness.js)
  if (guest.share < 1) later(5, () => {
    if (!entity.isValid || !alive(entity)) return;
    const life = entity.getComponent("minecraft:health"), rest = Math.max(0, (gameTime() - guest.since) / 20 - 5) * 0.5;
    life.setCurrentValue(Math.max(1, Math.min(life.effectiveMax, life.effectiveMax * guest.share + rest)));
  }, "Vampir aus dem Sarg");
  const own = mind(entity);
  own.coffin = key;
  if (foe) {
    own.angry = system.currentTick;
    own.foe = foe.id;
    entity.applyDamage(1, { cause: "entityAttack", damagingEntity: foe });
  }
  return entity;
}
every(100, () => {
  if (bedtime()) return;
  for (const key of Object.keys(crypt.data)) wake(key);
}, "Gruft: Dämmerung");
/** Ein Hieb auf den Sarg weckt, wer darin schläft; auch wenn jemand den Sarg fortnimmt. */
world.afterEvents.entityHitBlock.subscribe(guard("Gruft", ({ damagingEntity, hitBlock }) => {
  const parts = partsOf(hitBlock);
  if (parts && occupiedBy.has(keyOf(parts.head)) && damagingEntity.typeId === "minecraft:player") wake(keyOf(parts.head), damagingEntity);
}));

// ------------------------------------------------------------------------------------------- Wo sie umgehen
const count = (at, reach) => all(VAMPIRE).filter(v => dist(v.location, at) < reach).length;
world.afterEvents.entitySpawn.subscribe(guard("Vampire", ({ entity, cause }) => {
  if (cause !== "Spawned" || !vampireMode() || bedtime() || !entity.isValid || entity.typeId === VAMPIRE || !world.gameRules.doMobSpawning || entity.dimension.id !== overworld().id || !isMonster(entity)) return;
  if (!chance(odds.natural) || world.getDifficulty() === Difficulty.Peaceful || !overworldPlayers().some(p => dist(p.location, entity.location) < 64)) return;
  // (einen Tick später: Mancher geht gleich wieder, weil es schon genug sind, mobs/lamplight.js)
  later(1, () => {
    if (!entity.isValid) return;
    const at = entity.location, biome = biomeAt(entity.dimension, at);
    if (!(seasonal(biome) || /desert|mesa|savanna|jungle|beach/.test(biome)) || /ocean|river/.test(biome) || count(at, 48) >= odds.crowd) return;
    for (let i = randInt(1, 2); i > 0; i--) entity.dimension.spawnEntity(VAMPIRE, at);
  }, "Vampire");
}));
// In den Vampirdörfern gehen sie nachts auch im Licht der Laternen um – nie mehr als sechs zugleich
every(300, () => {
  if (!vampireMode() || bedtime() || !world.gameRules.doMobSpawning || world.getDifficulty() === Difficulty.Peaceful) return;
  for (const player of overworldPlayers()) {
    const village = near(player.dimension, player.location, 64, "village_vampire")[0];
    if (!village || count(village, 48) >= odds.village) continue;
    const a = Math.random() * Math.PI * 2, r = 10 + Math.random() * 20, x = Math.floor(village.x + Math.cos(a) * r), z = Math.floor(village.z + Math.sin(a) * r);
    const land = surface(player.dimension, x, z);
    if (land && isFirm(land.block) && Math.abs(land.y - 1 - village.y) < 8 && Math.hypot(player.location.x - x, player.location.z - z) > 12) player.dimension.spawnEntity(VAMPIRE, { x: x + 0.5, y: land.y, z: z + 0.5 });
  }
}, "Vampirdorf");
