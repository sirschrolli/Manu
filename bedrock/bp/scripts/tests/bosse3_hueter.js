// Die sechs Hüter auf dem Prüfstand: jede Kunst, der Zorn, der Sieg mit Beute.
import { probe } from "./lib/probe.js";
import { trials } from "./lib/bosse3.js";

const size = 34;
probe("bosse3_hueter_a", t => trials(t, {
  stone_keeper: { size, spots: { smash: 3, stomp: 4, boulder: 12, crystals: 9, cage: 8, leap: 11, beam: 9 }, maybe: ["stagger"] },
  sea_witch: { size, spots: { ink: 9, whirlpool: 8, song: 8, bubble: 8, coral: 8, curse: 8, tail: 3 }, linger: { bubble: 50 } },
  soul_shepherd: {
    size, spots: { hook: 9, lantern: 4, wisps: 9, bell: 6, fog: 8, pen: 8, crash: 2.6, storm: 4 }, linger: { wisps: 50 },
    // im Pferch geschieht einem nichts – erst, wer durch den Zaun will, brennt
    prepare: (boss, me, art) => art === "pen" && boss.after(34, () => me.teleport({ ...me.location, z: me.location.z + 4 })),
  },
}), { seconds: 200 });
probe("bosse3_hueter_b", t => trials(t, {
  star_weaver: { size, spots: { bite: 3, thread: 10, web: 9, constellation: 8, starfall: 9, cocoon: 5, drop: 8, spindle: 7 }, maybe: ["leap"] },
  hour_warden: { size, spots: { sweep: 3.5, strike: 3, gears: 8, time_stop: 8, pendulum: 8, hourglass: 8, blink: 8, tolls: 6 }, maybe: ["rewind", "stagger"], linger: { hourglass: 95 } },
  robber_knight: { size, spots: { charge: 12, thrust: 4.5, trample: 4, volley: 9, smash: 3, whirl: 2.8, bash: 3, wall: 2.4 }, maybe: ["halt", "stagger"] },
}), { seconds: 240 });
