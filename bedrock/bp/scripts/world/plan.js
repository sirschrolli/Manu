// Plant und baut die Welt vor den Spielern her: Sobald jemand in die Nähe eines noch leeren Feldes kommt, wird gewürfelt, was dort steht (nach den
// Häufigkeiten der Java-Mod je Biom), ein Platz gesucht, geebnet und gebaut – weit genug voraus, dass es beim Ankommen schon immer da war.
import { BiomeTypes, system, world } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { everyone } from "../core/everyone.js";
import { every, report } from "../core/time.js";
import { grounds, landscape, raise, variants, work } from "./build.js";
import { RULES } from "./generated/rules.js";
import { SITES } from "./generated/sites.js";
import { Relief } from "./ground.js";
import { NotNow, trace, withLoaded } from "./load.js";
import { hurrying } from "./pace.js";
import { BUILDING, CELL, enter, entryAt, forward, isSettled, placeById, PLANNED, placesNear, settle, STANDING, strike, worldOf, WORLDS } from "./places.js";
import { Dice } from "./random.js";
import { drowned, greatSeats, lesserSeat, ownerAt, REALM_CELL } from "./realms.js";
import { align, findSpot, reach, shapes } from "./spot.js";

/** So viel Rand bleibt in jedem Feld frei – zwei Bauwerke haben also mindestens das Doppelte zwischen sich */
const EDGE = 16;
/** So nah an den Rand eines Feldes muss jemand kommen, damit es bebaut wird: weit genug, dass alles steht, bevor es für sein Gerät zählt (pace.js: CLOSE) */
const NEAR = 208;
/** Drachennester mit ihrer Landschaft brauchen am längsten. Ihr Platz steht aber seit dem ersten Tag der Welt fest: Sobald jemand so nah kommt, entstehen sie
 *  auf Vorrat, eins nach dem anderen, das nächste zuerst. */
const NEAR_LAIR = 700;
const lairs = Object.keys(SITES).filter(kind => SITES[kind].zone);
/** Ist (oder wird) dieses Feld ein Drachennest? */
const isLair = (name, cx, cz) => Boolean(SITES[entryAt(name, cx, cz)?.kind]?.zone);
/** So weit hält sich eine Art von ihresgleichen fern (Java: fast die halbe Breite ihres Rasters): Nicht drei Schmugglerhöhlen an einem Strand */
const SAME = 800, SAME_DEEP = 560;
/** Um den Einstiegspunkt der Welt bleibt es ruhig */
const CALM = 60;
const queue = new Map(), later = new Map();
/** Die meiste Zeit vergeht damit, auf geladenes Land zu warten. Darum gehen Späher voraus und sehen nach, was wohin gehört (die Hälfte der Felder bleibt leer
 *  und ist damit schon erledigt), und zwei Trupps bauen; ein dritter kümmert sich nur um die Drachennester, denn an so einem sitzt er eine Minute. Jeder lädt
 *  in seiner eigenen Reihe (load.js). Reihe -> Feld, an dem er gerade ist */
const SCOUTS = ["vor1", "vor2", "vor3"], CREWS = ["bau", "bau2"], LAIRS = "bau3", inWork = new Map();
/** Was die Späher herausgefunden haben: Feld -> Vorhaben (explore) */
const known = new Map();
/** Was die Trupps gerade bauen wollen, bevor es im Verzeichnis steht: Feld -> { name, kind, x, z } */
const coming = new Map();

const keyOf = (name, cx, cz) => `${name}/${cx},${cz}`;
const cell = v => Math.floor(v / CELL);
const inner = (cx, cz) => ({ x0: cx * CELL + EDGE, z0: cz * CELL + EDGE, x1: (cx + 1) * CELL - EDGE - 1, z1: (cz + 1) * CELL - EDGE - 1 });

// ------------------------------------------------------------------------------------------------ Was es nur einmal gibt
/** Drachennester, Siegelkreis, Atoll: jedes in seinem Sechstel, so weit draußen wie in Java. Beim ersten Mal gesucht und vorgemerkt. */
const SECTORS = ["fire", "ice", "lightning", "nature", "earth", "water"].map(e => `${e}_dragon_lair`);

/** Die nächste Stelle eines Bioms im Umkreis, ohne etwas zu laden (4 ms, wenn es nah ist; das Spiel verlangt mindestens 128 Blöcke Höhe). */
function biomeNear(dimension, biome, x, z, radius) {
  if (!BiomeTypes.get(biome)) return undefined;
  try {
    return dimension.calculateClosestBiomeFromSeed({ x, y: 64, z }, biome, { boundingSize: { x: radius * 2, y: 128, z: radius * 2 } });
  } catch (error) {
    report(`Biomsuche ${biome}`, error);
    return undefined;
  }
}

/** Die nächste Stelle, an die eine Art gehört: { x, z, d }. Liegt eine näher als `enough`, wird nicht weiter gesucht. (Weit weg dauert jede Frage nach einem
 *  Biom zehn Millisekunden: dann `yield* closely(…)`, das nach jeder abgibt.) */
