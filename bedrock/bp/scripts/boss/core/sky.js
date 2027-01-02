// Die Himmelswacht: Wer im Kampf zu lange gleitet, den nimmt der Boss ins Visier. Landet er nicht, löst sich ein Bannpfeil, jagt ihm nach und holt
// ihn herunter – Schaden, Ende des Gleitens, Flugbann. Zahlen wie in Java (SkyWard, SkyBoltEntity, SkyTheme).
//
//   sky: { tier: 1, color: 0xff7a2a, sprite: "flame", rider(victim, boss) { … }, says: "message.…" }       says: was der Getroffene liest (sonst, wie lange er gebannt ist)
//   tint: Farbe der Funken, wenn sie nicht die eigene des Bildes haben (Seelenfeuer)
import { system } from "@minecraft/server";
import { ask } from "../../core/bus.js";
import { alive } from "../../core/combat.js";
import { define, give as banish, level } from "../../core/effects.js";
import { everyone, everyoneIn } from "../../core/everyone.js";
import { actionbar, t, tell } from "../../core/text.js";
import { every } from "../../core/time.js";
import { clamp } from "../../core/vec.js";
import { freeze } from "../../mobs/frost.js";
import { AFFLICT, fighter, give } from "./foes.js";
import { burst, chatColor, flat, lance, line, sound } from "./fx.js";
import { aimed, clearSight, hunted } from "./sight.js";
import { groundY, unit, wallAt } from "./space.js";

const RANGE = 64, HEIGHT = 96;
/** Gute Schwingen verkürzen den Bann. */
const WINGS = { "kingdomsatwar:creator_wings": 0.4, "kingdomsatwar:glitch_wings": 0.6, "kingdomsatwar:star_wings": 0.7, "kingdomsatwar:fae_elytra": 0.85 };
/** Zugaben des Treffers für die Elemente. */
export const RIDERS = {
  fire: e => AFFLICT.burn(e, 5), ice: e => (freeze(e, 100), give(e, "slowness", 100, 1)), lightning: e => give(e, "weakness", 120, 0) && give(e, "glowing", 120, 0), nature: e => give(e, "poison", 100, 1),
  earth: e => give(e, "slowness", 80, 2), water: e => (e.extinguishFire(false), give(e, "slowness", 120, 0)), shadow: e => give(e, "darkness", 100, 0),
};
/** Die Himmelswacht eines Elements (Drachen und Erzmagier). */
export const skyOf = (element, more = {}) => ({
  tier: 1, color: { fire: 0xff7a2a, ice: 0x9fe8ff, lightning: 0xffe94a, nature: 0x7fe05a, earth: 0xd0a468, water: 0x4fd0f0, shadow: 0x9a6cff }[element], sprite: element, heavy: element === "earth", rider: RIDERS[element], ...more,
});

export class SkyWard {
  constructor(boss, theme) {
    this.boss = boss;
    this.theme = theme;
    this.air = new Map();
    this.cooldown = 0;
    this.bolt = undefined;
  }

  tick() {
    const { boss, theme } = this;
    if (this.cooldown > 0) this.cooldown--;
    if (this.bolt) this.fly();
    if (!boss.fighting) {
      this.air.clear();
      return;
    }
    if (boss.age % (this.air.size || this.bolt ? 2 : 10)) return;             // solange niemand gleitet, genügt ein Blick alle halbe Sekunde
    let worst, most = 0;
    const near = new Set();
    for (const player of everyoneIn(boss.dimension.id)) {
      if (!player.isGliding || !this.flying(player)) continue;
      near.add(player.id);
      const time = (this.air.get(player.id) ?? 0) + 2;
      this.air.set(player.id, time);
      if (time > most) [worst, most] = [player, time];
    }
    for (const [id, time] of this.air) if (!near.has(id)) time > 4 ? this.air.set(id, time - 4) : this.air.delete(id);
    if (!worst || this.bolt || this.cooldown > 0) return;
    const low = boss.share < 0.5;
    if (most >= (low ? 25 : 40)) {
      const charge = low ? 22 : 30;
      this.bolt = { target: worst, state: "charge", t: 0, charge, lost: 0, last: worst.location, v: { x: 0, y: 0, z: 0 } };
      this.cooldown = 80 + charge;
      this.air.delete(worst.id);
      actionbar(worst, chatColor(theme.color), t("message.kingdomsatwar.sky_ward.marked", boss.title));
      sound(boss.dimension, "kingdomsatwar:boss.sky_ward.mark", worst.location, 1.2, 1);
      sound(boss.dimension, "kingdomsatwar:boss.sky_ward.charge", this.anchor(), 4, 30 / Math.max(18, charge));
    }
  }

