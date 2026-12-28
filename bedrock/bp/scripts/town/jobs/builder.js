// Der Baumeister: holt Baustoffe aus dem Lager, räumt den Platz, legt das Fundament und setzt dann Block für Block – so weit er reicht. Wird es ihm
// zu hoch, stockt er ein Gerüst unter seinen Füßen auf. Fehlt ein Baustoff, steht über seinem Kopf und am Banner, was. Er macht immer erst eine
// Baustelle fertig, dann die nächste. Mehrere Baumeister bauen gemeinsam an derselben – auf einer Großbaustelle (../parts.js) am selben Abschnitt.
import { system } from "@minecraft/server";
import { go } from "../../core/mind.js";
import { sound } from "../../core/fx.js";
import { join, t, tell } from "../../core/text.js";
import { HURRY, changed, standNear, standable } from "../../core/walk.js";
import { citizensOf, gesture, hold, jobTasks, besideBanner, workHours } from "../citizens.js";
import { spot } from "../plans.js";
import { nameOf, siteName } from "../sites.js";
import { direction, paces } from "../life.js";
import { P, dimensionOf, rulersOnline, save } from "../state.js";
import { G } from "../../data/town_glyphs.js";
import { nameOf as itemName } from "../../core/icons.js";
import { REACH as CHEST_REACH, chests, containerAt, hasStorage, nearestChest, seek, stock, store, take, takeItem } from "../storage.js";
import { asItem, tear } from "../upkeep.js";
import { sign, unsign } from "../signs.js";
import { JOBS, materialName } from "../types.js";
import { carried, lack, lacksItem, workOf, wrapUp } from "../work.js";
import { corvee } from "../reign.js";
import { broke, cleared, crumbs, lid, puff } from "../strokes.js";

const REACH = 4, UP = 4, DOWN = 3, WINDOW = 140, LOAD = 256, AHEAD = 640, MAX_SCAFFOLD = 28;
const SCAFFOLD = "kingdomsatwar:builder_scaffold";
/**
 * Ein Schlag alle halbe Sekunde, für alle Baumeister im selben Takt, und jeder setzt so viele Blöcke, wie sonst einzeln gekommen wären (einer je drei Ticks,
 * auf eiligen Baustellen zwei bis gut drei je Tick) – möglichst im selben 16er-Würfel: Jeder Tick, in dem sich in einem Würfel etwas ändert, lässt ihn auf den
 * Geräten der Spieler neu zeichnen. So sind es zwei Mal je Sekunde statt sieben.
 */
const BEAT = 10, PER_BLOCK = 3, FAST = 2, FAST_GREAT = 10 / 3;
/** Von so vielen Blöcken eines Schlags stieben Splitter; der erste klingt auch. */
const SHOWN = 4;
/** Ticks bis zum nächsten Schlag. Auf eiligen Baustellen schlägt jeder für sich: Zusammen setzten sie sonst hundert Blöcke in einem Tick. */
const beat = (body, site) => BEAT - ((system.currentTick + (site.fast ? Number(String(body.id).slice(-2)) || 0 : 0)) % BEAT);
const sameCube = (a, b) => a.x >> 4 === b.x >> 4 && a.y >> 4 === b.y >> 4 && a.z >> 4 === b.z >> 4;
/** Für Proben: was der Baumeister alles getan hat. */
export const tally = { placed: 0, far: 0, climbs: 0, raises: 0, fetches: 0, stands: 0, waits: 0 };

const feetOf = entity => {
  const p = entity.location;
  return { x: Math.floor(p.x), y: Math.floor(p.y + 0.3), z: Math.floor(p.z) };
};
const reaches = (feet, at) => Math.hypot(at.x - feet.x, at.z - feet.z) <= REACH && at.y - feet.y <= UP && feet.y - at.y <= DOWN;
const isScaffold = (dimension, at) => dimension.getBlock(at)?.typeId === SCAFFOLD;
/** Wohin er nicht kam, das versucht er eine Weile nicht noch einmal. */
const AVOID = 600;
const shunned = (work, key) => (work.bad.get(key) ?? 0) > system.currentTick;
/** Steht er oben – auf dem Gerüst, einer Mauer, dem Dach? (Auf einer Großbaustelle zählt nur der Abschnitt: Ringsum steht vielleicht noch der Hügel.) */
const aloft = (body, work) => {
  const f = feetOf(body.entity), { x0, x1, z0, z1 } = work.place, rim = work.parts ? 5 : 1;
  return f.y > work.site.at[1] + 1 && (onScaffold(body) || f.x >= x0 - rim && f.x <= x1 + rim && f.z >= z0 - rim && f.z <= z1 + rim);
};
/** Wo er unten landet, wenn es keinen Weg hinab gibt: vor der Tür – auf einer Großbaustelle gleich darunter. */
const landing = (body, work) => (work.parts ? standNear(work.dimension, { ...feetOf(body.entity), y: work.site.at[1] }, { to: 14, up: 2, down: 3 })
  : standNear(work.dimension, spot(work.site, work.plan.door ?? [0, 0, 0]), { to: 4, up: 2, down: 3 }));
const onScaffold = body => {
  const f = feetOf(body.entity);
  return isScaffold(body.entity.dimension, { x: f.x, y: f.y - 1, z: f.z });
};