function* closely(dimension, kind, x, z, radius, enough = 0) {
  let best;
  for (const biome of RULES.homes[kind] ?? []) {
    const at = biomeNear(dimension, biome, x, z, radius), d = at && Math.hypot(at.x - x, at.z - z);
    if (at && (!best || d < best.d)) best = { x: at.x, z: at.z, d };
    if (best?.d <= enough) break;
    yield;
  }
  return best;
}
function closest(...what) {
  const steps = closely(...what);
  for (;;) {
    const { done, value } = steps.next();
    if (done) return value;
  }
}
/** Von der Grenze eines Bioms ein Stück hinein: Ringsum wird nachgesehen, auf welcher Seite es weitergeht. */
function* inside(dimension, kind, { x, z }, step = 64) {
  let dx = 0, dz = 0;
  const good = [];
  for (let k = 0; k < 8; k++) {
    const a = (k * Math.PI) / 4, px = x + Math.cos(a) * step, pz = z + Math.sin(a) * step;
    if ((closest(dimension, kind, px, pz, 64, 12)?.d ?? 99) <= 12) {
      dx += Math.cos(a);
      dz += Math.sin(a);
      good.push([px, pz]);
    }
    yield;
  }
  const far = Math.hypot(dx, dz);
  // (rundum dasselbe Biom: mitten darin)
  if (!good.length || far < 0.5) return { x, z };
  const deep = { x: x + (dx / far) * step, z: z + (dz / far) * step };
  if ((closest(dimension, kind, deep.x, deep.z, 64, 12)?.d ?? 99) <= 12) return deep;
  return { x: good[0][0], z: good[0][1] };
}

/** Zwischen der Hauptinsel und den äußeren Inseln des Ends ist tausend Blöcke weit nichts als Leere. */
const hollow = (name, cx, cz) => name === "end" && Math.hypot((cx + 0.5) * CELL, (cz + 0.5) * CELL) < 1060;
function free(name, x, z) {
  const cx = cell(x), cz = cell(z);
  return !isSettled(name, cx, cz) && !entryAt(name, cx, cz) && Math.hypot(x, z) > 160;
}
/** Rückt eine Koordinate so weit in ihr Feld hinein, dass bis zum Rand `rim` Blöcke bleiben. */
const within = (v, c, rim) => Math.max(c * CELL + rim, Math.min((c + 1) * CELL - rim - 1, v));
/** Eine Stelle in diesem Feld, an die eine Art gehört; undefined, wenn das Feld vergeben ist oder dort nichts passt. */
function homeIn(name, dimension, kind, cx, cz, near) {
  if (hollow(name, cx, cz) || isSettled(name, cx, cz) || entryAt(name, cx, cz) || promised(name, cx, cz)) return undefined;
  const middle = { x: (cx + 0.5) * CELL, z: (cz + 0.5) * CELL }, from = near ?? middle;
  const at = closest(dimension, kind, from.x, from.z, near ? 64 : 100, 8);
  // nicht zu nah an den Rand des Feldes, dort bliebe kein Platz
  return at && cell(at.x) === cx && cell(at.z) === cz ? { x: within(at.x, cx, 72), z: within(at.z, cz, 72) } : undefined;
}

/** Merkt ein Bauwerk für ein Feld vor; gebaut wird es, wenn jemand in die Nähe kommt. */
export function reserve(name, kind, x, z, extra = {}) {
  known.delete(keyOf(name, cell(x), cell(z)));
  return enter(name, cell(x), cell(z), { k: kind, p: [Math.round(x), 64, Math.round(z)], s: PLANNED, ...extra });
}

