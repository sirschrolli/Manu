// Gefahren im Kampfplatz: Ab der zweiten Phase schlägt alle paar Sekunden etwas vom Himmel oder aus dem Boden ein – ein Kreis zeigt anderthalb
// Sekunden vorher, wo (BossHazards in Java). `hazards: hazards("fire")` in der Beschreibung des Bosses.
import { randInt } from "../../core/vec.js";
import { AFFLICT, give } from "./foes.js";
import { bolt, burst, circle, pillar, stand } from "./fx.js";
import { shoot } from "./shots.js";

const FUSE = 34, FALL = 16;
/** Was sich herabstürzt; die übrigen Elemente schlagen am Ort ein: [Halbmesser, Schaden, Folge, zu sehen, Hub]. */
const FALLS = { fire: "meteor", ice: "icicle", earth: "boulder", nature: "seed" };
const STRIKES = {
  lightning: [2.8, 7, e => AFFLICT.stun(e, 1), (d, at) => bolt(d, at)],
  water: [2.6, 6, e => AFFLICT.soak(e, 4), (d, at) => pillar(d, at, 1.4, 6, 14, 0x4fd0f0), 1.1],
  shadow: [3, 7, e => give(e, "darkness", 60, 0), (d, at) => stand(d, "fist", at, { width: 3, height: 3.4, ticks: 18, color: 0x7a3ac8 })],
};
const NOISE = { water: ["GENERIC_SPLASH", 2.5, 0.6], shadow: ["SCULK_SHRIEKER_SHRIEK", 2, 0.5] };

export const hazards = (element, { from = 2, damage, pause = phase => (phase >= 3 ? 70 : 130), count = phase => (phase >= 3 ? 2 : 1), tall = 24 } = {}) => ({
  tick(boss) {
    if (boss.phase < from) return;
    boss.data.hazard ??= 80;
    if (--boss.data.hazard > 0) return;
    boss.data.hazard = Math.round(pause(boss.phase) * (1.15 - 0.35 * boss.rage)) + randInt(0, 29);
    const foes = boss.around(boss.arena, boss.reach, tall);
    for (let i = 0; i < count(boss.phase) && foes.length; i++) {
      // etwas voraus, in Laufrichtung: Stehenbleiben hilft nicht
      const e = foes[randInt(0, foes.length - 1)], v = e.getVelocity(), l = e.location;
      const at = boss.ground({ x: l.x + v.x * 8 + (Math.random() - 0.5) * 3, y: l.y, z: l.z + v.z * 8 + (Math.random() - 0.5) * 3 }, 4, 12);
      const shot = FALLS[element], [radius, hurts, afflict, show, lift = 0] = STRIKES[element] ?? STRIKES.shadow;
      circle(boss.dimension, at, shot ? 3 : radius, FUSE, { color: boss.color, sprite: element });
      boss.sound("NOTE_BLOCK_BASEDRUM", 1.5, 0.5, at);
      if (shot) {
        boss.after(FUSE - FALL, () => {
          const top = { x: at.x + (Math.random() - 0.5) * 4, y: at.y + 24, z: at.z + (Math.random() - 0.5) * 4 };
          shoot(boss, shot, top, { x: at.x - top.x, y: at.y - top.y, z: at.z - top.z }, 1.5, damage ?? 7);
        });
      } else {
        boss.after(FUSE, () => {
          show(boss.dimension, at);
          burst(boss.dimension, element, { ...at, y: at.y + 0.5 }, { n: 20, radius: radius * 0.4, speed: 4 });
          boss.sound(...(NOISE[element] ?? NOISE.shadow), at);
          boss.hit(boss.around(at, radius, 4), { damage: damage ?? hurts, afflict, push: [0, lift], from: at });
        });
      }
    }
  },
});
