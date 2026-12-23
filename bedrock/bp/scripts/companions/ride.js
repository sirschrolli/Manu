// Fliegende Reittiere (Drachen, Greif). Gelenkt wird mit dem Blick: Vorwärts fliegt dorthin, wohin der Reiter schaut – die Bewegung selbst rechnet
// das Spiel des Reiters (free_camera_controlled), darum ruckelt nichts. Von hier kommen Schwung, Sturzflug, Abheben, Sinken und Landen:
//   Springen           abheben, in der Luft steigen
//   Ducken             in der Luft sinken; am Boden absteigen (in der Luft kann man nicht aus Versehen abspringen)
//   hinab schauen      Sturzflug, schneller
//   Boden berühren     landen
// Wer doch in der Luft aus dem Sattel kommt (Tod des Tiers, Ausloggen), sinkt sanft und nimmt keinen Schaden.
import { InputPermissionCategory, world } from "@minecraft/server";
import { onDamage } from "../core/damage.js";
import { particle, sound } from "../core/fx.js";
import { onJoin } from "../core/stats.js";
import { every, guard, later, report } from "../core/time.js";
import { clamp, facing, len } from "../core/vec.js";
import { mountBelow } from "../core/riding.js";
import { t, tell } from "../core/text.js";
import { keys, onPress, touches } from "./inputs.js";
import { groundAt, onFloor } from "./wings.js";

/** Kennung -> { may(tier, spieler), canFly(tier), lage(tier, "ridden"|"ridden_air"|"ridden_sinking"|undefined), speed(tier), size(tier), flap, tick(tier, reiter, stand), on(tier, reiter), off(tier, reiter, inDerLuft) } */
const kinds = new Map();
/** Wesen -> { entity, kind, rider, air, pace, flight, touch, speed } */
const mounts = new Map();

export function flyingMount(ids, kind) {
  for (const id of [ids].flat()) kinds.set(id, kind);
}
export const mountOf = entity => mounts.get(entity?.id);
export const riderOf = entity => mounts.get(entity?.id)?.rider;
/** Worauf ein Spieler gerade reitet (oder nichts). */
export const ridingOn = player => mountBelow(player);
export const passengers = entity => (entity.isValid ? entity.getComponent("minecraft:rideable")?.getRiders() ?? [] : []);

/** Setzt einen Spieler in den Sattel. */
export const mountUp = (entity, player) => entity.getComponent("minecraft:rideable")?.addRider(player) ?? false;

// ------------------------------------------------------------------------------------------- Sicher bleiben
const LOCKED = "kaw:saddled";
const TIP = "kaw:camera_tip";
/** Am Handy gibt es keine Taste für den Blick von hinten: Einmal erfährt jeder Flugreiter, wo er ihn einschaltet (die Wörter sind die des Spiels). */
function cameraTip(player) {
  if (player.getDynamicProperty(TIP)) return;
  player.setDynamicProperty(TIP, true);
  later(100, () => {
    if (player.isValid) tell(player, "§7", t("kaw.begleiter.camera_tip", ...["options.category.graphics", "options.thirdperson", "options.thirdperson.thirdpersonback"].map(translate => ({ translate }))));
  }, "Blick von hinten");
}
/** In der Luft ist Absteigen gesperrt; die Sperre merkt sich der Spieler, damit sie auch nach einem Absturz des Spiels wieder aufgeht. */
function lock(player, on) {
  if (!player.isValid) return;
  player.inputPermissions.setPermissionCategory(InputPermissionCategory.Dismount, !on);
  player.setDynamicProperty(LOCKED, on || undefined);
}
const falling = new Map();
/** Sanft zu Boden: höchstens eine Minute lang, bis der Spieler steht. */
export function safeFall(player) {
  if (!player.isValid || falling.has(player.id)) return;
  falling.set(player.id, { player, left: 240 });
}
every(5, () => {
  for (const [id, entry] of falling) {
    const { player } = entry;
    if (!player.isValid || --entry.left <= 0 || player.isOnGround || player.isInWater || player.getComponent("minecraft:riding") || player.isFlying || player.isGliding) {
      falling.delete(id);
      if (player.isValid && (player.getEffect("slow_falling")?.duration ?? 99) <= 30) player.removeEffect("slow_falling");
      if (player.isValid) later(10, () => landed.delete(id), "gelandet");
      continue;
    }
    landed.add(id);
    player.addEffect("slow_falling", 30, { amplifier: 0, showParticles: false });
  }
}, "sanft landen");
const landed = new Set();

