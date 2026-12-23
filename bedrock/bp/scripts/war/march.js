// Laufen im Feld: Wer jemandem nachsetzt oder in Reih und Glied geht, läuft geradeaus, solange der Weg frei ist – das kostet fast nichts. Steht etwas im
// Weg (Mauer, Tür, Graben), übernimmt die Wegsuche aus core/walk.js, bis es wieder geradeaus geht – und nur einmal für den ganzen Trupp: Wer dasselbe Ziel hat
// wie ein Kamerad, der den Weg schon gefunden hat, läuft ihm nach.
//
//   go(kämpfer, ziel, { speed, reach, up, face, live })   bei jedem Denken rufen; "there" (da), "going" (unterwegs) oder "stuck" (kein Weg)
//       ziel: ein Ort – oder ein Wesen, dem er nachsetzt (dann läuft er immer dorthin, wo es gerade ist)
//       live: () => ort, wenn sich der Ort zwischendurch verschiebt (der Platz im Gefolge)
//   halt(kämpfer)                                         stehen bleiben
//   turnTo(kämpfer, ort)                                  sich zu etwas hindrehen
//
// `kämpfer` ist { entity, mount } – sitzt er auf einem Ross, läuft das Ross. Kommt er an, denkt er gleich darauf wieder (`next`, siehe fighter.js).
import { system } from "@minecraft/server";
import { stopWalk, walkTo } from "../core/walk.js";
import { report } from "../core/time.js";

const moving = new Set();
/** Zählwerk für Proben. */
export const steps = { direct: 0, path: 0, stuck: 0 };
/** So lange läuft er weiter, ohne dass jemand danach fragt; so oft sieht er nach, was vor ihm liegt; so lange bleibt er mindestens auf einem gesuchten Weg. */
const ASKED = 50, LOOK = 8, PATH = 40;

/** Tempo in Blöcken je Tick zu einem Java-Attribut: Der Schub ist sein Quadrat, am Boden bleiben 54,6 % des Schwungs. */
export const pace = (attribute, factor = 1) => (attribute * factor) ** 2 * 2.2;
export const bodyOf = f => (f.mount?.isValid ? f.mount : f.entity);

/** Ist der Weg geradeaus frei? Keine Wand auf Brusthöhe und fester Boden auf den nächsten Schritten. */
function clear(body, p, to, flat, wide) {
  const { dimension } = body, dx = (to.x - p.x) / flat, dz = (to.z - p.z) / flat, far = Math.min(flat, 4.5);
  try {
    for (const side of [-wide, wide]) {
      const from = { x: p.x - dz * side, y: p.y + 1.25, z: p.z + dx * side };
      if (dimension.getBlockFromRay(from, { x: dx, y: 0, z: dz }, { maxDistance: far, includePassableBlocks: false, includeLiquidBlocks: false })) return false;
    }
    for (const d of [1.3, 2.6]) {
      if (d > flat) break;
      const under = dimension.getBlockBelow({ x: p.x + dx * d, y: p.y + 1.2, z: p.z + dz * d }, { maxSteps: 5, includeLiquidBlocks: true, includePassableBlocks: false });
      if (!under || under.isLiquid || /campfire|magma|cactus|fire$|sweet_berry/.test(under.typeId)) return false;
    }
  } catch {
    return false;                                                         // nicht geladen
  }
  return true;
}
/** Wer den Weg zu einer Gegend gefunden hat: Feld von sechs Blöcken -> { f, t } */
const guides = new Map();
const cell = (dimension, { x, y, z }) => `${dimension.id}|${Math.round(x / 6)}|${Math.round(y / 4)}|${Math.round(z / 6)}`;
/** Der Kamerad, dem er nachlaufen kann – oder nichts: Dann sucht er selbst und führt die anderen. */
function guideFor(f, body, p, goal, now) {
  const key = cell(body.dimension, goal), known = guides.get(key), lead = known?.f;
  if (lead && lead !== f && now - known.t < 40 && now >= (f.move.alone ?? 0) && lead.move?.path && !lead.move.trail) {
    const it = bodyOf(lead), q = it.isValid && it.location, far = q ? Math.hypot(q.x - p.x, q.z - p.z) : 99;
    if (far < 12 && Math.abs(q.y - p.y) < 2.2 && it.dimension.id === body.dimension.id && Math.hypot(goal.x - q.x, goal.z - q.z) < Math.hypot(goal.x - p.x, goal.z - p.z) + 1 && (far < 1.8 || clear(body, p, q, far, f.move.wide))) return lead;
  }
  if (!lead || lead === f || now - known.t >= 40 || !lead.move?.path) guides.set(key, { f, t: now });
  if (guides.size > 60) for (const [k, g] of guides) if (now - g.t > 100) guides.delete(k);
  return undefined;
}
const goalOf = move => (move.trail ? bodyOf(move.trail).location : move.live ? move.live() : move.quarry?.isValid ? move.quarry.location : move.to);

