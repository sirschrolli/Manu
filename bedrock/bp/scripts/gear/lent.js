// Der geborgte Pfeil. In Java verschießt Minecrafts Bogen jeden Pfeil der Mod; in Bedrock spannen sich Bogen und Armbrust nur, wenn einer von Minecrafts eigenen Pfeilen im Gepäck liegt. Hat
// jemand nur welche der Mod dabei, liegt darum einer bereit, solange er die Waffe in der Hand hält: fest an seinem Platz, nicht wegzuwerfen, und fort, sobald er sie weglegt oder einen eigenen
// hat. Was das Spiel beim Schuss davon verbraucht, zählt nicht – verbraucht wird der Pfeil der Mod, der stattdessen fliegt (bows.js, ownArrow).
//
//   lend(test)                 test(kennung): Ist das ein Pfeil der Mod?
//   settle(player, bow, back)  nach einem Schuss: `back()` gibt den gewöhnlichen zurück, den das Spiel verbrauchte – wenn es seiner war
//   borrowed(player, bow)      Flog da nur der geborgte?
import { ItemLockMode, ItemStack, system, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { actionbar, join, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { creative, gear } from "./lib.js";

const PLAIN = "minecraft:arrow", CROSSBOW = "minecraft:crossbow", WEAPONS = new Set(["minecraft:bow", CROSSBOW]);
export const isLent = stack => stack?.typeId === PLAIN && stack.lockMode === ItemLockMode.slot;

/** Spieler -> { weapon, placed: einer liegt bereit, plain: so viele eigene gewöhnliche hat er, stale: sein Gepäck hat sich verändert, told: er weiß, dass kein Platz ist,
 *  loaded: wessen Pfeil in seiner gespannten Armbrust steckt („lent“, „own“), seit wann: since, due: eben geschossen, gleich steht fest, welchen das Spiel nahm } */
const quivers = new Map();
let ours = () => false;
export const lend = test => void (ours = test);

function look(player) {
  const bag = player.getComponent("minecraft:inventory").container, off = gear(player).getEquipment("Offhand");
  const found = { bag, plain: off?.typeId === PLAIN ? off.amount : 0, mine: !!off && ours(off.typeId), lent: [] };
  for (let slot = 0; slot < bag.size; slot++) {
    const stack = bag.getItem(slot);
    if (!stack) continue;
    if (isLent(stack)) found.lent.push(slot);
    else if (stack.typeId === PLAIN) found.plain += stack.amount;
    else if (ours(stack.typeId)) found.mine = true;
  }
  return found;
}
/** Der letzte freie Platz, möglichst nicht in der Leiste. */
function lay(bag) {
  if (!bag.emptySlotsCount) return false;
  let slot = bag.size - 1;
  while (bag.getItem(slot)) slot--;
  const stack = new ItemStack(PLAIN);
  stack.lockMode = ItemLockMode.slot;
  stack.keepOnDeath = true;
  stack.setLore([join("§7", t("handwerk.pfeil.geborgt"))]);
  bag.setItem(slot, stack);
  return true;
}
/** Legt ihm einen zurecht oder nimmt ihn wieder fort, je nachdem, was er in der Hand (`weapon`) und im Gepäck hat. */
function tend(player, weapon) {
  const own = quivers.get(player.id) ?? {}, now = look(player), free = creative(player);
  if (weapon === CROSSBOW && own.weapon === CROSSBOW) {                 // spannt er sie, steckt der Pfeil schon in ihr
    const loaded = own.placed && !now.lent.length ? "lent" : own.plain - now.plain === 1 ? "own" : undefined;
    if (loaded) Object.assign(own, { loaded, since: system.currentTick });
  }
  const need = !!weapon && !free && now.mine && !now.plain && !(weapon === CROSSBOW && own.loaded);
  for (const slot of now.lent.slice(need ? 1 : 0)) now.bag.setItem(slot);
  const placed = need && (now.lent.length > 0 || lay(now.bag));
  if (need && !placed && !own.told) actionbar(player, "§7", t("handwerk.pfeil.voll"));
  quivers.set(player.id, { weapon, slot: player.selectedSlotIndex, placed, plain: now.plain, loaded: own.loaded, since: own.since, told: need && !placed });
  if (!weapon && !own.loaded) quivers.delete(player.id);
}

every(4, () => {
  for (const player of everyone()) {
    if (!player.isValid || !alive(player)) continue;
    const id = gear(player)?.getEquipmentSlot("Mainhand"), held = id?.hasItem() ? id.typeId : undefined, weapon = WEAPONS.has(held) ? held : undefined, own = quivers.get(player.id);
    if (own?.due || !weapon && !own?.weapon && !own?.stale) continue;
    if (own && own.weapon === weapon && own.slot === player.selectedSlotIndex && !own.stale) continue;
    tend(player, weapon);
  }
}, "Geborgter Pfeil");
world.afterEvents.playerInventoryItemChange.subscribe(guard("Geborgter Pfeil", ({ player }) => {
  const own = quivers.get(player.id);
  if (own) own.stale = true;
}));
// Wer mit einem in der Tasche ging (oder dort starb), hat ihn beim Wiederkommen vielleicht noch: einmal nachsehen
world.afterEvents.playerSpawn.subscribe(({ player }) => void quivers.set(player.id, { ...quivers.get(player.id), stale: true }));
world.afterEvents.playerLeave.subscribe(({ playerId }) => quivers.delete(playerId));
// Eine gespannte Armbrust schießt, wenn man sie benutzt. Tut sie es nicht, war es eine andere: Dann ist auch keiner geladen
world.afterEvents.itemUse.subscribe(({ source, itemStack }) => {
  const own = itemStack?.typeId === CROSSBOW ? quivers.get(source?.id) : undefined;
  // (wer nach dem Spannen die Taste noch festhält, will nicht schießen)
  if (own?.loaded && system.currentTick - own.since > 15) later(4, () => {
    const still = quivers.get(source.id);
    if (still?.loaded === own.loaded) Object.assign(still, { loaded: undefined, stale: true });
  }, "Geborgter Pfeil");
});

/** Es fliegt einer von Minecrafts Pfeilen: Kam er vom geborgten? (Die Pfeile der Mod hat er inzwischen fortgelegt. Dann darf ihn niemand aufheben.) */
export function borrowed(player, bow) {
  const own = quivers.get(player.id);
  if (!own) return false;
  const was = bow.typeId === CROSSBOW ? own.loaded === "lent" : own.placed && !own.plain;
  Object.assign(own, { loaded: undefined, stale: true });
  return was;
}

export function settle(player, bow, back) {
  const own = quivers.get(player.id);
  if (bow.typeId === CROSSBOW) {
    const was = own?.loaded;
    if (own) Object.assign(own, { loaded: undefined, stale: true });
    // (weiß es niemand mehr – die Welt war dazwischen zu –, zählt, ob er überhaupt eigene hat)
    if (was === "own" || !was && own?.plain) back();
    return;
  }
  if (!own?.placed || own.plain) return void back();
  // Einen Tick später steht fest, ob es der geborgte war: Liegt er noch da, hat das Spiel einen genommen, den er eben erst aufhob. Bis dahin legt niemand einen neuen hin – sonst sähe es so
  // aus, als läge der alte noch da, und aus dem Borgen würde ein geschenkter Pfeil
  own.due = true;
  later(1, () => {
    const still = quivers.get(player.id);
    if (still) Object.assign(still, { due: false, stale: true });
    if (player.isValid && look(player).lent.length) back();
  }, "Geborgter Pfeil");
}
