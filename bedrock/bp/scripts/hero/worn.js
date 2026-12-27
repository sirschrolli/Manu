// Das Zubehör: elf Plätze – Rücken, zwei Amulette, zwei Ringe, zwei Armreife, Gürtel, dazu Kapuze, Wappenrock und Umhang. Was jemand trägt, liegt
// nicht im Inventar, sondern hier gespeichert; gleiche Teile wirken nur einmal. Beim Tod fällt es mit dem Inventar zu Boden.
//
//   wears(player, "mirror_ring")     trägt er dieses Teil (und wirkt es gerade)?      auch: ask("worn", { player }, []) -> Kennungen
//   equip(player, platz im Inventar) / unequip(player, zubehörplatz)
import { world } from "@minecraft/server";
import { wave } from "../core/arm.js";
import { answer, ask, emit } from "../core/bus.js";
import { hand } from "../core/coins.js";
import { stillHeld } from "../core/press.js";
import { sound } from "../core/fx.js";
import { onJoin, setStats } from "../core/stats.js";
import { playerBook } from "../core/store.js";
import { actionbar, itemName, t } from "../core/text.js";
import { guard, soon } from "../core/time.js";
import { ACCESSORIES, SLOTS } from "../data/accessories.js";
import { ARENAS } from "../data/arenas.js";
import { wear as show } from "../items/outfit.js";
import { freeze, thaw } from "./freeze.js";
import { has } from "./state.js";

const OWN = "kingdomsatwar:";
export const PACKS = ["kingdomsatwar:backpack", "kingdomsatwar:large_backpack"];
const GARMENTS = { "kingdomsatwar:hood": "hood", "kingdomsatwar:tabard": "tabard", "kingdomsatwar:cloak": "cloak" };

const book = playerBook("kaw:worn", () => ({ slots: {} }));
/** Zubehörplatz (0 bis 10) -> { id, … } (siehe freeze.js) */
export const worn = player => book.of(player).slots;

/** Zu welcher Art Platz ein Gegenstand gehört: "ring", "back" … – oder `undefined`. */
export function kindOf(id) {
  if (PACKS.includes(id)) return "back";
  return GARMENTS[id] ?? (id?.startsWith(OWN) ? ACCESSORIES[id.slice(OWN.length)]?.slot : undefined);
}
export const placesOf = kind => Array.from({ length: SLOTS[kind][1] }, (_, i) => SLOTS[kind][0] + i);
export const kindAt = place => Object.keys(SLOTS).find(kind => placesOf(kind).includes(Number(place)));

// ------------------------------------------------------------------------------------------------ Werte
/** Wert des Schmucks (aus Java) -> was er hier ist: [Name in core/stats.js, Faktor] … (weniger Feuerschaden ist mehr Schutz) */
const MEANS = {
  attack_damage: [["attack", 1]], attack_speed: [["melee", 1]], attack_knockback: [["push", 1]], lifesteal: [["lifesteal", 1]], max_health: [["health", 1]],
  armor: [["armor", 1]], armor_toughness: [["toughness", 1]], knockback_resistance: [["knockback", 1]], thorns: [["thorns", 1]], fire_damage: [["protection_fire", -1]],
  burning_time: [["burn", -1]], movement_speed: [["speed", 1]], jump_strength: [["jump", 4.2]], step_height: [["step", 1]], safe_fall: [["safe_fall", 1]],
  fall_damage: [["protection_fall", -1]], block_break_speed: [["mining", 1]], block_reach: [["build", 1]], entity_reach: [["reach", 1]], luck: [["luck", 1]], oxygen: [["oxygen", 1]],
  swim_speed: [["swim", 1]], submerged_mining: [["submerged", 1]], night_vision: [["night_vision", 1]], magnet: [["magnet", 1]], sweeping: [["sweep", 1]],
  mining_efficiency: [["efficiency", 1]], sneaking_speed: [["sneak", 1]], sure_footed: [["surefoot", 1]], gravity: [["jump", -2.3], ["safe_fall", -10]], blast_steady: [["blast", 1]],
  regeneration: [["revive", 1]],
  // was es nur in Bedrock gibt (tools/kaw/dazu_kampf.py)
  melee: [["melee", 1]], mana: [["mana", 1]], mana_regen: [["mana_regen", 1]], spell: [["magic", 1]], dragon: [["dragon", 1]],
};

