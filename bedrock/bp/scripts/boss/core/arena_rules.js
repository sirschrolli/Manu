// Regeln der Kampfwelten: Nichts lässt sich bauen, abbauen oder sprengen, und wer dort stirbt, verliert alles, was er bei sich trägt – außer er trägt das
// Licht der Unsterblichkeit (Frage „immortal“ an den Helden): Dann liegt beim Wiedererscheinen alles an seinem Platz (ImmortalKeep in Java).
// `protect` stellt weitere Orte unter denselben Schutz.
import { BlockTypes, GameMode, system, world } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { hand } from "../../core/coins.js";
import { handy } from "../../core/handy.js";
import { actionbar, t, tell } from "../../core/text.js";
import { guard, report, soon } from "../../core/time.js";
import { cutsWeb } from "../../core/webs.js";
import { arenaWorld, toSpawn } from "./arena.js";

const own = name => (name === "arcane_sphere" ? "message.kingdomsatwar.arena" : "message.kingdomsatwar.boss_arena");
const creative = player => player.getGameMode() === GameMode.Creative;
/** Weitere Orte, an denen gerade nichts verändert werden darf. */
const wards = [];
/** `active()`: Gibt es gerade solche Orte? `test(dimension, ort)`: Gehört er dazu? `color`, `key`: Farbe und Text für den, der es doch versucht (ohne: still). `breaks`: Nur Abbauen und
 *  Sprengen sind verboten. */
export const protect = ward => void wards.push(ward);
const wardAt = (dimension, at, breaking) => wards.find(({ active, test, breaks }) => (breaking || !breaks) && active() && test(dimension, at));

/** Verbietet etwas in einer Kampfwelt oder an einem geschützten Ort. */
function deny(event, player, at, breaking) {
  if (creative(player)) return;
  const name = arenaWorld(player.dimension), ward = name ? { color: "§5", key: `${own(name)}.forbidden` } : wardAt(player.dimension, at, breaking);
  if (!ward) return;
  event.cancel = true;
  if (ward.key) soon(() => player.isValid && actionbar(player, ward.color, t(ward.key)));
}
const PLACES = /bucket$|flint_and_steel$|fire_charge$|spawn_egg$|boat$|minecart$|end_crystal$|armor_stand$|item_frame$|painting$|_seeds$|bone_meal$|_hoe$|_shovel$/;
const AWAY = new Set(["minecraft:ender_pearl", "minecraft:chorus_fruit"]);

world.beforeEvents.playerBreakBlock.subscribe(guard("Regeln der Arena", event => void (cutsWeb(event) || deny(event, event.player, event.block.location, true))));
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Regeln der Arena", event => {
  const { itemStack, player, block } = event;
  if (itemStack && (PLACES.test(itemStack.typeId) || BlockTypes.get(itemStack.typeId)) && !handy(player, block, itemStack)) deny(event, player, block.location);
}));
world.beforeEvents.itemUse.subscribe(event => {
  if (AWAY.has(event.itemStack?.typeId) && !arenaWorld(event.source.dimension)) deny(event, event.source, event.source.location);
});
world.beforeEvents.explosion.subscribe(guard("Regeln der Arena", event => {
  if (arenaWorld(event.dimension)) return event.setImpactedBlocks([]);
  if (wards.some(({ active }) => active())) event.setImpactedBlocks(event.getImpactedBlocks().filter(block => !wardAt(event.dimension, block.location, true)));
}));

// ------------------------------------------------------------------------------------------------------------ Tod
const SLOTS = ["Head", "Chest", "Legs", "Feet", "Offhand"];
/** Spieler -> was er bei sich hatte, als ihn der letzte Treffer traf: { tick, bag: [Platz, Stapel][], worn: [Platz, Stapel][], loose: Stapel[] } */
const saved = new Map();
/** Nur so frisch (Ticks) gilt es: Hielt ihn doch noch etwas am Leben (ein Totem), hat er inzwischen vielleicht etwas verschenkt. */
const FRESH = 2;

