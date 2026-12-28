// Werkzeuge der Hüter und Mini-Bosse: eigene Bilder (tools/kaw/hueter.py), feste Plätze, Festhalten, Ziehen, Diener.
import { system, world } from "@minecraft/server";
import { alive, hurt } from "../../core/combat.js";
import { guard } from "../../core/time.js";
import { flat, rand } from "../../core/vec.js";
import { clear, fx, give, groundY, height, isPlayer, middle, toward } from "../core/index.js";

/** Bilder für fx.flat und fx.stand (in dieser Reihenfolge auch in tools/kaw/hueter.py). */
export const THINGS = ["web", "cage", "cog", "saw", "bloom", "hand", "cocoon", "dial", "shade", "slash", "glass", "skull", "sphere", "glyph", "ink", "fin"];
fx.defineShapes("hueter", THINGS);

/** Klang aus [Name, Lautstärke, Tonhöhe] – oder mehrere davon. */
export function play(boss, sounds, at = boss.pos) {
  if (!sounds) return;
  for (const [id, volume = 2, pitch = 1] of Array.isArray(sounds[0]) ? sounds : [sounds]) boss.sound(id, volume, pitch, at);
}

/** Funken eines Aussehens ({ color, sprite, glow }) über eine Fläche verteilt. */
export const sparks = (boss, look, at, options) => fx.burst(boss.dimension, look.sprite, at, { color: look.color, glow: look.glow, ...options });

/** Macht ihn höchstens `ticks` lang unsichtbar (nur so bleibt er es: was fremde Tränke ihm antun, räumt `guardian` einmal je Sekunde fort) … */
export function vanish(boss, ticks) {
  boss.data.veil = boss.age + ticks;
  boss.entity.addEffect("invisibility", ticks, { amplifier: 0, showParticles: false });
}
/** … und zeigt ihn wieder. */
export function appear(boss) {
  if (!boss.valid) return;
  boss.data.veil = 0;
  boss.entity.removeEffect("invisibility");
}

/** Fester Boden in der Nähe eines Punkts (höchstens `up` Blöcke höher, `depth` tiefer) oder undefined. */
export function footing(boss, at, up = 2, depth = 5) {
  const y = groundY(boss.dimension, at, up, depth);
  return y === undefined ? undefined : { x: at.x, y, z: at.z };
}

/** Vom Einschlag `at` läuft ein Riss in Richtung `yaw` (Grad, wie die Drehung eines Wesens) über den Boden, von `from` bis `to` Blöcke weit. */
export function crackle(boss, at, yaw, from, to, color, { width = 0.6, ticks = 30 } = {}) {
  const a = yaw * Math.PI / 180, on = r => ({ x: at.x - Math.sin(a) * r, y: at.y + 0.05, z: at.z + Math.cos(a) * r });
  fx.fissure(boss.dimension, on(from), on(to), ticks, { color, width, late: 0, ground: p => footing(boss, p)?.y });
}

/** Hat der Boss an diesem Platz Luft zum Stehen, ohne seinen Raum zu verlassen? */
export function roomy(boss, at) {
  const { dimension, body } = boss, r = Math.max(0.3, body.width * 0.4);
  if (flat(boss.inside(at, boss.reach - 1), at) > 0.01) return false;
  return [[0, 0], [r, 0], [-r, 0], [0, r], [0, -r]].every(([x, z]) =>
    clear(dimension, { x: at.x + x, y: at.y + 0.6, z: at.z + z }, { x: at.x + x, y: at.y + Math.max(1.4, body.height * 0.9), z: at.z + z }));
}

/** Plätze für Diener oder Einschläge: `n` Stellen `near` bis `far` Blöcke um einen Punkt, auf festem Boden, mit Abstand zueinander. */
export function places(boss, around, n, near, far, { apart = 1.4, up = 2, depth = 5 } = {}) {
  const found = [];
  for (let i = 0; i < n * 6 && found.length < n; i++) {
    const a = rand(0, Math.PI * 2), r = rand(near, far);
    const at = footing(boss, boss.inside({ x: around.x + Math.cos(a) * r, y: around.y + 0.5, z: around.z + Math.sin(a) * r }, boss.reach), up, depth);
    if (at && found.every(p => flat(p, at) >= apart)) found.push(at);
  }
  return found;
}

/**
 * Hält jemanden fest: Er kommt nicht vom Fleck und kann nicht springen, bis `ticks` vorbei sind. `follow(opfer)`: Ort, an den er gezogen wird (sonst
 * bleibt er, wo er ist), `tick(opfer, i)`: jeden Tick, `end(opfer)`: am Schluss, `until()`: vorher loslassen. Der Zettel, den es zurückgibt, lässt ihn
 * mit `free = true` los.
 */
