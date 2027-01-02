// Die sieben eigenen Tränke: trinken, werfen, als Wolke stehen lassen. Bedrock kennt keine eigenen Trankarten, darum trägt jeder Gegenstand seine
// Wirkung selbst: "kingdomsatwar:potion" (trinken) und "kingdomsatwar:throw_potion" (werfen) mit { effect, ticks, level, lingering }.
//
//   splash(dimension, ort, werte, werfer)     Wurftrank: je näher, desto länger (vier Blöcke weit)
//   linger(dimension, ort, werte, werfer)     Wolke: drei Blöcke weit, dreißig Sekunden, jede Wirkung kostet sie einen halben Block
import { system, world } from "@minecraft/server";
import { POTIONS } from "../data/shots.js";
import { ask, emit } from "../core/bus.js";
import { around } from "../core/combat.js";
import { item } from "../core/components.js";
import { apply, COLORS } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { momentum } from "../core/riding.js";
import { stat } from "../core/stats.js";
import { every, guard } from "../core/time.js";
import { add, mul } from "../core/vec.js";

const SHOT = "kingdomsatwar:thrown_potion";
const colorOf = ({ effect }) => {
  const [red, green, blue] = COLORS[effect] ?? [1, 1, 1];
  return { color: { red, green, blue } };
};

/** Wie lange ein Trank bei diesem Wesen wirkt: Die Härte der Welt kürzt alle, getrunkene verlängert die Trankkunde (`bonus`). */
const lasting = (entity, ticks, bonus = 0) => Math.round(ticks * ask("potion_time", { player: entity, bonus }, 1 + bonus));

/** Abstand eines Orts von einem Körper (nicht von seinen Füßen), wie Java ihn misst. */
function gap(entity, at) {
  const { center, extent } = entity.getAABB();
  const side = axis => Math.max(0, Math.abs(at[axis] - center[axis]) - extent[axis] - 0.3);
  return Math.hypot(side("x"), side("y"), side("z"));
}

function puff(dimension, at, values, count, wide) {
  const color = colorOf(values);
  for (let i = 0; i < count; i++) {
    const a = Math.random() * Math.PI * 2, r = Math.sqrt(Math.random()) * wide;
    particle(dimension, "kingdomsatwar:effect", { x: at.x + Math.cos(a) * r, y: at.y + 0.1 + Math.random() * 0.3, z: at.z + Math.sin(a) * r }, color);
  }
}

export function splash(dimension, at, values) {
  sound(dimension, "random.glass", at);
  puff(dimension, at, values, 24, 2.2);
  for (const entity of around(dimension, at, 6)) {
    const distance = gap(entity, at);
    const ticks = lasting(entity, (1 - distance / 4) * values.ticks);
    if (distance < 4 && ticks > 20) apply(entity, values.effect, ticks, values.level);
  }
}

/** { dimension, at, values, radius, until, next: Map(Kennung -> Tick, ab dem sie wieder wirkt) } */
const clouds = [];
export function linger(dimension, at, values) {
  sound(dimension, "random.glass", at);
  clouds.push({ dimension, at, values, radius: 3, begins: system.currentTick + 10, until: system.currentTick + 600, next: new Map() });
}

every(5, () => {
  const now = system.currentTick;
  for (let i = clouds.length - 1; i >= 0; i--) {
    const cloud = clouds[i];
    if (now < cloud.begins) continue;
    cloud.radius -= 3 / 600 * 5;
    puff(cloud.dimension, cloud.at, cloud.values, 5, cloud.radius);
    for (const entity of around(cloud.dimension, cloud.at, cloud.radius + 0.5)) {
      if (cloud.radius < 0.5) break;
      if ((cloud.next.get(entity.id) ?? 0) > now || Math.abs(entity.location.y - cloud.at.y) > 1.2) continue;
      cloud.next.set(entity.id, now + 20);
      apply(entity, cloud.values.effect, lasting(entity, cloud.values.ticks / 4), cloud.values.level);
      cloud.radius -= 0.5;
    }
    if (now >= cloud.until || cloud.radius < 0.5) clouds.splice(i, 1);
  }
}, "Trankwolken");

item("kingdomsatwar:potion", {
  onConsume({ source }, { params }) {
    if (source?.typeId !== "minecraft:player") return;
    apply(source, params.effect, lasting(source, params.ticks, stat(source, "potion_time")), params.level);      // Trankkunde (Talent)
    emit("potion_drunk", { player: source, effect: params.effect });
  },
});

/** Geworfene Tränke im Flug: Kennung -> Werte (sie verschwinden beim Aufprall, bevor man sie fragen kann). */
const flying = new Map();
item("kingdomsatwar:throw_potion", {
  onUse({ source: player, itemStack }, { params }) {
    const free = player.getGameMode() === "Creative", hand = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand");
    if (!free && hand.typeId !== itemStack.typeId) return;          // (im selben Augenblick weitergesprungen: Er wirft nicht – sonst flöge einer, den niemand bezahlt)
    const look = player.getViewDirection(), from = add(player.getHeadLocation(), mul(look, 0.3));
    const shot = player.dimension.spawnEntity(SHOT, from), flight = shot.getComponent("minecraft:projectile");
    const name = `${params.lingering ? "lingering" : "splash"}_potion_${params.effect}`;
    shot.setProperty("kingdomsatwar:look", Math.max(0, POTIONS.indexOf(name)));
    flight.owner = player;
    flying.set(shot.id, { ...params });
    // zwanzig Grad steiler als der Blick, wie in Java
    const flat = Math.hypot(look.x, look.z) || 1e-6, tilt = Math.min(Math.PI / 2, Math.atan2(look.y, flat) + Math.PI / 9), c = Math.cos(tilt) / flat;
    flight.shoot(add(mul({ x: look.x * c, y: Math.sin(tilt), z: look.z * c }, 0.5), momentum(player)), { uncertainty: 1 });
    sound(player.dimension, "random.bow", from, { volume: 0.5, pitch: 0.4 + Math.random() * 0.1 });
    if (free) return;
    if (hand.amount > 1) hand.amount--;
    else hand.setItem();
  },
});

const land = guard("Wurftrank", event => {
  const values = flying.get(event.projectile?.id);
  if (!values) return;
  flying.delete(event.projectile.id);
  (values.lingering ? linger : splash)(event.dimension, event.location, values);
});
world.afterEvents.projectileHitEntity.subscribe(land);
world.afterEvents.projectileHitBlock.subscribe(guard("Tränke", land));
