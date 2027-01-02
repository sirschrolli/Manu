// Ein Druck, eine Wirkung. Solange jemand die Benutzen-Taste hält, meldet das Spiel denselben Block alle vier, fünf Ticks noch einmal; und bis über einen Realm zu
// sehen ist, was der erste Druck getan hat, vergeht eine Viertelsekunde. Wer in dieser Zeit noch festhält, dem ginge die Tür auf und gleich wieder zu, der Kessel
// bekäme zwei Gerstenkörner statt einem, und hinter jedem Fenster käme dasselbe noch einmal. Darum tut ein Druck an jedem Block nur einmal etwas. Über mehrere Blöcke
// darf man mit gehaltener Taste weiterfahren (Beeren pflücken).
//
// Ob die Taste neu gedrückt oder nur gehalten ist, weiß allein `playerInteractWithBlock` (isFirstEvent), und das kommt vor dem Ereignis des Blocks. Ein Probenspieler
// löst es nicht aus: Für ihn ist jedes Mal ein neuer Druck – es sei denn, die Probe sagt etwas anderes (`press`).
import { system, world } from "@minecraft/server";
import { ask } from "./bus.js";
import { mountBelow } from "./riding.js";
import { later } from "./time.js";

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

// ------------------------------------------------------------------------------------------- Der Gegenstand in der Hand
// Auch ihn meldet das Spiel bei gehaltener Taste alle vier, fünf Ticks noch einmal (`itemUse`), und dort steht nicht dabei, ob es der erste Druck war. Wo zweimal
// das Gegenteil von einmal ist – ein Ring tauscht sich an und gleich wieder ab –, fragt man hier nach.
const HELD = 8, SECOND = 20;                                                   // (über einen Realm kommt sie nicht ganz gleichmäßig an)
/** Spieler -> { at: wann er zuletzt etwas benutzte, held: mit gehaltener Taste, ours: das Spiel schwieg, wir haben es gesagt } */
const uses = new Map(), users = [];
/** Ist das `itemUse`, das gerade gemeldet wird, nur die Taste, die er noch festhält? */
export const stillHeld = player => uses.get(player.id)?.held ?? false;
/** Jemand benutzt, was er in der Hand hält: `({ source, itemStack }) => …` wie bei `world.afterEvents.itemUse`, nur auch dann, wenn sein Fadenkreuz dabei auf einem Wesen liegt
 *  (schwieg das Spiel, steht es als `target` dabei). */
export const onUse = fn => void users.push(fn);
function tell(event, held) {
  uses.set(event.source.id, { at: system.currentTick, held, ours: !!event.target });
  for (const fn of users) fn(event);
}
/** Das Spiel meldet den Gegenstand in seiner Hand als benutzt. (Proben rufen es selbst: Ein Probenspieler meldet sich höchstens alle zehn Ticks, nie so dicht wie eine gehaltene Taste.) */
export function reports(event) {
  const now = system.currentTick, last = uses.get(event.source.id);
  if (!deaf(event.source)) tell(event, !!last && now - last.at <= HELD);
}
world.afterEvents.itemUse.subscribe(reports);

// Liegt das Fadenkreuz auf einem Wesen, fragt das Spiel zuerst das Wesen; erst wenn es nichts damit anfängt, gilt der Klick dem Gegenstand – in Java wie hier. Zweierlei geht dabei schief:
// Hat der Gegenstand einen Knopf fürs Handy (`minecraft:interact_button`), meldet das Spiel ihn dann seit 26.20 überhaupt nicht mehr, auch nicht mit Maus und Tasten. Im Nahkampf liegt das
// Fadenkreuz aber immer auf dem Gegner: Da ging keine Kunst los, kein Zauber, kein Wurftrank. Waffen haben darum keinen Knopf mehr (tools/kaw/items.py); für alles andere, und falls das Spiel
// auch sonst schweigt, sagen wir es selbst (`passes`).
// Und nimmt ihm einer von uns den Klick ab – der Soldat bleibt stehen, der Händler macht auf –, weiß das Gerät davon nichts und benutzt den Gegenstand obendrein: Der Stab schösse auf den
// eigenen Mann. Dann bleibt er still (`deaf`).
/** Spieler -> { at: wann er zuletzt ein Wesen antippte, acted: wann das zuletzt zählte, held, taken: Das Wesen (oder einer von uns) hat geantwortet } */
const touches = new Map();
/** Spieler -> wann das Spiel zuletzt selbst sagte, dass er etwas benutzt (auch wenn es ihm gleich darauf jemand verbietet) */
const heard = new Map();
world.beforeEvents.itemUse.subscribe(({ source }) => void heard.set(source.id, system.currentTick));