function everything(player) {
  const bag = player.getComponent("minecraft:inventory").container, worn = player.getComponent("minecraft:equippable"), held = player.getComponent("minecraft:cursor_inventory")?.item;
  const list = [];
  for (let i = 0; i < bag.size; i++) if (bag.getItem(i)) list.push([i, bag.getItem(i)]);
  return { tick: system.currentTick, bag: list, worn: SLOTS.map(slot => [slot, worn?.getEquipment(slot)]).filter(e => e[1]), loose: held ? [held] : [] };
}
function empty(player) {
  player.getComponent("minecraft:inventory").container.clearAll();
  const worn = player.getComponent("minecraft:equippable");
  for (const slot of SLOTS) worn?.setEquipment(slot, undefined);
}
function refill(player, { bag, worn, loose }) {
  const { container } = player.getComponent("minecraft:inventory"), gear = player.getComponent("minecraft:equippable");
  for (const [i, stack] of bag) container.setItem(i, stack);
  for (const [slot, stack] of worn) {
    try {
      gear.setEquipment(slot, stack);
    } catch (error) {
      report("Hab und Gut", error);
      loose.push(stack);
    }
  }
  for (const stack of loose) hand(player, stack);
}

/** Kurz vor dem letzten Treffer: Bald ist sein Inventar leer, darum jetzt merken, was er trägt. (Hier ist der Schaden vom Leben schon abgezogen.) */
world.beforeEvents.entityHurt.subscribe(event => {
  const player = event.hurtEntity;
  if (player?.typeId !== "minecraft:player" || !arenaWorld(player.dimension)) return;
  if (player.getComponent("minecraft:health").currentValue > 0.01) return;
  if (ask("immortal", { player }, false)) saved.set(player.id, everything(player));
  else saved.delete(player.id);
});

// Sein Gepäck ist gleich so, wie es sein soll, nicht erst beim Wiedererscheinen: Wer noch auf dem Todesbildschirm die Welt verlässt, fände es sonst leer.
// (Was man einem Gefallenen einräumt, behält er – gemessen.)
world.afterEvents.entityDie.subscribe(guard("Tod in der Kampfwelt", ({ deadEntity: player }) => {
  const name = player.typeId === "minecraft:player" && player.isValid && arenaWorld(player.dimension);
  if (!name || creative(player)) return;
  fallen.add(player.id);
  const at = player.location, { dimension } = player, keeps = !!ask("immortal", { player }, false), last = saved.get(player.id), mine = keeps && last && system.currentTick - last.tick <= FRESH ? last : undefined;
  saved.delete(player.id);
  tell(player, keeps ? "§6" : "§4", t(keeps ? "hero.kingdomsatwar.immortal.kept" : `${own(name)}.lost_everything`));
  // was ihm aus den Händen fiel, ist fort (Beute von Bossen trägt ein Zeichen und bleibt) …
  const sweep = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 6 }).filter(item => item.isValid && !item.getDynamicProperty("kaw:keep")).map(item => {
    const { itemStack } = item.getComponent("minecraft:item");
    item.remove();
    return itemStack;
  });
  const dropped = sweep();
  system.runTimeout(guard("Tod in der Kampfwelt", sweep), 2);
  // … auch mit „keepInventory“ ist alles verloren – nur dem Unsterblichen bleibt es, jedes Stück genau einmal: was gemerkt ist, sonst (ein Befehl fragt
  // vorher niemanden) das, was eben zu Boden fiel
  if (mine || !keeps) empty(player);
  if (mine) refill(player, mine);
  else if (keeps) for (const stack of dropped) hand(player, stack);
}));
/** Wer in einer Kampfwelt fiel und noch nicht wieder da ist. */
const fallen = new Set();

world.afterEvents.playerSpawn.subscribe(guard("Wiedererscheinen", ({ player, initialSpawn }) => {
  if (!initialSpawn && fallen.delete(player.id) && arenaWorld(player.dimension)) toSpawn(player);
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => void (fallen.delete(playerId), saved.delete(playerId)));
