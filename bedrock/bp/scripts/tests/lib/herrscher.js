// Herrscher und Krieger der Reiche in einer Probe: geschlagen, bis er kniet (Deckung und Ausweichen aus), und auf Wunsch gleich verurteilt; oder ein ganzer Haufen niedergestreckt.
import { judge } from "../../war/reich/dynasty.js";

/** Gibt zurück, was aus ihm wurde (0 frei, 1 kniet, 2 geht heim, 3 verjagt, 4 an der Kette, 5 im Kerker). `verdict`: „pardon“, „depose“, „capture“ – oder nichts, dann bleibt er knien. */
export async function topple(f, me, wait, verdict = "depose") {
  for (let i = 0; i < 40 && f.entity.isValid && !f.brain.fate(); i++) {
    f.brain.interrupt(0);
    f.brain.lastGuard = f.brain.lastEvade = f.brain.tickCount;
    f.entity.applyDamage(1e6, { cause: "entityAttack", damagingEntity: me });
    await wait(12);
  }
  if (verdict && f.entity.isValid && f.brain.fate() === 1) {
    const at = f.entity.location;
    me.teleport({ x: at.x + 1.5, y: at.y, z: at.z });
    await wait(2);
    judge(me, f.brain, verdict);
  }
  return f.brain.fate();
}
/** `me` trifft ihn, bis er sein Gegner ist: Was der Herrscher mit dem Schild abfängt, zählt nicht. */
export async function enlist(f, me, wait, amount = 1) {
  for (let i = 0; i < 20 && !f.w.m?.includes(me.id); i++) {
    f.brain.lastGuard = f.brain.lastEvade = f.brain.tickCount;
    f.entity.applyDamage(amount, { cause: "entityAttack", damagingEntity: me });
    await wait(12);
  }
}
/** Schlägt zu, bis sie liegen und fort sind: Manchen Hieb fangen sie ab, und wer fällt, liegt noch zwei Sekunden. */
export async function slay(men, by, wait) {
  const up = () => men.filter(f => f.entity.isValid && !f.man?._dying);
  for (let i = 0; i < 25 && up().length; i++) {
    for (const f of up()) f.entity.applyDamage(9000, { cause: "entityAttack", ...(by?.isValid ? { damagingEntity: by } : {}) });
    await wait(11);
  }
  for (let i = 0; i < 90 && men.some(f => f.entity.isValid); i++) await wait(1);
}
