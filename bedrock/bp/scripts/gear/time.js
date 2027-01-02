// „Ins Stocken geraten“: was die Uhrwerke der Zeitwächter mit einem Gegner machen (Rüstung und Minutenzeiger).
import { ringOf } from "../magic/fx.js";
import { body, inflict, roll, size, snd } from "./lib.js";

export function stall(entity) {
  inflict(entity, "slowness", 50, 2);
  inflict(entity, "mining_fatigue", 50, 1);
  ringOf(entity.dimension, "glow", body(entity, 0.6), Math.max(0.8, size(entity).w * 0.7), { n: 12, spin: 120, color: 0xffb347, size: 0.16, ticks: 12 });
  snd(entity.dimension, "kingdomsatwar:item.timewarden.tick", entity.location, 0.9, roll(0.9, 0.2));
}
