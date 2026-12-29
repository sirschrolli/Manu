// Geschosse der Bosse: Feuerbälle, Meteore, Eisspeere, Felsbrocken, Seelenpfeile … Sie zerplatzen beim Aufprall, machen nichts kaputt und treffen
// im Umkreis nur Gegner des Bosses (BossProjectile in Java).
//
//   shoot(boss, "fireball", from, dir, 1.4, 9)          Richtung (Länge egal), Blöcke je Tick, Schaden
//   aim(boss, target, from, 10)                          Richtung mit Vorhalt (Ticks)
import { system, world } from "@minecraft/server";
import { LOOKS } from "../../data/looks.js";
import { alive, hurt } from "../../core/combat.js";
import { late } from "../../core/lag.js";
import { every, guard, report } from "../../core/time.js";
import { dist } from "../../core/vec.js";
import { AFFLICT, isPlayer, middle, midst, stands } from "./foes.js";
import { blast, burst, flat, sound, spatter } from "./fx.js";
import { groundY, unit } from "./space.js";
import { placeFor } from "./temp.js";

/**
 * Größe, Wirkungskreis, Dauer der Wirkung in Sekunden, fällt es (Blöcke je Tick²), Funken der Spur, Klang, Stoß. `direct`: trifft nur den, den es berührt;
 * `look`: Nummer der Gestalt (KINDS in tools/kaw/bossshots.py); `chips`: Farbe der Splitter, in die es zerspringt (Eis, Tuffstein); `least`: so viel des Schadens bleibt am Rand (Anteil). `guided`: `guide(shot)` lenkt es (`shot.v`), `returns`: Ein Schlag wirft es zurück auf den Boss.
 */
export const KINDS = {
  fireball: { look: 2, size: 1, radius: 3, seconds: 4, trail: "flame", hit: AFFLICT.burn, sound: ["GENERIC_EXPLODE", 1.6, 0.8], big: false },
  meteor: { look: 3, size: 2.2, radius: 4.2, seconds: 5, falls: 0.04, cause: "entityAttack", trail: "flame", hit: AFFLICT.burn, sound: ["GENERIC_EXPLODE", 3, 0.8], big: true },
  ice_spear: { look: 0, size: 1, radius: 2.6, seconds: 4, trail: "frost", chips: 0x9cc3f8, hit: AFFLICT.freeze, sound: ["GLASS_BREAK", 1.6, 0.7] },
  icicle: { look: 1, size: 1.3, radius: 3, seconds: 4, falls: 0.04, cause: "entityAttack", trail: "frost", chips: 0x9cc3f8, hit: AFFLICT.freeze, sound: ["GLASS_BREAK", 1.6, 0.7] },
  thorn: { look: 4, size: 0.8, radius: 2.4, seconds: 5, trail: "spore", hit: AFFLICT.poison, sound: ["SWEET_BERRY_BUSH_BREAK", 1.6, 0.8] },
  seed: { look: 5, size: 1, radius: 2.8, seconds: 4, falls: 0.04, trail: "spore", hit: AFFLICT.poison, sound: ["ROOTED_DIRT_BREAK", 1.6, 0.6], brambles: true },
  boulder: { look: 6, size: 2.2, radius: 4, seconds: 0, falls: 0.05, cause: "entityAttack", trail: "dust", chips: 0x74756e, sound: ["GENERIC_EXPLODE", 3, 0.5], push: 1.4, big: true },
  rolling: { look: 7, size: 2, radius: 3, seconds: 0, rolls: true, life: 90, trail: "dust", chips: 0x74756e, sound: ["GENERIC_EXPLODE", 3, 0.5], push: 1.4 },
  spark: { look: 8, size: 1.1, radius: 3.2, seconds: 2, trail: "spark", hit: AFFLICT.stun, sound: ["LIGHTNING_BOLT_IMPACT", 1.6, 1.2] },
  bubble: { look: 9, size: 1.5, radius: 3.2, seconds: 4, cause: "entityAttack", trail: "water", hit: AFFLICT.soak, sound: ["GENERIC_SPLASH", 1.6, 0.6], push: 1 },
  soul_bolt: { look: 10, size: 1.1, radius: 3, seconds: 3, trail: "shadow", hit: AFFLICT.wither, sound: ["SCULK_SHRIEKER_SHRIEK", 1.2, 1.4] },
};
/**
 * Weitere Arten anmelden (eigenes Wesen über `entity`, seine Gestalt als Nummer oder Name über `look`, eigene Folgen über `burst(shot, ort)`; `flat`: voller Schaden
 * im ganzen Wirkungskreis, etwa für Karten und Pfeile; `cause`: „magic“ geht durch die Rüstung, bei „entityAttack“ zählt sie; `fire`: Feuerresistenz schützt ganz).
 */
