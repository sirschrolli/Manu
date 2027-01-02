// Laufen im Feld: Wer jemandem nachsetzt oder in Reih und Glied geht, läuft geradeaus, solange der Weg frei ist – das kostet fast nichts. Steht etwas im
// Weg (Mauer, Tür, Graben), übernimmt die Wegsuche aus core/walk.js, bis es wieder geradeaus geht – und nur einmal für den ganzen Trupp: Wer dasselbe Ziel hat
// wie ein Kamerad, der den Weg schon gefunden hat, läuft ihm nach.
//
//   go(kämpfer, ziel, { speed, reach, up, face, live, tracks })   bei jedem Denken rufen; "there" (da), "going" (unterwegs) oder "stuck" (kein Weg)
//       ziel: ein Ort – oder ein Wesen, dem er nachsetzt (dann läuft er immer dorthin, wo es gerade ist)
//       live: () => ort, wenn sich der Ort zwischendurch verschiebt (der Platz im Gefolge)
//       tracks: die Spur dessen, dem er folgt ({ marks: [{ x, y, z, wet, n }], n }, siehe army/follow.js): Geht es nicht geradeaus, läuft er in ihr
//   halt(kämpfer)                                         stehen bleiben
//   turnTo(kämpfer, ort)                                  sich zu etwas hindrehen
//
// `kämpfer` ist { entity, mount } – sitzt er auf einem Ross, läuft das Ross. Kommt er an, denkt er gleich darauf wieder (`next`, siehe fighter.js).
import { system } from "@minecraft/server";
import { struck } from "../core/ray.js";
import { stopWalk, walkTo } from "../core/walk.js";
import { later, report } from "../core/time.js";
import { footing, isFirm, isNatural, isSoft } from "../world/ground.js";

const moving = new Set();
/** Zählwerk für Proben. */
export const steps = { direct: 0, path: 0, stuck: 0, aside: 0, track: 0 };
/** Nur für Proben: `path(kämpfer, warum)` erfährt, wer sich einen Weg sucht, `lost(kämpfer)`, wer keinen findet. */
export const trace = {};
/** So lange läuft er weiter, ohne dass jemand danach fragt; so oft sieht er nach, was vor ihm liegt; so lange bleibt er mindestens auf einem gesuchten Weg. */
const ASKED = 50, LOOK = 8, PATH = 40;

/** Tempo in Blöcken je Tick zu einem Java-Attribut: Der Schub ist sein Quadrat, am Boden bleiben 54,6 % des Schwungs. */
export const pace = (attribute, factor = 1) => (attribute * factor) ** 2 * 2.2;
export const bodyOf = f => (f.mount?.isValid ? f.mount : f.entity);

const HARM = /campfire|magma|cactus|fire$|sweet_berry/, FENCE = /fence|_wall$|bars$|pane$|_gate$/;
/** Ein Hang: Stufe für Stufe einen Block hinauf (oder ein paar hinab), überall mit Platz für den Kopf. `side`: so weit neben der Mitte. */
function uphill(dimension, p, dx, dz, far, side, wet) {
  const x0 = p.x - dz * side, z0 = p.z + dx * side;
  let y = Math.floor(p.y + 0.05), lastX = Math.floor(x0), lastZ = Math.floor(z0);
  for (let s = 0.5; s <= far; s += 0.5) {
    const x = Math.floor(x0 + dx * s), z = Math.floor(z0 + dz * s);
    if (x === lastX && z === lastZ) continue;
    lastX = x;
    lastZ = z;
    const under = footing(dimension, { x: x + 0.5, y: y + 1.2, z: z + 0.5 }, 5);
    if (!under || HARM.test(under.typeId) || under.isLiquid && !wet) return false;
    const top = under.isLiquid ? under.y : under.y + 1;
    if (top > y + 1 || top === y + 1 && (FENCE.test(under.typeId) || isFirm(dimension.getBlock({ x, y: y + 2, z })))) return false;
    y = top;
  }
  return true;
}
/** Was `clear` zuletzt im Weg fand: etwas Gebautes (eine Mauer, ein Haus)? */
let built = false;
/**
 * Ist der Weg geradeaus frei? Keine Wand auf Brusthöhe und fester Boden auf den nächsten Schritten – oder ein Hang, den er hinaufkommt. `far`: so weit wird geprüft,
 * `view`: so weit darf auch nichts Gebautes im Weg stehen (sonst liefe er auf der falschen Seite einer Mauer neben seinem Herrn her), `wet`: Er darf schwimmen.
 */
