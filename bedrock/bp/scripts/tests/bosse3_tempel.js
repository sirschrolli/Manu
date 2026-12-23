// Priesterin und König: Ignara und Phasmor auf dem Prüfstand.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

const size = 30;
probe("bosse3_tempel_a", t => trials(t, {
  ignara: { size, spots: { lash: 4, snare: 10, wave: 5, pillars: 8, wreath: 8, opal_rain: 9, call: 8, dive: 9 }, linger: { wave: 40, pillars: 40, wreath: 30 } },
  phasmor: { size, spots: { slash: 3.4, blink: 8, hurl: 10, rifts: 8, gaze: 9, storm: 6 }, linger: { hurl: 40 }, maybe: ["stagger"] },
}), { seconds: 150 });
probe("bosse3_tempel_b", t => trials(t, {
  sordin: { size, spots: { swing: 3.4, sonic: 10, chord: 6, notes: 9, silence: 8, echo: 9 }, linger: { chord: 40, notes: 70, echo: 30 }, maybe: ["stagger"] },
}), { seconds: 150 });