export const defineShot = (name, kind) => void (KINDS[name] = { size: 1, radius: 2.5, seconds: 0, trail: "glow", ...kind });

const flying = new Map();
/** So viele Ticks, nachdem ein Geschoss fort ist, meldet das Spiel spätestens, wo es einschlug. */
const REPORTED = 2;

export function shoot(boss, name, from, dir, speed, damage, more = {}) {
  const kind = KINDS[name], d = unit(dir);
  const shot = { boss, name, kind, damage: damage * boss.power, age: 0, life: kind.life ?? 200, v: { x: d.x * speed, y: d.y * speed, z: d.z * speed }, steered: !!(kind.rolls || kind.guided || more.guide), ...more };
  return launch(shot, from) ? shot : undefined;
}
/** Setzt das Wesen des Geschosses in die Welt und schickt es auf die Reise. */
function launch(shot, from) {
  const { boss, kind, name } = shot, id = kind.entity ?? "kingdomsatwar:boss_projectile";
  try {
    const entity = boss.dimension.spawnEntity(id, from), looks = LOOKS[id.split(":")[1]];
    const look = typeof kind.look === "number" ? kind.look : looks?.findIndex(keys => keys.includes(shot.look ?? kind.look ?? name)) ?? -1;
    if (look > 0) entity.setProperty("kingdomsatwar:look", look);
    Object.assign(shot, { entity, id: entity.id, at: from, odd: flying.size % 4, flight: undefined, gone: 0 });
    const flight = entity.getComponent("minecraft:projectile");
    if (flight) flight.owner = boss.entity;
    if (!shot.steered && flight) {                        // sonst führt es das Script selbst
      flight.gravity = kind.falls ?? 0;
      flight.shoot(shot.v, { uncertainty: 0 });
    } else shot.steered = true;
    flying.set(shot.id, shot);
    return true;
  } catch (error) {
    if (!/LocationInUnloaded|OutOfWorldBoundar/.test(String(error))) report(`Geschoss ${name}`, error);      // (am Rand des geladenen Landes fliegt nichts weiter)
    return false;
  }
}
/** Es traf jemanden, dem es nichts tut (Diener, Spiegelbilder, andere Bosse): Dahinter fliegt es weiter. */
function pierce(shot, at) {
  const v = shot.steered || shot.kind.falls ? shot.v : shot.entity.isValid ? shot.entity.getVelocity() : shot.v, l = Math.hypot(v.x, v.y, v.z) || 1;
  flying.delete(shot.id);
  if (shot.entity.isValid) shot.entity.remove();
  launch(shot, { x: at.x + v.x / l * 1.6, y: at.y + v.y / l * 1.6, z: at.z + v.z / l * 1.6 });
}

/** Richtung vom Maul zum Ziel mit Vorhalt und etwas Streuung. */
export function aim(from, target, lead = 10, spread = 0.06) {
  const v = target.getVelocity(), m = middle(target);
  const d = unit({ x: m.x + v.x * lead - from.x, y: m.y - from.y, z: m.z + v.z * lead - from.z });
  const r = () => (Math.random() - 0.5) * spread;
  return unit({ x: d.x + r(), y: d.y + r(), z: d.z + r() });
}

