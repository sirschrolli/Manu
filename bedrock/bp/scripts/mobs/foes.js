// Wer kämpft gegen wen? Die stabile Script-Schnittstelle verrät das Ziel eines Wesens nicht. Darum merkt sich dieses Modul, wer wen getroffen hat
// (das Spiel richtet sich genauso danach), und nimmt sonst den nächsten Spieler, den das Wesen sehen kann und dem es sich zuwendet.
import { GameMode, system, world } from "@minecraft/server";
import { everyone } from "../core/everyone.js";
import { clear } from "../core/ray.js";
import { ENEMIES } from "../data/combat.js";
import { ask } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage } from "../core/damage.js";
import { seenShare } from "../core/unseen.js";
import { dist, norm } from "../core/vec.js";

/** Kennung des Wesens -> { foe, until } */
const memory = new Map();
const LONG = 400;

/** Feinde sind alle Monster außer Bossen und gezähmten Wesen. */
export const isEnemy = entity => !!ENEMIES[entity?.typeId] && !entity.hasComponent("minecraft:is_tamed");
/** Bosse zählen für Flächentreffer auch zu den Monstern. (Javas `Enemy`: Hoglin und Enderdrache tragen das Merkmal „monster“ nicht.) */
export const isMonster = entity => !!ENEMIES[entity?.typeId] || entity?.typeId === "minecraft:ender_dragon" || (entity?.getComponent("minecraft:type_family")?.hasTypeFamily("monster") ?? false);

/** Ein brauchbares Ziel: lebt, ist da, spielt mit. */
export function valid(target) {
  if (!target?.isValid || target.typeId === "minecraft:armor_stand" || !alive(target)) return false;
  if (target.typeId !== "minecraft:player") return true;
  const mode = target.getGameMode();
  // Wer am Boden liegt und auf Hilfe wartet, ist kein Ziel mehr
  return mode !== GameMode.Creative && mode !== GameMode.Spectator && !ask("downed", { player: target });
}

// ------------------------------------------------------------------------------------------- Spieler in der Nähe (alle fünf Ticks nachgesehen)
let seenAt = -99;
let list = [];
/** Alle Spieler mit Ort – einmal für alle Wesen ermittelt, damit niemand die Welt absuchen muss. */
export function players() {
  if (system.currentTick - seenAt >= 5) {
    seenAt = system.currentTick;
    list = everyone().filter(p => p.isValid).map(player => ({ player, id: player.id, dimension: player.dimension.id, at: player.location, fair: valid(player), seen: seenShare(player) }));
  }
  return list;
}

/** Abstand zum nächsten Spieler (auch einem, der nur zusieht); unendlich, wenn keiner in dieser Welt ist. */
export function nearestDistance(entity, at = entity.location) {
  const here = entity.dimension.id;
  let best = Infinity;
  for (const p of players()) if (p.dimension === here) best = Math.min(best, dist(p.at, at));
  return best;
}

// ------------------------------------------------------------------------------------------- Gedächtnis
export function remember(mob, foe, ticks = LONG) {
  if (mob?.isValid && foe?.isValid && mob.id !== foe.id) memory.set(mob.id, { foe, until: system.currentTick + ticks });
}
export const forget = id => memory.delete(id);
/** Niemand hat diesen Spieler mehr im Sinn (Verschwindetrick des Zylinders). */
export function loseSight(player) {
  for (const [id, { foe }] of memory) if (foe.id === player.id) memory.delete(id);
}

/** Wer hier zusammenhält: Wird einer geschlagen, kommen alle seiner Art. */
const TOGETHER = new Set(["minecraft:zombie_pigman", "minecraft:piglin", "minecraft:piglin_brute", "minecraft:hoglin", "kingdomsatwar:bandit", "kingdomsatwar:bandit_archer", "kingdomsatwar:pirate"]);