function* findUnique() {
  const dimension = world.getDimension(WORLDS.overworld), dice = new Dice(0x0e57), base = dice.next() * Math.PI * 2;
  const wanted = [...SECTORS.map((kind, i) => [kind, base + (i * Math.PI) / 3, 0.5]), ["seal_circle", dice.next() * Math.PI * 2, Math.PI], ["sunken_atoll", dice.next() * Math.PI * 2, Math.PI]];
  for (const [kind, angle, wide] of wanted) {
    if (!SITES[kind] || placesNear(dimension, { x: 0, z: 0 }, 6000, kind, true).length) continue;
    const [low, high] = RULES.alone[kind], middle = (low + high) / 2;
    let best;
    // erst im eigenen Sechstel, dann ringsum: Wo liegt das passende Biom in der richtigen Entfernung?
    for (let i = 0; i < 18 && !best; i++) {
      const a = angle + (i < 6 ? (dice.next() - 0.5) * 2 * wide : ((i - 6) * Math.PI) / 6), r = i % 2 ? middle : dice.range(low, high);
      const x = Math.round(Math.cos(a) * r), z = Math.round(Math.sin(a) * r), found = yield* closely(dimension, kind, x, z, i < 6 ? 640 : 1024);
      if (!found) continue;
      // ein Stück weiter hinein ins Biom, nicht genau auf die Grenze
      const { x: px, z: pz } = yield* inside(dimension, kind, found), far = Math.hypot(px, pz);
      if (far > low * 0.8 && far < high * 1.2 && free("overworld", px, pz)) best = [px, pz];
    }
    // findet sich kein passendes Biom, dann eben irgendwo in der richtigen Entfernung
    for (let i = 0; i < 30 && !best; i++) {
      const a = angle + (dice.next() - 0.5) * 2 * wide, r = dice.range(low, high), x = Math.cos(a) * r, z = Math.sin(a) * r;
      if (free("overworld", x, z)) best = [x, z];
    }
    if (best) reserve("overworld", kind, ...best);
    trace("einmalig", kind, best?.map(Math.round), best ? "" : "ohne Platz");
    yield;
  }
  // Die vier Stammburgen: jede genau einmal, gleich in welchem Feld sie ihr Biom gefunden hat. Vorgemerkt in einem Feld, das schon erledigt ist, entstünde
  // sie nie (so war es in Welten bis Weihnachten 2026: Lag der Sitz am Rand eines Feldes, fehlte das Reich) – dann sucht sie sich ein neues.
  for (const seat of greatSeats()) {
    const all = placesNear(dimension, seat, 4000, "realm_castle", true).filter(place => place.entry.r === seat.id);
    const home = all.find(place => place.standing) ?? all.find(place => !isSettled("overworld", cell(place.x), cell(place.z)));
    for (const place of all) if (place !== home && !place.standing) strike("overworld", cell(place.x), cell(place.z));
    drowned.delete(seat.id);
    if (home) continue;
    const found = yield* closely(dimension, "realm_castle", seat.x, seat.z, 768);
    const at = [found, seat].find(spot => spot && free("overworld", spot.x, spot.z)) ?? (yield* elsewhere("overworld", dimension, "realm_castle", seat.x, seat.z, 6));
    if (at) reserve("overworld", "realm_castle", at.x, at.z, { v: seat.variant, r: seat.id });
    trace("Stammburg", seat.id, at ? `${Math.round(at.x)},${Math.round(at.z)}` : "ohne Platz");
    yield;
  }
}

// ------------------------------------------------------------------------------------------------ Ein Feld bebauen
/** Was in einem Feld auf jeden Fall steht: Vorgemerktes oder der Sitz eines Reichs. */
function promised(name, cx, cz) {
  const entry = entryAt(name, cx, cz);
  if (entry && entry.entry.s < STANDING) return entry.entry;
  if (name !== "overworld") return undefined;
  const seat = lesserSeat(Math.floor((cx * CELL) / REALM_CELL), Math.floor((cz * CELL) / REALM_CELL));
  if (seat && cell(seat.x) === cx && cell(seat.z) === cz) return { k: "realm_castle", v: seat.variant, r: seat.id, p: [seat.x, 64, seat.z] };
  return undefined;
}

/** Nimmt einen Rahmen samt Inhalt fort. */
async function plunder(dimension, at) {
  dimension.setBlockType(at, "minecraft:air");
  await system.waitTicks(1);
  for (const item of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 2 })) item.remove();
}

/** Baut und trägt ein. */
async function construct(name, dimension, cx, cz, kind, spot, relief, extra, more) {
  trace("baue", kind, spot.variant, spot.x, spot.y, spot.z);
  const entry = { k: kind, v: spot.variant, p: [spot.x, spot.y, spot.z], s: BUILDING, ...more };
  enter(name, cx, cz, entry, extra);
  const { lifts } = await raise(kind, { dimension, x: spot.x, y: spot.y, z: spot.z, variant: spot.variant, relief, spread: spot.spread ?? 0 });
  if (lifts) entry.h = lifts;
  entry.s = STANDING;
  const place = enter(name, cx, cz, entry, extra);
  // die Schwingen des Sternenreiters hängen nur in drei von fünf Sternwarten
  if (kind === "starwatch" && Math.random() > 0.6) for (const at of place.marks("elytra")) await plunder(dimension, at);
  emit("place_built", { place });
}

const biomeAt = (dimension, x, y, z) => {
  try {
    return dimension.getBiome({ x, y, z })?.id;
  } catch {
    return undefined;
  }
};

/** Steht im Umkreis schon so etwas, oder ist gerade eins im Bau? */
const crowded = (name, here, kind, { x, z }, far) => placesNear(WORLDS[name], { x, z }, far, kind, true).length > 0
  || [...coming].some(([key, other]) => key !== here && other.name === name && other.kind === kind && Math.hypot(other.x - x, other.z - z) < far);

