// Sitzen: Stuhl, Bank, Thron und Pritsche. Ein unsichtbares Wesen trägt den, der sitzt, und verschwindet, wenn er aufsteht.
//
//   "kingdomsatwar:seat": { "height": 9 }     Höhe der Sitzfläche in Pixeln
// Über den Bus: „sat“ { player, block, id } – so weiß die Siedlung, wer auf dem Thron Platz nimmt.
import { system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { actionbar, t } from "../core/text.js";
import { brick, edge, look } from "./careful.js";
import { report } from "../core/time.js";
import { firm, next, upper } from "./ground.js";

const SEAT = "kingdomsatwar:seat";
const YAW = { South: 0, West: 90, North: 180, East: -90 };
/** So viel tiefer als die Sitzfläche steht das Wesen: Die Hüfte eines Reiters liegt darüber. */
const HIP = 0.4;
const taken = new Map();
const riders = seat => (seat.isValid ? seat.getComponent("minecraft:rideable")?.getRiders() ?? [] : []);

function leave(seat) {
  taken.delete(seat.id);
  if (seat.isValid) seat.remove();
}

brick("kingdomsatwar:seat", {
  onPlayerInteract({ block: b, player }, { params }) {
    if (!player?.isValid || player.isSneaking || player.getComponent("minecraft:riding")) return;
    const at = b.bottomCenter();
    if (b.dimension.getEntities({ type: SEAT, location: at, maxDistance: 0.9 }).some(seat => riders(seat).length)) return void actionbar(player, t("block.kingdomsatwar.seat.occupied"));
    const above = next(b, "Up");
    if (above && firm(above, "Down") && firm(above, "Up")) return void actionbar(player, t("block.kingdomsatwar.seat.obstructed"));
    const front = upper(b.permutation.getState("minecraft:cardinal_direction") ?? "north"), rotation = { x: 0, y: YAW[front] };
    const seat = b.dimension.spawnEntity(SEAT, { x: at.x, y: b.y + params.height / 16 - HIP, z: at.z }, { initialRotation: rotation.y });
    seat.setRotation(rotation);
    if (!seat.getComponent("minecraft:rideable")?.addRider(player)) return void seat.remove();
    player.setRotation(rotation);
    taken.set(seat.id, { seat, at: b.location, id: b.typeId, since: system.currentTick });
    emit("sat", { player, block: b, id: b.typeId });
  },
});

system.runInterval(() => {
  for (const { seat, at, id, since } of taken.values()) {
    try {
      if (!seat.isValid || system.currentTick - since > 4 && !riders(seat).length || look(seat.dimension, at)?.typeId !== id) leave(seat);
    } catch (error) {
      if (!edge(error)) report("Sitz", error);
      leave(seat);
    }
  }
}, 10);
