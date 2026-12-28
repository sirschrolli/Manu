// Was jemand am Leib und in den Händen trägt, und was es ihm an Werten gibt. Die Zahlen je Stück stehen in data/gear.js (aus der Java-Mod), gerechnet
// werden sie in core/stats.js und core/attributes.js. Was ein voller Satz kann, steht in sets.js.
//
//   worn(player)            { head, chest, legs, feet, main, off } – Namen ohne „kingdomsatwar:“, „“ wenn leer
//   pieces(player, "dusk")  so viele Teile eines Satzes trägt er
//   aura(player, "night_vision", 0, "dusk", true)     ein Zustand, solange etwas getragen wird; mit `false` endet er (nie ein Trank)
//   whileWorn("Schilde", 1, own => own.off === "tower_shield", fn, off)     ein Zeitgeber, der nur für Träger läuft
import { EquipmentSlot, world } from "@minecraft/server";
import { answer } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { sound } from "../core/fx.js";
import { onJoin, setStats, stat } from "../core/stats.js";
import { every, guard } from "../core/time.js";
import { GEAR } from "../data/gear.js";
import { baseDamage, enchantment, gear, short } from "./lib.js";

const SLOTS = { head: EquipmentSlot.Head, chest: EquipmentSlot.Chest, legs: EquipmentSlot.Legs, feet: EquipmentSlot.Feet, main: EquipmentSlot.Mainhand, off: EquipmentSlot.Offhand };
const EMPTY = Object.freeze({ head: "", chest: "", legs: "", feet: "", main: "", off: "", elytra: false, sets: Object.freeze({}) });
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
/** Gunst des Delfins: voller Satz Wasserschuppen oder der Gezeitenspeer in der Hand. */
const dolphin = own => own.sets.water_dragon_scale === 4 || own.main === "tide_spear";
/** Rüstung, die im Gleitflug fehlt, weil dann die Elytra am Leib liegt. */
const WING_ARMOR = { creator_wings: 10 };

