// Die vier Schilde der Waffenkammer. Decken kann in Bedrock nur Minecrafts eigener Schild; unsere decken, wenn ihr Träger schleicht oder reitet – dann hebt er sie
// auch sichtbar (rp/attachables; aus den eigenen Augen nur geduckt, im Sattel nähme er ihm die Sicht). Rundschild: wer im richtigen Augenblick schleicht, pariert. Drachenschild: wer dagegen schlägt, brennt.
// Turmschild: deckt auch die Flanken. Spiegelschild: Geschosse fliegen dorthin, wohin er schaut. Zahlen aus ArmoryShields.
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { afterDamage, onDamage } from "../core/damage.js";
import { ahead } from "../core/lag.js";
import { actionbar, t } from "../core/text.js";
import { soon } from "../core/time.js";
import { raises } from "../mobs/shield.js";
import { whileWorn } from "./armor.js";
import { hasRings } from "./creator.js";
import { away, body, burn, eyes, fx, gear, inflict, isPlayer, ready, short, snd, wear } from "./lib.js";
import { breakShield } from "./blades.js";

/** Hebezeit (Ticks), Deckung nach jeder Seite (Grad), Abnutzung je Punkt */
const KINDS = {
  steel_buckler: { raise: 2, angle: 90, wear: 1 }, dragon_shield: { raise: 5, angle: 90, wear: 1 }, tower_shield: { raise: 8, angle: 135, wear: 0.5 }, mirror_shield: { raise: 5, angle: 90, wear: 1 },
};
const PARRY = 7;
/** Was ein Schild aufhält: Hiebe, Geschosse, Explosionen – kein Zauber, kein Sturz, kein Feuer. */
const STOPS = new Set(["entityAttack", "projectile", "entityExplosion", "blockExplosion", "ramAttack", "maceSmash", "fireworks"]);

/** Seit wann ein Träger ihn hebt (Tick), nur wer gerade schleicht oder reitet. */
const since = new Map();
const carries = own => !!(KINDS[own.main] || KINDS[own.off]);
whileWorn("Schilde", 1, carries, player => {
  if (!raises(player)) since.delete(player.id);
  else if (!since.has(player.id)) since.set(player.id, system.currentTick);
}, player => since.delete(player.id));
world.afterEvents.playerLeave.subscribe(({ playerId }) => since.delete(playerId));

// Einmal je Sitzung sagen wir, wie man ihn hebt
whileWorn("Schildhinweis", 40, carries, player => {
  if (!raises(player) && ready(player, "shield_hint", 72000)) actionbar(player, "§7", t("kaw.ausruestung.shield"));
});

/** Der Schild, mit dem er gerade deckt: { name, slot, held (Ticks oben) } */
export function blocking(player) {
  if (!raises(player) || player.getItemCooldown("shield") > 0) return undefined;
  const place = gear(player);
  for (const slot of ["Offhand", "Mainhand"]) {
    const name = short(place.getEquipment(slot)?.typeId), kind = KINDS[name];
    if (!kind) continue;
    // (über einen Realm kommt das Ducken später an, als er es tat – bei einem Hieb, der darauf nicht gewartet hat, ist der Schild auf seinem Bild also längst oben)
    const held = system.currentTick - (since.get(player.id) ?? system.currentTick);
    if (held >= kind.raise - ahead(player)) return { name, slot, held, ...kind };
  }
  return undefined;
}
/** Steht `at` so weit vorn, dass der Schild es abfängt? */
function covers(player, at, angle) {
  const x = at.x - player.location.x, z = at.z - player.location.z, long = Math.hypot(x, z);
  if (long < 1e-2) return true;
  const yaw = player.getRotation().y * Math.PI / 180;
  return (-Math.sin(yaw) * x + Math.cos(yaw) * z) / long > Math.cos(angle * Math.PI / 180);
}

/** Schickt ein Geschoss zurück: Das getroffene ist fort, ein gleiches fliegt los und gehört nun ihm. */
export function sendBack(player, shot, dir, least) {
  try {
    const from = eyes(player), { dimension } = player, speed = Math.max(least, shot.speed * 1.1);
    if (shot.entity.isValid) shot.entity.remove();
    const back = dimension.spawnEntity(shot.type, { x: from.x + dir.x * 1.1, y: from.y - 0.2 + dir.y * 1.1, z: from.z + dir.z * 1.1 });
    const flight = back.getComponent("minecraft:projectile");
    if (!flight) return void back.remove();
    // (es bleibt, was es war: der Speer des Werfers mit Namen und Verzauberungen, nicht der, den der Träger zuletzt selbst warf – items/shots.js)
    for (const [id, value] of Object.entries({ ...shot.own, "kaw:back": true })) back.setDynamicProperty(id, value);
    flight.owner = player;
    flight.shoot({ x: dir.x * speed, y: dir.y * speed, z: dir.z * speed });
  } catch {
    // Dieses Geschoss lässt sich nicht nachbilden; abgewehrt ist es trotzdem
  }
}
const seen = projectile => {
  const v = projectile.getVelocity();
  return { entity: projectile, type: projectile.typeId, speed: Math.hypot(v.x, v.y, v.z), own: Object.fromEntries(projectile.getDynamicPropertyIds().map(id => [id, projectile.getDynamicProperty(id)])) };
};