export function go(f, to, { speed = 0.2, reach = 1, up = 2.5, face, live } = {}) {
  const body = bodyOf(f), quarry = to.typeId ? to : undefined, goal = quarry ? quarry.location : to, p = body.location, flat = Math.hypot(goal.x - p.x, goal.z - p.z), now = system.currentTick;
  if (flat <= reach && Math.abs(goal.y - p.y) <= up) {
    halt(f);
    return "there";
  }
  const move = f.move ??= { look: now + (f.id ? f.id.length % 3 : 0), slow: 0, best: flat, path: 0, aside: 0, side: 0, wide: body.typeId.endsWith("horse") ? 0.55 : 0.28 };
  Object.assign(move, { to: goal, quarry, live, speed, reach, up, face, asked: now });
  moving.add(f);
  if (!move.path) return "going";
  // auf dem gesuchten Weg: Ist es geradeaus wieder frei, geht er lieber so weiter
  if (now >= move.path && now >= move.look) {
    move.look = now + 20;
    if (Math.abs(goal.y - p.y) < 2.2 && clear(body, p, goal, flat, move.wide)) {
      stopWalk(body);
      Object.assign(move, { path: 0, aim: undefined, best: flat, look: now + LOOK });
      return "going";
    }
  }
  const guide = guideFor(f, body, p, goal, now);
  if (guide) {
    if (!move.trail) stopWalk(body);
    if (move.trail !== guide) Object.assign(move, { trail: guide, last: undefined, slow: 0, look: now + LOOK });
    return "going";
  }
  move.trail = undefined;
  // ein Ziel, das sich bewegt, wird nur ab und zu neu gesucht – das ist teuer
  if (!move.aim || now >= move.again && Math.hypot(move.aim.x - goal.x, move.aim.z - goal.z) > Math.max(1.2, flat * 0.2)) {
    move.aim = { x: goal.x, y: goal.y, z: goal.z };
    move.again = now + 30;
  }
  steps.path++;
  const state = walkTo(body, move.aim, { speed, reach: Math.max(0.6, reach), up, jump: false, limit: 1200 });
  if (state === "there") {
    if (Math.hypot(move.aim.x - goal.x, move.aim.z - goal.z) < 1) {
      halt(f);
      return "there";
    }
    move.aim = undefined;
  }
  if (state !== "lost") return "going";
  steps.stuck++;
  return "stuck";
}

export function halt(f) {
  if (!f.move) return;
  if (f.move.path && bodyOf(f).isValid) stopWalk(bodyOf(f));
  f.move = undefined;
  moving.delete(f);
}

/** Dreht einen Körper höchstens `most` Grad weiter in diese Richtung. */
export function turn(body, yaw, most = 30) {
  const now = body.getRotation().y, by = ((yaw - now + 540) % 360 + 360) % 360 - 180;
  if (Math.abs(by) > 3) body.setRotation({ x: 0, y: now + Math.max(-most, Math.min(most, by)) });
}
export const yawOf = (from, to) => Math.atan2(from.x - to.x, to.z - from.z) * 180 / Math.PI;
export const turnTo = (f, at, most = 60) => turn(f.entity, yawOf(f.entity.location, at), most);

