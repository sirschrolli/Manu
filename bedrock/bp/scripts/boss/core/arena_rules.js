// Regeln der Kampfwelten: Nichts lässt sich bauen, abbauen oder sprengen, und wer dort stirbt, verliert alles, was er bei sich trägt – außer er trägt das
// Licht der Unsterblichkeit (Frage „immortal“ an den Helden): Dann liegt beim Wiedererscheinen alles an seinem Platz (ImmortalKeep in Java).
// `protect` stellt weitere Orte unter denselben Schutz.
import { BlockTypes, GameMode, system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { actionbar, t, tell } from "../../core/text.js";
import { guard, report, soon } from "../../core/time.js";
import { cutsWeb } from "../../core/webs.js";
import { arenaWorld, toSpawn } from "./arena.js";

const own = name => (name === "arcane_sphere" ? "message.kingdomsatwar.arena" : "message.kingdomsatwar.boss_arena");
const creative = player => player.getGameMode() === GameMode.Creative;
/** Weitere Orte, an denen gerade nichts verändert werden darf. */
const wards = [];
/** `active()`: Gibt es gerade solche Orte? `test(dimension, ort)`: Gehört er dazu? `color`, `key`: Farbe und Text für den, der es doch versucht. */
export const protect = ward => void wards.push(ward);
const wardAt = (dimension, at) => wards.find(({ active, test }) => active() && test(dimension, at));

/** Verbietet etwas in einer Kampfwelt oder an einem geschützten Ort. */
function deny(event, player, at) {
  if (creative(player)) return;
  const name = arenaWorld(player.dimension), ward = name ? { color: "§5", key: `${own(name)}.forbidden` } : wardAt(player.dimension, at);
  if (!ward) return;
  event.cancel = true;
  soon(() => player.isValid && actionbar(player, ward.color, t(ward.key)));
}
const PLACES = /bucket$|flint_and_steel$|fire_charge$|spawn_egg$|boat$|minecart$|end_crystal$|armor_stand$|item_frame$|painting$|_seeds$|bone_meal$|_hoe$|_shovel$/;
const AWAY = new Set(["minecraft:ender_pearl", "minecraft:chorus_fruit"]);

world.beforeEvents.playerBreakBlock.subscribe(guard("Regeln der Arena", event => void (cutsWeb(event) || deny(event, event.player, event.block.location))));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Regeln der Arena", event => {
  const { itemStack, player, block } = event;
  if (itemStack && (PLACES.test(itemStack.typeId) || BlockTypes.get(itemStack.typeId))) deny(event, player, block.location);
}));
world.beforeEvents.itemUse.subscribe(event => {
  if (AWAY.has(event.itemStack?.typeId) && !arenaWorld(event.source.dimension)) deny(event, event.source, event.source.location);
});
world.beforeEvents.explosion.subscribe(guard("Regeln der Arena", event => {
  if (arenaWorld(event.dimension)) return event.setImpactedBlocks([]);
  if (wards.some(({ active }) => active())) event.setImpactedBlocks(event.getImpactedBlocks().filter(block => !wardAt(event.dimension, block.location)));
}));

// ------------------------------------------------------------------------------------------------------------ Tod
const SLOTS = ["Head", "Chest", "Legs", "Feet", "Offhand"];
/** Spieler -> was er beim Wiedererscheinen zurückbekommt: { bag: [Platz, Stapel][], worn: [Platz, Stapel][] } */
const saved = new Map();

function everything(player) {
  const bag = player.getComponent("minecraft:inventory").container, worn = player.getComponent("minecraft:equippable");
  const list = [];
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)) list.push([i, bag.getItem(i)]);
  return { bag: list, worn: SLOTS.map(slot => [slot, worn?.getEquipment(slot)]).filter(e => e[1]) };
}
function empty(player) {
  player.getComponent("minecraft:inventory").container.clearAll();
  const worn = player.getComponent("minecraft:equippable");
  for (const slot of SLOTS) worn?.setEquipment(slot, undefined);
}

/** Kurz vor dem letzten Treffer: Bald ist sein Inventar leer, darum jetzt merken, was er trägt. (Hier ist der Schaden vom Leben schon abgezogen.) */
world.beforeEvents.entityHurt.subscribe(event => {
  const player = event.hurtEntity;
  if (player?.typeId !== "minecraft:player" || !arenaWorld(player.dimension)) return;
  if (player.getComponent("minecraft:health").currentValue > 0.01) return;
  if (ask("immortal", { player }, false)) saved.set(player.id, everything(player));
  else saved.delete(player.id);
});

world.afterEvents.entityDie.subscribe(guard("Tod in der Kampfwelt", ({ deadEntity: player }) => {
  const name = player.typeId === "minecraft:player" && player.isValid && arenaWorld(player.dimension);
  if (!name || creative(player)) return;
  fallen.add(player.id);
  const at = player.location, { dimension } = player, keeps = saved.has(player.id);
  tell(player, keeps ? "§6" : "§4", t(keeps ? "hero.kingdomsatwar.immortal.kept" : `${own(name)}.lost_everything`));
  // was ihm aus den Händen fiel, ist fort (Beute von Bossen trägt ein Zeichen und bleibt)
  const sweep = () => {
    for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 6 })) if (item.isValid && !item.getDynamicProperty("kaw:keep")) item.remove();
  };
  sweep();
  system.runTimeout(guard("Tod in der Kampfwelt", sweep), 2);
  if (!keeps) lost.add(player.id);
}));
/** Wer in einer Kampfwelt fiel und noch nicht wieder da ist, und wer davon alles verlor. */
const fallen = new Set(), lost = new Set();

world.afterEvents.playerSpawn.subscribe(guard("Wiedererscheinen", ({ player, initialSpawn }) => {
  if (initialSpawn || !fallen.delete(player.id)) return;
  if (arenaWorld(player.dimension)) toSpawn(player);
  // auch mit „keepInventory“ ist alles verloren
  if (lost.delete(player.id)) empty(player);
  const mine = saved.get(player.id);
  if (!mine) return;
  saved.delete(player.id);
  empty(player);
  const bag = player.getComponent("minecraft:inventory").container, worn = player.getComponent("minecraft:equippable");
  for (const [i, stack] of mine.bag) bag.setItem(i, stack);
  for (const [slot, stack] of mine.worn) {
    try {
      worn.setEquipment(slot, stack);
    } catch (error) {
      report("Hab und Gut", error);
      bag.addItem(stack);
    }
  }
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => void lost.delete(playerId));