function sheet(own, water) {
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
  if (own.elytra) add("armor", WING_ARMOR[own.chest] ?? 0);
  const n = own.sets.moonstone ?? 0;
  if (n) {
    add("mana", 15 * n + (n === 4 ? 20 : 0));
    add("mana_regen", 0.1 * n + (n === 4 ? 0.1 : 0));
  }
  if (own.sets.emberwalker) add("protection_fire", 0.2 * own.sets.emberwalker);
  // Titan (nur in Bedrock): Das leichte Metall gibt nach, wenn der ganze Satz zusammen landet
  if (own.sets.titanium === 4) {
    add("safe_fall", 2);
    add("protection_fall", 0.5);
  }
  // Wollsohlen: Erschütterungen lassen sich hier nicht dämpfen; dafür schleicht er mit drei Vierteln seines Tempos statt mit dreißig Prozent
  if (own.feet === "listener_boots") add("sneak", 1.5);
  if (water) add("swim", 1);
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

/** Zeitgeber, die nur für Träger laufen: { ticks, phase, test, fn, off, players: Map(Kennung -> Spieler) } */
const watchers = [];
let busy = false;
/**
 * Ruft alle `ticks` Ticks `fn(player, own)` für jeden auf, der trägt, worauf `test(own)` zutrifft, und einmal `off(player)`, sobald er es ablegt. Wer
 * nichts davon trägt, kostet nichts – auf dem Handy zählt jeder Zeitgeber.
 */
export function whileWorn(name, ticks, test, fn, off) {
  watchers.push({ ticks, phase: watchers.length % ticks, test, fn: guard(name, fn), off: off && guard(name, off), players: new Map() });
}

/** Schaut nach, was jemand trägt. Von selbst geschieht das einmal je Sekunde und gleich, wenn sich im Inventar etwas ändert. */
export function dress(player) {
  const place = gear(player);
  if (!place) return EMPTY;
  const own = { sets: {}, elytra: false };
  for (const slot in SLOTS) {
    const stack = place.getEquipment(SLOTS[slot]);
    own[slot] = nameOf(stack);
    if (slot === "chest") own.elytra = stack?.typeId === "minecraft:elytra";
  }
  for (const slot of ["head", "chest", "legs", "feet"]) {
    const set = GEAR[own[slot]]?.set;
    if (set) own.sets[set] = (own.sets[set] ?? 0) + 1;
  }
  const water = dolphin(own) && player.isInWater, old = wardrobe.get(player.id);
  own.key = `${own.head}|${own.chest}|${own.legs}|${own.feet}|${own.main}|${own.off}|${own.elytra}|${water}`;
  if (old?.key === own.key) return old;
  // Anlegen klingt nach dem, woraus es ist (das Spiel selbst kennt für eigene Rüstungen nur ein Rascheln)
  if (old) for (const slot of ["head", "chest", "legs", "feet"]) {
    const kind = own[slot] !== old[slot] && GEAR[own[slot]]?.equip;
    if (kind) sound(player.dimension, `armor.equip_${kind}`, player.location);
  }
  wardrobe.set(player.id, own);
  setStats(player, "getragen", sheet(own, water));
  for (const watcher of watchers) {
    if (watcher.test(own)) watcher.players.set(player.id, player);
    else if (watcher.players.delete(player.id)) watcher.off?.(player);
  }
  busy = watchers.some(({ players }) => players.size);
  return own;
}
const look = guard("Ausrüstung", dress);
onJoin(player => void look(player));

/** Bei wem sich gerade etwas geändert hat (Kleider wechselt man im Inventar, Waffen mit der Schnellleiste). */
const changed = new Map();
world.afterEvents.playerHotbarSelectedSlotChange.subscribe(({ player }) => void changed.set(player.id, player));
world.afterEvents.playerInventoryItemChange.subscribe(({ player }) => void changed.set(player.id, player), { ignoreQuantityChange: true });
// Eigener Takt statt system.currentTick: Solange nichts zu tun ist, fragt dieser Zeitgeber das Spiel gar nichts
let now = 0;
every(1, () => {
  now++;
  if (now % 20 === 0) {
    changed.clear();
    everyone().forEach(look);
  } else if (changed.size && now % 2 === 0) {
    for (const player of changed.values()) if (player.isValid) look(player);
    changed.clear();
  }
  if (!busy) return;
  for (const { ticks, phase, players, fn } of watchers) {
    if (!players.size || now % ticks !== phase) continue;
    for (const [id, player] of players) {
      if (player.isValid) fn(player, wardrobe.get(id) ?? EMPTY);
      else players.delete(id);
    }
  }
}, "Ausrüstung");
// Im Wasser schwimmt schneller, wer die Gunst des Delfins trägt: Das ändert sich, ohne dass er etwas umzieht
whileWorn("Delfin", 5, own => dolphin(own), player => void dress(player));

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
  changed.delete(playerId);
  for (const { players } of watchers) players.delete(playerId);
});

// ------------------------------------------------------------------------------------------- Auskunft für andere
/** Was ein Hieb mit dieser Waffe ausrichtet, wie Java es anzeigt (samt Schärfe). */
answer("weapon_damage", ({ stack }) => {
  const base = baseDamage(stack);
  return base ? base + 1.25 * enchantment(stack, "sharpness") : undefined;
});
/** Fallen im Dungeon: Die Rüstung der Dungeonwächter hält je Teil ein Viertel davon ab, das Fallengespür auf den Stiefeln je Stufe ebenso viel – ab vier kommt nichts mehr an. */
answer("trap_factor", ({ player }) => {
  const n = alive(player) ? pieces(player, "dungeon_warden") + stat(player, "ench_trap_sense") : 0;
  return n ? Math.max(0, 1 - 0.25 * n) : undefined;
});
