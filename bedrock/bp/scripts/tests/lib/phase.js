// Eine Weile zusehen und alles zählen, was ein Gerät dabei zu tun bekommt: Aufrufe (lib/ankunft.js), Würfel und lange Ticks (lib/last.js), Wesen in Bewegung
// (lib/regung.js). Schreibt es ins Protokoll:   await phase("TAG", 90, me, wait);
import { arrivals, listed } from "./ankunft.js";
import { measure } from "./last.js";
import { stirring } from "./regung.js";

export const say = text => console.warn(`[KAW] ${text.replace(/[^ -~äöüÄÖÜß§–·„“]/g, "?")}`);
export async function phase(name, seconds, me, wait) {
  const load = arrivals(), work = measure(() => [me], 96), motion = stirring(() => me, 90);
  await wait(seconds * 20);
  const counts = load.take(), { calls, cubes, sum, late } = work.report();
  load.stop();
  work.stop();
  motion.stop();
  say(`${name}: alle Aufrufe ${([...counts.values()].reduce((a, b) => a + b, 0) / seconds).toFixed(0)}/s; Blöcke ${sum[0]} (höchste/s ${calls.slice(0, 5).join(" ")}), Würfel ${sum[1]} (höchste/s ${cubes.slice(0, 5).join(" ")}); Ticks über 75 ms: ${late.length}`);
  for (let i = 0; i < 4; i++) say(`${name} Aufrufe: ${listed(new Map([...counts].sort((a, b) => b[1] - a[1]).slice(i * 12, i * 12 + 12)), 12, seconds)}`);
  for (const line of motion.report()) say(`${name} Bewegung: ${line}`);
  return counts;
}
