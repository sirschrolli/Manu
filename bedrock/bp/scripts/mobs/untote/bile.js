// Galle (Java: BilePuddle): Wo ein Zombie hinspuckt, bleibt eine Pfütze liegen. Wer darin steht, kommt kaum voran, und sie ätzt. Nach ein paar Sekunden trocknet sie ein.
import { system } from "@minecraft/server";
import { effect } from "../../core/combat.js";
import { every } from "../../core/time.js";
import { BILE } from "../../data/untote.js";
import { dust, groundOr } from "../fx.js";
import { bodies, deal } from "../strike.js";

const RADIUS = 1.7, LIFE = 150, SPREADS = 9, DRIES = 26, DAMAGE = 1.5;
/** Kennung -> { puddle, mob, color, at, born, dry } */
const puddles = new Map();

export function spill(z, spot) {
  const { mob, kind } = z, at = groundOr(mob.dimension, { ...spot, y: spot.y + 0.6 });
  let puddle;
  try {
    puddle = mob.dimension.spawnEntity("kingdomsatwar:bile_puddle", at);
  } catch {
    return undefined;           // nicht geladen
  }
  puddle.setProperty("kingdomsatwar:look", kind);
  puddle.setRotation({ x: 0, y: Math.random() * 360 });
  puddles.set(puddle.id, { puddle, mob, color: BILE[kind], at, born: system.currentTick });
  return puddle;
}

every(1, () => {
  if (!puddles.size) return;
  for (const [id, entry] of puddles) {
    const { puddle, mob, at, color } = entry, age = system.currentTick - entry.born;
    if (!puddle.isValid || age >= LIFE) {
      puddles.delete(id);
      if (puddle.isValid) puddle.remove();
      continue;
    }
    if (age >= LIFE - DRIES && !entry.dry) puddle.setProperty("kingdomsatwar:state", (entry.dry = 1));
    if (age % 16 === 4 && !entry.dry) dust(puddle.dimension, { ...at, y: at.y + 0.08 }, color, { count: 4, wide: 1.1, high: 0.02, rise: 0.4, size: 0.8, life: 0.9 });
    if (age % 5 || age > LIFE - DRIES / 2) continue;
    const spread = 1 - (1 - Math.min(1, age / SPREADS)) ** 2, reach = RADIUS * spread + 0.2;
    for (const victim of bodies(puddle.dimension, at, RADIUS + 1)) {
      const to = victim.location;
      if (Math.hypot(to.x - at.x, to.z - at.z) > reach || Math.abs(to.y - at.y) > 0.9) continue;
      effect(victim, "slowness", 30, 2);
      if (age % 20 === 0) deal(mob.isValid ? mob : undefined, victim, DAMAGE, { cause: "magic" });
    }
  }
}, "Galle");
