// Die Gegner erwachen erst, wenn jemand in die Nähe kommt (bis zu zwei Felder), und legen sich wieder schlafen, wenn alle weit fort sind – so stehen
// auch in einem riesigen Dungeon nie mehr Wesen herum als nötig. Was Flüche, Manuels Stufe und die Ebene an ihnen ändern, tragen sie bei sich.
import { world } from "@minecraft/server";
import { harder } from "../core/armor.js";
import { onDamage } from "../core/damage.js";
import { every, later, report } from "../core/time.js";
import { moreArmor } from "../mobs/armor.js";
import { fortify } from "../mobs/hardness.js";
import { DungeonBane } from "./generated/bane.js";
import { NAMES } from "./generated/names.js";
import { masterOf, onEmpty, yard } from "./construction.js";
import { bind } from "./floors.js";
import { Ground } from "./ground.js";
import { ItemStack as Worn, RandomSource } from "./java.js";
import { MASTERY, visited } from "./record.js";
import { TAG } from "./tags.js";
import { inGerman } from "./words.js";

const ARMOR = { head: "helmet", chest: "chestplate", legs: "leggings", feet: "boots" };
const SLOT = { head: "slot.armor.head", chest: "slot.armor.chest", legs: "slot.armor.legs", feet: "slot.armor.feet", mainhand: "slot.weapon.mainhand" };
const UPRIGHT = /skeleton|stray|bogged|parched|zombie|husk|drowned/;

/** Was der ganze Dungeon an jedem Gegner ändert: Zähe Brut, Raserei, Manuels Stufe, Gepanzerte Feinde. */
Ground.prototype.toughen = (mob, d) => {
  const has = bane => d.banes.includes(bane);
  if (has(DungeonBane.TOUGH_BROOD)) mob.change("max_health", 0.5);
  if (has(DungeonBane.FRENZY)) {
    mob.change("movement_speed", 0.25);
    mob.change("attack_damage", 0.2);
  }
  mob.change("max_health", MASTERY.health[d.mastery]);
  mob.change("attack_damage", MASTERY.damage[d.mastery]);
  if (!has(DungeonBane.ARMORED_FOES)) return;
  // Wer Menschengestalt hat, trägt Eisen; die anderen sind hart wie Eisen
  if (UPRIGHT.test(mob.type)) for (const [slot, piece] of Object.entries(ARMOR)) mob.worn[slot] = new Worn(`minecraft:iron_${piece}`);
  else mob.armor += 10;
};

// ------------------------------------------------------------------------------------------------ Was ein Gegner bei sich trägt
/** Kennung -> { room, damage, armor, champion } */
const notes = new Map();
const NOTE = "kaw:dungeon";
/** Was dieses Wesen als Gegner eines Dungeons auszeichnet – oder undefined. */
export function noteOf(entity) {
  if (!entity?.isValid || entity.typeId === "minecraft:player") return undefined;
  if (!notes.has(entity.id)) {
    const text = entity.getDynamicProperty(NOTE);
    notes.set(entity.id, text ? JSON.parse(text) : undefined);
  }
  return notes.get(entity.id);
}
world.afterEvents.entityRemove.subscribe(event => notes.delete(event.removedEntityId));

onDamage("Dungeongegner", 35, hit => {
  const theirs = hit.attacker && noteOf(hit.attacker);
  if (theirs) harder(hit, theirs.damage ?? 1);
});
// Champions und Gepanzerte Feinde: Ihre Punkte zählen mit der angewachsenen Rüstung zusammen
moreArmor(entity => noteOf(entity)?.armor);

/** Dieselbe Art noch einmal, aber ohne das, was Stufe, Ebene und Flüche ihr mitgaben: So kommen Auferstandene und der Nachschub der Heerschar (wie in Java). */
export const plain = ({ type, worn }) => ({ type, tags: [TAG.mob], worn: worn.mainhand ? { mainhand: worn.mainhand } : {}, factor: { max_health: 1, attack_damage: 1, movement_speed: 1 }, armor: 0, data: {} });
/** Stellt einen Gegner nach seiner Beschreibung in die Welt. */
export function summon(dungeon, room, mob, { extra = false } = {}) {
  let entity;
  try {
    entity = dungeon.dimension.spawnEntity(mob.type, mob.at, { initialRotation: mob.yaw, initialPersistence: true });
  } catch (error) {
    return void report(`Gegner ${mob.type}`, error);
  }
  for (const tag of mob.tags) entity.addTag(tag);
  if (extra) entity.addTag(TAG.extra);
  const note = { room: room?.id ?? -1 };
  if (mob.factor.attack_damage !== 1) note.damage = +mob.factor.attack_damage.toFixed(3);
  if (mob.armor) note.armor = mob.armor;
  if (mob.data.champion) note.champion = mob.data.champion;
  note.spec = { type: mob.type, tags: mob.tags, factor: mob.factor, armor: mob.armor, worn: mob.worn, name: mob.name, data: mob.data };
  entity.setDynamicProperty(NOTE, JSON.stringify(note));
  notes.set(entity.id, note);
  for (const [slot, item] of Object.entries(mob.worn)) entity.runCommand(`replaceitem entity @s ${SLOT[slot]} 0 ${item.id}`);
  if (mob.name) name(entity, mob.name);
  if (mob.factor.movement_speed !== 1) {
    const speed = entity.getComponent("minecraft:movement");
    speed?.setCurrentValue(speed.defaultValue * mob.factor.movement_speed);
  }
  // (die Härte der Monster kommt mit ihrem Erscheinen, spätestens nach zwei Ticks; danach zählt unser Vielfaches dazu)
  if (mob.factor.max_health !== 1) later(4, () => entity.isValid && fortify(entity, mob.factor.max_health), "Leben der Dungeongegner");
  return entity;
}
/** Über dem Kopf steht reiner Text (kein Schlüssel): Er kommt in der Sprache des ersten Spielers. */
function name(entity, text) {
  if (text.translate === "entity.kingdomsatwar.champion") entity.nameTag = `§6${[NAMES[entity.typeId]?.[inGerman() ? 0 : 1], "(Champion)"].filter(part => part).join(" ")}`;
  else if (text.translate === "entity.kingdomsatwar.death_priest") entity.nameTag = inGerman() ? "Totenpriester" : "Death Priest";
}

