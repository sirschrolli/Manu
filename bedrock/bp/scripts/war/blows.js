// Hiebe und Schüsse der Kämpfer dieses Themas: Reichweite, Sichtlinie, Schusslinie, Flugbahn wie in Java.
import { system, world } from "@minecraft/server";
import { gauge } from "../core/armor.js";
import { alive, hurt, pierce, push, shut } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { sound } from "../core/fx.js";
import { wallAt } from "../core/ray.js";
import { guard, later, report, soon } from "../core/time.js";
import { difficulty } from "../mobs/strike.js";
import { isFirm } from "../world/ground.js";
import { stats } from "./fighter.js";
import { turnTo } from "./march.js";
import { scene } from "./scene.js";
import { allied, kindOf, sideOf } from "./sides.js";

/** Abstand von Leib zu Leib, waagerecht. */
export const gap = (a, b) => Math.hypot(a.location.x - b.location.x, a.location.z - b.location.z) - (kindOf(a).wide + kindOf(b).wide) / 2;
export const level = (a, b) => b.location.y - a.location.y;
export const middle = entity => entity.getAABB().center;
export const eyes = entity => entity.getHeadLocation();

/** Reicht sein Arm bis dorthin? `reach`: Abstand der Leiber. */
export function within(f, target, reach) {
  const dy = level(f.entity, target), tall = kindOf(target).tall;
  return gap(f.entity, target) <= reach && dy < 2.4 && dy > -tall - 0.6;
}

const free = (dimension, a, b) => {
  const d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, far = Math.hypot(d.x, d.y, d.z);
  return far < 1 || wallAt(dimension, a, { x: d.x / far, y: d.y / far, z: d.z / far }, far - 0.3) === undefined;
};
/** Liegt nichts Festes zwischen Auge und Ziel? */
export const sees = (from, target) => free(from.dimension, eyes(from), middle(target));

// ------------------------------------------------------------------------------------------------ Über die Brüstung
/** So weit ist es höchstens von einem Posten zur Außenkante des Wehrgangs (Torhaus: sechs Blöcke), in so viele Richtungen sieht er, so weit geht er zur Seite. */
const WIDEST = 7, SECTORS = 16, ASIDE = [0, 14, -14, 28, -28], DEEP = 3;
/**
 * Die Kante, von der aus ein Schütze in diese Richtung schießt: { x, y, z } oder null. Von der Mitte des Wehrgangs verdecken ihm Zinnen und Mauerkrone alles, was
 * vor der Mauer steht (gemessen an einer Stammburg: zwei von 88 Stellen im Vorfeld lagen frei) – darum lehnt er sich hinaus: über eine Zinne, wenn darüber Luft
 * ist, oder durch die Fensteröffnung eines Turms. Ein richtiger Mauerzug hält ihn auf.
 */
function edge(dimension, p, eye, sector) {
  const foot = Math.floor(p.y + 0.01), head = Math.floor(eye.y), open = (x, y, z) => {
    const block = dimension.getBlock({ x, y, z });
    if (!block) throw new Error("nicht geladen");
    return !isFirm(block);
  };
  for (const off of ASIDE) {
    const a = (sector / SECTORS) * Math.PI * 2 + off * Math.PI / 180, dx = Math.cos(a), dz = Math.sin(a);
    for (let d = 1; d <= WIDEST; d++) {
      const x = Math.floor(p.x + dx * d), z = Math.floor(p.z + dz * d);
      if (!open(x, head, z) && !open(x, head + 1, z)) break;
      let drop = 0;
      while (drop < DEEP && open(x, foot - drop, z)) drop++;
      if (drop === DEEP && open(x, foot - drop, z)) return { x: p.x + dx * (d + 0.35), y: eye.y, z: p.z + dz * (d + 0.35) };
    }
  }
  return null;
}
/** Von wo aus einer, der seinen Platz hält, das Ziel trifft: {} vom Auge aus, { from } von der Kante seiner Brüstung; undefined: gar nicht. */
export function vantage(f, target) {
  const { entity } = f, { dimension } = entity, p = entity.location, eye = eyes(entity), goal = middle(target);
  if (Math.hypot(goal.x - eye.x, goal.z - eye.z) > 5) {
    if (!f.rims || Math.hypot(p.x - f.rims.at.x, p.y - f.rims.at.y, p.z - f.rims.at.z) > 0.7) f.rims = { at: p, all: new Map() };
    const sector = Math.round((Math.atan2(goal.z - eye.z, goal.x - eye.x) / (Math.PI * 2) + 1) * SECTORS) % SECTORS;
    let rim = f.rims.all.get(sector);
    if (rim === undefined) {
      try {
        f.rims.all.set(sector, (rim = edge(dimension, p, eye, sector)));
      } catch {
        rim = null;                                                        // am Rand des Geladenen: beim nächsten Mal noch einmal
      }
    }
    f.perch = !!rim;
    if (rim && free(dimension, rim, goal)) return { from: rim };
  }
  return sees(entity, target) ? {} : undefined;
}

