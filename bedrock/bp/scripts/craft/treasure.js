// Glück in Truhen (Java: loot/LuckLoot, LeanLootModifier): Öffnet jemand eine Truhe mit Beute zum ersten Mal, wirkt sein Glück – das Talent, der Ring, der
// Trank – dreifach: Die Stapel sind größer (Truhen sind sonst karg), mitunter greift er ein zweites Mal hinein, und mitunter liegt ein Glücksfund obendrauf.
//
// Woran man so eine Truhe erkennt: Das Spiel füllt sie erst beim Öffnen. War sie eben noch leer und liegt einen Augenblick später etwas darin, war das der
// erste Griff. Eine Truhe des Spielers bleibt dabei leer – außer ein Trichter speist sie, darum zählen solche nicht.
import { world } from "@minecraft/server";
import { luck } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { placeAt } from "../world/places.js";

const CHEST = /^minecraft:(?:barrel|(?:trapped_|(?:waxed_)?(?:exposed_|weathered_|oxidized_)?copper_)?chest)$/;
/** Was man für den Fortgang braucht, vermehrt auch das Glück nicht. */
const NEEDED = /heart_of_the_sea|upgrade_smithing_template|trial_key|dragon_compass|(?:heart|mana)_crystal$|riddle_map|treasure_map|filled_map|_spell_tablet$|vault_key|return_scroll/;

/** Um welchen Anteil Glück die Kargheit mildert: 4 Glück ein Drittel, 8 die Hälfte. */
export const share = luck => (luck > 0 ? luck / (luck + 8) : 0);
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

function draw(path) {
  const tables = world.getLootTableManager(), table = tables.getLootTable(path);
  return (table && tables.generateLootFromTable(table)) ?? [];
}
/** Der zweite Griff: die Tabelle des Bauwerks noch einmal; wo keine bekannt ist, von dem, was hier liegt – ins Leere greift niemand. */
function again(block, here) {
  const kind = placeAt(block.dimension, block.location)?.kind, free = stacks => stacks.filter(stack => !NEEDED.test(stack.typeId)), drawn = free(kind ? draw(`chests/site/${kind}`) : []);
  if (drawn.length) return drawn;
  const own = free(here), some = own.filter(() => Math.random() < 0.5);
  return some.length ? some : own.slice(0, 1);
}

/** Sagt dem Finder, dass ihm das Glück hold war: ein Hinweis, ein Funkeln und ein heller Klang bei `at`. */
export function announce(player, dimension, at, second, found) {
  if (!second && !found) return;
  actionbar(player, "§6", t(`loot.kingdomsatwar.luck.${second && found ? "both" : second ? "second" : "find"}`));
  particle(dimension, "happy_villager", at, { count: found ? 16 : 9, spread: { x: 0.4, y: 0.3, z: 0.4 } });
  sound(dimension, "AMETHYST_BLOCK_CHIME", at, { pitch: found ? 1.6 : 1.2 });
  if (found) sound(dimension, "EXPERIENCE_ORB_PICKUP", at, { volume: 0.6, pitch: 1.3 });
}
/** Der erste Griff in eine Truhe voll Beute: Was das Glück dazugibt. Nennt, was geschah: { second, found }. */
export function bless(player, block, random = Math.random) {
  const box = boxOf(block), power = player.isValid ? luck(player) : 0;
  if (!box || power <= 0 || box.emptySlotsCount === box.size) return undefined;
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
  const second = random() < secondRoll(power) && add(box, again(block, here)), found = random() < luckyFind(power) && add(box, draw("gameplay/lucky_find"));
  announce(player, block.dimension, { ...block.center(), y: block.y + 1.2 }, second, found);
  return { second, found };
}

world.beforeEvents.playerInteractWithBlock.subscribe(guard("Glück in Truhen", event => {
  const { player, block } = event;
  if (event.cancel || !event.isFirstEvent || !CHEST.test(block.typeId) || luck(player) <= 0 || !untouched(block)) return;
  const { dimension, location } = block;
  soon(() => bless(player, dimension.getBlock(location)), "Glück in Truhen");
}));
