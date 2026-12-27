// Der Bauhof: baut, was der Weltgenerator nicht kann. Das sind Dörfer (jedes Haus steht auf seiner eigenen Höhe), Buchten (sie müssen zum Wasser zeigen), die
// Burgen und Wachtürme der Reiche, alles Einmalige (unique.js), die Unterwelt und das Ende – und was in älterem Land schon versprochen war.
//
// Strenge Regeln, damit die Welt nicht stockt:
//   1. Nachgesehen wird nie, indem etwas geladen wird: Was wohin gehört, sagt der Weltsamen (grid.js, climate.js).
//   2. Eine Baustelle zur Zeit, danach eine Pause – und nur, wenn der Server gerade mitkommt (pulse.js).
//   3. Nur dort, wo ein Spieler in der Nähe ist: Dieses Land lädt das Spiel ohnehin. Aber nie vor seinen Augen, sondern wenigstens achtzig Blöcke weit weg.
//      Nur was jemandem versprochen ist (Karte, Auftrag, Drachennest), entsteht auch schon weit voraus und zur Not vor ihm.
//   4. Wo ein Spieler gebaut hat, baut niemand mehr.
import { system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { grounds, landscape, raise, RIM, variants, work } from "./build.js";
import { register } from "./anchors.js";
import { decided, levelOf, pending, twin } from "./borders.js";
import { dig } from "./cellars.js";
import { among, awaited, biomeOf, briskly, closest, eagerly, SEAS } from "./climate.js";
import { hasOldLand } from "./era.js";
import { PUZZLE } from "./generated/puzzle.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { builtUp, comingIn, foretell, formerly, layerOf, looks, tales } from "./grid.js";
import { Relief } from "./ground.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { swept } from "./mines.js";
import { hurrying } from "./pace.js";
import { patch } from "./patch.js";
import { plot, ROOMY } from "./plot.js";
import { BUILDING, CELL, cellPlaces, closeRim, enter, entryAt, forward, hasOpenRim, isSettled, placeById, PLANNED, placesNear, Place, settle, spin, STANDING, strike, worldOf, WORLDS } from "./places.js";
import { calm, strain, stutter } from "./pulse.js";
import { Dice } from "./random.js";
import { drowned, ownerAt, plots, seatIn } from "./realms.js";
import { recent } from "./recent.js";
import { honour } from "./promises.js";
import { belongs } from "./remains.js";
import { hollow, nearest, PRIVATE, unique } from "./search.js";
import { findSpot, reach, SEAWARD, shapes, span } from "./spot.js";
import { gaps, glimpse, lived, marksOf, missing, stands } from "./torn.js";
import { findUnique, reserve } from "./unique.js";
import { makeWay } from "./vanilla.js";
import { standing, tidy } from "./cities.js";
import { suit } from "./villages.js";

export { hasOldLand };

/** So nah an einem Spieler entsteht nichts (er sähe es), und so weit weg von ihm fängt niemand an (das Land dort lädt das Spiel sonst nicht) */
const SEEN = 80, NEAR = 176;
/** Wer schon lange (Ticks) in der Nähe ist und gerade wegsieht, dem genügt dieser Abstand */
const BEHIND = 48, LONG = 2400;
/** Versprochenes, und Drachennester mit ihrer großen Landschaft: so weit voraus */
const PROMISED = 400, LAIR = 520;
/** So viele Sekunden voraus zählt, wohin jemand unterwegs ist; schneller als PACE (Blöcke je Sekunde) heißt „unterwegs“ */
const AHEAD = 8, PACE = 3;
/** So weit hält sich eine Art höchstens von ihresgleichen fern (Java: fast die halbe Breite ihres Rasters); was oft vorkommt, weniger (RULES.apart) */
const SAME = 800;
/** Um den Einstiegspunkt der Welt bleibt es ruhig */
const CALM = 180;

const cell = v => Math.floor(v / CELL), keyOf = (name, cx, cz) => `${name}/${cx},${cz}`;
const within = (cx, cz) => ({ x0: cx * CELL, z0: cz * CELL, x1: (cx + 1) * CELL - 1, z1: (cz + 1) * CELL - 1 });
const meets = (a, b) => a.x0 <= b.x1 && a.x1 >= b.x0 && a.z0 <= b.z1 && a.z1 >= b.z0;
const grow = (b, by) => ({ x0: b.x0 - by, z0: b.z0 - by, x1: b.x1 + by, z1: b.z1 + by });

// ------------------------------------------------------------------------------------------------ Was in ein Feld gehört
/**
 * Ein Vorhaben: { name, cx, cz, kinds (die erste, die passt), x, z (Wunsch), v (feste Spielart), extra (Fach im Verzeichnis), slack (so weit darf es rücken),
 * must (0 nur, wo es passt; 1 versprochen; 2 auf jeden Fall), promised, place (schon vorgemerkt), again (genau hier weiterbauen), box (Kasten in der Welt) }
 */
function job(name, cx, cz, more) {
  const found = { name, cx, cz, must: 0, slack: 28, extra: "", ...more }, { kinds, v, x, z } = found;
  const specs = kinds.flatMap(kind => (v === undefined ? variants(kind) : [variants(kind)[v]])).map(span);
  found.box = { x0: x + Math.min(...specs.map(s => s[0])), z0: z + Math.min(...specs.map(s => s[1])), x1: x + Math.max(...specs.map(s => s[2])), z1: z + Math.max(...specs.map(s => s[3])) };
  return found;
}
const crowded = (name, kind, at, far) => placesNear(WORLDS[name], at, far, kind, true).length > 0;

/** Der beste Platz für etwas an Land in seinem Feld (plot.js); undefined: Hier ist nur Wasser oder Steilhang. */
function* settleOn(dimension, cx, cz, kind, variant, { x, z }, far, except) {
  const size = span(variants(kind)[variant]), origin = within(cx, cz), around = grow({ x0: x - far + size[0], z0: z - far + size[1], x1: x + far + size[2], z1: z + far + size[3] }, ROOMY);
  const taken = yield* builtUp(dimension, around, { except, villages: false });
  return yield* plot(dimension, kind, { x, z, variant, far, origin, taken, biomes: RULES.homes[kind] });
}
/** Wohin der Bauhof etwas Vorgemerktes in seinem Feld rückt. (So erfährt auch, wer es vormerken will, vorher, wo es stehen wird: story/first.js) */
export const shifted = (dimension, cx, cz, kind, variant, wish, except) => settleOn(dimension, cx, cz, kind, variant, wish, 112, except);
/** So weit (in x und in z) rückt ein versprochenes Dorf, bevor es sich ringsum etwas Besseres sucht */
const CLOSE = 40;
/** Steiler oder nasser baut niemand, der nicht muss */
const fit = (at, most) => at && at.wet <= 0.2 && at.cost - at.crowded <= most;
/** So eben muss das Land um eine Burg sein: Dann steht wie in Java in vier von zehn Feldern der Reiche eine (gemessen: tests/lang/dichte.js). In einer Welt aus einer früheren Fassung
 *  bleibt es beim alten Maß: Dort kennt vielleicht schon jemand ein Reich, von der Landkarte oder aus einem Krieg, dessen Burg sonst nie entstünde. */
const LEVEL = 14, FORMERLY = 30;
/** Wo die Burg dieses kleineren Reichs hinkommt; undefined: im Meer oder an einer Steilwand – dann gibt es dieses Reich nicht, und sein Land fällt an die Nachbarn. */
export function* estate(dimension, seat) {
  const at = yield* settleOn(dimension, cell(seat.x), cell(seat.z), "realm_castle", seat.variant, seat, 144);
  if (fit(at, hasOldLand() ? FORMERLY : LEVEL)) {
    plots.set(seat.id, { x: at.x, z: at.z });
    return at;
  }
  drowned.add(seat.id);
  return undefined;
}

/** Fehlt einem Bauwerk, das schon steht, vielleicht ein Stück? `c`: diese Chunks, `u`: der Keller, `a`: Es war eben erst fertig, als das Spiel abstürzte (places.js) */
const ailing = ({ entry }) => Boolean(entry.c?.length || entry.u || entry.a);
/** Was schon vorgemerkt ist: von einer Karte, einem Auftrag, der Geschichte – auch aus älteren Fassungen */
function* pledged(dimension, name, cx, cz) {
  const out = [];
  for (const place of cellPlaces(name, cx, cz)) {
    const { k, v, p: [x, y, z], s, g, m } = place.entry, more = { kinds: [k], v, x, z, extra: place.key.split("/")[1] ?? "", promised: true, place };
    // (am Rand des alten Landes fehlt ihm ein Stück: Das kommt nach, sobald niemand hinsieht)
    if (s >= STANDING && ailing(place)) out.push({ ...job(name, cx, cz, { kinds: [k], v, x, z, slack: 0 }), box: place.box, mend: place });
    if (s >= STANDING || !SITES[k]) continue;
    // (heute setzte der Weltgenerator dort etwas anderes: Es bleibt trotzdem, wohin die Karte weist)
    const old = s === PLANNED && name === "overworld" && hasOldLand() && (yield* formerly(place));
    if (old) {
      out.push({ ...job(name, cx, cz, { ...more, must: 1, slack: 0 }), box: old.box, old });
      continue;
    }
    // (hat der Server mitten im Bauen aufgehört, geht es genau dort weiter)
    if (s === BUILDING) Object.assign(more, { slack: 0, again: { variant: v ?? 0, x, y, z, spread: 0 } });
    else if (g) more.slack = 0;
    else if (name === "overworld" && ["land", "rock"].includes(SITES[k].ground)) {
      // (ein Dorf rückt nur weit, wenn es dicht an seiner Stelle gar nicht geht)
      const near = k.startsWith("village_") && (yield* settleOn(dimension, cx, cz, k, v ?? 0, { x, z }, CLOSE, place.id)), at = fit(near, 26) ? near : yield* shifted(dimension, cx, cz, k, v ?? 0, { x, z }, place.id);
      if (at) Object.assign(more, { x: at.x, z: at.z, slack: 10 });
    }
    // (auch eine Stammburg sucht sich erst nebenan etwas Besseres: Vor ihrem Tor muss man anrücken können)
    const firm = ["land", "rock"].includes(SITES[k].ground) && (m ?? 0) >= MOVES;
    out.push(job(name, cx, cz, { must: firm ? 2 : 1, ...more }));
  }
  return out;
}

/** Wohin geht es von diesem Strand aufs Meer? { x, z, turn } – die Wasserkante und die Drehung, deren Seeseite dorthin zeigt */
function* seaside(dimension, { x, z }) {
  let best;
  for (const [turn, [dx, dz]] of SEAWARD.entries()) {
    for (let far = 8; far <= 72; far += 8) {
      if (!among(dimension, SEAS, x + dx * far, z + dz * far)) continue;
      // (und dahinter kommt noch mehr Meer)
      if ((!best || far < best.far) && among(dimension, SEAS, x + dx * (far + 32), z + dz * (far + 32))) best = { far, turn, x: x + dx * (far - 4), z: z + dz * (far - 4) };
      break;
    }
    yield;
  }
  return best;
}
function* shore(dimension, name, cx, cz, dice) {
  const lots = RULES.worlds[name]?.shore ?? {}, x = cx * CELL + dice.range(72, CELL - 73), z = cz * CELL + dice.range(72, CELL - 73), luck = dice.next();
  // (erst würfeln, dann suchen)
  const beach = Object.values(lots).some(([chance]) => luck < chance) && (yield* closest(dimension, Object.keys(lots), x, z, 64));
  if (!beach) return undefined;
  const [chance, list] = lots[yield* biomeOf(dimension, beach.x, beach.z)] ?? [0, []], kind = luck < chance && dice.order(list).find(k => !crowded(name, k, beach, SAME));
  const at = kind && (yield* seaside(dimension, beach));
  return at && cell(at.x) === cx && cell(at.z) === cz ? job(name, cx, cz, { kinds: [kind], x: Math.round(at.x), z: Math.round(at.z), v: variants(kind).findIndex(s => (s.turn ?? 0) === at.turn), slack: 20 }) : undefined;
}
/** Wachtürme an den Grenzen der Reiche: auf den Ecken der Felder */
function watchtower(name, cx, cz) {
  const x = cx * CELL, z = cz * CELL, dice = new Dice(0x70e2, cx, cz), own = dice.next() < 0.4 || Math.hypot(x, z) < 200 ? undefined : ownerAt(x, z);
  if (!own || entryAt(name, cx, cz, "w") || [[96, 0], [-96, 0], [0, 96], [0, -96]].every(([a, b]) => ownerAt(x + a, z + b)?.id === own.id)) return undefined;
  const design = own.design.split("/")[1], fits = variants("realm_tower").map((v, i) => [v, i]).filter(([v]) => v.name.startsWith(`watch/${design}_`));
  return fits.length ? job(name, cx, cz, { kinds: ["realm_tower"], v: dice.pick(fits)[1], x: x + 6, z: z + 6, extra: "w", slack: 4, more: { r: own.id } }) : undefined;
}

/** Steht im Feld schon, was der Generator dort setzt? (Ein anderes Bauwerk derselben Art, das eine ältere Fassung gebaut hat, zählt nicht.) */
const present = ({ kind, variant, x, z }, cx, cz) => [...cellPlaces("overworld", cx, cz)].find(place => place.kind === kind
  && (!place.standing || ((place.entry.v ?? 0) === variant && Math.hypot(place.x - x, place.z - z) < 12)));
/** In einer Welt mit altem Land wartet jedes vorhergesagte Bauwerk, bis sich sein Anker meldet: Liegt der im alten Land, kommt er nie (`look` sieht dann nach). */
const watchFor = (told, cx, cz) => ({ ...job("overworld", cx, cz, { kinds: [told.kind], v: told.variant, x: told.x, z: told.z }), box: told.box, told, seen: new Set() });
function* witnesses(dimension, cx, cz) {
  const out = [];
  // (neben Land aus einer früheren Fassung kann es zweierlei sein: Beides wird gesucht)
  for (const layer of ["land", "deep"]) {
    for (const told of yield* tales(dimension, layer, cx, cz)) if (told.natural && !present(told, cx, cz)?.standing) out.push(watchFor(told, cx, cz));
  }
  return out;
}

/** Alles, was das Script in einem Feld zu bauen hat */
export function* chores(name, cx, cz) {
  const dimension = world.getDimension(WORLDS[name]), out = yield* pledged(dimension, name, cx, cz), dice = new Dice(0xce11, cx, cz, name.length), middle = { x: (cx + 0.5) * CELL, z: (cz + 0.5) * CELL };
  if (isSettled(name, cx, cz)) {
    if (name === "overworld" && hasOpenRim(name, cx, cz)) out.push(...yield* witnesses(dimension, cx, cz));
    return out;
  }
  if (name !== "overworld") {
    const { biomes } = RULES.worlds[name], x = cx * CELL + dice.range(72, CELL - 73), z = cz * CELL + dice.range(72, CELL - 73), luck = dice.next();
    if (out.length || entryAt(name, cx, cz) || hollow(name, cx, cz)) return out;
    const lots = biomes[yield* biomeOf(dimension, x, z)];
    const kinds = lots && luck < lots[0] ? dice.order(lots[1]).filter(kind => !crowded(name, kind, { x, z }, RULES.apart[kind] ?? SAME)).slice(0, 3) : [];
    return kinds.length ? [job(name, cx, cz, { kinds, x, z })] : [];
  }
  const seat = seatIn(cx, cz), castle = seat && !placesNear(dimension, seat, 700, "realm_castle", true).some(place => place.entry.r === seat.id);
  if (castle) {
    const at = yield* estate(dimension, seat);
    if (at) out.push(job(name, cx, cz, { kinds: ["realm_castle"], v: seat.variant, x: at.x, z: at.z, must: 1, slack: 8, more: { r: seat.id }, seat }));
  }
  const told = yield* foretell(dimension, "land", cx, cz);
  if (hasOldLand()) out.push(...yield* witnesses(dimension, cx, cz));
  // (ein Dorf neben einer Burg im selben Feld ist schön, solange es nicht in ihr steht)
  const clear = box => ![...out.filter(j => !j.told && !j.mend), ...[...cellPlaces(name, cx, cz)].filter(p => !(p.kind in RULES.depths))].some(other => meets(grow(other.box, 14), box));
  if (told && !told.natural && clear(told.box)) {
    const at = yield* settleOn(dimension, cx, cz, told.kind, told.variant, told, 48);
    if (fit(at, 26)) out.push(job(name, cx, cz, { kinds: [told.kind], v: told.variant, x: at.x, z: at.z, must: 1, slack: 2 }));
  }
  const cove = !told && !out.some(j => !j.told && !j.mend) && !entryAt(name, cx, cz) && Math.hypot(middle.x, middle.z) > CALM && (yield* shore(dimension, name, cx, cz, dice));
  if (cove) out.push(cove);
  const tower = watchtower(name, cx, cz), at = tower && (yield* settleOn(dimension, cx, cz, "realm_tower", tower.v, tower, 8));
  // (dicht neben einem anderen Bauwerk steht kein Grenzturm)
  if (fit(at, 7) && !at.crowded && clear(tower.box)) out.push(job(name, cx, cz, { ...tower, x: at.x, z: at.z }));
  return out;
}

/** Felder, über die schon nachgedacht wurde: Schlüssel -> { name, cx, cz, jobs } */
const fields = new Map(), pondering = new Set();
async function ponder(name, cx, cz) {
  const key = keyOf(name, cx, cz);
  if (fields.has(key) || pondering.has(key)) return;
  pondering.add(key);
  try {
    // (am Rand älteren Landes steht vielleicht zweierlei: Erst wird entschieden, was bleibt)
    if (name === "overworld") await decided(world.getDimension(WORLDS[name]), cx, cz);
    const jobs = await work(chores(name, cx, cz), "Vorhaben");
    if (!jobs) return;                                              // (steht schon im Protokoll)
    if (jobs.length) trace("Feld", key, jobs.map(j => `${j.kinds.join("/")}${j.promised ? " (versprochen)" : ""}`).join(", "));
    fields.set(key, { name, cx, cz, jobs });
    finish(key);
  } finally {
    pondering.delete(key);
  }
}
/** Felder, über die noch nachzudenken ist: [Welt, cx, cz, Abstand]. Immer eins nach dem anderen, das nächste zuerst: So steht fest, was dort hingehört, wo gleich jemand
 *  hinkommt, und die teuren Fragen an den Weltsamen stauen sich nicht. */
let backlog = [];
async function think() {
  if (pondering.size) return;
  for (let next = backlog.shift(); next; next = backlog.shift()) await ponder(...next);
}
/** Ist in einem Feld alles getan, muss niemand mehr nachsehen. */
function finish(key, done) {
  const field = fields.get(key);
  if (!field) return;
  if (done) field.jobs = field.jobs.filter(j => j !== done);
  if (field.jobs.length) return;
  settle(field.name, field.cx, field.cz);
  closeRim(field.name, field.cx, field.cz);
  fields.delete(key);
}

// ------------------------------------------------------------------------------------------------ Bauen
/** So oft darf etwas Vorgemerktes in ein Nachbarfeld ausweichen; danach entsteht es, wo es ist, und das Gelände muss sich fügen. */
const MOVES = 2;

/** Nimmt einen Rahmen samt Inhalt fort. */
async function plunder(dimension, at) {
  dimension.setBlockType(at, "minecraft:air");
  await system.waitTicks(1);
  for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 2 })) item.remove();
}
/** Baut und trägt ein. */
async function construct({ name, cx, cz, extra, place: planned, more }, dimension, kind, spot, relief) {
  trace("baue", kind, spot.variant, spot.x, spot.y, spot.z);
  // (was sich andere Themen zu etwas Vorgemerktem gemerkt haben, bleibt)
  const { g, q, m, h, ...kept } = planned?.entry ?? {}, entry = { ...kept, k: kind, v: spot.variant, p: [spot.x, spot.y, spot.z], s: BUILDING, ...more };
  const slot = planned || !entryAt(name, cx, cz, extra) ? extra : "b", place = enter(name, cx, cz, entry, slot);
  const { lifts } = await raise(kind, { dimension, x: spot.x, y: spot.y, z: spot.z, variant: spot.variant, relief, spread: spot.spread ?? 0, former: spot.former });
  if (lifts) entry.h = lifts;
  entry.s = STANDING;
  place.save();
  recent(`ort/${place.id}`);
  // die Schwingen des Sternenreiters hängen nur in drei von fünf Sternwarten
  if (kind === "starwatch" && Math.random() > 0.6) for (const at of place.marks("elytra")) await plunder(dimension, at);
  emit("place_built", { place });
  return place;
}