/** Spieler -> Namen (ohne „kingdomsatwar:“) aller verschiedenen Teile, die er trägt – neu nach jeder Änderung. */
const lists = new Map();
const NONE = [];
export function pieces(player) {
  let found = lists.get(player.id);
  if (!found) {
    found = [...new Set(Object.values(worn(player)).map(piece => piece.id))].filter(id => id.startsWith(OWN)).map(id => id.slice(OWN.length));
    lists.set(player.id, found.length ? found : (found = NONE));
  }
  return found;
}
world.afterEvents.playerLeave.subscribe(event => [lists, dressed, unpacked].forEach(map => map.delete(event.playerId)));
/** Ein Fluch im Dungeon kann allen Schmuck verstummen lassen (`answer("jewels_silent", …)`). */
export const silent = player => ask("jewels_silent", { player }, false);
export const wears = (player, name) => pieces(player).includes(name) && !silent(player);

export function sheetOf(names) {
  const sum = {};
  for (const name of names) {
    for (const [stat, value] of Object.entries(ACCESSORIES[name]?.stats ?? {})) for (const [target, factor] of MEANS[stat] ?? []) sum[target] = (sum[target] ?? 0) + value * factor;
  }
  return Object.fromEntries(Object.entries(sum).filter(([, value]) => Math.abs(value) > 1e-6).map(([key, value]) => [key, Math.round(value * 1e4) / 1e4]));
}

/** Rechnet die Werte neu und zeigt Rucksack und Kleidung am Leib. */
export function refreshWorn(player) {
  lists.delete(player.id);
  setStats(player, "zubehoer", silent(player) ? undefined : sheetOf(pieces(player)));
  showPack(player, !unpacked.has(player.id));
  for (const kind of ["hood", "tabard", "cloak"]) dress(player, kind, stackAt(player, SLOTS[kind][0]));
}
onJoin(refreshWorn);
const stackAt = (player, place) => (worn(player)[place] ? thaw(worn(player)[place]) : undefined);
/** Spieler -> was er zuletzt von uns anhatte. Was ihm jemand anderes anzieht, lassen wir ihm (beim ersten Betreten aber gilt nur, was hier steht). */
const dressed = new Map();
function dress(player, part, stack) {
  if (!dressed.has(player.id)) dressed.set(player.id, new Set(["pack", "hood", "tabard", "cloak"]));
  const own = dressed.get(player.id);
  if (!stack && !own.has(part)) return;
  if (stack) own.add(part);
  else own.delete(part);
  show(player, part, stack);
}
/** Wessen Rucksack gerade nicht am Rücken hängt, sondern offen vor ihm steht. */
export const unpacked = new Set();
export function showPack(player, visible) {
  if (visible) unpacked.delete(player.id);
  else unpacked.add(player.id);
  dress(player, "pack", visible ? stackAt(player, SLOTS.back[0]) : undefined);
}

// ------------------------------------------------------------------------------------------------ Anlegen und Ablegen
function changed(player, id) {
  book.now(player);                    // sofort, zusammen mit seinem Gepäck: Sonst wäre das Teil nach einem Absturz fort oder doppelt da
  refreshWorn(player);
  emit("worn_changed", { player, id, worn: pieces(player) });
}
/** Leder für Gürtel, Rucksack und Kleidung, Metall für Schmuck. */
function clink(player, kind) {
  const leather = !["necklace", "ring", "bracelet"].includes(kind);
  sound(player.dimension, leather ? "item.armor.equip_leather" : "item.armor.equip_gold", player.location, { volume: 0.8, pitch: 1 + Math.random() * 0.2 });
}
const bagOf = player => player.getComponent("minecraft:inventory").container;