/** Der Wurf, mit dem ein fallendes Geschoss nach `ticks` am Ziel ankommt: Geschwindigkeit in Blöcken je Tick. */
export const lob = (from, to, ticks, gravity = 0.05) => ({ x: (to.x - from.x) / ticks, y: (to.y - from.y) / ticks + gravity * (ticks + 1) / 2, z: (to.z - from.z) / ticks });

/** Wann einen Spieler zuletzt ein Geschoss traf (Kennung -> Tick): Geschosse wirken nicht wie seine Hiebe (health.js, „Giftige Treffer“). */
export const shotAt = new Map();
world.afterEvents.playerLeave.subscribe(event => shotAt.delete(event.playerId));

/** `touched`: wen es berührte – der bekommt den vollen Schaden. */
export function explode(shot, at, touched) {
  if (!flying.delete(shot.id)) return;
  const { boss, kind } = shot;
  if (shot.entity.isValid) shot.entity.remove();
  if (!boss.valid) return;
  const { dimension } = boss, r = kind.radius;
  if (kind.burst) kind.burst(shot, at);
  else {
    if (kind.big || kind.hit === AFFLICT.burn) blast(dimension, at);
    const stone = kind.trail === "dust";
    burst(dimension, kind.trail, at, { n: 26, radius: r * 0.3, speed: 5, size: 0.4, ticks: 18, color: stone ? kind.chips : undefined });
    if (kind.trail === "flame") spatter(dimension, at, 12, r * 0.3);
    else if (stone) burst(dimension, "dust", at, { n: 12, radius: r * 0.45, speed: 1.2, size: 0.85, ticks: 24 });
    else if (kind.chips !== undefined) {
      burst(dimension, "dust", at, { n: 20, radius: r * 0.3, speed: 5, color: kind.chips });
      burst(dimension, "snow", at, { n: 14, radius: r * 0.4, speed: 1.6, lift: -2, size: 0.2, ticks: 26 });
    }
    flat(dimension, "glow", at, r * 0.4, r, 8, { color: 0xffffff, alpha: 0.35 });
    if (kind.brambles) brambles(dimension, at);
  }
  if (kind.sound) sound(dimension, kind.sound[0], at, kind.sound[1], kind.sound[2] + (Math.random() - 0.5) * 0.15);
  const splashed = stands((l, e) => dist(midst(l, e), at) <= r + 0.5);
  const near = boss.foes.all().filter(e => e.id === touched?.id || splashed(e)).map(e => ({ e, d: dist(middle(e), at) })).sort((a, b) => a.d - b.d);
  const struck = kind.direct ? near.filter(({ e }) => !touched || e.id === touched.id).slice(0, 1) : near;
  for (const { e, d } of struck) {
    const f = kind.direct || kind.flat || e.id === touched?.id ? 1 : Math.max(kind.least ?? 0.35, 1 - d / (r + 0.5));
    if (shot.touched?.has(e.id) || (kind.fire && e.getEffect("fire_resistance"))) continue;
    if (isPlayer(e)) {
      boss.join(e);
      shotAt.set(e.id, system.currentTick);
    }
    e.applyDamage(shot.damage * f, { cause: kind.cause ?? boss.def.cause ?? "entityAttack", damagingEntity: boss.entity });
    if (kind.seconds) kind.hit?.(e, kind.seconds);
    kind.after?.(e, shot);
    if (kind.push !== 0) boss.push(e, at, (kind.push ?? 0.7) * f, 0.4 * f);
  }
  shot.done?.(at);
}

/** Dornengestrüpp rund um den Einschlag, verschwindet nach zehn Sekunden. */
function brambles(dimension, at) {
  for (let x = -1; x <= 1; x++) {
    for (let z = -1; z <= 1; z++) {
      if (Math.random() > 0.6) continue;
      const y = groundY(dimension, { x: at.x + x, y: at.y, z: at.z + z }, 2, 4);
      if (y === undefined) continue;
      const spot = { x: at.x + x, y, z: at.z + z };
      placeFor(dimension, spot, "kingdomsatwar:bramble", 200);
    }
  }
}

