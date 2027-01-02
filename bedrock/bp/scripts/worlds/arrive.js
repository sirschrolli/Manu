// Ankommen in den eigenen Welten: einen sicheren Platz suchen, das Land dort fertigmachen, den Reisenden hinbringen – und wer ins Nichts stürzt, den
// spuckt die Welt verwundet wieder aus.
//
//   await travel(player, "shadow", player.location);         // zum nächsten sicheren Platz bei diesen Koordinaten
//   const spot = await landing(realm, x, z, { radius: 4 });  // { x, y, z } auf ebenem, trockenem Grund, neun Blöcke breit (y: wo die Füße stehen)
import { system, world } from "@minecraft/server";
import { stand } from "../admin/landing.js";
import { alive, effect, hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { everyone } from "../core/everyone.js";
import { soundTo } from "../core/fx.js";
import { dismount, offShoulders } from "../core/riding.js";
import { actionbar, t, tell } from "../core/text.js";
import { every, guard, report } from "../core/time.js";
import { footing } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { hurry, work } from "../world/pace.js";
import { mist } from "./air.js";
import { veiled } from "./curtain.js";
import { mouth } from "./depths.js";
import { block, COLUMNS, NONE, SIDE } from "./piece.js";
import { realmOf } from "./realms.js";
import { dream, ensure, pieceNow, pieceOf, progress, settled, siteNear } from "./settle.js";

// ------------------------------------------------------------------------------------------------------------ Ein sicherer Platz
/** So weit weg vom Rand einer Scholle kommt man am liebsten an, und so viel ist fertig, wenn es hell wird: Dann genügt diese eine, und die Reise ist kurz. */
const INSIDE = 24, NEAR = INSIDE - 1;
/** Im Meer etwas mehr: Wer dort ankommt, fährt bald im Boot los, und im Dunkeln entsteht Wasser am schnellsten. (Gemessen, eine halbe Minute danach im Boot: Bei 23
 *  Blöcken blieben 16 voraus, bei 30 waren es 96.) */
const NEAR_SEA = 30;
/** Um so viele Blöcke müsste ein anderer Platz näher liegen, damit es sich lohnt, dafür noch weitere Schollen zu rechnen; so viele werden zugleich gerechnet */
const NEARER = 48, HANDS = 12;
/** So lange (Ticks) wartet jemand höchstens im Dunkeln */
const PATIENCE = 2400;
/** Wie weit ein Platz einem Bauwerk fernbleibt, das erst noch entsteht (niemand soll dabei zusehen) */
const APART = 96;
/** Der beste Platz in einer Scholle: ringsum eben, trocken, möglichst nah. Kosten = Abstand, dazu ein Aufschlag für Inseln hoch oben oder tief unten, für den
 *  Rand einer Scholle und neben einem Bauplatz. */
function* search(realm, piece, x, z, radius) {
  const reach = [[-radius, -radius], [radius, -radius], [-radius, radius], [radius, radius], [0, radius], [radius, 0], [-radius, 0], [0, -radius]];
  const site = siteNear(realm, piece.X + 32, piece.Z + 32, APART + 46)?.box, hole = mouth(realm, piece);
  let best;
  for (const [k, { top }] of piece.layers.entries()) {
    for (let i = 0; i < COLUMNS; i += (i & 63) === 62 ? 66 : 2) {
      if ((i & 511) === 0) yield;
      const a = i >> 6, b = i & 63, h = top[i];
      if (h === NONE || a < radius || b < radius || a > 63 - radius || b > 63 - radius || (realm.sea !== undefined && h <= Math.max(realm.sea, 40))) continue;
      // (nicht am Eingang einer Höhle: depths.js)
      if (hole && Math.hypot(piece.X + a - hole.x, piece.Z + b - hole.z) < 16) continue;
      const rim = Math.max(0, INSIDE - Math.min(a, b, 63 - a, 63 - b));
      let cost = Math.hypot(piece.X + a - x, piece.Z + b - z) + rim * 3 + (realm.home === undefined ? k * 300 : Math.abs(h - realm.home) * 0.6);
      if (best && cost >= best.cost) continue;
      cost += site ? Math.max(0, APART - Math.hypot(Math.max(site.x0 - piece.X - a, 0, piece.X + a - site.x1), Math.max(site.z0 - piece.Z - b, 0, piece.Z + b - site.z1))) * 1.5 : 0;
      if (best && cost >= best.cost) continue;
      if (reach.every(([p, q]) => Math.abs(top[(a + p) * SIDE + b + q] - h) <= 1)) best = { x: piece.X + a + 0.5, y: h + 1, z: piece.Z + b + 0.5, cost };
    }
  }
  return best;
}

function* compare(realm, pieces, x, z, radius, best) {
  for (const [d, piece] of pieces) {
    if (!piece || (best && d >= best.cost)) continue;
    const found = yield* search(realm, piece, x, z, radius);
    if (found && (!best || found.cost < best.cost)) best = found;
    yield;
  }
  return best;
}

/** Der nächste sichere Platz bei (x, z); ohne einen (mitten im Urmeer) ein Floß genau dort (`raft`). `now`: nur schon gerechnete Schollen. */
export async function landing(realm, x, z, { radius = 2, rings = realm.rings ?? 5, now = false } = {}) {
  const sx = Math.floor(x / SIDE), sz = Math.floor(z / SIDE), away = (i, j) => Math.hypot(Math.max(i * SIDE - x, 0, x - (i + 1) * SIDE), Math.max(j * SIDE - z, 0, z - (j + 1) * SIDE));
  let best;
  for (let r = 0; r <= rings; r++) {
    const ring = [];
    for (let i = sx - r; i <= sx + r; i++) for (let j = sz - r; j <= sz + r; j++) if (Math.max(Math.abs(i - sx), Math.abs(j - sz)) === r) ring.push([away(i, j), i, j]);
    ring.sort((a, b) => a[0] - b[0]);
    // (mehrere zugleich: Eine nach der anderen kostete jede zwei Ticks, in der Leere zusammen etliche Sekunden im Dunkeln)
    while (ring.length && !(best && ring[0][0] + NEARER > best.cost)) {
      const some = ring.splice(0, HANDS), pieces = now ? some.map(([, i, j]) => pieceNow(realm, i, j)) : await Promise.all(some.map(([, i, j]) => pieceOf(realm, i, j)));
      best = await work(compare(realm, pieces.map((piece, n) => [some[n][0], piece]), x, z, radius, best), "Landeplatz");
    }
    if (best && (r - 0.5) * SIDE + NEARER > best.cost) break;
  }
  // (mitten auf dem Meer sieht eine Stelle aus wie die andere: dann lieber mitten in einer Scholle)
  const inner = v => Math.floor(v / SIDE) * SIDE + Math.max(INSIDE, Math.min(SIDE - 1 - INSIDE, Math.floor(v) - Math.floor(v / SIDE) * SIDE)) + 0.5;
  return best ?? { x: inner(x), y: (realm.sea ?? realm.home ?? 90) + 1, z: inner(z), raft: true };
}

/** Ein Floß (oder in der Leere ein Steg), wo weit und breit kein Grund ist. */
function raft(realm, dimension, { x, y, z }) {
  const plank = block(realm.sea === undefined ? "kingdomsatwar:void_stone_bricks" : "kingdomsatwar:kelpwood_planks");
  for (let a = -2; a <= 2; a++) for (let b = -2; b <= 2; b++) if (Math.abs(a) + Math.abs(b) < 4) dimension.setBlockPermutation({ x: Math.floor(x) + a, y: y - 1, z: Math.floor(z) + b }, plank);
}

// ------------------------------------------------------------------------------------------------------------ Vorausdenken
/** So lange (Ticks) wird dort weitergebaut, nachdem zuletzt jemand Anstalten machte zu kommen */
const HOPE = 2400, foreseen = new Map();
/** Gleich kommt jemand (ein Rahmen wächst, ein Schlüssel liegt in der Hand, ein Siegel bricht): Der Platz drüben wird schon gesucht und sein Land gesetzt, leise im
 *  Hintergrund. Wer dann hindurchgeht, muss kaum noch warten. */
export function foresee(name, { x, z }) {
  const realm = realmOf(name), now = system.currentTick;
  if (!realm) return;
  for (const [key, own] of foreseen) if (own.until < now) foreseen.delete(key);
  const known = expected(realm, x, z);
  if (known) return void (known.until = now + HOPE);
  if (foreseen.size >= 4) return;
  const own = { realm, x, z, until: now + HOPE };
  foreseen.set(`${realm.name}/${x},${z}`, own);
  own.search = hurry(landing(realm, x, z), true).then(spot => {
    dream({ realm, x: spot.x, z: spot.z, reach: 104, alive: () => own.until > system.currentTick });
    return spot;
  });
  own.search.catch(error => report("Vorausland", error));
}
const expected = (realm, x, z) => [...foreseen.values()].find(own => own.realm === realm && Math.hypot(own.x - x, own.z - z) < 24);

// ------------------------------------------------------------------------------------------------------------ Reisen
const under = new Set();
/** Für Proben: `watchTravel((name, was) => …)` erfährt jeden Abschnitt einer Reise. */
let watcher;
export const watchTravel = fn => void (watcher = fn);
/** Ist jemand gerade unterwegs? */
export const travelling = player => under.has(player.id);
// Wer zwischen den Welten im Dunkeln steht, den kann hier nichts mehr treffen
onDamage("zwischen den Welten", 250, hit => {
  if (under.has(hit.target.id) && hit.cause !== "void") hit.cancel = true;
});

/** Offene Ankunftsgebiete: Wer kurz nach einem anderen an dieselbe Stelle will, steigt dazu – so kommen Freunde miteinander an, statt nacheinander. */
const docks = new Map(), OPEN = 40;
export async function docked(dimension, spot, work) {
  const x = Math.floor(spot.x), z = Math.floor(spot.z), key = `${dimension.id}|${x >> 4},${z >> 4}`;
  let dock = docks.get(key);
  if (!dock) {
    // (jedes Gebiet in einer eigenen Reihe: Wer woandershin will, wartet nicht, bis die anderen da sind)
    const taken = new Set([...docks.values()].map(other => other.line));
    let line = 0;
    while (taken.has(line)) line++;
    dock = { line, guests: 0, last: 0, queue: Promise.resolve() };
    const own = dock;
    own.open = new Promise((ready, fail) => {
      withLoaded(dimension, { x0: x - 20, z0: z - 20, x1: x + 20, z1: z + 20 }, async () => {
        ready();
        // offen, bis auch der Letzte zwei Sekunden lang dort steht
        while (own.guests > 0 || system.currentTick - own.last < OPEN) await system.waitTicks(4);
        docks.delete(key);
      }, `ankunft${line || ""}`).catch(error => (docks.delete(key), fail(error)));
    });
    docks.set(key, own);
  }
  dock.guests++;
  try {
    await dock.open;
    // (einer nach dem anderen: Das Tor drüben baut nur der Erste)
    const turn = dock.queue.then(work, work);
    dock.queue = turn.catch(() => undefined);
    return await turn;
  } finally {
    dock.guests--;
    dock.last = system.currentTick;
  }
}

/**
 * Bringt `player` in eine eigene Welt, möglichst nah an `at`. `prepare(dimension)` darf dort vorher noch etwas bauen (ein Tor) und gibt den Platz zurück,
 * an dem er stehen soll: { x, y, z, yaw }. Das Gebiet bleibt geladen, bis er steht. Bis dahin ist es dunkel (curtain.js). `there`: genau bei `at` (dort steht sein Tor), nicht am
 * besten Platz ringsum.
 */
export async function travel(player, name, at = player.location, { prepare, there = false, near = realmOf(name).hasty ? NEAR_SEA : NEAR } = {}) {
  const realm = realmOf(name), dimension = world.getDimension(realm.id), who = player.name;
  if (under.has(player.id)) return undefined;
  under.add(player.id);
  try {
    let spot, over = false, lost = false;
    watcher?.(who, "los");
    const way = (async () => {
      spot = there ? { x: Math.floor(at.x) + 0.5, y: at.y, z: Math.floor(at.z) + 0.5 } : await (expected(realm, at.x, at.z)?.search ?? landing(realm, at.x, at.z));
      watcher?.(who, "Platz");
      // (das Ankunftsgebiet lädt schon, während das Land entsteht)
      const land = ensure(realm, spot.x, spot.z, near);
      spot = await docked(dimension, spot, async () => {
        watcher?.(who, "geladen");
        await land;
        watcher?.(who, "Land");
        if (spot.raft && !prepare) raft(realm, dimension, spot);
        const goal = (await prepare?.(dimension, spot)) ?? spot;
        if (player.isValid && !lost) await offShoulders(player);
        if (!player.isValid || lost) return goal;
        watcher?.(who, "Tor");
        mist(player, realm, goal.x, goal.z, goal.y);
        dismount(player);
        player.teleport(goal, { dimension, rotation: { x: 0, y: goal.yaw ?? player.getRotation().y } });
        return goal;
      });
    })().finally(() => (over = true));
    // (kommt das Land auch nach zwei Minuten nicht, bleibt niemand für immer im Dunkeln stehen)
    const limit = (async () => {
      for (let i = 0; i < PATIENCE && !over; i += 20) await system.waitTicks(20);
      lost = !over;
    })();
    await veiled(player, hurry(Promise.race([way, limit])), { to: realm.name, share: () => (spot ? 0.25 + 0.75 * progress(realm, spot.x, spot.z, near) : 0.1) });
    if (lost) {
      way.catch(error => report("Verlorene Reise", error));
      if (player.isValid) tell(player, "§7", t("kaw.reise.lost"));
      return undefined;
    }
    await system.waitTicks(20);                               // (bis das Gerät die neue Welt zeigt, trifft ihn noch nichts)
    return spot;
  } finally {
    under.delete(player.id);
  }
}
/** Dasselbe in eine Welt, deren Land schon da ist (Oberwelt, Nether): `prepare(dimension, at)` nennt den Platz. */
export async function crossing(player, dimension, at, prepare) {
  if (under.has(player.id)) return undefined;
  under.add(player.id);
  try {
    const goal = await veiled(player, docked(dimension, at, async () => {
      const spot = await prepare(dimension, at);
      if (player.isValid && spot) await offShoulders(player);
      if (!player.isValid || !spot) return undefined;
      dismount(player);
      player.teleport(spot, { dimension, rotation: { x: 0, y: spot.yaw ?? player.getRotation().y } });
      return spot;
    }), { to: dimension.id === "minecraft:overworld" ? "home" : undefined });
    await system.waitTicks(20);
    return goal;
  } finally {
    under.delete(player.id);
  }
}

/**
 * An sein Bett, sonst an den Anfang der Welt. Gebraucht nach einem Tod: Wer dort kein Bett hat, den lässt Bedrock in der eigenen Welt selbst wiedererscheinen, an den
 * Koordinaten des Weltanfangs – im Feenreich fern jedes Tores, in der Leere über dem Nichts. In Java erwacht man daheim.
 */
export function homeward(player) {
  const bed = player.getSpawnPoint(), dimension = bed?.dimension ?? world.getDimension("minecraft:overworld"), at = bed ?? world.getDefaultSpawnLocation();
  return crossing(player, dimension, at, () => {
    if (bed) return { x: bed.x + 0.5, y: bed.y + 1, z: bed.z + 0.5 };
    for (let r = 0; r <= 16; r += 2) {
      for (let i = 0, n = Math.max(1, r * 3); i < n; i++) {
        const spot = stand(dimension, Math.floor(at.x + Math.cos(i / n * 2 * Math.PI) * r), Math.floor(at.z + Math.sin(i / n * 2 * Math.PI) * r));
        if (spot) return spot;
      }
    }
    // (mitten im Meer: auf dessen Oberfläche)
    return { x: at.x + 0.5, y: (footing(dimension, { x: Math.floor(at.x), y: 250, z: Math.floor(at.z) }, 300)?.y ?? 90) + 1, z: at.z + 0.5 };
  });
}

// ------------------------------------------------------------------------------------------------------------ Der Sturz ins Nichts
/** Wer den Anker eines Tores kennt, nennt ihn hier: (realm, x, z) => { x, y, z, yaw } oder nichts. */
let anchorAt = () => undefined;
export const anchors = fn => void (anchorAt = fn);
const TEXTS = { void: "message.kingdomsatwar.void.spat_out", abyss: "message.kingdomsatwar.abyss.spat_out" };
/** So unsanft spuckt eine Welt aus: der Abgrund (Java AbyssGate) ein wenig härter als die Leere (VoidGate). */
const spat = realm => realm.name === "abyss" ? { harm: 10, dizzy: 140, pitch: 0.4, color: "§c" } : { harm: 8, dizzy: 120, pitch: 0.5, color: "§5" };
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
    player.camera.fade({ fadeColor: { red: 0.03, green: 0.01, blue: 0.07 }, fadeTime: { fadeInTime: 0.4, holdTime: 0.3, fadeOutTime: 1 } });
    if (spot.raft || !settled(realm, spot.x, spot.z)) {
      under.delete(player.id);
      await travel(player, realm.name, spot);
    } else {
      player.teleport(spot, spot.yaw === undefined ? {} : { rotation: { x: 0, y: spot.yaw } });
    }
    if (!player.isValid) return;
    const { harm, dizzy, pitch, color } = spat(realm);
    if (player.getGameMode() !== "Creative") {
      effect(player, "blindness", 60);
      effect(player, "nausea", dizzy);
      hurt(player, harm, undefined, "void");
    }
    soundTo(player, "mob.endermen.portal", { pitch });
    if (TEXTS[realm.name]) actionbar(player, color, t(TEXTS[realm.name]));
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