/** Was im Umkreis schon steht, noch vom Generator kommt oder versprochen ist: Kästen, in die nichts hineinragen darf */
function* obstacles(dimension, name, box, self) {
  if (name === "overworld") return (yield* builtUp(dimension, box, { except: self?.id, villages: false })).map(b => grow(b, 6));
  // (im Ende auch Minecrafts Städte, soweit sie stehen bleiben)
  return [...placesNear(dimension, { x: (box.x0 + box.x1) / 2, z: (box.z0 + box.z1) / 2 }, 320, undefined, true).filter(place => place.id !== self?.id).map(place => place.box), ...standing(dimension, box)]
    .map(b => grow(b, 6));
}

/** Führt ein Vorhaben aus. Gibt den fertigen Ort zurück; undefined, wenn es dort nicht geht. */
async function carryOut(plan) {
  const { name, cx, cz, kinds, v, x, z, slack, must, box: wish } = plan, dimension = world.getDimension(WORLDS[name]), dice = new Dice(0xb0b, cx, cz, kinds.length);
  // (die Baustelle beginnt: Diese wenigen Fragen gehen vor)
  const biome = name === "overworld" && v === undefined ? await eagerly(work(biomeOf(dimension, x, z), "Landschaft")) : undefined;
  const load = (box, fn) => withLoaded(dimension, box, fn, "bau"), lists = kinds.map(kind => shapes(kind, dice, v, biome && looks(kind, biome)));
  // (kein Stück größer als nötig: Neues Land zu erzeugen, dauert am längsten)
  const area = grow(wish, slack), box = grow(area, must ? RIM : RIM - 4);
  // (im Ende: Ragt Minecrafts Endstadt herein, verschwindet sie zuerst)
  await tidy(dimension, box);
  const taken = await eagerly(work(obstacles(dimension, name, box, plan.place), "Nachbarn"));
  let place;
  await load(box, async narrow => {
    // (steht hier eine von Minecrafts Portalruinen, verschwindet sie zuerst)
    await work(makeWay(dimension, box, plan.place?.id), "Ruine räumen");
    let relief = new Relief(dimension);
    for (const [i, kind] of kinds.entries()) {
      const spot = plan.again ?? (await work(findSpot(kind, { dimension, relief, area, x, z, dice, must, list: lists[i], taken, origin: within(cx, cz) }), "Platzsuche"));
      trace(kind, spot ? `passt (${spot.cost?.toFixed(1)})` : "passt hier nicht");
      if (!spot) continue;
      suit(kind, spot, relief, within(cx, cz));
      await narrow(grounds(kind, spot));
      relief = new Relief(dimension);
      place = await construct(plan, dimension, kind, spot, relief);
      return;
    }
  });
  // die Landschaft um ein Nest reicht weit über es hinaus: eigens laden
  if (place && SITES[place.kind].zone) await landscape(place.kind, { dimension, x: place.x, y: place.y, z: place.z }, load);
  return place;
}

