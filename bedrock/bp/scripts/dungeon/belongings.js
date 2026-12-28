// Was jemand außer dem Gepäck noch bei sich hat: Schmuck, Umhang und die Rucksäcke mit ihrem Inhalt. Beute bleibt auch dort Beute – wer stirbt, verliert
// sie, wer lebend hinausgeht, dem gehört sie. (Was in Bündeln und Kisten im Rucksack liegt, verrät Bedrock den Scripts nicht.)
import { emit } from "../core/bus.js";
import { report } from "../core/time.js";
import { bagOf, finish, sessionOf, stampAt } from "../hero/backpack.js";
import { thaw } from "../hero/freeze.js";
import { KINDS, bring, current, inside, isPack, listOf, packId, stampOf, store, used, usedOf } from "../hero/pack_store.js";
import { refreshWorn, replace, worn } from "../hero/worn.js";
import { marked, unmark } from "./loot.js";

/** Alle gefüllten Rucksäcke, die er trägt: im Gepäck und auf dem Rücken. */
function* packsOf(player) {
  const bag = bagOf(player), back = worn(player)[0];
  for (let i = 0; i < bag.size; i++) if (isPack(bag.getItem(i))) yield bag.getItem(i);
  if (back?.own) yield thaw(back);
}
/** Geht den Inhalt jedes Rucksacks durch; `change(stack)` gibt den neuen Stapel zurück, `null`, wenn er fort ist, oder nichts, wenn er bleibt, wie er ist. */
function unpack(player, change) {
  // (steht einer offen da, erst zuklappen – sonst schriebe er später zurück, was er noch weiß)
  const open = sessionOf(player);
  if (open) finish(open);
  let any = false;
  for (const stack of packsOf(player)) {
    const id = packId(stack);
    if (!id || !usedOf(stack)) continue;
    let entity;
    try {
      entity = bring(id, stampOf(stack), KINDS[stack.typeId].entity, player.dimension, player.location);
      const bag = inside(entity);
      let touched = false;
      for (let i = 0; i < bag.size; i++) {
        const item = bag.getItem(i), after = item && change(item);
        if (after === undefined) continue;
        bag.setItem(i, after ?? undefined);
        touched = true;
      }
      if (touched && store(entity)) stampAt(player, id, current(id), used(entity), listOf(entity));
      any ||= touched;
    } catch (error) {
      report("Beute im Rucksack", error);
    } finally {
      if (entity?.isValid) entity.remove();
    }
  }
  return any;
}
/** Die Beute an ihm und in seinen Rucksäcken ist fort; `rests(stack)`: Grabesruhe bewahrt. */
export function purge(player, rests) {
  let any = unpack(player, stack => (marked(stack) && !rests(stack) ? null : undefined)), changed = false;
  const slots = worn(player);
  for (const [place, piece] of Object.entries(slots)) {
    const stack = thaw(piece);
    if (!marked(stack) || rests(stack)) continue;
    delete slots[place];
    changed = true;
  }
  if (changed) save(player);
  return any || changed;
}
/** Lebend hinaus: Sie gehört ihm. */
export function own(player) {
  let any = unpack(player, stack => (unmark(stack) ? stack : undefined));
  for (const [place, piece] of Object.entries(worn(player))) {
    if (!marked(thaw(piece))) continue;
    replace(player, place, stack => (unmark(stack), stack));
    any = true;
  }
  return any;
}
/** (nach `delete`: `replace` ist der Weg, der sichert) */
function save(player) {
  const [place] = Object.keys(worn(player));
  if (place !== undefined) replace(player, place, stack => stack);
  refreshWorn(player);
}
/** Dieser Stapel ist für immer fort – war es ein Rucksack, wird auch sein Inhalt vergessen. */
export const lost = stack => void (isPack(stack) && emit("pack_lost", { stack }));
