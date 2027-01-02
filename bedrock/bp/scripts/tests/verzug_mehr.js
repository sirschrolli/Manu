// Fortsetzung von verzug.js: Parieren, Hiebe der Bosse, Zauberziele, zurückgeschlagene Geschosse und der Rollfelsen – mit einem Weg von 0, 3 und 5 Ticks (bei den Bossen auch 8).
// Der Spieler steht auf dem Server; was er nach seinem Bild täte, geschieht hier darum so viele Ticks später. Was er sieht, ist so alt.
import { system, world } from "@minecraft/server";
import { shoot as cast, shotsOf, stands } from "../boss/core/index.js";
import { pretendLag, waiting } from "../core/lag.js";
import { boulders, dropBoulder } from "../dungeon/boulder.js";
import { target } from "../gear/lib.js";
import { fightOf } from "../mobs/fight.js";
import { shoot as loose } from "../mobs/shots.js";
import { life, stage } from "./lib/fight.js";
import { field } from "./lib/welten.js";
import { probe } from "./lib/probe.js";

const WAYS = [0, 3, 5];
/** Zum Weg gehört in der Rechnung der eine Tick, bis das Bild steht. */
const away = (me, way) => pretendLag(me, way + 1);
const until = async (wait, tick) => {
  while (system.currentTick < tick) await wait(1);
};

// ------------------------------------------------------------------------------------------------------------ Parieren mit dem Rundschild
probe("verzug_schild", async ({ equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), lines = [], body = me.getComponent("minecraft:health");
  await s.reset();
  world.setTimeOfDay(6000);
  const foe = await s.dummy(2.6), place = { ...foe.location };
  await s.hold("steel_buckler");
  me.removeEffect("resistance");
  /** Er duckt sich `lead` Ticks vor dem Hieb, den er sieht. `art`: ein Schlag, der auf ihn gewartet hat (Kunst eines Monsters); sonst ein gewöhnlicher Hieb. */
  const round = async (way, lead, art) => {
    away(me, way);
    await act("sneak", false);
    foe.teleport(place);
    for (const effect of foe.getEffects()) if (effect.typeId.endsWith("weakness")) foe.removeEffect(effect.typeId);
    body.setCurrentValue(body.effectiveMax);
    await s.face(foe);
    await wait(12);
    const held = art ? lead : lead - way;                          // so lange ist er hier schon geduckt, wenn der Hieb fällt (unter null: Es kommt erst danach an)
    if (held >= 0) {
      act("sneak", true);
      for (let i = 0; i < 10 && !me.isSneaking; i++) await wait(1);
      await until(wait, system.currentTick + held);
    }
    const before = life(me);
    waiting(art ? way : 0, () => me.applyDamage(4, { cause: "entityAttack", damagingEntity: foe }));
    await wait(3);
    return life(me) < before ? "trifft" : foe.getEffect("weakness") ? "pariert" : "deckt";
  };
  for (const [name, art, lead, want] of [
    ["Hieb, 6 Ticks vorher geduckt", false, 6, "pariert"], ["Hieb, erst mit ihm geduckt", false, 0, "trifft"], ["Hieb, lange vorher geduckt", false, 26, "deckt"],
    ["Kunst, 4 Ticks vorher geduckt", true, 4, "pariert"], ["Kunst, einen Tick vorher geduckt", true, 0, "trifft"], ["Kunst, lange vorher geduckt", true, 14, "deckt"],
  ]) {
    const got = [];
    for (const way of WAYS) got.push(await round(way, lead, art));
    lines.push(`${name}: ${got.join("/")}`);
    equal(got, WAYS.map(() => want), `${name} (Weg ${WAYS.join("/")})`);
  }
  console.warn(`[KAW] VERZUG Schild (Weg ${WAYS.join("/")}) ${lines.join(" | ")}`);
  await s.reset();
}, { seconds: 90 });

