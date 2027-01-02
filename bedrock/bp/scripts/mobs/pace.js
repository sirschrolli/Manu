// Das Tempo eines Wesens: Jede Ursache (Temperament, Raserei, Festhalten …) meldet ihren Faktor, hier werden sie malgenommen – auch mit dem, was
// Langsamkeit und Schnelligkeit gerade ausmachen: Setzt man das Tempo selbst, gelten sie im Spiel sonst nicht mehr.
import { read, write } from "../core/store.js";

/** Kennung -> Map(Ursache -> Faktor) */
const causes = new Map();
const PARTS = ["minecraft:movement", "minecraft:underwater_movement"], WINGS = "minecraft:flying_speed", STILL = 1e-4;
/** Eigenschaft am Wesen: So viel schneller oder langsamer ist es für immer (an Land, unter Wasser) – die Rasenden eines Dungeons, der Verfolger –, auch neu geladen. */
const NATURE = "kaw:pace", PLAIN = PARTS.map(() => 1);
const natures = new Map();
function natureOf(mob) {
  if (!natures.has(mob.id)) natures.set(mob.id, read(mob, NATURE, PLAIN));
  return natures.get(mob.id);
}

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
  const own = factor(mob.id), wanted = own && own * effects(mob), nature = natureOf(mob);
  PARTS.forEach((name, i) => {
    const part = mob.getComponent(name);
    if (!part) return;
    const goal = part.defaultValue * wanted * nature[i];
    if (Math.abs(part.currentValue - goal) > 1e-3) part.setCurrentValue(goal);
  });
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
  if (causes.get(mob.id)?.size || natureOf(mob).some(share => share !== 1)) apply(mob);
}

/** Es ist eben erschienen: Hat es der, der es rief, schneller oder langsamer gemacht als seinesgleichen, bleibt es das, solange es lebt. (Sonst wäre es mit der ersten Kunst wieder wie alle anderen.) */
export function ownPace(mob) {
  if (mob.getEffect("slowness") || mob.getEffect("speed")) return;                   // (das ist kein eigenes Tempo, das vergeht)
  const own = PARTS.map(name => {
    const part = mob.getComponent(name), share = part?.defaultValue > 0 ? part.currentValue / part.defaultValue : 1;
    return share > 0 && Math.abs(share - 1) > 0.01 ? share : 1;
  });
  if (own.every(share => share === 1)) return;
  write(mob, NATURE, own);
  natures.set(mob.id, own);
}
/** Es wurde eben geladen: Hielt die Welt an, während etwas es festhielt, steht dieses Tempo noch an ihm, und niemand weiß mehr davon. Ab jetzt gilt nur, was gemeldet ist. */
export const renewPace = apply;

export function forgetPace(id) {
  causes.delete(id);
  natures.delete(id);
}
