// Ein Druck, eine Wirkung. Solange jemand die Benutzen-Taste hält, meldet das Spiel denselben Block alle vier, fünf Ticks noch einmal; und bis über einen Realm zu
// sehen ist, was der erste Druck getan hat, vergeht eine Viertelsekunde. Wer in dieser Zeit noch festhält, dem ginge die Tür auf und gleich wieder zu, der Kessel
// bekäme zwei Gerstenkörner statt einem, und hinter jedem Fenster käme dasselbe noch einmal. Darum tut ein Druck an jedem Block nur einmal etwas. Über mehrere Blöcke
// darf man mit gehaltener Taste weiterfahren (Beeren pflücken).
//
// Ob die Taste neu gedrückt oder nur gehalten ist, weiß allein `playerInteractWithBlock` (isFirstEvent), und das kommt vor dem Ereignis des Blocks. Ein Probenspieler
// löst es nicht aus: Für ihn ist jedes Mal ein neuer Druck – es sei denn, die Probe sagt etwas anderes (`press`).
import { system, world } from "@minecraft/server";

/** Liegt das vorige Mal länger zurück (Ticks), ist es ein neuer Druck, was das Gerät auch meldet. */
const PAUSE = 12;
/** Spieler -> { at: wann er sich zuletzt meldete, done: die Blöcke, an denen dieser Druck schon etwas getan hat } */
const presses = new Map();

/** Er benutzt einen Block; `first`: neu gedrückt (sonst hält er noch fest). */
export function press(player, first) {
  const now = system.currentTick, own = presses.get(player.id);
  if (own && first === false && now - own.at <= PAUSE) own.at = now;
  else presses.set(player.id, { at: now, done: new Set() });
}
world.beforeEvents.playerInteractWithBlock.subscribe(({ player, isFirstEvent }) => press(player, isFirstEvent));
world.afterEvents.playerLeave.subscribe(({ playerId }) => presses.delete(playerId));

/** Der Block, der für alle seine Teile steht (Tür, Banner, Marktstand). */
function whole(block) {
  try {
    return block.getParts()?.[0] ?? block;
  } catch {
    return block;
  }
}
/** Hat dieser Druck an diesem Block schon etwas getan? Das erste Mal nein, danach ja. */
export function again(player, block) {
  const own = presses.get(player.id);
  if (!own || system.currentTick - own.at > 2) return false;
  const { x, y, z } = whole(block), spot = `${x},${y},${z}`;
  if (own.done.has(spot)) return true;
  own.done.add(spot);
  return false;
}

// Auch den Gegenstand in der Hand meldet das Spiel bei gehaltener Taste alle vier, fünf Ticks noch einmal (`itemUse`), und dort steht nicht dabei, ob es der erste Druck war. Wo zweimal
// das Gegenteil von einmal ist – ein Ring tauscht sich an und gleich wieder ab –, fragt man hier nach.
const HELD = 8;                                                                // (über einen Realm kommt sie nicht ganz gleichmäßig an)
const uses = new Map();
world.afterEvents.itemUse.subscribe(({ source }) => {
  const now = system.currentTick, last = uses.get(source.id);
  uses.set(source.id, { at: now, held: !!last && now - last.at <= HELD });
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => uses.delete(playerId));
/** Ist das `itemUse`, das gerade gemeldet wird, nur die Taste, die er noch festhält? */
export const stillHeld = player => uses.get(player.id)?.held ?? false;

/** Solange er ein Fenster vor sich hat, kann er nichts antippen: Was dann noch ankommt, war schon unterwegs, als es aufging. (core/menu.js sagt, wer eines offen hat.) */
let open = () => false;
export const occupied = player => open(player);
export const windowsOf = fn => void (open = fn);