// ------------------------------------------------------------------------------------------------------------ Zauber, die ein Ziel suchen: Er zielt dorthin, wo er es sieht
probe("verzug_zauberziel", async ({ ok, equal, dimension, at, wait }) => {
  const pig = dimension.spawnEntity("minecraft:pig", { x: at.x + 7.5, y: at.y, z: at.z - 8.5 }), trail = [], lines = [];
  await wait(5);
  for (let i = 0; i < 26; i++) {
    pig.clearVelocity();
    pig.applyImpulse({ x: 0, y: 0, z: 0.4 });
    await wait(1);
    trail.unshift({ ...pig.getAABB().center });
  }
  const pace = Math.hypot(trail[0].x - trail[5].x, trail[0].z - trail[5].z) / 5, eye = { x: at.x - 6.5, y: at.y + 1.6, z: at.z + 0.5 };
  ok(pace > 0.2, `das Schwein läuft nicht (${pace.toFixed(2)} Blöcke je Tick)`);
  /** Trifft ein Zauber es, wenn er auf diesen Punkt zielt? */
  const finds = (way, p) => {
    const d = { x: p.x - eye.x, y: p.y - eye.y, z: p.z - eye.z }, l = Math.hypot(d.x, d.y, d.z), look = { x: d.x / l, y: d.y / l, z: d.z / l };
    const me = { typeId: "minecraft:player", id: `Zauberer${way}`, dimension, getHeadLocation: () => eye, getViewDirection: () => look };
    away(me, way);
    const found = target(me, 26, { test: e => e.id === pig.id });
    pretendLag(me);
    return !!found;
  };
  for (const way of WAYS) {
    const seen = trail[way], gone = { ...seen, z: seen.z - 2.2 };
    lines.push(`Weg ${way}: gesehen ${finds(way, seen)}, 2,2 Blöcke dahinter ${finds(way, gone)}`);
    equal([finds(way, seen), finds(way, gone)], [true, false], `Weg ${way}: trifft, wo er es sieht, und nicht daneben`);
  }
  equal(finds(0, trail[5]), pace * 5 < 1, "im eigenen Spiel zählt nur, wo es ist");
  console.warn(`[KAW] VERZUG Zauberziel (${pace.toFixed(2)} Blöcke je Tick) ${lines.join(" | ")}`);
  pig.remove();
}, { seconds: 30 });

// ------------------------------------------------------------------------------------------------------------ Der Rollfelsen: Er erfasst einen, wenn man ihn bei sich sieht
probe("verzug_felsen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), lines = [], life = me.getComponent("minecraft:health");
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  for (const way of WAYS) {
    away(me, way);
    life.resetToMaxValue();
    me.clearVelocity();
    me.teleport({ x: at.x - 5.5, y: at.y, z: at.z + 0.5 }, { rotation: { x: 0, y: -90 } });
    await wait(6);
    ok(dropBoulder(dimension, { x: at.x - 13, y: at.y + 4, z: at.z }, "east"), "der Felsen fällt nicht");
    const own = boulders().at(-1);
    let gap;                                                       // (er bleibt stehen: Hier ist der Felsen also früher bei ihm als auf seinem Bild)
    for (let i = 0; i < 160 && own.entity.isValid && gap === undefined; i++) {
      await wait(1);
      if (own.hits.has(me.id)) gap = Math.abs(at.x - 5.5 - own.trail[Math.min(way, own.trail.length - 1)].x);
    }
    if (own.entity.isValid) own.entity.remove();
    lines.push(`Weg ${way}: ${gap?.toFixed(2)}`);
    // (anderthalb Blöcke Halbmesser und ein halber Körper, dazu die zwei Ticks, in denen er nachsieht)
    ok(gap > 1 && gap < 2.3, `Weg ${way}: Als er ihn erfasste, sah er ihn ${gap?.toFixed(2)} Blöcke weit weg (Mitte zu Mitte)`);
    await wait(10);
  }
  console.warn(`[KAW] VERZUG Rollfelsen, gesehener Abstand beim Treffer: ${lines.join(" | ")}`);
}, { seconds: 60 });

