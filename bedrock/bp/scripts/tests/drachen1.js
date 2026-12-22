// Pyrrhon, Glaciara und Voltarion zugleich auf dem Prüfstand (tests/lib/boss.js), jeder auf seinem eigenen Platz.
import { dragon } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

probe("drachen1", t => Promise.all([
  dragon(t, "fire", { x: 300, maybe: ["meteor_rain", "roar"], spots: { bite: 9, magma_fissures: 14, flame_crescents: 14, breath: 14, tail_sweep: 6, air_breath: 22 } }),
  dragon(t, "ice", { x: 700, maybe: ["icicle_rain", "roar"], spots: { bite: 9, breath: 14, frost_beam: 14, frost_spin: 11, tail_sweep: 6, air_breath: 22, shard_nova: 12 } }),
  dragon(t, "lightning", { x: 1100, maybe: ["thunderstorm", "thunder_roar"], spots: { bite: 9, breath: 14, tail_sweep: 6, air_breath: 22, dive_charge: 18, ball_lightning: 10 } }),
]), { seconds: 160 });
