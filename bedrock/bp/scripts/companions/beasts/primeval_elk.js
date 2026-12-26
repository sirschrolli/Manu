// Der Urelch (PrimevalElkEntity): grast ruhig. Greift man einen Bullen an (sie tragen die Schaufeln), senkt er sie und stürmt los; Kühe und Kälber
// fliehen. Gezähmt wie ein Pferd, trägt er Reiter und Packtaschen und springt höher als jedes Pferd.
import { world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { chance, norm } from "../../core/vec.js";
import { sound } from "../../core/fx.js";
import { creature } from "../creatures.js";
import { grazes } from "../mounts.js";
import { isYoung } from "../pets.js";
import { onTarget, targetOf } from "../targets.js";

const ELK = "kingdomsatwar:primeval_elk";
const isBull = elk => elk.getProperty("kingdomsatwar:bull") === true;

onTarget(ELK, elk => {
  pose(elk, "charge", true);
  sound(elk.dimension, "entity.primeval_elk.angry", elk.location, { volume: 1.2, pitch: 0.8 });
});
world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: elk, hitEntity: foe }) => {
  if (!elk.isValid || elk.typeId !== ELK || !foe?.isValid) return;
  play(elk, "impact");
  const away = norm({ x: foe.location.x - elk.location.x, y: 0, z: foe.location.z - elk.location.z });
  try {
    foe.applyKnockback({ x: away.x * 1.5, z: away.z * 1.5 }, 0.45);
  } catch {
    // unverrückbar
  }
});
creature(ELK, {
  every: 20,
  tick(state) {
    const { pet: elk } = state;
    if (targetOf(elk)) return;
    pose(elk, "charge", false);
    grazes(state);
    if (isBull(elk) && !isYoung(elk) && chance(20 / 3200)) play(elk, "bugle");
  },
});