function* build(body) {
  const { town } = body;
  hold(body, undefined);
  const site = town.sites[0];
  if (!site) {
    yield* bringBack(body);
    body.idle = "no_project";
    yield* wander(body);
    return;
  }
  const work = workOf(town, site);
  if (!work.loaded) {
    body.idle = "far";                                                    // gebaut wird nur dort, wo jemand in der Nähe ist
    return yield 60;
  }
  body.idle = undefined;
  try {
    if (work.down) yield* tearDown(body, work);
    else {
      if (!work.clear) yield* work.survey();
      if (work.clear?.length) {
        if (work.parts && !(yield* travel(body, work))) return;
        yield* clearing(body, work);
      }
      if (work.clear && !work.clear.length) work.sweep();
      if (work.clear) yield* raising(body, work);
    }
  } finally {
    letGo(body, work);
  }
}
jobTasks.builder = build;

/** Was er sich vorgenommen hat, darf jetzt ein anderer tun. */
const release = (body, work) => {
  for (const [i, who] of work.taken) if (who === body.id) work.taken.delete(i);
};
/** Bricht er ab (Feierabend, Alarm), gibt er seinen Schritt frei und klettert vom Gerüst. */
function letGo(body, work) {
  release(body, work);
  if (!body.entity.isValid) return;
  unsign(`lack ${body.id}`);
  const down = aloft(body, work) && landing(body, work);
  if (down) body.entity.teleport(down);
}

/** Vom Lager bis zum Abschnitt einer Burg ist es weit: erst dorthin, zu Fuß. `false`: Er kam nicht an. */
function* travel(body, work) {
  const { entity } = body, { x0, x1, z0, z1 } = work.place, p = entity.location, at = { x: Math.max(x0, Math.min(x1, p.x)), y: work.site.at[1], z: Math.max(z0, Math.min(z1, p.z)) };
  if (Math.hypot(p.x - at.x, p.z - at.z) < 20) return true;
  if (aloft(body, work)) yield* comeDown(body, work);
  body.idle = undefined;
  body.phase = "geht zum Abschnitt";
  const stand = standNear(work.dimension, at, { to: 8, up: 6, down: 6 });
  return !!stand && (yield* go(body, stand, { reach: 3, up: 3, speed: HURRY, wait: 60, patience: 2400 }));
}

function* wander(body) {
  const spotNear = standNear(body.entity.dimension, besideBanner(body.town), { to: 3 });
  if (spotNear) yield* go(body, spotNear, { reach: 2.5, jump: false, patience: 400 });
  yield 80;
}

// ------------------------------------------------------------------------------------------------ Räumen
/** Er stellt sich nicht auf einen Baumstamm und nicht ins Laub: Solange ringsum Zweige sind, käme er von dort nicht wieder herunter. */
const firm = dimension => (x, y, z) => !/_(log|wood|stem|hyphae|leaves|leaves_flowered)$/.test(dimension.getBlock({ x, y: y - 1, z })?.typeId ?? "");
function* clearing(body, work) {
  const { entity } = body, { dimension } = work;
  hold(body, "minecraft:iron_shovel");
  body.phase = "räumt";
  const wide = work.parts ? 9 : 5, many = work.parts ? 6 : 1;             // je Tick; auf einer Großbaustelle räumt eine ganze Kolonne
  let credit = 0, last = system.currentTick - BEAT / 2;
  while (work.clear?.length) {
    if (work.town.sites[0] !== work.site || !work.loaded) return;
    const at = work.clear[0], feet = feetOf(entity);
    // geräumt wird Lage für Lage von oben, aus der Nähe; Baumkronen holt er vom Boden aus herunter
    if (Math.hypot(at.x - feet.x, at.z - feet.z) > 7) {
      const stand = standNear(dimension, { x: at.x, y: work.site.at[1], z: at.z }, { from: 1, to: 6, up: 5, down: 4, ok: firm(dimension) });
      if (stand) yield* go(body, stand, { reach: 2, wait: 60, patience: 300 });
    }
    lookAt(body, at);
    gesture(entity, "work");
    credit += body.pace * many * Math.min(BEAT, system.currentTick - last);
    last = system.currentTick;
    let shown = 0;
    for (; credit >= 1 && work.clear.length; credit--) {
      const next = work.clear.findIndex(p => p.y === at.y && Math.hypot(p.x - at.x, p.z - at.z) < wide), p = work.clear.splice(Math.max(0, next), 1)[0];
      const block = dimension.getBlock(p);
      if (!block || block.isAir) continue;
      if (shown < SHOWN) cleared(dimension, p, block.typeId, !shown++);
      tear(work.town, work.site, block, { id: block.typeId, material: -1 });
    }
    yield beat(body, work.site);
  }
}

// ------------------------------------------------------------------------------------------------ Bauen
/** Würde er sich selbst einmauern? (Auf den Block an seinen Füßen steigt er hinauf.) */
const inMyWay = (work, step, feet) => !work.isColumn(step.i) && step.x === feet.x && step.z === feet.z && step.y === feet.y + 1;

