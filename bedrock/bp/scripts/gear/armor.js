// Was jemand am Leib und in den Händen trägt, und was es ihm an Werten gibt. Die Zahlen je Stück stehen in data/gear.js (aus der Java-Mod), gerechnet
// werden sie in core/stats.js und core/attributes.js. Was ein voller Satz kann, steht in sets.js.
//
//   worn(player)            { head, chest, legs, feet, main, off } – Namen ohne „kingdomsatwar:“, „“ wenn leer
//   pieces(player, "dusk")  so viele Teile eines Satzes trägt er
//   aura(player, "night_vision", 0, "dusk", true)     ein Zustand, solange etwas getragen wird; mit `false` endet er (nie ein Trank)
import { EquipmentSlot, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { onJoin, setStats } from "../core/stats.js";
import { every, guard } from "../core/time.js";
import { GEAR } from "../data/gear.js";
import { baseDamage, enchantment, gear, short } from "./lib.js";

const SLOTS = { head: EquipmentSlot.Head, chest: EquipmentSlot.Chest, legs: EquipmentSlot.Legs, feet: EquipmentSlot.Feet, main: EquipmentSlot.Mainhand, off: EquipmentSlot.Offhand };
const EMPTY = Object.freeze({ head: "", chest: "", legs: "", feet: "", main: "", off: "", sets: Object.freeze({}) });
const wardrobe = new Map();
export const worn = player => wardrobe.get(player.id) ?? EMPTY;
export const pieces = (player, set) => worn(player).sets[set] ?? 0;
export const full = (player, set) => pieces(player, set) === 4;

/** Beim Gleiten liegt statt der Schwingen eine Elytra am Leib (wings.js); hier zählt, was er wirklich trägt. */
export const WINGS = "kaw:wings";
const nameOf = stack => (!stack ? "" : stack.typeId === "minecraft:elytra" ? short(stack.getDynamicProperty(WINGS)) : stack.typeId.startsWith("kingdomsatwar:") ? short(stack.typeId) : "");

/** Java-Name des Werts -> [Name in core/stats.js, Faktor] */
const STATS = {
  armor_toughness: ["toughness", 1], knockback_resistance: ["knockback", 1], movement_speed: ["speed", 1], safe_fall_distance: ["safe_fall", 1], oxygen_bonus: ["oxygen", 1],
  submerged_mining_speed: ["submerged", 1], water_movement_efficiency: ["swim", 1], luck: ["luck", 1], step_height: ["step", 1], sneaking_speed: ["sneak", 1 / 0.3],
};
/** Rüstung, die im Gleitflug fehlt, weil dann die Elytra am Leib liegt. */
const WING_ARMOR = { creator_wings: 10 };

function sheet(own, elytra, water) {
  const out = {}, add = (name, value) => void (out[name] = (out[name] ?? 0) + value);
  for (const slot of ["head", "chest", "legs", "feet"]) {
    const values = GEAR[own[slot]];
    if (!values) continue;
    for (const key in STATS) if (values[key]) add(STATS[key][0], values[key] * STATS[key][1]);
    // Leichter durch weniger Schwerkraft (Sternwandler): höher springen, weicher landen
    if (values.gravity) {
      add("jump", 0.25);
      add("safe_fall", 1);
    }
  }
  if (elytra) add("armor", WING_ARMOR[own.chest] ?? 0);
  const n = own.sets.moonstone ?? 0;
  if (n) {
    add("mana", 15 * n + (n === 4 ? 20 : 0));
    add("mana_regen", 0.1 * n + (n === 4 ? 0.1 : 0));
  }
  if (own.sets.emberwalker) add("protection_fire", 0.2 * own.sets.emberwalker);
  // Wollsohlen: Beim Schleichen hört man ohnehin nichts – die der Lauscher erlauben dabei fast normales Tempo
  if (own.feet === "listener_boots") add("sneak", 0.8);
  // Gunst des Delfins (Wasserschuppen, Gezeitenspeer)
  if (water && (own.sets.water_dragon_scale === 4 || own.main === "tide_spear")) add("swim", 1);
  if (own.main === "tower_shield" || own.off === "tower_shield") {
    add("speed", -0.1);
    add("knockback", 0.5);
  }
  if (own.off === "crab_claw") {
    add("reach", 1);
    add("build", 1.5);
  }
  for (const key in out) if (Math.abs(out[key]) < 1e-6) delete out[key];
    else out[key] = Math.round(out[key] * 1000) / 1000;
  return out;
}

export function dress(player) {
  const place = gear(player);
  if (!place) return EMPTY;
  const own = { sets: {} };
  let elytra = false;
  for (const slot in SLOTS) {
    const stack = place.getEquipment(SLOTS[slot]);
    own[slot] = nameOf(stack);
    if (slot === "chest") elytra = stack?.typeId === "minecraft:elytra";
  }
  for (const slot of ["head", "chest", "legs", "feet"]) {
    const set = GEAR[own[slot]]?.set;
    if (set) own.sets[set] = (own.sets[set] ?? 0) + 1;
  }
  wardrobe.set(player.id, own);
  setStats(player, "ausruestung", sheet(own, elytra, player.isInWater));
  return own;
}
every(5, () => {
  for (const player of world.getAllPlayers()) guard("Ausrüstung", dress)(player);
}, "Ausrüstung");
onJoin(player => void dress(player));

// ------------------------------------------------------------------------------------------- Zustände, die Getragenes gibt
const HOLD = 320, RENEW = 240;
/** Spieler -> Map(Zustand -> Set(Quellen)) */
const given = new Map();
export function aura(player, id, amplifier, source, on) {
  let own = given.get(player.id);
  if (!own) {
    if (!on) return;
    given.set(player.id, (own = new Map()));
  }
  const sources = own.get(id);
  if (!on) {
    if (!sources?.delete(source) || sources.size) return;
    own.delete(id);
    const now = player.getEffect(id);
    if (now && now.duration <= HOLD) player.removeEffect(id);
    return;
  }
  if (sources) sources.add(source);
  else own.set(id, new Set([source]));
  const now = player.getEffect(id);
  if (!now || now.amplifier < amplifier || now.amplifier === amplifier && now.duration < RENEW) player.addEffect(id, HOLD, { amplifier, showParticles: false });
}
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  wardrobe.delete(playerId);
  given.delete(playerId);
});

// ------------------------------------------------------------------------------------------- Auskunft für andere
/** Was ein Hieb mit dieser Waffe ausrichtet, wie Java es anzeigt (samt Schärfe). */
answer("weapon_damage", ({ stack }) => {
  const base = baseDamage(stack);
  return base ? base + 1.25 * enchantment(stack, "sharpness") : undefined;
});
/** Fallen im Dungeon: Die Rüstung der Dungeonwächter hält je Teil ein Viertel davon ab. */
answer("trap_factor", ({ player }) => {
  const n = alive(player) ? pieces(player, "dungeon_warden") : 0;
  return n ? 1 - 0.25 * n : undefined;
});
