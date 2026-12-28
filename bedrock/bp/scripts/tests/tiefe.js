// Kobold und Mimik, wie Java 1.1 sie macht (dort: Fix11WesenGameTests): Der Kobold rennt immer davon – auch in der Ecke und im schmalen Gang, nie bleibt er stehen –, stiehlt nur noch im
// Vorbeirennen oder wenn keiner nah ist, und beide begegnen einem unter Tage im selben Takt wie dort.
import { ItemStack, world } from "@minecraft/server";
import { creatureOf } from "../companions/creatures.js";
import { bodyOf } from "../core/mind.js";
import { hasPose } from "../core/body.js";
import { escape, reachable } from "../core/walk.js";
import { emerge, pace as kobolds, paces as burrows } from "../mobs/beasts/burrows.js";
import { encounters, Pace, underground } from "../mobs/beasts/depths.js";
import { frightener } from "../mobs/beasts/kobold.js";
import { lurk, pace as mimics, paces as lairs } from "../mobs/beasts/lairs.js";
import { probe } from "./lib/probe.js";

const KOBOLD = "kingdomsatwar:kobold", MIMIC = "kingdomsatwar:mimic";
/** So lange (Ticks) glaubt die Wegsuche noch, was vorher da stand (core/walk.js: FRESH). */
const STALE = 110;
const fill = (dimension, a, b, id) => dimension.runCommand(`fill ${a.map(Math.floor).join(" ")} ${b.map(Math.floor).join(" ")} ${id}`);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const round = n => Math.round(n * 100) / 100;
/** Lässt einen Generator laufen, einen Schritt je Tick. */
async function drive(generator, wait) {
  for (;;) {
    const { done, value } = generator.next();
    if (done) return value;
    await wait(1);
  }
}
/** Sieht ihm `ticks` lang jeden Tick zu: wie weit er kam, wie oft er sich regte, seine längste Pause, sein Tempo (Blöcke je Tick, solange er läuft). */
async function watch(mob, me, ticks, wait) {
  const seen = { all: 0, moves: 0, still: 0, longest: 0, far: 0, way: 0, prowls: 0, nearest: Infinity };
  let last = { ...mob.location };
  for (let i = 0; i < ticks && mob.isValid; i++) {
    await wait(1);
    if (!mob.isValid) break;
    const at = mob.location, step = flat(at, last);
    last = { ...at };
    seen.all++;
    if (step > 0.04) seen.moves++, seen.way += step, seen.still = 0;
    else seen.longest = Math.max(seen.longest, ++seen.still);
    seen.far = Math.max(seen.far, flat(at, me.location));
    seen.nearest = Math.min(seen.nearest, flat(at, me.location));
    if (hasPose(mob, "prowl")) seen.prowls++;
  }
  return seen;
}
const show = seen => JSON.stringify(seen, (_, v) => (typeof v === "number" ? round(v) : v));
/** Ein geschlossener Gang (sieben Blöcke lang, einer breit, zwei hoch) im Fels; der Spieler steht an seinem Anfang und schaut zur nahen Wand. */
async function corridor(dimension, me, { x, y, z }, wait) {
  fill(dimension, [x - 5, y - 1, z - 2], [x + 4, y + 4, z + 2], "stone");
  fill(dimension, [x - 4, y, z], [x + 2, y + 1, z], "air");
  me.teleport({ x: x - 3.5, y, z: z + 0.5 }, { rotation: { x: 0, y: 90 } });
  await wait(STALE);
  return { x: x + 2, y, z };
}

