// Wie lange wartet jemand auf seinen Weg? Erst ein Dorf mit sechzehn Bewohnern am Morgen (alle gehen zugleich zur Arbeit), dann dreißig Bürger auf demselben Platz, die
// immer wieder woandershin wollen, auch dorthin, wo kein Weg hinführt. Ziel: niemand wartet länger als drei Sekunden (sechzig Ticks), und kein Tick kommt dadurch spät.
//   SCHWACH=50 LAST=1 BETA=1 TESTS=wege_morgens … 600
import { system, world } from "@minecraft/server";
import { lead } from "../../core/mind.js";
import { course, standNear, tally, trouble, WALK, walkTo } from "../../core/walk.js";
import { measure, phase } from "../lib/messung.js";
import { stay } from "../lib/ortschaft.js";
import { probe } from "../lib/probe.js";

const LONGEST = 60, DAY = 24000, plain = { counting: 0, profile: 0 };
const share = (list, p) => list[Math.min(list.length - 1, Math.floor(list.length * p))] ?? 0;
/** Hört eine Weile bei jeder Suche mit und schreibt auf, wie lange die gewartet haben, die dabei standen. */
async function overhear(name, run) {
  const stood = [], went = [], steps = [], lost = [];
  trouble.found = (walk, { waited, steps: n, reached, keep }) => {
    (keep ? went : stood).push(waited);
    (reached ? steps : lost).push(n);
  };
  const before = { ...tally };
  await run();
  trouble.found = undefined;
  for (const list of [stood, went, steps, lost]) list.sort((a, b) => a - b);
  const row = list => `${list.length} (Mitte ${share(list, 0.5)}, 95 % unter ${share(list, 0.95)}, höchstens ${list.at(-1) ?? 0})`;
  console.warn(`[KAW] WEGE ${name}: wer stand, wartete Ticks ${row(stood)}; wer weiterging ${row(went)}; Schritte mit Ziel ${row(steps)}, ohne ${row(lost)}; über drei Sekunden warteten ${stood.filter(w => w > LONGEST).length}; angekommen ${tally.arrived - before.arrived}, verloren ${tally.lost - before.lost}, versetzt ${tally.jumps - before.jumps}, gehoben ${tally.hops - before.hops}`);
  return stood.at(-1) ?? 0;
}

probe("Wege am Morgen", async ({ ok, player, wait }) => {
  const people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Gast${i + 1}`, mode: "Creative" })).me);
  world.setAbsoluteTime(DAY * 10 + 22000);
  const found = await stay("village_timber", people, wait, async place => {
    const { dimension } = people[0];
    // alle zugleich zur Arbeit
    world.setAbsoluteTime(DAY * 11 + 940);
    const village = await overhear("Dorf am Morgen", () => measure("Dorf am Morgen", { wait, seconds: 45, ...plain }));
    ok(village <= LONGEST, `im Dorf wartete jemand ${village} Ticks auf seinen Weg`);
    // dreißig Bürger auf dem Platz, jeder will immer wieder woandershin; jedes fünfte Ziel ist zugemauert (ein Platz in einer Wand oder unter einem Dach ohne Tür)
    dimension.getEntities({ type: "kingdomsatwar:villager" }).forEach(e => e.remove());
    const homes = place.people().map(({ x, y, z }) => ({ x: Math.floor(x) + 0.5, y, z: Math.floor(z) + 0.5 }));
    const goal = i => {
      if (homes.length && i % 3 === 0) return homes[Math.floor(Math.random() * homes.length)];
      const a = Math.random() * Math.PI * 2, d = 8 + Math.random() * 30, at = { x: place.x + Math.cos(a) * d, y: place.y + 1, z: place.z + Math.sin(a) * d };
      return i % 5 === 1 ? { ...at, y: at.y - 4 } : standNear(dimension, at, { to: 4, up: 4, down: 5 }) ?? at;
    };
    const folk = [];
    for (let i = 0; i < 30; i++) {
      const at = standNear(dimension, { x: place.x + (i % 6) * 2 - 5, y: place.y + 1, z: place.z + Math.floor(i / 6) * 2 - 4 }, { to: 4, up: 4, down: 5 });
      if (!at) continue;
      const entity = dimension.spawnEntity("kingdomsatwar:citizen", at);
      lead(entity);
      folk.push({ entity, to: undefined, since: 0 });
    }
    await wait(20);
    let turn = 0, run = true;
    const step = system.runInterval(() => {
      if (!run) return;
      for (const one of folk) {
        if (!one.entity.isValid) continue;
        if (!one.to || system.currentTick - one.since > 400) one.to = goal(turn++), one.since = system.currentTick;
        const state = walkTo(one.entity, one.to, { speed: WALK, reach: 0.9, jump: false });
        if (state === "there" || state === "lost" && !course(one.entity)?.pending && system.currentTick - one.since > 40) one.to = undefined;
      }
    }, 2);
    const crowd = await overhear(`${folk.length} Bürger`, () => measure("dreißig Bürger", { wait, seconds: 45, ...plain }));
    run = false;
    system.clearRun(step);
    ok(crowd <= LONGEST, `von dreißig Bürgern wartete jemand ${crowd} Ticks auf seinen Weg`);
    folk.forEach(one => one.entity.isValid && one.entity.remove());
  });
  ok(found, "kein Dorf");
  phase("Ende");
}, { seconds: 560 });
