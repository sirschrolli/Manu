// Keine Boote im Urmeer (Java: urmeer/SinkingBoats): Boote, Truhenboote und Flöße lassen sich dort nicht zu Wasser lassen, und jedes, das doch da ist – aus
// älteren Spielständen, durch ein Gezeitentor oder aus einem Werfer –, geht unter. Drei Sekunden lang läuft es schaukelnd voll, dann wirft es alle ab, sinkt
// ein paar Blöcke tief und zerbricht. Was in seiner Truhe lag, treibt oben und verschwindet nicht von selbst.
import { ItemStack, world } from "@minecraft/server";
import { leave } from "../boss/core/keep.js";
import { kind } from "../core/kinds.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { fx, isPlayer, roll, snd } from "./lib.js";
import { SEAS } from "./sea.js";

const KINDS = ["minecraft:boat", "minecraft:chest_boat"], BOAT = /^minecraft:(\w+_)?(boat|raft)$/;
/** Das Boot kennt es schon: Über dem Strudel einer Blasensäule schaukelt es, wirft nach drei Sekunden alle ab und sinkt. */
const WHIRL = "minecraft:entered_bubble_column_down";
/** So viele Ticks läuft es voll, so lange sinkt es danach höchstens; so weit (Blöcke je Tick). */
export const FILLING = 60, SINKING = 50;
const STEP = 2, DEEPER = 0.12;

/** Boote, die gerade untergehen: Kennung -> { since: seit so vielen Ticks, y: auf dieser Höhe schwamm es } */
const sinking = new Map();
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => void sinking.delete(removedEntityId));

/** Ein Schritt des Untergangs. */
export function sink(boat) {
  const { id, dimension, location: { x, y, z } } = boat, ride = boat.getComponent("minecraft:rideable");
  let own = sinking.get(id);
  if (!own) {
    sinking.set(id, (own = { since: 0, y }));
    boat.triggerEvent(WHIRL);
    for (const rider of ride?.getRiders() ?? []) if (isPlayer(rider)) actionbar(rider, "§b", t("message.kingdomsatwar.urmeer_boat_sinks"));
  }
  const { since } = own, wet = boat.isInWater;
  own.since += STEP;
  if (wet && since % 4 === 0) fx(dimension, "BUBBLE_COLUMN_UP", { x, y: y + 0.2, z }, 6, 0.6, 0.02);
  if (since % 18 === 0) {
    snd(dimension, "FENCE_GATE_OPEN", boat.location, 0.9, roll(0.45, 0.2));
    if (wet) snd(dimension, "BUBBLE_COLUMN_WHIRLPOOL_INSIDE", boat.location, 0.6, 1.1);
  }
  if (since < FILLING) return;
  ride?.ejectRiders();
  if (!wet || since > FILLING && boat.isOnGround || since >= FILLING + SINKING) return void shatter(boat, own.y);
  boat.teleport({ x, y: y - DEEPER * STEP, z });
}

/** Es zerbricht; alles, was darin war, treibt auf der Höhe `surface`, auf der es schwamm. */
function shatter(boat, surface) {
  const { dimension, location: { x, y, z } } = boat, chest = boat.typeId === "minecraft:chest_boat", top = Math.max(y, surface) + 0.3;
  const afloat = boat.isInWater ? surface : undefined;
  const drift = stack => stack && leave(dimension, stack, { x: x + Math.random() - 0.5, y: top, z: z + Math.random() - 0.5 }, { lasting: true, afloat });
  const bag = chest ? boat.getComponent("minecraft:inventory")?.container : undefined;
  for (let slot = 0; slot < (bag?.size ?? 0); slot++) {
    const stack = bag.getItem(slot);
    if (!stack) continue;
    // (erst wenn es treibt, ist es aus der Truhe fort; geht das gerade nicht, zerbricht das Boot eben einen Augenblick später)
    if (!drift(stack)) return;
    bag.setItem(slot, undefined);
  }
  if (chest) drift(new ItemStack("minecraft:chest"));
  drift(new ItemStack("minecraft:stick", 3));
  fx(dimension, "BUBBLE_COLUMN_UP", { x, y: y + 0.4, z }, 30, 0.7, 0.05);
  snd(dimension, "WOOD_BREAK", boat.location, 1.3, 0.6);
  boat.remove();
}

kind(KINDS, { every: STEP, tick: boat => void (SEAS.has(boat.dimension.id) && sink(boat)) });

// ------------------------------------------------------------------------------------------- Niemand setzt dort eins aufs Wasser
/** Was sich auch mit einem Boot in der Hand bedienen lässt. */
const HANDY = /_door$|trapdoor$|fence_gate$|:lever$|_button$|_table$|_bed$|:bed$|:bell$|:lectern$|:loom$|:grindstone$|stonecutter|anvil$|:composter$|:cauldron$/;
const refuse = player => soon(() => player.isValid && actionbar(player, "§b", t("message.kingdomsatwar.urmeer_no_boats")), "Urmeer: Boot");
const forbidden = (player, stack) => BOAT.test(stack?.typeId ?? "") && SEAS.has(player.dimension.id);
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Urmeer: Boot", event => {
  const { player, block, itemStack } = event;
  if (!forbidden(player, itemStack) || !player.isSneaking && (HANDY.test(block.typeId) || block.getComponent("minecraft:inventory"))) return;
  event.cancel = true;
  if (event.isFirstEvent) refuse(player);
}));
world.beforeEvents.itemUse.subscribe(guard("Urmeer: Boot", event => {
  if (!forbidden(event.source, event.itemStack)) return;
  event.cancel = true;
  refuse(event.source);
}));
