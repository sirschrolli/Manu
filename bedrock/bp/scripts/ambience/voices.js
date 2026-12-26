// Treffer im Nahkampf klingen nach dem Wesen, das trifft: der Biss des Drachen, die Hauer des Keilers (in Java doHurtTarget).
import { short } from "../core/body.js";
import { afterDamage } from "../core/damage.js";
import { sound } from "../core/fx.js";
import { HITS } from "../data/voices.js";
import { fights } from "../mobs/fight.js";

afterDamage("Trefferklang", hit => {
  if (!hit.melee || hit.attacker.typeId === "minecraft:player" || fights.get(hit.attacker.id)?.art?.own) return;      // (eigene Künste bringen ihren Laut selbst mit)
  const [id, volume, low, high] = HITS[short(hit.attacker)] ?? [];
  if (id) sound(hit.attacker.dimension, id, hit.attacker.location, { volume, pitch: low + Math.random() * (high - low), exact: true });
});
