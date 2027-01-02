// In einen Dungeon geht man allein oder mit Freunden: Ritter, Soldaten, Begleiter, Haustiere und Reittiere bleiben draußen. Wer reitet, muss vor dem
// Schlund absteigen; gerät doch ein Begleiter hinein, wartet er draußen auf seinen Herrn.
import { world } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { particle } from "../core/fx.js";
import { owner } from "../core/owner.js";
import { every, report } from "../core/time.js";
import { NotNow, withLoaded } from "../world/load.js";
import { onEnter } from "./passage.js";
import { dungeonOf, visited } from "./record.js";
import { say, word } from "./words.js";

onEnter(player => (player.getComponent("minecraft:riding") ? word("dismount") : undefined));

/** Spiegelbilder vom Ring kämpfen dort für ihren Herrn, solange sie halten. */
const STAY = ["minecraft:player", "minecraft:item", "minecraft:xp_orb", "minecraft:arrow", "kingdomsatwar:mirror_image"];
/** Wer schon auf dem Weg hinaus ist. */
const going = new Set();
/** Schickt hinaus, wer in diesem Dungeon einem Spieler gehört: dorthin, wo sein Herr herkam. Gibt zurück, wie viele es waren. */
export function sweep(dungeon) {
  let count = 0;
  for (const entity of dungeon.dimension.getEntities({ excludeTypes: STAY, excludeTags: ["kaw_dungeon_mob", "kaw_dungeon_boss"] })) {
    const master = alive(entity) && dungeon.contains(entity) && owner(entity), back = master && (dungeon.returnOf(master) ?? (dungeon.data.gate && { ...dungeon.data.gate, x: dungeon.data.gate.x + 0.5, z: dungeon.data.gate.z + 2.7 }));
    if (!back || going.has(entity.id)) continue;
    const { id } = entity;
    going.add(id);
    const { x, y, z } = entity.location, name = entity.nameTag || { translate: entity.localizationKey }, to = world.getDimension(back.d);
    particle(dungeon.dimension, "reverse_portal", { x, y: y + 0.6, z }, { count: 24, spread: { x: 0.4, y: 0.6, z: 0.4 }, speed: 0.05 });
    count++;
    // (vor dem Schlund ist vielleicht niemand: Dann wird die Gegend für den Augenblick geladen)
    withLoaded(to, { x0: Math.floor(back.x) - 8, z0: Math.floor(back.z) - 8, x1: Math.floor(back.x) + 8, z1: Math.floor(back.z) + 8 }, () => {
      if (!entity.isValid || dungeonOf(entity) !== dungeon) return;
      entity.teleport({ x: back.x, y: back.y, z: back.z }, { dimension: to });
      if (master.isValid) say(master, "§7", "follower_out", name);
    }, "begleiter").catch(error => error instanceof NotNow || report("Begleiter vor dem Schlund", error)).finally(() => going.delete(id));
  }
  return count;
}
every(20, () => {
  for (const dungeon of visited()) sweep(dungeon);
}, "Begleiter vor dem Schlund");
