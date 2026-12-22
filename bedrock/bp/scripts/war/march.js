// Laufen im Feld: Wer jemandem nachsetzt oder in Reih und Glied geht, läuft geradeaus, solange der Weg frei ist – das kostet fast nichts. Steht etwas im
// Weg (Mauer, Tür, Graben), übernimmt die Wegsuche aus core/walk.js, bis es wieder geradeaus geht.
//
//   go(kämpfer, ort, { speed, reach, up, face })   immer wieder rufen; "there" (da), "going" (unterwegs) oder "stuck" (kein Weg)
//   halt(kämpfer)                                  stehen bleiben
//   turnTo(kämpfer, ort)                           sich zu etwas hindrehen
//
// `kämpfer` ist { entity, mount } – sitzt er auf einem Ross, läuft das Ross.
import { system } from "@minecraft/server";
import { stopWalk, walkTo } from "../core/walk.js";
import { report } from "../core/time.js";

const moving = new Set();
/** Zählwerk für Proben. */
export const steps = { direct: 0, path: 0, stuck: 0 };

export const bodyOf = f => (f.mount?.isValid ? f.mount : f.entity);

/** Ist der Weg geradeaus frei? Keine Wand auf Brusthöhe und fester Boden auf den nächsten Schritten. */
function clear(body, to, flat) {
  const { dimension, location: p } = body, dx = (to.x - p.x) / flat, dz = (to.z - p.z) / flat, far = Math.min(flat, 7), wide = body.typeId.endsWith("horse") ? 0.55 : 0.28;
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

export function go(f, to, { speed = 0.2, reach = 1, up = 2.5, face } = {}) {
  const body = bodyOf(f), p = body.location, dx = to.x - p.x, dz = to.z - p.z, flat = Math.hypot(dx, dz), now = system.currentTick;
  if (flat <= reach && Math.abs(to.y - p.y) <= up) {
    halt(f);
    return "there";
  }
  let move = f.move;
  if (!move) f.move = move = { look: 0, slow: 0, best: flat, path: 0 };
  Object.assign(move, { to: { x: to.x, y: to.y, z: to.z }, speed, reach, face, asked: now });
  moving.add(f);
  if (now >= move.look) {
    move.look = now + 8;
    if (move.path < now) {
      // kommt er geradeaus nicht voran, sucht er eine Weile lang einen richtigen Weg
      if (move.last && flat > move.best - 0.25 && flat > reach + 0.6) move.slow++;
      else move.slow = 0;
      move.best = flat;
      if (move.slow >= 3 || Math.abs(to.y - p.y) > 2.2 && flat < 5 || !clear(body, to, flat)) {
        move.path = now + 50;
        move.slow = 0;
      }
    }
  }
  if (move.path >= now) {
    steps.path++;
    const state = walkTo(body, to, { speed, reach: Math.max(0.6, reach), up, jump: false });
    if (state === "there") {
      halt(f);
      return "there";
    }
    if (state === "lost") {
      steps.stuck++;
      move.path = now + 100;
      return "stuck";
    }
  } else if (move.pathed) stopWalk(body);
  move.pathed = move.path >= now;
  return "going";
}

export function halt(f) {
  if (!f.move) return;
  if (f.move.pathed && bodyOf(f).isValid) stopWalk(bodyOf(f));
  f.move = undefined;
  moving.delete(f);
}

/** Dreht einen Körper höchstens `most` Grad weiter in diese Richtung. */
export function turn(body, yaw, most = 30) {
  const now = body.getRotation().y, by = ((yaw - now + 540) % 360 + 360) % 360 - 180;
  if (Math.abs(by) > 3) body.setRotation({ x: 0, y: now + Math.max(-most, Math.min(most, by)) });
}
export const yawOf = (from, to) => Math.atan2(from.x - to.x, to.z - from.z) * 180 / Math.PI;
export const turnTo = (f, at, most = 40) => turn(f.entity, yawOf(f.entity.location, at), most);

function step(f, now) {
  const { move } = f, body = bodyOf(f);
  if (!body.isValid || now - move.asked > 30) return halt(f);
  if (move.pathed || move.path >= now) return undefined;                  // den Rest macht core/walk.js
  if (now < (f.stun ?? 0)) return void (move.last = undefined);           // vom Hieb zurückgeworfen
  const p = body.location, dx = move.to.x - p.x, dz = move.to.z - p.z, flat = Math.hypot(dx, dz);
  if (flat <= move.reach) return void (move.last = p);
  const last = move.last, vx = last ? (p.x - last.x) * 0.546 : 0, vz = last ? (p.z - last.z) * 0.546 : 0, speed = Math.min(move.speed, Math.max(0.05, flat - move.reach + 0.05));
  move.last = p;
  steps.direct++;
  body.applyImpulse({ x: dx / flat * speed - vx, y: 0, z: dz / flat * speed - vz });
  turn(body, move.face ? yawOf(p, move.face) : Math.atan2(-dx, dz) * 180 / Math.PI);
  return undefined;
}

system.runInterval(() => {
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
