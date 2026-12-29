// Flüche und Segen, die an den Truhen hängen: Truhenmonster und Schatztruhen, hungrige Truhen, Blutpreis, mageres Erbe, Gier, neidische Truhen, wer sie
// überhaupt öffnen darf – dazu Fässer, die beißen, vertauschte Hebel, verfluchtes Gold und Katzengold.
import { ItemStack, system, world } from "@minecraft/server";
import { stash } from "../../core/coins.js";
import { culprit, hurt } from "../../core/combat.js";
import { luck } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { guard, later } from "../../core/time.js";
import { rise as wake, stow } from "../../companions/beasts/mimic.js";
import { on } from "../../core/bus.js";
import { consume } from "../../gear/lib.js";
import { bane, visitOf } from "../banes.js";
import { DungeonBane } from "../generated/bane.js";
import { floorMod } from "../java.js";
import { add, bless, contents, fill, lucky, marked, tableAt } from "../loot.js";
import { onClaim, slotsOf } from "../passage.js";
import { dungeonOf, plays } from "../record.js";
import { TAG } from "../tags.js";
import { trapHurt } from "../traps.js";
import { hint, say } from "../words.js";
import { isFood } from "./body.js";
import { roleOf } from "./roles.js";
import { pull } from "./place.js";

const CHEST = "minecraft:chest", BARREL = "minecraft:barrel", LEVER = "minecraft:lever";
/** Was eine Truhe schon erlebt hat (gemerkt beim Dungeon, je Ort). */
const OPENED = 1, FED = 2, PAID = 4, BITTEN = 8, RICH = 16;
const key = ({ x, y, z }) => `${x} ${y} ${z}`;
const state = (dungeon, at) => dungeon.data.chests?.[key(at)] ?? 0;
function note(dungeon, at, bit) {
  (dungeon.data.chests ??= {})[key(at)] = state(dungeon, at) | bit;
  dungeon.save();
}
/** Jede dritte Truhe (nach ihrem Ort) ist ein Truhenmonster – oder, beim Truhenjäger, eine Schatztruhe. */
export const mimic = ({ x, y, z }) => floorMod(x * 7 + y * 13 + z * 31, 3) === 0;
/** Davon jede zweite, also jede sechste Truhe, ist auch in Dungeons ohne den Fluch eine Mimik (von Java 1.1 bis 1.1.5 jede vierte, also jede zwölfte). */
export const stray = at => mimic(at) && floorMod(at.x * 11 + at.y * 5 + at.z * 17, 2) === 0;
const over = at => ({ x: at.x + 0.5, y: at.y + 0.9, z: at.z + 0.5 });

/** Ein Biss: Schaden und ein Stoß zurück. */
function bite(player, at, message, weak) {
  sound(player.dimension, "EVOKER_FANGS_ATTACK", over(at), { pitch: 0.9 });
  particle(player.dimension, "crit", over(at), { count: 12, spread: 0.3, speed: 0.2 });
  trapHurt(player, weak ? 2 : 4, "entityAttack");
  const { x, z } = player.location, dx = x - at.x - 0.5, dz = z - at.z - 0.5, far = Math.hypot(dx, dz) || 1;
  player.applyKnockback({ x: dx / far, z: dz / far }, 0.3);
  hint(player, "§4", message);
}