/** Der nächste Schritt in Reichweite: der erste der Front, der nicht vergeben ist und dessen Nachbarn schon stehen – nach `last` erst die im selben Würfel. */
function pick(body, work, last) {
  const feet = feetOf(body.entity);
  let elsewhere = false;
  for (let k = 0; k < work.front.length; k++) {
    const step = work.front[k], other = work.taken.get(step.i);
    if (other !== undefined && other !== body.id || !reaches(feet, step) || inMyWay(work, step, feet) || work.early(step) || lacksItem(work.town, step)) continue;
    if (last && !sameCube(step, last)) {
      elsewhere = true;
      continue;
    }
    if (work.needs(step.i)) return step;
    work.finish(step.i);                                                  // hat sich schon erledigt
    k--;
  }
  return elsewhere ? pick(body, work) : undefined;
}
/** Wohin als Nächstes? Mehrere Baumeister fangen an verschiedenen Stellen an. */
function target(body, work) {
  const crew = citizensOf(work.town).filter(b => b.me.job === "builder"), mine = work.front.filter(step => (work.taken.get(step.i) ?? body.id) === body.id && !work.early(step) && !lacksItem(work.town, step));
  return mine[Math.min(mine.length - 1, Math.max(0, crew.indexOf(body)) * 30)] ?? mine[0];
}

function* raising(body, work) {
  const { entity, me, town } = body, { site } = work, has = m => m < 0 || me.mat?.[m] > 0;
  let credit = 0, far = 0, last = system.currentTick - PER_BLOCK;
  body.idle = undefined;
  for (;;) {
    if (town.sites[0] !== site) return;                                   // vorgezogen, aufgegeben oder fertig
    if (!work.clear || !work.loaded) return;                              // der nächste Abschnitt einer Großbaustelle: erst räumen – oder alle gehen fort, und das Land mit ihnen
    body.aloft = aloft(body, work);
    if (!workHours(me)) {                                                 // Feierabend: erst herunter, dann nach Hause
      if (body.aloft) yield* comeDown(body, work);
      body.aloft = false;
      return yield 20;
    }
    if (!work.fill(WINDOW)) {
      yield 1;
      continue;
    }
    let step = pick(body, work);
    if (!step && !work.front.length) {
      if (!work.finished) {
        yield 5;
        continue;
      }
      if (aloft(body, work)) yield* comeDown(body, work);
      const { part } = work;
      yield* lastLook(body, work);
      if (work.part !== part || !work.finished || !town.sites.includes(site)) return;
      if (work.more) work.next();
      else wrapUp(work);
      return;                                                             // was übrig ist, bringt er zurück, wenn es sonst nichts zu tun gibt
    }
    const near = !!step;
    step ??= target(body, work);
    if (!step && work.front.every(one => lacksItem(town, one))) {
      if (aloft(body, work)) yield* comeDown(body, work);
      yield* wait(body, work, ITEM);                                      // eine Glocke, ein Amboss: genau das muss im Lager liegen
      continue;
    }
    if (!step) {
      body.phase = "wartet auf den anderen";
      yield 20;                                                           // die letzten Blöcke setzt gerade ein anderer
      continue;
    }
    if (!has(step.m)) {
      yield* fetch(body, work, step.m);
      yield 2;
      continue;
    }
    if (!near && work.parts && !(yield* travel(body, work))) return;      // (erst jetzt: Baustoffe hat er dabei)
    if (!near && far <= 0) {
      work.taken.set(step.i, body.id);
      const ok = yield* approach(body, work, step);
      if (ok) {
        yield 1;
        continue;
      }
      far = 20;                                                           // nirgends ein Platz: die nächsten vom Rand aus
    }
    if (!near) far--;
    hold(body, JOBS.builder.tool);
    body.phase = near ? "setzt" : "setzt von fern";
    lookAt(body, step);
    gesture(entity, "work");
    const ticks = Math.min(BEAT, system.currentTick - last);
    last = system.currentTick;
    credit = Math.min(2 * BEAT / PER_BLOCK, credit + (body.pace ?? 1) * (corvee(town) ? 1.5 : 1) * ticks / PER_BLOCK);
    let shown = 0;
    for (let most = site.fast ? Math.ceil(ticks * (work.parts ? FAST_GREAT : FAST)) : Math.floor(credit); most > 0 && step; most--) {
      const { x, y, z } = step;
      lay(body, work, step.i, !shown || shown < SHOWN && "still");
      if (!site.fast) credit--;
      if (++shown === SHOWN && site.fast) {                                 // eilig: Es staubt, und die Balken poltern
        puff(work.dimension, { x: x + 0.5, y: y + 0.8, z: z + 0.5 });
        sound(work.dimension, "WOOD_PLACE", step, { volume: 0.6, pitch: 0.75 });
      }
      if (most > 1) {
        step = pick(body, work, step);
        if (step && !has(step.m)) step = undefined;
      }
    }
    yield beat(body, site);
  }
}

/** Zum Schluss geht er das Haus noch einmal durch und setzt nach, was fehlt (eine abgefallene Fackel, ein umgefallenes Bett). Die anderen warten so lange. */
function* lastLook(body, work) {
  const { part } = work;
  body.phase = "sieht nach";
  while (work.looking && work.part === part) yield 10;
  if (work.reviewed || work.part !== part) return;
  work.looking = work.reviewed = true;
  try {
    for (const i of yield* work.review()) {
      if (!work.finished || !work.needs(i)) continue;
      lookAt(body, work.at(i));
      gesture(body.entity, "work");
      work.apply(i);
      yield 3;
    }
    yield* takeDown(body, work);
  } finally {
    work.looking = false;
  }
}

