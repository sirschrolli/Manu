// Glieder eines langen Leibs: Wesen ohne Verstand, Schwere und Stoß, die ein Script Tick für Tick an ihren Platz legt (Körper und Aussehen: tools/kaw/hueter.py).
// Sie fragen das Spiel so wenig wie möglich – ein Leib hat ihrer dreizehn, und er bewegt sich fast immer: Ein Glied ist dort, wohin es zuletzt ging; nur ab und
// zu wird nachgesehen. Mit ihrem Boss vergehen sie, gespeichert werden sie nie. Wird eines getroffen, erfährt es `struck(glied, treffer)`.
//
//   const limb = new Limb(boss, "schlangenglied", at, { struck(limb, hit) { … } });
//   limb.go(at, dir);  limb.look(2);  limb.remove();  limb.gone
import { onDamage } from "../../core/damage.js";
import { every, report, soon } from "../../core/time.js";
import { yawOf } from "../core/index.js";

const limbs = new Map(), RAD = 180 / Math.PI;
/** So viel seiner Bewegung bleibt einem Glied nach jedem Tick (gemessen; senkrecht alles). Der Rest wird vom nächsten Ruck abgezogen – das spart, es erst anzuhalten. */
const KEEPS = 0.546, REST = { x: 0, y: 0, z: 0 };
let turn = 0;

export class Limb {
  /** Wirft, wenn der Ort nicht geladen ist. */
  constructor(boss, name, at, more) {
    this.entity = boss.dimension.spawnEntity(`kingdomsatwar:${name}`, at);
    Object.assign(this, { boss, id: this.entity.id, at: { ...at }, v: REST, yaw: 0, pitch: 0, gone: false, beat: turn++ % 16 }, more);
    limbs.set(this.id, this);
  }
  /** Liegt es ganz still? Erst dann darf man aufhören, `go` zu rufen. */
  get still() {
    const { v } = this;
    return Math.abs(v.x) + Math.abs(v.y) + Math.abs(v.z) < 0.004;
  }
  /** Nach diesem Tick liegt es genau dort und zeigt in diese Richtung. */
  go(to, dir) {
    const { entity } = this;
    try {
      if (++this.beat % 16 === 0) this.at = entity.location;
      const { at, v } = this, d = { x: to.x - at.x, y: to.y - at.y, z: to.z - at.z }, push = { x: d.x - v.x * KEEPS, y: d.y - v.y, z: d.z - v.z * KEEPS };
      if (Math.abs(d.x) + Math.abs(d.y) + Math.abs(d.z) > 8) {
        entity.clearVelocity();
        entity.teleport(to);
        [this.at, this.v] = [{ x: to.x, y: to.y, z: to.z }, REST];
      } else if (Math.abs(push.x) + Math.abs(push.y) + Math.abs(push.z) > 0.003) {
        entity.applyImpulse(push);
        [this.at, this.v] = [{ x: to.x, y: to.y, z: to.z }, d];
      } else {
        this.v = { x: v.x * KEEPS, y: v.y, z: v.z * KEEPS };
        this.at = { x: at.x + this.v.x, y: at.y + this.v.y, z: at.z + this.v.z };
      }
      // (feiner als zwei Grad sieht es niemand)
      const yaw = Math.round(yawOf(dir) / 2) * 2, pitch = Math.round(-Math.atan2(dir.y, Math.hypot(dir.x, dir.z)) * RAD / 2) * 2;
      if (yaw === this.yaw && pitch === this.pitch) return;
      entity.setRotation({ x: pitch, y: yaw });
      [this.yaw, this.pitch] = [yaw, pitch];
    } catch (error) {
      if (entity.isValid) report("Glied", error);
      this.remove();
    }
  }
  look(n) {
    if (!this.gone && this.entity.isValid) this.entity.setProperty("kingdomsatwar:look", n);
  }
  remove() {
    this.gone = true;
    limbs.delete(this.id);
    if (this.entity.isValid) this.entity.remove();
  }
}
/** Alle Glieder eines Bosses. */
export const limbsOf = boss => [...limbs.values()].filter(limb => limb.boss === boss);

every(10, () => {
  for (const limb of limbs.values()) if (!limb.entity.isValid || !limb.boss.valid || limb.boss.gone) limb.remove();
}, "Glieder");

// Kein Treffer verletzt ein Glied selbst; was er bewirkt, entscheidet es einen Augenblick später (hier darf sich die Welt noch nicht ändern)
onDamage("Glieder", 205, hit => {
  const limb = limbs.get(hit.target.id);
  if (!limb) return;
  hit.cancel = true;
  const { attacker, amount, cause } = hit;
  if (attacker && attacker.id !== limb.boss.entity.id) soon(() => !limb.gone && limb.boss.valid && limb.struck?.(limb, { attacker, amount, cause }), "Glied getroffen");
});
