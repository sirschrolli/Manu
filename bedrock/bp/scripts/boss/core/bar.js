// Die Leiste eines Bosses: welche er hat und wann man sie sieht. Was sie zeigt, rechnet gauge.js aus seinem Leben; Namen und Bilder kennt das Gerät (bossbars.py).
//
//   bar: "fire"     welche Leiste (data/bars.js, aus tools/kaw/bossbars.json); mitten im Kampf: setBar(boss, "schrolli_true")
import { report } from "../../core/time.js";
import { BARS } from "../../data/bars.js";
import { openGauge } from "./gauge.js";

/** Früher stand am Wesen ein Kennzeichen als Name: In alten Welten kommt es fort, wenn der Boss geladen wird. */
const OLD = "§1§e§5";
/** Wach oder nicht: daran hängt, ob er von selbst Laute gibt (Komponentengruppe kaw:leiste in tools/kaw/bosses.py). */
function stir(boss, on) {
  try {
    boss.entity.triggerEvent(on ? "kaw:leiste_an" : "kaw:leiste_aus");
    if (boss.entity.nameTag.startsWith(OLD)) boss.entity.nameTag = "";
  } catch (error) {
    report(`Leiste ${boss.name}`, error);
  }
}

function life(boss) {
  if (boss.share !== undefined) return boss.share;
  const health = boss.entity.getComponent("minecraft:health");
  return health.currentValue / health.effectiveMax;
}

export function setBar(boss, name) {
  boss.bar = name;
  if (boss.gauge) boss.gauge.bar = name;
}

export function showBar(boss) {
  if (boss.barOn) return;
  boss.barOn = true;
  stir(boss, true);
  if (!BARS[boss.bar]) return;
  boss.gauge = openGauge({
    bar: boss.bar, range: boss.body?.hud ?? 48, dark: !!boss.body?.dark, life: () => life(boss),
    at: () => (boss.valid ? { where: boss.dimension ?? boss.entity.dimension, spot: boss.pos ?? boss.entity.location } : undefined),
    state: () => ({ shield: !!(boss.shielded || boss.armored), rage: !!boss.fury?.enraged, last: !!boss.lastStand, calm: boss.state === "awakening" }),
  });
}
/** `fallen`: Er ist besiegt, die Leiste läuft vorher leer. */
export function hideBar(boss, { fallen = false } = {}) {
  boss.barOn = false;
  boss.gauge?.close({ fallen });
  boss.gauge = undefined;
  if (boss.valid) stir(boss, false);
}