/** Mimiken, die einmal Truhen waren: Ihre Beute würfeln sie, wenn sie fallen – mit dem Glück dessen, der sie besiegt (companions/beasts/mimic.js weckt sie). */
const BELLY = "kaw:dungeon_truhe";
function rise(dungeon, block, player, room) {
  const at = block.location, facing = { south: 0, west: 90, north: 180, east: -90 }[block.permutation.getState("minecraft:cardinal_direction")] ?? 0;
  block.getComponent("minecraft:inventory")?.container.clearAll();
  block.setType("minecraft:air");
  particle(dungeon.dimension, "crit", over(at), { count: 12, spread: 0.3, speed: 0.2 });
  const beast = wake(dungeon.dimension, at, { yaw: facing, victim: player });
  beast.setDynamicProperty(BELLY, JSON.stringify({ kind: tableAt(dungeon, room, at), floor: room?.floor ?? 0 }));
}
/** Was sie verschluckt hat (nichts: Sie war keine Truhe aus einem Dungeon). `one`: wessen Glück dabei hilft. */
function swallowed(mimic, one) {
  const text = mimic.getDynamicProperty(BELLY), dungeon = text && dungeonOf(mimic);
  if (!dungeon) return [];
  const { kind, floor } = JSON.parse(text), { dimension, location: { x, y, z } } = mimic;
  return contents(dungeon, kind, floor, one ? luck(one) : 0, one && lucky(one, dimension, { x: x - 0.5, y, z: z - 0.5 }));
}
world.afterEvents.entityDie.subscribe(guard("Truhenmonster fällt", ({ deadEntity: dead, damageSource }) => {
  if (dead.typeId !== "kingdomsatwar:mimic" || !dead.isValid) return;
  const killer = culprit(damageSource);
  for (const stack of swallowed(dead, killer?.typeId === "minecraft:player" && killer.isValid ? killer : undefined)) dead.dimension.spawnItem(stack, dead.location);
}));
on("mimic_tamed", ({ mimic, player }) => {
  const stacks = swallowed(mimic, player);
  mimic.setDynamicProperty(BELLY, undefined);
  if (stacks.length) later(2, () => stow(mimic, stacks), "Beute des Truhenmonsters");
});

/**
 * Jemand will eine Truhe öffnen. Gibt true zurück, wenn sie zubleibt. (Im echten Spiel fragt das Ereignis unten, bevor sie aufgeht; Proben rufen es
 * selbst.) `act`: was sich in der Welt ändert, geschieht einen Augenblick später.
 */