/** Was der Weltgenerator an einer vorgemerkten Stelle gesetzt hat, meldet sich, sobald sein Anker geladen ist. In Land, das schon vor dieser Fassung da war,
 *  steht dort nichts – dann baut der Bauhof es selbst. */
async function verify(plan) {
  // (meldet sich der Anker, bekommt der Ort einen neuen Eintrag: jedes Mal frisch nachsehen)
  const { place, name } = plan, { k, v, q = 0, p } = place.entry, anchor = Object.values(PUZZLE.anchors).find(a => a[0] === k && a[1] === v), now = () => placeById(place.id);
  if (anchor) {
    const [dx, dz] = spin(anchor[2], anchor[4], q), x = p[0] + dx, z = p[2] + dz;
    await withLoaded(world.getDimension(WORLDS[name]), { x0: x, z0: z, x1: x, z1: z }, async () => {
      for (let i = 0; i < 30 && !now()?.standing; i++) await system.waitTicks(2);
    }, "bau");
  }
  if (now()?.standing) return now();
  // Vielleicht liegt nur der Anker im alten Land, und ringsum steht ein Stück davon: Dann wird es ergänzt, nicht neu gebaut
  const dimension = world.getDimension(WORLDS[name]), all = hasOldLand() ? await work(tales(dimension, layerOf(k), plan.cx, plan.cz), "Vorhersage") : [];
  const told = all.find(t => t.natural && t.kind === k && (v === undefined || t.variant === v));
  if (told) {
    const witness = watchFor(told, plan.cx, plan.cz);
    await withLoaded(dimension, told.box, async () => {
      for (let i = 0; i < 8 && !(await observe(witness)); i++) await system.waitTicks(4);
    }, "bau");
    if (now()?.standing) return now();
  }
  trace("nicht vom Generator", k, p[0], p[2]);
  delete place.entry.g;
  delete place.entry.q;
  place.save();
  return carryOut({ ...plan, slack: 28 });
}

