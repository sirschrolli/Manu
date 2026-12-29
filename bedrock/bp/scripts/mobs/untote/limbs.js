// Was einem Zombie abfällt (Java: SeveredLimb): Arm, Bein oder Kopf, in den Farben seines Besitzers. Es fliegt, prallt einmal auf, bleibt eine Weile liegen und versinkt. Den Arm, den
// er sich selbst ausreißt, wirft er: Dann ist es ein Geschoss wie jedes andere (mobs/shots.js) und fällt erst zu Boden, wo es einschlägt.
import { system, world } from "@minecraft/server";
import { every, guard } from "../../core/time.js";
import { facing, flat, norm } from "../../core/vec.js";
import { groundDust, snd } from "../fx.js";
import { SHOTS, shoot } from "../shots.js";

const ID = "kingdomsatwar:severed_limb", PARTS = ["arm_r", "arm_l", "bein_r", "bein_l", "kopf"];
/** So lange (Ticks) liegt es da, die letzten davon versinkt es; so viele gibt es höchstens zugleich (dann geht das älteste). */
const LIFE = 170, SINKS = 24, MOST = 24;
/** Wo es an ihm saß: zur Seite (nach links), Höhe. */
const SEAT = { arm_r: [-0.38, 1.1], arm_l: [0.38, 1.1], bein_r: [-0.14, 0.35], bein_l: [0.14, 0.35], kopf: [0, 1.6] };
/** In Java bremst es in der Luft nichts, und es fällt langsamer: Mit so viel mehr Schwung kommt es hier ebenso weit und hoch. */
const FAR = 1.9, HIGH = 1.3;

/** Kennung -> { limb, born, state (0: fliegt, 1: liegt, 2: versinkt), hops } */
const limbs = new Map();

/** Legt ein Glied in die Welt, das mit diesem Schwung fliegt. */
function make(dimension, at, skin, part, yaw, speed) {
  let limb;
  try {
    limb = dimension.spawnEntity(ID, at);
  } catch {
    return undefined;           // nicht geladen
  }
  limb.setProperty("kingdomsatwar:look", skin);
  limb.setProperty("kingdomsatwar:part", PARTS.indexOf(part));
  limb.setRotation({ x: 0, y: yaw });
  limb.applyImpulse({ x: speed.x * FAR, y: speed.y * HIGH, z: speed.z * FAR });
  limbs.set(limb.id, { limb, born: system.currentTick, state: 0, hops: 0 });
  if (limbs.size > MOST) {
    const [id, { limb: oldest }] = limbs.entries().next().value;
    limbs.delete(id);
    if (oldest.isValid) oldest.remove();
  }
  return limb;
}

/** Es fällt ihm ab und fliegt in Richtung `away` davon. */
export function drop(z, part, away) {
  const { mob } = z, yaw = mob.getRotation().y, left = facing(yaw - 90), [side, up] = SEAT[part], at = mob.location;
  const push = 0.12 + Math.random() * 0.08, out = Math.sign(side) * (0.06 + Math.random() * 0.05);
  return make(mob.dimension, { x: at.x + left.x * side, y: at.y + up, z: at.z + left.z * side }, z.skin, part, yaw,
    { x: away.x * push + left.x * out, y: part === "kopf" ? 0.32 : up < 1 ? 0.14 : 0.24, z: away.z * push + left.z * out });
}

/** Der geworfene Arm; `gravity` und `inertia` wie in Java: Nichts bremst ihn. */
SHOTS.ARM = { entity: "kingdomsatwar:thrown_arm", gravity: 0.05, inertia: 1, color: 0x7a2f22, sound: ["game.player.attack.strong", 1, 0.7] };
/** Er wirft seinen eigenen Arm: im Bogen auf `to` zu. */
export function hurl(z, from, to, damage) {
  const { mob, skin } = z, ticks = Math.min(22, Math.max(6, Math.round(flat(from, to) / 0.95)));
  const speed = { x: (to.x - from.x) / ticks, y: (to.y - from.y) / ticks + SHOTS.ARM.gravity * (ticks - 1) / 2, z: (to.z - from.z) / ticks }, yaw = mob.getRotation().y;
  // Wo er einschlägt, prallt er ab und bleibt liegen
  return shoot(mob, "ARM", from, speed, damage, {
    look: skin,
    end(at) {
      const back = norm({ ...speed, y: 0 });
      make(mob.dimension, { x: at.x - back.x * 0.3, y: at.y, z: at.z - back.z * 0.3 }, skin, "arm_l", yaw, { x: back.x * -0.12, y: 0.14, z: back.z * -0.12 });
      snd({ dimension: mob.dimension, location: at }, "mob.slime.squish", 0.8, 0.7);
    },
  });
}

every(2, () => {
  if (!limbs.size) return;
  const now = system.currentTick;
  for (const [id, entry] of limbs) {
    const { limb } = entry, age = now - entry.born;
    if (!limb.isValid || age >= LIFE) {
      limbs.delete(id);
      if (limb.isValid) limb.remove();
      continue;
    }
    if (entry.state === 0 && age > 2 && (limb.isOnGround || limb.isInWater && age > 40)) {
      const v = limb.getVelocity();
      if (entry.hops++ === 0 && !limb.isInWater) {
        limb.applyImpulse({ x: v.x * 0.45, y: 0.17, z: v.z * 0.45 });
        snd(limb, "mob.slime.small", 0.6, 0.6);
      } else {
        limb.clearVelocity();
        limb.setProperty("kingdomsatwar:state", (entry.state = 1));
      }
    } else if (entry.state === 1 && age >= LIFE - SINKS) {
      limb.setProperty("kingdomsatwar:state", (entry.state = 2));
      groundDust(limb.dimension, limb.location, 3, 0.2, 0.3);
    }
  }
}, "Abgefallene Glieder");
world.afterEvents.entityRemove.subscribe(guard("Abgefallene Glieder", ({ removedEntityId }) => void limbs.delete(removedEntityId)));

/** Für Proben: was gerade herumliegt */
export const lying = () => [...limbs.values()];
