// Besondere Räume: die Dunkelkammer, der Opferaltar, der Wunschbrunnen, der Wiederbelebungsschrein und die verschlossene Schatztruhe. (Die Bibliothek
// der Tiefe öffnet ihr Drehregal mit dem lockeren Buch: blocks/secrets.js.)
import { ItemStack, system, world } from "@minecraft/server";
import { alive, hurt } from "../core/combat.js";
import { apply } from "../core/effects.js";
import { everyoneIn } from "../core/everyone.js";
import { particle, sound } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { consume } from "../gear/lib.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "./generated/plan.js";
import { contents, scatter } from "./loot.js";
import { onRoom } from "./realm.js";
import { dungeonOf } from "./record.js";
import { THEMES } from "./theme.js";
import { creature } from "./spots.js";
import { revive } from "./watch.js";
import { hint } from "./words.js";

const OWN = "kingdomsatwar:";
const pick = list => list[Math.floor(Math.random() * list.length)];
const lit = (block, on) => block.setPermutation(block.permutation.withState("kaw:lit", on));
const over = (block, up = 1) => ({ x: block.x + 0.5, y: block.y + up, z: block.z + 0.5 });

// ------------------------------------------------------------------------------------------------ Dunkelkammer
const dark = new Map();
onRoom((dungeon, player, room) => {
  if (room.kind !== Kind.DARK) return void dark.delete(player.id);
  player.addEffect("darkness", 60, { showParticles: false });
  if (dark.get(player.id) === room) return;
  dark.set(player.id, room);
  hint(player, "§8", "dark_enter");
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => dark.delete(playerId));

// ------------------------------------------------------------------------------------------------ Opferaltar
/** Was der Altar nimmt: nichts in der Hand ist Blut. */
const OFFERS = { "minecraft:gold_ingot": "gold", "minecraft:emerald": "gold", [`${OWN}gold_coin`]: "gold", "minecraft:diamond": "great", "minecraft:netherite_ingot": "great", "minecraft:netherite_scrap": "great", [`${OWN}heart_crystal`]: "great" };
const BLOOD = 6, BLESSING = 2400;
/** Ein Opfer am Altar; gibt zurück, was er nahm („blood“, „gold“, „great“) – oder undefined. */
export function offer(player, block, stack) {
  if (!block.permutation.getState("kaw:lit")) return void hint(player, "§7", "altar_spent");
  const what = stack ? OFFERS[stack.typeId] : "blood", { dimension } = block;
  if (!what) return undefined;
  if (what === "blood") {
    if (player.getComponent("minecraft:health").currentValue <= BLOOD + 1) return void hint(player, "§7", "altar_weak");
    hurt(player, BLOOD, undefined, "magic");
  } else consume(player);
  const great = what === "great";
  player.addEffect("strength", BLESSING, { amplifier: great ? 1 : 0 });
  player.addEffect("resistance", BLESSING);
  if (great) player.addEffect("regeneration", 600);
  lit(block, false);
  hint(player, "§4", great ? "altar_great" : "altar_blessed");
  sound(dimension, "EVOKER_PREPARE_SUMMON", over(block), { volume: 0.8, pitch: 0.7 });
  sound(dimension, "BEACON_POWER_SELECT", over(block), { volume: 0.7, pitch: 0.6 });
  particle(dimension, "dust", over(block), { color: 0xb01818, count: 40, spread: { x: 0.4, y: 0.5, z: 0.4 } });
  particle(dimension, "soul", over(block, 1.2), { count: 12, spread: 0.3, speed: 0.02 });
  return what;
}

// ------------------------------------------------------------------------------------------------ Wunschbrunnen
const COINS = { [`${OWN}bronze_coin`]: 0, [`${OWN}silver_coin`]: 1, [`${OWN}gold_coin`]: 2 };
const CURSES = [["weakness", 1200], ["slowness", 900, 1], ["poison", 160], ["hunger", 600, 1], ["darkness", 400]];
const BLESSINGS = [["regeneration", 600], ["speed", 2400], ["luck", 6000], ["night_vision", 3600, 0, true], ["absorption", 2400, 1], ["strength", 1800]];
const give = (player, stack) => {
  const rest = player.getComponent("minecraft:inventory").container.addItem(stack);
  if (rest) player.dimension.spawnItem(rest, player.location);
};
/** Eine Münze hinein: halb Segen (Trank, Heilung, Geschenk), halb Fluch (ein böser Trank, selten sein Zorn). `wish`: was geschehen soll (Proben). */
export function wish(player, block, stack, wanted) {
  const left = block.permutation.getState("kaw:wishes"), { dimension } = block, worth = COINS[stack?.typeId];
  if (worth === undefined) return void hint(player, "§7", left > 0 ? "well_hint" : "well_dry");
  if (left <= 0) return void hint(player, "§7", "well_dry");
  consume(player);
  block.setPermutation(block.permutation.withState("kaw:wishes", left - 1));
  sound(dimension, "GENERIC_SPLASH", over(block), { volume: 0.6, pitch: 1.4 });
  particle(dimension, "splash", over(block, 0.75), { count: 20, spread: { x: 0.25, y: 0.05, z: 0.25 } });
  const longer = 1 + 0.5 * worth, stronger = worth >= 2 ? 1 : 0, what = wanted ?? (Math.random() < 0.5 ? pick(["blessing", "healing", "gift"]) : Math.random() < 0.25 ? "wrath" : "curse");
  if (what === "curse") {
    const [id, ticks, level = 0] = pick(CURSES);
    apply(player, id, ticks, level);
    sound(dimension, "WITCH_CELEBRATE", over(block), { volume: 0.8, pitch: 0.8 });
    particle(dimension, "squid_ink", over(block, 0.9), { count: 12, spread: 0.3, speed: 0.02 });
  } else if (what === "wrath") {
    dimension.spawnEntity(creature("drowned"), over(block));
    sound(dimension, "DROWNED_AMBIENT_WATER", over(block), { pitch: 0.7 });
  } else if (what === "blessing") {
    const [id, ticks, level = 0, plain] = pick(BLESSINGS);
    apply(player, id, Math.round(ticks * longer), plain ? level : level + stronger);
    sound(dimension, "AMETHYST_BLOCK_CHIME", over(block), { pitch: 1.2 });
  } else if (what === "healing") {
    player.getComponent("minecraft:health").resetToMaxValue();
    for (const name of ["hunger", "saturation"]) player.getComponent(`minecraft:player.${name}`)?.setCurrentValue(20);
    sound(dimension, "AMETHYST_BLOCK_RESONATE", over(block));
    particle(dimension, "heart", { ...player.location, y: player.location.y + 1.6 }, { count: 5, spread: 0.4 });
  } else {
    give(player, new ItemStack(stack.typeId, 2));
    give(player, new ItemStack(worth >= 2 && Math.random() < 1 / 3 ? "minecraft:diamond" : pick(["minecraft:emerald", "minecraft:gold_ingot"])));
    sound(dimension, "AMETHYST_CLUSTER_BREAK", over(block), { pitch: 1.3 });
  }
  hint(player, what === "curse" || what === "wrath" ? "§5" : "§b", `well_${what}`);
  return what;
}

// ------------------------------------------------------------------------------------------------ Wiederbelebungsschrein
const FRONT = { south: [0, 1], north: [0, -1], east: [1, 0], west: [-1, 0] };
/** Holt alle zurück, die in diesem Dungeon zusehen; gibt zurück, wie viele. */
export function activate(player, block) {
  const { dimension } = block;
  if (!block.permutation.getState("kaw:lit")) {
    hint(player, "§7", "shrine_spent");
    sound(dimension, "STONE_HIT", over(block), { volume: 0.6, pitch: 0.7 });
    return 0;
  }
  const back = revive(dungeonOf(player), block.location, FRONT[block.permutation.getState("minecraft:cardinal_direction")] ?? FRONT.south, player);
  if (!back) {
    hint(player, "§7", "shrine_nobody");
    sound(dimension, "AMETHYST_BLOCK_CHIME", over(block), { volume: 0.8, pitch: 0.6 });
    return 0;
  }
  lit(block, false);
  hint(player, "§6", "shrine_used");
  sound(dimension, "TOTEM_USE", over(block), { volume: 0.9, pitch: 1.1 });
  sound(dimension, "AMETHYST_BLOCK_BREAK", over(block), { pitch: 0.7 });
  particle(dimension, "totem_of_undying", over(block, 1.1), { count: 60, spread: { x: 0.6, y: 0.8, z: 0.6 }, speed: 0.4 });
  particle(dimension, "heart", over(block, 1.4), { count: 8, spread: 0.5 });
  return back;
}

// ------------------------------------------------------------------------------------------------ Verschlossene Schatztruhe
const KEY = `${OWN}vault_key`, LOCKED = `${OWN}dungeon_locked_chest`;
/** Mit einem Gewölbeschlüssel geht sie auf und wird zur gewöhnlichen Truhe, voll mit der Beute ihrer Ebene. */
export function unlock(player, block, stack) {
  const { dimension } = block;
  if (stack?.typeId !== KEY) {
    actionbar(player, "§6", t("message.kingdomsatwar.dungeon_locked_chest.locked"));
    sound(dimension, "CHEST_LOCKED", over(block, 0.5));
    return false;
  }
  consume(player);
  const facing = block.permutation.getState("minecraft:cardinal_direction") ?? "south", dungeon = dungeonOf(player), room = dungeon?.roomAt(over(block, 0.1));
  block.setType("minecraft:chest");
  const chest = dimension.getBlock(block.location);
  chest.setPermutation(chest.permutation.withState("minecraft:cardinal_direction", facing));
  const container = chest.getComponent("minecraft:inventory").container;
  if (dungeon) scatter(container, contents(dungeon, "dungeon_locked", Math.max(0, room?.floor ?? 0)));
  sound(dimension, "IRON_DOOR_OPEN", over(block), { pitch: 1.3 });
  particle(dimension, "wax_on", over(block), { count: 16, spread: 0.4 });
  return true;
}

const TAPS = { [`${OWN}sacrifice_altar`]: offer, [`${OWN}wishing_well`]: wish, [`${OWN}revive_shrine`]: (player, block) => activate(player, block), [LOCKED]: unlock };
/** Die besonderen Blöcke, wie man sie antippt (auch für Proben: ein simulierter Spieler löst das Ereignis nicht aus). */
export const tap = (player, block, stack) => TAPS[block.typeId]?.(player, block, stack);
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Besonderer Block", event => {
  const { player, block, itemStack, isFirstEvent } = event;
  if (!TAPS[block.typeId]) return;
  event.cancel = true;
  if (!isFirstEvent) return;
  const { dimension, location } = block;
  system.run(guard("Besonderer Block", () => {
    const now = dimension.getBlock(location);
    if (player.isValid && alive(player) && now) tap(player, now, itemStack);
  }));
}));

