// Die Tore zu den eigenen Welten und zurück (Java: ShadowGate, FaeGate, VoidGate, AbyssGate, TideGate):
//
//   Schattentor    im Siegelkreis, sobald das Siegel gebrochen ist  <->  Gegentor auf einer alten Plattform der Schattenwelt
//   Feentor        Rahmen aus Mondsteinziegeln, mit Feenstaub entzündet  <->  dieselbe Stelle im Feenreich (das nächste Tor im Umkreis von 48 Blöcken)
//   Leerenriss     mit dem Herz der Schatten aufgerissen und wieder geschlossen  <->  eine Ankerinsel in der Leere
//   Abgrundriss    hinter dem Thron des Zerbrochenen Königs oder mit dem Rissschlüssel  <->  eine Ankerinsel im Abgrund
//   Gezeitentor    im Versunkenen Tempel oder selbst gebaut, mit einem Herz des Meeres geweckt  <->  dieselbe Stelle im Urmeer (Umkreis 64)
//
// Gebaut wird das Gegenstück erst, wenn zum ersten Mal jemand hindurchgeht. Wer ankommt, steht zwei Blöcke vor dem Tor und muss den Schleier erst
// verlassen, bevor er wieder hindurchkann.
import { system, world } from "@minecraft/server";
import { answer, ask, on } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { everyone } from "../core/everyone.js";
import { particle, sound, soundTo } from "../core/fx.js";
import { shimmer } from "../core/screen.js";
import { book } from "../core/store.js";
import { actionbar, t, tell } from "../core/text.js";
import { every, guard, report } from "../core/time.js";
import { groundAt, isFirm } from "../world/ground.js";
import { NotNow, withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { placesNear } from "../world/places.js";
import { anchors, crossing, foresee, travel, travelling } from "./arrive.js";
import { along, anchor, counterGate, faeGate, findFrame, isFrame, lens, light, outward, rift, riftHeight, see, shift, throneStage, tideGate, unrift, yawOf, yields } from "./masonry.js";
import { realmOf } from "./realms.js";

const OWN = "kingdomsatwar:", OVERWORLD = "minecraft:overworld", SHADOW = `${OWN}shadow_world`, FAE = `${OWN}fae_realm`, VOID = `${OWN}the_void`, ABYSS = `${OWN}the_abyss`,
  URMEER = `${OWN}urmeer`;
/** Alle Tore der Welt. rifts: { k: void|abyss, d: Welt, at: [x, y, z] Unterkante, a: Achse, to: { d, at } }; fae, tide: { d, at, a, to: Unterkante des Tors drüben }; shadow: Mitte des Gegentors */
const gates = book("kaw:tore", () => ({ rifts: [], fae: [], tide: [], shadow: null }));
const spot = ([x, y, z]) => ({ x, y, z }), list = ({ x, y, z }) => [Math.floor(x), Math.floor(y), Math.floor(z)];
const far = (a, b) => Math.hypot(a.x - b.x, a.y - b.y, a.z - b.z), flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const same = (a, b) => a.every((v, i) => v === b[i]);
const say = (player, color, key) => actionbar(player, color, t(key));

// ------------------------------------------------------------------------------------------------------------ Hindurchgehen
/** Bringt jemanden in eine Welt; `prepare(dimension, platz)` baut dort, was fehlt, und nennt den Platz vor dem Tor. `there`: Bei `at` steht das Tor schon. Dann genau dorthin – der
 *  beste Platz ringsum kann inzwischen ein anderer sein (ein Bauwerk ist dazugekommen), und dort wäre das Tor nicht geladen: Es sähe verfallen aus, und ein zweites entstünde. */
async function cross(player, to, at, prepare, there = false) {
  return realmOf(to) ? travel(player, to, at, { prepare, there }) : crossing(player, world.getDimension(to), at, prepare);
}
/** Zwei Blöcke vor der Unterkante, mit dem Rücken zum Tor; ist es dort zu eng, auf der anderen Seite. Auch unter Wasser (Versunkener Tempel), nur nicht in Lava. */
function before(dimension, foot, axis) {
  const out = outward(axis), free = at => [0, 1].every(up => { const found = see(dimension, { ...at, y: at.y + up }); return found && !isFirm(found) && !(found.isLiquid && found.typeId.endsWith("lava")); });
  for (const way of [1, -1]) {
    const at = shift(foot, axis, 0, 0, 2 * way);
    if (free(at) && isFirm(see(dimension, { ...at, y: at.y - 1 }))) return { x: at.x + 0.5, y: at.y, z: at.z + 0.5, yaw: yawOf({ x: out.x * way, z: out.z * way }) };
  }
  return { x: foot.x + 0.5, y: foot.y, z: foot.z + 0.5, yaw: yawOf(out) };
}
/** Der oberste feste Boden einer Säule; über Wasser die Wasseroberfläche (`wet`). */
function floorAt(dimension, x, z) {
  const found = groundAt(dimension, x, z);
  return found && { y: found.y + found.water, wet: found.water > 0 };
}
const overworldHome = () => {
  const { x, y, z } = world.getDefaultSpawnLocation(), dimension = world.getDimension(OVERWORLD);
  return { x, z, y: y > 300 ? undefined : y, dimension };
};

// ---- Schattentor
async function throughShadow(player) {
  const seal = ask("seal_center", {}, undefined);
  if (player.dimension.id === SHADOW) {
    const at = seal ?? overworldHome();
    return cross(player, OVERWORLD, at, dimension => {
      if (seal) return { x: seal.x + 0.5, y: seal.y + 1, z: seal.z + 4.5, yaw: 180 };
      const floor = floorAt(dimension, Math.floor(at.x), Math.floor(at.z));
      return { x: at.x + 0.5, y: (floor?.y ?? 90) + 1, z: at.z + 0.5 };
    });
  }
  // (wo es herauskommt, fragt erst, wer drüben an der Reihe ist: Gehen zwei zugleich, hat der Erste das Gegentor da schon gebaut)
  const known = () => gates.data.shadow && spot(gates.data.shadow);
  return cross(player, SHADOW, known() ?? seal ?? player.location, async (dimension, place) => {
    const center = known() ?? { x: Math.floor(place.x), y: Math.floor(place.y), z: Math.floor(place.z) };
    if (see(dimension, center)?.typeId !== `${OWN}shadow_portal`) {
      await work(counterGate(dimension, center), "Gegentor");
      gates.data.shadow = list(center);
      gates.touch();
    }
    return { x: center.x + 0.5, y: center.y, z: center.z + 3.5, yaw: 180 };
  }, Boolean(known()));
}

// ---- Feentor und Gezeitentor: dieselbe Stelle der anderen Welt
const LINKS = { fae: { home: FAE, veil: `${OWN}fae_portal`, reach: 48 }, tide: { home: URMEER, veil: `${OWN}tide_gate`, reach: 64 } };
const nearestGate = (kind, dimension, at, fits = () => true) => gates.data[kind].filter(g => g.d === dimension && flat(spot(g.at), at) <= LINKS[kind].reach && fits(g))
  .sort((a, b) => flat(spot(a.at), at) - flat(spot(b.at), at))[0];
/** Der unterste Block in der Mitte des Schleiers, zu dem `at` gehört. */
function footOf(dimension, at, axis, veil) {
  const has = p => see(dimension, p)?.typeId === veil;
  let foot = at;
  for (let i = 0; i < 24 && has(shift(foot, axis, 0, -1)); i++) foot = shift(foot, axis, 0, -1);
  let left = 0, right = 0;
  while (left < 21 && has(shift(foot, axis, -left - 1))) left++;
  while (right < 21 && has(shift(foot, axis, right + 1))) right++;
  foot = shift(foot, axis, Math.round((right - left) / 2));
  while (has(shift(foot, axis, 0, -1))) foot = shift(foot, axis, 0, -1);
  return foot;
}
async function throughFrame(player, kind, at, axis) {
  const { home, veil } = LINKS[kind], from = player.dimension.id, to = from === home ? OVERWORLD : home, foot = footOf(player.dimension, at, axis, veil);
  // das Tor, durch das man geht, merken (das im Versunkenen Tempel entsteht von selbst)
  let own = gates.data[kind].find(g => g.d === from && far(spot(g.at), foot) < 4);
  if (!own) {
    gates.data[kind].push((own = { d: from, at: list(foot), a: axis }));
    gates.touch();
  }
  // Das nächste drüben; lag der Ankunftsplatz weiter weg, das Tor, mit dem es verbunden ist (sonst entstünde bei jeder Reise ein neues) – oder eines am Ankunftsplatz, das noch niemandem gehört
  const partner = () => own.to && gates.data[kind].find(g => g.d === to && far(spot(g.at), spot(own.to)) < 4);
  const next = place => nearestGate(kind, to, foot) ?? partner() ?? (place && nearestGate(kind, to, place, g => !g.to || far(spot(g.to), foot) < 4));
  const join = gate => {
    if (own.to?.join() === gate.at.join() && gate.to) return;
    own.to = gate.at;
    gate.to ??= own.at;
    gates.touch();
  };
  const link = async (dimension, place) => {
    for (let gate = next(place); gate; gate = next(place)) {
      const found = see(dimension, spot(gate.at));
      if (!found && gate !== known) break;
      if (found?.typeId === veil) {
        join(gate);
        return before(dimension, spot(gate.at), gate.a);
      }
      // verfallen: Jemand hat den Rahmen abgebaut
      gates.data[kind].splice(gates.data[kind].indexOf(gate), 1);
      gates.touch();
    }
    // (in den eigenen Welten steht der Platz schon fest; von oben gesucht, fände man eine Insel darüber)
    const x = Math.floor(place.x), z = Math.floor(place.z), floor = (!realmOf(to) && floorAt(dimension, x, z)) || { y: Math.floor(place.y) - 1, wet: Boolean(place.raft) };
    const base = kind === "fae" ? { x, y: floor.y + 1, z } : { x, y: floor.y + (floor.wet ? 1 : 0), z };
    if (kind === "fae") await work(faeGate(dimension, base, axis, to === FAE ? `${OWN}faestone_bricks` : "minecraft:stone_bricks"), "Feentor");
    else await work(tideGate(dimension, base, axis), "Gezeitentor");
    const built = kind === "fae" ? base : { ...base, y: base.y + 1 };
    const gate = { d: to, at: list(built), a: axis };
    gates.data[kind].push(gate);
    join(gate);
    return before(dimension, built, axis);
  };
  const known = next();
  const goal = await cross(player, to, known ? spot(known.at) : foot, link, Boolean(known));
  if (goal && player.isValid) soundTo(player, kind === "fae" ? "kingdomsatwar:block.fae_portal.travel" : "CONDUIT_ACTIVATE", { volume: 0.8, pitch: 1.12 });
  return goal;
}

// ---- Risse
const HOMES = { void: VOID, abyss: ABYSS };
const riftNear = (dimension, at, range) => gates.data.rifts.filter(r => r.d === dimension && far(middle(r), at) <= range).sort((a, b) => far(middle(a), at) - far(middle(b), at))[0];
const middle = r => ({ x: r.at[0], y: r.at[1] + riftHeight(r.k) / 2, z: r.at[2] });
const riftAt = (dimension, at) => gates.data.rifts.find(r => r.d === dimension && same(r.at, at));
async function throughRift(player, kind, at) {
  const here = riftNear(player.dimension.id, at, 8);
  if (!here) return undefined;
  if (here.to) {
    const other = riftAt(here.to.d, here.to.at), axis = other?.a ?? here.a;
    return cross(player, here.to.d, spot(here.to.at), async dimension => {
      const bottom = spot(here.to.at);
      // jemand hat ihn zerschlagen? Dann reißt er wieder auf
      if (see(dimension, shift(bottom, axis, 0, 1))?.typeId !== `${OWN}${kind}_rift`) await work(rift(dimension, kind, bottom, axis), "Riss");
      // (und gilt wieder: Schloss ihn ein Freund, während der andere noch drüben war, stünde er sonst da, führte nirgendwohin und ließe sich nicht mehr schließen)
      if (!riftAt(here.to.d, here.to.at)) {
        gates.data.rifts.push({ k: kind, d: here.to.d, at: here.to.at, a: axis, to: { d: here.d, at: here.at } });
        gates.touch();
      }
      return before(dimension, bottom, axis);
    }, true);
  }
  if (player.dimension.id === HOMES[kind]) {
    // sein Gegenstück ist verschwunden: zurück, wo alles begann
    const home = overworldHome();
    return cross(player, OVERWORLD, home, dimension => ({ x: home.x + 0.5, y: (floorAt(dimension, Math.floor(home.x), Math.floor(home.z))?.y ?? 90) + 1, z: home.z + 0.5 }));
  }
  return cross(player, HOMES[kind], spot(here.at), async (dimension, place) => {
    if (here.to) return before(dimension, spot(here.to.at), riftAt(here.to.d, here.to.at)?.a ?? here.a);        // (ein Freund war einen Augenblick schneller)
    const bottom = await dropAnchor(dimension, kind, place, here.a);
    here.to = { d: HOMES[kind], at: list(bottom) };
    riftAt(HOMES[kind], here.to.at).to = { d: here.d, at: here.at };
    gates.touch();
    return before(dimension, bottom, here.a);
  });
}
/** Baut eine Ankerinsel samt Riss um diesen Platz (dort stünde der Reisende) und trägt sie ein. Gibt die Unterkante des Risses zurück. */
async function dropAnchor(dimension, kind, place, axis) {
  const center = { x: Math.floor(place.x), y: Math.floor(place.y) - 1, z: Math.floor(place.z) }, bottom = { ...center, y: center.y + 1 };
  await work(anchor(dimension, kind, center, Boolean(place.raft)), "Ankerinsel");
  await work(rift(dimension, kind, bottom, axis), "Riss");
  gates.data.rifts.push({ k: kind, d: dimension.id, at: list(bottom), a: axis });
  gates.touch();
  return bottom;
}
// wer ins Nichts stürzt, wird am nächsten Anker ausgespuckt (in Leere und Abgrund steht immer einer: Ohne ihn kam niemand her)
anchors((realm, x, z) => {
  const near = gates.data.rifts.filter(r => r.d === realm.id).sort((a, b) => flat(spot(a.at), { x, z }) - flat(spot(b.at), { x, z }))[0];
  if (!near || !(realm.name in HOMES)) return undefined;
  const goal = shift(spot(near.at), near.a, 0, 0, 2);
  return { x: goal.x + 0.5, y: goal.y, z: goal.z + 0.5, yaw: yawOf(outward(near.a)) };
});

// ------------------------------------------------------------------------------------------------------------ Im Schleier stehen
/** Block -> [so viele Ticks im Schleier, was dann geschieht, wie es ihm dabei vor den Augen schimmert (core/screen.js)] */
const VEILS = {
  [`${OWN}shadow_portal`]: [30, player => throughShadow(player), "shadow"],
  [`${OWN}fae_portal`]: [40, (player, at, axis) => throughFrame(player, "fae", at, axis), "fae"],
  [`${OWN}tide_gate`]: [30, (player, at, axis) => throughFrame(player, "tide", at, axis), "tide"],
  [`${OWN}void_rift`]: [20, (player, at) => throughRift(player, "void", at), "void"],
  [`${OWN}abyss_rift`]: [20, (player, at) => throughRift(player, "abyss", at), "abyss"],
};
/** Was man hört, sobald man in den Schleier tritt: im Feentor das gläserne Wirbeln, im Gezeitentor die Strömung (FaePortalOverlay, TideGateOverlay), sonst das Ziehen des Netherportals */
const ENTER = {
  fae: () => ["kingdomsatwar:block.fae_portal.travel", { volume: 0.6, pitch: 0.9 + Math.random() * 0.2 }],
  tide: () => ["CONDUIT_ACTIVATE", { volume: 0.7, pitch: 0.85 + Math.random() * 0.2 }],
};
/** … und was dabei um einen tanzt, alle STEP Ticks: Feenfunken; im Meer Leuchten im Kreis und Wellenzeichen, die herbeitreiben */
const ringed = (dimension, name, { x, y, z }, from, to, low, high, options) => {
  const a = Math.random() * Math.PI * 2, wide = from + Math.random() * (to - from);
  particle(dimension, name, { x: x + Math.cos(a) * wide, y: y + low + Math.random() * (high - low), z: z + Math.sin(a) * wide }, options?.(a));
};
const STIR = {
  fae: (dimension, at) => { for (let i = 0; i < 3; i++) ringed(dimension, "kingdomsatwar:fae_spark", at, 0.8, 0.8, 0.2, 2, () => ({ motion: { x: 0, y: 0.03, z: 0 } })); },
  tide(dimension, at) {
    for (let i = 0; i < 5; i++) ringed(dimension, "kingdomsatwar:sea_glow", at, 0.7, 1.2, 0.2, 2, a => ({ motion: { x: -Math.sin(a) * 0.05, y: 0.02, z: Math.cos(a) * 0.05 } }));
    for (let i = 0; i < 2; i++) ringed(dimension, "nautilus", at, 1.6, 1.6, 1, 1);
  },
};
const STEP = 5, standing = new Map();
/** Kennung -> in welcher Welt er beim letzten Blick war. (Das Ereignis des Spiels dazu kommt oft erst Sekunden nach der Ankunft: Wer da schon im nächsten Riss stand, kam nicht hindurch,
 *  bis er einmal hinaustrat.) */
const lately = new Map();
/** Geht mit jemandem hindurch. Ist gerade kein Platz zum Laden (viele sind unterwegs), versucht es das Tor von selbst noch einmal. */
async function pass(player, go, at, axis) {
  try {
    await go(player, at, axis);
  } catch (error) {
    if (!(error instanceof NotNow)) return report("Durch ein Tor", error);
    standing.delete(player.id);
  } finally {
    if (player.isValid) shimmer(player);
  }
}
every(STEP, () => {
  for (const player of everyone()) {
    if (!player.isValid || !alive(player) || player.getGameMode() === "Spectator") continue;
    const { x, y, z } = player.location, at = { x: Math.floor(x), y: Math.floor(y + 0.1), z: Math.floor(z) }, { id: here } = player.dimension, blocks = [0, 1].map(up => see(player.dimension, { ...at, y: at.y + up }));
    if (!blocks.some(Boolean)) continue;                                   // (das Land um ihn ist noch nicht da)
    const arrived = lately.has(player.id) && lately.get(player.id) !== here, found = blocks.find(b => b && VEILS[b.typeId]), before = standing.get(player.id);
    lately.set(player.id, here);
    if (!found) {
      if (before) standing.delete(player.id), !travelling(player) && shimmer(player);
      continue;
    }
    // wer gerade erst ankam, muss den Schleier zuerst verlassen
    if (arrived) standing.set(player.id, { done: true });
    if (arrived || before?.done || travelling(player)) continue;
    const ticks = (before?.ticks ?? 0) + STEP, [wait, go, light] = VEILS[found.typeId];
    if (!before) soundTo(player, ...(ENTER[light]?.() ?? ["PORTAL_TRIGGER", { volume: 0.4, pitch: 1.4 }])), shimmer(player, light);
    STIR[light]?.(player.dimension, player.location);
    if (ticks < wait && player.getGameMode() !== "Creative") {
      standing.set(player.id, { ticks });
      continue;
    }
    standing.set(player.id, { done: true });
    pass(player, go, { ...found.location }, found.permutation.getState("kaw:axis") ?? "x");
  }
}, "Tore");
world.afterEvents.playerDimensionChange.subscribe(({ player }) => shimmer(player));
world.afterEvents.playerLeave.subscribe(({ playerId }) => {
  standing.delete(playerId);
  lately.delete(playerId);
});

// ------------------------------------------------------------------------------------------------------------ Öffnen und Schließen
const center = (bottom, kind) => ({ x: bottom.x + 0.5, y: bottom.y + riftHeight(kind) / 2 + 0.5, z: bottom.z + 0.5 });
/** Ist um den Riss genug Platz, und steht er auf festem Grund? */
function roomy(dimension, bottom, axis, high) {
  for (let up = 0; up <= high; up++) for (let a = -4; a <= 4; a++) if (!yields(see(dimension, shift(bottom, axis, a, up)))) return false;
  return isFirm(see(dimension, { ...bottom, y: bottom.y - 1 })) && bottom.y + high + 2 < dimension.heightRange.max;
}
const RITUAL = {
  void: { ticks: 70, beats: [10, 28, 46], start: ["BEACON_ACTIVATE", 1.6, 0.5], beat: [["WARDEN_HEARTBEAT", 2, 0.6]], thump: ["sculk_soul", 20, 0.05], near: [56, "PORTAL_TRIGGER", 0.8, 0.6], spark: "reverse_portal", dust: 0xb98cff,
    burst: [["reverse_portal", 300, 0.4], ["end_rod", 120, 0.15]], opened: [["END_PORTAL_SPAWN", 1.4, 0.75]] },
  abyss: { ticks: 80, beats: [12, 32, 52], start: ["RESPAWN_ANCHOR_CHARGE", 1.6, 0.5], beat: [["DEEPSLATE_BREAK", 2.4, 0.5], ["WARDEN_HEARTBEAT", 2, 0.5]], thump: ["lava", 6, 0], spark: "flame", dust: 0xe8381a,
    burst: [["flame", 160, 0.2], ["large_smoke", 80, 0.05], ["lava", 40, 0]], opened: [["END_PORTAL_SPAWN", 1.4, 0.55], ["GENERIC_EXPLODE", 1.2, 0.6]] },
};
/** Drei Herzschläge, Funken sammeln sich an der Linse – dann reißt es auf. */
async function tear(dimension, kind, bottom, axis) {
  if (dimension.id !== HOMES[kind]) foresee(kind, bottom);
  const r = RITUAL[kind], heart = center(bottom, kind), side = along(axis), high = riftHeight(kind);
  sound(dimension, r.start[0], heart, { volume: r.start[1], pitch: r.start[2] });
  for (let age = 2; age < r.ticks; age += 2) {
    await system.waitTicks(2);
    if (r.beats.includes(age)) {
      for (const [id, volume, pitch] of r.beat) sound(dimension, id, heart, { volume, pitch: pitch + age / 200 });
      particle(dimension, r.thump[0], heart, { count: r.thump[1], speed: r.thump[2], spread: { x: 0.4, y: 0.9, z: 0.4 } });
    }
    // (kurz bevor es aufreißt, zieht es schon hörbar)
    if (age === r.near?.[0]) sound(dimension, r.near[1], heart, { volume: r.near[2], pitch: r.near[3] });
    const grow = age / r.ticks;
    for (let i = 0; i < 6; i++) {
      const a = Math.random() * Math.PI * 2, wide = Math.cos(a) * 2.6 * grow;
      particle(dimension, r.spark, { x: heart.x + side.x * wide, y: heart.y + Math.sin(a) * high * 0.5 * grow, z: heart.z + side.z * wide });
    }
    if (age % 6 === 0) particle(dimension, "dust", heart, { color: r.dust, size: 1.4, count: 3, spread: { x: 0.2 * grow, y: 1.4 * grow, z: 0.2 * grow } });
  }
  await work(rift(dimension, kind, bottom, axis), "Riss");
  if (!riftAt(dimension.id, list(bottom))) {
    gates.data.rifts.push({ k: kind, d: dimension.id, at: list(bottom), a: axis });
    gates.touch();
  }
  for (const [id, volume, pitch] of r.opened) sound(dimension, id, heart, { volume, pitch });
  for (const [id, count, speed] of r.burst) particle(dimension, id, heart, { count, speed, spread: { x: 1.2, y: 2.3, z: 1.2 } });
}

/** Schlüssel -> Riss: Welt, in der es nicht geht (Kampfwelten, Dungeons, Spiegelreich: gar nicht), Texte, Farbe */
const KEYS = {
  shadow_heart: { kind: "void", color: "§5", refuse: (player, id) => (id === VOID ? "in_void" : id.startsWith("minecraft:") || realmOf(id) ? undefined : "cannot"), space: 12 },
  rift_key: { kind: "abyss", color: "§c", refuse: (player, id) => (id === ABYSS ? "in_abyss" : id !== VOID ? "not_void" : undefined), space: 14 },
};
function useRift(player, key, clicked) {
  const { kind, color, refuse, space } = KEYS[key], dimension = player.dimension, text = `item.kingdomsatwar.${key}.`;
  // auf den Riss oder seinen Saum gerichtet: schließen
  const there = riftNear(dimension.id, clicked, 7);
  if (there?.k === kind && [...lens(kind, spot(there.at), there.a)].some(at => far(at, clicked) < 1.6)) {
    if (dimension.id === HOMES[kind] || there.throne) return void say(player, color, `${text}anchor`);
    gates.data.rifts.splice(gates.data.rifts.indexOf(there), 1);
    gates.touch();
    work(unrift(dimension, kind, spot(there.at), there.a), "Riss schließen");
    const heart = center(spot(there.at), kind);
    sound(dimension, kind === "void" ? "BEACON_DEACTIVATE" : "RESPAWN_ANCHOR_DEPLETE", heart, { volume: 1.6, pitch: 0.55 });
    particle(dimension, kind === "void" ? "reverse_portal" : "large_smoke", heart, { count: 120, speed: 0.15, spread: { x: 0.8, y: 2, z: 0.8 } });
    return true;
  }
  const no = refuse(player, dimension.id);
  if (no) return void say(player, color, text + no);
  // der Reihe nach: Das Herz gehorcht nur einem gekrönten Haupt (hindurchgehen darf dann jeder)
  if (kind === "void" && !ask("may_enter", { player, id: "the_void" }, true)) {
    sound(dimension, "WARDEN_HEARTBEAT", player.location, { volume: 1.2, pitch: 0.5 });
    return undefined;
  }
  const { y: turn } = player.getRotation(), step = [{ x: 0, z: 1 }, { x: -1, z: 0 }, { x: 0, z: -1 }, { x: 1, z: 0 }][Math.round(((turn + 360) % 360) / 90) % 4], axis = step.x ? "z" : "x";
  const bottom = { x: clicked.x + step.x * 2, y: clicked.y + 1, z: clicked.z + step.z * 2 };
  if (!roomy(dimension, bottom, axis, riftHeight(kind))) return void say(player, color, `${text}no_space`);
  if (riftNear(dimension.id, { ...bottom, y: bottom.y + riftHeight(kind) / 2 }, space)) return void say(player, color, `${text}too_close`);
  tear(dimension, kind, bottom, axis).catch(error => report("Riss", error));
  return true;
}
const FACES = { Up: [0, 1, 0], Down: [0, -1, 0], North: [0, 0, -1], South: [0, 0, 1], East: [1, 0, 0], West: [-1, 0, 0] };
/** Entzündet einen Rahmen, der angetippt wurde. */
function kindle(dimension, kind, clicked, face) {
  const [a, b, c] = FACES[face] ?? FACES.Up;
  const frame = findFrame(dimension, kind, { x: clicked.x + a, y: clicked.y + b, z: clicked.z + c }) ?? (b === 0 ? findFrame(dimension, kind, { ...clicked, y: clicked.y + 1 }) : undefined);
  if (!frame) return false;
  light(dimension, kind, frame);
  if (dimension.id === OVERWORLD) foresee(kind === "fae" ? "fae" : "urmeer", clicked);
  const foot = shift(frame.corner, frame.axis, Math.floor(frame.wide / 2)), heart = shift(foot, frame.axis, 0, frame.high / 2);
  gates.data[kind].push({ d: dimension.id, at: list(foot), a: frame.axis });
  gates.touch();
  sound(dimension, kind === "fae" ? "kingdomsatwar:block.fae_portal.light" : "CONDUIT_ACTIVATE", heart, { volume: 1.2 });
  particle(dimension, kind === "fae" ? "kingdomsatwar:fae_spark" : "kingdomsatwar:sea_glow", { x: heart.x + 0.5, y: heart.y, z: heart.z + 0.5 }, { count: 120, speed: 0.05, spread: { x: frame.wide * 0.4, y: frame.high * 0.4, z: frame.wide * 0.4 } });
  return true;
}
answer("use_gate", ({ player, key, block, face }) => {
  const at = { ...block.location };
  if (key === "fae_dust") return isFrame("fae", block.typeId) && kindle(player.dimension, "fae", at, face) ? true : undefined;
  return KEYS[key] && useRift(player, key, at);
});
// das Herz des Meeres ist ein Gegenstand von Minecraft; es bleibt dabei ganz
world.beforeEvents.playerInteractWithBlock.subscribe(guard("Tore", event => {
  if (!event.isFirstEvent || event.itemStack?.typeId !== HEART || !isFrame("tide", event.block.typeId)) return;
  const { player, blockFace } = event, at = { ...event.block.location }, dimension = player.dimension;
  event.cancel = true;
  system.run(guard("Gezeitentor", () => {
    if (!kindle(dimension, "tide", at, blockFace)) say(player, "§b", "block.kingdomsatwar.tide_gate.no_frame");
  }));
}));

// ------------------------------------------------------------------------------------------------------------ Wer bald hindurchgeht
// Drüben entsteht das Land schon, während hier noch der Rahmen wächst, das Siegel bricht oder jemand den Schlüssel in der Hand hält (foresee in arrive.js)
const HEART = "minecraft:heart_of_the_sea";
/** Hat er ein Herz des Meeres dabei? Prismarin allein verrät noch nicht, dass jemand ein Gezeitentor baut. */
const heartful = player => {
  const bag = player.getComponent("minecraft:inventory")?.container;
  for (let i = 0; i < (bag?.size ?? 0); i++) if (bag.getItem(i)?.typeId === HEART) return true;
  return false;
};
world.afterEvents.playerPlaceBlock.subscribe(guard("Bald auf Reisen", ({ player, block, dimension }) => {
  if (dimension.id !== OVERWORLD || !block.isValid) return;
  if (isFrame("fae", block.typeId)) foresee("fae", block.location);
  else if (isFrame("tide", block.typeId) && heartful(player)) foresee("urmeer", block.location);
}));
on("place_entered", ({ player, id }) => id === "sunken_temple" && player.dimension.id === OVERWORLD && heartful(player) && foresee("urmeer", player.location));
on("seal_broken", ({ center: at }) => gates.data.shadow || foresee("shadow", at));
/** Schlüssel in der Hand -> [Welt dahinter, in welchen Welten er etwas öffnet] */
const HELD = {
  [`${OWN}shadow_heart`]: ["void", id => id.startsWith("minecraft:")], [`${OWN}rift_key`]: ["abyss", id => id === VOID], [HEART]: ["urmeer", id => id === OVERWORLD],
  [`${OWN}fae_dust`]: ["fae", id => id === OVERWORLD],
};
const stood = new Map();
every(30, () => {
  for (const player of everyone()) {
    if (!player.isValid || realmOf(player.dimension)?.name === "fae") continue;
    const at = player.location, id = player.dimension.id, last = stood.get(player.id), [to, opens] = HELD[player.getComponent("minecraft:equippable")?.getEquipment("Mainhand")?.typeId] ?? [];
    stood.set(player.id, { at, id });
    // (er steht damit an einer Stelle; wer nur vorbeiläuft, will nichts öffnen)
    const still = last?.id === id && flat(last.at, at) < 4;
    if (still && to && opens(id)) foresee(to, at);
    // ein Tor, durch das noch niemand ging
    if (id === OVERWORLD && !gates.data.shadow) {
      const seal = ask("seal_center", {}, undefined);
      if (seal && flat(seal, at) < 48 && see(player.dimension, seal)?.typeId === `${OWN}shadow_portal`) foresee("shadow", seal);
    }
    const rift = riftNear(id, at, 32);
    if (rift && !rift.to && id !== HOMES[rift.k]) foresee(rift.k, spot(rift.at));
  }
}, "Bald auf Reisen");
world.afterEvents.playerLeave.subscribe(({ playerId }) => stood.delete(playerId));

// ------------------------------------------------------------------------------------------------------------ Bricht der Rahmen, erlischt das Tor
const VEIL_OF = { [LINKS.fae.veil]: "fae", [LINKS.tide.veil]: "tide" };
/** Löscht jeden Schleier an dieser Stelle, dessen Rahmen ein Loch hat. */
function quench(dimension, at) {
  for (const [x, y, z] of [[0, 0, 0], ...Object.values(FACES)]) {
    const first = see(dimension, { x: at.x + x, y: at.y + y, z: at.z + z }), kind = VEIL_OF[first?.typeId];
    if (!kind) continue;
    const axis = first.permutation.getState("kaw:axis"), cells = new Map([[list(first).join(), first]]);
    let broken = false;
    for (const cell of cells.values()) {
      for (const [a, b] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
        const next = see(dimension, shift(cell.location, axis, a, b));
        if (next?.typeId === first.typeId) cells.set(list(next).join(), next);
        else if (yields(next)) broken = true;
      }
      if (cells.size > 460) break;
    }
    if (!broken) continue;
    for (const cell of cells.values()) cell.setType(cell.isWaterlogged ? "minecraft:water" : "minecraft:air");
    gates.data[kind] = gates.data[kind].filter(g => g.d !== dimension.id || !cells.has(g.at.join()));
    gates.touch();
    sound(dimension, "GLASS_BREAK", { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 }, { volume: 1, pitch: 0.7 });
  }
}
const maybe = id => id === LINKS.fae.veil || id === LINKS.tide.veil || isFrame("fae", id) || isFrame("tide", id) || id === "minecraft:sea_lantern" || id === "minecraft:dark_prismarine";
world.afterEvents.playerBreakBlock.subscribe(guard("Tor erlischt", ({ dimension, block, brokenBlockPermutation: was }) => maybe(was.type.id) && quench(dimension, block.location)));
world.afterEvents.blockExplode.subscribe(guard("Tor erlischt", ({ dimension, block, explodedBlockPermutation: was }) => maybe(was.type.id) && quench(dimension, block.location)));

// ------------------------------------------------------------------------------------------------------------ Der Riss hinter dem Thron
/** So weit hinter der Mitte des Thronplatzes */
const BEHIND = -28;
/** Fällt der Zerbrochene König, reißt hinter seinem Thron die Welt auf: `at`: Mitte des Thronplatzes (Boden). */
export async function throneGate(at) {
  const dimension = world.getDimension(VOID), bottom = { x: Math.floor(at.x), y: Math.floor(at.y) + 1, z: Math.floor(at.z) + BEHIND };
  if (riftAt(VOID, list(bottom))) return;
  await withLoaded(dimension, { x0: bottom.x - 10, z0: bottom.z - 10, x1: bottom.x + 10, z1: bottom.z + 18 }, async () => {
    await work(throneStage(dimension, bottom), "Plattform hinter dem Thron");
    await tear(dimension, "abyss", bottom, "x");
    const made = riftAt(VOID, list(bottom));
    if (made) made.throne = true;
    gates.touch();
  }, "thron");                                             // (eine eigene Reihe: Wer gerade durch ein Tor will, wartet nicht hinter diesem Bau)
  for (const player of dimension.getPlayers({ location: at, maxDistance: 120 })) tell(player, "§c", t("message.kingdomsatwar.abyss.throne_gate"));
}
on("boss_defeated", ({ id, at }) => {
  if (!String(id).endsWith("shattered_king")) return;
  // gekämpft wird in einer eigenen Welt; der Thron steht in der Leere
  const throne = placesNear(world.getDimension(VOID), at ?? { x: 0, y: 0, z: 0 }, 30000, "void_throne")[0];
  if (throne) throneGate({ x: throne.x, y: throne.y - 1, z: throne.z }).catch(error => report("Riss hinter dem Thron", error));
});

/** Für Proben: alle Tore. */
export const allGates = () => gates.data;
