// Essen und Trinken, Erfahrungskugeln, Bretter und Zwillinge: Kochkunst, Feinschmecker, Festmahl, Trankkunde, Ewiger Trank, Belesenheit,
// Zimmermann und Hirte.
import { GameMode, ItemStack, system, world } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { heal, nearestPlayer } from "../core/combat.js";
import { hand } from "../core/coins.js";
import { HARMFUL } from "../core/effects.js";
import { everyone } from "../core/everyone.js";
import { stat } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { every, guard, later } from "../core/time.js";
import { dist } from "../core/vec.js";
import { CROWN, PER } from "../data/hero.js";
import { roll } from "./crowns.js";
import { is, isPlayer } from "./foes.js";
import { cloud, sound, up } from "./light.js";
import { hasten } from "./rules/breeding.js";
import { has, rank } from "./state.js";

const FEAST = ["strength", "speed", "regeneration", "resistance", "haste", "jump_boost", "fire_resistance"];

/** Eine Mahlzeit – auch Trauben, denen das Merkmal fehlt, weil man sie pflanzen kann; die Tränke der Mod gelten Bedrock als Essen, sind aber keins. */
const OWN_POTION = /^kingdomsatwar:potion_/;
const edible = stack => !!stack && !OWN_POTION.test(stack.typeId) && (stack.hasTag("minecraft:is_food") || !!stack.getComponent("minecraft:food"));
/** Spieler -> Sättigung, als er zu essen anfing. Was ein Essen wert ist, verrät Bedrock den Scripts nur bei manchen – darum zählt, was dazukam. */
const started = new Map();
const saturation = player => player.getComponent("minecraft:player.saturation");
world.afterEvents.itemStartUse.subscribe(guard("Essen", ({ source: player, itemStack }) => {
  if (edible(itemStack)) started.set(player.id, saturation(player).currentValue);
}));

function eat(player) {
  const cooking = PER.COOKING_SATURATION * rank(player, "cooking"), full = saturation(player);
  const gained = full.currentValue - (started.get(player.id) ?? full.currentValue);
  started.delete(player.id);
  if (cooking > 0 && gained > 0) full.setCurrentValue(Math.min(player.getComponent("minecraft:player.hunger").currentValue, full.currentValue + gained * cooking));
  const gourmet = rank(player, "gourmet");
  if (gourmet) heal(player, PER.GOURMET_HEAL * gourmet);
  if (!has(player, "feast")) return;
  const id = FEAST[Math.floor(Math.random() * FEAST.length)];
  player.addEffect(id, CROWN.FEAST_TICKS);
  actionbar(player, "§6", t("hero.kingdomsatwar.crown.feast", t(`kaw.hero.effect.${id}`)));
}

/** Trankkunde und Ewiger Trank: Was er trinkt, wirkt länger – und die Härte der Welt kürzt es (`ask("potion_time")`). */
function drink(player, potion, stack) {
  const full = potion.potionEffectType.durationTicks;
  if (full > 0) {
    for (const { typeId, duration, amplifier } of player.getEffects()) {
      const bonus = HARMFUL.includes(typeId.replace("minecraft:", "")) ? 0 : stat(player, "potion_time"), factor = ask("potion_time", { player, bonus }, 1 + bonus);
      if (Math.abs(duration - full) > 30 || factor === 1) continue;
      player.removeEffect(typeId);
      player.addEffect(typeId, Math.round(full * factor), { amplifier });
    }
  }
  refill(player, stack);
}
/** Ewiger Trank: Jedes vierte Mal bleibt die Flasche voll. */
function refill(player, stack) {
  if (!has(player, "eternal_draught") || player.getGameMode() === GameMode.Creative || !roll(player, CROWN.ETERNAL_KEEP)) return;
  const bag = player.getComponent("minecraft:inventory").container, at = player.selectedSlotIndex;
  if (bag.getItem(at)?.typeId !== "minecraft:glass_bottle") return;
  bag.setItem(at, stack);
  actionbar(player, "§d", t("hero.kingdomsatwar.crown.eternal"));
}

