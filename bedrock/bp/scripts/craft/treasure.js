// Der erste Griff in eine Truhe (Java: loot/LeanLootModifier, LuckLoot): Was sich ihre Tabelle von Minecraft borgt, wird jetzt ausgewürfelt (borrowed.js). Dann
// wirkt das Glück dessen, der sie öffnet – das Talent, der Ring, der Trank – dreifach: Die Stapel sind größer (Truhen sind sonst karg), mitunter greift er ein
// zweites Mal hinein, und mitunter liegt ein Glücksfund obendrauf.
//
// Woran man so eine Truhe erkennt: Das Spiel füllt sie erst beim Öffnen. War sie eben noch leer und liegt einen Augenblick später etwas darin, war das der
// erste Griff. Eine Truhe des Spielers bleibt dabei leer – außer ein Trichter speist sie, darum zählen solche nicht. Ein Zettel für geborgte Beute dagegen liegt
// nur in Truhen, die noch niemand geöffnet hat. Was schon einmal offen war, bleibt also, wie es ist.
import { BlockVolume, world } from "@minecraft/server";
import { luck } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { placeAt, worldOf } from "../world/places.js";
import { borrow, draw, lean, share, thin } from "./borrowed.js";
import { noteOn } from "./stamps.js";

const CHEST = /^minecraft:(?:barrel|(?:trapped_|(?:waxed_)?(?:exposed_|weathered_|oxidized_)?copper_)?chest)$/;
/** Was man für den Fortgang braucht, vermehrt auch das Glück nicht. */
const NEEDED = /heart_of_the_sea|upgrade_smithing_template|trial_key|dragon_compass|(?:heart|mana)_crystal$|riddle_map|treasure_map|map_treasure|filled_map|_spell_tablet$|vault_key|return_scroll/;

export { share };
/** Aussicht auf einen zweiten Griff und auf einen Glücksfund. */
export const secondRoll = luck => Math.min(0.5, Math.max(0, luck) * 0.05);
export const luckyFind = luck => Math.min(0.3, Math.max(0, luck) * 0.03);

const boxOf = block => block?.getComponent("minecraft:inventory")?.container;
/** Eine Truhe, in der (noch) nichts liegt und in die auch kein Trichter etwas trägt. */
export function untouched(block) {
  const box = CHEST.test(block.typeId) ? boxOf(block) : undefined;
  return !!box && box.emptySlotsCount === box.size && ![block.above(), block.north(), block.south(), block.west(), block.east()].some(b => b?.typeId === "minecraft:hopper");
}

/** Legt Stücke an zufällige freie Plätze; wahr, wenn etwas hineinpasste. */
function add(box, stacks) {
  const free = Array.from({ length: box.size }, (_, i) => i).filter(i => !box.getItem(i));
  let placed = false;
  for (const stack of stacks) {
    if (!free.length) break;
    box.setItem(free.splice(Math.floor(Math.random() * free.length), 1)[0], stack);
    placed = true;
  }
  return placed;
}
/** Nimmt heraus, was `which(stapel)` nennt, und gibt es zurück. */
function take(box, which) {
  const out = [];
  for (let i = 0; i < box.size; i++) {
    const stack = box.getItem(i), found = stack && which(stack);
    if (!found) continue;
    out.push(found);
    box.setItem(i);
  }
  return out;
}

/** Der zweite Griff: die Tabelle des Bauwerks noch einmal; wo keine bekannt ist, von dem, was hier liegt – ins Leere greift niemand. */
function again(block, here, power, notes) {
  const kind = placeAt(block.dimension, block.location)?.kind, free = stacks => stacks.filter(stack => !NEEDED.test(stack.typeId));
  const borrowed = note => lean(draw(note), power), drawn = free(kind ? draw(`chests/site/${kind}`).flatMap(stack => (noteOn(stack) ? borrowed(noteOn(stack)) : [stack])) : []);
  if (drawn.length) return drawn;
  const more = free(notes.flatMap(borrowed)), own = free(here), some = own.filter(() => Math.random() < 0.5);
  return more.length || some.length ? [...more, ...some] : own.slice(0, 1);
}