const inHand = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
/** Er tippt ein Wesen an. Solange niemand etwas anderes sagt, gilt es diesem: Bricht einer das Ereignis ab, erfahren es die Späteren womöglich nicht. */
export function aims(player) {
  const now = system.currentTick, last = touches.get(player.id), held = !!last && now - last.at <= HELD;
  touches.set(player.id, { at: now, acted: held && now - last.acted < SECOND ? last.acted : now, held, taken: true, rode: mountBelow(player)?.id });
}
/** Keiner von uns nahm ihm den Klick ab. Antwortet auch das Wesen nicht (`replies`) und meldet das Spiel den Gegenstand nicht, sagen wir es: einmal je Druck, mit gehaltener Taste nach einer Sekunde wieder. */
export function passes(player, stack, target) {
  const own = touches.get(player.id);
  own.taken = false;
  if (!stack || own.acted !== own.at) return;
  later(2, () => {
    if (own.taken || !player.isValid || heard.get(player.id) >= own.at || mountBelow(player)?.id !== own.rode) return;
    const hand = inHand(player);
    if (hand?.typeId !== stack.typeId || hand.getComponent("minecraft:cooldown")?.getCooldownTicksRemaining(player) > 0 || ask("no_use", { player, stack: hand }, false)) return;
    tell({ source: player, itemStack: hand, target }, own.held);
  }, "Benutzen vor einem Wesen");
}
/** Das Wesen hat geantwortet: Er sitzt auf, handelt, füttert, öffnet seinen Rucksack oder die Truhe des Esels. */
export function replies(player) {
  const own = touches.get(player.id);
  if (own) own.taken = true;
}
/** Gilt der Klick, den das Spiel gerade meldet, gar nicht dem Gegenstand? Ein Wesen hat ihn für sich genommen, oder er kam eben schon auf unserem Weg an. */
export function deaf(player) {
  const now = system.currentTick, touched = touches.get(player.id), last = uses.get(player.id);
  return !!touched?.taken && now - touched.at <= 2 || !!last?.ours && now - last.at < 4;
}
world.beforeEvents.playerInteractWithEntity.subscribe(({ player }) => aims(player));
world.afterEvents.playerInteractWithEntity.subscribe(({ player }) => replies(player));
// (ein Fach, das aufgeht, ist auch eine Antwort – sonst käme hinter dem Rucksack noch die Chronik auf, die er dabei in der Hand hält)
world.afterEvents.entityContainerOpened.subscribe(({ openSource }) => openSource.entity && replies(openSource.entity));

// ------------------------------------------------------------------------------------------- Ein Gegenstand an einem Block
/** Spieler -> { at, spot, ours } wie oben; Spieler -> wann er zuletzt auf einen Block klickte */
const told = new Map(), clicked = new Map(), tappers = [];
/** Jemand benutzt einen Gegenstand an einem Block: `({ source, itemStack, block, blockFace }) => …` wie bei `world.afterEvents.itemStartUseOn`. Das kommt nach Microsofts Beschreibung aber nur, wenn das
 *  Spiel selbst etwas damit anzufangen wusste, und nie bei Axt und Hacke. Schweigt es, sagen wir es (`ours`), einmal je Druck. */
export const onTap = fn => void tappers.push(fn);
/** Klickte er eben auf einen Block? */
export const onBlock = player => system.currentTick - (clicked.get(player.id) ?? -10) < 2;
const spotOf = ({ dimension, x, y, z }) => `${dimension.id} ${x},${y},${z}`;
function say(event) {
  told.set(event.source.id, { at: system.currentTick, spot: spotOf(event.block), ours: !!event.ours });
  for (const fn of tappers) fn(event);
}
world.afterEvents.itemStartUseOn.subscribe(event => {
  const last = told.get(event.source.id);
  if (!(last?.ours && system.currentTick - last.at < 4 && last.spot === spotOf(event.block))) say(event);
});
/** Er klickt auf einen Block, und keiner von uns nahm es ihm ab; `first`: neu gedrückt. */
export function taps(player, stack, block, face, first) {
  const at = system.currentTick;
  clicked.set(player.id, at);
  if (!stack || !first) return;
  later(1, () => {
    if (!player.isValid || !block.isValid || told.get(player.id)?.at >= at) return;
    const hand = inHand(player);
    if (hand?.typeId === stack.typeId) say({ source: player, itemStack: hand, block, blockFace: face, ours: true });
  }, "Benutzen an einem Block");
}

// (ganz zuletzt angemeldet, nach allen Themen: Was bis hierher niemand abbrach, nahm ihm keiner ab)
world.afterEvents.worldLoad.subscribe(() => {
  world.beforeEvents.playerInteractWithEntity.subscribe(event => {
    if (!event.cancel) passes(event.player, event.itemStack, event.target);
  });
  world.beforeEvents.playerInteractWithBlock.subscribe(event => {
    if (!event.cancel) taps(event.player, event.itemStack, event.block, event.blockFace, event.isFirstEvent);
  });
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  for (const map of [uses, touches, heard, told, clicked]) map.delete(playerId);
});

/** Solange er ein Fenster vor sich hat, kann er nichts antippen: Was dann noch ankommt, war schon unterwegs, als es aufging. (core/menu.js sagt, wer eines offen hat.) */
let open = () => false;
export const occupied = player => open(player);
export const windowsOf = fn => void (open = fn);