/** Sieht nach, was in ein Feld gehört, und lädt dafür nur einen Chunk. Gibt das Vorhaben zurück; undefined: Hier entsteht nichts. */
async function explore(name, cx, cz, line) {
  const dimension = world.getDimension(WORLDS[name]), rules = RULES.worlds[name] ?? {}, dice = new Dice(0xce11, cx, cz, name.length), here = keyOf(name, cx, cz);
  const sure = promised(name, cx, cz), x = sure?.p[0] ?? cx * CELL + dice.range(72, CELL - 73), z = sure?.p[2] ?? cz * CELL + dice.range(72, CELL - 73);
  const luck = dice.next(), depth = dice.next(), rare = (kind, far = SAME) => !crowded(name, here, kind, { x, z }, far);
  let kinds = [], deep;
  await withLoaded(dimension, { x0: x, z0: z, x1: x, z1: z }, () => {
    const relief = new Relief(dimension), top = relief.at(x, z)?.y ?? 64, biome = biomeAt(dimension, x, top, z), lots = rules.biomes?.[biome];
    if (sure) kinds = [sure.k];
    else if (lots && luck < lots[0] && Math.hypot(x, z) > CALM + 60) kinds = dice.order(lots[1]).filter(kind => rare(kind)).slice(0, 5);
    trace("Feld", cx, cz, biome, "Los", luck.toFixed(2), "von", lots?.[0], kinds.join(","));
    const under = rules.deep?.[biomeAt(dimension, x, -30, z)] ?? rules.deep?.[biome];
    if (under && depth < under[0]) deep = dice.order(under[1]).find(kind => rare(kind, SAME_DEEP));
  }, line);
  // am Ufer: was an die Wasserkante gehört, kommt vor allem anderen
  const shore = sure ? undefined : await work(findShore(dimension, rules.shore, x, z, inner(cx, cz), dice, rare), "Ufersuche");
  if (shore) kinds = [shore.kind, ...kinds];
  return kinds.length || deep ? { dice, x, z, kinds, deep, shore } : undefined;
}

/** Bebaut ein Feld; danach gilt es als erledigt. `crew`: die Reihe, in der geladen wird */
async function develop(name, cx, cz, crew) {
  const dimension = world.getDimension(WORLDS[name]), here = keyOf(name, cx, cz), load = (box, fn) => withLoaded(dimension, box, fn, crew);
  const area = inner(cx, cz), sure = promised(name, cx, cz), { dice, x, z, shore, ...wishes } = known.get(here) ?? (await explore(name, cx, cz, crew)) ?? { kinds: [] };
  known.delete(here);
  let { kinds, deep } = wishes;
  // (wurde das Feld beim letzten Mal mittendrin abgebrochen, weil zu viel anderes geladen war: Was steht, wird nicht noch einmal gebaut)
  const done = extra => entryAt(name, cx, cz, extra)?.standing;
  if (done()) kinds = [];
  if (done("t")) deep = undefined;
  // (Versprochenes kann überall liegen, auch dicht am Rand: Es rückt so weit hinein, dass es Platz hat)
  const rim = sure ? Math.min(CELL / 2 - 1, reach(sure.k)) : 0, mid = shore ?? { x: within(x, cx, rim), z: within(z, cz, rim) }, snap = v => Math.round(v / 16) * 16;
  /** Das Land rings um eine Stelle, in ganzen Chunks und nicht über das Feld hinaus. So klein wie möglich: Neues Land zu erzeugen, dauert am längsten. */
  const land = (at, r) => ({ x0: Math.max(cx * CELL, snap(at.x - r)), z0: Math.max(cz * CELL, snap(at.z - r)),
    x1: Math.min((cx + 1) * CELL, snap(at.x + r)) - 1, z1: Math.min((cz + 1) * CELL, snap(at.z + r)) - 1 });
  const first = kinds.findIndex(kind => sure || !crowded(name, here, kind, mid, SAME));
  if (first >= 0) {
    let list = shapes(kinds[first], dice, sure?.v), box = land(mid, reach(kinds[first], list) + 40);
    await load(box, async narrow => {
      let relief = new Relief(dimension);
      for (const kind of kinds.slice(first)) {
        if (kind !== kinds[first]) {
          // (inzwischen ist vielleicht nebenan dasselbe entstanden)
          if (crowded(name, here, kind, mid, SAME)) continue;
          list = shapes(kind, dice);
          const wide = land(mid, reach(kind, list) + 40);
          // (größer als das davor: Dann braucht es auch mehr Land)
          if (wide.x0 < box.x0 || wide.z0 < box.z0 || wide.x1 > box.x1 || wide.z1 > box.z1) {
            await narrow(wide);
            [box, relief] = [wide, new Relief(dimension)];
          }
        }
        const room = { x0: Math.max(area.x0, box.x0 + 8), z0: Math.max(area.z0, box.z0 + 8), x1: Math.min(area.x1, box.x1 - 8), z1: Math.min(area.z1, box.z1 - 8) };
        // Versprochenes sucht sich erst nebenan etwas Besseres; an Land entsteht es am Ende trotzdem (eine Stammburg gleich hier)
        const must = !sure ? 0 : ["land", "rock"].includes(SITES[kind].ground) && ((sure.m ?? 0) >= MOVES || variants(kind)[sure.v]?.info?.great) ? 2 : 1;
        const spot = await work(findSpot(kind, { dimension, relief, area: room, x: mid.x, z: mid.z, dice, must, list }), "Platzsuche");
        trace(kind, spot ? `passt (${spot.cost.toFixed(1)})` : "passt hier nicht");
        if (!spot || (!sure && crowded(name, here, kind, spot, SAME))) continue;
        coming.set(here, { name, kind, x: spot.x, z: spot.z });
        // Gebaut wird nahe an Spielern gemächlich. Solange bleibt nur der Bauplatz geladen: Das ganze Suchgebiet besetzte so viel von dem, was das Spiel dem
        // Paket an Chunks erlaubt, dass nirgends sonst etwas entstünde.
        await narrow(grounds(kind, spot));
        await construct(name, dimension, cx, cz, kind, spot, relief, "", sure?.r && { r: sure.r });
        break;
      }
    });
  }
  // (gegraben wird an der ersten Stelle, auch wenn der Strand woanders liegt)
  if (deep) {
    await load(land({ x, z }, reach(deep) + 24), async () => {
      const relief = new Relief(dimension), den = dig(cx, cz, deep, x, z, dice, relief);
      if (den) await construct(name, dimension, cx, cz, deep, den, relief, "t");
    });
  }
  if (name === "overworld" && first >= 0 && !done("w")) await watchtower(dimension, cx, cz, dice, load);
  const left = entryAt(name, cx, cz), zone = left?.standing && SITES[left.kind].zone;
  // die Landschaft um ein Nest reicht über das Feld hinaus: eigens laden
  if (zone) await landscape(left.kind, { dimension, x: left.x, y: left.y, z: left.z }, load);
  if (left && left.entry.s < STANDING) {
    // versprochen, aber hier ging es nicht: Ein kleineres Reich ohne Burg gibt es nicht; alles andere (auch jede Stammburg) sucht sich das Nachbarfeld
    strike(name, cx, cz);
    if (sure?.r && !variants(sure.k)[sure.v]?.info?.great) drowned.add(sure.r);
    else if (sure) await work(move(name, dimension, sure, cx, cz), "Verlegen");
  } else if (sure?.r && !left) drowned.add(sure.r);
  settle(name, cx, cz);
}