/** So viele Gerüstlagen nimmt er auf einmal fort, alle fünf Ticks. */
const LAYERS = 10;
/** Das Gerüst kommt wieder weg, Lage für Lage von oben. (Was aus früheren Tagen noch irgendwo steht, räumt clearScaffolds.) */
function* takeDown(body, work) {
  const { dimension, town } = work, layers = [];
  for (const { x, z, y0, y1 } of work.columnsUp.values()) for (let y = y0; y <= y1; y++) layers.push({ x, y, z });
  layers.sort((a, b) => b.y - a.y);
  // erst müssen alle herunter sein
  for (let i = 0; layers.length && i < 20 && citizensOf(town).some(mate => mate.me.job === "builder" && mate.entity?.isValid && onScaffold(mate)); i++) yield 10;
  body.phase = "baut das Gerüst ab";
  while (layers.length) {
    if (!work.loaded || !body.entity.isValid) return;
    let last, shown = 0;
    for (const at of layers.splice(0, LAYERS)) {
      const block = dimension.getBlock(at);
      if (block?.typeId !== SCAFFOLD) continue;
      if (!shown++) broke(dimension, at, SCAFFOLD);
      else crumbs(dimension, at, SCAFFOLD, 7);
      block.setType("minecraft:air");
      changed(dimension, at);
      last ??= at;
    }
    if (!last) continue;
    lookAt(body, last);
    gesture(body.entity, "work");
    yield 5;
  }
  work.columnsUp.clear();
}

/** Setzt einen Block und bezahlt ihn aus der Tasche. */
function lay(body, work, i, loud = true) {
  const m = work.cost(i), at = work.at(i), feet = feetOf(body.entity);
  if (m >= 0) body.me.mat[m]--;
  if (work.piece(i)?.item) takeItem(work.town, work.piece(i).item, 1);
  work.apply(i, loud);
  tally.placed++;
  // steht er selbst dort, steigt er auf den neuen Block
  if (!work.isColumn(i) && at.x === feet.x && at.z === feet.z && at.y === feet.y && !standable(work.dimension, feet)) {
    const p = body.entity.location;
    body.entity.teleport({ x: p.x, y: at.y + 1, z: p.z });
  }
}

/** Geht an eine Stelle, von der aus er `at` erreicht. `true`: dort (oder die Lage hat sich geändert); `false`: nirgends ein Platz. */
function* approach(body, work, at) {
  const { entity } = body, { dimension, site } = work;
  tally.stands++;
  body.phase = "sucht Platz";
  let feet = feetOf(entity);
  // auf dem Gerüst neben dem Block: aufstocken
  if (onScaffold(body) && Math.hypot(at.x - feet.x, at.z - feet.z) <= REACH && at.y > feet.y && canRaise(work, feet)) {
    if (yield* raise(body, work, Math.max(feet.y + 1, at.y - 2))) return true;
  }
  const stand = findStand(work, at, feet, body);
  if (stand) {
    if (yield* go(body, stand, { reach: 0.6, up: 0.8, speed: HURRY, jump: false, strict: true, patience: 240 })) return true;
    work.bad.set(`${stand.x},${stand.y},${stand.z}`, system.currentTick + AVOID);
  }
  const column = findColumn(work, at, feet);
  if (column) {
    if (onScaffold(body)) yield* climbDown(body, work);
    const base = { x: column.x + 0.5, y: column.y, z: column.z + 0.5 };
    if (yield* go(body, base, { reach: 0.35, up: 1.2, speed: HURRY, jump: false, strict: true, patience: 400 })) {
      if (yield* raise(body, work, column.top)) return true;
    }
    work.bad.set(`${column.x},${column.z}`, system.currentTick + AVOID);
  }
  // hier oben (oder drinnen) kommt er nicht weiter: hinunter und von dort neu ansetzen
  if (aloft(body, work)) {
    yield* comeDown(body, work);
    return true;
  }
  feet = feetOf(entity);
  if (Math.hypot(at.x - feet.x, at.z - feet.z) > 8) {
    const near = standNear(dimension, { x: at.x, y: site.at[1], z: at.z }, { from: 1, to: 7, up: 4, down: 4 });
    if (near) yield* go(body, near, { reach: 1.5, speed: HURRY, jump: false, patience: 300 });
  }
  tally.far++;
  return false;
}

/** Wie viele der nächsten Schritte er von hier aus erreicht. */
function covers(work, p, me) {
  let n = 0;
  for (const step of work.front) if (reaches(p, step) && (!me || (work.taken.get(step.i) ?? me) === me)) n++;
  return n;
}