// ------------------------------------------------------------------------------------------------ Erwachen und schlafen
/** Dungeon -> Raum -> Beschreibungen, die gerade schlafen. Wie viele es sind, steht auch beim Dungeon: Nach einem Neustart erwachen ebenso viele neu. */
const asleep = new Map();
const bedOf = dungeon => {
  let found = asleep.get(dungeon.index);
  if (!found) asleep.set(dungeon.index, (found = new Map()));
  return found;
};
onEmpty(({ index }) => asleep.delete(index));

/** Wer in diesem Raum lauert (gewürfelt aus dem Samen, immer dieselben). */
function lurking(dungeon, room) {
  const d = masterOf(dungeon, room.floor);
  bind(d, yard(dungeon).ground.builder(d, room));
  d.furnisher.populate(room, RandomSource.create(dungeon.seed ^ Math.imul(room.id, 0x9e3779b9) ^ 0x504f50));
  return d.b.mobs;
}
/** Die Gegner dieses Raums erscheinen. */
export function wake(dungeon, room) {
  const beds = bedOf(dungeon), resting = (dungeon.data.rest ??= {}), count = resting[room.id];
  if (count) {
    const sleeping = beds.get(room.id) ?? lurking(dungeon, room).filter(mob => !mob.data.trader).slice(0, count);
    beds.delete(room.id);
    delete resting[room.id];
    for (const mob of sleeping) summon(dungeon, room, mob);
    dungeon.save();
  }
  if (dungeon.awake(room)) return;
  dungeon.setAwake(room);
  for (const mob of lurking(dungeon, room)) {
    if (mob.data.trader) trade?.(dungeon, room, mob);
    else summon(dungeon, room, mob);
  }
}
let trade;
/** trader.js stellt den Goblin selbst hin. */
export const onTrader = fn => (trade = fn);

/** Weiter weg als so viele Blöcke von allen Spielern legt sich ein Gegner schlafen (Höhe zählt doppelt: andere Ebenen sind weit). */
const REST = 52;
every(40, () => {
  for (const dungeon of visited()) {
    const { people } = dungeon;
    for (const entity of dungeon.dimension.getEntities({ tags: [TAG.mob], excludeTags: [TAG.boss, TAG.extra] })) {
      const note = noteOf(entity);
      if (!note?.spec || note.room < 0 || !dungeon.contains(entity)) continue;
      const { x, y, z } = entity.location;
      if (people.some(p => (p.location.x - x) ** 2 + ((p.location.y - y) * 2) ** 2 + (p.location.z - z) ** 2 < REST * REST)) continue;
      const beds = bedOf(dungeon), list = beds.get(note.room) ?? [];
      list.push({ ...note.spec, at: { x, y, z }, yaw: entity.getRotation().y });
      beds.set(note.room, list);
      (dungeon.data.rest ??= {})[note.room] = (dungeon.data.rest[note.room] ?? 0) + 1;
      dungeon.save();
      entity.remove();
    }
  }
}, "Dungeongegner schlafen");

/** Wie viele Gegner auf einer Ebene schon erwacht sind und noch leben (auch die, die sich wieder schlafen legten). */
export function foesOn(dungeon, floor) {
  const rooms = dungeon.plan.rooms();
  let count = 0;
  for (const [id, n] of Object.entries(dungeon.data.rest ?? {})) if (rooms[id]?.floor === floor) count += n;
  for (const entity of dungeon.dimension.getEntities({ tags: [TAG.mob], excludeTags: [TAG.boss, TAG.phantom, TAG.extra] })) {
    if (dungeon.contains(entity) && rooms[noteOf(entity)?.room]?.floor === floor) count++;
  }
  return count;
}