probe("tiefe_takt", async ({ ok }) => {
  // Wie viele Minuten zwischen zwei Begegnungen liegen, wenn man immerzu unterwegs ist (400 Stunden gerechnet)
  const minutes = pace => {
    let met = 0;
    const seconds = 400 * 3600;
    for (let i = 0; i < seconds; i++) if (pace.second(true, { x: i * 4, y: 0, z: 0 })) pace.met(), met++;
    return seconds / 60 / met;
  };
  const kobold = minutes(kobolds()), mimic = minutes(mimics());
  ok(kobold > 3 && kobold < 5, `ein Kobold alle ${round(kobold)} Minuten statt alle gut vier`);
  ok(mimic > 6.5 && mimic < 10, `eine Mimik alle ${round(mimic)} Minuten statt alle acht`);
  console.warn(`[KAW] TIEFE: Kobold alle ${round(kobold)} min, Mimik alle ${round(mimic)} min`);
  const still = kobolds(), above = kobolds(), once = new Pace(40, 20, 1, 150);
  let met = 0, tries = 0;
  for (let i = 0; i < 36000; i++) met += still.second(true, { x: 0, y: 0, z: 0 }) + above.second(false, { x: i * 4, y: 0, z: 0 });
  ok(!met, `auch wer stehen bleibt oder oben ist, dem begegnet etwas (${met} Mal)`);
  // fünfzehn Sekunden lang wird ein Platz gesucht, dann ist wieder der Zufall dran
  for (let i = 1; i <= 56; i++) tries += once.second(true, { x: i * 4, y: 0, z: 0 });
  ok(tries === 15, `Gesucht wird ${tries} statt 15 Sekunden lang`);
});

probe("kobold_rennt", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), { x, y, z } = at;
  // --- Im engen Hof (sieben mal sieben, Mauern ringsum), der Spieler in der Ecke, den Rücken zu ihm
  fill(dimension, [x - 1, y, z - 1], [x + 7, y + 2, z + 7], "stone");
  fill(dimension, [x, y, z], [x + 6, y + 2, z + 6], "air");
  me.teleport({ x: x + 0.5, y, z: z + 0.5 }, { rotation: { x: 0, y: 135 } });
  const bag = me.getComponent("minecraft:inventory").container;
  bag.setItem(0, new ItemStack("minecraft:torch", 16));
  await wait(STALE);
  let mob = dimension.spawnEntity(KOBOLD, { x: x + 2.5, y, z: z + 2.5 });
  await wait(20);
  let seen = await watch(mob, me, 200, wait);
  ok(seen.far > 5.5, `Er rennt nicht fort (weiteste Entfernung ${round(seen.far)})`);
  ok(seen.moves > seen.all * 0.6 && seen.longest < 30, `Er bleibt stehen, obwohl jemand da ist (${seen.moves} von ${seen.all} Ticks in Bewegung, längste Pause ${seen.longest})`);
  ok(!seen.prowls, `Er schleicht noch (${seen.prowls} Ticks)`);
  console.warn(`[KAW] KOBOLD Hof: ${show(seen)}`);
  if (mob.isValid) mob.remove();
  bag.setItem(0, undefined);
  fill(dimension, [x - 1, y, z - 1], [x + 7, y + 2, z + 7], "air");

  // --- Im schmalen, geschlossenen Gang, zwei Schritte neben ihm
  const end = await corridor(dimension, me, at, wait);
  mob = dimension.spawnEntity(KOBOLD, { x: x - 1.5, y, z: z + 0.5 });
  seen = await watch(mob, me, 50, wait);
  ok(seen.far > 5, `Im schmalen Gang rennt er nicht davon (nach zweieinhalb Sekunden höchstens ${round(seen.far)} Blöcke weit; bis zum Ende wären es ${end.x - x + 4})`);
  seen = await watch(mob, me, 200, wait);
  ok(mob.isValid && seen.longest < 30, `Am Ende des Gangs bleibt er stehen (${seen.longest} Ticks lang)`);
  console.warn(`[KAW] KOBOLD Gang: ${show(seen)}`);
  if (mob.isValid) mob.remove();
}, { seconds: 80 });