export function open(player, block, stack, act = fn => system.run(fn)) {
  const dungeon = dungeonOf(player), visit = visitOf(player);
  if (!dungeon || !visit || !plays(player)) return false;
  const { weak } = visit, at = { ...block.location }, { dimension } = dungeon, has = name => dungeon.has(DungeonBane[name]), was = state(dungeon, at), first = !(was & OPENED), room = dungeon.roomAt(over(at)), { party } = dungeon;
  const stay = fn => (act(fn), true);
  if (party.length > 1) {
    for (const role of ["THE_CHOSEN", "PACK_MULE"]) {
      const one = has(role) && roleOf(dungeon, role, room?.floor ?? 0);
      if (one && one.id !== player.id) return stay(() => hint(player, "§6", `${role.toLowerCase()}_only`, one.name));
    }
  }
  if (!first) {
    if (has("LOOT_FOR_ALL") && !(dungeon.data.shares?.[key(at)] ?? []).includes(player.id)) act(() => share(dungeon, dimension.getBlock(at), player, room));
    return false;
  }
  if (has("HUNGRY_CHESTS") && !(was & FED)) {
    if (!isFood(stack)) return stay(() => {
      sound(dimension, "HOGLIN_ANGRY", over(at), { volume: 0.7, pitch: 0.6 });
      hint(player, "§6", "hungry_chest");
    });
    note(dungeon, at, FED);
    act(() => {
      consume(player);
      sound(dimension, "GENERIC_EAT", over(at), { pitch: 0.6 });
      hint(player, "§6", "hungry_chest_fed");
    });
  }
  if (has("BLOOD_PRICE") && !(was & PAID)) {
    const price = weak ? 1 : 2;
    if (player.getComponent("minecraft:health").currentValue <= price + 0.5) return stay(() => hint(player, "§4", "blood_price_weak"));
    note(dungeon, at, PAID);
    act(() => {
      hurt(player, price, undefined, "magic");
      particle(dimension, "damage_indicator", over(at), { count: 6, spread: 0.2 });
      hint(player, "§4", "blood_price");
    });
  }
  // (was ein Gewölbeschlüssel geöffnet hat, bleibt, wie es ist: weder Truhenmonster noch Schatztruhe)
  const vault = tableAt(dungeon, room, at) === "dungeon_locked", rich = has("MIMIC_HUNTER") && mimic(at) && !vault;
  if (!vault && !(was & BITTEN) && (has("MIMICS") ? mimic(at) : !has("MIMIC_HUNTER") && stray(at))) {
    note(dungeon, at, BITTEN | OPENED);
    return stay(() => rise(dungeon, dimension.getBlock(at), player, room));
  }
  note(dungeon, at, OPENED | (rich ? RICH : 0));
  act(() => {
    const container = dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container;
    if (!container) return;
    const kind = tableAt(dungeon, room, at), floor = room?.floor ?? 0, power = luck(player), tell = lucky(player, dimension, at);
    bless(dungeon, kind, floor, container, power, tell);
    if (rich) {
      fill(container, contents(dungeon, kind, floor, power, tell));
      particle(dimension, "end_rod", over(at), { count: 16, spread: 0.3, speed: 0.05 });
      sound(dimension, "AMETHYST_BLOCK_CHIME", over(at), { volume: 1.2, pitch: 1.2 });
      hint(player, "§6", "treasure_chest");
    }
    if (has("GREED")) greed(dungeon, player);
    if (has("MEAGER_INHERITANCE")) halve(container, weak);
    if (has("ENVIOUS_CHESTS")) envy(player, party);
    if (has("LOOT_FOR_ALL")) (dungeon.data.shares ??= {})[key(at)] = [player.id];
  });
  return false;
}
/** Nimmt einer Truhe die Hälfte ihrer Stapel (mit dem Talisman ein Viertel). */
export function halve(container, weak) {
  const full = Array.from({ length: container.size }, (_, i) => i).filter(i => container.getItem(i));
  for (let gone = Math.floor(full.length / (weak ? 4 : 2)); gone > 0; gone--) container.setItem(full.splice(Math.floor(Math.random() * full.length), 1)[0], undefined);
}
/** Beute für jeden: Wer sie als Nächster zum ersten Mal öffnet, findet darin noch einmal so viel – seinen Teil. (Bedrock kennt keine Truhe, die für jeden anders ist.) */
function share(dungeon, block, player, room) {
  const container = block?.getComponent("minecraft:inventory")?.container;
  if (!container) return;
  ((dungeon.data.shares ??= {})[key(block.location)] ??= []).push(player.id);
  dungeon.save();
  // (was der Vorige liegen ließ, bleibt; der Anteil rückt dazu, damit nichts davon verloren geht)
  add(container, contents(dungeon, tableAt(dungeon, room, block.location), room?.floor ?? 0, luck(player), lucky(player, dungeon.dimension, block.location)));
}
/** Gier: Mit jeder Truhe werden die Gegner stärker, ab der zweiten auch schneller. */
function greed(dungeon, player) {
  for (const foe of dungeon.dimension.getEntities({ location: player.location, maxDistance: 160, tags: [TAG.mob] })) {
    const level = Math.min(3, (foe.getEffect("strength")?.amplifier ?? -1) + 1);
    foe.addEffect("strength", 2e7, { amplifier: level, showParticles: false });
    if (level) foe.addEffect("speed", 2e7, { showParticles: false });
  }
  dungeon.data.greed = Math.min(4, (dungeon.data.greed ?? 0) + 1);
  hint(player, "§4", "greed");
  sound(dungeon.dimension, "WITHER_AMBIENT", player.location, { volume: 0.4, pitch: 0.7 });
}
const ENVY = [["slowness", 200, 1], ["weakness", 200, 0], ["mining_fatigue", 300, 1], ["blindness", 60, 0], ["hunger", 200, 1], ["nausea", 120, 0]];
function envy(player, party) {
  for (const mate of party) {
    if (mate.id === player.id || !mate.isValid) continue;
    const [id, ticks, amplifier] = ENVY[Math.floor(Math.random() * ENVY.length)];
    mate.addEffect(id, ticks, { amplifier });
    particle(mate.dimension, "angry_villager", { ...mate.location, y: mate.location.y + 2 }, { count: 4, spread: 0.3 });
    hint(mate, "§2", "envious_chests", player.name);
  }
}
/** Ein Fass, das beißt (jedes dritte, einmal). */
export function tapBarrel(player, block, act = fn => system.run(fn)) {
  const dungeon = dungeonOf(player), at = { ...block.location };
  if (!dungeon?.has(DungeonBane.LIVING_BARRELS) || !plays(player) || !mimic(at) || state(dungeon, at) & BITTEN) return false;
  note(dungeon, at, BITTEN);
  act(() => bite(player, at, "living_barrel", visitOf(player)?.weak));
  return true;
}
const LOCKS = /_door$|trapdoor$|fence_gate$|^minecraft:lever$|_button$/;
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Dungeontruhe", event => {
  const { player, block, itemStack, isFirstEvent } = event;
  if (event.cancel || !visitOf(player)) return;
  const { typeId } = block;
  if (typeId === CHEST) {
    if (open(player, block, itemStack, isFirstEvent ? undefined : () => undefined)) event.cancel = true;
  } else if (typeId === BARREL) {
    if (isFirstEvent && tapBarrel(player, block)) event.cancel = true;
  } else if (LOCKS.test(typeId)) {
    const dungeon = dungeonOf(player), bearer = dungeon?.has(DungeonBane.KEY_BEARER) && dungeon.party.length > 1 && roleOf(dungeon, "KEY_BEARER");
    if (bearer && bearer.id !== player.id) {
      event.cancel = true;
      if (isFirstEvent) system.run(() => hint(player, "§6", "key_bearer_only", bearer.name));
    } else if (typeId === LEVER && isFirstEvent && dungeon?.has(DungeonBane.SWAPPED_LEVERS)) {
      const at = { ...block.location };
      event.cancel = true;
      system.run(guard("Vertauschte Hebel", () => {
        const lever = dungeon.dimension.getBlock(at);
        lever?.setPermutation(lever.permutation.withState("open_bit", !lever.permutation.getState("open_bit")));
        sound(dungeon.dimension, "LEVER_CLICK", at, { volume: 0.5 });
        pull(player, dungeon, at);
      }));
    }
  }
}));
// Ein Topf, der zerbricht (ein Pfeil, ein Hieb), beißt manchen
world.afterEvents.projectileHitBlock.subscribe(guard("Lebendige Töpfe", event => {
  const player = event.source, block = event.getBlockHit()?.block;
  if (player?.typeId !== "minecraft:player" || block?.typeId !== "minecraft:decorated_pot") return;
  const dungeon = dungeonOf(player);
  if (dungeon?.has(DungeonBane.LIVING_BARRELS) && plays(player) && mimic(block.location)) bite(player, block.location, "living_pot", visitOf(player)?.weak);
}));

