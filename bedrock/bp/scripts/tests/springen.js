// Was man überspringen soll, lässt sich überspringen – auch über einen Realm. Der Spieler springt so, dass die Welle auf SEINEM Bildschirm genau unter seinem höchsten Punkt durchläuft,
// oder erst, wenn sie fast bei ihm ist; der Server erfährt davon `late` Ticks später (allein etwa einer, über einen Realm drei bis fünf). Wer stehen bleibt, wird getroffen.
import { BlockVolume, system, world } from "@minecraft/server";
import { fx, nova } from "../boss/core/index.js";
import { ripple } from "../boss/hueter/guardian.js";
import { line } from "../boss/welten/anni.js";
import { crescent } from "../boss/welten/common.js";
import { surf } from "../boss/welten/karkinos.js";
import { highRing, sickle } from "../boss/welten/schrolli_licht.js";
import { ARTS, fightOf } from "../mobs/fight.js";
import { MOVES } from "../data/combat.js";
import { field } from "./lib/welten.js";
import { probe } from "./lib/probe.js";

/** Ein Sprung ist nach fünfeinhalb Ticks am höchsten; mancher springt erst im letzten Augenblick. */
const UP = 5.5, LAST = 3.5;
/** [so viel später kommt der Sprung an, so viele Ticks vor der Welle springt er] */
const JUMPS = [[1, UP], [3, UP], [5, UP], [1, LAST], [3, LAST]], TOLD = "Verzögerung/Vorlauf 1/5,5 3/5,5 5/5,5 1/3,5 3/3,5";
const until = async (wait, tick) => {
  while (system.currentTick < tick) await wait(1);
};

probe("springen_koenig", async t => {
  const { ok, equal, wait, dimension } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:shattered_king", { x: 2800, away: 11 });
  /** Fester Boden und freie Sicht (der Bauhof baut manchmal in der Nähe) */
  const tidy = () => {
    const box = (y0, y1) => new BlockVolume({ x: at.x - 4, y: at.y + y0, z: at.z - 4 }, { x: at.x + 20, y: at.y + y1, z: at.z + 4 });
    dimension.fillBlocks(box(-1, -1), "minecraft:stone");
    dimension.fillBlocks(box(0, 8), "minecraft:air");
  };
  const calm = async far => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    boss.jobs = [];
    tidy();
    boss.place({ x: at.x, y: at.y + 2.5, z: at.z }, -90);
    me.clearVelocity();
    me.teleport({ x: at.x + far, y: at.y, z: at.z });
    for (let i = 0; i < 40 && !(me.isOnGround && i > 5); i++) await wait(1);
    body.heal();
    body.take();
  };
  // ---- Der Sternenstrahl: in der Mitte seines Bogens (Tick 70) ist er beim Ziel
  const beam = async (far, [late, lead] = []) => {
    await calm(far);
    boss.phase = 2;
    boss.force("beam", me);
    let leapt = late === undefined;
    for (let i = 0; i < 90 && boss.attack && boss.t < 86; i++) {
      await wait(1);
      if (leapt || boss.t < 70 + late - lead) continue;
      leapt = true;
      act("jump");
    }
    return body.take().length;
  };
  for (const far of [5, 11]) {
    ok(await beam(far) > 0, `Strahl, ${far} Blöcke: wer stehen bleibt, den trifft er nicht`);
    const hits = [];
    for (const jump of far < 8 ? JUMPS.slice(0, 2) : JUMPS) hits.push(await beam(far, jump));
    equal(hits, hits.map(() => 0), `Strahl, ${far} Blöcke: wer darüber springt, wird getroffen (${TOLD})`);
  }
  equal(await beam(2), 0, "Strahl: unter dem König trifft er");
  // ---- Die Ringe der Hüter
  const roll = async (options, [late, lead] = []) => {
    await calm(6);
    const start = system.currentTick;
    // da sieht man ihn bei sich (auf dem Server gerechnet)
    const there = start + (options.run?.() ?? (ripple(boss, { ...at }, { r0: 1.5, r1: 12, damage: 6, push: [0, 0], sprite: "dust", ...options }), (6 - 1.5) / options.speed));
    if (late !== undefined) await until(wait, there + late - lead), act("jump");
    await until(wait, there + 14);
    return body.take().length;
  };
  for (const [name, options] of Object.entries({ Akkord: { speed: 0.42 }, Lavawoge: { speed: 0.55 }, Glockenschlag: { speed: 0.6 }, Stampfen: { speed: 0.62 }, Seelen: { speed: 0.72 },
    Drachenring: {
      run() {
        const art = nova({ name: "ring", load: 3 }), own = {};
        art.start?.(boss, me, own);
        boss.during(50, i => art.tick(boss, me, i, own));
        return 3 + (6 - 3) / (17 / 24);
      },
    },
    Sichel: { run: () => (crescent(boss, { ...at }, { x: 1, y: 0, z: 0 }, { push: [0, 0] }), 6 / 0.8 - 1) } })) {
    ok(await roll(options) === 1, `${name}: wer stehen bleibt, wird nicht genau einmal getroffen`);
    const hits = [];
    for (const jump of JUMPS) hits.push(await roll(options, jump));
    equal(hits, JUMPS.map(() => 0), `${name}: wer darüber springt, wird getroffen (${TOLD})`);
  }
  // ---- Der Feuerring gewöhnlicher Monster
  const { START, GROWTH } = MOVES.FIRE_RING.num;
  const ring = async ([late, lead] = []) => {
    await calm(4);
    const mob = dimension.spawnEntity("minecraft:husk", { x: at.x, y: at.y, z: at.z });
    await wait(4);
    const fight = fightOf(mob);
    mob.addEffect("slowness", 400, { amplifier: 200, showParticles: false });
    mob.addEffect("weakness", 400, { amplifier: 200, showParticles: false });
    fight.start(ARTS.FIRE_RING, me);
    for (let i = 0; i < 60 && fight.phase !== "act"; i++) await wait(1);
    const there = system.currentTick + (Math.hypot(me.location.x - mob.location.x, me.location.z - mob.location.z) - START) / GROWTH;
    if (late !== undefined) await until(wait, there + late - lead), act("jump");
    await until(wait, there + 14);
    if (mob.isValid) mob.remove();
    return body.take().filter(hit => hit.cause !== "fireTick" && hit.cause !== "fire").length;
  };
  ok(await ring() > 0, "Feuerring: wer stehen bleibt, den trifft er nicht");
  const burnt = [];
  for (const jump of JUMPS) burnt.push(await ring(jump));
  equal(burnt, JUMPS.map(() => 0), `Feuerring: wer darüber springt, wird getroffen (${TOLD})`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 260 });