world.afterEvents.itemCompleteUse.subscribe(guard("Essen und Trinken", ({ source: player, itemStack }) => {
  const potion = itemStack.getComponent("minecraft:potion");
  if (edible(itemStack)) later(1, () => player.isValid && eat(player), "Essen");
  if (potion) later(1, () => player.isValid && drink(player, potion, itemStack), "Trank");
  else if (OWN_POTION.test(itemStack.typeId)) later(1, () => player.isValid && refill(player, itemStack), "Trank");      // (wie lange er wirkt: items/potions.js)
}));

// ------------------------------------------------------------------------------------------------ Belesenheit, Weisheit der Alten
/** Spieler -> Erfahrung beim letzten Hinsehen */
const seen = new Map();
every(10, () => {
  for (const player of everyone()) {
    // (auch bei denen, die es noch nicht gelernt haben: Sonst zählte nach dem Lernen erst die übernächste Kugel)
    const total = player.getTotalXp(), before = seen.get(player.id) ?? total;
    seen.set(player.id, total);
    if (total <= before) continue;
    const share = PER.ORB_BONUS_SHARE * rank(player, "orb_bonus") + (has(player, "ancient_wisdom") ? 1 : 0);
    if (share <= 0) continue;
    const more = Math.floor((total - before) * share + Math.random());
    if (more > 0) player.addExperience(more);
    seen.set(player.id, player.getTotalXp());
  }
}, "Belesenheit");
// Nur Kugeln zählen (Java: PickupXp). Was ihm ein Thema so gibt – am Schrein seine eigene Erfahrung zurück –, bekäme er sonst zweimal
on("xp_given", ({ player, amount }) => seen.set(player.id, (seen.get(player.id) ?? player.getTotalXp() - amount) + amount));
world.afterEvents.playerLeave.subscribe(event => [seen, started].forEach(map => map.delete(event.playerId)));

// ------------------------------------------------------------------------------------------------ Zimmermann
world.afterEvents.playerCraftRecipe.subscribe(guard("Zimmermann", ({ player, itemStack }) => {
  const bonus = PER.CARPENTER_BONUS * rank(player, "carpenter");
  if (!itemStack || bonus <= 0 || !(/_planks$/.test(itemStack.typeId) || itemStack.typeId === "minecraft:stick")) return;
  const more = Math.floor(itemStack.amount * bonus + Math.random());
  if (more > 0) hand(player, new ItemStack(itemStack.typeId, more));
}));

// ------------------------------------------------------------------------------------------------ Hirte: Zwillinge, die Jungen der Fruchtbaren Herde wachsen schneller
/** Tier -> wer es zuletzt fütterte und wann (nur dann sind es seine Jungen) */
const fed = new Map();
world.afterEvents.playerInteractWithEntity.subscribe(guard("Hirte", ({ player, target, beforeItemStack }) => {
  if (beforeItemStack && target?.isValid && is(target, "T")) fed.set(target.id, { player, tick: system.currentTick });
}));
world.afterEvents.entitySpawn.subscribe(guard("Hirte", ({ entity: baby, cause }) => {
  if (cause !== "Born" || !baby.isValid) return;
  const now = system.currentTick;
  const parent = baby.dimension.getEntities({ type: baby.typeId, location: baby.location, maxDistance: 6 })
    .filter(e => e.id !== baby.id && now - (fed.get(e.id)?.tick ?? -1e9) < 1200).sort((a, b) => dist(a.location, baby.location) - dist(b.location, baby.location))[0];
  // sonst (etwa an einem Handy, das nichts meldet) der Nächste, der danebensteht
  const player = parent ? fed.get(parent.id).player : nearestPlayer(baby.dimension, baby.location, 8);
  if (!player?.isValid || !isPlayer(player)) return;
  const young = [baby];
  if (Math.random() < stat(player, "herder")) {
    const twin = baby.dimension.spawnEntity(baby.typeId, baby.location, { spawnEvent: "minecraft:entity_born" });
    young.push(twin);
    emit("twin_born", { baby, twin });
    cloud(baby.dimension, "heart", up(baby.location, 1), 5, 0.4);
    sound(baby.dimension, "block.amethyst_block.chime", baby.location, { volume: 0.8, pitch: 1.5 });
  }
  if (has(player, "herd_blessing")) for (const child of young) hasten(child);
}));
every(1200, () => {
  for (const [id, { tick }] of fed) if (system.currentTick - tick > 1200) fed.delete(id);
}, "Hirte");