/** Ein Platz, auf dem er stehen kann und von dem aus er den Block erreicht – möglichst nah und so, dass er von dort viel schafft. */
function findStand(work, at, feet, body) {
  const { dimension } = work, found = [];
  for (let dy = -UP; dy <= DOWN; dy++) {
    const y = at.y + dy, climb = Math.abs(y - feet.y);
    // hinauf auf Wände und Böden geht es nur von dort aus, wo er schon oben ist; am Boden sucht er am Boden
    if (climb > (feet.y > work.site.at[1] + 1 ? 3 : 1.5)) continue;
    for (let dx = -3; dx <= 3; dx++) {
      for (let dz = -3; dz <= 3; dz++) {
        if (Math.hypot(dx, dz) > REACH - 0.5 || !dx && !dz && dy > -2) continue;
        const p = { x: at.x + dx, y, z: at.z + dz };
        if (shunned(work, `${p.x + 0.5},${p.y},${p.z + 0.5}`) || !standable(dimension, p) || willBe(work, p) || willBe(work, { ...p, y: y + 1 })) continue;
        found.push({ p, score: Math.hypot(p.x - feet.x, p.z - feet.z) + climb * 2 });
      }
    }
  }
  found.sort((a, b) => a.score - b.score);
  let best, bestScore = -Infinity;
  for (const { p, score } of found.slice(0, 40)) {
    const worth = Math.min(40, covers(work, p, body.id)) - score * 1.5;
    if (worth <= bestScore) continue;
    bestScore = worth;
    best = { x: p.x + 0.5, y: p.y, z: p.z + 0.5 };
  }
  return best;
}
/** Kommt an diese Stelle noch ein Block des Plans? */
const willBe = (work, p) => work.will(p);

/** Eine Säule für ein Gerüst: unten begehbar, bis oben frei, und der Plan braucht sie nicht. */
function findColumn(work, at, feet) {
  const { dimension, site } = work, top = Math.max(site.at[1], at.y - 2);
  let best, bestScore = Infinity;
  for (let dx = -3; dx <= 3; dx++) {
    for (let dz = -3; dz <= 3; dz++) {
      const h = Math.hypot(dx, dz);
      if (h < 1 || h > REACH - 0.5) continue;
      if (shunned(work, `${at.x + dx},${at.z + dz}`)) continue;
      const x = at.x + dx, z = at.z + dz, score = Math.hypot(x - feet.x, z - feet.z) + h + (work.columnsUp.has(`${x},${z}`) ? -4 : 0) - Math.min(30, covers(work, { x, y: top, z })) * 0.7;
      if (score >= bestScore) continue;
      const base = footing(work, x, z);
      if (base === undefined || top - base > MAX_SCAFFOLD || top - base < 1) continue;
      let free = true;
      for (let y = base; y <= top + 1 && free; y++) free = !willBe(work, { x, y, z }) && open(dimension, { x, y, z });
      if (!free) continue;
      bestScore = score;
      best = { x, y: base, z, top };
    }
  }
  return best;
}
const open = (dimension, p) => {
  const block = dimension.getBlock(p);
  return !!block && (block.isAir || block.typeId === SCAFFOLD || standable(dimension, p));
};
/** Der Boden einer Säule in der Nähe des Geländes: erste Lage, auf der man stehen kann. */
function footing(work, x, z) {
  const { dimension, site } = work;
  for (let y = site.at[1] + 3; y >= site.at[1] - 5; y--) {
    const p = { x, y, z };
    if (isScaffold(dimension, p)) continue;
    if (standable(dimension, p) || isScaffold(dimension, { x, y: y + 1, z }) && open(dimension, p) && !dimension.getBlock({ x, y: y - 1, z })?.isAir) return y;
  }
  return undefined;
}

function canRaise(work, feet) {
  for (const y of [feet.y, feet.y + 1, feet.y + 2]) {
    const p = { x: feet.x, y, z: feet.z };
    if (willBe(work, p) || !open(work.dimension, p)) return false;
  }
  return feet.y - work.site.at[1] < MAX_SCAFFOLD;
}

/** Stockt das Gerüst unter seinen Füßen auf (oder klettert ein stehendes hinauf), bis er auf Höhe `top` steht. `false`: Es ging nicht. */
function* raise(body, work, top) {
  const { entity } = body, { dimension } = work, start = feetOf(entity), x = start.x + 0.5, z = start.z + 0.5;
  tally.climbs++;
  body.phase = "Gerüst hinauf";
  const column = work.columnsUp.get(`${start.x},${start.z}`) ?? { x: start.x, z: start.z, y0: start.y, y1: start.y - 1 };
  work.columnsUp.set(`${start.x},${start.z}`, column);
  for (let y = start.y; y < top; y++) {
    const at = { x: start.x, y, z: start.z }, block = dimension.getBlock(at);
    if (!block) return y > start.y;
    if (block.typeId !== SCAFFOLD) {
      if (!block.isAir && !standable(dimension, at)) return y > start.y;
      if (y > start.y && willBe(work, { ...at, y: y + 1 })) return true;
      block.setType(SCAFFOLD);
      changed(dimension, at);
      sound(dimension, "SCAFFOLDING_PLACE", at, { volume: 0.8, pitch: 0.9 });
      tally.raises++;
    } else sound(dimension, "LADDER_STEP", at, { volume: 0.6 });
    column.y1 = Math.max(column.y1, y);
    entity.clearVelocity();
    entity.teleport({ x, y: y + 1, z });
    yield 4;
  }
  return top > start.y;
}