/** Versprochen nach einer früheren Lostabelle: Steht dort nichts davon, entsteht es genau an seiner Stelle (promises.js) */
const keepWord = ({ place, old, cx, cz }) => {
  const witness = watchFor(old, cx, cz);
  return honour(place, old, async () => {
    for (let i = 0; i < 8 && !(await observe(witness)); i++) await system.waitTicks(4);
    const now = placeById(place.id);
    return now?.standing ? now : undefined;
  });
};

// ------------------------------------------------------------------------------------------------ Am Rand des alten Landes
/** Der Anker kam nicht, obwohl sein Chunk da ist: Dann liegt der im alten Land. Steht ringsum trotzdem ein Stück des Bauwerks, kommt es ins Verzeichnis; was fehlt,
 *  merkt sich dann `dress` (anchors.js). Lädt nichts. Wahr, wenn alles geklärt ist. */
async function observe(plan) {
  const { told, name, cx, cz, seen } = plan, { kind, variant, q, x, z } = told, dimension = world.getDimension(WORLDS[name]);
  if (pending(cx, cz)) return false;
  if (present(told, cx, cz)?.standing) return true;
  const anchor = Object.values(PUZZLE.anchors).find(a => a[0] === kind && a[1] === variant), [dx, dz] = spin(anchor[2], anchor[4], q);
  if (!dimension.getBlock({ x: x + dx, y: 64, z: z + dz })) return false;
  // (er tickt gleich, wenn er da ist: Erst beim dritten Blick gilt er als verloren)
  if ((plan.looks = (plan.looks ?? 0) + 1) < 3) return false;
  if (!plan.marks) {
    const [y, range] = await work(levelOf(dimension, told), "Spuren"), shape = new Place(name, `${cx},${cz}`, { k: kind, v: variant, p: [x, y, z], q, s: STANDING });
    Object.assign(plan, { shape, range, marks: await work(marksOf(shape), "Spuren") });
  }
  // (steht auf demselben Fleck schon etwas anderes, zählen nur die Chunks, in denen es fehlt: Zwei Labyrinthe gleichen sich in vielen Mauern)
  const other = twin(plan.shape);
  if (other) {
    if (plan.other?.id !== other.id) plan.other = { id: other.id, marks: await work(marksOf(other), "Spuren") };
    for (const [key, list] of plan.other.marks) if (!missing(stands(dimension, list) ?? 0, list)) seen.add(key);
  }
  const lift = await work(glimpse(plan.shape, plan.marks, seen, plan.range), "Spuren");
  if (lift === undefined) return [...plan.marks.keys()].every(key => seen.has(key));
  if (!present(told, cx, cz)?.standing) register(name, { kind, variant, q, cx, cz, origin: { x, y: plan.shape.y + lift, z } });
  return true;
}
/** Es war eben erst fertig, als das Spiel abstürzte: Was davon kam nicht mehr auf die Platte? Einzelne Chunks merkt sich `entry.c`; wahr, wenn es ganz fehlt – oder ein Stück eines Dorfs, denn
 *  das lässt sich nicht flicken. */