onDamage("Schilde", 130, hit => {
  const { target: player, attacker, projectile, amount } = hit;
  if (!isPlayer(player) || amount <= 0 || !STOPS.has(hit.cause)) return;
  const shield = blocking(player), source = projectile ?? attacker;
  if (shield && source && covers(player, source.location, shield.angle)) {
    hit.cancel = true;
    const shot = shield.name === "mirror_shield" && projectile ? seen(projectile) : undefined, look = player.getViewDirection(), weapon = hit.melee ? hit.weapon : undefined;
    soon(() => player.isValid && block(player, shield, { attacker, shot, look, amount, weapon, melee: hit.melee }), "Schild");
    return;
  }
  // Die Augenringe des Schöpfers: Manches Geschoss prallt ab und fliegt zu dem zurück, der es schoss
  if (projectile && projectile.getComponent("minecraft:projectile")?.owner?.id !== player.id && hasRings(player) && Math.random() < 0.3) {
    hit.cancel = true;
    const shot = seen(projectile), from = eyes(player), to = attacker && attacker.id !== player.id ? eyes(attacker) : undefined, at = { ...projectile.location };
    const back = to ? { x: to.x - from.x, y: to.y - from.y, z: to.z - from.z } : player.getViewDirection(), long = Math.hypot(back.x, back.y, back.z) || 1;
    soon(() => {
      if (!player.isValid) return;
      sendBack(player, shot, { x: back.x / long, y: back.y / long, z: back.z / long }, 0.8);
      fx(player.dimension, "kingdomsatwar:divine_spark", at, 14, 0.3, 0.12);
      fx(player.dimension, "ELECTRIC_SPARK", at, 6, 0.2, 0.2);
      snd(player.dimension, "AMETHYST_BLOCK_RESONATE", player.location, 1.2, 1.5);
    }, "Augenringe");
  }
});

/** Ein abgefangener Treffer: Klang, Abnutzung und was der Schild besonderes kann. */
function block(player, shield, { attacker, shot, look, amount, weapon, melee }) {
  const { dimension } = player, front = { x: player.location.x + look.x * 0.7, y: player.location.y + 1.1, z: player.location.z + look.z * 0.7 };
  snd(dimension, "SHIELD_BLOCK", player.location, 1, 0.8 + Math.random() * 0.4);
  if (amount >= 3) wear(player, 1 + Math.floor(amount * shield.wear), shield.slot);
  emit("blocked", { player, attacker, amount, shield: shield.name });
  if (shot) {
    sendBack(player, shot, look, 1.1);
    wear(player, 1, shield.slot);
    fx(dimension, "END_ROD", front, 10, 0.15, 0.08);
    fx(dimension, "REVERSE_PORTAL", front, 12, 0.2, 0.05);
    snd(dimension, "AMETHYST_BLOCK_HIT", player.location, 1.2, 1.6);
    return;
  }
  if (!melee || !attacker?.isValid || !alive(attacker)) return;
  if (weapon) breakShield(player, weapon);
  if (shield.name === "steel_buckler" && shield.held <= shield.raise + PARRY) {
    away(attacker, player.location, 1.1, 0.35, look);
    inflict(attacker, "weakness", 60);
    inflict(attacker, "slowness", 20, 2);
    fx(dimension, "CRIT", front, 16, 0.22, 0.35);
    fx(dimension, "ELECTRIC_SPARK", front, 8, 0.17, 0.2);
    snd(dimension, "ANVIL_LAND", player.location, 0.35, 1.9);
    snd(dimension, "SHIELD_BLOCK", player.location, 1, 1.4);
    emit("parried", { player, attacker });
    return;
  }
  away(attacker, player.location, 0.4, 0.1, look);
  if (shield.name === "dragon_shield") {
    burn(attacker, 4);
    fx(dimension, "FLAME", body(attacker), 14, { x: 0.3, y: 0.4, z: 0.3 }, 0.03);
    fx(dimension, "LAVA", body(attacker), 2, 0.2);
    snd(dimension, "FIRECHARGE_USE", player.location, 0.6, 1.2);
  }
}

// Auch der Schild von Minecraft: Unsere schweren Waffen schlagen ihn beiseite (das Spiel meldet einen geblockten Hieb als Treffer ohne Schaden)
afterDamage("Schildbrecher", hit => {
  if (hit.melee && !hit.scripted && isPlayer(hit.target) && isPlayer(hit.attacker) && hit.target.isSneaking && hit.amount === 0) breakShield(hit.target, hit.weapon);
});