afterDamage("Ziele", hit => {
  if (!hit.attacker || hit.attacker.id === hit.target.id) return;
  if (ENEMIES[hit.target.typeId] && !(isMonster(hit.attacker) && hit.attacker.typeId === hit.target.typeId)) {
    remember(hit.target, hit.attacker);
    if (TOGETHER.has(hit.target.typeId) && !isMonster(hit.attacker)) {
      for (const mate of hit.target.dimension.getEntities({ type: hit.target.typeId, location: hit.target.location, maxDistance: 20 })) remember(mate, hit.attacker);
    }
  }
  if (hit.melee && ENEMIES[hit.attacker.typeId]) remember(hit.attacker, hit.target, 200);
});
world.afterEvents.entityRemove.subscribe(event => memory.delete(event.removedEntityId));

// ------------------------------------------------------------------------------------------- Sehen
/** Steht nichts Festes zwischen den Augen des einen und dem Leib des anderen? */
export function sees(mob, target) {
  const from = mob.getHeadLocation();
  const eye = target.getHeadLocation();
  const to = { x: eye.x, y: (eye.y + target.location.y) / 2 + 0.2, z: eye.z };
  return dist(from, to) < 0.6 || clear(mob.dimension, from, to);
}

/** Wendet sich das Wesen diesem Ziel zu? (Wer jagt, blickt sein Opfer an.) */
function facing(mob, at) {
  const look = mob.getViewDirection();
  const to = norm({ x: at.x - mob.location.x, y: 0, z: at.z - mob.location.z });
  const flat = Math.hypot(look.x, look.z) || 1;
  return (look.x * to.x + look.z * to.z) / flat > 0.55;
}

/** Friedlich, solange man sie nicht reizt: Woran man ihren Zorn erkennt. */
const GOLD = /^minecraft:golden_/;
const PEACEFUL = {
  "minecraft:enderman": mob => (mob.getComponent("minecraft:movement")?.defaultValue ?? 0) > 0.4,
  "minecraft:zombie_pigman": () => false,
  "minecraft:piglin": (mob, player) => !["Head", "Chest", "Legs", "Feet"].some(slot => GOLD.test(player.getComponent("minecraft:equippable")?.getEquipment(slot)?.typeId ?? "")),
  "minecraft:spider": mob => mob.dimension.getLightLevel(mob.location) < 12,
  "minecraft:cave_spider": mob => mob.dimension.getLightLevel(mob.location) < 12,
};

/** Nur, wen es schon kennt: wer es schlug oder wen es traf (für Wesen, die von sich aus niemanden jagen). */
export function knownFoe(mob, range = 32) {
  const known = memory.get(mob.id);
  if (!known) return undefined;
  if (known.until > system.currentTick && valid(known.foe) && known.foe.dimension.id === mob.dimension.id && dist(known.foe.location, mob.location) <= range) return known.foe;
  memory.delete(mob.id);
  return undefined;
}

/**
 * Das Ziel eines Monsters im Umkreis `range` (oder undefined). Zuerst, wer es getroffen hat oder wen es traf; sonst der nächste Spieler, den es sieht.
 * `sure`: nicht verlangen, dass es ihn schon anblickt (für Wesen, die lauern).
 */
export function foeOf(mob, range, { sure = false } = {}) {
  const at = mob.location, known = knownFoe(mob, Math.max(range, 24) * 1.3);
  if (known) return known;
  const here = mob.dimension.id;
  let best, near = range;
  for (const p of players()) {
    if (!p.fair || p.dimension !== here || !p.player.isValid) continue;
    const d = dist(p.at, at);
    if (d < near && d < range * p.seen) [best, near] = [p.player, d];
  }
  if (!best || PEACEFUL[mob.typeId]?.(mob, best) === false) return undefined;
  if (near > 4 && best.getEffect("invisibility")) return undefined;
  if (!sure && !facing(mob, best.location)) return undefined;
  return sees(mob, best) ? best : undefined;
}