  flying(player) {
    if (!fighter(player) || level(player, "flight_ban")) return false;
    const { pos } = this.boss, l = player.location;
    return Math.hypot(l.x - pos.x, l.z - pos.z) <= RANGE && Math.abs(l.y - pos.y) <= HEIGHT;
  }
  /** Das Siegel schwebt ein Stück über dem Kopf, unter einer niedrigen Decke tiefer. */
  anchor() {
    const { pos, body, dimension } = this.boss, top = pos.y + body.height + 0.4, want = 1.1 + Math.min(2.5, body.width * 0.25);
    if (this.roofAt !== system.currentTick >> 4) {
      this.roofAt = system.currentTick >> 4;                          // (die Decke nur dann und wann)
      this.roof = wallAt(dimension, { x: pos.x, y: top, z: pos.z }, { x: 0, y: 1, z: 0 }, want + 0.5);
    }
    return { x: pos.x, y: top + (this.roof === undefined ? want : Math.max(0, Math.min(want, this.roof - 0.5))), z: pos.z };
  }

  fly() {
    const { boss, theme, bolt } = this, { target } = bolt;
    if (!alive(target) || target.dimension.id !== boss.dimension.id) return this.drop();
    bolt.t++;
    const at = target.location;
    const step = { x: at.x - bolt.last.x, y: at.y - bolt.last.y, z: at.z - bolt.last.z };
    if (Math.hypot(step.x, step.y, step.z) < 6) for (const a of ["x", "y", "z"]) bolt.v[a] = bolt.v[a] * 0.4 + step[a] * 0.6;
    bolt.last = at;
    bolt.lost = target.isGliding ? 0 : bolt.lost + 1;
    const { dimension } = boss;
    if (bolt.state === "charge") {
      const from = this.anchor();
      if (bolt.lost >= 10 || !boss.fighting) {                       // gelandet: das Siegel erlischt
        this.cooldown = Math.min(this.cooldown, 30);
        this.end(from);
        return;
      }
      if (bolt.t % 5 === 1) {
        // Das Siegel wächst, solange es lädt, und dreht sich weiter; auf der Lichtlinie laufen Pulse zum Flieger
        const share = bolt.t / bolt.charge;
        flat(dimension, "seal", from, 1.3 + share * 1.3, 1.5 + share * 1.5, 7, { color: theme.color, spin: 90, angle: bolt.t * 4.5, sink: 0.12 });
        line(dimension, "glow", from, at, { n: 30, color: theme.color, size: 0.12, ticks: 6 });
        const f = (bolt.t % 15) / 15, pulse = { x: from.x + (at.x - from.x) * f, y: from.y + (at.y - from.y) * f, z: from.z + (at.z - from.z) * f };
        burst(dimension, "glow", pulse, { n: 2, radius: 0.05, speed: 0, size: 0.5, ticks: 6, color: 0xffffff });
        burst(dimension, theme.sprite, from, { n: 5, radius: 1.5, speed: -3, ticks: 8, color: theme.tint });
        aimed(target, chatColor(theme.color), bolt.t / bolt.charge);
      }
      if (bolt.t < bolt.charge) return;
      bolt.state = "hunt";
      bolt.t = 0;
      bolt.at = from;
      bolt.speed = 0.9;
      bolt.dir = unit({ x: at.x - from.x, y: at.y - from.y, z: at.z - from.z });
      sound(dimension, "kingdomsatwar:boss.sky_ward.launch", from, 4, 1);
      return;
    }
    const top = 1.7 + theme.tier * 0.2;
    bolt.speed = Math.min(top, bolt.speed + 0.12);
    if (bolt.state === "hunt" && bolt.lost >= 8) {
      bolt.state = "free";
      bolt.t = 106;
      clearSight(target);
    }
    if (bolt.t > 120) return this.end(bolt.at);
    if (bolt.state === "hunt") {
      const lead = clamp(Math.hypot(at.x - bolt.at.x, at.y - bolt.at.y, at.z - bolt.at.z) / Math.max(bolt.speed, top * 0.9), 0, 30);
      const want = unit({ x: at.x + bolt.v.x * lead - bolt.at.x, y: at.y + 0.6 + bolt.v.y * lead - bolt.at.y, z: at.z + bolt.v.z * lead - bolt.at.z });
      bolt.dir = steer(bolt.dir, want, (4.5 + theme.tier) * Math.PI / 180);
    }
    const next = { x: bolt.at.x + bolt.dir.x * bolt.speed, y: bolt.at.y + bolt.dir.y * bolt.speed, z: bolt.at.z + bolt.dir.z * bolt.speed };
    lance(dimension, bolt.at, bolt.dir, bolt.speed, { color: 0xffffff, rim: theme.color, size: 1.5 });
    burst(dimension, "glow", next, { n: 1, radius: 0, speed: 0, size: 0.8, ticks: 3, color: theme.color });
    line(dimension, "glow", bolt.at, next, { n: 7, color: theme.color, size: 0.3, ticks: 9, spread: 0.05 });
    if (bolt.t % 3 === 0) burst(dimension, theme.sprite, next, { n: 2, radius: 0.1, speed: 0.5, color: theme.tint });
    if (bolt.state === "hunt" && bolt.t % 4 === 1) hunted(target, chatColor(theme.color), next);
    if (bolt.t % Math.max(2, Math.round(Math.hypot(at.x - next.x, at.y - next.y, at.z - next.z) / 6)) === 0) sound(dimension, "kingdomsatwar:boss.sky_ward.ping", at, 0.7, 1);
    const near = Math.hypot(at.x - next.x, at.y + 0.6 - next.y, at.z - next.z);
    if (bolt.state === "hunt" && target.isGliding && near < 1.3 + bolt.speed * 0.5) return this.strike(target);
    const wall = dimension.getBlock(next);
    if (wall && !wall.isAir && !wall.isLiquid) return this.end(next);
    bolt.at = next;
  }