// ------------------------------------------------------------------------------------------------------------ Hiebe der Bosse: Wer nach seinem Bild rechtzeitig läuft, ist draußen
probe("verzug_bosshieb", async t => {
  const { ok, equal, wait } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:shattered_king", { x: 4800, away: 6 });
  const FAR = [...WAYS, 8], REACT = [2, 4, 6, 9, 13], lines = [];
  // ein Stoß, den nur die Bewegung ankündigt: eine Gasse, knapp zwei Blöcke breit, Treffer im zwölften Tick
  const LANDS = 12, alley = stands(l => Math.abs(l.z - at.z) < 0.95 && Math.abs(l.x - at.x) < 14);
  const thrust = { name: "stoss", ticks: 22, lands: LANDS, turn: LANDS - 3, cooldown: 30, weight: 1, tick: (b, target, i) => i === LANDS && b.hit(b.foes.all().filter(alley), { damage: 5, push: [0, 0] }) };
  let tempo = 1;
  Object.defineProperty(boss, "tempo", { configurable: true, get: () => tempo });
  /** Er läuft `react` Ticks, nachdem er den Boss ausholen sah, zur Seite. Wird er getroffen? */
  const round = async (way, react) => {
    away(me, way);
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
    boss.jobs = [];
    boss.place({ x: at.x, y: at.y + 2.5, z: at.z }, -90);
    await act("stop");
    me.clearVelocity();
    me.teleport({ x: at.x + 6, y: at.y, z: at.z }, { rotation: { x: 0, y: 90 } });
    await wait(5);
    body.heal();
    body.take();
    const start = system.currentTick;
    boss.startAttack(thrust, me);
    const { pace } = boss;
    await until(wait, start + react + way);
    act("walk", 1, 0, 0.7);                                        // (so schnell, wie man rennt: gut ein Viertelblock je Tick)
    for (let i = 0; i < 40 && boss.attack; i++) await wait(1);
    await act("stop");
    return { hit: body.take().length > 0, pace };
  };
  for (tempo of [1, 1.37]) {
    const table = [];
    for (const way of FAR) {
      const row = [];
      let pace;
      for (const react of REACT) {
        const got = await round(way, react);
        row.push(got.hit);
        ({ pace } = got);
      }
      table.push(row);
      lines.push(`Tempo ${tempo}, Weg ${way} (holt aus mit ${pace.toFixed(2)}): ${row.map((hit, i) => `${REACT[i]}${hit ? " getroffen" : " frei"}`).join(", ")}`);
      if (!way) equal(pace, tempo, "im eigenen Spiel holt er so schnell aus wie immer");
      ok(!row[0], `Tempo ${tempo}, Weg ${way}: Wer zwei Ticks danach losläuft, wird getroffen`);
      ok(row.at(-1), `Tempo ${tempo}, Weg ${way}: Wer erst nach dreizehn Ticks losläuft, kommt davon`);
    }
    const last = row => row.lastIndexOf(false);                    // so spät darf er höchstens loslaufen
    for (const [i, row] of table.entries()) ok(Math.abs(last(row) - last(table[0])) <= 1, `Tempo ${tempo}, Weg ${FAR[i]}: Es gelingt bis ${REACT[last(row)]} Ticks, im eigenen Spiel bis ${REACT[last(table[0])]}`);
  }
  console.warn(`[KAW] VERZUG Bosshieb: ${lines.join(" | ")}`);
  delete boss.tempo;
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 200 });