/** Steht einer der Seinen in der Schusslinie? `from`: Von dort schießt er (sonst vom Auge). */
export function friendInLine(f, target, from) {
  const a = from ?? eyes(f.entity), b = middle(target), d = { x: b.x - a.x, y: b.y - a.y, z: b.z - a.z }, far = Math.hypot(d.x, d.y, d.z) || 1;
  for (const seen of scene(f.entity.dimension, a)) {
    if (seen.id === f.id || seen.id === target.id || seen.id === f.mount?.id || !seen.e.isValid || !allied(f.side, seen.side)) continue;
    const p = seen.e.location, w = { x: p.x - a.x, y: p.y + seen.kind.tall / 2 - a.y, z: p.z - a.z }, along = (w.x * d.x + w.y * d.y + w.z * d.z) / far;
    if (along < 0.5 || along > far) continue;
    if (Math.hypot(w.x - d.x / far * along, w.z - d.z / far * along) < seen.kind.wide / 2 + 0.45 && Math.abs(w.y - d.y / far * along) < seen.kind.tall / 2 + 0.4) return true;
  }
  return false;
}

/** Ein Hieb mit dem, was er in der Hand hat. `factor`: Faktor auf seinen Angriff, `plus`: fester Zuschlag, `keen(schaden)`: was seine Waffe daraus macht. */
export function blow(f, target, { factor = 1, plus = 0, clip = f.swing ?? "slash", keen = amount => amount } = {}) {
  const amount = keen((stats(f).attack + (f.brave > system.currentTick ? 3 : 0) + plus) * factor);
  turnTo(f, target.location, 180);
  gesture(f.entity, clip);
  sound(f.entity.dimension, "game.player.attack.strong", f.entity.location, { volume: 0.7, pitch: 0.9 + Math.random() * 0.2 });
  return hurt(target, amount, f.entity);
}

/** Bewegungen, die alle Kämpfer teilen (rp/animations/krieg.animation.json). */
export function gesture(entity, clip, blend = 0.1) {
  try {
    entity.playAnimation(`animation.kaw.war.${clip}`, { blendOutTime: blend, controller: "kaw_war" });
  } catch {
    // niemand in der Nähe
  }
}

/**
 * Gibt ihm etwas in die Hand ("main" oder "off"; ohne Gegenstand: leer). Wesen haben in Bedrock keine Ausrüstung, die ein Script setzen könnte, darum per
 * Befehl. Gibt es den Gegenstand nicht (ein anderes Thema fehlt noch), bleibt die Hand leer – der Kämpfer selbst ist deshalb nicht verloren.
 */
export function arm(entity, side, id = "air") {
  try {
    entity.runCommand(`replaceitem entity @s slot.weapon.${side}hand 0 ${id}`);
    return true;
  } catch (error) {
    if (entity.isValid) report(`Ausrüstung ${id}`, error);
    return false;
  }
}
/** Was die Hände tun: 0 nichts, 1 Schild erhoben, 2 Bogen gespannt, 3 Armbrust spannen, 4 Armbrust im Anschlag, 5 Lanze eingelegt, 6 ergibt sich, 7 gefesselt, 8 arbeitet (rp/animations/krieg). */
export function hands(f, n) {
  if (f.hands === n || f.man || f.brain) return;                             // (die Krieger und Herrscher der Reiche haben ihre eigenen Bewegungen: war/reich)
  f.hands = n;
  f.entity.setProperty("kingdomsatwar:hands", n);
}
/** 0 steht, 1 liegt, 2 sitzt, 3 steht an einem Belagerungsgerät. */
export function rest(f, n) {
  if (f.resting === n || f.man || f.brain) return;
  f.resting = n;
  f.entity.setProperty("kingdomsatwar:rest", n);
}