  end(at) {
    burst(this.boss.dimension, this.theme.sprite, at, { n: 10, speed: 2, color: this.theme.tint });
    sound(this.boss.dimension, "kingdomsatwar:boss.sky_ward.fizzle", at, 1.5, 1);
    this.drop();
  }
  drop() {
    if (this.bolt.target.isValid) clearSight(this.bolt.target);
    this.bolt = undefined;
  }

  strike(victim) {
    const { boss, theme } = this;
    const seconds = banish_(victim, 120 + theme.tier * 40);
    // feste Zahlen; nur bei Drachen und Erzmagiern zählen Wut und Phase mit (in Java: ElementalBoss.damageMultiplier)
    boss.hurt(victim, (6 + theme.tier * 2) * padding(victim) / (boss.def?.difficulty ? 1 : boss.power ?? 1), "entityExplosion");
    if (!alive(victim)) for (const player of everyone()) tell(player, "§7", t("death.attack.kingdomsatwar.sky_bolt", victim.name, boss.title));
    victim.clearVelocity();
    try {
      victim.applyImpulse({ x: this.bolt.dir.x * 0.3, y: theme.heavy ? -1 : -0.55, z: this.bolt.dir.z * 0.3 });
    } catch {
      // reitet gerade
    }
    theme.rider?.(victim, boss);
    sound(boss.dimension, "kingdomsatwar:boss.sky_ward.hit", victim.location, 2.5, 1);
    burst(boss.dimension, theme.sprite, victim.location, { n: 22, speed: 5, color: theme.tint });
    burst(boss.dimension, "star", victim.location, { n: 14, speed: 6, color: theme.color });
    actionbar(victim, ...(theme.says ? ["§c", t(theme.says)] : [chatColor(theme.color), t("message.kingdomsatwar.sky_ward.banned", seconds)]));
    this.drop();
  }
}

