// Flüche und Segen für Leib, Kampf und Hunger. Zahlen wie in Java (DungeonBane, DungeonBaneEvents, DungeonCurses). Wer den Talisman der Wahrheit trägt,
// den trifft jeder Fluch nur halb.
import { EquipmentSlot, InputPermissionCategory, ItemComponentTypes, system, world } from "@minecraft/server";
import { ARMORED, armorOf, unarmored } from "../../core/attributes.js";
import { alive, heal, hurt } from "../../core/combat.js";
import { onDamage } from "../../core/damage.js";
import { clear } from "../../core/effects.js";
import { particle, sound } from "../../core/fx.js";
import { guard, later } from "../../core/time.js";
import { FOOD } from "../../data/town_goods.js";
import { bane, lay, under, visitOf } from "../banes.js";
import { DungeonBane } from "../generated/bane.js";
import { marked } from "../loot.js";
import { slotsOf } from "../passage.js";
import { hint } from "../words.js";

const chance = n => Math.random() * n < 1;
const FIRE = new Set(["fire", "fireTick", "lava", "magma", "campfire", "soulCampfire"]);
const at = (entity, up = 1) => ({ x: entity.location.x, y: entity.location.y + up, z: entity.location.z });

// ------------------------------------------------------------------------------------------------ Werte
bane("HALF_HEART", { stats: { health_share: -0.5 } });
bane("LEADEN_LIMBS", { stats: { speed: -0.15 } });
bane("WEASEL_SPEED", { stats: { speed: 0.2 } });
bane("FEEBLE", { stats: { melee: -0.33 } });
bane("BEAR_STRENGTH", { stats: { melee: 0.3 } });
// (Bedrock kennt kein Angriffstempo: Wer langsamer schlüge, trifft schwächer – wie überall in der Mod)
bane("LAME_ARMS", { stats: { melee: -0.4 } });
bane("LUCKY", { stats: { luck: 3 } });
bane("CAT_EYES", { stats: { night_vision: 1 } });
bane("BLOOD_THIN", { stats: { natural_heal: -1 } });
// Tränke, goldene Äpfel und Quellen heilen halb – was man von selbst heilt, bleibt
bane("PALE_BLOOD", { stats: { cure: -0.5 } });

// ------------------------------------------------------------------------------------------------ Was Treffer anrichten
const more = factor => ({ weak }) => (weak ? 1 + (factor - 1) / 2 : factor);
const thin = more(1.5), glass = more(3), burning = more(2);
bane("THIN_SKIN", { struck: (visit, hit) => void (hit.amount *= thin(visit)) });
bane("IRON_SKIN", { struck: (_, hit) => void (hit.amount *= 0.75) });
bane("GLASS_BONES", { struck: (visit, hit) => void (hit.cause === "fall" && (hit.amount *= glass(visit))) });
bane("FEATHER_FALL", { struck: (_, hit) => void (hit.cause === "fall" && (hit.cancel = true)) });
bane("BURNING_BLOOD", {
  struck: (visit, hit) => void (FIRE.has(hit.cause) && (hit.amount *= burning(visit))),
  tick: ({ player }) => player.getEffect("fire_resistance") && player.removeEffect("fire_resistance"),
});
/** Was ein Treffer wog, bevor die Rüstung ihn minderte: So viel zählt in Java, wenn sich ein Gegner daran labt. */
function weight(player, { amount, cause }) {
  if (!ARMORED.has(cause)) return amount;
  const { armor, toughness } = armorOf(player);
  return unarmored(amount, armor, toughness);
}
bane("BLOODSUCKERS", {
  struck: ({ player, memo }, hit) => void (memo.bite = weight(player, hit)),
  suffered: ({ weak, memo }, { attacker }) => attacker?.isValid && attacker.typeId !== "minecraft:player" && alive(attacker) && heal(attacker, (memo.bite ?? 0) * (weak ? 0.5 : 1)),
});
bane("BLOOD_THIRST", { landed: ({ player }, { amount }) => amount > 0 && heal(player, amount * 0.15) });
bane("PLAGUE_BOILS", { suffered({ player, weak }, { attacker }) {
  if (attacker?.isValid && attacker.getComponent("minecraft:type_family")?.hasTypeFamily("undead")) player.addEffect("poison", weak ? 50 : 100);
} });

