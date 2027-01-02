// Ansteckung und Heilung (Java: MonsterEvents, UndeadVillager). Erschlägt ein Untoter einen Dorfbewohner, steht der als Untoter wieder auf – auf „Normal“ jeder
// zweite, auf „Schwer“ jeder –, in der Tracht seines Berufs. Ein Wurftrank der Schwäche und ein goldener Apfel heilen ihn: Dann ist er wieder genau, wer er war,
// mit Namen, Beruf, Dorf, Bett und Arbeitsplatz. Wer schon als Untoter erschien, wird ein neuer Bewohner in seinem Beruf.
//
// Beides verwandelt das Spiel selbst (minecraft:transformation, Gruppen in tools/kaw/minds/_infected.json); hier steht nur, was dabei niemand vergessen darf.
import { system, world } from "@minecraft/server";
import { lookKeys } from "../core/body.js";
import { effect } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { everyoneIn } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { rethink } from "../core/mind.js";
import { book, read, write } from "../core/store.js";
import { every, guard, later, soon } from "../core/time.js";
import { chance, dist } from "../core/vec.js";
import { CRAFTS, VILLAGER, setup } from "./villagers.js";

const UNDEAD = "minecraft:zombie_villager_v2", PLAIN = "minecraft:villager_v2", FORMER = "kaw:former", LOOK = "kingdomsatwar:look", VAMPIRE = "kingdomsatwar:vampire";
const BITERS = new Set(["zombie", "husk", "drowned", "zombie_villager_v2", "zombie_villager", "zombie_pigman"].map(name => `minecraft:${name}`));
/** Wie viele nach ihrem Tod wieder aufstehen. */
const SHARE = { Normal: 0.5, Hard: 1 };
/** In dieser Reihenfolge stehen die Berufe auch auf den Bildern der Untoten: je drei Gesichter. */
const JOBS = Object.keys(CRAFTS), COMMON = 14;

/** Was gerade verwandelt wird: { id, dimension, at, tick, … } – das neue Wesen erscheint an derselben Stelle. */
const turning = [], gone = [];
function note(list, mob, more) {
  list.push({ id: mob.id, dimension: mob.dimension.id, at: mob.location, tick: system.currentTick, ...more });
  if (list.length > 40) list.shift();
}
function take(list, mob) {
  const i = list.findIndex(e => e.dimension === mob.dimension.id && system.currentTick - e.tick < 40 && dist(e.at, mob.location) < 3);
  return i < 0 ? undefined : list.splice(i, 1)[0];
}

/** Welches der 51 Bilder ein Untoter trägt (so rechnet es auch sein Aussehen, tools/kaw/entity_table.py). */
export function pictureOf(undead) {
  const [job, skin, mark] = ["variant", "skin_id", "mark_variant"].map(name => undead.getComponent(`minecraft:${name}`)?.value ?? 0);
  return job < COMMON ? job * 3 + skin % 3 : COMMON * 3 + (skin + mark) % 9;
}

// ------------------------------------------------------------------------------------------------ Ansteckung
onDamage("Ansteckung", 298, hit => {
  const { target, attacker } = hit;
  if (target.typeId !== VILLAGER) return;
  if (turning.some(e => e.id === target.id)) hit.cancel = true;
  if (hit.cancel || !BITERS.has(attacker?.typeId) || hit.amount < hit.health || !chance(SHARE[world.getDifficulty()] ?? 0)) return;
  hit.cancel = true;
  soon(() => infect(target), "Ansteckung");
});

/** Aus einem Dorfbewohner wird ein Untoter, der noch weiß, wer er war. */
export function infect(villager) {
  if (!villager.isValid || turning.some(e => e.id === villager.id)) return;
  const [name, face = 0] = (lookKeys(villager)[0] ?? "peasant/0").split("/"), job = Math.max(0, JOBS.indexOf(name)), look = Number(face) % 3;
  note(turning, villager, { self: {
    folk: villager.getDynamicProperty("kaw:folk"), place: villager.getDynamicProperty("kaw:place"), name: villager.nameTag, look: villager.getProperty(LOOK), vampire: villager.getProperty(VAMPIRE), tags: villager.getTags(),
  } });
  // Bäcker, Wirt und Händler teilen sich den Nichtsnutz: Dort sagen Haut und Zeichen zusammen, welcher er ist
  const rest = (job - COMMON) * 3 + look, [skin, mark] = job < COMMON ? [look, 3] : rest < 3 ? [rest + 3, 6] : [rest - 3, 3];
  for (const event of [`job_${Math.min(job, COMMON)}`, `skin_${skin}`, `mark_${mark}`, "turn"]) villager.triggerEvent(`kaw:${event}`);
  sound(villager.dimension, "mob.zombie_villager.say", villager.location, { volume: 1.6, pitch: 0.7 });
}

