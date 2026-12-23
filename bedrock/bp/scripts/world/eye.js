// Enderaugen weisen den Weg zum nächsten Sternensturz: Er trägt das Portal ins Ende und tritt in Java an die Stelle der Festung. Wie die Festungen liegen
// die ersten drei in einem Ring um den Ursprung; steht ein anderer näher, zeigt das Auge dorthin.
import { ItemStack, system, world } from "@minecraft/server";
import { particle, sound } from "../core/fx.js";
import { struck } from "../core/ray.js";
import { guard, report } from "../core/time.js";
import { reserve } from "./plan.js";
import { CELL, entryAt, isSettled, placesNear } from "./places.js";

const EYE = "minecraft:ender_eye", STAR = "fallen_star", OVERWORLD = "minecraft:overworld";
/** Wie die Festungen in Java: drei im ersten Ring, so weit vom Ursprung */
const COUNT = 3, NEAR = 1300, FAR = 2700;
/** So lange fliegt ein Auge (Ticks), so weit und so hoch; so oft übersteht es den Flug */
const FLIGHT = 80, REACH = 12, RISE = 8, SURVIVES = 0.8;
/** So viel sinkt ein Gegenstand je Tick */
const FALLS = 0.04;

/** Merkt die drei im Ring vor (jede Welt hat ihre eigenen: Der Winkel hängt am Weltsamen). */
function ring(dimension) {
  let seed = 0;
  for (const c of String(world.seed ?? "")) seed = (seed * 31 + c.charCodeAt(0)) >>> 0;
  const start = ((seed % 3600) / 3600) * Math.PI * 2;
  for (let i = 0; i < COUNT; i++) {
    const far = NEAR + ((seed >>> (i * 5)) % 1000) * ((FAR - NEAR) / 1000);
    if (placesNear(dimension, { x: Math.cos(start + (i * Math.PI * 2) / COUNT) * far, z: Math.sin(start + (i * Math.PI * 2) / COUNT) * far }, 900, STAR, true).length) continue;
    for (let turn = 0; turn < 24; turn++) {
      const a = start + (i * Math.PI * 2) / COUNT + (turn % 2 ? 1 : -1) * Math.ceil(turn / 2) * 0.08, cx = Math.floor((Math.cos(a) * far) / CELL), cz = Math.floor((Math.sin(a) * far) / CELL);
      if (isSettled("overworld", cx, cz) || entryAt("overworld", cx, cz)) continue;
      reserve("overworld", STAR, (cx + 0.5) * CELL, (cz + 0.5) * CELL);
      break;
    }
  }
}
/** Der nächste Sternensturz (auch wenn er noch nicht gebaut ist) */
export function nearestStar(dimension, location) {
  const far = 30000;
  if (!world.getDynamicProperty("kaw:sterne")) {
    ring(dimension);
    world.setDynamicProperty("kaw:sterne", true);
  }
  return placesNear(dimension, location, far, STAR, true)[0];
}

async function fly(player) {
  const { dimension } = player, from = player.getHeadLocation(), star = nearestStar(dimension, from);
  if (!star) return;
  if (player.getGameMode() !== "Creative") spend(player);
  const dx = star.x + 0.5 - from.x, dz = star.z + 0.5 - from.z, far = Math.max(0.1, Math.hypot(dx, dz)), way = { x: dx / far, z: dz / far };
  const goal = far <= REACH ? { x: star.x + 0.5, y: star.y, z: star.z + 0.5 } : { x: from.x + way.x * REACH, y: from.y + RISE, z: from.z + way.z * REACH };
  sound(dimension, "random.bow", from, { volume: 0.5, pitch: 0.4 });
  // (das Auge des Spiels lässt sich nicht rufen: Hier fliegt der Gegenstand selbst – über den Kopf hinweg, sonst höbe ihn der Werfer gleich wieder auf)
  const start = { x: from.x + way.x, y: from.y + 1.1, z: from.z + way.z }, eye = dimension.spawnItem(new ItemStack(EYE), start);
  for (let tick = 1; tick <= FLIGHT; tick++) {
    await system.waitTicks(1);
    if (!eye.isValid) return;
    const share = Math.min(1, tick / (FLIGHT * 0.75)), ease = 1 - (1 - share) ** 2, at = eye.location;
    const want = { x: start.x + (goal.x - start.x) * ease, y: start.y + (goal.y - start.y) * ease + Math.sin(tick * 0.25) * 0.06, z: start.z + (goal.z - start.z) * ease };
    eye.clearVelocity();
    eye.applyImpulse({ x: want.x - at.x, y: want.y - at.y + FALLS, z: want.z - at.z });
    if (tick % 2 === 0) particle(dimension, "portal", at, { count: 2, spread: { x: 0.15, y: 0.15, z: 0.15 } });
  }
  if (Math.random() < SURVIVES) return;
  const at = { ...eye.location };
  eye.remove();
  sound(dimension, "entity.ender_eye.death", at, { volume: 1.3 });
  particle(dimension, "portal", at, { count: 40, spread: { x: 0.4, y: 0.4, z: 0.4 }, speed: 0.4 });
}
/** Nimmt ein Auge aus der Hand. */
function spend(player) {
  const slot = player.getComponent("minecraft:equippable").getEquipmentSlot("Mainhand"), stack = slot.getItem();
  if (stack?.typeId !== EYE) return;
  if (stack.amount > 1) slot.amount = stack.amount - 1;
  else slot.setItem(undefined);
}
world.beforeEvents.itemUse.subscribe(guard("Enderauge", event => {
  const { source: player, itemStack } = event;
  if (itemStack?.typeId !== EYE || player.dimension.id !== OVERWORLD) return;
  // in den Rahmen eines Portals gehört es hinein
  const aim = struck(player.dimension, player.getHeadLocation(), player.getViewDirection(), 6);
  if (aim?.block.typeId === "minecraft:end_portal_frame") return;
  event.cancel = true;
  system.run(() => player.isValid && fly(player).catch(error => report("Enderauge", error)));
}));
