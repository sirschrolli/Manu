// Zu zweit an die Horte mit Kampfwelt (tests/lib/zu_zweit.js), zweiter Teil: Thronsiegel, Hortsiegel, Altar des Schöpfers.
import { probe } from "./lib/probe.js";
import { pairAt } from "./lib/zu_zweit.js";
import { become } from "../boss/welten/schrolli.js";

probe("zu_zweit_koenig", t => pairAt(t, "throne_seal", "shattered_king", { x: 3000, dy: -4, at: [4, 14], story: true }), { seconds: 240 });
probe("zu_zweit_fresser", t => pairAt(t, "hoard_seal", "world_eater", { x: 3300, dy: -4, at: [12, 19], story: true }), { seconds: 240 });
probe("zu_zweit_schrolli", t => pairAt(t, "creator_altar", "schrolli", { x: 3600, at: [2, 2], story: true, phase: 0,
  last: boss => (become(boss, 3), (boss.data.keep.done = "supernova;apocalypse;recreation;solar;solar2;")) }), { seconds: 300 });
