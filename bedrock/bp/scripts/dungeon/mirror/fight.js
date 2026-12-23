// Wie Spiegelbilder kämpfen: Jedes schlägt, schießt oder wirft mit dem, was es führt – und verwunden kann es nur, wer mit demselben Gegenstand zuschlägt
// (mit leeren Händen nur leere Hände). Ein Schatten („Doppelgänger“, „Gefallene Schatten“) ist verwundbar wie jeder andere.
import { system, world } from "@minecraft/server";

import { onDamage } from "../../core/damage.js";
import { particle, sound } from "../../core/fx.js";
import { t, actionbar } from "../../core/text.js";
import { guard } from "../../core/time.js";
import { TAG } from "../tags.js";
import { inGerman } from "../words.js";
import { dress, heldBy, mirrorWriting } from "./image.js";

const IMAGE = "kingdomsatwar:mirror_image", SHADE = "kaw_schatten";
const isImage = entity => entity?.isValid && entity.typeId === IMAGE;
/** Pfeile und Dreizack treffen mindestens so hart (Bogen und Armbrust haben keinen Hiebschaden). */
const SHOT = 6, FIST = 2;

/**
 * Ein Spiegelbild dieses Spielers mit diesem Gegenstand; `shade`: sein Schatten (verwundbar). Leben hat es so viel wie der Spieler, mindestens zwanzig.
 */
export function image(dimension, at, player, item, { shade = false, tags = [], yaw = 0 } = {}) {
  const made = dimension.spawnEntity(IMAGE, at, { initialPersistence: true, initialRotation: yaw });
  if (shade) made.addTag(SHADE);
  for (const tag of tags) made.addTag(tag);
  made.nameTag = shade ? (inGerman() ? `Schatten von ${player.name}` : `${player.name}'s Shade`) : mirrorWriting(player.name);
  dress(made, player, item);
  const life = made.getComponent("minecraft:health"), want = Math.max(20, player.getComponent("minecraft:health").effectiveMax);
  // (sein Verhalten gibt ihm Leben genug; mehr als das des Spielers hat es nie)
  life.setCurrentValue(Math.min(life.effectiveMax, want));
  return made;
}
/** Der Schatten des Spielers tritt ihm entgegen (Doppelgänger, Spiegelbande, Gefallene Schatten). */
export function shade(dungeon, player, at) {
  const { x, z } = player.location, made = image(dungeon.dimension, at, player, player.getComponent("minecraft:equippable").getEquipment("Mainhand"),
    { shade: true, tags: [TAG.mob, TAG.extra], yaw: (Math.atan2(at.x - x, z - at.z) * 180) / Math.PI });
  particle(dungeon.dimension, "squid_ink", { ...at, y: at.y + 1 }, { count: 30, spread: { x: 0.3, y: 0.6, z: 0.3 }, speed: 0.05 });
  sound(dungeon.dimension, "WITHER_AMBIENT", at, { volume: 0.8, pitch: 0.7 });
  return made;
}

/** Verwundet ihn dieser Gegenstand? Nur derselbe, den er selbst führt. */
export const matches = (foe, stack) => (heldBy(foe) ?? "") === (stack?.typeId ?? "");
const hinted = new Map();
onDamage("Spiegelbild", 201, hit => {
  const { target, attacker } = hit;
  if (!isImage(target) || target.hasTag(SHADE) || target.getDynamicProperty("kaw:owner") || hit.cause === "override" || hit.cause === "void") return;
  const player = attacker?.typeId === "minecraft:player" ? attacker : undefined;
  if (player && matches(target, hit.weapon)) return;
  hit.cancel = true;
  if (!player) return;
  const { dimension, location: at } = target;
  system.run(() => {
    sound(dimension, "kingdomsatwar:entity.mirror_image.hurt", at, { volume: 0.8, pitch: 1.5 });
    particle(dimension, "block", { ...at, y: at.y + 1.2 }, { block: "minecraft:glass", count: 8, spread: { x: 0.25, y: 0.4, z: 0.25 } });
    if (!player.isValid || !target.isValid || system.currentTick - (hinted.get(target.id) ?? -30) < 30) return;
    hinted.set(target.id, system.currentTick);
    const own = heldBy(target);
    actionbar(player, "§u", t("message.kingdomsatwar.mirror_image.immune", own ? nameOf(own) : t("message.kingdomsatwar.mirror_image.bare_hands")));
  });
});
/** Der Name eines Gegenstands nach seiner Kennung. */
const nameOf = id => (id.startsWith("minecraft:") ? { translate: `item.${id.slice(10)}.name` } : { translate: `item.${id}` });
// Es trifft so hart wie der Gegenstand, den es führt
onDamage("Hieb eines Spiegelbilds", 12, hit => {
  if (!isImage(hit.attacker) || hit.attacker.getDynamicProperty("kaw:owner")) return;
  const damage = hit.attacker.getDynamicProperty("kaw:schaden");
  if (damage) hit.amount = Math.max(damage, hit.projectile ? SHOT : FIST);
});
world.afterEvents.entityDie.subscribe(guard("Spiegelbild zerspringt", ({ deadEntity: foe }) => {
  if (foe.typeId !== IMAGE || !foe.isValid) return;
  hinted.delete(foe.id);
  const at = { ...foe.location, y: foe.location.y + 0.9 };
  particle(foe.dimension, "block", at, { block: "minecraft:glass", count: 60, spread: { x: 0.35, y: 0.8, z: 0.35 }, speed: 0.1 });
  particle(foe.dimension, "end_rod", at, { count: 16, spread: { x: 0.3, y: 0.7, z: 0.3 }, speed: 0.05 });
}));
export { IMAGE };