/** Klettert vom Gerüst herunter und tritt neben die Säule. */
function* climbDown(body, work) {
  body.phase = "Gerüst hinab";
  const { entity } = body, { dimension } = work, start = feetOf(entity), x = start.x + 0.5, z = start.z + 0.5;
  let y = start.y;
  while (isScaffold(dimension, { x: start.x, y: y - 1, z: start.z })) y--;
  for (let at = start.y, n = 0; at > y; at -= 0.6) {
    entity.clearVelocity();
    entity.teleport({ x, y: Math.max(y, at), z });
    if (n++ % 4 === 0) sound(dimension, "SCAFFOLDING_STEP", { x, y: at, z }, { volume: 0.4 });
    yield 1;
  }
  const exit = standNear(dimension, { x: start.x, y, z: start.z }, { from: 1, to: 3, up: 1, down: 2 });
  entity.teleport(exit ?? { x, y, z });
  yield 2;
}

/**
 * Herunter vom Bau, auch wo noch keine Treppe steht: Er tritt an die nächste freie Säule, stellt dort ein Gerüst auf und klettert daran hinab. Nur wenn
 * ringsum alles zu ist, steht er gleich vor der Tür.
 */
function* comeDown(body, work) {
  const { entity } = body, { dimension, place: box } = work;
  if (onScaffold(body)) return yield* climbDown(body, work);
  body.phase = "klettert herunter";
  const feet = feetOf(entity), p = entity.location;
  let best, bestScore = Infinity;
  for (let dx = -6; dx <= 6; dx++) {
    for (let dz = -6; dz <= 6; dz++) {
      const h = Math.hypot(dx, dz), x = feet.x + dx, z = feet.z + dz, inner = x >= box.x0 && x <= box.x1 && z >= box.z0 && z <= box.z1, score = h + (inner ? 3 : 0) + (work.columnsUp.has(`${x},${z}`) ? -2 : 0);
      if (h < 1 || h > 7 || score >= bestScore) continue;
      const base = footing(work, x, z);
      if (base === undefined || base >= feet.y) continue;
      let free = true;
      for (let y = base; y <= feet.y + 1 && free; y++) free = !willBe(work, { x, y, z }) && open(dimension, { x, y, z });
      // hinüber muss er auch kommen: zwei Blöcke hoch frei
      for (let i = 1, n = Math.ceil(h * 2); i < n && free; i++) {
        const q = { x: Math.floor(p.x + (x + 0.5 - p.x) * i / n), z: Math.floor(p.z + (z + 0.5 - p.z) * i / n) };
        free = [feet.y, feet.y + 1].every(y => open(dimension, { ...q, y }));
      }
      if (!free) continue;
      bestScore = score;
      best = { x, z, base };
    }
  }
  if (!best) {
    const out = landing(body, work);
    if (out) entity.teleport(out);
    return yield 4;
  }
  const { x, z, base } = best, n = Math.max(2, Math.ceil(Math.hypot(x + 0.5 - p.x, z + 0.5 - p.z) / 0.25));
  lookAt(body, { x, y: feet.y, z });
  const column = work.columnsUp.get(`${x},${z}`) ?? { x, z, y0: base, y1: base - 1 };
  work.columnsUp.set(`${x},${z}`, column);
  for (let y = base; y < feet.y; y++) {
    const block = dimension.getBlock({ x, y, z });
    if (block?.isAir) block.setType(SCAFFOLD), changed(dimension, block.location);
    column.y1 = Math.max(column.y1, y);
  }
  sound(dimension, "SCAFFOLDING_PLACE", { x, y: feet.y - 1, z }, { volume: 0.8, pitch: 0.9 });
  for (let i = 1; i <= n; i++) {
    entity.clearVelocity();
    entity.teleport({ x: p.x + (x + 0.5 - p.x) * i / n, y: feet.y, z: p.z + (z + 0.5 - p.z) * i / n });
    yield 1;
  }
  yield* climbDown(body, work);
}

function lookAt(body, at) {
  const p = body.entity.location, dx = at.x + 0.5 - p.x, dz = at.z + 0.5 - p.z;
  if (dx * dx + dz * dz > 0.3) body.entity.setRotation({ x: Math.max(-60, Math.min(60, -Math.atan2(at.y + 0.5 - p.y - 1.6, Math.hypot(dx, dz)) * 180 / Math.PI)), y: Math.atan2(-dx, dz) * 180 / Math.PI });
}

// ------------------------------------------------------------------------------------------------ Baustoffe
/** „Baustoff“ einer Baustelle, die auf einen kostbaren Block wartet (site.wait) */
const ITEM = 3;
/** „40 Holz, 12 Stein und 1 × Glocke“, jeder Baustoff mit seinem Bild */
const PICTURES = [G.wood, G.stone, G.metal];
export function lackText(need, pictures = true) {
  const parts = need.map((n, m) => n > 0 && join(pictures ? `${PICTURES[m]} ` : "", t("message.kingdomsatwar.town.lack.units", n, materialName(m)))).filter(Boolean);
  for (const [id, n] of need.items ?? []) parts.push(join(`${n} × `, itemName(id)));
  return parts.length ? join(...parts.flatMap((part, i) => [i === 0 ? "" : t(`message.kingdomsatwar.town.lack.${i === parts.length - 1 ? "and" : "comma"}`), part])) : "";
}