// ------------------------------------------------------------------------------------------------ Geschosse
/** Geschosse in der Luft: Kennung -> { amount, by (Kämpfer), way (Richtung), fire (Sekunden Brand), punch (Rückstoß), pierce (durch so viele dringt es hindurch),
 *  struck (es hat getroffen), due (es traf in ein offenes Fenster und wird gleich nachgerechnet) } */
const shots = new Map();
/**
 * Schießt wie `Projectile.shoot` in Java: auf das Ziel, etwas höher (`rise` je Block Entfernung oder `fall` für den Ausgleich des Flugs),
 * mit `speed` Blöcken je Tick und `spread` Streuung. `amount`: Schaden des Treffers. Von einer Mauer herab stimmt Javas Faustregel nicht (der Pfeil fiele vor
 * dem Ziel zu Boden): Dann wird ausgerechnet, wie weit er unterwegs sinkt. `more`: { fire, punch, pierce }, was es außer dem Schaden noch tut.
 */
export function shoot(f, target, { type = "minecraft:arrow", amount, speed, spread = 1, rise = 0, fall = 0, height = 1 / 3, from, more } = {}) {
  const e = f.entity, eye = eyes(e), start = from ?? { x: eye.x, y: eye.y - 0.1, z: eye.z }, goal = { ...target.location, y: target.location.y + kindOf(target).tall * height };
  const dx = goal.x - start.x, dz = goal.z - start.z, flat = Math.hypot(dx, dz), down = goal.y - start.y;
  let dy = down + flat * rise + fall * (flat / speed) ** 2;
  if (down < -4) {
    for (let i = 0; i < 3; i++) {
      // (beide Zahlen an der nachgerechneten Flugbahn abgeglichen: höchstens ein Zehntelblock daneben)
      const straight = Math.hypot(flat, dy) / speed, ticks = straight * (1 + straight * 0.006);
      dy = down + 0.0215 * ticks * ticks;
    }
  }
  const far = Math.hypot(dx, dy, dz) || 1, way = { x: dx / far, y: dy / far, z: dz / far };
  let arrow;
  try {
    arrow = e.dimension.spawnEntity(type, { x: start.x + way.x * 0.6, y: start.y, z: start.z + way.z * 0.6 });
  } catch {
    return undefined;                                                      // vor ihm endet das geladene Land
  }
  const projectile = arrow.getComponent("minecraft:projectile");
  projectile.owner = e;
  if (more?.fire) arrow.setOnFire(10, true);
  projectile.shoot({ x: way.x * speed, y: way.y * speed, z: way.z * speed }, { uncertainty: spread });
  shots.set(arrow.id, { ...more, amount, by: f, way });
  return arrow;
}
/** Ein Pfeil, der genau so losfliegt (die Truppen der Reiche rechnen seine Bahn selbst aus: reich/trooper.js). */
export function loose(f, from, v, { amount, ...more } = {}) {
  let arrow;
  try {
    arrow = f.entity.dimension.spawnEntity("minecraft:arrow", from);
  } catch {
    return undefined;                                                      // vor ihm endet das geladene Land
  }
  const projectile = arrow.getComponent("minecraft:projectile"), far = Math.hypot(v.x, v.y, v.z) || 1;
  projectile.owner = f.entity;
  projectile.shoot(v, { uncertainty: 0 });
  shots.set(arrow.id, { ...more, amount, by: f, way: { x: v.x / far, y: v.y / far, z: v.z / far } });
  return arrow;
}
/** Was ein Geschoss außer seinem Schaden noch tut: Es brennt, es stößt zurück – und es dringt durch den Getroffenen in die, die in derselben Linie hinter ihm stehen
 *  (gerechnet, nicht mit einem neuen Geschoss geschossen: So trifft es auch den, der dicht dahinter steht). */