async function vanished(place) {
  const { entry, dimension } = place, { gone, all } = await withLoaded(dimension, place.box, () => work(gaps(place), "Nachsehen"), "bau") ?? {};
  if (!gone) return false;
  if (gone.size) trace("nach dem Absturz", place.id, place.kind, "fehlen", gone.size, "von", all, "Chunks");
  delete entry.a;
  if (gone.size && (place.spec.parts || gone.size === all)) return true;
  if (gone.size) entry.c = [...new Set([...entry.c ?? [], ...gone])];
  place.save();
  return false;
}
/** Baut noch einmal, genau dort und genau so hoch, wie es stand. */
function anew(place) {
  const { entry, key, box } = place, { v: variant = 0, p: [x, y, z], h: former = [] } = entry, [at, extra = ""] = key.split("/"), [cx, cz] = at.split(",").map(Number);
  entry.s = BUILDING;
  delete entry.n;
  return carryOut({ name: place.world, cx, cz, kinds: [entry.k], v: variant, x, z, extra, slack: 0, must: 2, promised: true, box, place, again: { variant, x, y, z, spread: 0, former } });
}
/** So weit neben dem Bauwerk ebnet und rodet `patch` noch (in der Tiefe setzt es nur Kacheln) */
const BESIDE = 9;
/** Baut nach, was einem Bauwerk am Rand des alten Landes fehlt. Aber nie über etwas, das dort schon jemand gebaut hat, und nicht in Chunks, in denen schon ein anderes Bauwerk
 *  steht: Dort bleibt es angeschnitten. */
