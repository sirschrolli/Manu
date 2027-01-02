// Der Fuchs (WildFox): vier Rassen nach der Gegend, schläft bei Tag, beschleicht Hühner und Hasen. Mit rohem Huhn und geduckt gewonnen, folgt er seinem
// Herrn, kämpft für ihn – und spürt: Alle fünf bis zehn Minuten gräbt er etwas aus und bringt es ihm.
import { ItemStack } from "@minecraft/server";
import { gameTime } from "../../core/clock.js";
import { particle, sound } from "../../core/fx.js";
import { actionbar, t } from "../../core/text.js";
import { every, guard } from "../../core/time.js";
import { dist, facing, rand } from "../../core/vec.js";
import { stopWalk, walkTo } from "../../core/walk.js";
import { nameOf, presentOwner } from "../bond.js";
import { SIT, busy, isYoung, modeOf, pet, present, resume } from "../pets.js";
import { onTarget, targetOf } from "../targets.js";
import { onDamage } from "../../core/damage.js";
import { isTame } from "../bond.js";

const FOX = "minecraft:fox", NEXT = "kaw:find";
const DIG = 40, FIND = [6000, 12000];
/** Was er ausgräbt: meist Kleinkram, selten etwas Glänzendes. */
const FINDS = [["bone", 18], ["stick", 14], ["feather", 14], ["rabbit_hide", 12], ["string", 10], ["flint", 8], ["leather", 6], ["brown_mushroom", 6], ["red_mushroom", 4], ["egg", 4], ["rabbit_foot", 2], ["gold_nugget", 2]];
export function rollFind() {
  let roll = Math.random() * FINDS.reduce((sum, [, weight]) => sum + weight, 0);
  for (const [id, weight] of FINDS) if ((roll -= weight) < 0) return `minecraft:${id}`;
  return "minecraft:stick";
}
const DIGGABLE = /dirt|grass_block|podzol|mycelium|moss_block|mud$|sand$|snow|gravel|leaves|clay$/;
const later = state => state.pet.setDynamicProperty(NEXT, gameTime() + Math.round(rand(...FIND)));

const digging = new Map();
/** Gleich graben (auch für Proben). */
export function dig(state) {
  const { pet: fox } = state;
  busy(state);
  digging.set(fox.id, { state, ticks: DIG, find: undefined });
  sound(fox.dimension, "mob.fox.sniff", fox.location, { volume: 1 });
}
/** Etwas ins Maul nehmen (ohne Kennung: loslassen). Mobs haben für Scripts keine Ausrüstung – der Befehl kann es. */
const hold = (fox, id) => fox.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${id ? `${id} 1 0` : "air"}`);
function end(task) {
  const { state, find } = task;
  digging.delete(state.id);
  if (!state.pet.isValid) return;
  hold(state.pet, undefined);
  if (find) present(state.pet, find, undefined);
  stopWalk(state.pet);
  later(state);
  resume(state);
}
function step(task) {
  const { state } = task, { pet: fox } = state;
  if (!fox.isValid) return void digging.delete(state.id);
  const owner = presentOwner(fox);
  if (!owner || modeOf(fox) === SIT || targetOf(fox)) return void end(task);
  task.ticks -= 2;
  if (!task.find) {                                                          // schnüffeln und scharren: die Nase am Boden, Erdbrocken fliegen
    const ahead = facing(fox.getRotation().y), nose = { x: fox.location.x + ahead.x * 0.45, y: fox.location.y + 0.05, z: fox.location.z + ahead.z * 0.45 };
    const ground = fox.dimension.getBlock({ ...fox.location, y: fox.location.y - 0.5 });
    if (task.ticks % 4 === 0 && ground) particle(fox.dimension, "block", nose, { block: ground, count: 4, spread: 0.12, speed: 0.1 });
    if (task.ticks % 12 === 0) sound(fox.dimension, "dig.grass", nose, { volume: 0.6, pitch: 0.9 });
    if (task.ticks > 0) return;
    Object.assign(task, { find: rollFind(), ticks: 400 });
    hold(fox, task.find);
    sound(fox.dimension, "mob.fox.sniff", fox.location, { volume: 1, pitch: 1.3 });
    return;
  }
  if (dist(fox.location, owner.location) < 2.4) {
    const { find } = task;
    fox.lookAt(owner.location);
    task.find = undefined;
    present(fox, find, owner);
    sound(fox.dimension, "mob.fox.spit", fox.location, { volume: 1 });
    actionbar(owner, "§6", t("message.kingdomsatwar.fox.find", nameOf(fox), { translate: new ItemStack(find).localizationKey }));
    return void end(task);
  }
  if (task.ticks <= 0) return void end(task);
  walkTo(fox, owner.location, { speed: 0.19, reach: 2 });
}
every(2, () => {
  for (const task of digging.values()) guard("Fund", step)(task);
}, "Spürfuchs");

/** Gezähmt lässt er die Hühner und Kaninchen seines Herrn in Ruhe. */
onDamage("Fuchs: brav", 6, hit => {
  if (hit.attacker?.typeId === FOX && isTame(hit.attacker) && ["minecraft:chicken", "minecraft:rabbit"].includes(hit.target.typeId)) hit.cancel = true;
});
onTarget(FOX);
pet(FOX, {
  food: ["minecraft:chicken"], chance: 5, heal: 4, hint: "kaw.begleiter.fox.hint", every: 20,
  shy(state, player) {
    sound(state.pet.dimension, "mob.fox.aggro", state.pet.location, { volume: 0.8, pitch: 1.2 });
    actionbar(player, "§7", t("message.kingdomsatwar.fox.shy"));
  },
  eats: state => sound(state.pet.dimension, "mob.fox.eat", state.pet.location, { volume: 1 }),
  tamed: state => state.pet.setDynamicProperty(NEXT, gameTime() + Math.round(rand(3000, 9000))),
  // Ging sein Land fort, während er grub, steht er sonst da, bis sein Herr ihm auf zwölf Blöcke nahe kommt
  load: state => isTame(state.pet) && resume(state),
  tick(state, owner) {
    const { pet: fox } = state;
    if (!owner || digging.has(fox.id) || isYoung(fox) || modeOf(fox) === SIT || targetOf(fox)) return;
    if (gameTime() < (fox.getDynamicProperty(NEXT) ?? 0) || !fox.isOnGround || fox.isInWater || dist(fox.location, owner.location) > 12) return;
    if (DIGGABLE.test(fox.dimension.getBlock({ ...fox.location, y: fox.location.y - 0.5 })?.typeId ?? "")) dig(state);
  },
});
