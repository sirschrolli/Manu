// Die Stechpuppe (Java: knight/QuintainEntity): ein Pfosten, oben ein drehbarer Querbalken – an einem Ende ein Schild, am anderen ein Sandsack. Wer den Schild
// im Galopp mit eingelegter Lanze trifft, bringt den Balken zum Kreisen: je mehr Wucht, desto schneller, und desto besser die Wertung. Wer zu langsam ist oder
// nur zuschlägt, den holt nach einer knappen Sekunde der Sandsack ein – aus dem Sattel, wer reitet. Schleichend geschlagen fällt sie um und lässt sich aufheben.
//
// Wie der Balken ausläuft, rechnet das Spiel jedes Betrachters selbst (tools/kaw/tourney.py); hier zählt nur, wann und wie hart gestoßen wurde.
import { ItemStack, system } from "@minecraft/server";
import { emit } from "../../core/bus.js";
import { alive, hurt, push } from "../../core/combat.js";
import { item } from "../../core/components.js";
import { onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { mountBelow } from "../../core/riding.js";
import { actionbar, join, t } from "../../core/text.js";
import { later, soon } from "../../core/time.js";
import { consume } from "../touch.js";
import { couched, isSpear, mountOf, speedOf } from "./couch.js";
import { splinter } from "./riding.js";

const PUPPET = "kingdomsatwar:quintain", ARM = 0.55, SLOW = 22, BAG = 14, BAG_REACH = 3;
/** Ab dieser Wucht ein Treffer, ein guter Stoß, ein Meisterstoß. */
export const RATINGS = [["weak", 0, "§c"], ["hit", 8, "§f"], ["good", 13, "§6"], ["master", 18, "§6§l"]];
export const rate = force => RATINGS.reduce((n, [, from], i) => (force >= from ? i : n), 0);
/** Die Wucht eines Stoßes wie in Java: Schaden der Waffe und 1,3 je Block in der Sekunde – eine Lanze trifft erst, wenn das Ross schneller läuft als ein Mensch. */
export const forceOf = (speed, base = 4) => (speed < 7.5 ? 0 : base + Math.floor(speed * 1.3));

/** Wo der Schild sitzt, waagerecht vom Pfosten aus: in Ruhe rechts der Puppe, vom Reiter aus links. */
export const shieldAt = puppet => {
  const a = (puppet.getRotation().y + 90) * Math.PI / 180;
  return { x: -Math.sin(a) * ARM, z: Math.cos(a) * ARM };
};
export function strike(puppet, attacker, rating, force) {
  const { dimension, location: p } = puppet, look = attacker.getViewDirection(), shield = shieldAt(puppet), way = shield.x * look.z - shield.z * look.x >= 0 ? 1 : -1;
  puppet.setProperty("kingdomsatwar:impulse", way * (rating ? Math.max(18, Math.min(48, force * 2)) : SLOW));
  puppet.setProperty("kingdomsatwar:strikes", ((puppet.getProperty("kingdomsatwar:strikes") ?? 0) + 1) % 32);
  const at = { x: p.x + shield.x, y: p.y + 2.1, z: p.z + shield.z };
  sound(dimension, "item.shield.block", at, { volume: 1, pitch: rating ? 0.9 + 0.05 * rating : 0.8 });
  sound(dimension, "mob.zombie.wood", at, { volume: rating ? 0.55 : 0.3, pitch: 1.2 });
  if (rating === 3) {
    sound(dimension, "game.player.attack.strong", at, { volume: 1, pitch: 1.2 });
    particle(dimension, "crit", at, { count: 16, spread: 0.3, speed: 0.25 });
  }
  if (rating >= 2) splinter(dimension, at);
  if (!rating) later(BAG, () => smack(puppet, attacker), "Sandsack");
  if (attacker.typeId !== "minecraft:player") return;
  const [name, , color] = RATINGS[rating];
  actionbar(attacker, color, t(`quintain.kingdomsatwar.${name}`, Math.round(force)));
  if (rating === 3) emit("feat", { player: attacker, id: "kingdoms/master_thrust" });
}
/** Der Sandsack trifft, wer noch in der Nähe steht: aus dem Sattel und ein Stück weg vom Pfosten, ein halbes Herz. */
function smack(puppet, victim) {
  if (!puppet.isValid || !victim.isValid || !alive(victim)) return;
  const p = puppet.location, q = victim.location, { dimension } = victim;
  if (Math.hypot(p.x - q.x, p.z - q.z) >= BAG_REACH || Math.abs(p.y - q.y) >= 3) return;
  mountBelow(victim)?.getComponent("minecraft:rideable")?.ejectRider(victim);
  hurt(victim, 1, undefined, "contact");
  soon(() => victim.isValid && push(victim, p, 0.8, 0.3), "Sandsack");
  const at = { x: q.x, y: q.y + 1.2, z: q.z };
  sound(dimension, "game.player.attack.strong", at, { volume: 1, pitch: 0.6 });
  sound(dimension, "dig.cloth", at, { volume: 1, pitch: 0.7 });
  particle(dimension, "block", at, { block: "minecraft:sand", count: 14, spread: 0.25, speed: 0.05 });
  if (victim.typeId === "minecraft:player") actionbar(victim, "§c", t("quintain.kingdomsatwar.sandbag"));
}
function knockDown(puppet, drop) {
  const { dimension, location: p } = puppet;
  if (drop) dimension.spawnItem(new ItemStack(PUPPET), { x: p.x, y: p.y + 0.5, z: p.z });
  sound(dimension, "mob.armor_stand.break", p, { volume: 1, pitch: 0.8 });
  particle(dimension, "block", { x: p.x, y: p.y + 1.3, z: p.z }, { block: "minecraft:spruce_planks", count: 24, spread: { x: 0.3, y: 0.8, z: 0.3 }, speed: 0.05 });
  puppet.remove();
}
const LETHAL = new Set(["void", "selfDestruct", "override"]), struck = new Map();
onDamage("Stechpuppe", 2, hit => {
  if (hit.target.typeId !== PUPPET || LETHAL.has(hit.cause)) return;
  hit.cancel = true;
  const { target: puppet, attacker, weapon, amount } = hit, now = system.currentTick;
  if (struck.get(puppet.id) > now) return;                                // die Lanze steckt noch darin: ein Stoß, nicht zehn
  struck.set(puppet.id, now + 10);
  if (struck.size > 40) for (const [id, until] of struck) if (until < now) struck.delete(id);
  if (/xplosion/.test(hit.cause)) return void soon(() => puppet.isValid && knockDown(puppet, true), "Stechpuppe");
  if (!attacker || hit.projectile) return;
  soon(() => {
    if (!puppet.isValid || !attacker.isValid) return;
    if (attacker.typeId === "minecraft:player" && attacker.isSneaking && !mountBelow(attacker)) return void knockDown(puppet, attacker.getGameMode() !== "Creative");
    const charge = attacker.typeId === "minecraft:player" && isSpear(weapon) && couched(attacker) >= 0, force = charge ? Math.max(mountOf(attacker) ? forceOf(speedOf(attacker)) : 0, amount) : amount;
    strike(puppet, attacker, charge ? rate(force) : 0, force);
  }, "Stechpuppe");
});

/** Aufstellen wie einen Rüstungsständer, den Schild zum Spieler, in Schritten von 45 Grad. */
export function plant(dimension, at, yaw = 0) {
  const puppet = dimension.spawnEntity(PUPPET, at, { initialRotation: yaw, initialPersistence: true });
  puppet.setRotation({ x: 0, y: yaw });
  sound(dimension, "mob.armor_stand.place", at, { volume: 0.75, pitch: 0.8 });
  return puppet;
}
item("kingdomsatwar:quintain", {
  onUseOn({ source: player, block, blockFace }) {
    if (player?.typeId !== "minecraft:player" || blockFace === "Down") return;
    const step = { Up: [0, 1, 0], North: [0, 0, -1], South: [0, 0, 1], East: [1, 0, 0], West: [-1, 0, 0] }[blockFace], { location: b, dimension } = block, at = { x: b.x + step[0], y: b.y + step[1], z: b.z + step[2] };
    for (let h = 0; h < 3; h++) if (!dimension.getBlock({ ...at, y: at.y + h })?.isAir) return void actionbar(player, "§c", join(t("kaw.war.quintain.no_room")));
    const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 };
    if (dimension.getEntities({ location: spot, maxDistance: 1.2 }).some(e => e.id !== player.id && e.typeId !== "minecraft:item")) return void actionbar(player, "§c", join(t("kaw.war.quintain.no_room")));
    plant(dimension, spot, Math.floor((player.getRotation().y - 180 + 22.5) / 45) * 45);
    consume(player);
  },
});
