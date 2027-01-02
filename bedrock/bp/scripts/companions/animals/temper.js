// Wer sich wehrt (Hirsch, Gans, Wildschwein, Bär): zornige Haltung, solange es jemanden vor sich hat, der Stoß mit Geste und Ruf – und die Schar, die hilft.
//
//   fighter("kingdomsatwar:goose", {
//     rage: "rage", hit: "attack",                Haltung im Zorn, Geste beim Zuschlagen (data/looks.js)
//     cry: ["mob.polarbear.warning", 1, 1],       Klang dazu: Name, Lautstärke, Stimmlage (die meisten klingen von selbst: ambience/voices.js)
//     lift: 0.25,                                 so hoch schleudert der Stoß
//     calm: 3,                                    jeder dritte Treffer genügt ihm (Ereignis kaw:calm)
//     helps: state => bool });                    ruft es die anderen? (im Verhalten: Ziel ist, wer das Zeichen „kaw_raider“ trägt)
import { world } from "@minecraft/server";
import { play, pose } from "../../core/body.js";
import { sound } from "../../core/fx.js";
import { chance, rand } from "../../core/vec.js";
import { creatureOf } from "../creatures.js";
import { onTarget, outrage, targetOf } from "../targets.js";

const kinds = new Map();
export function fighter(ids, k) {
  for (const id of [ids].flat()) kinds.set(id, k);
  if (k.rage) onTarget(ids, beast => pose(beast, k.rage, true));
  else onTarget(ids);
}
/** Im Takt rufen: Ist niemand mehr da, gegen den es kämpft, beruhigt es sich. Sagt, ob es noch zornig ist. */
export function stillAngry(state) {
  const k = kinds.get(state.pet.typeId);
  if (targetOf(state.pet)) return true;
  if (k.rage) pose(state.pet, k.rage, false);
  return false;
}
/** Für `hurt`: Wer eines angreift, hat alle gegen sich. */
export function angered(state, { damageSource }) {
  const foe = damageSource.damagingEntity, k = kinds.get(state.pet.typeId);
  if (foe?.isValid && foe.typeId !== state.pet.typeId && (k.helps?.(state) ?? true)) outrage(foe);
}

world.afterEvents.entityHitEntity.subscribe(({ damagingEntity: beast, hitEntity: foe }) => {
  const k = beast.isValid && kinds.get(beast.typeId);
  if (!k) return;
  if (k.hit) play(beast, k.hit, { quiet: !!k.cry });
  if (k.cry) sound(beast.dimension, k.cry[0], beast.location, { volume: k.cry[1], pitch: k.cry[2] * rand(0.95, 1.1) });
  if (k.lift && foe?.isValid) {
    try {
      const v = foe.getVelocity();
      foe.applyKnockback({ x: v.x, z: v.z }, k.lift + 0.2);
    } catch {
      // unverrückbar
    }
  }
  if (k.calm && chance(1 / k.calm)) beast.triggerEvent("kaw:calm");
  k.struck?.(creatureOf(beast), foe);
});