/** So oft darf etwas Vorgemerktes in ein Nachbarfeld ausweichen; danach entsteht es, wo es ist, und das Gelände muss sich fügen. */
const MOVES = 2;
/** Das nächste freie Feld ringsum – wenn es geht, eines mit dem richtigen Biom: eine Stelle darin, { x, z }. */
function* elsewhere(name, dimension, kind, x, z, rings = 4) {
  const cx = cell(x), cz = cell(z);
  let spare;
  for (let r = 1; r <= rings; r++) {
    const ring = [];
    for (let i = -r; i <= r; i++) for (let j = -r; j <= r; j++) if (Math.max(Math.abs(i), Math.abs(j)) === r) ring.push([cx + i, cz + j]);
    ring.sort((a, b) => Math.hypot((a[0] + 0.5) * CELL - x, (a[1] + 0.5) * CELL - z) - Math.hypot((b[0] + 0.5) * CELL - x, (b[1] + 0.5) * CELL - z));
    for (const [a, b] of ring) {
      if (hollow(name, a, b) || isSettled(name, a, b) || entryAt(name, a, b) || promised(name, a, b)) continue;
      spare ??= { x: (a + 0.5) * CELL, z: (b + 0.5) * CELL };
      const at = homeIn(name, dimension, kind, a, b);
      yield;
      if (at) return at;
    }
  }
  return spare;
}
/** Verlegt etwas Vorgemerktes dorthin. */
function* move(name, dimension, entry, cx, cz) {
  const { p: [x, , z], k, v, r, m = 0 } = entry, at = yield* elsewhere(name, dimension, k, within(x, cx, 0), within(z, cz, 0));
  if (at) forward(name, cx, cz, reserve(name, k, at.x, at.z, { m: m + 1, ...(v === undefined ? {} : { v }), ...(r ? { r } : {}) }));
}

/** Sucht in der Nähe einen Strand, ohne etwas zu laden. */
function* findShore(dimension, lots, x, z, area, dice, rare) {
  if (!lots) return undefined;
  for (const [biome, [chance, list]] of Object.entries(lots)) {
    const at = biomeNear(dimension, biome, x, z, 128);
    yield;
    if (!at || at.x < area.x0 + 24 || at.x > area.x1 - 24 || at.z < area.z0 + 24 || at.z > area.z1 - 24) continue;
    const kind = dice.next() < chance ? dice.order(list).find(k => rare(k)) : undefined;
    if (kind) return { kind, x: Math.round(at.x), z: Math.round(at.z) };
  }
  return undefined;
}