// ------------------------------------------------------------------------------------------------ Kampf
/** Fällt er gerade (dann ist sein Hieb ein kritischer)? */
const falling = player => !player.isOnGround && player.getVelocity().y < 0 && !player.isInWater && !player.isClimbing && !player.isGliding;
bane("COWARDS_ARM", { stats: { crit: -10 }, strike({ player, weak }, hit) {
  if (hit.melee && !hit.scripted && falling(player) && !(weak && Math.random() < 0.5)) hit.amount /= 1.5;
} });
bane("LUCKLESS_HAND", { strike({ player, weak, memo }, hit) {
  if (!hit.melee || hit.scripted) return;
  memo.swings = (memo.swings ?? 0) + 1;
  if (memo.swings % 5 || (weak && Math.random() < 0.5)) return;
  hit.cancel = true;
  const { dimension } = player, spot = at(hit.target);
  system.run(() => {
    if (!player.isValid) return;
    sound(dimension, "PLAYER_ATTACK_NODAMAGE", player.location, { pitch: 0.7 });
    particle(dimension, "poof", spot, { count: 4, spread: 0.2, speed: 0.01 });
    hint(player, "§7", "luckless");
  });
} });
bane("RECOIL", { landed({ player, weak }, hit) {
  if (hit.melee && !hit.scripted && hit.target.typeId !== "minecraft:player" && hit.amount > 0 && alive(player)) hurt(player, hit.amount * (weak ? 0.125 : 0.25), undefined, "thorns", { quiet: true });
} });
/** Nutzt ein Stück ab; zerbricht es, bleibt der Platz leer. */
function wear(slot, amount, player) {
  const stack = slot?.hasItem() ? slot.getItem() : undefined, durability = stack?.getComponent(ItemComponentTypes.Durability);
  if (!durability || durability.unbreakable) return;
  if (durability.damage + amount >= durability.maxDurability) {
    slot.setItem(undefined);
    sound(player.dimension, "ITEM_BREAK", player.location);
    return;
  }
  durability.damage += amount;
  slot.setItem(stack);
}
const worn = player => player.getComponent("minecraft:equippable");
const ARMOR = [EquipmentSlot.Head, EquipmentSlot.Chest, EquipmentSlot.Legs, EquipmentSlot.Feet];
/** Nutzt sich seine Ausrüstung gerade gar nicht ab? */
const spared = player => under(player, DungeonBane.UNBREAKABLE);
bane("DULL_BLADES", { landed({ player, weak }, hit) {
  if (hit.melee && !hit.scripted && hit.target.typeId !== "minecraft:player" && !spared(player)) wear(worn(player).getEquipmentSlot(EquipmentSlot.Mainhand), weak ? 1 : 2, player);
} });
// … und ein Bogen mit jedem Schuss, ob er trifft oder nicht
world.afterEvents.itemReleaseUse.subscribe(guard("Stumpfe Klingen", ({ source: player, itemStack }) => {
  if (/[:_]bow$/.test(itemStack?.typeId ?? "") && under(player, DungeonBane.DULL_BLADES) && !spared(player)) wear(worn(player).getEquipmentSlot(EquipmentSlot.Mainhand), visitOf(player).weak ? 1 : 2, player);
}));
bane("RUSTY_ARMOR", { suffered({ player, weak }, { amount, cause }) {
  if (amount <= 0 || spared(player) || ["fall", "void", "starve", "drowning", "magic", "wither", "suffocation", "fireTick", "freezing", "sonicBoom", "flyIntoWall", "override"].includes(cause)) return;
  for (const slot of ARMOR) wear(worn(player).getEquipmentSlot(slot), Math.max(1, Math.floor(amount / 4)) * (weak ? 1 : 2), player);
} });
bane("UNBREAKABLE", { tick({ player }) {
  for (const name of [...ARMOR, EquipmentSlot.Mainhand, EquipmentSlot.Offhand]) {
    const slot = worn(player).getEquipmentSlot(name), stack = slot.hasItem() ? slot.getItem() : undefined, durability = stack?.getComponent(ItemComponentTypes.Durability);
    if (!durability?.damage) continue;
    durability.damage = 0;
    slot.setItem(stack);
  }
} });
let graves = () => false;
/** Trägt dieser Gegenstand Grabesruhe (er zerfällt nie)? */
export const onRest = fn => (graves = fn);
/** Ein Stück Beute zerfällt zu Staub. */
export function crumble(player) {
  const loot = [...slotsOf(player)].filter(slot => slot.hasItem() && marked(slot) && !graves(slot.getItem())), slot = loot[Math.floor(Math.random() * loot.length)];
  if (!slot) return false;
  const stack = slot.getItem(), name = stack.nameTag ?? { translate: stack.localizationKey };
  if (slot.amount > 1) slot.amount--;
  else slot.setItem(undefined);
  particle(player.dimension, "ash", at(player), { count: 12, spread: 0.3 });
  sound(player.dimension, "ITEM_BREAK", player.location, { volume: 0.8, pitch: 0.8 });
  hint(player, "§7", "brittle", name);
  return true;
}
bane("BRITTLE_TREASURES", { suffered: ({ player, weak }, { amount }) => amount >= 6 && chance(weak ? 8 : 4) && crumble(player) });

