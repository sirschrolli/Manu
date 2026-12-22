// Das Tempo eines Wesens: Jede Ursache (Temperament, Raserei, Festhalten …) meldet ihren Faktor, hier werden sie malgenommen. Wirkungen wie
// Langsamkeit rechnet das Spiel selbst; darum wird nur nachgeholfen, wenn es das Tempo auf den Grundwert zurückgesetzt hat.
/** Kennung -> Map(Ursache -> Faktor) */
const causes = new Map();
const PARTS = ["minecraft:movement", "minecraft:flying_speed", "minecraft:underwater_movement"];

const factor = id => [...(causes.get(id)?.values() ?? [])].reduce((a, b) => a * b, 1);

function apply(mob, force) {
  const wanted = factor(mob.id);
  for (const name of PARTS) {
    const part = mob.getComponent(name);
    if (!part) continue;
    const goal = part.defaultValue * wanted;
    if (Math.abs(part.currentValue - goal) < 1e-4) continue;
    if (force || Math.abs(part.currentValue - part.defaultValue) < 1e-4) part.setCurrentValue(goal);
  }
}

/** `pace(wolf, "Raserei", 1.3)`; ohne Zahl (oder 1) ist die Ursache vorbei; 0 hält das Wesen an seinem Platz. */
export function pace(mob, cause, value = 1) {
  if (!mob.isValid) return;
  let own = causes.get(mob.id);
  if (!own) causes.set(mob.id, (own = new Map()));
  if ((own.get(cause) ?? 1) === value) return;
  if (value === 1) own.delete(cause);
  else own.set(cause, value);
  apply(mob, true);
}

/** Ab und zu rufen: Das Spiel setzt das Tempo zurück, wenn ein Wesen seine Laune oder sein Alter wechselt. */
export function keepPace(mob) {
  if (causes.get(mob.id)?.size) apply(mob, false);
}

export const forgetPace = id => causes.delete(id);