async function repair({ mend: place }) {
  if (place.entry.a && await vanished(place)) return anew(place);
  if (place.entry.u && !place.entry.c?.length) return dig(place);
  if (!place.entry.c?.length) return place;                                // (inzwischen hat dort jemand gebaut: `claim`)
  const { entry, dimension, box: own } = place, deep = place.kind in RULES.depths, by = deep ? 1 : BESIDE;
  const part = key => {
    const [cx, cz] = key.split(",").map(Number);
    return { x0: Math.max(own.x0, cx * 16), z0: Math.max(own.z0, cz * 16), x1: Math.min(own.x1, cx * 16 + 15), z1: Math.min(own.z1, cz * 16 + 15) };
  };
  const wide = key => {
    const [cx, cz] = key.split(",").map(Number);
    return { x0: Math.max(own.x0 - by, cx * 16), z0: Math.max(own.z0 - by, cz * 16), x1: Math.min(own.x1 + by, cx * 16 + 15), z1: Math.min(own.z1 + by, cz * 16 + 15), y0: own.y0 - 2, y1: own.y1 + by };
  };
  const whole = keys => keys.map(part).reduce((a, b) => ({ x0: Math.min(a.x0, b.x0), z0: Math.min(a.z0, b.z0), x1: Math.max(a.x1, b.x1), z1: Math.max(a.z1, b.z1) }));
  const middle = { x: (own.x0 + own.x1) / 2, z: (own.z0 + own.z1) / 2 }, others = placesNear(dimension, middle, 320, undefined, true).filter(p => p.id !== place.id && p.kind in RULES.depths === deep && meets(own, p.box)), second = twin(place);
  // (was fest gebaut ist, hält seinen ganzen Kasten frei; das andere auf demselben Fleck nur die Chunks, in denen es wirklich steht)
  const free = entry.c.filter(key => !others.some(p => p.id !== second?.id && meets(part(key), p.box)));
  let touched;
  if (free.length) await withLoaded(dimension, grow(whole(free), RIM), async () => {
    const theirs = second && (await work(marksOf(second), "Spuren")), gone = new Set(free.filter(key => !theirs?.has(key) || missing(stands(dimension, theirs.get(key)) ?? 0, theirs.get(key))));
    if (!gone.size) return;
    await swept(dimension, [...gone]);
    // (hat dort inzwischen jemand gebaut, bleibt sein Haus stehen – und das Bauwerk, wie es ist)
    const sign = await work(lived(dimension, [...gone].map(wide), belongs(place)), "Nachsehen");
    if (sign) return void trace("hier war schon jemand", place.kind, sign);
    const relief = new Relief(dimension);
    let built = 0, n = 0;
    for (const b of deep ? [] : [...gone].map(part)) {
      const seen = await work(relief.scan(b.x0, b.z0, b.x1, b.z1, 3), "Nachsehen");
      built += seen.built * seen.n;
      n += seen.n;
    }
    if (built <= n * 0.05) touched = await patch(place, gone);
  }, "bau");
  delete entry.c;
  // Schilder, Treppenecken und Platzhalter in den neuen Kacheln
  if (touched) entry.f = touched;
  place.save();
  trace(touched ? "nachgebaut" : "bleibt angeschnitten", place.kind, place.x, place.z);
  return place;
}

/** Ein Vorhaben von Anfang bis Ende; danach ist es aus der Welt, so oder so. */
async function complete(plan) {
  if (plan.told) return undefined;
  if (plan.mend) return repair(plan);
  const { name, cx, cz, place, seat } = plan, done = await (plan.old ? keepWord(plan) : place?.entry.g ? verify(plan) : carryOut(plan));
  if (done?.standing) return done;
  if (seat) drowned.add(seat.id);
  else if (place) {
    // versprochen, aber hier ging es nicht: Ein kleineres Reich ohne Burg gibt es nicht; alles andere (auch jede Stammburg) sucht sich ein Feld in der Nähe
    const { entry } = place, dimension = world.getDimension(WORLDS[name]);
    strike(name, cx, cz, plan.extra);
    if (entry.r && !variants(entry.k)[entry.v]?.info?.great) return void drowned.add(entry.r);
    if (await work(move(name, dimension, entry, cx, cz, plan.extra), "Verlegen")) return undefined;
    // (ringsum ist alles vergeben: Dann weist die Karte zum nächsten seiner Art, nie ins Leere)
    const next = await nearest(entry.k, dimension, { x: entry.p[0], y: 64, z: entry.p[2] });
    if (next) forward(name, cx, cz, next, plan.extra);
  }
  return undefined;
}

/** Verlegt etwas Vorgemerktes in das nächste freie Feld – wenn es geht, in eines mit dem richtigen Biom. Gibt den neuen Ort zurück; undefined, wenn ringsum keins frei ist. */
function* move(name, dimension, entry, cx, cz, extra) {
  const [x, , z] = entry.p, more = { m: (entry.m ?? 0) + 1, ...(entry.v === undefined ? {} : { v: entry.v }), ...(entry.d && { d: entry.d }), ...(entry.r && { r: entry.r }) }, r = reach(entry.k) + 12;
  let spare;
  for (let ring = 1; ring <= 4; ring++) {
    const cells = [];
    for (let i = -ring; i <= ring; i++) for (let j = -ring; j <= ring; j++) if (Math.max(Math.abs(i), Math.abs(j)) === ring) cells.push([cx + i, cz + j]);
    const far = ([a, b]) => Math.hypot((a + 0.5) * CELL - x, (b + 0.5) * CELL - z);
    for (const [a, b] of cells.sort((m, n) => far(m) - far(n))) {
      if (hollow(name, a, b) || isSettled(name, a, b) || entryAt(name, a, b) || (name === "overworld" && seatIn(a, b)) || kept(name, a, b) > 1) continue;
      const middle = { x: (a + 0.5) * CELL, z: (b + 0.5) * CELL }, clear = function* (at) {
        return name !== "overworld" || !(yield* comingIn(dimension, { x0: at.x - r, z0: at.z - r, x1: at.x + r, z1: at.z + r })).length;
      };
      if (!spare && (yield* clear(middle))) spare = middle;
      const at = yield* closest(dimension, RULES.homes[entry.k] ?? [], middle.x, middle.z, 56);
      yield;
      if (at && (yield* clear(at))) return forward(name, cx, cz, reserve(name, entry.k, at.x, at.z, more), extra);
    }
  }
  return spare && forward(name, cx, cz, reserve(name, entry.k, spare.x, spare.z, more), extra);
}

// ------------------------------------------------------------------------------------------------ Wann gebaut wird
/** Wohin jemand unterwegs ist: { x, z, at, dx, dz } – Blöcke je Sekunde seit dem letzten Blick */
const trail = new Map();
function track(player) {
  const { x, z } = player.location, dimension = player.dimension.id, before = trail.get(player.id), now = system.currentTick;
  if (before && now - before.at < 20) return before;
  const took = before?.dimension === dimension ? (now - before.at) / 20 : 0, far = took ? Math.hypot(x - before.x, z - before.z) : 0;
  // (weiter als sechzig Blöcke je Sekunde kommt niemand zu Fuß, zu Pferd oder im Flug: Das war eine Reise)
  const goes = took && took < 10 && far / took < 60, found = { dimension, x, z, at: now, dx: goes ? (x - before.x) / took : 0, dz: goes ? (z - before.z) / took : 0 };
  trail.set(player.id, found);
  return found;
}
/** Felder, die sich jemand freihält: `keepFree((name, cx, cz) => …)` antwortet 0 (nein), 1 (dort entscheidet der Bauhof vorerst nichts) oder 2 (und verlegt auch nichts
 *  dorthin). Sonst hätte er die besten Plätze fürs erste Dorf schon als leer abgehakt, bis die Suche danach (story/first.js) sie sich ausgesucht hat. */
let kept = () => 0, scouting = () => false;
/** `active()`: Wird gerade gesucht? So lange ruht die Suche nach dem Einmaligen (unten) */
export const keepFree = (fn, active = scouting) => void ([kept, scouting] = [fn, active]);

