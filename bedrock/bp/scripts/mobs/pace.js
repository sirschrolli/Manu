// Das Tempo eines Wesens: Jede Ursache (Temperament, Raserei, Festhalten …) meldet ihren Faktor, hier werden sie malgenommen – auch mit dem, was
// Langsamkeit und Schnelligkeit gerade ausmachen: Setzt man das Tempo selbst, gelten sie im Spiel sonst nicht mehr.
/** Kennung -> Map(Ursache -> Faktor) */
const causes = new Map();
const PARTS = ["minecraft:movement", "minecraft:underwater_movement"], WINGS = "minecraft:flying_speed", STILL = 1e-4;

const factor = id => [...(causes.get(id)?.values() ?? [])].reduce((a, b) => a * b, 1);
/** Je Stufe 15 % langsamer oder 20 % schneller, wie das Spiel es rechnet. */
function effects(mob) {
  const slow = mob.getEffect("slowness"), fast = mob.getEffect("speed");
  return Math.max(0, 1 - 0.15 * (slow ? slow.amplifier + 1 : 0)) * (1 + 0.2 * (fast ? fast.amplifier + 1 : 0));
}

/**
 * Wer fliegt, richtet sich in der Luft nach keinem dieser Faktoren (in Java gilt dort FLYING_SPEED) – nur wer festgehalten wird, steht auch dort still: Ein Frostgeist trieb sonst
 * mitten im Atem bis zu fünf Blöcke auf sein Opfer zu. Das Flugtempo verrät keinen Ausgangswert, darum wird es winzig statt null: So kommt es auch zurück, wenn die Welt dazwischen
 * endete.
 */
function wings(mob, held) {
  const part = mob.getComponent(WINGS);
  if (part?.value > 0 && held !== part.value < 0.005) part.value *= held ? STILL : 1 / STILL;
}

function apply(mob) {
  const own = factor(mob.id), wanted = own && own * effects(mob);
  for (const name of PARTS) {
    const part = mob.getComponent(name);
    if (!part) continue;
    const goal = part.defaultValue * wanted;
    if (Math.abs(part.currentValue - goal) > 1e-3) part.setCurrentValue(goal);
  }
  wings(mob, !own);
}

/** `pace(wolf, "Raserei", 1.3)`; ohne Zahl (oder 1) ist die Ursache vorbei; 0 hält das Wesen an seinem Platz. */
export function pace(mob, cause, value = 1) {
  if (!mob.isValid) return;
  let own = causes.get(mob.id);
  if (!own) causes.set(mob.id, (own = new Map()));
  if ((own.get(cause) ?? 1) === value) return;
  if (value === 1) own.delete(cause);
  else own.set(cause, value);
  apply(mob);
}

/** Ab und zu rufen: Das Spiel setzt das Tempo zurück, wenn ein Wesen seine Laune oder sein Alter wechselt. */
export function keepPace(mob) {
  if (causes.get(mob.id)?.size) apply(mob);
}

export const forgetPace = id => causes.delete(id);
