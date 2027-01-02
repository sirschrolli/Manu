// Gegner eines Bosses: Spieler (nicht im Kreativ- oder Zuschauermodus), Soldaten, zahme Drachen und wer ihn angegriffen hat. Dazu alles, was ein
// Treffer mitbringt – Stöße und die Wirkungen der Elemente.
import { GameMode, system } from "@minecraft/server";
import { alive } from "../../core/combat.js";
import { apply, asBoss } from "../../core/effects.js";
import { everyoneIn } from "../../core/everyone.js";
import { ahead } from "../../core/lag.js";
import { dist, flat } from "../../core/vec.js";
import { freeze } from "../../mobs/frost.js";
import { DELAY } from "./fx.js";
import { inBox, toward } from "./space.js";

export const isPlayer = entity => entity?.typeId === "minecraft:player";
const FREE = new Set([GameMode.Creative, GameMode.Spectator]);
/** Ein Spieler, der kämpfen kann. */
export const fighter = player => alive(player) && !FREE.has(player.getGameMode());
export const family = (entity, name) => entity.getComponent("minecraft:type_family")?.hasTypeFamily(name) ?? false;
export const isBossEntity = entity => family(entity, "kaw_boss");
const heights = new Map();
/** So hoch ist ein Wesen (alle halbe Sekunde neu gefragt: Wer schleicht oder gleitet, ist kleiner). */
export function height(entity) {
  const now = system.currentTick, known = heights.get(entity.id);
  if (known && now - known.at < 10) return known.tall;
  let tall = 1.8;
  try {
    tall = entity.getAABB().extent.y * 2;
  } catch {
    // nicht geladen
  }
  if (heights.size > 200) heights.clear();
  heights.set(entity.id, { at: now, tall });
  return tall;
}
export const width = entity => {
  try {
    return entity.getAABB().extent.x * 2;
  } catch {
    return 0.6;
  }
};
/** Seine Mitte, stünde es an diesem Ort. */
export const midst = ({ x, y, z }, entity, share = 0.5) => ({ x, y: y + height(entity) * share, z });
export const middle = (entity, share) => midst(entity.location, entity, share);

/**
 * Trifft es ihn dort, wo er steht? `inside(ort)` prüft einen Ort. Ein Spieler zählt nur, wenn er auch auf seinem eigenen Bildschirm noch darin steht: Wer
 * gerade hinausläuft, ist dort schon draußen – um `ticks` Schritte, mindestens DELAY (so viel früher ist ein Warnkreis voll, siehe fx.js).
 */
export function caught(entity, inside, ticks = Math.max(DELAY, ahead(entity))) {
  const l = entity.location;
  if (!inside(l)) return false;
  if (!isPlayer(entity) || !ticks) return true;
  const v = entity.getVelocity();
  return Math.abs(v.x) + Math.abs(v.z) < 0.02 || inside({ x: l.x + v.x * ticks, y: l.y, z: l.z + v.z * ticks });
}
/**
 * Dasselbe für alles, was nur seine Bewegung ankündigt (Biss, Hieb, Stoß, Strahl): `foes.filter(stands((ort, wesen) => …))`. Hier zählt jedem nur sein eigener Weg;
 * im eigenen Spiel zählt, wo er steht, wie in Java.
 */
export const stands = inside => entity => caught(entity, l => inside(l, entity), ahead(entity));
/**
 * Wo er auf seinem eigenen Bild gerade ist. Was ihn bis zuletzt verfolgt (ein Strahl, der ihm nachzieht), zielt dorthin und trifft ihn dort: Zählte es, wo er hier
 * steht, sähe er es immer ein Stück hinter sich und bekäme den Schaden doch – oder liefe ihm mit `stands` immer davon. `less`: so viele Ticks weniger (wo beim Treffer
 * `caught` prüft: DELAY).
 */
export function foreseen(entity, less = 0) {
  const l = entity.location, ticks = isPlayer(entity) ? ahead(entity) - less : 0;
  if (ticks <= 0) return l;
  const v = entity.getVelocity();
  return { x: l.x + v.x * ticks, y: l.y, z: l.z + v.z * ticks };
}

/** Die Gegner in der Nähe von `center`, alle zwei Ticks gesucht (Soldaten und Tiere alle zehn). */
export class Foes {
  constructor(boss) {
    this.boss = boss;
    this.at = -1;
    this.troopsAt = -100;
    this.list = [];
    this.troops = [];
  }