/** Sieht nach, wer wo ist und wohin er will, und denkt über die Felder dort nach (das kostet fast nichts). */
function look() {
  const players = everyone(), wanted = new Map();
  const add = (key, name, cx, cz, far) => (wanted.get(key)?.[3] ?? Infinity) > far && wanted.set(key, [name, cx, cz, far]);
  for (const player of players) {
    const name = worldOf(player.dimension);
    if (!name || !RULES.worlds[name] || PRIVATE.has(name)) continue;
    const { x, z } = player.location, { dx, dz } = track(player), far = NEAR + 60, ahead = Math.hypot(dx, dz) > PACE ? [0, AHEAD] : [0];
    const want = (cx, cz) => {
      const open = !isSettled(name, cx, cz), key = keyOf(name, cx, cz);
      if ((!open && !(name === "overworld" && hasOpenRim(name, cx, cz))) || fields.has(key) || (open && kept(name, cx, cz))) return;
      // (gemessen von dort, wo er in ein paar Sekunden ist; der Rand des alten Landes hat Zeit)
      add(key, name, cx, cz, away(within(cx, cz), x + dx * AHEAD / 2, z + dz * AHEAD / 2) + (open ? 0 : 400));
    };
    for (const t of ahead) {
      const px = x + dx * t, pz = z + dz * t;
      for (let cx = cell(px - far); cx <= cell(px + far); cx++) for (let cz = cell(pz - far); cz <= cell(pz + far); cz++) want(cx, cz);
    }
    // Versprochenes (auch in Feldern, die sonst erledigt sind, und wenn das Versprechen erst kam, als über das Feld schon nachgedacht war)
    for (const place of placesNear(player.dimension, player.location, LAIR + 80, undefined, true)) {
      if (place.standing && !ailing(place)) continue;
      const [cx, cz] = place.key.split("/")[0].split(",").map(Number), key = keyOf(name, cx, cz);
      if (key !== busy?.key && fields.has(key) && !fields.get(key).jobs.some(j => (j.place ?? j.mend)?.id === place.id)) fields.delete(key);
      if (!fields.has(key)) add(key, name, cx, cz, away(within(cx, cz), x, z) / 4);
    }
  }
  backlog = [...wanted.values()].sort((a, b) => a[3] - b[3]);
  think().catch(error => report("Vorhaben", error));
  // Versprochenes, das der Weltgenerator inzwischen selbst gesetzt hat
  for (const [key, field] of fields) for (const plan of [...field.jobs]) if (plan.promised && plan !== busy?.plan && placeById(plan.place.id)?.standing) finish(key, plan);
  for (const [key, field] of fields) {
    for (const plan of field.jobs) {
      if (!plan.told || plan.looking || !players.some(p => worldOf(p.dimension) === field.name && away(plan.box, p.location.x, p.location.z) < NEAR)) continue;
      plan.looking = true;
      observe(plan).then(done => done && finish(key, plan)).catch(error => report("Rand des alten Landes", error)).finally(() => (plan.looking = false));
    }
  }
  // was niemand mehr braucht, wird vergessen
  for (const [key, { name, cx, cz }] of fields) {
    if (key === busy?.key) continue;
    const near = players.some(p => worldOf(p.dimension) === name && Math.hypot((cx + 0.5) * CELL - p.location.x, (cz + 0.5) * CELL - p.location.z) < 1100);
    if (!near) fields.delete(key);
  }
}

const away = ({ x0, z0, x1, z1 }, x, z) => Math.hypot(Math.max(x0 - x, 0, x - x1), Math.max(z0 - z, 0, z - z1));
/** Kehrt jemand einem Kasten den Rücken zu? (Weiter als 105 Grad neben seiner Blickrichtung sieht er auch mit weitem Blickfeld nichts) */
function turned(player, { x0, z0, x1, z1 }) {
  const { x, z } = player.location, view = player.getViewDirection(), flat = Math.hypot(view.x, view.z);
  return flat > 0.3 && [[x0, z0], [x0, z1], [x1, z0], [x1, z1]].every(([a, b]) => ((a - x) * view.x + (b - z) * view.z) / flat < -0.26 * Math.hypot(a - x, b - z));
}
/** Wie dringend ist ein Vorhaben (klein = sehr)? undefined: Jetzt nicht – zu weit weg, oder jemand sähe zu. */
function urgency(plan, players) {
  let close = Infinity, soon = Infinity, unseen = true;
  for (const player of players) {
    if (worldOf(player.dimension) !== plan.name) continue;
    const { x, z } = player.location, { dx = 0, dz = 0 } = trail.get(player.id) ?? {}, far = away(plan.box, x, z);
    close = Math.min(close, far);
    soon = Math.min(soon, away(plan.box, x + dx * AHEAD, z + dz * AHEAD));
    if (far < SEEN) unseen &&= far >= BEHIND && turned(player, plan.box);
  }
  if (plan.promised) {
    const far = SITES[plan.kinds[0]].zone ? LAIR : PROMISED;
    // (was der Weltgenerator selbst setzt, muss nur nachsehen, wer in älterem Land unterwegs ist – oder schon davorsteht und nichts findet)
    if (plan.place.entry.g && !hasOldLand() && close > 40) return undefined;
    return Math.min(close, soon) <= far ? close : undefined;
  }
  if (Math.min(close, soon) > NEAR) return undefined;
  // Wer lange in der Nähe bleibt, etwa weil er dort wohnt, fände es sonst nie: Nach einer Weile genügt es, dass er ihm den Rücken zukehrt
  plan.since ??= system.currentTick;
  const seen = close < SEEN && !(unseen && system.currentTick - plan.since > LONG);
  return seen || soon < Math.min(close, SEEN) / 2 ? undefined : close + 1000;
}