// ------------------------------------------------------------------------------------------------ Gold
const isGold = stack => stack.typeId.slice(stack.typeId.indexOf(":") + 1).includes("gold");
/** Verfluchtes Gold: Wer welches aus den Truhen trägt, den brennt es einmal je Minute. */
export function burn(player, weak) {
  if (![...slotsOf(player)].some(slot => slot.hasItem() && isGold(slot) && marked(slot))) return false;
  hurt(player, weak ? 1 : 2, undefined, "magic");
  particle(player.dimension, "flame", { ...player.location, y: player.location.y + 1 }, { count: 10, spread: 0.3, speed: 0.02 });
  hint(player, "§6", "cursed_gold");
  return true;
}
bane("CURSED_GOLD", { tick(visit) {
  const { memo, player, weak } = visit, now = system.currentTick;
  memo.burns ??= now + 1200;
  if (now < memo.burns) return;
  memo.burns = now + 1200;
  burn(player, weak);
} });
/** Katzengold: Auf dem Heimweg zeigt sich, dass die Hälfte der Goldbarren aus den Truhen Kupfer war. */
onClaim((player, dungeon) => {
  if (!dungeon?.has(DungeonBane.FOOLS_GOLD) || !plays(player)) return;
  let copper = 0;
  for (const slot of slotsOf(player)) {
    if (!slot.hasItem() || slot.typeId !== "minecraft:gold_ingot" || !marked(slot)) continue;
    const fake = Math.floor(slot.amount / 2) + (slot.amount % 2 && Math.random() < 0.5 ? 1 : 0);
    copper += fake;
    if (fake >= slot.amount) slot.setItem(undefined);
    else slot.amount -= fake;
  }
  if (!copper) return;
  const rest = stash(player.getComponent("minecraft:inventory").container, new ItemStack("minecraft:copper_ingot", Math.min(64, copper)));
  if (rest) player.dimension.spawnItem(rest, player.location);
  say(player, "§6", "fools_gold", copper);
});