const HARMLESS = new Set(["fall", "flyIntoWall", "suffocation"]);
onDamage("im Sattel", 5, hit => {
  if (hit.target.typeId !== "minecraft:player" || !HARMLESS.has(hit.cause)) return;
  if (landed.has(hit.target.id)) hit.cancel = true;
  else if (mounts.size && kinds.has(ridingOn(hit.target)?.typeId)) hit.cancel = true;
});

onJoin(player => {
  if (!player.getDynamicProperty(LOCKED)) return;
  lock(player, false);
  // Er ging im Flug aus dem Spiel: sanft hinab
  if (!player.getComponent("minecraft:riding")) later(5, () => safeFall(player), "sanft landen");
});
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const mount = [...mounts.values()].find(m => m.rider?.id === player.id);
  if (mount?.air) player.setDynamicProperty(LOCKED, true);
});

// ------------------------------------------------------------------------------------------- Aufsitzen, abheben, landen
function begin(entity) {
  const kind = kinds.get(entity.typeId), rider = passengers(entity).find(r => r.typeId === "minecraft:player");
  if (!kind || !rider || mounts.has(entity.id)) return;
  if (!kind.may(entity, rider)) {
    entity.getComponent("minecraft:rideable").ejectRider(rider);
    kind.refuse?.(entity, rider);
    return;
  }
  const mount = { entity, kind, rider, air: false, pace: 0, down: 0, flight: 0, touch: 0, drop: 0, id: entity.id };
  mounts.set(entity.id, mount);
  kind.on?.(entity, rider);
  if (touches(rider) && kind.canFly(entity)) cameraTip(rider);
  // Er sitzt auf, während das Tier schon in der Luft ist: gleich weiterfliegen
  if (kind.canFly(entity) && !entity.isOnGround && entity.location.y - groundAt(entity.dimension, entity.location) > 1.5) lift(mount, false);
  else kind.lage(entity, "ridden");
}

function lift(mount, leap = true) {
  const { entity, kind, rider } = mount;
  if (mount.air || !kind.canFly(entity)) return;
  Object.assign(mount, { air: true, flight: 0, touch: 0, drop: 0, pace: Math.min(0.5, mount.pace) });
  kind.lage(entity, "ridden_air");
  lock(rider, true);
  if (leap) {
    entity.applyImpulse({ x: 0, y: 0.62 - Math.min(0, entity.getVelocity().y), z: 0 });
    dust(entity, kind.size(entity));
  }
  sound(entity.dimension, kind.flap, entity.location, { volume: 1.2, pitch: 0.9 });
  shake(rider, 0.05, 0.25);
}

function setDown(mount) {
  const { entity, kind, rider } = mount;
  Object.assign(mount, { air: false, touch: 0, drop: 0 });
  kind.lage(entity, "ridden");
  lock(rider, false);
  dust(entity, kind.size(entity));
  sound(entity.dimension, "land.gravel", entity.location, { volume: 1.2, pitch: 0.6 });
  shake(rider, 0.07 * kind.size(entity), 0.3);
}

function end(mount) {
  mounts.delete(mount.id);
  const { entity, kind, rider, air } = mount;
  lock(rider, false);
  if (rider.isValid && air) safeFall(rider);
  if (entity.isValid) kind.off(entity, rider.isValid ? rider : undefined, air);
}

function shake(player, intensity, duration) {
  try {
    player.camera.addShake({ intensity, duration, type: "Rotational" });
  } catch {
    // ohne Kamera
  }
}
/** Staub unter den Schwingen. */
function dust(entity, size) {
  const { x, y, z } = entity.location;
  for (let i = 0; i < 10; i++) {
    const a = i / 10 * Math.PI * 2;
    particle(entity.dimension, "minecraft:dust_plume", { x: x + Math.cos(a) * 1.8 * size, y: y + 0.2, z: z + Math.sin(a) * 1.8 * size });
  }
}

