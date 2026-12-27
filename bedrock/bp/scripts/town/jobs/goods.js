// Was Leute sammeln und wohin sie es bringen: Tagsüber kommt es in die Truhe der Werkstatt, abends trägt jeder alles ins Lager der Siedlung – und
// zwischendurch, was dort dringend fehlt oder nicht mehr in die Truhe passt. Die Tasche steht im Eintrag des Bürgers (`me.bag`) und geht nie verloren.
import { system } from "@minecraft/server";
import { sound } from "../../core/fx.js";
import { face, stroll } from "../../core/mind.js";
import { standNear } from "../../core/walk.js";
import { gesture, hold, workUntil } from "../citizens.js";
import { reach } from "../doorsteps.js";
import { P, clock, save, today, workplaceOf } from "../state.js";
import { MANY, brought, chests, containerAt, hasRoom, houseChest, nearestChest, nutrition, store as putAway, storeAll } from "../storage.js";

const EVENING = 900;

/** So viele Ticks dauert eine Arbeit bei seinem Tempo. */
export const ticks = (body, n) => Math.max(1, Math.round(n / (body.pace ?? 1)));

export const bagCount = me => Object.values(me.bag ?? {}).reduce((sum, n) => sum + n, 0);
export const has = (me, id) => me.bag?.[id] ?? 0;
export function carry(me, id, n = 1) {
  if (n <= 0 || id === "minecraft:air") return;
  (me.bag ??= {})[id] = has(me, id) + n;
  save();
}
export function spend(me, id, n = 1) {
  const left = has(me, id) - n;
  if (left > 0) me.bag[id] = left;
  else if (me.bag) delete me.bag[id];
  save();
}
/** Ist daran etwas Besonderes (verzaubert, benannt, beschädigt, gefüllt)? In der Tasche steht nur, was es ist und wie viel davon: Mehr bliebe nicht übrig. */
const special = stack => stack.maxAmount < 2 || !stack.isStackableWith(new ItemStack(stack.typeId));
/** Beute eines Blocks (Stapel) in die Tasche. */
export const gatherAll = (me, stacks) => (stacks ?? []).forEach(stack => carry(me, stack.typeId, stack.amount));

