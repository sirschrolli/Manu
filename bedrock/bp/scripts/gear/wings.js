// Fünf Paar Schwingen. In Bedrock gleitet nur Minecrafts eigene Elytra; darum liegt, solange jemand in der Luft ist, eine Elytra an der Stelle seiner
// Schwingen – mit denselben Verzauberungen und dem Bild der Schwingen am Rücken (items/outfit.js). Am Boden kommen die eigenen zurück, abgenutzt um
// die Zeit in der Luft. Die Elytra trägt den Vermerk, was sie wirklich ist: Gelangt sie anderswohin (Tod, Kiste), wird sie beim Nächsten, der sie
// nimmt, wieder zu dem, was sie war.
//
// Eigener Antrieb: im Gleitflug springen – oder ducken, was am Handy leichter geht. Flugbann: Die Schwingen tragen nicht, bis er endet.
import { ButtonState, EntityComponentTypes, InputButton, InputMode, ItemStack, system, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { level } from "../core/effects.js";
import { onJoin } from "../core/stats.js";
import { actionbar, t } from "../core/text.js";
import { guard, later, report } from "../core/time.js";
import { wingsShown } from "../items/outfit.js";
import { pack, unpack } from "../items/stack.js";
import { dress, whileWorn, WINGS } from "./armor.js";
import { flying, image } from "./creator.js";
import { creative, enchantment, eyes, fx, gear, place, ready, short, sight, snd } from "./lib.js";

/** Name -> Nummer des Bildes, womit man sie flickt, Abklingzeit des Antriebs, Stoß { along: in Blickrichtung, lift, most: Höchsttempo }, Spur, wie lange
 *  ein Flugbann hält */
export const KINDS = {
  fae_elytra: { look: 1, mend: "fae_dust", rest: 40, along: 0.75, lift: 0.42, most: 2.2, trail: "kingdomsatwar:fae_spark", ban: 0.85, sound: "kingdomsatwar:item.fae_elytra.flap" },
  glitch_wings: { look: 2, mend: "glitch_shard", rest: 40, blink: 8, trail: "kingdomsatwar:glitch_pixel", ban: 0.6, sound: "kingdomsatwar:item.glitch_wings.blink" },
  star_wings: { look: 3, mend: "star_shard", rest: 60, along: 1.25, lift: 0, most: 2.8, trail: "END_ROD", ban: 0.7, sound: "kingdomsatwar:item.star_wings.boost" },
  wyvernit_glider: { look: 4, mend: "wyvernit" },
  creator_wings: { look: 5, rest: 30, along: 1.55, lift: 0.12, most: 3.2, trail: "kingdomsatwar:divine_spark", ban: 0.4, sound: "kingdomsatwar:entity.schrolli.wings", eternal: true },
};
const NOTE = "kaw:wings_note", BANNED = "kaw:banned";
/** Nach der Landung bleibt die Elytra noch so viele Ticks: So lange legen sich die Schwingen an. Tauschte man gleich, spränge das Bild von offen auf zu. */
const SETTLE = 8;
/** Spieler -> { air: Ticks in der Luft, down: Ticks seit der Landung, glide: Ticks im Gleitflug, wear: angesammelte Abnutzung } */
const flights = new Map();
const flight = player => flights.get(player.id) ?? flights.set(player.id, { air: 0, down: 0, glide: 0, wear: 0 }).get(player.id);

const disguised = stack => (stack?.typeId === "minecraft:elytra" ? stack.getDynamicProperty(WINGS) : undefined);
/** Welche Schwingen jemand trägt, auch im Flug („fae_elytra“, „minecraft:elytra“ oder „“). */
export function wingsOf(player) {
  const stack = gear(player)?.getEquipment("Chest");
  if (!stack) return "";
  const name = short(disguised(stack) ?? stack.typeId);
  return KINDS[name] ? name : stack.typeId === "minecraft:elytra" ? "minecraft:elytra" : "";
}
answer("wings", ({ player }) => wingsOf(player) || undefined);
/** Wie lange ein Flugbann bei ihm hält (Anteil): Gute Schwingen erholen sich schneller. */
answer("ban_factor", ({ player }) => KINDS[wingsOf(player)]?.ban);

// ------------------------------------------------------------------------------------------- Tauschen
const broken = stack => {
  const life = stack.getComponent("minecraft:durability");
  return !!life && !life.unbreakable && life.damage >= life.maxDurability - 1;
};
/** Vom Boden in die Luft: Elytra statt Schwingen. */
function spread(player, stack, name) {
  const note = pack(stack), elytra = unpack({ ...note, damage: 0 }, "minecraft:elytra");
  elytra.getComponent("minecraft:durability").unbreakable = true;
  elytra.setDynamicProperty(WINGS, stack.typeId);
  elytra.setDynamicProperty(NOTE, JSON.stringify(note));
  gear(player).setEquipment("Chest", elytra);
  wingsShown(player, KINDS[name].look);
  if (name === "creator_wings") flying.add(player.id);
  dress(player);
}
/** Macht aus der Elytra wieder die Schwingen; `loss`: Abnutzung seit dem Abheben. */
function original(elytra, loss = 0) {
  let stack;
  try {
    stack = unpack(JSON.parse(elytra.getDynamicProperty(NOTE)));
  } catch (error) {
    report("Schwingen", error);
    stack = new ItemStack(elytra.getDynamicProperty(WINGS), 1);
  }
  const life = stack.getComponent("minecraft:durability");
  if (life && loss > 0) life.damage = Math.min(life.maxDurability - 1, life.damage + loss);
  return stack;
}
function fold(player, elytra) {
  const own = flight(player), firm = enchantment(elytra, "unbreaking");
  let loss = 0;
  for (let i = 0; i < Math.floor(own.wear); i++) if (Math.random() < 1 / (firm + 1)) loss++;
  own.wear = 0;
  own.glide = 0;
  gear(player).setEquipment("Chest", original(elytra, creative(player) ? 0 : loss));
  wingsShown(player, 0);
  flying.delete(player.id);
  dress(player);
}

/** Elytren mit Vermerk, die nicht mehr am Leib liegen, werden wieder zu Schwingen: sobald eine ins Inventar gelangt. */
world.afterEvents.playerInventoryItemChange.subscribe(guard("Schwingen", ({ player }) => player.isValid && restore(player)), { includeItems: ["minecraft:elytra"] });
function restore(player) {
  const bag = player.getComponent(EntityComponentTypes.Inventory)?.container;
  if (!bag) return;
  for (let i = 0; i < bag.size; i++) {
    const stack = bag.getItem(i);
    if (disguised(stack)) bag.setItem(i, original(stack));
    else if (stack?.typeId === "minecraft:elytra" && stack.getDynamicProperty(BANNED) !== undefined) bag.setItem(i, unban(stack));
  }
}

// ------------------------------------------------------------------------------------------- Flugbann
/** Mit gewöhnlichen Elytren: Zerrissene tragen nicht – so lange sind sie es. */
function ban(stack) {
  const life = stack.getComponent("minecraft:durability");
  stack.setDynamicProperty(BANNED, life.unbreakable ? -1 : life.damage);
  life.unbreakable = false;
  life.damage = life.maxDurability - 1;
  return stack;
}
function unban(stack) {
  const life = stack.getComponent("minecraft:durability"), before = stack.getDynamicProperty(BANNED);
  stack.setDynamicProperty(BANNED, undefined);
  life.damage = Math.max(0, before);
  if (before < 0) life.unbreakable = true;
  return stack;
}

// ------------------------------------------------------------------------------------------- Jeden zweiten Tick
const loft = player => !player.isOnGround && !player.isInWater && !player.isClimbing && !player.isFlying && !player.getComponent("minecraft:riding");
whileWorn("Schwingen", 2, own => own.elytra || !!KINDS[own.chest], tick, player => {
  // abgelegt, womöglich mitten im Flug
  flights.delete(player.id);
  flying.delete(player.id);
  wingsShown(player, 0);
});
function tick(player) {
  if (!alive(player)) return;
  const place_ = gear(player), stack = place_.getEquipment("Chest");
  const banned = level(player, "flight_ban") > 0;
  // Wer schon gleitet, tut es ohne Elytra noch einen Augenblick weiter: Der Bann zieht ihn herunter
  if (banned && player.isGliding && system.currentTick % 4 < 2) player.applyImpulse({ x: 0, y: -0.35, z: 0 });
  const hidden = disguised(stack), name = short(hidden ?? stack?.typeId), kind = KINDS[name];
  if (!kind) {
    if (stack?.typeId !== "minecraft:elytra") return;
    const marked = stack.getDynamicProperty(BANNED) !== undefined;
    if (banned && !marked) place_.setEquipment("Chest", ban(stack));
    else if (!banned && marked) place_.setEquipment("Chest", unban(stack));
    return;
  }
  const own = flight(player), air = loft(player) || player.isGliding;
  own.air = air ? own.air + 2 : 0;
  own.down = air ? 0 : own.down + 2;
  if (hidden) {
    if (banned || own.down >= SETTLE) return void fold(player, stack);
    if (player.isGliding) soar(player, name, kind, own);
    return;
  }
  if (banned || own.air < 4) return;
  if (!broken(stack)) return void spread(player, stack, name);
  // In Java zeigt das Bild, dass sie zerrissen sind. Das kann Bedrock nicht, also sagt es ihm, wer damit fällt
  if (own.air >= 16 && player.getVelocity().y < -0.4 && ready(player, "wings_torn", 1200)) actionbar(player, "§7", t("kaw.ausruestung.wings.torn", t(`item.kingdomsatwar:${kind.mend}`)));
}

function soar(player, name, kind, own) {
  if (!own.glide && ready(player, "wings_hint", 12000) && kind.rest) actionbar(player, "§7", t(`kaw.ausruestung.wings.${kind.blink ? "blink" : "boost"}`));
  own.glide += 2;
  own.soared = system.currentTick;
  // wie in Java: jede Sekunde im Gleitflug ein Punkt
  if (own.glide % 20 === 0 && !kind.eternal) {
    own.wear += 1;
    const note = JSON.parse(gear(player).getEquipment("Chest").getDynamicProperty(NOTE)), stack = new ItemStack(note.id, 1), life = stack.getComponent("minecraft:durability");
    if (life && !creative(player) && (note.damage ?? 0) + own.wear >= life.maxDurability - 1) {
      snd(player.dimension, "ITEM_BREAK", player.location, 0.8, 0.9);
      return void fold(player, gear(player).getEquipment("Chest"));
    }
  }
  if (!kind.trail || own.glide % 4) return;
  const yaw = player.getRotation().y * Math.PI / 180, v = player.getVelocity(), at = player.location;
  for (const side of [-1, 1]) {
    fx(player.dimension, kind.trail, { x: at.x - Math.cos(yaw) * side * 0.95 - v.x * 0.6, y: at.y + 0.25 - v.y * 0.6, z: at.z - Math.sin(yaw) * side * 0.95 - v.z * 0.6 }, 1, 0.05, 0.01);
  }
}

// ------------------------------------------------------------------------------------------- Der eigene Antrieb
/** Gleitet er – oder eben noch? Anders als in Java faltet die Sprungtaste in Bedrock die Schwingen mitten im Flug zusammen, und das Gerät tut es, noch ehe ihr Druck hier ankommt:
 *  Der Flügelschlag gilt trotzdem, noch ein Sprung breitet sie wieder aus. (Beim Ducken bleiben sie offen, darum nennt der Hinweis das zuerst.) */
const soars = player => player.isGliding || !player.isOnGround && system.currentTick - (flights.get(player.id)?.soared ?? -99) <= 4;
/** Ein Flügelschlag, ein Sternenschub, ein Blinzeln – was seine Schwingen können. Gibt zurück, ob es ging. */
export function boost(player) {
  const stack = gear(player)?.getEquipment("Chest"), name = short(disguised(stack)), kind = KINDS[name];
  if (!kind?.rest || !alive(player) || !soars(player)) return false;
  const { dimension } = player, look = player.getViewDirection(), at = { ...player.location };
  if (kind.blink) {
    const from = eyes(player), hit = sight(dimension, from, look, kind.blink), far = hit.block ? hit.d - 0.8 : kind.blink;
    const to = { x: at.x + look.x * far, y: at.y + look.y * far, z: at.z + look.z * far };
    if (far < 2 || !ready(player, "wings", kind.rest)) return false;
    const v = player.getVelocity();
    if (!place(player, to)) return false;
    later(1, () => player.isValid && player.applyImpulse(v), "Blinzeln");
    fx(dimension, kind.trail, { ...at, y: at.y + 0.9 }, 30, { x: 0.4, y: 0.6, z: 0.4 }, 0.06);
    fx(dimension, kind.trail, { ...to, y: to.y + 0.9 }, 30, { x: 0.4, y: 0.6, z: 0.4 }, 0.06);
  } else {
    if (!ready(player, "wings", name === "creator_wings" && image(player) ? kind.rest / 2 : kind.rest)) return false;
    const v = player.getVelocity(), next = { x: v.x + look.x * kind.along, y: v.y + look.y * kind.along + kind.lift, z: v.z + look.z * kind.along };
    const speed = Math.hypot(next.x, next.y, next.z), k = speed > kind.most ? kind.most / speed : 1;
    player.applyImpulse({ x: next.x * k - v.x, y: next.y * k - v.y, z: next.z * k - v.z });
    fx(dimension, kind.trail, { ...at, y: at.y + 0.9 }, 24, { x: 0.9, y: 0.3, z: 0.9 }, 0.07);
    if (name === "creator_wings") fx(dimension, "kingdomsatwar:divine_feather", { ...at, y: at.y + 0.9 }, 18, { x: 0.9, y: 0.3, z: 0.9 }, 0.06);
    if (name === "star_wings") fx(dimension, "FIREWORK", { ...at, y: at.y + 0.9 }, 12, { x: 0.5, y: 0.2, z: 0.5 }, 0.05);
  }
  snd(dimension, kind.sound, player.location, 1.1, 1);
  if (!kind.eternal) flight(player).wear += 1;
  return true;
}
world.afterEvents.playerButtonInput.subscribe(guard("Flügelschlag", ({ player, button, newButtonState: state }) => {
  if (!soars(player)) return;
  // Am Handy ist Ducken ein Schalter: Dort zählt jedes Antippen
  const tapped = state === ButtonState.Pressed || button === InputButton.Sneak && player.inputInfo.lastInputModeUsed === InputMode.Touch;
  if (tapped) boost(player);
}));

onJoin(player => {
  flights.delete(player.id);
  later(5, () => {
    if (!player.isValid) return;
    const stack = gear(player)?.getEquipment("Chest");
    if (disguised(stack)) wingsShown(player, KINDS[short(disguised(stack))]?.look ?? 0);
    restore(player);
  }, "Schwingen");
});
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  flights.delete(playerId);
  flying.delete(playerId);
});
export const flightOf = player => ({ ...flights.get(player.id), tick: system.currentTick });
