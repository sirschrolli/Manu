// Was dem Boss schadet: Zustand, Trefferzonen, Rüstung wie in Java, Obergrenze je Treffer, Zähigkeit nach Härte und Mitstreitern – und der letzte Treffer,
// nach dem er noch seinen Tod ausspielt. Und wie hart er selbst trifft. Läuft im einen Weg für allen Schaden (core/damage.js). Dort darf die Welt noch nicht
// verändert werden, darum geschieht alles Sichtbare einen Augenblick später (`soon`).
import { ARMORED, through } from "../../core/armor.js";
import { effect } from "../../core/combat.js";
import { afterDamage, impactOf, lastLife, measure, onDamage } from "../../core/damage.js";
import { soon } from "../../core/time.js";
import { clamp } from "../../core/vec.js";
import { isMonster } from "../../mobs/foes.js";
import { bossOf } from "./define.js";
import { family, isBossEntity, isPlayer } from "./foes.js";
import { burst } from "./fx.js";
import { barOf, mettle } from "./mettle.js";
import { owner } from "./party.js";
import { shotAt } from "./shots.js";
import { bodyPoint, wrap } from "./space.js";

const NEVER = new Set(["suffocation", "fall", "drowning", "flyIntoWall", "contact", "starve", "freezing"]);

/**
 * Der Schadensfaktor der Zone, die getroffen wurde: wohin der Schlagende blickt oder wo das Geschoss einschlug. Die Trefferkästen des Spiels drehen sich nur in Achteln und kennen
 * den Hals nicht (`move` in motion.js), sein Bild dreht beides stufenlos: Es zählt, was von beiden getroffen wurde.
 */
