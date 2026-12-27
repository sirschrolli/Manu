// Fliegende Reittiere (Drachen, Greif). Gelenkt wird mit dem Blick: Vorwärts fliegt dorthin, wohin der Reiter schaut – die Bewegung selbst rechnet
// das Spiel des Reiters (free_camera_controlled), darum ruckelt nichts. Von hier kommen Schwung, Sturzflug, Abheben, Sinken und Landen:
//   Springen           abheben, in der Luft steigen
//   Ducken             in der Luft sinken; am Boden absteigen (in der Luft kann man nicht aus Versehen abspringen)
//   hinab schauen      Sturzflug, schneller
//   Boden berühren     landen
// Wer doch in der Luft aus dem Sattel kommt (Tod des Tiers, Ausloggen), sinkt sanft und nimmt keinen Schaden – auch wer hinten mitfliegt. Wer im Flug
// aus dem Spiel ging, den holt sein Tier beim Wiederkommen ab; wer im Sattel in eine andere Welt gerät, dem folgt es.
import { InputPermissionCategory, world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { LAG, particle, sound } from "../core/fx.js";
import { onJoin } from "../core/stats.js";
import { every, guard, later, now, report, wait } from "../core/time.js";
import { clamp, facing, len, mul, sub } from "../core/vec.js";
import { clear } from "../core/ray.js";
import { mountBelow } from "../core/riding.js";
import { actionbar, t, tell } from "../core/text.js";
import { besides, bringTo, companionsOf, nameOf } from "./bond.js";
import { keys, onPress, touches } from "./inputs.js";
import { groundAt, onFloor } from "./wings.js";

/** Kennung -> { may(tier, spieler), canFly(tier), lage(tier, "ridden"|"ridden_air"|"ridden_sinking"|undefined), speed(tier), size(tier), flap, tick(tier, reiter, stand), on(tier, reiter), off(tier, reiter, inDerLuft) } */
const kinds = new Map();
/** Wesen -> { entity, kind, rider, seats: Spieler, die oben sitzen, crew: davon die, die in der Luft nicht absteigen können, air, pace, flight, touch } */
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
/** Am Spieler vermerkt, solange er fliegt: worauf (früher nur „wahr“). */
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
const isPlayer = entity => entity.typeId === "minecraft:player";
/** In der Luft ist Absteigen gesperrt; die Sperre merkt sich der Spieler, damit sie auch nach einem Absturz des Spiels wieder aufgeht. */
function lock(player, mount) {
  if (!player.isValid) return;
  player.inputPermissions.setPermissionCategory(InputPermissionCategory.Dismount, !mount);
  player.setDynamicProperty(LOCKED, mount?.id);
}
/** Gilt für alle, die oben sitzen: den Herrn und wer hinter ihm mitfliegt. Wer in der Luft herunterkommt, sinkt sanft. */
function secure(mount) {
  const aboard = mount.air && mount.entity.isValid ? passengers(mount.entity).filter(isPlayer) : [];
  for (const [id, player] of mount.crew) {
    if (aboard.some(rider => rider.id === id)) continue;
    mount.crew.delete(id);
    lock(player);
    if (mount.air) safeFall(player);
  }
  for (const player of aboard) {
    // (wer im Flug ins Spiel zurückkommt, dem geht die Sperre beim Beitreten erst einmal auf)
    if (mount.crew.has(player.id) && !player.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Dismount)) continue;
    mount.crew.set(player.id, player);
    lock(player, mount);
  }
}
const falling = new Map();
/** So lange (Ticks) gilt „steht am Boden“ nach dem Absteigen noch nicht: Im ersten Tick meldet das Spiel es auch in der Luft, und traf das Nachsehen genau ihn, stürzte er
 *  ungebremst ab (gemessen: einer von zehn, vierzehn Blöcke, 18 von 20 Leben). */
const FRESH = 4;
/** Sanft zu Boden: höchstens eine Minute lang, bis der Spieler steht. */
export function safeFall(player) {
  if (!player.isValid || falling.has(player.id)) return;
  falling.set(player.id, { player, left: 240, since: now() });
  if (!mountBelow(player)) soften(player);                                   // (gleich, nicht erst beim nächsten Nachsehen)
}
function soften(player) {
  landed.add(player.id);
  player.addEffect("slow_falling", 30, { amplifier: 0, showParticles: false });
}
every(5, () => {
  for (const [id, entry] of falling) {
    const { player } = entry, under = player.isValid ? mountBelow(player) : undefined;
    // Vorn sitzt niemand mehr, und er ist noch oben: vorgemerkt, bis das Tier gelandet ist
    if (under && kinds.has(under.typeId) && !mounts.has(under.id) && !under.isOnGround && --entry.left > 0) {
      entry.since = now();
      continue;
    }
    const stands = player.isValid && player.isOnGround && now() - entry.since > FRESH;
    if (!player.isValid || --entry.left <= 0 || stands || player.isInWater || under || player.isFlying || player.isGliding) {
      falling.delete(id);
      if (player.isValid && (player.getEffect("slow_falling")?.duration ?? 99) <= 30) player.removeEffect("slow_falling");
      if (player.isValid) later(10, () => landed.delete(id), "gelandet");
      else landed.delete(id);                                                // (wer im Sinken geht, stürzte sonst bis zum Neustart nie wieder)
      continue;
    }
    soften(player);
  }
}, "sanft landen");
const landed = new Set();