function* fetch(body, work, m) {
  const { town, me, entity } = body, { dimension } = work;
  tally.fetches++;
  body.phase = "holt Baustoffe";
  if (!hasStorage(town) || stock(town)[m] <= 0) {
    if (aloft(body, work)) yield* comeDown(body, work);
    if (yield* share(body, work, m)) return;
    // (es fehlt nichts: Was noch gebraucht wird, hat ein anderer in der Tasche und setzt es gerade)
    const need = lack(town, work.site);
    if (hasStorage(town) && need.every(n => n <= 0) && !need.items.length) {
      release(body, work);
      body.phase = "wartet auf den anderen";
      yield 40;
      return;
    }
    yield* wait(body, work, m);
    return;
  }
  const chest = nearestChest(town, entity.location);
  hold(body, undefined);
  yield* toStorage(body, chest, work);
  lookAt(body, chest);
  lid(dimension, chest);
  gesture(entity, "work");
  yield 12;
  const many = work.parts ? 2 : 1, want = work.demand(AHEAD * many);      // zur Großbaustelle nimmt er den Karren
  me.mat ??= [0, 0, 0];
  for (let k = 0; k < 3; k++) {
    const n = Math.min(LOAD * many, want[k]) - me.mat[k];
    if (n > 0) me.mat[k] += take(town, k, n);
  }
  save();
  lid(dimension, chest, true);
  if (me.mat[m] > 0) unsign(`lack ${town.id}`);
}

/** Ist das Lager leer, hat vielleicht ein anderer Baumeister noch reichlich davon in der Tasche: Dann holt er sich die Hälfte bei ihm (oder alles, wenn der
 *  gerade nicht baut). */
function* share(body, work, m) {
  const { town, me, entity } = body, has = mate => mate.me.mat?.[m] ?? 0, least = mate => (mate.doing?.startsWith("arbeit") ? 4 : 1);
  const mate = citizensOf(town).filter(b => b !== body && b.me.job === "builder" && b.entity?.isValid && has(b) >= least(b)).sort((a, b) => has(b) - has(a))[0];
  if (!mate) return false;
  const at = mate.entity.location, stand = standNear(entity.dimension, { x: at.x, y: entity.location.y, z: at.z }, { from: 1, to: 4, up: 4, down: 6 });
  if (stand && Math.hypot(entity.location.x - at.x, entity.location.z - at.z) > 5) yield* go(body, stand, { reach: 1.5, speed: HURRY, jump: false, patience: 200 });
  if (!mate.entity?.isValid || has(mate) < least(mate)) return true;       // (inzwischen selbst verbaut: noch einmal nachsehen)
  const half = least(mate) > 1 ? Math.floor(has(mate) / 2) : has(mate);
  mate.me.mat[m] -= half;
  me.mat ??= [0, 0, 0];
  me.mat[m] += half;
  lookAt(body, mate.entity.location);
  for (const one of [entity, mate.entity]) gesture(one, "work");
  sound(entity.dimension, "random.pop", entity.location, { volume: 0.4 });
  save();
  yield 12;
  return true;
}

/** Vom Bau ans Lager: über die Treppe, wenn es schon eine gibt – sonst außen am Gerüst hinab. */
function* toStorage(body, chest, work) {
  const stand = standNear(body.entity.dimension, chest, { from: 1, to: 2, up: 1, down: 2 }), goal = stand ?? { x: chest.x + 0.5, y: chest.y, z: chest.z + 0.5 }, reach = stand ? 1 : 2.5;
  if (onScaffold(body)) yield* climbDown(body, work);
  if (work && aloft(body, work)) {
    if (yield* go(body, goal, { reach, jump: false, strict: true, patience: 1200 })) return;
    yield* comeDown(body, work);
  }
  body.phase = "holt Baustoffe";
  yield* go(body, goal, { reach, wait: 60, patience: 1200 });
}

/** Worauf eine Baustelle gerade wartet: Baustoff (0, 1, 2) oder die Kennung des kostbaren Blocks. */
export const wanted = (town, site) => (site.wait === ITEM ? workOf(town, site).front.find(step => lacksItem(town, step))?.item : site.wait);
/** „In einer Truhe 12 Blöcke vom Banner (Richtung Osten) liegt Holz, aber sie gehört nicht zum Lager …“ */
export const strayText = (town, what, chest) => t("advice.kingdomsatwar.stray", paces(P(town.banner), chest), direction(P(town.banner), chest), typeof what === "string" ? itemName(what) : materialName(what), CHEST_REACH);