export function zoneOf(boss, hit) {
  const zones = boss.body.zones;
  if (!zones || !hit.attacker) return undefined;
  const flight = hit.projectile && impactOf(hit.projectile);
  const from = flight ? flight.at : hit.attacker.getHeadLocation?.() ?? hit.attacker.location;
  const dir = flight ? flight.way : hit.attacker.getViewDirection();
  const l = Math.hypot(dir.x, dir.y, dir.z) || 1;
  const reach = hit.projectile ? 2.5 : 9;
  const box = Math.round(boss.yaw / 45) * 45, neck = boss.yaw + wrap(boss.head - boss.yaw) * 0.6;
  let best, least = Infinity;
  for (const zone of zones) {
    const p = (boss.flying && zone.air) || zone.at;
    for (const yaw of [box, zone.head ? neck : boss.yaw]) {
      const c = bodyPoint(boss.pos, yaw, ...p);
      const x = c.x - from.x, y = c.y - from.y, z = c.z - from.z;
      const along = clamp((x * dir.x + y * dir.y + z * dir.z) / l, hit.projectile ? -2 : 0, reach);
      const off = Math.hypot(x - dir.x / l * along, y - dir.y / l * along, z - dir.z / l * along) - Math.min(zone.w, zone.h) * 0.5 - 0.25;
      if (off <= 0 && along < least) [best, least] = [zone, along];
    }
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
export const armored = (amount, armor, toughness, breach) => amount * through(amount, armor, toughness, breach);

/** Was ein Boss verursacht – Hiebe, Geschosse, Zauber, alles in seinem Namen –, trifft jeden härter, der selbst kein Monster ist (das Anderthalbfache von „Schwer“ rechnet das Spiel). */
onDamage("Härte der Bosse", 30, hit => {
  const boss = bossOf(hit.attacker);
  if (boss && !isMonster(hit.target)) hit.amount *= mettle(boss).blow;
});

// (bei ungeheuren Treffern gilt, was der Boss zuletzt hatte: `hit.health` in core/damage.js)
lastLife(target => bossOf(target)?.life);
measure((target, amount) => {
  const boss = bossOf(target);
  return boss ? amount * barOf(boss) / boss.health.effectiveMax : amount;
});

/** Giftige Treffer (HardCombat.venom): Was die gewöhnlichen Feinde unter ihnen selbst austeilen, Hiebe wie Zauber, schwächt manchmal; die Sternenweberin vergiftet. Geschosse nicht. */
afterDamage("Giftige Treffer der Bosse", hit => {
  const { target, attacker } = hit;
  if (!isPlayer(target) || hit.amount <= 0 || hit.projectile || !bossOf(attacker)?.body.hard || hit.now - (shotAt.get(target.id) ?? -9) < 2) return;
  if (family(attacker, "arthropod")) Math.random() < 0.3 && effect(target, "poison", 100);
  else if (Math.random() < 0.15) effect(target, "weakness", 80);
});

/** Wer in Java nicht bei jedem Treffer aufschreit (playHurtSound): [Ticks Ruhe dazwischen, Lautstärke, tief, hoch]. Ihr Laut fehlt darum in rp/sounds.json (tools/kaw/voices.py).
 *  Alle übrigen lässt das Spiel selbst schreien: Käme es auch von hier, schrien sie doppelt. */
const RARELY = { dragon_boss: [30, 3, 0.95, 1.05], mage: [20, 1.5, 0.97, 1.03], schrolli: [14, 3, 0.86, 1.14] };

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
  if (def.others !== undefined && !isPlayer(attacker) && cause !== "void") hit.amount *= def.others;
  if (boss.scene) {
    hit.amount = boss.scene.hurt?.(boss, hit) ?? 0;     // in einer Szene (Kokon, Wiedergeburt) entscheidet sie, was durchkommt
    if (hit.amount <= 0) return void (hit.cancel = true);
  }
  const zone = hit.handed ? undefined : zoneOf(boss, hit);      // (er traf ein Glied, das rechnet seinen Anteil selbst)
  if (zone) hit.amount *= zone.factor;
  hit.zone = zone?.name;
  // Obergrenze und eigener Schutz (Schildwall, Kristallpanzer, benommen …) kommen wie in Java vor der Rüstung: Sie rechnet mit dem, was noch übrig ist
  if (def.cap) hit.amount = Math.min(hit.amount, (def.health ?? boss.body.health) * def.cap);
  if (def.guard) {
    const kept = def.guard(boss, hit);
    if (kept !== undefined) hit.amount = kept;
    if (hit.cancel) return;
  }
  if (hit.amount <= 0) return void (hit.cancel = true);
  if (attacker) boss.threat.set(attacker.id, (boss.threat.get(attacker.id) ?? 0) + hit.amount);
  if (player && !boss.members.has(player.id)) soon(() => boss.valid && boss.join(player), "Mitstreiter");
  if (ARMORED.has(cause)) hit.amount = armored(hit.amount, boss.body.armor, boss.body.toughness, hit.breach);
  const max = boss.health.effectiveMax;
  hit.amount /= boss.tough;
  hit.amount = Math.min(hit.amount, max);
  boss.lastHurt = boss.age;
  if (state === "returning" && attacker) boss.setState("fight");
  const [rest, volume, low, high] = RARELY[/dragon_boss$|mage$|schrolli$/.exec(boss.name)?.[0]] ?? [];
  if (rest && boss.age - (boss.lastCry ?? -99) >= rest) {
    boss.lastCry = boss.age;
    soon(() => boss.valid && boss.say("hurt", volume, low + Math.random() * (high - low)), "Boss: Schmerz");
  }
  def.onHurt?.(boss, hit);
  /** Er stirbt nicht einfach, er spielt seinen Tod aus. (Auch wer ihn anders fällt, ruft das: Hinrichtung, hero/jewels.js.) */
  hit.fell = () => {
    hit.cancel = true;
    boss.after(1, () => boss.collapse(attacker));
  };
  if (hit.amount >= hit.health - 0.01) hit.fell();
  else if (boss.life !== undefined) boss.life -= hit.amount;                // (für den nächsten Treffer in diesem Tick)
});