// ------------------------------------------------------------------------------------------------ Hunger und Essen
const part = (player, name) => player.getComponent(`minecraft:player.${name}`);
/** Macht hungriger, wie Rennen und Springen es tun (vier Punkte Erschöpfung sind einer Sättigung oder Hunger). */
export function tire(player, amount) {
  const tired = part(player, "exhaustion");
  if (tired) tired.setCurrentValue(Math.min(tired.effectiveMax, tired.currentValue + amount));
}
bane("WOLF_HUNGER", { tick: ({ player }) => tire(player, 0.25) });
bane("DUSTY_THROAT", { tick({ player, memo }) {
  const now = player.location, last = memo.throat;
  memo.throat = now;
  if (!last || !player.isSprinting) return;
  const far = Math.hypot(now.x - last.x, now.z - last.z);
  // (Sprinten kostet je Block 0,1 Erschöpfung; der Fluch legt das Doppelte drauf)
  if (far < 8) tire(player, far * 0.2);
} });
bane("FATIGUE", { strike: ({ player, weak }, hit) => void (hit.melee && !hit.scripted && system.run(() => player.isValid && tire(player, weak ? 0.3 : 0.6))) });
bane("SATED", { tick({ player }) {
  const hunger = part(player, "hunger"), full = part(player, "saturation");
  if (!hunger || hunger.currentValue >= 20) return;
  hunger.setCurrentValue(Math.min(20, hunger.currentValue + 2));
  full?.setCurrentValue(Math.min(hunger.currentValue, full.currentValue + 2));
} });
/** Ist das etwas zu essen? (Die Speisen des Spiels zeigen einem Script ihren Nährwert nicht; sie tragen aber ein Schild.) */
export const isFood = stack => !!stack && (!!stack.getComponent(ItemComponentTypes.Food) || stack.hasTag("minecraft:is_food") || FOOD[stack.typeId] > 0 || EDIBLE.has(stack.typeId));
const EDIBLE = new Set("rotten_flesh spider_eye poisonous_potato pufferfish suspicious_stew chorus_fruit golden_apple enchanted_golden_apple golden_carrot".split(" ").map(n => `minecraft:${n}`));
world.afterEvents.itemStartUse.subscribe(guard("Leerer Magen", ({ source: player, itemStack }) => {
  const visit = visitOf(player);
  if (visit && isFood(itemStack)) visit.memo.meal = [part(player, "hunger").currentValue, part(player, "saturation").currentValue];
}));
/** Er hat gegessen: Leerer Magen (nur die Hälfte bleibt), Verdorbenes Fleisch (jedes dritte Mal vergiftet). */
export function ate(player, before) {
  const visit = visitOf(player);
  if (!visit) return;
  if (under(player, DungeonBane.EMPTY_STOMACH) && before) {
    const share = visit.weak ? 0.25 : 0.5, hunger = part(player, "hunger"), full = part(player, "saturation"), gained = hunger.currentValue - before[0], filled = full.currentValue - before[1];
    if (gained > 0) hunger.setCurrentValue(Math.max(0, hunger.currentValue - Math.round(gained * share)));
    if (filled > 0) full.setCurrentValue(Math.max(0, full.currentValue - filled * share));
  }
  if (under(player, DungeonBane.ROTTEN_MEAT) && chance(visit.weak ? 6 : 3)) {
    player.addEffect("poison", 100);
    player.addEffect("hunger", 200);
  }
}
world.afterEvents.itemCompleteUse.subscribe(guard("Gegessen", ({ source: player, itemStack }) => {
  const visit = visitOf(player);
  if (!visit || !isFood(itemStack)) return;
  const before = visit.memo.meal;
  delete visit.memo.meal;
  // (was das Gericht hergibt, steht erst im nächsten Tick an)
  later(1, () => player.isValid && alive(player) && ate(player, before), "Gegessen");
}));

