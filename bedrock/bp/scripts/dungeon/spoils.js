// Was Beute aus den Dungeons dort selbst bewirkt: die Schriftrolle der Heimkehr, der Kompass der Tiefe und die Verzauberung „Grabesruhe“.
import { system } from "@minecraft/server";
import { alive } from "../core/combat.js";
import { particle, sound } from "../core/fx.js";
import { onUse } from "../core/press.js";
import { actionbar, t, tell } from "../core/text.js";
import { guard } from "../core/time.js";
import { yawTo } from "../core/vec.js";
import { magic } from "../craft/pieces.js";
import { gesture, lower } from "../gear/arms.js";
import { consume } from "../gear/lib.js";
import { arrow } from "../story/icons.js";
import { onRest } from "./curses/body.js";
import { homecoming } from "./curses/group.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "./generated/plan.js";
import { escape, onGrave } from "./passage.js";
import { onVisit } from "./realm.js";
import { dungeonOf, plays } from "./record.js";
import { inRealm } from "./wards.js";

// ------------------------------------------------------------------------------------------------ Grabesruhe: bleibt dem Toten ganz und zerfällt nie
const rests = stack => magic(stack, "grave_rest") > 0;
onGrave(rests);
onRest(rests);

// ------------------------------------------------------------------------------------------------ Die Schriftrolle der Heimkehr
const SCROLL = "kingdomsatwar:return_scroll", READ = 40;
const held = player => player.getComponent("minecraft:equippable")?.getEquipment("Mainhand");
/** Wer gerade liest: Kennung -> Tick, in dem er begann. */
const reading = new Map();
/** Zwei Atemzüge lang liest er (wer die Schriftrolle weglegt oder stirbt, hört auf), dann steht er draußen – mit aller Beute. */
export function read(player) {
  if (!inRealm(player.dimension) || !dungeonOf(player)) return void actionbar(player, "§7", t("message.kingdomsatwar.return_scroll.outside"));
  if (reading.has(player.id)) return;
  const { id } = player;
  reading.set(id, system.currentTick);
  gesture(player, "read");
  sound(player.dimension, "BOOK_PAGE_TURN", player.location, { pitch: 0.8 });
  player.addEffect("slowness", READ, { amplifier: 2, showParticles: false });
  let ticks = 0;
  const run = system.runInterval(guard("Schriftrolle der Heimkehr", () => {
    ticks += 4;
    const reads = player.isValid && alive(player) && held(player)?.typeId === SCROLL && inRealm(player.dimension);
    if (reads && ticks < READ) {
      const { x, y, z } = player.location;
      particle(player.dimension, "enchant", { x, y: y + 1, z }, { count: 8, spread: { x: 0.6, y: 0.4, z: 0.6 }, speed: 0.6 });
      particle(player.dimension, "end_rod", { x, y: y + 0.5, z }, { count: 2, spread: { x: 0.4, y: 0.6, z: 0.4 }, speed: 0.02 });
      return;
    }
    system.clearRun(run);
    reading.delete(id);
    lower(player, "read");
    if (reads) home(player);
  }), 4);
}
function home(player) {
  // Gemeinsame Heimkehr: alle mit – oder, fehlt einer, niemand; dann bleibt die Schriftrolle
  const along = plays(player) ? homecoming(player) : [];
  if (!along) return;
  const { x, y, z } = player.location;
  particle(player.dimension, "reverse_portal", { x, y: y + 0.9, z }, { count: 60, spread: { x: 0.4, y: 0.9, z: 0.4 }, speed: 0.15 });
  sound(player.dimension, "ILLUSIONER_MIRROR_MOVE", player.location, { pitch: 0.9 });
  consume(player);
  for (const mate of along) escape(mate);
  escape(player);
  tell(player, "§6", t("message.kingdomsatwar.return_scroll.home"));
}
onUse(guard("Schriftrolle der Heimkehr", ({ source, itemStack }) => {
  if (itemStack?.typeId === SCROLL) read(source);
}));

// ------------------------------------------------------------------------------------------------ Der Kompass der Tiefe
const COMPASS = "kingdomsatwar:depth_compass";
/** Wohin er auf dieser Ebene zeigt: { at, key } – zum Tor des Wächters, solange er lebt, dann zur Treppe hinab, zuunterst zur Schatzkammer. */
export function target(dungeon, floor) {
  const { plan, index, corner } = dungeon;
  if (floor < 0 || floor >= plan.floors) return undefined;
  const middle = room => ({ x: corner.x + (room.i0 + room.i1 + 1) * 7 + 0.5, y: DungeonRealm.floorY(room.floor), z: corner.z + (room.j0 + room.j1 + 1) * 7 + 0.5 });
  if (!dungeon.open(floor)) {
    const door = plan.bossDoor(floor), lair = plan.lair(floor);
    if (!door) return lair && { at: middle(lair), key: "lair" };
    const { x, y, z } = DungeonRealm.cellCenter(index, floor, door.i, door.j);
    return { at: { x: x + door.dir.x * 7 + 0.5, y, z: z + door.dir.z * 7 + 0.5 }, key: "lair" };
  }
  const stairs = plan.stairs(floor);
  if (stairs) {
    const { x, y, z } = DungeonRealm.cellCenter(index, floor, stairs[0], stairs[1]);
    return { at: { x: x + 0.5, y, z: z + 0.5 }, key: "stairs" };
  }
  const vault = plan.first(Kind.VAULT);
  return vault?.floor === floor ? { at: middle(vault), key: "treasure" } : undefined;
}
// (die Nadel eines Gegenstands kann ein Script nicht drehen: Wer ihn in der Hand hält, sieht den Pfeil über der Schnellleiste)
onVisit((dungeon, player) => {
  const worn = player.getComponent("minecraft:equippable");
  if (!worn || ![worn.getEquipment("Mainhand"), worn.getEquipment("Offhand")].some(stack => stack?.typeId === COMPASS)) return;
  const found = target(dungeon, dungeon.floorOf(player.location));
  if (!found) return;
  const turn = (yawTo(player.location, found.at) - player.getRotation().y) / 45, far = Math.hypot(found.at.x - player.location.x, found.at.z - player.location.z);
  actionbar(player, arrow(turn), " §6", t(`kaw.dungeon.map.${found.key}`), " §7– ", t("kaw.map.blocks", far < 20 ? Math.round(far) : Math.round(far / 5) * 5));
});