// ------------------------------------------------------------------------------------------------------------ Geschosse zurückschlagen: Es zählt der Hieb nach seinem Bild
probe("verzug_geschoss", async t => {
  const { ok, wait } = t, { boss, me, act, body, place, at } = await field(t, "kingdomsatwar:shattered_king", { x: 5200, away: 10 });
  const lines = [], far = l => Math.hypot(l.x - me.location.x, l.y - me.location.y - 0.9, l.z - me.location.z);
  const calm = async way => {
    away(me, way);
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
    boss.jobs = [];
    boss.place({ x: at.x, y: at.y + 1, z: at.z }, -90);
    me.clearVelocity();
    me.teleport({ x: at.x + 10, y: at.y, z: at.z }, { facingLocation: { x: at.x, y: at.y + 1.3, z: at.z } });
    await wait(6);
    body.heal();
    body.take();
  };
  /**
   * Es fliegt heran; er schlägt zu, wenn er es `near` Blöcke vor sich sieht, oder `late` Ticks nachdem es auf seinem Bild bei ihm war. `where()`: wo es ist
   * (undefined: fort). Zurück kommt, ob er getroffen wurde.
   */
  const swing = async (way, { near, late }, where) => {
    let due, reached;
    const seen = [];                                               // (gezielt wird dorthin, wo er es sieht: `way` Ticks alt)
    for (let i = 0; i < 60; i++) {
      const l = where(), d = l && far(l), now = system.currentTick;
      if (l) seen.unshift({ ...l });
      if (l || i < 3) reached = d < 1.6 ? reached ?? now : reached;
      else reached ??= now;
      if (due === undefined && near !== undefined && d <= near) due = now + way;
      if (due === undefined && late !== undefined && reached !== undefined) due = reached + way + late;
      if (due === now) {
        // (beim Versetzen gälte `facingLocation` von den Füßen aus: Er sähe darüber hinweg)
        const eye = me.getHeadLocation(), aim = l && seen[Math.min(way, seen.length - 1)], d = aim ? { x: aim.x - eye.x, y: aim.y - eye.y, z: aim.z - eye.z } : { x: -3, y: 0, z: 0 };
        me.teleport(me.location, { rotation: { x: -Math.atan2(d.y, Math.hypot(d.x, d.z)) * 180 / Math.PI, y: -Math.atan2(d.x, d.z) * 180 / Math.PI } });
        act("attack");
      }
      if (due !== undefined && now > due + 14) break;
      await wait(1);
    }
    return body.take().length > 0;
  };
  for (const way of WAYS) {
    // das magische Geschoss eines Erzmagiers (das Script führt es)
    const missile = async when => {
      await calm(way);
      const shot = cast(boss, "missile_fire", { x: at.x + 1.5, y: at.y + 1.3, z: at.z }, { x: 1, y: 0, z: 0 }, 0.55, 5, { prey: me, speed: 0.55 });
      const hurt = await swing(way, when, () => (shotsOf(boss).includes(shot) && !shot.returned && shot.entity.isValid ? shot.entity.location : undefined));
      return [!!shot.returned, hurt];
    };
    const good = await missile({ near: 2.7 }), slow = await missile({ late: 5 });
    ok(good[0] && !good[1], `Magiergeschoss, Weg ${way}: rechtzeitig zugeschlagen, zurückgeworfen ${good[0]}, getroffen ${good[1]}`);
    ok(!slow[0] && slow[1], `Magiergeschoss, Weg ${way}: zu spät zugeschlagen, zurückgeworfen ${slow[0]}, getroffen ${slow[1]}`);
    // der Splitter eines Runenwächters (das Spiel führt ihn)
    const shard = async when => {
      await calm(way);
      boss.place({ x: at.x, y: at.y + 1, z: at.z - 12 }, -90);
      const mob = me.dimension.spawnEntity("minecraft:husk", { x: at.x, y: at.y, z: at.z });
      mob.addEffect("slowness", 400, { amplifier: 200, showParticles: false });
      await wait(6);
      fightOf(mob)?.setStyle({ temper: null, move: null, tempo: 1 });
      const before = life(mob), type = "kingdomsatwar:warden_shard";
      loose(mob, "SHARD", { x: at.x + 1, y: at.y + 1.3, z: at.z }, { x: 1.15, y: 0, z: 0 }, 6);
      const hurt = await swing(way, when, () => me.dimension.getEntities({ type, location: me.location, maxDistance: 16 })[0]?.location);
      await wait(6);
      const back = life(mob) < before;
      if (mob.isValid) mob.remove();
      for (const e of me.dimension.getEntities({ type })) e.remove();
      return [back, hurt];
    };
    const quick = await shard({ near: 3.4 }), lame = await shard({ late: 5 });
    ok(quick[0] && !quick[1], `Splitter, Weg ${way}: rechtzeitig zugeschlagen, trifft den Schützen ${quick[0]}, ihn selbst ${quick[1]}`);
    ok(!lame[0] && lame[1], `Splitter, Weg ${way}: zu spät zugeschlagen, trifft den Schützen ${lame[0]}, ihn selbst ${lame[1]}`);
    lines.push(`Weg ${way}: Geschoss ${good}/${slow}, Splitter ${quick}/${lame}`);
  }
  console.warn(`[KAW] VERZUG Zurückschlagen (zurück, getroffen; rechtzeitig/zu spät) ${lines.join(" | ")}`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 120 });