/** Tief im Fels: braucht keinen Platz an der Oberfläche. Gibt den Platz zurück. */
function dig(cx, cz, kind, x, z, dice, relief) {
  const [low, high] = RULES.depths[kind], variant = dice.int(variants(kind).length), spec = variants(kind)[variant], b = spec.box;
  // ganz im eigenen Feld: Nur das ist geladen
  const fit = (v, c, low, high, corner) => {
    const least = c * CELL + 2 - low, most = (c + 1) * CELL - 3 - high;
    return align(Math.max(least, Math.min(most, v)), corner, least, most);
  };
  x = fit(x, cx, b[0], b[3], spec.tiles[0][0]);
  z = fit(z, cz, b[2], b[5], spec.tiles[0][2]);
  const top = relief.survey(x - 16, z - 16, x + 16, z + 16, 8);
  if (!top.n) return undefined;
  const y = Math.min(dice.range(low, high), top.low - spec.box[4] - 10);
  return y + spec.box[1] < -58 ? undefined : { x, y, z, variant };
}

/** Wachtürme an den Grenzen der Reiche: auf den Ecken der Felder, wo sonst nichts steht (so nah an der Ecke, dass auch das Ebnen in den freien Rändern bleibt). */
async function watchtower(dimension, cx, cz, dice, load) {
  const x = cx * CELL, z = cz * CELL;
  if (dice.next() < 0.4 || Math.hypot(x, z) < 200) return;
  const own = ownerAt(x, z);
  if (!own || [[96, 0], [-96, 0], [0, 96], [0, -96]].every(([a, b]) => ownerAt(x + a, z + b)?.id === own.id)) return;
  const design = own.design.split("/")[1], fits = variants("realm_tower").map((v, i) => [v, i]).filter(([v]) => v.name.startsWith(`watch/${design}_`));
  if (!fits.length) return;
  await load({ x0: x - 32, z0: z - 32, x1: x + 31, z1: z + 31 }, async () => {
    const relief = new Relief(dimension), area = { x0: x - 10, z0: z - 10, x1: x + 10, z1: z + 10 };
    const spot = await work(findSpot("realm_tower", { dimension, relief, area, x, z, dice, variant: dice.pick(fits)[1] }), "Wachturm");
    trace("realm_tower", spot ? `passt (${spot.cost.toFixed(1)})` : "passt hier nicht");
    if (spot) await construct("overworld", dimension, cx, cz, "realm_tower", spot, relief, "w", { r: own.id });
  });
}

// ------------------------------------------------------------------------------------------------ Der Bauhof
/** Wohin jemand unterwegs ist: { x, z, at, dx, dz } – Blöcke je Sekunde seit dem letzten Blick */
const trail = new Map();
/** So viele Sekunden voraus wird sein Weg bebaut; was er in weniger als SOON erreicht, ist nicht mehr zu schaffen; schneller als PACE heißt „unterwegs“ */
const AHEAD = 32, SOON = 5, PACE = 3;
/** Weiter weg als so viele Blöcke braucht es niemand mehr; ab dieser Dringlichkeit (urgency) liegt ein Feld nicht auf dem Weg und hat Zeit */
const GONE = 700, ASIDE = 400;
function track(player) {
  const { x, z } = player.location, dimension = player.dimension.id, before = trail.get(player.id), now = system.currentTick;
  if (before && now - before.at < 20) return before;
  const took = before?.dimension === dimension ? (now - before.at) / 20 : 0, far = took ? Math.hypot(x - before.x, z - before.z) : 0;
  // (weiter als sechzig Blöcke je Sekunde kommt niemand zu Fuß, zu Pferd oder im Flug: Das war eine Reise)
  const goes = took && took < 10 && far / took < 60, found = { dimension, x, z, at: now, dx: goes ? (x - before.x) / took : 0, dz: goes ? (z - before.z) / took : 0 };
  trail.set(player.id, found);
  return found;
}
/** Sieht nach, wer wo ist und wohin er will, und stellt leere Felder in die Schlange. */
function look() {
  for (const player of everyone()) {
    const name = worldOf(player.dimension);
    if (!name || !RULES.worlds[name] || PRIVATE.has(name)) continue;
    const { x, z } = player.location, { dx, dz } = track(player), want = (cx, cz) => {
      const key = keyOf(name, cx, cz);
      if (!queue.has(key) && !isSettled(name, cx, cz) && (later.get(key) ?? 0) < system.currentTick) queue.set(key, [name, cx, cz]);
    };
    for (let cx = cell(x - NEAR); cx <= cell(x + NEAR); cx++) for (let cz = cell(z - NEAR); cz <= cell(z + NEAR); cz++) want(cx, cz);
    for (const kind of name === "overworld" ? lairs : []) {
      for (const lair of placesNear(player.dimension, player.location, NEAR_LAIR, kind, true)) want(cell(lair.x), cell(lair.z));
    }
    if (Math.hypot(dx, dz) > PACE) for (let t = SOON; t <= AHEAD; t += 3) want(cell(x + dx * t), cell(z + dz * t));
  }
  // was niemand mehr braucht, fällt heraus
  const players = everyone(), taken = new Set(inWork.values());
  for (const [key, field] of queue) {
    if (taken.has(key) || pressing(players, field) < Infinity) continue;
    queue.delete(key);
    known.delete(key);
  }
}
/** Welten, die ihr Gelände selbst erzeugen, bauen ihre Bauwerke gleich mit (worlds/sites.js): Name -> Suche nach dem nächsten Bauwerk einer Art */
export const PRIVATE = new Map();

