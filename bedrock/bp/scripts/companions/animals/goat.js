// Die Ziege (FarmGoat): rammt, springt und gibt Milch wie gewohnt (minds/goat.json). Hier nur eins: Rammt sie gegen Stein, Stamm oder Erz, bricht ihr ein
// Horn ab – ein Ziegenhorn zum Blasen.
import { world } from "@minecraft/server";
import { sound } from "../../core/fx.js";
import { every, guard } from "../../core/time.js";
import { facing, pick } from "../../core/vec.js";
import { isYoung } from "../pets.js";

const GOAT = "minecraft:goat", HORNS = "kingdomsatwar:horns";
/** Woran Hörner brechen (snaps_goat_horn), und wie lange nach dem Anlauf darauf geachtet wird. */
const HARD = /^minecraft:(stone|packed_ice|.*_log|(iron|copper|coal|emerald)_ore)$/, RUN = 90;
const running = new Map();

/** Ein Horn bricht ab. */
export function snapHorn(goat) {
  const left = goat.getProperty(HORNS) ?? 0, horns = [1, 2].filter(bit => left & bit);
  if (!horns.length || isYoung(goat)) return false;
  goat.setProperty(HORNS, left - pick(horns));
  sound(goat.dimension, "mob.goat.horn_break", goat.location, { volume: 1 });
  const at = goat.location;
  goat.dimension.runCommand(`loot spawn ${at.x.toFixed(2)} ${(at.y + 1).toFixed(2)} ${at.z.toFixed(2)} loot "kingdomsatwar/goat_horn"`);
  return true;
}
world.afterEvents.dataDrivenEntityTrigger.subscribe(({ entity, eventId }) => {
  if (eventId === "kaw:rams" && entity.isValid && entity.typeId === GOAT) running.set(entity.id, { goat: entity, left: RUN, fast: false });
});
every(1, () => {
  for (const [id, run] of running) guard("Ziege", () => {
    const { goat } = run;
    if (!goat.isValid || --run.left < 0) return void running.delete(id);
    const v = goat.getVelocity(), pace = Math.hypot(v.x, v.z);
    if (pace > 0.25) return void (run.fast = true);
    if (!run.fast || pace > 0.08) return undefined;
    running.delete(id);                                                      // jäh gestoppt: woran?
    const ahead = facing(goat.getRotation().y), at = goat.location;
    for (const y of [0.3, 1.1]) {
      const wall = goat.dimension.getBlock({ x: at.x + ahead.x * 0.95, y: at.y + y, z: at.z + ahead.z * 0.95 });
      if (wall && HARD.test(wall.typeId)) return void snapHorn(goat);
    }
    return undefined;
  })();
}, "Ziegen");
