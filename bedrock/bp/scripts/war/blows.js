// Hiebe und Schüsse der Kämpfer dieses Themas: Reichweite, Sichtlinie, Schusslinie, Flugbahn wie in Java.
import { system, world } from "@minecraft/server";
import { armorOf, through } from "../core/attributes.js";
import { hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { sound } from "../core/fx.js";
import { wallAt } from "../core/ray.js";
import { report } from "../core/time.js";
import { difficulty } from "../mobs/strike.js";
import { stats } from "./fighter.js";
import { turnTo } from "./march.js";
import { scene } from "./scene.js";
import { allied, kindOf, sideOf } from "./sides.js";

/** Abstand von Leib zu Leib, waagerecht. */
export const gap = (a, b) => Math.hypot(a.location.x - b.location.x, a.location.z - b.location.z) - (kindOf(a).wide + kindOf(b).wide) / 2;
export const level = (a, b) => b.location.y - a.location.y;
export const middle = entity => entity.getAABB().center;
export const eyes = entity => entity.getHeadLocation();

/** Reicht sein Arm bis dorthin? `reach`: Abstand der Leiber. */
export function within(f, target, reach) {
  const dy = level(f.entity, target), tall = kindOf(target).tall;
  return gap(f.entity, target) <= reach && dy < 2.4 && dy > -tall - 0.6;
}

/** Liegt nichts Festes zwischen Auge und Ziel? */
export function sees(from, target) {
  const a = eyes(from), b = middle(target), d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, far = Math.hypot(d.x, d.y, d.z);
  return far < 1 || wallAt(from.dimension, a, { x: d.x / far, y: d.y / far, z: d.z / far }, far - 0.3) === undefined;
}

/** Steht einer der Seinen in der Schusslinie? */
export function friendInLine(f, target) {
  const a = eyes(f.entity), b = middle(target), d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, far = Math.hypot(d.x, d.y, d.z) || 1;
  for (const seen of scene(f.entity.dimension, a)) {
    if (seen.id === f.id || seen.id === target.id || seen.id === f.mount?.id || !seen.e.isValid || !allied(f.side, seen.side)) continue;
    const p = seen.e.location, w = { x: p.x - a.x, y: p.y + seen.kind.tall / 2 - a.y, z: p.z - a.z }, along = (w.x * d.x + w.y * d.y + w.z * d.z) / far;
    if (along < 0.5 || along > far) continue;
    if (Math.hypot(w.x - d.x / far * along, w.z - d.z / far * along) < seen.kind.wide / 2 + 0.45 && Math.abs(w.y - d.y / far * along) < seen.kind.tall / 2 + 0.4) return true;
  }
  return false;
}

/** Ein Hieb mit dem, was er in der Hand hat. `factor`: Faktor auf seinen Angriff, `plus`: fester Zuschlag. */
export function blow(f, target, { factor = 1, plus = 0, clip = f.swing ?? "slash" } = {}) {
  const amount = (stats(f).attack + (f.brave > system.currentTick ? 3 : 0) + plus) * factor;
  turnTo(f, target.location, 180);
  gesture(f.entity, clip);
  sound(f.entity.dimension, "game.player.attack.strong", f.entity.location, { volume: 0.7, pitch: 0.9 + Math.random() * 0.2 });
  return hurt(target, amount, f.entity);
}

/** Bewegungen, die alle Kämpfer teilen (rp/animations/krieg.animation.json). */
export function gesture(entity, clip, blend = 0.1) {
  try {
    entity.playAnimation(`animation.kaw.war.${clip}`, { blendOutTime: blend, controller: "kaw_war" });
  } catch {
    // niemand in der Nähe
  }
}

/**
 * Gibt ihm etwas in die Hand ("main" oder "off"; ohne Gegenstand: leer). Wesen haben in Bedrock keine Ausrüstung, die ein Script setzen könnte, darum per
 * Befehl. Gibt es den Gegenstand nicht (ein anderes Thema fehlt noch), bleibt die Hand leer – der Kämpfer selbst ist deshalb nicht verloren.
 */
export function arm(entity, side, id = "air") {
  try {
    entity.runCommand(`replaceitem entity @s slot.weapon.${side}hand 0 ${id}`);
    return true;
  } catch (error) {
    if (entity.isValid) report(`Ausrüstung ${id}`, error);
    return false;
  }
}
/** Was die Hände tun: 0 nichts, 1 Schild erhoben, 2 Bogen gespannt, 3 Armbrust spannen, 4 Armbrust im Anschlag, 5 Lanze eingelegt, 6 ergibt sich, 7 gefesselt, 8 arbeitet (rp/animations/krieg). */
export function hands(f, n) {
  if (f.hands === n) return;
  f.hands = n;
  f.entity.setProperty("kingdomsatwar:hands", n);
}
/** 0 steht, 1 liegt, 2 sitzt, 3 steht an einem Belagerungsgerät. */
export function rest(f, n) {
  if (f.resting === n) return;
  f.resting = n;
  f.entity.setProperty("kingdomsatwar:rest", n);
}

// ------------------------------------------------------------------------------------------------ Geschosse
/** Geschosse in der Luft: Kennung -> { amount, by (Kämpfer) } */
const shots = new Map();
/**
 * Schießt wie `Projectile.shoot` in Java: auf das Ziel, etwas höher (`rise` je Block Entfernung oder `fall` für den Ausgleich des Flugs),
 * mit `speed` Blöcken je Tick und `spread` Streuung. `amount`: Schaden des Treffers.
 */
export function shoot(f, target, { type = "minecraft:arrow", amount, speed, spread = 1, rise = 0, fall = 0, height = 1 / 3, from } = {}) {
  const e = f.entity, eye = eyes(e), start = from ?? { x: eye.x, y: eye.y - 0.1, z: eye.z }, goal = { ...target.location, y: target.location.y + kindOf(target).tall * height };
  const dx = goal.x - start.x, dz = goal.z - start.z, flat = Math.hypot(dx, dz), dy = goal.y - start.y + flat * rise + fall * (flat / speed) ** 2;
  const far = Math.hypot(dx, dy, dz) || 1, way = { x: dx / far, y: dy / far, z: dz / far };
  let arrow;
  try {
    arrow = e.dimension.spawnEntity(type, { x: start.x + way.x * 0.6, y: start.y, z: start.z + way.z * 0.6 });
  } catch {
    return undefined;                                                      // vor ihm endet das geladene Land
  }
  const projectile = arrow.getComponent("minecraft:projectile");
  projectile.owner = e;
  projectile.shoot({ x: way.x * speed, y: way.y * speed, z: way.z * speed }, { uncertainty: spread });
  shots.set(arrow.id, { amount, by: f });
  return arrow;
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => void (shots.size && system.runTimeout(() => shots.delete(removedEntityId), 5)));
/** Was ein Geschoss dieses Themas an Schaden trägt. */
export const shotOf = projectile => (projectile ? shots.get(projectile.id) : undefined);

/**
 * Was Rüstung, Verzauberungen und Widerstand eines Spielers von einem Pfeil durchlassen. Das Spiel hat seinen eigenen Schaden schon so gerechnet; wir setzen ihn
 * neu, also müssen wir das auch.
 */
function lets(player, damage) {
  const worn = player.getComponent("minecraft:equippable"), { worn: armor, hard } = armorOf(player), level = (stack, id) => stack?.getComponent("minecraft:enchantable")?.getEnchantment(id)?.level ?? 0;
  const ward = ["Head", "Chest", "Legs", "Feet"].map(slot => worn?.getEquipment(slot)).reduce((sum, stack) => sum + level(stack, "protection") + 2 * level(stack, "projectile_protection"), 0), resists = player.getEffect("resistance");
  return through(damage, armor, hard) * (1 - Math.min(0.8, ward * 0.04)) * (resists ? 1 - Math.min(1, 0.2 * (resists.amplifier + 1)) : 1);
}
onDamage("Geschosse des Heers", 4, hit => {
  const shot = shotOf(hit.projectile);
  if (!shot) return;
  if (hit.target.id === shot.by.id || allied(shot.by.side, sideOf(hit.target))) hit.cancel = true;
  else if (hit.target.typeId !== "minecraft:player") hit.amount = shot.amount;
  else {
    const amount = difficulty(shot.amount);                                // (bei Hieben rechnet das Spiel die Schwierigkeit selbst dazu)
    hit.amount = amount * lets(hit.target, amount);
  }
});