probe("kobold_tempo", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), { y, z } = at, from = at.x - 38, to = at.x + 38;
  // --- Eine lange Gasse: So schnell ist er mit Abstand, dicht verfolgt und nach einem Schlag (ein Spieler rennt 5,6 Blöcke je Sekunde)
  fill(dimension, [from, y - 1, z - 3], [to, y + 2, z + 3], "stone");
  fill(dimension, [from + 1, y, z], [to - 1, y + 1, z + 1], "air");
  await wait(STALE);
  const speeds = {};
  for (const [name, gap, hit] of [["mit Abstand", 11, false], ["dicht verfolgt", 5, false], ["nach einem Schlag", 5, true]]) {
    me.teleport({ x: from + 2.5, y, z: z + 0.5 }, { rotation: { x: 0, y: -90 } });
    const mob = dimension.spawnEntity(KOBOLD, { x: from + 2.5 + gap, y, z: z + 0.5 });
    await wait(12);
    let start, ticks = 0, still = 0, longest = 0, last = { ...mob.location };
    for (let i = 0; i < 260 && mob.isValid && mob.location.x < to - 9; i++) {
      if (hit && i % 60 === 0) mob.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
      me.teleport({ x: Math.max(me.location.x, mob.location.x - gap), y, z: z + 0.5 }, { rotation: { x: 0, y: -90 } });
      await wait(1);
      if (!mob.isValid) break;
      const step = flat(mob.location, last);
      last = { ...mob.location };
      if (i === 30) start = mob.location.x;
      if (i <= 30) continue;
      ticks++;
      longest = Math.max(longest, (still = step > 0.04 ? 0 : still + 1));
    }
    speeds[name] = mob.isValid && ticks ? round((mob.location.x - start) / ticks * 20) : 0;
    ok(longest < 6, `${name}: Er bleibt mitten im Rennen ${longest} Ticks stehen`);
    if (mob.isValid) mob.remove();
    await wait(4);
  }
  console.warn(`[KAW] KOBOLD Tempo (Blöcke je Sekunde): ${JSON.stringify(speeds)}`);
  // (jeder Schlag stößt ihn noch ein Stück voran)
  ok(Math.abs(speeds["mit Abstand"] - 4.9) < 0.6 && Math.abs(speeds["dicht verfolgt"] - 5.5) < 0.6 && Math.abs(speeds["nach einem Schlag"] - 6.4) < 0.9, `Tempo ${JSON.stringify(speeds)} statt 4,9 / 5,5 / 6,4`);

  // --- Ist keiner mehr in der Nähe, gibt er Ruhe; der im Gang nebenan, zehn Blöcke Fels weiter, schreckt ihn nicht
  me.teleport({ x: from + 2.5, y, z: z + 0.5 });
  const calm = dimension.spawnEntity(KOBOLD, { x: from + 40.5, y, z: z + 0.5 });
  await wait(30);
  ok(!frightener(calm) && bodyOf(calm)?.doing !== "flieht", `Er flieht vor jemandem, der 38 Blöcke weit weg ist (${bodyOf(calm)?.doing})`);
  fill(dimension, [from + 30, y, z], [from + 30, y + 1, z + 1], "stone");
  me.teleport({ x: from + 28.5, y, z: z + 0.5 }, { rotation: { x: 0, y: -90 } });
  await wait(8);
  calm.teleport({ x: from + 40.5, y, z: z + 0.5 });
  await wait(6);
  ok(!frightener(calm), "Er sieht durch die Wand");
  me.teleport({ x: from + 34.5, y, z: z + 0.5 }, { rotation: { x: 0, y: 90 } });
  await wait(6);
  ok(frightener(calm)?.id === me.id && bodyOf(calm)?.doing === "flieht", `Sechs Blöcke neben ihm hört er niemanden (${bodyOf(calm)?.doing})`);
  calm.remove();
  fill(dimension, [from, y - 1, z - 3], [to, y + 2, z + 3], "air");
}, { seconds: 110 });