/**
 * Am Boden abgestiegen: Das Spiel lässt ihn mitten im Leib des Tiers stehen (gemessen: 0,3 Blöcke neben der Mitte, auch Sekunden später noch) – er sähe nur dessen Inneres. Wie in Java
 * (getDismountLocationForPassenger) steht er links daneben; ist dort kein Platz, auf der nächsten freien Seite – aber nie hinter der Mauer, an der es steht, oder im Keller darunter.
 */
export function stepAside(entity, player) {
  if (!entity.isValid || !player.isValid || !alive(player) || mountBelow(player) || player.dimension.id !== entity.dimension.id) return;
  const at = entity.location, me = player.location, { extent } = entity.getAABB();
  if (Math.max(Math.abs(me.x - at.x), Math.abs(me.z - at.z)) > extent.x + 0.3 || Math.abs(me.y - at.y) > 2 * extent.y + 1) return;
  const left = facing(entity.getRotation().y - 90), reaches = spot => [0.6, 1.6].every(high => clear(entity.dimension, { ...at, y: at.y + high }, { ...spot, y: spot.y + high }));
  const spot = besides(entity.dimension, at, extent.x * 1.2 + 0.8, 2, Math.atan2(left.z, left.x), reaches);
  if (spot.x !== at.x || spot.z !== at.z) player.teleport(spot);
}
/** Wer saß eben noch oben und jetzt nicht mehr? */
function countSeats(mount) {
  const aboard = passengers(mount.entity).filter(isPlayer);
  for (const [id, player] of mount.seats) {
    if (aboard.some(rider => rider.id === id)) continue;
    mount.seats.delete(id);
    if (!mount.air) stepAside(mount.entity, player);
  }
  for (const player of aboard) {
    // (das Spiel zeigt jedem, der aufsitzt, die Tasten fürs Lenken: Wer hinten sitzt, hat davon nichts)
    if (!mount.seats.has(player.id) && player.id !== mount.rider.id) actionbar(player, "§7", t("kaw.begleiter.passenger", mount.rider.name));
    mount.seats.set(player.id, player);
  }
}

const HARMLESS = new Set(["fall", "flyIntoWall", "suffocation"]);
onDamage("im Sattel", 5, hit => {
  if (hit.target.typeId !== "minecraft:player" || !HARMLESS.has(hit.cause)) return;
  if (landed.has(hit.target.id)) hit.cancel = true;
  else if (mounts.size && kinds.has(ridingOn(hit.target)?.typeId)) hit.cancel = true;
});

/**
 * Er ging im Flug aus dem Spiel. In Java säße er noch im Sattel – hier ist sein Tier inzwischen gelandet oder kreist noch dort: Es kommt zu ihm hinauf, und
 * der Flug geht weiter, wo er aufhörte. (Das Land lädt gerade erst: ein paar Sekunden lang nachsehen, so lange schwebt er sanft hinab.)
 */
async function pickUp(player, id) {
  for (let i = 0; i < 40; i++) {
    await wait(10);
    if (!player.isValid || !alive(player) || player.isOnGround || player.isInWater || player.isGliding || mountBelow(player)) return;
    const entity = world.getEntity(id), kind = kinds.get(entity?.typeId);
    if (!kind || !entity.isValid || entity.dimension.id !== player.dimension.id) continue;
    if (!alive(entity) || !kind.canFly(entity) || !kind.may(entity, player) || passengers(entity).length) return;
    entity.teleport({ ...player.location, y: player.location.y - 1.5 * kind.size(entity) }, { rotation: { x: 0, y: player.getRotation().y } });
    entity.clearVelocity();
    await wait(1);
    if (player.isValid && entity.isValid) mountUp(entity, player);
    return;
  }
}
onJoin(player => {
  const mark = player.getDynamicProperty(LOCKED);
  if (!mark) return;
  lock(player);
  if (mountBelow(player)) return;
  later(5, () => safeFall(player), "sanft landen");
  if (typeof mark === "string") pickUp(player, mark).catch(error => report("Wieder in den Sattel", error));
});
world.beforeEvents.playerLeave.subscribe(({ player }) => {
  const mount = [...mounts.values()].find(m => m.crew.has(player.id));
  if (mount) player.setDynamicProperty(LOCKED, mount.id);
});
/** Für Proben: `forget` vergisst, dass jemand aufsitzt (so findet ein Tier seinen Reiter nach dem Laden vor). */
export const tests = { LOCKED, pickUp, landed, forget: entity => mounts.delete(entity.id) };