/** Wie dringend braucht jemand ein Feld (klein = sehr)? Wer steht, das nächste zuerst. Wer unterwegs ist, das, in dem er als Nächstes ankommt; was er schon
 *  erreicht hat, ist auch dann nicht fertig, wenn man gleich anfängt; und was neben seinem Weg liegt, hat Zeit. */
function urgency(player, cx, cz, lair) {
  const { x, z } = player.location, { dx = 0, dz = 0 } = trail.get(player.id) ?? {}, far = Math.hypot((cx + 0.5) * CELL - x, (cz + 0.5) * CELL - z);
  if (lair) return far > NEAR_LAIR + CELL ? Infinity : far;
  if (Math.hypot(dx, dz) <= PACE) return far > GONE ? Infinity : far;
  for (let t = 0; t <= AHEAD + 3; t += 1.5) {
    const px = x + dx * t, pz = z + dz * t;
    if (Math.max(cx * CELL - px, px - (cx + 1) * CELL, cz * CELL - pz, pz - (cz + 1) * CELL) < 24) return t < SOON ? 260 : t * 10;
  }
  return far > GONE ? Infinity : ASIDE + far;
}
/** Wie dringend das Feld für den ist, der es am nötigsten hat; Infinity: Niemand braucht es mehr. */
const pressing = (players, [name, cx, cz]) => Math.min(...players.filter(p => worldOf(p.dimension) === name).map(p => urgency(p, cx, cz, isLair(name, cx, cz))));
/** Das dringendste Feld, an dem noch keiner ist und das `wanted` gefällt. `open`: Nach diesen sehen die Späher noch. Liegt eins davon auf jemandes Weg, wartet
 *  ein Trupp lieber kurz darauf, als eins abseits anzufangen (das Spiel erzeugt Land nur so schnell, wie es eben kann). */
function next(wanted, open) {
  const players = everyone(), taken = new Set(inWork.values());
  let best, low = Infinity, pending = Infinity;
  for (const [key, field] of queue) {
    if (open?.(key)) pending = Math.min(pending, pressing(players, field));
    if (taken.has(key) || !wanted(key)) continue;
    const d = pressing(players, field);
    if (d < low) [best, low] = [key, d];
  }
  return low >= ASIDE && pending < ASIDE ? undefined : best;
}

/** Ein Späher oder ein Trupp nimmt sich das nächste Feld vor; `task(name, cx, cz, line)`: true, wenn das Feld danach noch in der Schlange bleibt */
async function pump(line, wanted, task, open) {
  // (wartet jemand auf seine Ankunft in einer anderen Welt, hat das Vorrang)
  if (inWork.has(line) || hurrying()) return;
  const key = next(wanted, open);
  if (!key) return;
  inWork.set(line, key);
  let stays = false;
  try {
    stays = await task(...queue.get(key), line);
  } catch (error) {
    // gerade zu viel los: in einer Minute noch einmal
    if (error instanceof NotNow) {
      later.set(key, system.currentTick + 1200);
      trace("später", key, error.message);
    } else {
      report(`Feld ${key}`, error);
      const [, name, cx, cz] = /^(\w+)\/(-?\d+),(-?\d+)$/.exec(key);
      settle(name, Number(cx), Number(cz));
    }
  } finally {
    if (!stays) {
      queue.delete(key);
      known.delete(key);
      coming.delete(key);
    }
    inWork.delete(line);
    system.run(hire);
  }
}
/** Sieht sich ein Feld an: Bleibt es leer, ist es erledigt; sonst baut dort der nächste freie Trupp. */
async function scout(name, cx, cz, line) {
  const found = await explore(name, cx, cz, line);
  if (!found && !entryAt(name, cx, cz)) {
    settle(name, cx, cz);
    return false;
  }
  if (found) known.set(keyOf(name, cx, cz), found);
  return true;
}
/** Wer frei ist, bekommt Arbeit. Versprochenes und Angefangenes braucht keinen Späher: Was dort entsteht, steht fest. */
function hire() {
  const lair = key => isLair(...queue.get(key)), open = key => !known.has(key) && !entryAt(...queue.get(key)) && !promised(...queue.get(key));
  for (const line of SCOUTS) pump(line, open, scout);
  for (const line of CREWS) pump(line, key => !open(key) && !lair(key), develop, open);
  pump(LAIRS, lair, develop);
}