const TELL_EVERY = 6000;
/** Wartet, bis der fehlende Baustoff im Lager liegt, und zeigt, was fehlt: über seinem Kopf, am Banner und (selten) im Chat. */
function* wait(body, work, m) {
  const { town, entity } = body, { site } = work;
  tally.waits++;
  body.idle = "material";
  body.phase = "wartet auf Baustoffe";
  site.wait = m;
  hold(body, undefined);
  unsign(`woe ${body.id}`);
  const missing = () => town.sites[0] === site && (m === ITEM ? work.front.length > 0 && work.front.every(step => lacksItem(town, step)) : !(hasStorage(town) && stock(town)[m] > 0));
  const show = ticks => {
    const need = lack(town, site), picture = PICTURES[m], says = pictures => join("§f", t("kaw.town.lack"), " §e", lackText(need, pictures));
    sign(`lack ${body.id}`, entity, says(!picture), { ticks, distance: 32, picture });
    sign(`lack ${town.id}`, { dimension: entity.dimension, at: { x: town.banner[0] + 0.5, y: town.banner[1], z: town.banner[2] + 0.5 } }, join(siteName(site), "\n", says(true)), { ticks, high: 2.9 });
    return need;
  };
  try {
    const need = show(400);
    if (!(site.told > system.currentTick)) {
      site.told = system.currentTick + TELL_EVERY;
      const say = (color, text) => rulersOnline(town).forEach(player => tell(player, color, text)), what = wanted(town, site);
      say("§6", t(`message.kingdomsatwar.town.${hasStorage(town) ? "waiting" : "no_storage"}`, nameOf(site), lackText(need)));
      const chest = yield* seek(town, what);
      if (chest) say("§e", strayText(town, what, chest));
    }
    const stand = standNear(entity.dimension, besideBanner(town), { to: 2 });
    if (stand && Math.hypot(entity.location.x - stand.x, entity.location.z - stand.z) > 6) yield* go(body, stand, { reach: 2, patience: 380 });
    while (missing()) {
      show(80);
      yield 40;
    }
  } finally {
    delete site.wait;
    unsign(`lack ${body.id}`);
    unsign(`lack ${town.id}`);
    body.idle = undefined;
  }
}

/** Bringt übrige Baustoffe zurück ins Lager. */
function* bringBack(body) {
  const { me, town, entity } = body;
  if (!me.mat?.some(n => n > 0) || body.brought > system.currentTick) return;
  body.brought = system.currentTick + 1200;
  if (!chests(town).length) return;
  const chest = nearestChest(town, entity.location), stand = standNear(entity.dimension, chest, { from: 1, to: 2, up: 1, down: 2 });
  body.phase = "bringt Übriges zurück";
  yield* go(body, stand ?? chest, { reach: stand ? 1 : 2.5, wait: 60, patience: 1200 });
  if (!containerAt(entity.dimension, chest)) return;
  lookAt(body, chest);
  gesture(entity, "work");
  lid(entity.dimension, chest);
  for (let k = 0; k < 3; k++) {
    while (me.mat[k] > 0) {
      const n = Math.min(64, me.mat[k]), rest = store(town, asItem(k, n), chest);
      me.mat[k] -= n - (rest?.amount ?? 0);
      if (rest) break;                                                    // voll
    }
  }
  if (!me.mat.some(n => n > 0)) delete me.mat;
  save();
  yield 10;
}

// ------------------------------------------------------------------------------------------------ Abreißen
function* tearDown(body, work) {
  const { entity, me, town } = body, { site, dimension } = work;
  hold(body, "minecraft:iron_pickaxe");
  let credit = 0;
  if (work.parts && !(yield* travel(body, work))) return;
  const { part } = work;
  while (!work.finished) {
    if (town.sites[0] !== site || work.part !== part || !work.loaded) return;
    const i = work.site.n;
    if (!work.needs(i)) {
      let skipped = 0;
      while (!work.finished && skipped++ < 120 && !work.needs(work.site.n)) work.finish(work.site.n);
      yield 1;
      continue;
    }
    const at = work.at(i), feet = feetOf(entity);
    if (Math.hypot(at.x - feet.x, at.z - feet.z) > 7) {
      const stand = standNear(dimension, { x: at.x, y: site.at[1], z: at.z }, { from: 1, to: 6, up: 3, down: 4, ok: firm(dimension) });
      if (stand) yield* go(body, stand, { reach: 2, wait: 60, patience: 300 });
    }
    lookAt(body, at);
    gesture(entity, "work");
    credit = Math.min(work.parts ? 40 : 12, credit + (work.parts ? 24 : 5) * (body.pace ?? 1));
    let shown = 0;
    while (credit >= 1 && !work.finished) {
      credit--;
      const k = work.site.n, block = work.needs(k) && dimension.getBlock(work.at(k));
      if (block) {
        if (!shown) broke(dimension, work.at(k), block.typeId);
        else if (shown < SHOWN) crumbs(dimension, work.at(k), block.typeId);
        shown++;
        const kind = tear(town, site, block, work.piece(k));
        if (kind >= 0 && ++work.torn[kind] % 2 === 0) (me.mat ??= [0, 0, 0])[kind]++;      // die Hälfte lässt sich wieder verwenden
      }
      work.finish(k);
    }
    yield 6;
  }
  if (work.part !== part) return;
  if (work.more) return work.next();
  body.brought = 0;
  yield* bringBack(body);
  if (town.sites.includes(site)) wrapUp(work);
}

/** Braucht die Baustelle gerade etwas, das fehlt? (Für den Rat und das Fenster.) */
export const waitingFor = (town, site = town.sites[0]) => (site && site.wait !== undefined ? lack(town, site) : undefined);
export { carried, dimensionOf };
