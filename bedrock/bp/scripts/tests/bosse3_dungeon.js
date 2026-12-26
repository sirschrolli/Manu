// Die Wächter und Herren der Dungeons auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

probe("bosse3_dungeon_a", t => trials(t, {
  sand_pharaoh: {}, jackal_warden: {}, spider_queen: {}, spider_knight: {},
}), { seconds: 120 });
probe("bosse3_dungeon_b", t => trials(t, {
  fungal_colossus: {}, mycelium_mother: {}, brass_sentinel: {}, clockmaker: {},
}), { seconds: 120 });