probe("kobold_stiehlt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { x, y, z } = at;
  // --- In der Sackgasse bleibt nur der Weg am Verfolger vorbei: Wem er dabei in die Quere kommt, dem greift er in die Tasche und zwickt
  fill(dimension, [x - 15, y - 1, z - 2], [x + 12, y + 3, z + 2], "stone");
  fill(dimension, [x - 14, y, z], [x + 11, y + 1, z], "air");
  fill(dimension, [x + 6, y, z + 1], [x + 6, y + 1, z + 1], "air");
  await wait(STALE);
  const bag = me.getComponent("minecraft:inventory").container, life = me.getComponent("minecraft:health"), coal = () => bag.getItem(9)?.amount ?? 0;
  bag.setItem(9, new ItemStack("minecraft:coal", 40));
  me.teleport({ x: x + 6.5, y, z: z + 1.5 }, { rotation: { x: 0, y: 180 } });
  life.resetToMaxValue();
  let mob = dimension.spawnEntity(KOBOLD, { x: x + 10.5, y, z: z + 0.5 });
  let took = 0;
  for (let i = 0; i < 400 && coal() === 40; i++) await wait(1), took++;
  await wait(2);
  const stolen = 40 - coal();
  ok(stolen >= 1 && stolen <= 3, `Im Vorbeirennen greift er nicht in die Tasche (${stolen} Stück nach ${took} Ticks; er ist bei ${mob.isValid && round(mob.location.x - x)})`);
  equal(mob.isValid && JSON.parse(mob.getDynamicProperty("kaw:sack") ?? "[]"), [["minecraft:coal", stolen]], "sein Sack");
  ok(20 - life.currentValue >= 1 && 20 - life.currentValue < 1.6, `Er zwickt ${20 - life.currentValue} statt ein halbes Herz`);
  // mit Beute rennt er nur noch fort: kein zweiter Griff
  await wait(60);
  equal(40 - coal(), stolen, "Er greift ein zweites Mal zu, obwohl er schon Beute hat");
  ok(mob.isValid && flat(mob.location, me.location) > 10, `Mit der Beute rennt er nicht fort (${mob.isValid && round(flat(mob.location, me.location))} Blöcke)`);
  if (mob.isValid) mob.remove();
  bag.setItem(9, undefined);

  // --- Die Fackel am Weg nimmt er im Rennen mit
  me.teleport({ x: x + 6.5, y, z: z + 0.5 }, { rotation: { x: 0, y: -90 } });
  const torch = dimension.getBlock({ x: x - 4, y, z });
  torch.setType("minecraft:torch");
  mob = dimension.spawnEntity(KOBOLD, { x: x + 3.5, y, z: z + 0.5 });
  for (let i = 0; i < 160 && torch.typeId === "minecraft:torch"; i++) await wait(1);
  await wait(2);
  ok(torch.isAir && mob.isValid && (mob.getDynamicProperty("kaw:sack") ?? "").includes("torch"), "Die Fackel am Weg lässt er hängen");
  if (mob.isValid) mob.remove();
  for (const e of dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 })) e.remove();
}, { seconds: 60 });