every(1, () => {
  if (!flying.size) return;
  const there = new Map();                              // Boss -> Ist er noch da? (einmal je Tick gefragt)
  for (const shot of flying.values()) {
    const { entity, kind, boss } = shot;
    if (!there.has(boss)) there.set(boss, boss.valid);
    if (!there.get(boss) || ++shot.age > shot.life) {
      flying.delete(shot.id);
      if (entity.isValid) entity.remove();
      continue;
    }
    const at = where(entity);
    if (!at) {
      // Eingeschlagen: Wo, meldet das Spiel erst einen Augenblick später (`landed`). Kommt nichts, zählt die Stelle, an der wir es zuletzt sahen. (Bis 1.0.16 zählte immer sie: Ein schnelles Geschoss
      // zerplatzte damit bis zu anderthalb Blöcke vor seinem Opfer und tat ihm weniger als in Java)
      if (shot.steered || ++shot.gone > REPORTED) explode(shot, shot.at);
      continue;
    }
    if (!kind.rolls) shot.at = at;                      // es fliegt mit der Bewegung des Spiels, so gleitet es auf jedem Bildschirm
    if (shot.steered && !guide(shot)) continue;
    const rare = flying.size > 8 ? 4 : 2;                 // viele zugleich: Jedes zieht eine dünnere Spur
    if (kind.trail && (shot.age + shot.odd) % rare === 0) burst(boss.dimension, kind.trail, shot.at, { n: kind.size > 1.5 ? 4 : 2, radius: kind.size * 0.35, speed: 0.4, size: kind.size * 0.3, ticks: 8 + rare * 2, color: kind.trail === "dust" ? kind.chips : undefined });
    kind.fly?.(shot);
  }
}, "Geschosse der Bosse");

/** Wo ein Wesen ist – oder nichts, wenn es schon fort ist (eine Frage ans Spiel statt zwei). */
function where(entity) {
  try {
    return entity.location;
  } catch {
    return undefined;
  }
}

/** Geführte Geschosse: rollen über den Boden oder folgen `guide(shot)`; falsch, wenn sie eingeschlagen sind. */
function guide(shot) {
  const { boss, kind, entity } = shot, { dimension } = boss;
  (shot.guide ?? kind.guide)?.(shot);
  if (shot.returned && back(shot)) return false;
  if (kind.falls && !kind.rolls) shot.v.y -= kind.falls;
  const next = { x: shot.at.x + shot.v.x, y: shot.at.y + shot.v.y, z: shot.at.z + shot.v.z };
  if (kind.rolls) {
    const g = groundY(dimension, next, 1.3, 3);
    const wall = dimension.getBlock({ x: next.x, y: shot.at.y + 1.3, z: next.z });
    if (g === undefined || (wall && !wall.isAir && !wall.isLiquid) || g - shot.at.y > 1.3) return explode(shot, shot.at), false;
    next.y = Math.max(g, shot.at.y - 0.8);
  } else if (!kind.ghost && shot.age % 2) {             // (gegen Wände stößt es auch von selbst)
    const inside = dimension.getBlock(next);
    if (inside && !inside.isAir && !inside.isLiquid && groundY(dimension, next, 0.5, 1) !== undefined) return explode(shot, shot.at), false;
  }
  const touches = e => dist(middle(e), { x: next.x, y: next.y + (kind.rolls ? 1 : 0), z: next.z }) < kind.size * 0.5 + 0.7;
  if (shot.due) {                                       // es steht vor jemandem, der es noch zurückschlagen kann
    if (system.currentTick < shot.due.at) return true;
    const { by } = shot.due;
    shot.due = undefined;
    if (by.isValid && touches(by)) return explode(shot, next, by), false;       // (sonst wich er ihm auf seinem Bild aus: Es fliegt weiter)
  }
  for (const e of shot.returned || shot.waits ? [] : boss.foes.all()) {
    if (!touches(e)) continue;
    // Der Hieb, der es zurückwirft, ist über einen Realm noch unterwegs, wenn es hier schon ankommt: So lange bleibt es vor ihm stehen
    const far = kind.returns ? late(e) : 0;
    if (!far) return explode(shot, next, e), false;
    shot.due = { by: e, at: system.currentTick + far };
    const d = unit(shot.v);                             // (ganz ohne Richtung wüsste das Spiel nicht, wohin es zeigt)
    (shot.flight ??= entity.getComponent("minecraft:projectile"))?.shoot({ x: d.x * 0.01, y: d.y * 0.01, z: d.z * 0.01 }, { uncertainty: 0 });
    return true;
  }
  if (!kind.rolls) {
    (shot.flight ??= entity.getComponent("minecraft:projectile"))?.shoot(shot.v, { uncertainty: 0 });
    return true;
  }
  shot.at = next;
  entity.teleport(next, { rotation: { x: 0, y: Math.atan2(-shot.v.x, shot.v.z) * 180 / Math.PI } });
  return true;
}

