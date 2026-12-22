// Die alten Mini-Bosse mit eigenen Künsten auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

probe("bosse3_alte_a", t => trials(t, {
  brood_mother: { maybe: ["brood"], spots: { web: 8, pounce: 8 } }, crypt_king: { maybe: ["raise"], spots: { cleave: 3 } },
  rune_warden: { maybe: ["ward"], spots: { beam: 10, ward: 3 } }, troll_father: { spots: { boulder: 12, spin: 4, roar: 6 } },
}), { seconds: 150 });
probe("bosse3_alte_b", t => trials(t, {
  minotaur: { spots: { charge: 10, whirl: 3 } }, cyclops: { spots: { boulder: 12, smash: 3.2, grab: 2.4, blind: 2.4 }, maybe: ["blind"] },
  necromancer: { maybe: ["raise", "blink", "harvest"], spots: { stab: 1.8, bolt: 9 } },
}), { seconds: 150 });
