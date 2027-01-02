// Felder am Boden, die eine Weile bleiben: Rauch, Asche, Sporen, Gift. Sie gehören keinem laufenden Angriff – das Monster kann längst weiterkämpfen.
import { system } from "@minecraft/server";
import { guard } from "../core/time.js";
import { halfWidth, victims } from "./strike.js";

const zones = new Set();
let run;

/**
 * Legt ein Feld an: `zone(mob, at, { radius, ticks, every, height, show(zone, t), touch(victim, zone), end(zone) })`. `touch` trifft alle `every`
 * Ticks jeden darin, der kein Monster ist; `grow` ändert den Halbmesser je Tick.
 */
export function zone(mob, at, { radius, ticks, every = 5, height = 2, grow = 0, show, touch, end, who }) {
  const entry = { mob, dimension: mob.dimension, at: { ...at }, radius, ticks, every, height, grow, show, touch, end, who, born: system.currentTick };
  zones.add(entry);
  run ??= system.runInterval(guard("Felder", turn), 1);
  return entry;
}
export const closeZone = entry => zones.delete(entry);

function turn() {
  if (!zones.size) {
    system.clearRun(run);
    run = undefined;
    return;
  }
  for (const z of zones) {
    const t = system.currentTick - z.born;
    if (t > z.ticks || !z.mob.isValid) {
      zones.delete(z);
      z.end?.(z);
      continue;
    }
    z.radius += z.grow;
    z.show?.(z, t);
    if (t % z.every) continue;
    for (const victim of z.who?.(z) ?? victims(z.mob, z.at, z.radius + 1)) {
      const to = victim.location;
      if (Math.hypot(to.x - z.at.x, to.z - z.at.z) <= z.radius + halfWidth(victim) && to.y - z.at.y < z.height && to.y - z.at.y > -1.5) z.touch?.(victim, z);
    }
  }
}