probe("tiefe_plaetze", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { x, y, z } = at, end = await corridor(dimension, me, at, wait);
  for (let i = 0; i < 40 && dimension.getSkyLightLevel(end) > 0; i++) await wait(5);
  equal(dimension.getSkyLightLevel(end), 0, "Im Gang ist es noch hell");
  // --- Der Kobold wühlt sich am anderen Ende des Gangs aus dem Boden (nur dort sind es sechs Schritte), der zweite bleibt fort
  let mob = await drive(emerge(me, 6), wait);
  equal(mob?.isValid && [mob.location.x, mob.location.y, mob.location.z].map(Math.floor), [end.x, end.y, end.z], "Dort taucht der Kobold auf");
  equal((await drive(emerge(me, 8), wait))?.typeId, undefined, "Neben dem ersten taucht gleich der zweite auf");
  await wait(4);
  equal(bodyOf(mob)?.doing, "kommt", "Er wühlt sich nicht heraus");
  mob?.remove();
  // --- Schaut man hin, kommt keiner
  me.setRotation({ x: 0, y: -90 });
  await wait(3);
  equal((await drive(emerge(me, 6), wait))?.typeId, undefined, "Er taucht vor den Augen des Spielers auf");
  me.setRotation({ x: 0, y: 90 });
  await wait(3);

  // --- Die Mimik steht als Truhe am Ende des Gangs, mit dem Rücken zur Wand (weiter vorn ist an keiner Seite Platz vor einer Wand)
  mob = undefined;
  for (let i = 0; i < 12 && !mob; i++) mob = await drive(lurk(me, { crowd: 6, near: 3, far: 7 }), wait);
  await wait(6);
  ok(mob?.isValid && mob.typeId === MIMIC && !mob.getProperty("kingdomsatwar:awake"), "Es findet sich kein Platz für eine Mimik");
  if (mob?.isValid) {
    const { x: mx, y: my, z: mz } = mob.location, yaw = ((Math.round(mob.getRotation().y) % 360) + 360) % 360;
    equal([mx - end.x, my - end.y, mz - end.z].map(round), [0.5, 0, 0.5], "Sie steht nicht mitten im letzten Block des Gangs");
    equal(yaw, 90, "Sie schaut nicht aus dem Gang heraus");
    equal((await drive(lurk(me, { crowd: 8, near: 3, far: 7 }), wait))?.typeId, undefined, "Neben einer Mimik lauert gleich die nächste");
    creatureOf(mob).calm = 1e9;
    mob.remove();
  }
  // --- Im Hellen lauert keine
  dimension.setBlockType({ x: end.x - 1, y, z }, "minecraft:torch");
  for (let i = 0; i < 40 && dimension.getLightLevel(end) <= 7; i++) await wait(5);
  let bright = 0;
  for (let i = 0; i < 6; i++) {
    const wrong = await drive(lurk(me, { crowd: 6, near: 3, far: 7 }), wait);
    if (wrong) bright++, wrong.remove();
  }
  equal(bright, 0, `Eine Mimik taucht mitten im Hellen auf (Licht ${dimension.getLightLevel(end)})`);

  // --- Unter Tage ist, wer tief genug und ohne Himmelslicht ist – nicht neben dem eigenen Bett, und nur, wenn Wesen erscheinen dürfen
  fill(dimension, [x - 6, 30, z - 6], [x + 6, 38, z + 6], "stone");
  fill(dimension, [x - 3, 32, z - 3], [x + 3, 34, z + 3], "air");
  me.teleport({ x: x + 0.5, y: 32, z: z + 0.5 });
  await wait(30);
  const under = (spawning = true) => {
    const rule = world.gameRules.doMobSpawning;
    world.gameRules.doMobSpawning = spawning;
    const yes = underground(me);
    world.gameRules.doMobSpawning = rule;
    return yes;
  };
  const bed = me.getSpawnPoint(), far = { dimension, x: x + 60, y: 32, z }, near = { dimension, x: x + 6, y: 33, z: z + 4 };
  me.setSpawnPoint(far);
  const found = [under(), under(false)];
  me.setSpawnPoint(near);
  found.push(under());
  me.setSpawnPoint(bed);
  equal(found, [true, false, false], "unter Tage: fern vom Bett, ohne die Spielregel, neben dem Bett");
  me.teleport({ x: x + 0.5, y, z: z + 0.5 });
  equal(under(), false, "Hoch oben gilt er als unter Tage");
  fill(dimension, [x - 6, 30, z - 6], [x + 6, 38, z + 6], "stone");
}, { seconds: 80 });

