// Was dem Boss schadet: Zustand, Trefferzonen, Rüstung wie in Java, Obergrenze je Treffer, Zähigkeit nach Mitstreitern – und der letzte Treffer,
// nach dem er noch seinen Tod ausspielt. Läuft im einen Weg für allen Schaden (core/damage.js). Dort darf die Welt noch nicht verändert werden,
// darum geschieht alles Sichtbare einen Augenblick später (`soon`).
import { onDamage } from "../../core/damage.js";
import { soon } from "../../core/time.js";
import { clamp } from "../../core/vec.js";
import { bossOf } from "./define.js";
import { isBossEntity, isPlayer } from "./foes.js";
import { burst } from "./fx.js";
import { owner } from "./party.js";
import { bodyPoint } from "./space.js";

/** Soldaten, Drachen und Golems zählen nur zu diesem Teil (Gift, Feuer und Dornen, hinter denen keiner steht, ganz). */
const OTHERS = 0.4;
const NEVER = new Set(["suffocation", "fall", "drowning", "flyIntoWall", "contact", "starve", "freezing"]);

/** Der Schadensfaktor der Zone, die getroffen wurde: wohin der Schlagende blickt oder wo das Geschoss einschlug. */
export function zoneOf(boss, hit) {
  const zones = boss.body.zones;
  if (!zones || !hit.attacker) return undefined;
  const from = hit.projectile ? hit.projectile.location : hit.attacker.getHeadLocation?.() ?? hit.attacker.location;
  const dir = hit.projectile ? hit.projectile.getVelocity() : hit.attacker.getViewDirection();
  const l = Math.hypot(dir.x, dir.y, dir.z) || 1;
  const reach = hit.projectile ? 2.5 : 9;
  let best, least = Infinity;
  for (const zone of zones) {
    const p = (boss.flying && zone.air) || zone.at;
    const c = bodyPoint(boss.pos, zone.head ? boss.yaw + (boss.head - boss.yaw) * 0.6 : boss.yaw, ...p);
    const x = c.x - from.x, y = c.y - from.y, z = c.z - from.z;
    const along = clamp((x * dir.x + y * dir.y + z * dir.z) / l, hit.projectile ? -2 : 0, reach);
    const off = Math.hypot(x - dir.x / l * along, y - dir.y / l * along, z - dir.z / l * along) - Math.min(zone.w, zone.h) * 0.5 - 0.25;
    if (off <= 0 && along < least) [best, least] = [zone, along];
  }
  // Steht der Körper davor? Dann traf es ihn
  if (best) {
    const c = boss.center, r = boss.body.width * 0.45;
    const x = c.x - from.x, y = c.y - from.y, z = c.z - from.z;
    const along = (x * dir.x + y * dir.y + z * dir.z) / l;
    if (along > 0 && along < least && Math.hypot(x - dir.x / l * along, z - dir.z / l * along) < r && Math.abs(from.y + dir.y / l * along - c.y) < boss.body.height * 0.5) return undefined;
  }
  return best;
}

/** Rüstung wie in Java: Je härter der Schlag, desto weniger hilft sie. */
export const armored = (amount, armor, toughness) => amount * (1 - clamp(armor - amount / (2 + toughness / 4), armor * 0.2, 20) / 25);

onDamage("Boss", 210, hit => {
  const boss = bossOf(hit.target);
  if (!boss) return;
  const { attacker, cause } = hit;
  const { state, def } = boss;
  if (NEVER.has(cause) || (attacker && isBossEntity(attacker) && attacker.id !== hit.target.id)) return void (hit.cancel = true);
  if (state === "sleep") {
    hit.cancel = true;
    const player = owner(attacker);
    if (player && def.wake && def.wake.hit !== false) soon(() => boss.wake(player), "Boss wecken");
    return;
  }
  if (state === "awakening" || state === "slumber" || state === "dying" || boss.transition > 0 || boss.shielded) {
    hit.cancel = true;                                  // im Aufbäumen und am Schild prallt alles ab
    if (boss.shielded && attacker) {
      boss.shieldLeft -= boss.shieldHits ? 1 : hit.amount;
      if (boss.shieldLeft <= 0) boss.shielded = false;
    }
    if (isPlayer(attacker) && state !== "dying") soon(() => boss.valid && burst(boss.dimension, "star", boss.center, { n: 8, radius: boss.body.width * 0.5, speed: 4, color: boss.color }), "Boss: abgeprallt");
    return;
  }
  const player = owner(attacker);
  if (attacker && !isPlayer(attacker)) hit.amount *= def.others ?? OTHERS;
  if (boss.scene) {
    hit.amount = boss.scene.hurt?.(boss, hit) ?? 0;     // in einer Szene (Kokon, Wiedergeburt) entscheidet sie, was durchkommt
    if (hit.amount <= 0) return void (hit.cancel = true);
  }
  const zone = zoneOf(boss, hit);
  if (zone) hit.amount *= zone.factor;
  hit.zone = zone?.name;
  hit.raw = hit.amount;                                 // vor der Rüstung (so zählt die Java-Mod, was einen Griff löst)
  if (cause === "entityAttack" || cause === "projectile" || cause === "entityExplosion" || cause === "blockExplosion") {
    hit.amount = armored(hit.amount, boss.body.armor, boss.body.toughness);
  }
  if (def.guard) {
    const kept = def.guard(boss, hit);
    if (kept !== undefined) hit.amount = kept;
    if (hit.cancel) return;
  }
  if (boss.fury?.guard) hit.amount = boss.fury.guard(hit.amount);
  if (hit.amount <= 0) return void (hit.cancel = true);
  const max = boss.health.effectiveMax;
  if (def.cap) hit.amount = Math.min(hit.amount, (def.health ?? boss.body.health) * def.cap);
  if (attacker) boss.threat.set(attacker.id, (boss.threat.get(attacker.id) ?? 0) + hit.amount);
  if (player && !boss.members.has(player.id)) soon(() => boss.valid && boss.join(player), "Mitstreiter");
  hit.amount /= boss.tough;
  hit.amount = Math.min(hit.amount, max);
  boss.lastHurt = boss.age;
  if (state === "returning" && attacker) boss.setState("fight");
  if (boss.age - (boss.lastCry ?? -99) >= 30) {
    boss.lastCry = boss.age;
    soon(() => boss.valid && boss.say("hurt", 3, 0.95 + Math.random() * 0.1), "Boss: Schmerz");
  }
  def.onHurt?.(boss, hit);
  if (hit.amount >= hit.health - 0.01) {
    hit.cancel = true;
    boss.after(1, () => boss.collapse(attacker));
  }
});