/** Sagt dem Finder, dass ihm das Glück hold war: ein Hinweis, ein Funkeln und ein heller Klang bei `at`. */
export function announce(player, dimension, at, second, found) {
  if (!second && !found) return;
  actionbar(player, "§6", t(`loot.kingdomsatwar.luck.${second && found ? "both" : second ? "second" : "find"}`));
  particle(dimension, "happy_villager", at, { count: found ? 16 : 9, spread: { x: 0.4, y: 0.3, z: 0.4 } });
  sound(dimension, "AMETHYST_BLOCK_CHIME", at, { pitch: found ? 1.6 : 1.2 });
  if (found) sound(dimension, "EXPERIENCE_ORB_PICKUP", at, { volume: 0.6, pitch: 1.3 });
}
/** Was das Glück beim ersten Griff dazugibt. `notes`: die Tabellen, aus denen sich diese Truhe etwas borgt. Nennt, was geschah: { second, found }. */
export function bless(player, block, random = Math.random, notes = []) {
  const box = boxOf(block), power = player.isValid ? luck(player) : 0;
  if (!box || power <= 0 || (box.emptySlotsCount === box.size && !notes.length)) return undefined;
  const here = [];
  for (let i = 0; i < box.size; i++) {
    const stack = box.getItem(i);
    if (!stack) continue;
    here.push(stack.clone());
    const amount = NEEDED.test(stack.typeId) ? 0 : Math.min(stack.maxAmount, Math.round(stack.amount * (1 + share(power))));
    if (amount <= stack.amount) continue;
    stack.amount = amount;
    box.setItem(i, stack);
  }
  const second = random() < secondRoll(power) && add(box, again(block, here, power, notes)), found = random() < luckyFind(power) && add(box, draw("gameplay/lucky_find"));
  announce(player, block.dimension, { ...block.center(), y: block.y + 1.2 }, second, found);
  return { second, found };
}

const DUNGEON = "chests/simple_dungeon";
/** Steht die Truhe in einem Verlies? Die setzt das Spiel selbst (auch in Java) und füllt ihre Truhen ungekürzt. Man erkennt sie am Spawner – oder am bemoosten Boden. */
function inDungeon(block) {
  const { dimension, x, y, z } = block, box = (r, from, to) => new BlockVolume({ x: x - r, y: y + from, z: z - r }, { x: x + r, y: y + to, z: z + r });
  const count = (volume, type) => [...dimension.getBlocks(volume, { includeTypes: [type] }, true).getBlockLocationIterator()].length;
  return block.typeId === "minecraft:chest" && worldOf(dimension) === "overworld" && (count(box(5, -1, 1), "minecraft:mob_spawner") > 0 || count(box(4, -1, -1), "minecraft:mossy_cobblestone") > 3);
}
/** Truhen, die Minecrafts Tabelle unmittelbar tragen: die Verliese und die Hortfesten früherer Fassungen. Was darin läge, wenn Java sie gefüllt hätte. */
function foreign(block, box, power) {
  const kind = placeAt(block.dimension, block.location)?.kind;
  if (kind === "hortfeste") return [thin(take(box, stack => stack), block.dimension, power)];
  if (kind || !inDungeon(block)) return [];
  take(box, stack => stack);
  return [borrow(DUNGEON, block.dimension, power)];
}

/**
 * Jemand hat eine Truhe geöffnet. `fresh`: Sie war eben noch leer – liegt jetzt etwas darin, war das der erste Griff. Gibt zurück, was das Glück dazutat
 * (wie `bless`), oder `undefined`.
 */
export function opened(player, block, fresh, random = Math.random) {
  const box = player.isValid ? boxOf(block) : undefined;
  if (!box) return undefined;
  const { dimension } = block, power = luck(player), notes = take(box, noteOn);
  if (!notes.length && (!fresh || box.emptySlotsCount === box.size)) return undefined;
  const borrowed = notes.length ? notes.map(note => borrow(note, dimension, power)) : foreign(block, box, power);
  // (erst wächst, was die Truhe selbst hergab: Geborgtes hat das Glück schon beim Ausdünnen geschont)
  const luckily = bless(player, block, random, notes);
  for (const { loot } of borrowed) add(box, loot);
  if (borrowed.length && box.emptySlotsCount === box.size) add(box, borrowed[0].spare);
  return luckily;
}
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Der erste Griff", event => {
  const { player, block } = event;
  if (event.cancel || !event.isFirstEvent || !CHEST.test(block.typeId)) return;
  const { dimension, location } = block, fresh = untouched(block);
  soon(() => opened(player, dimension.getBlock(location), fresh), "Der erste Griff");
}));

/** Jemand hat eine Truhe aufgebrochen, die noch niemand geöffnet hat: Am Boden liegt ihre Beute, nicht ein Zettel. */
export function spilled(dimension, { x, y, z }) {
  const lying = dimension.getEntities({ type: "minecraft:item", location: { x: x + 0.5, y: y + 0.5, z: z + 0.5 }, maxDistance: 3 }).map(entity => [entity, noteOn(entity.getComponent("minecraft:item")?.itemStack)]);
  for (const [entity, note] of lying) {
    if (!note) continue;
    const at = entity.location, { loot, spare } = borrow(note, dimension);
    entity.remove();
    for (const stack of loot.length || lying.length > 1 ? loot : spare) dimension.spawnItem(stack, at);
  }
}
world.beforeEvents.playerBreakBlock.subscribe(guard("Truhe aufgebrochen", ({ cancel, block }) => {
  if (cancel || !CHEST.test(block.typeId)) return;
  const { dimension, location } = block;
  soon(() => spilled(dimension, location), "Truhe aufgebrochen");
}));
