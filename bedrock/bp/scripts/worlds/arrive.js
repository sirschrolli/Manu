// Ankommen in den eigenen Welten: einen sicheren Platz suchen, das Land dort fertigmachen, den Reisenden hinbringen – und wer ins Nichts stürzt, den
// spuckt die Welt verwundet wieder aus.
//
//   await travel(player, "shadow", player.location);         // zum nächsten sicheren Platz bei diesen Koordinaten
//   const spot = await landing(realm, x, z, { radius: 4 });  // { x, y, z } auf ebenem, trockenem Grund, neun Blöcke breit (y: wo die Füße stehen)
import { system, world } from "@minecraft/server";
import { alive, effect, hurt } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { soundTo } from "../core/fx.js";
import { actionbar, t } from "../core/text.js";
import { every, guard } from "../core/time.js";
import { withLoaded } from "../world/load.js";
import { hurry, work } from "../world/pace.js";
import { block, COLUMNS, NONE, SIDE } from "./piece.js";
import { realmOf } from "./realms.js";
import { ensure, pieceNow, pieceOf, settled } from "./settle.js";

// ------------------------------------------------------------------------------------------------------------ Ein sicherer Platz
/** Der beste Platz in einer Scholle: ringsum eben, trocken, möglichst nah. Kosten = Abstand, dazu ein Aufschlag für Inseln hoch oben oder tief unten. */
function* search(realm, piece, x, z, radius) {
  const reach = [[-radius, -radius], [radius, -radius], [-radius, radius], [radius, radius], [0, radius], [radius, 0], [-radius, 0], [0, -radius]];
  let best;
  for (const [k, { top }] of piece.layers.entries()) {
    for (let i = 0; i < COLUMNS; i += (i & 63) === 62 ? 66 : 2) {
      if ((i & 511) === 0) yield;
      const a = i >> 6, b = i & 63, h = top[i];
      if (h === NONE || a < radius || b < radius || a > 63 - radius || b > 63 - radius || (realm.sea !== undefined && h <= Math.max(realm.sea, 40))) continue;
      const cost = Math.hypot(piece.X + a - x, piece.Z + b - z) + (realm.home === undefined ? k * 300 : Math.abs(h - realm.home) * 0.6);
      if (best && cost >= best.cost) continue;
      if (reach.every(([p, q]) => Math.abs(top[(a + p) * SIDE + b + q] - h) <= 1)) best = { x: piece.X + a + 0.5, y: h + 1, z: piece.Z + b + 0.5, cost };
    }
  }
  return best;
}

/** Der nächste sichere Platz bei (x, z); ohne einen (mitten im Urmeer) ein Floß genau dort (`raft`). `now`: nur schon gerechnete Schollen. */
export async function landing(realm, x, z, { radius = 2, rings = realm.rings ?? 5, now = false } = {}) {
  const sx = Math.floor(x / SIDE), sz = Math.floor(z / SIDE);
  let best;
  for (let r = 0; r <= rings; r++) {
    // weiter außen kann nichts Näheres mehr liegen
    if (best && best.cost < (r - 1) * SIDE) break;
    for (let i = -r; i <= r; i++) {
      for (let j = -r; j <= r; j++) {
        if (Math.max(Math.abs(i), Math.abs(j)) !== r) continue;
        const piece = now ? pieceNow(realm, sx + i, sz + j) : await pieceOf(realm, sx + i, sz + j);
        const found = piece && await work(search(realm, piece, x, z, radius), "Landeplatz");
        if (found && (!best || found.cost < best.cost)) best = found;
      }
    }
  }
  return best ?? { x: Math.floor(x) + 0.5, y: (realm.sea ?? realm.home ?? 90) + 1, z: Math.floor(z) + 0.5, raft: true };
}

/** Ein Floß (oder in der Leere ein Steg), wo weit und breit kein Grund ist. */
function raft(realm, dimension, { x, y, z }) {
  const plank = block(realm.sea === undefined ? "kingdomsatwar:void_stone_bricks" : "kingdomsatwar:kelpwood_planks");
  for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (Math.abs(a) + Math.abs(b) < 4) dimension.setBlockPermutation({ x: Math.floor(x) + a, y: y - 1, z: Math.floor(z) + b }, plank);
}

// ------------------------------------------------------------------------------------------------------------ Reisen
const dark = (player, hold) => player.camera.fade({ fadeColor: { red: 0.03, green: 0.01, blue: 0.07 }, fadeTime: { fadeInTime: 0.4, holdTime: hold, fadeOutTime: 1 } });
const under = new Set();
/** Ist jemand gerade unterwegs? */
export const travelling = player => under.has(player.id);

/** Verdunkelt den Blick, solange `promise` läuft. */
export async function veiled(player, promise) {
  let over = false;
  const done = promise.finally(() => (over = true));
  for (let i = 0; !over && player.isValid; i++) {
    if (i % 4 === 0) dark(player, 2.6);
    await Promise.race([done.catch(() => undefined), system.waitTicks(10)]);
  }
  return done;
}