// Was seine eigene Rechnung hat: Schrollis Sichel und sein Ring in Kopfhöhe, die Brandungswelle des Karkinos, die Zeilen der Anni (der König leiht ihnen seinen Platz)
probe("springen_rest", async t => {
  const { ok, equal, wait } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:shattered_king", { x: 4000, away: 6 });
  /** `run()` lässt es los und sagt, nach wie vielen Ticks man es bei sich sieht. */
  const dodge = async ({ run, duck }, [late, lead] = []) => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
    boss.jobs = [];
    boss.place({ x: at.x, y: at.y + 2.5, z: at.z }, -90);
    me.clearVelocity();
    me.teleport({ x: at.x + 6, y: at.y, z: at.z });
    for (let i = 0; i < 40 && !(me.isOnGround && i > 5); i++) await wait(1);
    body.heal();
    body.take();
    const there = system.currentTick + run();
    if (late !== undefined) await until(wait, there + late - lead), act(...(duck ? ["sneak", true] : ["jump"]));
    await until(wait, there + 14);
    if (duck) await act("sneak", false);
    return body.take().length;
  };
  for (const [name, art] of Object.entries({
    "Sichel aus Licht": { run: () => (sickle(boss, { ...at }, -90, { life: 24 }), (6 - 1.1) / 0.85) },
    Brandungswelle: { run: () => (surf(boss, { ...at }), (6 - 2) / 0.45) },
    "rote Zeile": { run: () => (line(boss, true, -90, 8), 8 + 90 / 8) },
    "blaue Zeile": { duck: true, run: () => (line(boss, false, 90, -8), 8 + 90 / 8) },
    "Ring in Kopfhöhe": { duck: true, run: () => (highRing(boss, { ...at }, { life: 24, damage: 6 }), (6 - 2) / 0.6) },
  })) {
    ok(await dodge(art) > 0, `${name}: wer stehen bleibt, den trifft sie nicht`);
    const hits = [];
    for (const jump of JUMPS) hits.push(await dodge(art, jump));
    equal(hits, JUMPS.map(() => 0), `${name}: wer ${art.duck ? "sich duckt" : "springt"}, wird getroffen (${TOLD})`);
  }
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 150 });

