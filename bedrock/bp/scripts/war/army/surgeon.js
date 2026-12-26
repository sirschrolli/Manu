// Der Feldscher: Er geht zum schwersten Verwundeten unter den Leuten seines Herrn und verbindet ihn, auch mitten im Kampf; ist sonst niemand
// verwundet, verbindet er sich selbst (halb so oft).
import { emit } from "../../core/bus.js";
import { particle, sound } from "../../core/fx.js";
import { gesture } from "../blows.js";
import { FIGHT, fullLife, life, mend, share } from "../fighter.js";
import { go, halt, pace, turnTo } from "../march.js";
import { duty } from "./brain.js";
import { lordOf, troops } from "./men.js";
import { SURGEON_HEAL, SURGEON_TICKS } from "./types.js";

const REACH = 16, FAR = 24, ARM = 2.1;

export const hearts = f => particle(f.entity.dimension, "heart", { ...f.entity.location, y: f.entity.location.y + 2.1 }, { count: 2, spread: 0.25 });
/** Verbunden: Leben, Herzen und das Rascheln von Leinen. */
export function bandage(f, amount) {
  mend(f, amount);
  hearts(f);
  sound(f.entity.dimension, "armor.equip_leather", f.entity.location, { volume: 0.7, pitch: 1.2 + Math.random() * 0.2 });
}
const lacks = f => fullLife(f) - life(f);
function findPatient(f) {
  let best, low = 1;
  for (const other of troops(f.me.o, f.entity.dimension, f.entity.location, REACH)) {
    if (other === f || lacks(other) < SURGEON_HEAL) continue;
    const part = share(other);
    if (part < low) {
      best = other;
      low = part;
    }
  }
  return best ?? (lacks(f) >= SURGEON_HEAL ? f : undefined);
}

duty((f, now) => {
  if (f.me.t !== "field_surgeon" || !f.me.n) return false;
  const away = f.patient && (!f.patient.entity.isValid || lacks(f.patient) < 1 || Math.hypot(f.patient.entity.location.x - f.entity.location.x, f.patient.entity.location.z - f.entity.location.z) > FAR);
  if (!f.patient || away) {
    if (now < (f.rounds ?? 0)) return false;
    f.rounds = now + 20;
    f.patient = findPatient(f);
    if (!f.patient) return false;
  }
  const { patient } = f, himself = patient === f;
  if (!himself && go(f, patient.entity, { speed: pace(f.type.speed, 1.15), reach: ARM, up: 2 }) !== "there") return FIGHT;
  if (himself) halt(f);
  else turnTo(f, patient.entity.location, 180);
  if (now < (f.dressing ?? 0)) return Math.min(FIGHT, Math.max(2, f.dressing - now));
  f.dressing = now + (himself ? 2 : 1) * SURGEON_TICKS;
  gesture(f.entity, "tend", 0.2);
  bandage(patient, SURGEON_HEAL);
  const lord = !himself && lordOf(f.me);
  if (lord) emit("feat", { player: lord, id: "kingdoms/field_surgeon" });
  return FIGHT;
});
