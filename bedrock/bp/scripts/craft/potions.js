// Die sieben eigenen Tränke: trinken, werfen, verweilen lassen. Was sie bewirken, steht in core/effects.js. Regeln wie bei den Tränken von Minecraft
// (Wurftrank: vier Blöcke, zum Rand hin kürzer; Verweiltrank: eine halbe Minute lang eine Wolke, die mit jedem Betreten kleiner wird).
import { world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { item } from "../core/components.js";
import { apply, COLORS } from "../core/effects.js";
import { particle, sound } from "../core/fx.js";
import { stat } from "../core/stats.js";
import { every, guard } from "../core/time.js";
import { rand } from "../core/vec.js";
import { spend } from "./bag.js";

/** Reihenfolge der Bilder von kingdomsatwar:thrown_potion (danach dieselben als Verweiltrank). */
const LOOKS = ["deep_breath", "stone_skin", "chaos_frenzy", "star_stride", "fae_fortune", "ember_skin", "purification"];
const plain = id => id.replace(/^\w+:/, "");
const tint = id => {
  const [red, green, blue] = COLORS[plain(id)] ?? [0.7, 0.7, 1];
  return { "variable.color": { red, green, blue } };
};

/** Trinken; Trankkunde (Talent) macht es länger. */
export function drink(player, { effect, ticks, level = 0 }) {
  apply(player, effect, Math.round(ticks * (1 + stat(player, "potion_time"))), level);
  emit("potion_drunk", { player, effect });
}
item("kingdomsatwar:potion", {
  onConsume({ source }, { params }) {
    if (source?.typeId === "minecraft:player") drink(source, params);
  },
});

// ------------------------------------------------------------------------------------------- Werfen
const flying = new Map();
export function toss(player, potion) {
  const view = player.getViewDirection(), head = player.getHeadLocation(), dimension = player.dimension;
  const flask = dimension.spawnEntity("kingdomsatwar:thrown_potion", { x: head.x + view.x * 0.4, y: head.y - 0.1, z: head.z + view.z * 0.4 });
  flask.setProperty("kingdomsatwar:look", Math.max(0, LOOKS.indexOf(plain(potion.effect))) + (potion.lingering ? 7 : 0));
  const flight = flask.getComponent("minecraft:projectile");
  flight.owner = player;
  flight.shoot({ x: view.x * 0.55, y: view.y * 0.55 + 0.17, z: view.z * 0.55 });
  flying.set(flask.id, { ...potion, thrower: player });
  sound(dimension, "random.bow", head, { volume: 0.5, pitch: rand(0.4, 0.5) });
  return flask;
}
item("kingdomsatwar:throw_potion", {
  onUse({ source, itemStack }, { params }) {
    if (!itemStack || !source?.isValid) return;
    toss(source, params);
    spend(source);
  },
});

/** Alle Lebewesen in der Wolke eines Wurftranks bekommen die Wirkung, in der Mitte ganz, am Rand kaum. */
export function burst(dimension, at, { effect, ticks, level = 0, lingering }, struck) {
  sound(dimension, "random.glass", at);
  for (let i = 0; i < 24; i++) particle(dimension, "kingdomsatwar:effect", { x: at.x + rand(-1.6, 1.6), y: at.y + rand(0, 0.9), z: at.z + rand(-1.6, 1.6) }, tint(effect));
  if (lingering) {
    clouds.push({ dimension, at: { ...at }, effect, ticks: Math.round(ticks / 4), level, radius: 3, until: 600, seen: new Map() });
    return;
  }
  for (const entity of dimension.getEntities({ location: at, maxDistance: 4.5 })) {
    if (!entity.getComponent("minecraft:health") || !alive(entity)) continue;
    const far = Math.hypot(entity.location.x - at.x, entity.location.y - at.y, entity.location.z - at.z), share = entity.id === struck?.id ? 1 : 1 - far / 4;
    if (share > 0 && ticks * share > 20) apply(entity, effect, Math.round(ticks * share), level);
  }
}
const land = ({ projectile, location, dimension }, struck) => {
  const potion = flying.get(projectile?.id);
  if (!potion) return;
  flying.delete(projectile.id);
  burst(dimension, location, potion, struck);
  if (projectile.isValid) projectile.remove();
};
world.afterEvents.projectileHitBlock.subscribe(guard("Wurftrank", event => land(event)));
world.afterEvents.projectileHitEntity.subscribe(guard("Wurftrank", event => land(event, event.getEntityHit()?.entity)));

/** Die Wolken der Verweiltränke. */
const clouds = [];
every(10, () => {
  for (let i = clouds.length - 1; i >= 0; i--) {
    const c = clouds[i];
    c.until -= 10;
    c.radius -= 0.025;
    if (c.until <= 0 || c.radius < 0.5) {
      clouds.splice(i, 1);
      continue;
    }
    for (let n = 0; n < 6; n++) {
      const a = rand(0, Math.PI * 2), r = Math.sqrt(Math.random()) * c.radius;
      particle(c.dimension, "kingdomsatwar:effect", { x: c.at.x + Math.cos(a) * r, y: c.at.y + rand(0.05, 0.35), z: c.at.z + Math.sin(a) * r }, tint(c.effect));
    }
    let inside = [];
    try {
      inside = c.dimension.getEntities({ location: c.at, maxDistance: c.radius + 0.5 });
    } catch {
      // nicht geladen
    }
    for (const entity of inside) {
      if (!entity.getComponent("minecraft:health") || !alive(entity) || (c.seen.get(entity.id) ?? 0) > c.until) continue;
      c.seen.set(entity.id, c.until - 20);
      apply(entity, c.effect, c.ticks, c.level);
      c.radius -= 0.5;
    }
  }
}, "Trankwolken");