// Der Hufschlag des Minotaurus: Ein Kreis füllt sich, dann bebt der Boden
probe("springen_hufschlag", async t => {
  const { ok, equal, wait } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:minotaur", { x: 4400, away: 5 });
  const stomp = async ([late, lead] = []) => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.data.next = 1e9;                                          // (kein Hieb im Gehen dazwischen)
    boss.place({ x: at.x, y: at.y, z: at.z }, -90);
    me.clearVelocity();
    me.teleport({ x: at.x + 5, y: at.y, z: at.z });
    for (let i = 0; i < 40 && !(me.isOnGround && i > 5); i++) await wait(1);
    body.heal();
    body.take();
    boss.force("stomp", me);
    let leapt = late === undefined;
    for (let i = 0; i < 40 && boss.attack && boss.t < 34; i++) {
      await wait(1);
      if (!leapt && boss.t >= 20 + late - lead) leapt = true, act("jump");
    }
    return body.take().length;
  };
  equal(await stomp(), 1, "wer stehen bleibt, wird nicht genau einmal getroffen");
  const hits = [];
  for (const jump of JUMPS) hits.push(await stomp(jump));
  equal(hits, JUMPS.map(() => 0), `wer springt, wird getroffen (${TOLD})`);
  ok(boss.valid, "der Minotaurus ist fort");
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 60 });

// Die Spindel der Sternenweberin: Alle 37 Ticks läuft einer ihrer vier Fäden durch, sechsmal muss man springen
probe("springen_spindel", async t => {
  const { ok, equal, wait } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:star_weaver", { x: 3400, away: 8 });
  // Nur die Fäden zählen; was ihn sonst trifft (ein Sturz, ein Tier im Dunkeln), steht mit Ursache in der Messung
  const struck = [], listen = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damageSource }) => void (hurtEntity.id === me.id && struck.push(damageSource.cause)));
  const whirl = async (far, late) => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
    boss.jobs = [];
    boss.place({ x: at.x, y: at.y, z: at.z }, -90);
    // Er tritt erst heran, wenn sich die Fäden gleichmäßig drehen und eben einer vorbei ist (vorher wartet er außer Reichweite)
    const spot = { x: at.x + far, y: at.y, z: at.z }, COME = 34;
    me.clearVelocity();
    me.teleport({ ...spot, x: at.x + 20 });
    for (let i = 0; i < 40 && !(me.isOnGround && i > 5); i++) await wait(1);
    body.heal();
    body.take();
    boss.place({ x: at.x, y: at.y, z: at.z }, -90);                // (inzwischen ging sie auf ihn zu; je näher an ihr, desto länger braucht ein Faden, um vorbeizukommen)
    boss.phase = 2;
    boss.force("spindle", me);
    const c = boss.run.at, quarter = Math.PI / 2, turn = 2.4 * Math.PI / 180;
    let next = COME, there = false;
    /** So viele Ticks, bis der nächste Faden (wie gezeichnet) bei diesem Ort ist */
    const coming = l => (((Math.atan2(l.z - c.z, l.x - c.x) - boss.run.angle) % quarter) + quarter) % quarter / turn;
    const jumps = [], hits = [], others = [];
    struck.length = 0;
    for (let i = 0; i < 150 && boss.attack && boss.t < 140; i++) {
      await wait(1);
      for (const cause of struck.splice(0)) cause === "magic" ? hits.push(boss.t) : others.push(`${cause} ${boss.t}`);
      // (alle 37,5 Ticks ein Faden; er trifft noch DELAY und gut zwei Ticks, nachdem er hier vorbei war: Wer ihm auf dem Fuß folgte, liefe hinein)
      if (!there && boss.t >= COME && coming(spot) > 16 && coming(spot) < 34 - fx.DELAY) there = true, me.teleport(spot);
      if (!there || late === undefined || boss.t < next || Math.abs(coming(me.location) + late - UP) > 0.6) continue;
      next = boss.t + 14;
      jumps.push(boss.t);
      act("jump");
    }
    return { hits, jumps, ...(others.length ? { others } : {}) };
  };
  ok((await whirl(8)).hits.length > 1, "wer stehen bleibt, den treffen die Fäden nicht");
  const seen = [];
  for (const [far, late] of [[8, 1], [8, 3], [8, 4], [12, 3]]) seen.push(await whirl(far, late));
  world.afterEvents.entityHurt.unsubscribe(listen);
  console.warn(`[KAW] MESSUNG Spindel ${JSON.stringify(seen)}`);
  equal(seen.map(s => s.hits), [[], [], [], []], "wer über die Fäden springt, wird getroffen (in welchem Tick)");
  ok(seen.every(s => s.jumps.length >= 2), `er springt nicht oft genug (${JSON.stringify(seen.map(s => s.jumps))})`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 120 });