/**
 * Bringt `player` in eine eigene Welt, möglichst nah an `at`. `prepare(dimension)` darf dort vorher noch etwas bauen (ein Tor) und gibt den Platz zurück,
 * an dem er stehen soll: { x, y, z, yaw }. Das Gebiet bleibt geladen, bis er steht.
 */
export async function travel(player, name, at = player.location, { prepare, near = 36 } = {}) {
  const realm = realmOf(name), dimension = world.getDimension(realm.id);
  if (under.has(player.id)) return undefined;
  under.add(player.id);
  try {
    let spot;
    await veiled(player, hurry((async () => {
      spot = await landing(realm, at.x, at.z);
      await ensure(realm, spot.x, spot.z, near);
    })()));
    await withLoaded(dimension, { x0: Math.floor(spot.x) - 20, z0: Math.floor(spot.z) - 20, x1: Math.floor(spot.x) + 20, z1: Math.floor(spot.z) + 20 }, async () => {
      if (spot.raft && !prepare) raft(realm, dimension, spot);
      const goal = (await prepare?.(dimension, spot)) ?? spot;
      if (!player.isValid) return;
      player.teleport(goal, { dimension, rotation: { x: 0, y: goal.yaw ?? player.getRotation().y } });
      await system.waitTicks(40);
      spot = goal;
    }, "ankunft");
    return spot;
  } finally {
    under.delete(player.id);
  }
}

// ------------------------------------------------------------------------------------------------------------ Der Sturz ins Nichts
/** Wer den Anker eines Tores kennt, nennt ihn hier: (realm, x, z) => { x, y, z, yaw } oder nichts. */
let anchorAt = () => undefined;
export const anchors = fn => void (anchorAt = fn);
const TEXTS = { void: "message.kingdomsatwar.void.spat_out", abyss: "message.kingdomsatwar.abyss.spat_out" };
const safe = new Map();

/** Die Welt spuckt ihn wieder aus: am nächsten Anker, sonst am letzten festen Grund. Verwundet und geblendet – außer im Kreativmodus. */
async function spitOut(player, realm) {
  if (under.has(player.id)) return;
  under.add(player.id);
  try {
    const last = safe.get(player.id), from = last?.realm === realm ? last : player.location;
    // am nächsten Tor, sonst dort, wo er zuletzt sicher stand, sonst auf dem nächsten festen Grund
    const spot = anchorAt(realm, from.x, from.z) ?? (from === last ? { x: last.x, y: last.y, z: last.z } : await landing(realm, from.x, from.z, { now: true, rings: 2 }));
    if (!player.isValid) return;
    dark(player, 0.3);
    if (spot.raft || !settled(realm, spot.x, spot.z)) {
      under.delete(player.id);
      await travel(player, realm.name, spot);
    } else {
      player.teleport(spot, spot.yaw === undefined ? {} : { rotation: { x: 0, y: spot.yaw } });
    }
    if (!player.isValid) return;
    if (player.getGameMode() !== "Creative") {
      effect(player, "blindness", 60);
      effect(player, "nausea", 120);
      hurt(player, 8, undefined, "void");
    }
    soundTo(player, "mob.endermen.portal", { pitch: 0.5 });
    if (TEXTS[realm.name]) actionbar(player, "§5", t(TEXTS[realm.name]));
  } finally {
    under.delete(player.id);
  }
}

/** Jemand steht, wo noch kein Land ist (neu geladen, hingezaubert, zu schnell geflogen): sanft halten, bis der Boden da ist. */
async function catchUp(player, realm) {
  if (under.has(player.id)) return;
  under.add(player.id);
  try {
    const { x, z } = player.location;
    effect(player, "slow_falling", 100, 0, false);
    await hurry(ensure(realm, x, z, 8));
    if (!player.isValid || realmOf(player.dimension) !== realm) return;
    const at = player.location, top = player.dimension.getTopmostBlock({ x: Math.floor(at.x), z: Math.floor(at.z) });
    // unter dem Land oder über dem Nichts: zum nächsten sicheren Platz
    if (!top || top.y > at.y) {
      const spot = await landing(realm, at.x, at.z, { rings: 2 });
      await ensure(realm, spot.x, spot.z, 8);
      if (player.isValid && !spot.raft) player.teleport(spot);
    }
  } finally {
    under.delete(player.id);
  }
}

every(10, () => {
  for (const player of everyone()) {
    const realm = player.isValid && realmOf(player.dimension);
    if (!realm || !alive(player) || player.getGameMode() === "Spectator") continue;
    const { x, y, z } = player.location;
    if (y < realm.fall) guard("Sturz ins Nichts", spitOut)(player, realm);
    else if (!settled(realm, x, z)) {
      if (!player.isFlying) guard("Land nachholen", catchUp)(player, realm);
    } else if (player.isOnGround || player.isInWater) safe.set(player.id, { realm, x, y, z });
  }
}, "Sturz ins Nichts");
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  safe.delete(playerId);
  under.delete(playerId);
});
