// Grundrisse: Aus dem Samen eines Dungeons ergibt sich alles. Einmal gerechnet – Ebene für Ebene, damit kein Tick zu lang wird –, dann gemerkt.
import { RandomSource } from "./java.js";
import { DungeonPlan } from "./generated/plan.js";

const plans = new Map();
const MANY = 12;

/** Rechnet den Grundriss über mehrere Ticks aus (für `job`); danach gibt `planOf` ihn sofort heraus. */
export function* planning(seed) {
  let plan = plans.get(seed);
  if (plan) return plan;
  const random = RandomSource.create(seed ^ 0x5deece66);
  plan = new DungeonPlan(seed, random);
  let origin = [plan.startI(), DungeonPlan.START_J];
  for (let floor = 0; floor < plan.floors; floor++) {
    yield;
    origin = yield* plan.floor(floor, origin, random);
    plan.specials(floor);
  }
  if (plans.size >= MANY) plans.delete(plans.keys().next().value);
  plans.set(seed, plan);
  return plan;
}
/** Ist er schon gerechnet? */
export const planned = seed => plans.has(seed);
export function planOf(seed) {
  const known = plans.get(seed);
  if (known) return known;
  const steps = planning(seed);
  for (;;) {
    const { done, value } = steps.next();
    if (done) return value;
  }
}
DungeonPlan.of = planOf;