// ------------------------------------------------------------------------------------------- Durch ein Tor
/** Welten, in die ein Tor führt. Kampfwelten, Dungeons und das Spiegelreich betritt man allein. */
const OPEN = new Set(["minecraft:overworld", "minecraft:nether", "minecraft:the_end", ...["shadow_world", "fae_realm", "the_void", "the_abyss", "urmeer"].map(name => `kingdomsatwar:${name}`)]);
/** Spieler -> worauf er eben noch saß. Durch ein Netherportal kommt man nur zu Fuß: Wer dafür absteigt, dem folgt das Tier auch noch (so viele Ticks lang) – es sei denn, er ließ es
 *  sitzen. (Zehn Sekunden waren zu knapp: Ein Drache landet nicht neben jedem Portal, und vier Sekunden steht man allein darin.) */
const lately = new Map(), LATELY = 600;
const sits = (player, id) => companionsOf(player).some(([key, entry]) => key === id && entry.m === 1);
world.afterEvents.playerDimensionChange.subscribe(guard("Mit dem Reittier durchs Tor", ({ player, fromDimension, toDimension }) => {
  const last = lately.get(player.id), id = [...mounts.values()].find(m => m.rider.id === player.id)?.id ?? (last && now() - last.at < LATELY && !sits(player, last.id) ? last.id : undefined);
  if (!id || !alive(player) || !OPEN.has(fromDimension.id) || !OPEN.has(toDimension.id)) return;
  lately.delete(player.id);
  // (erst steht der Spieler, dann kommt das Tier: So lange ist auch sein Land gewiss geladen)
  later(30, async () => {
    const entity = player.isValid && player.dimension.id === toDimension.id ? await bringTo(player, id) : undefined;
    if (entity) actionbar(player, "§a", t("kaw.begleiter.call.came", nameOf(entity)));
  }, "Mit dem Reittier durchs Tor");
}));
world.afterEvents.playerLeave.subscribe(({ playerId }) => lately.delete(playerId));

// ------------------------------------------------------------------------------------------- Aufsitzen, abheben, landen
function begin(entity) {
  const kind = kinds.get(entity.typeId), rider = passengers(entity).find(isPlayer);
  if (!kind || !rider || mounts.has(entity.id)) return;
  if (!kind.may(entity, rider)) {
    if (!entity.isOnGround && !entity.isInWater) return;                     // (sein Herr ging im Flug aus dem Spiel: erst landen)
    entity.getComponent("minecraft:rideable").ejectRider(rider);
    kind.refuse?.(entity, rider);
    later(1, () => stepAside(entity, rider), "Absteigen");
    return;
  }
  const mount = { entity, kind, rider, crew: new Map(), seats: new Map(), air: false, pace: 0, down: 0, flight: 0, touch: 0, drop: 0, id: entity.id };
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
  secure(mount);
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
  secure(mount);
  dust(entity, kind.size(entity));
  sound(entity.dimension, "land.gravel", entity.location, { volume: 1.2, pitch: 0.6 });
  shake(rider, 0.07 * kind.size(entity), 0.3);
}

function end(mount) {
  mounts.delete(mount.id);
  const { entity, kind, rider, air } = mount;
  for (const player of mount.crew.values()) {
    lock(player);
    if (air) safeFall(player);
  }
  if (rider.isValid && alive(rider) && alive(entity)) lately.set(rider.id, { id: mount.id, at: now() });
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
  // (immer am Tier selbst nachsehen: Nach jedem Ducken gibt ihm das Verhalten seinen Ausgangswert zurück, und wer danach geradeaus schaute, flog ein Viertel langsamer weiter)
  const speed = entity.getComponent("minecraft:flying_speed");
  if (speed && Math.abs(wanted - speed.value) > 0.0015) speed.value = wanted;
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
      const size = kind.size(entity), side = facing(entity.getRotation().y + 90), at = sub(entity.location, mul(v, LAG));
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
      if (mount.left || mount.age % 5 === 0 || !mount.rider.isValid || !mount.entity.isValid) {
        mount.left = false;
        countSeats(mount);
        if (!mount.rider.isValid || !mount.seats.has(mount.rider.id)) {
          end(mount);
          continue;
        }
        secure(mount);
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
// Wer beim Laden schon oben sitzt, für den meldet das Spiel kein Aufsitzen: Er säße auf einem Tier, das seine eigenen Wege geht
every(20, () => {
  for (const player of everyone()) {
    const under = mountBelow(player);
    if (under?.isValid && kinds.has(under.typeId) && !mounts.has(under.id)) begin(under);
  }
}, "Wer schon sitzt");
