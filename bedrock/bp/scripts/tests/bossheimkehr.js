// Kein Boss bleibt unter oder weit neben seiner Bühne: Aus jedem Gerüst einer oder zwei stehen plötzlich 55 Blöcke tiefer, dann hundert Blöcke daneben – und gleich darauf wieder an
// ihrem Platz (boss/core/home.js). Alle Bosse: lang/heimkehr_alle.js, in ihren echten Horten und Kampfwelten: lib/welten.js, `site`.
import { probe } from "./lib/probe.js";
import { parade } from "./lib/heimkehr.js";

probe("bossheimkehr", t => parade(t, ["nature_dragon_boss", "fire_mage", "stone_keeper", "gorrak", "glutschmied", "anni_troll", "shattered_king", "schrolli"], { x: 7200 }), { seconds: 90 });
