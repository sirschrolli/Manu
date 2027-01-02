// Die Leiste des Wilden Jägers: Sie steht mit denen der Bosse oben am Bildschirm (boss/core/gauge.js, tools/kaw/bossbars.json).
import { openGauge } from "../../boss/core/gauge.js";
import { accompany } from "../../boss/core/music.js";

/** Wesen -> { gauge, enraged } */
const shown = new Map();

export function bar(entity, name, { on = true, enraged = false } = {}) {
  const own = shown.get(entity.id);
  if (!on || !entity.isValid) {
    own?.gauge.close({ fallen: !entity.isValid || !(entity.getComponent("minecraft:health")?.currentValue > 1) });
    shown.delete(entity.id);
    if (entity.isValid && entity.nameTag.startsWith("§1§e§5")) entity.nameTag = "";      // das Kennzeichen früherer Fassungen
    return;
  }
  if (own) return void (own.enraged = enraged);
  const life = entity.getComponent("minecraft:health"), entry = { enraged };
  entry.gauge = openGauge({
    bar: name, range: 48, life: () => (entity.isValid ? life.currentValue / life.effectiveMax : 0), at: () => (entity.isValid ? { where: entity.dimension, spot: entity.location } : undefined),
    state: () => ({ rage: entry.enraged }),
  });
  shown.set(entity.id, entry);
  accompany(entity, { theme: "dark", share: () => life.currentValue / life.effectiveMax, active: () => shown.get(entity.id) === entry });
}