/**
 * Das Spiel räumt Ungeheuer fort, wenn lange niemand in der Nähe ist – auch solche mit Namen (gemessen auf 1.26.71). Ein Angesteckter soll aber noch da sein, wenn man
 * mit dem goldenen Apfel wiederkommt: Fehlt er, obwohl jemand seit einer Viertelminute neben seinem Platz steht, ist er wieder da.
 * Kennung -> { d: Welt, p: [x, y, z], self }
 */
const infected = book("kaw:infected", () => ({})), missing = new Map();
const placeOf = mob => { const { x, y, z } = mob.location; return [x, y, z].map(v => Math.round(v * 10) / 10); };
function cross(id) {
  missing.delete(id);
  if (!infected.data[id]) return;
  delete infected.data[id];
  infected.touch();
}
every(100, () => {
  for (const [id, one] of Object.entries(infected.data)) {
    const mob = world.getEntity(id), [x, y, z] = one.p;
    if (mob?.isValid) {
      missing.delete(id);
      if (dist(mob.location, { x, y, z }) > 3) one.p = placeOf(mob), infected.touch();
      continue;
    }
    if (!everyoneIn(one.d).some(player => dist(player.location, { x, y, z }) < 40)) continue;
    missing.set(id, (missing.get(id) ?? 0) + 1);
    if (missing.get(id) < 4) continue;
    try {
      const villager = world.getDimension(one.d).spawnEntity(VILLAGER, { x, y, z }, { initialPersistence: true });
      dress(villager, one.self);
      later(2, () => infect(villager), "Ansteckung");
      cross(id);
    } catch {
      // dort ist noch nicht geladen
    }
  }
}, "Angesteckte");

// ------------------------------------------------------------------------------------------------ Heilung
world.beforeEvents.entityRemove.subscribe(guard("Heilung", ({ removedEntity: mob }) => {
  if (mob.typeId === UNDEAD) note(gone, mob, { self: read(mob, FORMER), picture: pictureOf(mob), name: mob.nameTag });
}));
world.afterEvents.entityDie.subscribe(({ deadEntity }) => cross(deadEntity.id), { entityTypes: [UNDEAD] });

/** Aus dem Ei und auf Befehl kommt Minecrafts Dorfbewohner: An seine Stelle tritt einer von uns, im selben Beruf und unter demselben Namen (Java: FarmAnimalConversion).
 *  Wer schon in einer alten Welt wohnt, bleibt, wer er ist. */
function adopt(plain) {
  const { dimension, location: at } = plain, own = dimension.spawnEntity(VILLAGER, at, { initialPersistence: true, initialRotation: plain.getRotation().y });
  const job = plain.getComponent("minecraft:variant")?.value ?? 0;
  setup(own, { job: JOBS[job < COMMON ? job : 0], variant: Math.floor(Math.random() * 3), name: plain.nameTag || undefined });      // (ein Nichtsnutz wird Bauer, wie in Java)
  plain.remove();
  rethink(own);
}
world.afterEvents.entitySpawn.subscribe(guard("Ansteckung", ({ entity, cause }) => {
  if (!entity.isValid) return;
  if ((cause === "Spawned" || cause === "Event") && entity.typeId === PLAIN) return void later(2, () => entity.isValid && adopt(entity), "Dorfbewohner");
  if (cause !== "Transformed") return;
  if (entity.typeId === UNDEAD) {
    const was = take(turning, entity);
    if (!was) return;
    write(entity, FORMER, was.self);
    entity.nameTag = was.self.name;
    infected.data[entity.id] = { d: entity.dimension.id, p: placeOf(entity), self: was.self };
    infected.touch();
  } else if (entity.typeId === PLAIN) later(2, () => entity.isValid && heal(entity), "Heilung");
}));

function heal(plain) {
  const was = take(gone, plain);
  if (!was) return;                       // er war gar kein Untoter
  const { dimension, location: at } = plain, own = dimension.spawnEntity(VILLAGER, at, { initialPersistence: true, initialRotation: plain.getRotation().y }), { self } = was;
  plain.remove();
  cross(was.id);
  if (self) dress(own, self);
  else setup(own, { job: JOBS[Math.floor(was.picture / 3)], variant: was.picture % 3, name: was.name || undefined });
  rethink(own);
  effect(own, "nausea", 200);
}
/** Macht einen Dorfbewohner wieder zu dem, der er war. */
function dress(villager, self) {
  villager.setDynamicProperty("kaw:folk", self.folk);
  villager.setDynamicProperty("kaw:place", self.place);
  if (self.look !== undefined) villager.setProperty(LOOK, self.look);
  if (self.vampire) villager.setProperty(VAMPIRE, self.vampire);
  villager.nameTag = self.name;
  for (const tag of self.tags) villager.addTag(tag);
}