/** Geht an eine Truhe und greift hinein. */
export function* toChest(body, at) {
  const { entity } = body, { dimension } = entity, stand = standNear(dimension, at, { from: 1, to: 2, up: 1, down: 2 });
  yield* reach(body, stand ?? { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { reach: stand ? 1 : 2.4, patience: 1200 });
  face(entity, { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  gesture(entity, "work");
  sound(dimension, "random.chestopen", at, { volume: 0.4 });
  yield 12;
}

/** Leert die Tasche in die Truhe der Werkstatt; was nicht passt, kommt gleich ins Lager. */
export function* deliver(body) {
  const { me, town, entity } = body, work = workplaceOf(town, me), chest = work && houseChest(town, work);
  if (chest) {
    yield* toChest(body, chest);
    const box = containerAt(entity.dimension, chest);
    for (const [id, n] of Object.entries(me.bag ?? {})) if (box) spend(me, id, n - put(box, id, n));
  }
  body.overflow = bagCount(me) > 0;
  if (body.overflow) body.looked = 0;
}
import { ItemStack } from "@minecraft/server";
/** Legt `n` Stück in einen Behälter und gibt zurück, wie viele nicht hineinpassen. */
export function put(box, id, n) {
  let left = n, turns = 0;
  while (left > 0 && ++turns <= MANY) {
    let stack;
    try {
      stack = new ItemStack(id);
    } catch {
      return 0;
    }
    stack.amount = Math.min(left, stack.maxAmount);
    if (!(stack.amount > 0)) return 0;                                    // Luft
    const wanted = stack.amount, rest = box.addItem(stack);
    left -= wanted - (rest?.amount ?? 0);
    if (rest) return left;
  }
  return 0;
}

/**
 * Bringt Waren ins Lager, wenn es Zeit ist: abends alles, tagsüber nur, was dort fehlt (`need(town)`: so viele Einheiten sind einen Weg wert;
 * `helps(id)`: Einheiten je Stück). `true`, wenn er unterwegs war – dann fragt die Aufgabe neu, was zu tun ist.
 */
export function* haul(body, need = () => 0, helps = () => 0) {
  const { me, town, entity } = body, now = system.currentTick, due = clock() >= workUntil(me) - EVENING && me.delivered !== today();
  if (body.stuffed) {
    const first = Object.keys(me.bag ?? {})[0], work = workplaceOf(town, me), own = work && houseChest(town, work);
    if (own && containerAt(entity.dimension, own)?.emptySlotsCount) {     // jemand hat seine Truhe geleert
      body.stuffed = false;
      body.idle = undefined;
      return false;
    }
    if (first && !hasRoom(town, first)) {
      body.idle = "full";
      hold(body, undefined);
      yield* stroll(body, entity.location, 3, { pauses: [160, 240] });
      return true;
    }
    body.stuffed = false;
    body.idle = undefined;
  }
  if (!due) {
    if ((body.looked ?? 0) > now) return false;
    body.looked = now + 200;
    if (!body.overflow && !urgent(body, need(town), helps)) return false;
  }
  if (!chests(town).length) {
    if (due) me.delivered = today();
    return false;
  }
  hold(body, undefined);
  const work = workplaceOf(town, me), chest = work && !body.overflow && houseChest(town, work);
  if (chest) {
    yield* toChest(body, chest);
    const box = containerAt(entity.dimension, chest);
    for (let i = 0; box && i < box.size; i++) {
      const slot = box.getSlot(i);
      if (!slot.hasItem() || !due && helps(slot.typeId) <= 0) continue;
      if (special(slot.getItem())) {
        if (due) slot.setItem(putAway(town, slot.getItem(), chest, chest));      // (das kommt, wie es ist, ins Lager; was dort nicht hineinpasst, bleibt liegen)
        continue;
      }
      carry(me, slot.typeId, slot.amount);
      slot.setItem(undefined);
    }
  }
  if (bagCount(me)) {
    const store = nearestChest(town, entity.location);
    if (store) {
      yield* toChest(body, store);
      const before = Object.entries(me.bag), left = storeAll(town, before, store), eaten = before.reduce((sum, [id, n]) => sum + nutrition(id) * (n - (left.find(([other]) => other === id)?.[1] ?? 0)), 0);
      me.bag = Object.fromEntries(left);
      if (eaten) brought(town, eaten);
    }
  }
  if (due) me.delivered = today();
  body.stuffed = bagCount(me) > 0;
  body.overflow = false;
  body.looked = now + (body.stuffed ? 200 : 600);
  if (!bagCount(me)) delete me.bag;
  save();
  return true;
}

function urgent(body, enough, helps) {
  if (enough <= 0) return false;
  const { me, town, entity } = body, work = workplaceOf(town, me), chest = work && houseChest(town, work), box = chest && containerAt(entity.dimension, chest);
  let units = Object.entries(me.bag ?? {}).reduce((sum, [id, n]) => sum + helps(id) * n, 0);
  for (let i = 0; box && i < box.size && units < enough; i++) {
    const slot = box.getSlot(i);
    if (slot.hasItem() && helps(slot.typeId) > 0 && !special(slot.getItem())) units += helps(slot.typeId) * slot.amount;
  }
  return units >= enough;
}

/** Kurz vor Feierabend fängt niemand mehr etwas Neues an. */
export const closing = (me, before = 500) => clock() > workUntil(me) - before;

/** Hat er keine Werkstatt, steht er beim Banner herum (der Rat sagt, was fehlt). */
export function* jobless(body) {
  body.idle = "no_workplace";
  hold(body, undefined);
  yield* stroll(body, P(body.town.banner), 7);
}
