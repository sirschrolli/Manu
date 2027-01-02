// Schrolli der Schöpfer auf dem Prüfstand: jede Kunst jeder Gestalt einmal. Seine Verwandlungen, die Bühnen und der Altar: bosse2_schrolli_hof.js.
import { probe } from "./lib/probe.js";
import { trial } from "./lib/boss.js";
import { become } from "../boss/welten/schrolli.js";
import { BLADE_ARTS } from "../boss/welten/schrolli_klinge.js";
import { SKY_ARTS } from "../boss/welten/schrolli_himmel.js";
import { SUN_ARTS } from "../boss/welten/schrolli_sonne.js";
import { TRUE_ARTS } from "../boss/welten/schrolli_wahr.js";

const ID = "kingdomsatwar:schrolli", NEAR = { smite: 7, blink: 6, rise: 4, strike: 5, dash: 12, whirl: 4, guard: 4, counter: 5, sunwheel: 10, prism: 12, supernova: 9, world_blade: 9, sun_cleave: 9, planets: 9, twin_halos: 7, sunbeam: 14, eye_beams: 16 };
const arts = list => list.map(a => a.name);
const LINGER = { seraphs: 130, halo: 30, orb: 30, planets: 40, descend: 40, smite: 40, plunge: 45, whirl: 40, comet: 45, slashes: 30, choir: 50 };
const run = (name, form, only, x) => probe(name, t => trial(t, ID, { x, size: 48, only, spots: Object.fromEntries(only.map(a => [a, NEAR[a] ?? 8])), linger: LINGER, finish: false, phases: false, maybe: ["recreation", "stunned", "flare", "constellation", "eye_beams"],
  async prepare(boss, me, name, act) {
    if ((boss.data.keep.form ?? 1) !== form) become(boss, form);
    boss.data.keep.done = "supernova;apocalypse;recreation;solar;solar2;";
    boss.health.resetToMaxValue();
    // „Es werde Licht!“ blendet nur, wer hinsieht
    if (name === "word") await act("lookAt", { x: boss.home.x, y: boss.home.y + 17, z: boss.home.z });
  } }).then(async ({ boss, me, body, place }) => {
  // Die Glutwände haben Lücken: Wer Glück hat, steht in einer – nicht viermal
  for (let i = 0, hit = !only.includes("flare"); boss?.valid && !hit; i++) {
    if (!t.ok(i < 4, "flare trifft nie")) break;
    body.heal();
    body.take();
    boss.force("flare", me);
    await t.wait(130);
    hit = body.take().length > 0;
  }
  boss?.leave();
  place?.clean();
}), { seconds: 420 });

run("schrolli_himmel", 1, arts(SKY_ARTS), 400);
run("schrolli_klinge", 1, arts(BLADE_ARTS).filter(a => !["world_blade", "sun_cleave"].includes(a)), 700);
run("schrolli_wahr", 2, [...arts(TRUE_ARTS), "world_blade", "strike", "lances"], 1000);
run("schrolli_sonne", 3, [...arts(SUN_ARTS), "sun_cleave", "light_cage", "slashes"], 1300);
