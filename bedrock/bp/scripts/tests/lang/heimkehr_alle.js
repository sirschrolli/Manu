// Jeder Boss, 55 Blöcke unter und hundert Blöcke neben seinem Platz: Er kommt zurück und kämpft weiter (boss/core/home.js). Den kurzen Teil prüft ../bossheimkehr.js in jedem Lauf.
import { BODIES } from "../../data/bosses.js";
import { parade } from "../lib/heimkehr.js";
import { probe } from "../lib/probe.js";

const ALL = Object.keys(BODIES), GROUP = 7;
for (let i = 0; i < ALL.length; i += GROUP) {
  probe(`heimkehr_${i / GROUP + 1}`, t => parade(t, ALL.slice(i, i + GROUP), { x: 7200, z: 400 * (i / GROUP + 1) }), { seconds: 120 });
}