function clear(body, p, to, flat, wide, { far = 4.5, view = far, wet = false } = {}) {
  built = false;
  const { dimension } = body, dx = (to.x - p.x) / flat, dz = (to.z - p.z) / flat, reach = Math.min(flat, far), sight = Math.min(flat, view);
  try {
    for (const side of [-wide, wide]) {
      const hit = struck(dimension, { x: p.x - dz * side, y: p.y + 1.25, z: p.z + dx * side }, { x: dx, y: 0, z: dz }, sight);
      if (!hit) continue;
      const { typeId } = hit.block;
      built = !isNatural(typeId) && !isSoft(typeId);
      // (Wurzeln, umgestürzte Stämme und Laub zählen wie Gelände, Bambus nicht: Auf dem steht keiner)
      if (hit.far <= reach) return !built && isFirm(hit.block) && uphill(dimension, p, dx, dz, reach, -wide, wet) && uphill(dimension, p, dx, dz, reach, wide, wet);
      if (built) return false;
    }
    for (const d of [1.3, 2.6]) {
      if (d > flat) break;
      const under = footing(dimension, { x: p.x + dx * d, y: p.y + 1.2, z: p.z + dz * d }, 5);
      if (!under || under.isLiquid && !wet || HARM.test(under.typeId)) return false;
    }
  } catch {
    return false;                                                         // nicht geladen
  }
  return true;
}
/** Steht nur etwas Schmales im Weg (ein Baum, ein Fels, eine Hausecke), geht er seitlich daran vorbei, statt gleich einen Weg zu suchen. Höchstens viermal nacheinander. */
function dodge(move, body, p, dx, dz, flat, now) {
  if ((move.felt ?? 0) > 3) return false;
  const first = move.side < 0 ? -1 : 1, ux = dx / flat, uz = dz / flat;
  for (const a of [0.45, -0.45, 0.9, -0.9]) {
    const side = a * first, c = Math.cos(side), s = Math.sin(side);
    if (!clear(body, p, { x: p.x + (ux * c - uz * s) * 3.2, z: p.z + (ux * s + uz * c) * 3.2 }, 3.2, move.wide)) continue;
    Object.assign(move, { side, aside: now + LOOK, felt: (move.felt ?? 0) + 1 });
    steps.aside++;
    return true;
  }
  return false;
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
// ------------------------------------------------------------------------------------------------ In der Spur
/** Wo der gegangen ist, dem er folgt, kommt auch er durch: der jüngste Abdruck, zu dem er geradewegs hinkommt. (Die allerjüngsten liegen oft schon hinter der nächsten
 *  Ecke; ein verstellter kostet nur einen Strahl.) */
function pickUp(body, p, tracks, wide) {
  const { marks } = tracks;
  for (let i = marks.length - 1, tries = 10; i >= 0 && tries; i--) {
    const mark = marks[i], far = Math.hypot(mark.x - p.x, mark.z - p.z);
    if (far > 8 || Math.abs(mark.y - p.y) > (mark.wet ? 4 : 2.2)) continue;
    if (far < 0.8 || clear(body, p, mark, far, wide, { far, wet: true })) return mark;
    tries--;
  }
  return undefined;
}
/** Der Abdruck, der ihm am nächsten liegt (höchstens zwölf Blöcke fort): Dorthin sucht er sich notfalls einen Weg, das ist viel kürzer als bis zum Herrn. */
function nearestMark(p, tracks) {
  let best, least = 12;
  for (const mark of tracks.marks) {
    const far = Math.hypot(mark.x - p.x, (mark.y - p.y) * 2, mark.z - p.z);
    if (far <= least) [best, least] = [mark, far];
  }
  return best;
}
/** Er nimmt die Spur auf. Falsch: Er findet keine, oder er steckt auch in ihr fest. */
function track(move, body, p, now) {
  const { tracks } = move;
  if (!tracks?.marks.length || now < (move.lost ?? 0)) return false;
  const mark = pickUp(body, p, tracks, move.wide);
  if (!mark) return false;
  // Am Ende der Spur steht der Herr: Näher heran geht es nicht (sein Platz liegt in einer Wand, in einem Baum, über dem Abgrund) – dort wartet er
  if (mark.n === tracks.n - 1 && Math.hypot(mark.x - p.x, mark.z - p.z) < 2.6) Object.assign(move, { rest: tracks.n, mark: undefined });
  else Object.assign(move, { mark, strayed: 0, closer: 99, aside: 0, tight: false });
  move.last = undefined;
  steps.track++;
  return true;
}
const passed = (move, p, mark) => Math.hypot(mark.x - p.x, mark.z - p.z) < (move.tight ? 0.3 : 0.8) && (mark.wet || mark.y - p.y < 1.3 && p.y - mark.y < 3.2);
/** Der nächste Punkt der Spur – oder nichts: Er ist an ihrem Ende. */
function nextMark(move, p) {
  const { marks } = move.tracks, first = marks[0]?.n ?? 0;
  let { mark } = move;
  while (mark && passed(move, p, mark)) {
    mark = marks[mark.n + 1 - first];
    move.closer = 99;
  }
  return (move.mark = mark);
}
/** Alle paar Ticks: Kommt er in der Spur voran? In einer schmalen Lücke tritt er erst genau in den letzten Abdruck, sonst bliebe er mit der Schulter an der Ecke hängen. */
function keeps(move, body, p) {
  const { mark, tracks } = move, left = Math.hypot(mark.x - p.x, mark.z - p.z);
  move.strayed = left > move.closer - 0.4 ? move.strayed + 1 : 0;
  move.closer = left;
  if (move.strayed > 3) return false;
  if (left < 0.8 || clear(body, p, mark, left, move.wide, { far: left, wet: true })) {
    if (left >= 0.8) move.tight = false;
    return true;
  }
  const before = tracks.marks[mark.n - 1 - (tracks.marks[0]?.n ?? 0)];
  if (move.tight || !before || Math.hypot(before.x - p.x, before.z - p.z) > 2.5) return false;
  Object.assign(move, { mark: before, tight: true, closer: 99 });
  return true;
}

/** Wer einer Spur folgen kann, geht nur geradeaus, wo er freie Sicht hat. */
const viewOf = move => (move.tracks ? 12 : 4.5);
const goalOf = move => (move.trail ? bodyOf(move.trail).location : move.live ? move.live() : move.quarry?.isValid ? move.quarry.location : move.to);

export function go(f, to, { speed = 0.2, reach = 1, up = 2.5, face, live, tracks } = {}) {
  const body = bodyOf(f), quarry = to.typeId ? to : undefined, goal = quarry ? quarry.location : to, p = body.location, flat = Math.hypot(goal.x - p.x, goal.z - p.z), now = system.currentTick;
  if (flat <= reach && Math.abs(goal.y - p.y) <= up) {
    halt(f);
    return "there";
  }
  const move = f.move ??= { look: now + (f.id ? f.id.length % 3 : 0), slow: 0, best: flat, path: 0, aside: 0, side: 0, wide: body.typeId.endsWith("horse") ? 0.55 : 0.28 };
  Object.assign(move, { to: goal, quarry, live, speed, reach, up, face, tracks, asked: now });
  moving.add(f);
  if (!move.path) return move.rest === undefined ? "going" : "there";
  // auf dem gesuchten Weg: Ist es geradeaus wieder frei oder trifft er auf die Spur, geht er lieber so weiter
  if (now >= move.path && now >= move.look) {
    move.look = now + 20;
    if (Math.abs(goal.y - p.y) < 2.2 && clear(body, p, goal, flat, move.wide, { view: viewOf(move) }) || track(move, body, p, now)) {
      stopWalk(body);
      Object.assign(move, { path: 0, aim: undefined, trail: undefined, best: flat, look: now + LOOK });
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
  if (!move.aim || !move.aim.mark && now >= move.again && Math.hypot(move.aim.x - goal.x, move.aim.z - goal.z) > Math.max(1.2, flat * 0.2)) {
    const mark = tracks && flat > 5 && now >= (move.vain ?? 0) ? nearestMark(p, tracks) : undefined, { x, y, z } = mark ?? goal;
    move.aim = { x, y, z, mark: !!mark };
    move.again = now + 30;
    trace.path?.(f, mark ? "Spur" : "Ziel");
  }
  steps.path++;
  const state = walkTo(body, move.aim, { speed, reach: Math.max(0.6, reach), up, jump: false, limit: move.aim.mark ? 400 : 1200 });
  if (state === "there") {
    if (!move.aim.mark && Math.hypot(move.aim.x - goal.x, move.aim.z - goal.z) < 1) {
      halt(f);
      return "there";
    }
    if (move.aim.mark) {                                                  // wieder in der Spur
      stopWalk(body);
      move.lost = 0;
      if (track(move, body, p, now)) move.path = 0;
      else move.vain = now + 200;
    }
    move.aim = undefined;
  }
  if (state !== "lost") return "going";
  trace.lost?.(f, move.aim);
  if (move.aim.mark) {                                                    // zur Spur kommt er nicht: dann eben zum Herrn
    stopWalk(body);
    Object.assign(move, { vain: now + 200, aim: undefined });
    return "going";
  }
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
  const p = body.location;
  let to = goalOf(move);
  if (move.rest !== undefined) {                                          // am Ende der Spur, bis der Herr weitergeht
    if (move.rest === move.tracks?.n && now < move.look + 40) return void (move.last = undefined);
    Object.assign(move, { rest: undefined, look: now });
  }
  if (move.mark) {
    const mark = move.tracks && nextMark(move, p);
    if (!mark) Object.assign(move, { mark: undefined, look: now });       // am Ende: Geht es von hier geradeaus zu seinem Platz?
    else if (now >= move.look) {
      move.look = now + LOOK;
      const off = Math.hypot(to.x - p.x, to.z - p.z);
      if (off < 9 && Math.abs(to.y - p.y) < 2.2 && clear(body, p, to, off, move.wide, { far: off })) move.mark = undefined;                 // sein Platz liegt frei vor ihm
      else if (!keeps(move, body, p)) {                                   // eine Tür fiel zu, jemand hat gebaut: Dann sucht er selbst
        Object.assign(move, { mark: undefined, last: undefined, lost: now + 100, vain: now + 200, path: now + PATH });
        f.next = Math.min(f.next ?? now, now + 1);
        return undefined;
      }
    }
    if (move.mark) to = move.mark;
  }
  const dx = to.x - p.x, dz = to.z - p.z, flat = Math.hypot(dx, dz) || 0.01;
  if (move.trail) {
    if (flat < 1.5) return void (move.last = p);                          // dicht hinter ihm: warten, bis er weitergeht
    if (now >= move.look) {
      move.look = now + LOOK;
      if (!clear(body, p, to, flat, move.wide)) return void Object.assign(move, { trail: undefined, alone: now + 60, last: undefined });
    }
  } else if (!move.mark && flat <= move.reach) {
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
  if (now >= move.look && !move.trail && !move.mark) {
    move.look = now + LOOK;
    // Mauer, Graben oder ein Ziel weit darüber: Dann hilft nur ein richtiger Weg. Steht ihm nur jemand im Weg (im Gedränge), geht er seitlich vorbei
    if (move.last && flat > move.best - 0.25 && flat > move.reach + 0.6 && !move.live) move.slow++;
    else move.slow = 0;
    move.best = flat;
    if (move.slow === 2 || move.slow === 5) {
      move.aside = now + 14;
      move.side = Math.random() < 0.5 ? 1.1 : -1.1;
    }
    // (sein Platz im Gefolge wandert mit: Da zählt, ob er selbst vom Fleck kommt)
    if (move.live) {
      move.held = move.seen && flat > 2 && Math.hypot(p.x - move.seen.x, p.z - move.seen.z) < 0.25 ? (move.held ?? 0) + 1 : 0;
      move.seen = p;
    }
    const steep = Math.abs(to.y - p.y) > 2.2 && flat < 5, held = move.slow >= (move.quarry ? 10 : 4) || move.held > 3, open = !steep && !held && clear(body, p, to, flat, move.wide, { view: viewOf(move) });
    if (open) move.felt = 0;
    // (an einer Mauer entlangzutasten hilft nicht, wenn der Herr durch das Tor ging: dann lieber gleich in seine Spur)
    else if (steep || held || built && move.tracks || !dodge(move, body, p, dx, dz, flat, now)) {
      move.held = 0;
      if (track(move, body, p, now)) return undefined;
      move.path = now + PATH;
      move.slow = 0;
      move.last = undefined;
      f.next = Math.min(f.next ?? now, now + 1);
      return undefined;
    }
  }
  const last = move.last, vx = last ? (p.x - last.x) * 0.546 : 0, vz = last ? (p.z - last.z) * 0.546 : 0, speed = move.mark ? move.speed : Math.min(move.speed, Math.max(0.05, flat - move.reach + 0.05));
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
  const body = bodyOf(f), { mount } = f;
  halt(f);
  stopWalk(body);
  try {
    if (dimension && mount?.isValid && mount.dimension.id !== dimension.id) {
      // Mit jemandem im Sattel lässt das Spiel ein Ross nicht in eine andere Welt (es bleibt einfach stehen, auch noch in dem Tick, in dem er absteigt): Er steigt ab, gleich danach reisen
      // beide, und drüben sitzt er wieder auf (army/steed.js: tend)
      const { entity } = f;
      mount.getComponent("minecraft:rideable")?.ejectRider(entity);
      f.mount = undefined;
      later(2, () => [mount, entity].forEach(who => who.isValid && who.teleport(at, { dimension })), "Reiter in eine andere Welt");
      return true;
    }
    body.teleport(at, dimension ? { dimension } : undefined);
    return true;
  } catch {
    return false;                                                         // nicht geladen
  }
}