function step(f, now) {
  const { move } = f, body = bodyOf(f);
  if (!body.isValid || now - move.asked > ASKED) return halt(f);
  if (move.trail && !(bodyOf(move.trail).isValid && move.trail.move)) Object.assign(move, { trail: undefined, path: 0, look: now });
  if (move.path && !move.trail) return undefined;                         // den Rest macht core/walk.js
  if (now < (f.stun ?? 0)) return void (move.last = undefined);           // vom Hieb zurückgeworfen
  const p = body.location, to = goalOf(move), dx = to.x - p.x, dz = to.z - p.z, flat = Math.hypot(dx, dz);
  if (move.trail) {
    if (flat < 1.5) return void (move.last = p);                          // dicht hinter ihm: warten, bis er weitergeht
    if (now >= move.look) {
      move.look = now + LOOK;
      if (!clear(body, p, to, flat, move.wide)) return void Object.assign(move, { trail: undefined, alone: now + 60, last: undefined });
    }
  } else if (flat <= move.reach) {
    move.last = p;
    if (Math.abs(to.y - p.y) > move.up) {                                 // genau darüber oder darunter
      Object.assign(move, { path: now + PATH, last: undefined });
      f.next = Math.min(f.next ?? now, now + 1);
    } else if (!move.told) {
      move.told = true;
      f.next = Math.min(f.next ?? now, now + 1);                          // angekommen: gleich weiterdenken
    }
    return undefined;
  }
  move.told = false;
  if (now >= move.look && !move.trail) {
    move.look = now + LOOK;
    // Mauer, Graben oder ein Ziel weit darüber: Dann hilft nur ein richtiger Weg. Steht ihm nur jemand im Weg (im Gedränge), geht er seitlich vorbei
    if (move.last && flat > move.best - 0.25 && flat > move.reach + 0.6 && !move.live) move.slow++;
    else move.slow = 0;
    move.best = flat;
    if (move.slow === 2 || move.slow === 5) {
      move.aside = now + 14;
      move.side = Math.random() < 0.5 ? 1.1 : -1.1;
    }
    if (move.slow >= (move.quarry ? 10 : 4) || Math.abs(to.y - p.y) > 2.2 && flat < 5 || !clear(body, p, to, flat, move.wide)) {
      move.path = now + PATH;
      move.slow = 0;
      move.last = undefined;
      f.next = Math.min(f.next ?? now, now + 1);
      return undefined;
    }
  }
  const last = move.last, vx = last ? (p.x - last.x) * 0.546 : 0, vz = last ? (p.z - last.z) * 0.546 : 0, speed = Math.min(move.speed, Math.max(0.05, flat - move.reach + 0.05));
  move.last = p;
  steps.direct++;
  let ux = dx / flat, uz = dz / flat;
  if (now < move.aside) {
    const c = Math.cos(move.side), s = Math.sin(move.side), x = ux;
    ux = x * c - uz * s;
    uz = x * s + uz * c;
  }
  body.applyImpulse({ x: ux * speed - vx, y: 0, z: uz * speed - vz });
  // drehen nur, wenn es nötig ist
  const face = move.face?.typeId ? move.face.isValid && move.face.location : move.face, yaw = face ? yawOf(p, face) : Math.atan2(-dx, dz) * 180 / Math.PI;
  move.yaw ??= body.getRotation().y;
  const by = ((yaw - move.yaw + 540) % 360 + 360) % 360 - 180;
  if (Math.abs(by) < 5) return undefined;
  move.yaw += Math.max(-30, Math.min(30, by));
  body.setRotation({ x: 0, y: move.yaw });
  return undefined;
}

system.runInterval(() => {
  if (!moving.size) return;
  const now = system.currentTick;
  for (const f of moving) {
    try {
      step(f, now);
    } catch (error) {
      moving.delete(f);
      f.move = undefined;
      if (bodyOf(f).isValid) report("Marsch", error);
    }
  }
}, 1);

/** Setzt jemanden (samt Ross) an einen anderen Ort. */
export function place(f, at, dimension) {
  const body = bodyOf(f);
  halt(f);
  stopWalk(body);
  try {
    body.teleport(at, dimension ? { dimension } : undefined);
    return true;
  } catch {
    return false;                                                         // nicht geladen
  }
}