// ------------------------------------------------------------------------------------------------ Was sie verrät
const GLINT = {
  [`${OWN}sacrifice_altar`]: [block => block.permutation.getState("kaw:lit"), "dust", { color: 0xb01818 }, 0.85], [`${OWN}wishing_well`]: [block => block.permutation.getState("kaw:wishes") > 0, "bubble_pop", {}, 0.7],
  [`${OWN}revive_shrine`]: [block => block.permutation.getState("kaw:lit"), "enchant", {}, 1.3],
};
/** Dungeonraum -> Orte seiner besonderen Blöcke (einmal gesucht) */
const known = new WeakMap();
function specials(dungeon, room) {
  let found = known.get(room);
  if (found?.index === dungeon.index) return found.list;
  const { x, z } = dungeon.corner, x0 = x + room.i0 * 14, z0 = z + room.j0 * 14, list = [];
  for (let dx = 1; dx <= 13; dx++) for (let dz = 1; dz <= 13; dz++) for (let dy = 0; dy <= 1; dy++) {
    const at = { x: x0 + dx, y: DungeonRealm.floorY(room.floor) + dy, z: z0 + dz };
    if (GLINT[dungeon.dimension.getBlock(at)?.typeId]) list.push(at);
  }
  known.set(room, { index: dungeon.index, list });
  return list;
}
// (der Schrein steht, wo man eine Ebene betritt)
const SPECIAL = new Set([Kind.ALTAR, Kind.WELL, Kind.START, Kind.LANDING]);
every(12, () => {
  for (const theme of THEMES) for (const player of everyoneIn(theme.world)) {
    const dungeon = dungeonOf(player), room = dungeon?.roomAt(player.location);
    if (!room || !SPECIAL.has(room.kind) || !dungeon.built(room)) continue;
    for (const at of specials(dungeon, room)) {
      const block = dungeon.dimension.getBlock(at), [on, look, more, up] = GLINT[block?.typeId] ?? [];
      if (on?.(block)) particle(dungeon.dimension, look, over(block, up), { count: 1, spread: 0.2, ...more });
    }
  }
}, "Besondere Räume");