/** Zurückgeworfen: Es trifft den Boss (dreifach), der es schickte. */
function back(shot) {
  const { boss, returned: player } = shot;
  if (dist(boss.center, shot.at) > boss.body.width * 0.5 + 1.2) return false;
  flying.delete(shot.id);
  if (shot.entity.isValid) shot.entity.remove();
  shot.kind.burst?.(shot, shot.at);
  hurt(boss.entity, shot.damage * 3, player, "magic");
  return true;
}
// Ein gut gezielter Schlag wirft magische Geschosse zurück
world.afterEvents.playerSwingStart.subscribe(guard("Zurückwerfen", ({ player }) => {
  const near = [...flying.values()].filter(shot => shot.kind.returns && !shot.returned && shot.entity.isValid && shot.boss.dimension.id === player.dimension.id);
  if (!near.length) return;
  const eyes = player.getHeadLocation(), look = player.getViewDirection();
  for (const shot of near) {
    const l = shot.entity.location, d = { x: l.x - eyes.x, y: l.y - eyes.y, z: l.z - eyes.z }, far = Math.hypot(d.x, d.y, d.z);
    if (far > 4.2 || (far > 1.2 && (d.x * look.x + d.y * look.y + d.z * look.z) / far < 0.8)) continue;
    const speed = Math.hypot(shot.v.x, shot.v.y, shot.v.z) * 1.5;
    Object.assign(shot, { returned: player, waits: false, due: undefined, v: { x: look.x * speed, y: look.y * speed, z: look.z * speed }, life: Math.max(shot.life, shot.age + 60) });
    burst(player.dimension, "star", l, { n: 12, radius: 0.2, speed: 4, color: shot.boss.color });
    sound(player.dimension, "AMETHYST_BLOCK_HIT", l, 1.4, 1.6);
  }
}));

/** Findet zu einem Treffer unser Geschoss (die Kennung gibt es auch noch, wenn das Wesen schon fort ist). */
function landed(event) {
  let id;
  try {
    id = event.projectile?.id;
  } catch {
    id = undefined;
  }
  const shot = flying.get(id) ?? [...flying.values()].find(s => !s.steered && dist(s.at, event.location) < 4);
  if (shot && !shot.steered) explode(shot, event.location);
}
world.afterEvents.projectileHitBlock.subscribe(guard("Geschosse", landed));
world.afterEvents.projectileHitEntity.subscribe(guard("Geschoss trifft", event => {
  const hit = event.getEntityHit()?.entity;
  if (hit?.isValid && !alive(hit)) return;
  let shot;
  try {
    shot = flying.get(event.projectile?.id);
  } catch {
    // schon fort
  }
  if (shot && hit?.isValid && !shot.returned && shot.boss.valid && !shot.boss.foes.is(hit)) pierce(shot, event.location);
  else landed(event);
}));

/** Nimmt alle Geschosse eines Bosses fort. */
export function clearShots(boss) {
  for (const shot of flying.values()) {
    if (shot.boss !== boss) continue;
    flying.delete(shot.id);
    if (shot.entity.isValid) shot.entity.remove();
  }
}
export const shotsOf = boss => [...flying.values()].filter(shot => shot.boss === boss);