/**
 * Legt an, was auf diesem Platz des Inventars liegt: auf `place` oder den ersten freien seiner Art; sind alle belegt, tauscht es mit dem ersten.
 * Gibt zurück, ob es ging.
 */
export function equip(player, slot, place) {
  const bag = bagOf(player), stack = bag.getItem(slot), kind = kindOf(stack?.typeId);
  if (!kind) return false;
  const own = worn(player), places = placesOf(kind);
  const target = place !== undefined && places.includes(place) ? place : places.find(p => !own[p]) ?? places[0];
  const old = own[target];
  own[target] = freeze(stack);
  bag.setItem(slot, old ? thaw(old) : undefined);
  clink(player, kind);
  changed(player, stack.typeId);
  if (kind === "back") actionbar(player, "§7", t("kaw.hero.backpack.worn"));
  return true;
}

/** Nimmt ein Teil ab; ist kein Platz im Gepäck, fällt es vor die Füße. */
export function unequip(player, place) {
  const own = worn(player), old = own[place];
  if (!old) return false;
  delete own[place];
  hand(player, thaw(old));
  clink(player, kindAt(place));
  changed(player, old.id);
  return true;
}
/** Ändert ein Teil, das er trägt: `change(stack)` gibt den neuen Stapel zurück (der Rucksack bekommt seine Kennung, seine Beschreibung). */
export function replace(player, place, change) {
  worn(player)[place] = freeze(change(thaw(worn(player)[place])));
  book.now(player);
}

// Ein Teil in der Hand benutzen (antippen): anlegen. Der Rucksack öffnet sich so; geduckt kommt er auf den Rücken.
world.afterEvents.itemUse.subscribe(guard("Zubehör anlegen", ({ source: player, itemStack }) => {
  const kind = kindOf(itemStack.typeId), slot = player.selectedSlotIndex;
  if (!kind || kind === "back" && !player.isSneaking || stillHeld(player)) return;          // (sonst käme mit gehaltener Taste gleich der alte Ring zurück)
  soon(() => {
    if (!player.isValid || bagOf(player).getItem(slot)?.typeId !== itemStack.typeId) return;
    if (!equip(player, slot)) return;
    wave(player);
    if (kind !== "back") actionbar(player, "§7", t("kaw.hero.worn.put_on", itemName(itemStack.typeId)));
  }, "Zubehör anlegen");
}));

// ------------------------------------------------------------------------------------------------ Tod
/** Wirft alles ab – oder nimmt es ihm, wo auch das Inventar verloren ist. */
export function dropWorn(player, at, dimension, lost = false) {
  const own = Object.values(worn(player));
  if (!own.length) return 0;
  for (const piece of own) {
    if (!lost) dimension.spawnItem(thaw(piece), at);
    else if (PACKS.includes(piece.id)) emit("pack_lost", { stack: thaw(piece) });
  }
  book.of(player).slots = {};
  changed(player);
  return own.length;
}
const arena = dimension => dimension.id.replace(OWN, "") in ARENAS;
world.afterEvents.entityDie.subscribe(guard("Zubehör beim Tod", ({ deadEntity: player }) => {
  if (player.typeId !== "minecraft:player" || !player.isValid) return;
  const at = { ...player.location, y: player.location.y + 0.5 }, { dimension } = player;
  // in einer Kampfwelt ist es verloren wie alles andere – außer beim Unsterblichen
  if (arena(dimension)) return void (!has(player, "immortal") && dropWorn(player, at, dimension, true));
  if (world.gameRules.keepInventory) return;
  if (at.y < dimension.heightRange.min) return;          // ins Bodenlose gefallen: Dort kann nichts liegen, er behält es
  dropWorn(player, at, dimension);
}));

answer("worn", ({ player }) => (silent(player) ? [] : pieces(player).filter(name => ACCESSORIES[name]).map(name => OWN + name)));
/** So viele der sieben Schmuckplätze sind belegt. */
export const jewelsWorn = player => ["necklace", "ring", "bracelet", "belt"].flatMap(placesOf).filter(place => worn(player)[place]).length;