// Die ganze Kette, wie im Spiel: Zwei Freunde gehen tief unten durch einen Gang mit einem Knick, beide sind fällig – es kommt ein Kobold und eine Mimik, nicht je zwei, und danach ist für beide Ruhe
probe("tiefe_zu_zweit", async ({ ok, equal, player, dimension, at, wait }) => {
  const { x, z } = at, y = 32, count = type => dimension.getEntities({ type, location: { x, y, z }, maxDistance: 60 }).length;
  fill(dimension, [x - 24, y - 2, z - 4], [x + 24, y + 4, z + 28], "stone");
  fill(dimension, [x - 20, y, z], [x + 20, y + 1, z], "air");
  fill(dimension, [x + 20, y, z], [x + 20, y + 1, z + 24], "air");
  fill(dimension, [x - 20, y, z], [x - 20, y + 1, z + 24], "air");
  const friends = [(await player()).me, (await player()).me], place = i => ({ x: x + 0.5 + i * 5, y, z: z + 0.5 });
  const go = step => friends.forEach((me, i) => me.teleport({ ...place(i), x: place(i).x + (step % 2 ? 4 : 0) }, { rotation: { x: 0, y: step % 2 ? 90 : -90 } }));
  go(0);
  await wait(STALE);
  for (let i = 0; i < 40 && friends.some(me => dimension.getSkyLightLevel(me.getHeadLocation()) > 0); i++) await wait(5);
  const rule = world.gameRules.doMobSpawning, seen = {};
  // (von selbst soll hier niemand erscheinen, nur was der Takt bringt)
  const strangers = world.afterEvents.entitySpawn.subscribe(({ entity }) => entity.isValid && ![KOBOLD, MIMIC, "minecraft:player"].includes(entity.typeId) && entity.dimension.id === dimension.id && entity.location.y < 60 && entity.remove());
  world.gameRules.doMobSpawning = true;
  try {
    // (beide im selben Augenblick an der Reihe: Gesucht wird nur für einen, sonst kämen zwei)
    let met = 0;
    const own = encounters("Probe", () => new Pace(1, 1, 1, 150), function* () {
      for (let i = 0; i < 6; i++) yield;
      return ++met > 0;
    });
    for (let step = 1; step <= 5; step++) {
      go(step);
      await wait(20);
    }
    equal([met, ...friends.map(me => own.get(me.id)?.rest > 100)], [1, true, true], "Zwei zugleich an der Reihe: wie viele Begegnungen, Ruhe für beide");
    for (const me of friends) own.get(me.id).pause = own.get(me.id).rest = 1e9;                  // (dieser Takt schweigt von jetzt an)
    for (const [name, paces, type] of [["Kobold", burrows, KOBOLD], ["Mimik", lairs, MIMIC]]) {
      for (const me of friends) paces.set(me.id, new Pace(1, 1, 1, 150));
      let most = 0, ticks = 0;
      for (let step = 1; step <= 12; step++) {
        go(step);
        await wait(20);
        most = Math.max(most, count(type));
        if (!most) ticks += 20;
      }
      seen[name] = { most, ticks, rest: friends.map(me => paces.get(me.id)?.rest > 100) };
      equal([most, ...seen[name].rest], [1, true, true], `${name}: wie viele höchstens, Ruhe für beide`);
      for (const mob of dimension.getEntities({ type, location: { x, y, z }, maxDistance: 60 })) mob.remove();
    }
  } finally {
    world.gameRules.doMobSpawning = rule;
    world.afterEvents.entitySpawn.unsubscribe(strangers);
  }
  console.warn(`[KAW] TIEFE zu zweit: ${JSON.stringify(seen)}`);
  friends.forEach((me, i) => me.teleport({ x: x + 0.5 + i, y: at.y, z: z + 0.5 }));
  fill(dimension, [x - 24, y - 2, z - 4], [x + 24, y + 4, z + 28], "stone");
}, { seconds: 90 });

// Was die beiden Suchen kosten: der Weg fort (für jeden fliehenden Kobold höchstens alle fünf Ticks) und der Blick auf alle Plätze ringsum (alle paar Minuten einmal)
probe("tiefe_kosten", async ({ ok, player, dimension, at, wait }) => {
  await player();
  await wait(STALE);
  const cost = generator => {
    const start = Date.now();
    let steps = 0, worst = 0, found;
    for (;;) {
      const before = Date.now(), { done, value } = generator.next();
      worst = Math.max(worst, Date.now() - before);
      steps++;
      if (done) {
        found = value;
        break;
      }
    }
    return { ms: Date.now() - start, steps, worst, found: found.length };
  };
  const middle = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, runs = [];
  for (let i = 0; i < 20; i++) runs.push(cost(escape(dimension, middle, { x: at.x - 5 + i % 3, y: at.y, z: at.z + 0.5 })));
  const flood = cost(reachable(dimension, middle, { far: 48, limit: 2400 })), mean = runs.reduce((sum, { ms }) => sum + ms, 0) / runs.length;
  console.warn(`[KAW] TIEFE KOSTEN: Flucht im Mittel ${round(mean)} ms in ${round(runs.reduce((sum, { steps }) => sum + steps, 0) / runs.length)} Schritten (längster ${Math.max(...runs.map(run => run.worst))} ms), alle Plätze ${flood.ms} ms in ${flood.steps} Schritten (${flood.found} Plätze, längster ${flood.worst} ms)`);
  ok(mean < 12 && flood.steps > 20, `zu teuer: ${mean} ms`);
});