/** Die Baustelle: { key, plan }; bis wann danach Pause ist; seit wann das Dringendste schon wartet */
let busy, rest = 0, waiting = 0;
/** So lange (Ticks) wartet Versprochenes auf einen ruhigen Augenblick – und alles andere, falls der Server nie ganz zur Ruhe kommt */
const HASTE = 200, PATIENCE = 3600;
function hire() {
  if (busy || hurrying()) return;
  const now = system.currentTick, players = everyone();
  let best, low = Infinity, key;
  for (const [k, field] of fields) {
    for (const plan of field.jobs) {
      if (plan.told || (plan.later ?? 0) > now || (plan.mend && pending(plan.cx, plan.cz))) continue;
      const d = urgency(plan, players);
      if (d < low) [best, low, key] = [plan, d, k];
    }
  }
  if (!best) return void (waiting = 0);
  waiting ||= now;
  // (steht jemand schon fast davor, zählt nur noch das)
  const urgent = best.promised && low < 160, waited = now - waiting;
  if (best.promised && placeById(best.place.id)?.standing) return void finish(key, best);
  if (!urgent && (now < rest || !(calm() || (best.promised && waited > HASTE) || (waited > PATIENCE && strain() < 0.15)))) return;
  waiting = 0;
  start(key, best);
}
async function start(key, plan) {
  busy = { key, plan };
  const begun = system.currentTick;
  try {
    await complete(plan);
    finish(key, plan);
  } catch (error) {
    // gerade zu viel los: in einer Minute noch einmal
    if (error instanceof NotNow) {
      plan.later = system.currentTick + 1200;
      trace("später", key, error.message);
    } else {
      report(`Bauhof ${key}`, error);
      plan.later = system.currentTick + 6000;
      if ((plan.failed = (plan.failed ?? 0) + 1) > 2) finish(key, plan);
    }
  } finally {
    busy = undefined;
    const took = system.currentTick - begun;
    // hat es den Server angestrengt, darf er sich lange erholen
    rest = system.currentTick + (strain() > 0.05 || stutter() > 0.2 ? Math.min(2400, took * 9) : 40 + took);
  }
}

// Wo ein Spieler baut oder gräbt, ist kein Bauplatz mehr
function claim({ block, player }) {
  const name = worldOf(player.dimension);
  if (!name) return;
  for (const [key, field] of fields) {
    if (field.name !== name) continue;
    for (const plan of [...field.jobs]) {
      if (plan.promised || plan.told || plan === busy?.plan || away(plan.box, block.x, block.z) >= 6) continue;
      if (plan.mend) {
        delete plan.mend.entry.c;
        delete plan.mend.entry.u;
        delete plan.mend.entry.a;
        plan.mend.save();
      }
      finish(key, plan);
    }
  }
}
world.afterEvents.playerPlaceBlock.subscribe(claim);

// ------------------------------------------------------------------------------------------------ Sofort (für Proben und Befehle)
/** Baut alles, was in ein Feld gehört, jetzt gleich – auch was der Weltgenerator dort setzt, steht danach im Verzeichnis. */
export async function settleCell(name, cx, cz) {
  const key = keyOf(name, cx, cz), dimension = world.getDimension(WORLDS[name]);
  await eagerly((async () => {
    await ponder(name, cx, cz);
    while (pondering.has(key)) await system.waitTicks(2);
  })());
  for (let i = 0; i < 12 && fields.get(key)?.jobs.length; i++) {
    while (busy) await system.waitTicks(5);
    const plan = fields.get(key)?.jobs[0];
    if (plan) await start(key, plan);
  }
  if (name !== "overworld") return;
  for (const layer of ["land", "deep"]) {
    const told = await work(foretell(dimension, layer, cx, cz), "Vorhersage");
    if (told?.natural) await fetch(dimension, cx, cz, told);
  }
}
/** Lässt den Weltgenerator ein Bauwerk erzeugen und wartet, bis es sich gemeldet hat. */
async function fetch(dimension, cx, cz, { kind, box }) {
  const there = () => [...cellPlaces("overworld", cx, cz)].find(place => place.kind === kind && place.standing);
  if (!there()) {
    await withLoaded(dimension, box, async () => {
      for (let i = 0; i < 60 && !(there() && !there().entry.f); i++) await system.waitTicks(2);
    }, "probe");
  }
  return there();
}
/** Nur für Proben: ergänzt sofort, was einem Bauwerk am Rand des alten Landes fehlt */
export const mendNow = place => repair({ mend: place });
/** Baut etwas Vorgemerktes sofort und gibt den fertigen Ort zurück – auch wenn es ein Feld weiter ziehen musste. */
export async function realize(place) {
  let now = place;
  for (let i = 0; i < 20 && now && !now.standing && !PRIVATE.has(now.world); i++) {
    const [cx, cz] = now.key.split("/")[0].split(",").map(Number);
    if (now.entry.g) await fetch(now.dimension, cx, cz, { kind: now.kind, box: now.box });
    if (!now.standing) await settleCell(now.world, cx, cz);
    now = placeById(place.id);
  }
  return now;
}
/** Die Suche nach dem Einmaligen kostet in einer neuen Welt viele Sekunden Rechenzeit. Sie läuft nebenher und lässt jedem Feld den Vortritt, über das der Bauhof gerade
 *  nachdenkt, und jeder anderen Suche, auf die jemand wartet – außer jemand wartet auf ihr eigenes Ergebnis (`asking`). Solange das erste Dorf der Welt gesucht wird, ruht sie. */
const POLITE = 8, REST = 20;
let asking = 0;
function* humble(search) {
  for (;;) {
    while (!asking && scouting()) yield REST;
    if (!asking && (awaited() || pondering.size || backlog.length)) yield POLITE;
    const { done, value } = search.next();
    if (done) return value;
    yield value;
  }
}
/** Sucht die einmaligen Orte – läuft die Suche schon, wartet es auf diese: Zwei zugleich merkten alles doppelt vor. */
let seeking;
const seekUnique = () => (seeking ??= work(humble(findUnique()), "Einmaliges").finally(() => (seeking = undefined)));
/** Darauf wartet jemand (`pace`: climate.js) */
async function awaitUnique(pace) {
  asking++;
  try {
    return await pace(seekUnique());
  } finally {
    asking--;
  }
}
/** Dasselbe sofort, ohne Rücksicht auf die Ticks (für Proben und Befehle) */
export const prepareUnique = () => awaitUnique(eagerly);

// ------------------------------------------------------------------------------------------------ Von Anfang an
let ready = false;
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
world.afterEvents.worldLoad.subscribe(() => {
  every(20, () => {
    if (!everyone().length) return;
    if (!ready) {
      ready = true;
      // (der Bauhof wartet nicht darauf: Sonst stünde in einer neuen Welt minutenlang nichts, auch nichts Versprochenes)
      unique.find = () => awaitUnique(briskly);
      seekUnique().finally(() => (unique.find = undefined));
      every(40, look, "Bauhof");
    }
    hire();
  }, "Bauhof");
});