/** Baut ein Feld sofort (für Proben und Befehle). */
export async function settleCell(name, cx, cz) {
  const key = keyOf(name, cx, cz), [crew] = CREWS;
  while (inWork.has(crew) || [...inWork.values()].includes(key)) await system.waitTicks(5);
  inWork.set(crew, key);
  try {
    if (!isSettled(name, cx, cz)) await develop(name, cx, cz, crew);
  } finally {
    queue.delete(key);                                                     // stand es schon in der Schlange, käme sonst ein zweites Bauwerk daneben
    coming.delete(key);
    inWork.delete(crew);
  }
}

/** Weiter sucht das Spiel nicht nach einem Biom (breitere Kästen lehnt es ab). */
const FARTHEST = 3200;
/**
 * Das nächste Bauwerk einer Art: eins, das schon steht oder vorgemerkt ist – sonst wird im nächsten passenden Biom eins vorgemerkt, das genau dort
 * entsteht, sobald jemand hinkommt. So führt eine Karte oder ein Auftrag nie ins Leere. Gibt einen Place zurück (oder undefined).
 */
export async function nearest(kind, dimension, location, { within = 1500, reach: far = FARTHEST } = {}) {
  const name = worldOf(dimension);
  if (PRIVATE.has(name)) return PRIVATE.get(name)(kind, location, within);
  const known = placesNear(dimension, location, within, kind, true)[0];
  if (known || !name || !SITES[kind] || RULES.alone[kind]) return known ?? placesNear(dimension, location, 20000, kind, true)[0];
  return work((function* () {
    const seen = new Set(), most = Math.min(far, 8192);
    let best;
    const consider = (cx, cz, near) => {
      const key = `${cx},${cz}`;
      if (seen.has(key)) return false;
      const at = homeIn(name, dimension, kind, cx, cz, near);
      // (was näher am Rand lag, darf mit seiner Mitte noch einmal)
      if (at || !near) seen.add(key);
      const d = at && Math.hypot(at.x - location.x, at.z - location.z);
      if (at && d <= most && (!best || d < best.d)) best = { ...at, d };
      return Boolean(at);
    };
    // erst das Einfache: von hier aus das nächste jeder Art Land; meist ist dort (oder gleich daneben) noch ein Feld frei
    for (const size of [768, 1536, FARTHEST]) {
      if (size > most && size !== 768) break;
      for (const biome of RULES.homes[kind] ?? []) {
        const at = biomeNear(dimension, biome, location.x, location.z, size);
        yield;
        if (best?.d < RING / 2) break;
        if (!at || consider(cell(at.x), cell(at.z), at)) continue;
        for (const [i, j] of AROUND) if (consider(cell(at.x) + i, cell(at.z) + j)) break;
        yield;
        if (best?.d < RING / 2) break;
      }
      if (best) return reserve(name, kind, best.x, best.z);
    }
    // alles vergeben: in Ringen um den Ort, von jedem Punkt aus das nächste passende Biom, und dort ein freies Feld
    for (let ring = 1; ring * RING <= most; ring++) {
      if (best && best.d < (ring - 1) * RING) break;
      const count = ring * 6;
      for (let k = 0; k < count; k++) {
        const a = (k / count) * Math.PI * 2, x = location.x + Math.cos(a) * ring * RING, z = location.z + Math.sin(a) * ring * RING;
        for (const biome of RULES.homes[kind] ?? []) {
          const at = biomeNear(dimension, biome, x, z, RING * 0.6);
          yield;
          if (!at || consider(cell(at.x), cell(at.z), at)) continue;
          for (const [i, j] of AROUND) {
            if (consider(cell(at.x) + i, cell(at.z) + j)) break;
            yield;
          }
          if (best?.d < RING / 2) break;
        }
      }
    }
    return best && reserve(name, kind, best.x, best.z);
  })(), "Suche");
}
/** Abstand der Punkte, von denen aus gesucht wird; die Nachbarn eines Feldes */
const RING = 768, AROUND = [[1, 0], [-1, 0], [0, 1], [0, -1], [1, 1], [-1, -1], [1, -1], [-1, 1]];

/** Baut etwas Vorgemerktes sofort und gibt den fertigen Ort zurück – auch wenn es ein Feld weiter ziehen musste. */
export async function realize(place) {
  let now = place;
  for (let i = 0; i < 20 && now && !now.standing && !PRIVATE.has(now.world); i++) {
    await settleCell(now.world, cell(now.x), cell(now.z));
    now = placeById(place.id);
  }
  return now;
}

/** Sucht die einmaligen Orte sofort (für Proben) – läuft die Suche schon, wartet es auf diese: Zwei zugleich merkten alles doppelt vor. */
let seeking;
export const prepareUnique = () => (seeking ??= work(findUnique(), "Einmaliges").finally(() => (seeking = undefined)));

let ready = false;
world.afterEvents.playerLeave.subscribe(({ playerId }) => trail.delete(playerId));
world.afterEvents.worldLoad.subscribe(() => {
  every(20, () => {
    if (!everyone().length) return;
    if (!ready) {
      ready = true;
      prepareUnique().then(() => every(40, look, "Bauhof"));
    }
    hire();
  }, "Bauhof");
});