// ------------------------------------------------------------------------------------------------ Beine
/** So viel schneller rennt man als man geht. */
const SPRINT = -0.23;
let pace = 0;
bane("NO_SPRINT", {
  // (Bedrock lässt sich das Rennen nicht verbieten: Wer rennt, kommt nicht schneller voran als im Gehen)
  enter: visit => void (pace++ || (runner = system.runInterval(guard("Kein Sprint", watchRunners), 3))),
  leave(visit) {
    lay(visit, { speed: 0 });
    if (--pace <= 0) {
      system.clearRun(runner);
      pace = 0;
    }
  },
});
let runner;
function watchRunners() {
  for (const player of world.getAllPlayers()) {
    const visit = visitOf(player);
    if (!visit || !under(player, DungeonBane.NO_SPRINT) || visit.memo.runs === player.isSprinting) continue;
    visit.memo.runs = player.isSprinting;
    lay(visit, { speed: player.isSprinting ? SPRINT : 0 });
  }
}
bane("TOUGH_MUD", { tick(visit) {
  const { player } = visit, mud = player.isOnGround && player.dimension.getBlock({ ...player.location, y: player.location.y - 0.2 })?.typeId === "minecraft:mud";
  // (Schlamm bremst in Bedrock schon von selbst ein wenig)
  lay(visit, { speed: mud ? (visit.weak ? -0.2 : -0.38) : 0 });
} });
bane("BONE_HANDS", {
  tick(visit) {
    const { player, memo, weak } = visit, { dimension } = player, now = system.currentTick, bone = { block: "minecraft:bone_block" };
    if (memo.held !== undefined) {
      if (now >= memo.held) {
        delete memo.held;
        free(player);
        sound(dimension, "SKELETON_STEP", player.location, { volume: 0.8, pitch: 0.6 });
      } else particle(dimension, "block", at(player, 0.2), { ...bone, count: 6, spread: 0.3 });
      return;
    }
    const v = player.getVelocity();
    if (!player.isOnGround || player.isInWater || Math.hypot(v.x, v.z) < 0.03 || !chance(60)) return;
    memo.held = now + (weak ? 25 : 50);
    player.inputPermissions.setPermissionCategory(InputPermissionCategory.Movement, false);
    player.setDynamicProperty(HELD, true);
    particle(dimension, "block", at(player, 0.1), { ...bone, count: 30, spread: 0.4 });
    particle(dimension, "white_ash", at(player, 0.3), { count: 20, spread: 0.4 });
    sound(dimension, "SKELETON_HURT", player.location, { pitch: 0.5 });
    sound(dimension, "BONE_BLOCK_BREAK", player.location, { pitch: 0.7 });
    hint(player, "§f", "bone_hands");
  },
  leave: ({ player, memo }) => void (memo.held !== undefined && player.isValid && free(player)),
});
const HELD = "kaw:gehalten";
/** Er darf wieder gehen. */
function free(player) {
  player.inputPermissions.setPermissionCategory(InputPermissionCategory.Movement, true);
  player.setDynamicProperty(HELD, undefined);
}
// Wer mitten im Griff der Hände die Welt verließ, darf beim nächsten Mal wieder gehen
world.afterEvents.playerSpawn.subscribe(guard("Knochenhände", ({ player }) => player.getDynamicProperty(HELD) && free(player)));

// ------------------------------------------------------------------------------------------------ Dem Tod entkommen – oder nicht
/** Sterblichkeit: Kein Totem hilft. (Vor den Totems der Mod; die Abrechnung in passage.js weiß es auch.) */
onDamage("Sterblichkeit", 295.1, hit => {
  if (hit.target.typeId !== "minecraft:player" || hit.amount < hit.health || !under(hit.target, DungeonBane.MORTALITY)) return;
  const { target } = hit, hands = [EquipmentSlot.Mainhand, EquipmentSlot.Offhand].map(slot => worn(target).getEquipment(slot)?.typeId ?? "");
  if (hands.some(id => /totem/.test(id))) system.run(() => target.isValid && hint(target, "§4", "mortality"));
});
/** Der Schutzengel fängt ihn auf, einmal je Besuch. */
onDamage("Schutzengel", 296.5, hit => {
  const player = hit.target;
  if (player.typeId !== "minecraft:player" || hit.amount < hit.health || hit.cause === "override" || !under(player, DungeonBane.GUARDIAN_ANGEL)) return;
  const visit = visitOf(player);
  if (visit.memo.saved) return;
  visit.memo.saved = true;
  hit.cancel = true;
  system.run(() => {
    if (!player.isValid) return;
    clear(player);
    for (const { typeId } of player.getEffects()) player.removeEffect(typeId);
    player.getComponent("minecraft:health").setCurrentValue(6);
    player.extinguishFire(false);
    player.addEffect("regeneration", 600, { amplifier: 1 });
    player.addEffect("absorption", 400, { amplifier: 1 });
    particle(player.dimension, "totem_of_undying", at(player), { count: 40, spread: { x: 0.4, y: 0.6, z: 0.4 }, speed: 0.3 });
    sound(player.dimension, "TOTEM_USE", player.location);
    hint(player, "§6", "guardian_angel");
  });
});
