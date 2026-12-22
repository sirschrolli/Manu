// Große Arbeit in kleinen Schritten: Räume rechnen und setzen, Grundrisse planen. Alles läuft nacheinander und nimmt je Tick nur wenige Millisekunden –
// auf Handys rechnet derselbe Kern auch die Welt. (`job` aus core/time.js nähme sich, was frei ist: auf dem Server gemessen 26 ms je Tick.)
import { system } from "@minecraft/server";
import { guard, report } from "../core/time.js";

/** So viele Millisekunden je Tick; ein einzelner Schritt soll deutlich darunter bleiben. */
export const BUDGET = 6;
const queue = [];
let running;
/** Was die Arbeit gekostet hat (für die Proben): längster Schritt und längster Tick in ms, Zahl der Ticks. */
export const cost = { step: 0, name: "", tick: 0, ticks: 0, sum: 0 };

/**
 * Reiht eine Arbeit ein (ein Generator); löst sich mit ihrem Ergebnis auf. `urgent`: vor allem anderen, was wartet. Gibt sie `false` ab, geht es erst im
 * nächsten Tick weiter (sie wartet auf etwas); ein Text benennt den Schritt, der eben zu Ende ging (für die Messung).
 */
export function work(name, generator, { urgent = false } = {}) {
  return new Promise((done, failed) => {
    const task = { name, generator, done, failed };
    if (urgent) queue.unshift(task);
    else queue.push(task);
    running ??= system.runInterval(guard("Dungeonbau", step), 1);
  });
}
export const waiting = () => queue.length;

function step() {
  const start = Date.now();
  let now = start;
  while (queue.length && now - start < BUDGET) {
    const task = queue[0];
    let result;
    try {
      result = task.generator.next();
    } catch (error) {
      report(task.name, error);
      queue.splice(queue.indexOf(task), 1);
      task.failed(error);
      now = Date.now();
      continue;
    }
    const after = Date.now();
    if (after - now > cost.step) [cost.step, cost.name] = [after - now, `${task.name}${typeof result.value === "string" ? ": " + result.value : ""}`];
    now = after;
    if (result.done) {
      queue.splice(queue.indexOf(task), 1);
      task.done(result.value);
    } else if (result.value === false) break;
  }
  cost.tick = Math.max(cost.tick, now - start);
  cost.ticks++;
  cost.sum += now - start;
  if (!queue.length) {
    system.clearRun(running);
    running = undefined;
  }
}
