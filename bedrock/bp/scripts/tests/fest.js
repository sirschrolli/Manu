// Worauf kann man stehen? `isFirm` (world/ground.js) entscheidet nach dem Namen; hier wird es für jeden Block des Spiels mit einem Strahl verglichen.
import { BlockTypes, system } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { isFirm } from "../world/ground.js";

probe("Fester Grund", async ({ ok, dimension, at, wait }) => {
  const place = { x: at.x + 3, y: at.y, z: at.z + 3 }, over = { x: place.x + 0.5, y: place.y + 1.9, z: place.z + 0.5 }, wrong = { fest: [], durchlässig: [] };
  let seen = 0;
  for (const { id } of BlockTypes.getAll()) {
    if (/:(?:moving_block|piston_arm_collision|sticky_piston_arm_collision|structure_void|reserved\d|info_update2?|end_portal|end_gateway|portal|client_request_placeholder_block|unknown|sand|gravel|red_sand|.*concrete_powder|.*anvil|dragon_egg|suspicious_.*|pointed_dripstone|powder_snow|.*_portal)$/.test(id)) continue;
    try {
      dimension.setBlockType(place, id);
      const block = dimension.getBlock(place);
      if (block.typeId !== id || block.isAir || block.isLiquid) continue;
      const hit = dimension.getBlockFromRay(over, { x: 0, y: -1, z: 0 }, { maxDistance: 2, includePassableBlocks: false, includeLiquidBlocks: false }), firm = Boolean(hit && hit.block.y === place.y);
      if (hit && hit.block.y !== place.y && hit.block.typeId === id) continue;      // zwei Blöcke hoch: Der Strahl trifft die obere Hälfte und sagt nichts über die untere
      seen++;
      if (firm !== isFirm(block)) wrong[firm ? "fest" : "durchlässig"].push(id.replace("minecraft:", ""));
    } catch {
      // lässt sich hier nicht setzen
    }
    if (seen % 60 === 0) await system.waitTicks(1);
  }
  dimension.setBlockType(place, "minecraft:air");
  console.warn(`[KAW] ${seen} Blockarten verglichen`);
  for (const [name, list] of Object.entries(wrong)) {
    for (let i = 0; i < list.length; i += 14) console.warn(`[KAW] in Wahrheit ${name}: ${list.slice(i, i + 14).join(" ")}`);
    ok(!list.length, `${list.length} Blockarten sind in Wahrheit ${name}`);
  }
  await wait(5);
}, { seconds: 120 });