/** Schusssicher hilft auch gegen den Bannpfeil: je Stufe acht Hundertstel weniger (wie bei Geschossen, höchstens vier Fünftel). */
function padding(victim) {
  const worn = victim.getComponent("minecraft:equippable");
  let level = 0;
  for (const slot of ["Head", "Chest", "Legs", "Feet"]) level += worn?.getEquipment(slot)?.getComponent("minecraft:enchantable")?.getEnchantment("projectile_protection")?.level ?? 0;
  return 1 - Math.min(0.8, level * 0.08);
}

/** Verhängt den Flugbann: Die Schwingen fallen aus, bis er endet (Bedrock kennt kein Abschalten des Gleitens, darum hält ein Ruck nach unten). */
function banish_(victim, ticks) {
  const worn = victim.getComponent("minecraft:equippable")?.getEquipment("Chest")?.typeId;
  // Im Flug liegt statt der Schwingen eine Elytra am Leib; die Ausrüstung weiß, welche es wirklich sind
  const actual = Math.max(20, Math.round(ticks * (ask("ban_factor", { player: victim }) ?? WINGS[worn] ?? 1)));
  banish(victim, "flight_ban", actual, 0, { quiet: true });
  return Math.ceil(actual / 20);
}

/**
 * „Fliegen ist auf diesem Server nicht erlaubt“: Der Flieger steht mit einem Ruck wieder auf dem Boden unter sich – aber nicht im Boss: Wer über ihm flog, landet
 * ein paar Schritte vor ihm. (rubberBand in Java)
 */
export function toGround(victim, boss) {
  const { dimension } = boss, l = victim.location, floor = (x, z) => groundY(dimension, { x, y: l.y, z }, 0, 96);
  let { x, z } = l;
  const room = boss.body.width * 0.5 + 6, d = Math.hypot(x - boss.pos.x, z - boss.pos.z);
  if (d < room) {
    const f = boss.forward, away = d < 0.01 ? f : { x: (x - boss.pos.x) / d, z: (z - boss.pos.z) / d };
    const aside = { x: boss.pos.x + away.x * room, z: boss.pos.z + away.z * room };
    if (floor(aside.x, aside.z) !== undefined) ({ x, z } = aside);
  }
  const y = floor(x, z);
  if (y === undefined) return;
  victim.teleport({ x, y, z });
  victim.clearVelocity?.();
}

/** Dreht eine Richtung höchstens um `max` (Bogenmaß) auf eine andere zu. */
export function steer(dir, want, max) {
  const dot = clamp(dir.x * want.x + dir.y * want.y + dir.z * want.z, -1, 1), angle = Math.acos(dot);
  if (angle <= max || angle < 1e-4) return want;
  const s = Math.sin(angle);
  if (s < 1e-4) return unit({ x: dir.x + dir.z * 0.3, y: dir.y, z: dir.z - dir.x * 0.3 });
  const f = max / angle, a = Math.sin((1 - f) * angle) / s, b = Math.sin(f * angle) / s;
  return unit({ x: dir.x * a + want.x * b, y: dir.y * a + want.y * b, z: dir.z * a + want.z * b });
}

// Solange der Bann hält, trägt keine Schwinge: Bedrock kann das Gleiten nicht abschalten, also bricht jeder Versuch in sich zusammen
const grounded = new Map();
define("flight_ban", {
  harmful: true, milk: false,
  start: entity => grounded.set(entity.id, entity),
  end(entity) {
    if (!grounded.delete(entity.id) || !fighter(entity)) return;
    actionbar(entity, "§b", t("message.kingdomsatwar.sky_ward.released"));
    sound(entity.dimension, "kingdomsatwar:boss.sky_ward.release", entity.location, 0.8, 1);
  },
});
every(2, () => {
  for (const [id, player] of grounded) {
    if (!player.isValid) {
      grounded.delete(id);
      continue;
    }
    if (!player.isGliding || !level(player, "flight_ban")) continue;
    const v = player.getVelocity();
    try {
      player.applyImpulse({ x: -v.x * 0.35, y: Math.min(0, -0.5 - v.y), z: -v.z * 0.35 });
    } catch {
      // reitet gerade
    }
  }
}, "Flugbann");