  /** Ist das ein Gegner? */
  is(entity) {
    const { boss } = this;
    if (!alive(entity) || (boss.room && !inBox(boss.room, entity.location))) return false;
    if (isPlayer(entity)) return !FREE.has(entity.getGameMode());
    const { id } = entity;
    if (id === boss.entity.id || boss.minions.has(id) || isBossEntity(entity)) return false;
    return boss.threat.has(id) || family(entity, "kaw_soldier") || (family(entity, "kaw_dragon") && !!entity.getComponent("minecraft:is_tamed"));
  }

  all() {
    const { boss } = this, now = system.currentTick;
    if (now - this.at < 2) return this.list.filter(e => e.isValid);
    this.at = now;
    const center = boss.home ?? boss.location, reach = boss.reach;
    const dimension = boss.dimension;
    if (now - this.troopsAt >= 10) {
      this.troopsAt = now;
      this.troops = [];
      for (const name of ["kaw_soldier", "kaw_dragon"]) this.troops.push(...dimension.getEntities({ families: [name], location: center, maxDistance: reach }));
      for (const id of boss.threat.keys()) {
        const e = boss.known(id);
        if (e && !isPlayer(e) && !this.troops.some(t => t.id === id) && e.dimension.id === dimension.id) this.troops.push(e);
      }
    }
    this.list = [...everyoneIn(dimension.id).filter(p => dist(p.location, center) <= reach), ...this.troops].filter(e => this.is(e));
    return this.list;
  }

  /** Alle im waagerechten Umkreis, höchstens `tall` Blöcke darüber oder darunter. */
  around(center, radius, tall = 4) {
    return this.all().filter(e => caught(e, l => flat(l, center) <= radius && l.y <= center.y + tall && l.y + height(e) >= center.y - tall));
  }

  /** Alle in einem Kegel: Ursprung, Richtung (Länge 1), Reichweite, halber Öffnungswinkel in Grad. */
  cone(origin, dir, range, half) {
    const cos = Math.cos(half * Math.PI / 180);
    return this.all().filter(e => caught(e, l => {
      const x = l.x - origin.x, y = l.y + height(e) * 0.5 - origin.y, z = l.z - origin.z, d = Math.hypot(x, y, z);
      return d <= range && d > 0.01 && (x * dir.x + y * dir.y + z * dir.z) / d >= cos;
    }));
  }
}

/** Stößt `target` von `from` weg (Blöcke je Tick, wie in Java) und nach oben. */
export function push(target, from, strength, up = 0.35) {
  if (!alive(target)) return;
  const d = toward(from, target.location);
  impulse(target, { x: d.x * strength, y: up, z: d.z * strength });
}

/** Gibt einen Ruck; Rückstoßschutz der Rüstung mindert ihn. */
export function impulse(target, v) {
  if (!alive(target)) return;
  const less = 1 - 0.6 * Math.min(1, resistance(target));
  try {
    target.applyImpulse({ x: v.x * less, y: v.y * less, z: v.z * less });
  } catch {
    // festgehalten oder reitet
  }
}

const NETHERITE = /netherite_(helmet|chestplate|leggings|boots)$/;
function resistance(target) {
  if (!isPlayer(target)) return 0;
  const worn = target.getComponent("minecraft:equippable");
  let sum = 0;
  for (const slot of ["Head", "Chest", "Legs", "Feet"]) if (NETHERITE.test(worn?.getEquipment(slot)?.typeId ?? "")) sum += 0.1;
  return sum;
}

const give = (target, id, ticks, level = 0) => asBoss(() => apply(target, id, ticks, level, { quiet: true }));

/** Was ein Treffer der Elemente mitbringt (BossEffects in Java); Sekunden. */
export const AFFLICT = {
  burn: (e, s) => alive(e) && e.setOnFire(s, true),
  freeze: (e, s) => (freeze(e, s * 40), give(e, "slowness", s * 20, 2)),                  // durchgefroren: Das bremst und zehrt noch dazu (mobs/frost.js)
  poison: (e, s) => give(e, "poison", s * 20, 1) && give(e, "nausea", Math.min(s, 4) * 20, 0),
  stun: (e, s) => give(e, "slowness", s * 20, 5) && give(e, "mining_fatigue", s * 20, 2) && give(e, "weakness", s * 20, 1),
  wither: (e, s) => give(e, "wither", s * 20, 0) && give(e, "darkness", s * 20 + 40, 0),
  soak: (e, s) => give(e, "slowness", s * 20, 1),
};
export { give };