export function hold(boss, victim, ticks, { follow, tick, end, until, strength = 0.6 } = {}) {
  const anchor = { ...victim.location }, held = { victim, free: false };
  give(victim, "slowness", ticks, 6);
  boss.during(ticks, i => {
    if (held.free || !alive(victim) || victim.dimension.id !== boss.dimension.id || until?.()) return false;
    const to = follow?.(victim) ?? anchor, l = victim.location, v = victim.getVelocity();
    const lift = follow ? (to.y - l.y) * strength - v.y : v.y > 0.01 ? -v.y - 0.05 : 0;
    try {
      victim.applyImpulse({ x: (to.x - l.x) * strength - v.x, y: lift, z: (to.z - l.z) * strength - v.z });
    } catch {
      // reitet gerade
    }
    tick?.(victim, i);
    return true;
  }, () => {
    held.free = true;
    if (!victim.isValid) return;
    if (victim.getEffect("slowness")?.amplifier === 6) victim.removeEffect("slowness");
    end?.(victim);
  });
  return held;
}

/** Zieht jemanden waagerecht zu einem Punkt (Blöcke je Tick dazu, wie der Sog in Java); steht er schon dort, geschieht nichts. */
export function drag(boss, victim, to, strength, near = 1.6) {
  if (flat(victim.location, to) < near) return;
  const d = toward(victim.location, to);
  boss.fling(victim, { x: d.x * strength, y: 0, z: d.z * strength });
}

/** Reißt jemanden zu ihm heran: `k` Blöcke je Tick, mindestens `up` in die Höhe. */
export function reel(boss, victim, k, up = -9) {
  const d = toward(victim.location, boss.pos), v = victim.getVelocity();
  boss.fling(victim, { x: d.x * k - v.x, y: Math.max(0, up - v.y), z: d.z * k - v.z });
}
export const clampTo = (v, most) => Math.max(-most, Math.min(most, v));
/** Der Boden seines Platzes (für alle, die darüber schweben). */
export const floorOf = boss => (boss.data.floor ??= boss.ground(boss.arena, 1, 6).y);

// ------------------------------------------------------------------------------------------------------------ Diener
const LENT = "kaw:diener";
let lent = 0;
/** Was ein Diener in Händen hält oder auf dem Kopf trägt, bleibt bei ihm: Fällt es doch zu Boden, vergeht es. */
world.afterEvents.entitySpawn.subscribe(guard("Ausrüstung der Diener", ({ entity }) => {
  if (!lent || !entity.isValid || entity.typeId !== "minecraft:item") return;
  if (entity.getComponent("minecraft:item")?.itemStack.getDynamicProperty(LENT)) entity.remove();
}));

/**
 * Ruft einen Diener, der mit seinem Herrn vergeht. `gear()`: { Mainhand: Stapel, Head: … } (fällt nicht zu Boden), `provoke`: Er ist von Natur aus
 * friedlich und muss erst wissen, wen er jagen soll (Bedrock lässt Scripts kein Ziel setzen – ein Stups in dessen Namen genügt).
 */
export function servant(boss, id, at, target, { gear, setup, provoke } = {}) {
  const e = boss.summon(id, at);
  if (!e) return undefined;
  const things = gear?.() ?? {}, worn = gear && e.getComponent("minecraft:equippable");
  for (const slot in things) {
    const stack = things[slot];
    if (!stack.isStackable) stack.setDynamicProperty(LENT, true);
    lent++;
    try {
      worn?.setEquipment(slot, stack);
    } catch {
      // trägt das nicht
    }
  }
  setup?.(e);
  if (provoke && alive(target)) {
    system.runTimeout(guard("Diener", () => {
      if (!e.isValid || !alive(target)) return;
      hurt(e, 0.5, target, "entityAttack", { quiet: true });
      e.getComponent("minecraft:health")?.resetToMaxValue();
    }), 4);
  }
  return e;
}

/** Wirkungen in Kurzform: `ill("poison", 60, 1)`, `burn(4)`; mehrere: `both(ill(…), burn(4))`. */
export const ill = (id, ticks, stage = 0) => e => give(e, id, ticks, stage);
export const burn = seconds => e => e.setOnFire(seconds, true);
export const both = (...list) => (e, boss) => list.forEach(fn => fn(e, boss));

export { flat, height, isPlayer, middle, rand };