function follow(target, shot) {
  const { amount, way, by, fire, punch, pierce } = shot, sting = e => {
    if (fire) e.setOnFire(fire, true);
    if (punch) push(e, { x: e.location.x - way.x, y: e.location.y, z: e.location.z - way.z }, 0.6 * punch, 0.1);
  };
  if (!target.isValid) return;
  sting(target);
  if (!pierce || !by.entity.isValid) return;
  const behind = target.dimension.getEntitiesFromRay(middle(target), way, { maxDistance: 16 }).sort((a, b) => a.distance - b.distance).map(({ entity }) => entity);
  for (const e of behind.filter(e => e.id !== target.id && alive(e) && !allied(by.side, sideOf(e))).slice(0, pierce)) if (hurt(e, amount, by.entity, "projectile")) sting(e);
}
world.afterEvents.entityRemove.subscribe(({ removedEntityId }) => void (shots.size && system.runTimeout(() => shots.delete(removedEntityId), 5)));
/**
 * Pfeile von Kriegern und Monstern sind bald wieder fort, wenn sie im Boden stecken: Aufheben kann sie auch in Java niemand, aber jeder ist ein Wesen. Das
 * Spiel lässt sie eine Minute liegen – vor einer Burg wären das über zweihundert zugleich, mehr als alle Kämpfer zusammen. Die Pfeile von Spielern bleiben.
 */
const LITTER = { most: 32, ticks: 160 }, litter = [];
const sweepUp = arrow => {
  if (arrow?.isValid) arrow.remove();
};
world.afterEvents.projectileHitBlock.subscribe(guard("Verschossene Pfeile", ({ projectile, source }) => {
  if (!projectile?.isValid || projectile.typeId !== "minecraft:arrow") return;
  if (source?.isValid ? source.typeId === "minecraft:player" : !shots.has(projectile.id)) return;
  litter.push(projectile);
  while (litter.length > LITTER.most) sweepUp(litter.shift());
  later(LITTER.ticks, () => {
    const i = litter.indexOf(projectile);
    if (i < 0) return;
    litter.splice(i, 1);
    sweepUp(projectile);
  }, "Verschossene Pfeile");
}));
/** Was ein Geschoss dieses Themas an Schaden trägt. */
export const shotOf = projectile => (projectile ? shots.get(projectile.id) : undefined);

onDamage("Geschosse des Heers", 4, hit => {
  const shot = shotOf(hit.projectile);
  if (!shot) return;
  if (hit.target.id === shot.by.id || allied(shot.by.side, sideOf(hit.target))) return void (hit.cancel = true);
  // (Kurz nach einem anderen Treffer nähme das Spiel ihn nicht richtig an, das holt gleich der nächste Absatz nach. Und ein Pfeil, der schon zählte, prallt nur noch herum)
  const fresh = hit.over === undefined;
  if (fresh && (shot.struck || shut(hit.target, hit.attacker, hit.now, true))) {
    shot.due = !shot.struck;
    return void (hit.cancel = true);
  }
  shot.struck = true;
  gauge(hit, hit.target.typeId === "minecraft:player" ? difficulty(shot.amount) : shot.amount);      // (bei Hieben rechnet das Spiel die Schwierigkeit selbst dazu)
  if (fresh && (shot.fire || shot.punch || shot.pierce)) soon(() => follow(hit.target, shot), "Geschosse des Heers");
});
/** Im Trefferfenster eines anderen zählt ein Geschoss mit seinem Überschuss, am Drachen ganz (core/combat.js). */
world.afterEvents.projectileHitEntity.subscribe(guard("Geschosse des Heers", event => {
  const { projectile } = event, shot = projectile?.isValid ? shotOf(projectile) : undefined, target = event.getEntityHit()?.entity;
  // (das Spiel meldet es erst einen Tick später: Da kann das Fenster schon wieder zu sein)
  if (!shot || shot.struck || !alive(target) || !shot.due && !shut(target, undefined, system.currentTick - 1, true)) return;
  if (!pierce(target, shot.amount, shot.by.entity.isValid ? shot.by.entity : undefined, "projectile", projectile)) return;
  follow(target, shot);
  sweepUp(projectile);
}));