// ------------------------------------------------------------------------------------------- Der Takt
/** Wie schnell er gerade fliegen will: Schwung baut sich in zwei Sekunden auf, hinab schneller, steil hinauf langsamer. (Jeden zweiten Tick.) */
function pace(mount, key) {
  const { entity, kind, rider } = mount;
  const moving = key.forward > 0.1 || len(entity.getVelocity()) > 0.35;      // (simulierte Spieler melden keine Laufrichtung)
  mount.pace = clamp(mount.pace + (moving ? 0.05 : -0.1), 0, 1);
  const down = Math.sin(clamp(rider.getRotation().x, -80, 80) * Math.PI / 180);
  const wanted = kind.speed(entity) * (0.6 + 0.4 * mount.pace) * (down > 0 ? 1 + 0.55 * down * mount.pace : 1 + 0.25 * down);
  if (Math.abs(wanted - (mount.speed ?? 0)) > 0.0015) {
    const speed = entity.getComponent("minecraft:flying_speed");
    if (speed) {
      speed.value = wanted;
      mount.speed = wanted;
    }
  }
  return down;
}

function airTick(mount, key) {
  const { entity, kind, rider } = mount;
  mount.flight++;
  if (mount.flight % 2) mount.down = pace(mount, key);
  const { down } = mount;
  kind.lage(entity, key.sneak ? "ridden_sinking" : "ridden_air");
  if (!key.jump && mount.flight > 15 && onFloor(entity, 0.1, mount)) {
    if (++mount.touch > 3) return setDown(mount);
  } else mount.touch = 0;
  if (mount.flight % 3 === 0) {
    const v = entity.getVelocity(), fast = len(v);
    if (fast > 1.25) {                                                       // Fahrtwind an den Flügelspitzen
      const size = kind.size(entity), side = facing(entity.getRotation().y + 90), at = entity.location;
      for (const s of [-1, 1]) {
        particle(entity.dimension, "kingdomsatwar:fahrtwind", { x: at.x + side.x * 3.2 * size * s, y: at.y + 1.7 * size, z: at.z + side.z * 3.2 * size * s }, { "variable.aim": { x: -v.x / fast, y: -v.y / fast, z: -v.z / fast } });
      }
    }
  }
  kind.tick?.(entity, rider, mount, down);
}

function groundTick(mount, key) {
  const { entity, kind } = mount;
  mount.pace = Math.max(0, mount.pace - 0.03);
  // Sprung vom Boden, oder er läuft über eine Kante: Die Schwingen gehen von selbst auf
  if (key.jump) return lift(mount);
  mount.drop = entity.isOnGround || entity.isInWater ? 0 : mount.drop + 1;
  const { y } = entity.getVelocity();
  if (mount.drop > 1 && y > 0.25 || mount.drop > 8 && y < -0.35) return lift(mount, false);
  kind.tick?.(entity, mount.rider, mount, 0);
}

every(1, () => {
  for (const mount of [...mounts.values()]) {
    try {
      // Wer absteigt, meldet sich (kaw:rider_off); alle fünf Ticks schauen wir selbst nach, ob noch jemand oben sitzt
      mount.age = (mount.age ?? 0) + 1;
      if (mount.left || mount.age % 5 === 0 || !mount.rider.isValid) {
        mount.left = false;
        if (!mount.rider.isValid || !passengers(mount.entity).some(r => r.id === mount.rider.id)) {
          end(mount);
          continue;
        }
      }
      const key = keys(mount.rider);
      if (mount.air) airTick(mount, key);
      else groundTick(mount, key);
    } catch (error) {
      report("Reiten", error);
    }
  }
}, "Reiten");

onPress((player, button) => {
  if (button !== "jump") return;
  const mount = [...mounts.values()].find(m => m.rider.id === player.id);
  if (mount && !mount.air) guard("Abheben", lift)(mount);
});

world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId === "kaw:rider_on" && entity.isValid && kinds.has(entity.typeId)) guard("Aufsitzen", begin)(entity);
  else if (eventId === "kaw:rider_off" && mounts.has(entity.id)) mounts.get(entity.id).left = true;
});
/** Nach dem Laden: Sitzt noch jemand im Sattel? */
export const resume = entity => begin(entity);
