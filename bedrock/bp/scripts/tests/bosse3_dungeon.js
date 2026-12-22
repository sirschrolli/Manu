// Die Wächter und Herren der Dungeons auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

probe("bosse3_dungeon_a", t => trials(t, {
  sand_pharaoh: { maybe: ["servants"] }, jackal_warden: { maybe: ["scarabs"] }, spider_queen: { maybe: ["brood"] }, spider_knight: { maybe: ["brood"] },
}), { seconds: 120 });
probe("bosse3_dungeon_b", t => trials(t, {
  fungal_colossus: { maybe: ["puffers"] }, mycelium_mother: { maybe: ["brood"] }, brass_sentinel: { maybe: ["rollers"] }, clockmaker: { maybe: ["automatons"] },
}), { seconds: 120 });
