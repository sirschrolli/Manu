// Auf den Augenblick kommt es an – und der Spieler sitzt über einen Realm ein paar Ticks weit weg. Jede Probe spielt dasselbe mit einem Weg von 0 (im eigenen Spiel), 3 und 5
// Ticks hin und zurück: Wer nach SEINEM Bild rechtzeitig handelt, dem geschieht nichts, wer zu spät ist, den trifft es – gleich, wie weit er weg ist. Der Spieler steht dabei
// auf dem Server; was er tut, geschieht darum so viele Ticks später, als er es auf seinem Bild täte. (Wellen und Ringe der Bosse: springen.js.)
import { BlockVolume, world } from "@minecraft/server";
import { afterDamage, onDamage } from "../core/damage.js";
import { lagOf, late, pretendLag } from "../core/lag.js";
import { chop } from "../craft/games.js";
import { rhythm } from "../craft/smith.js";
import { play } from "../craft/play.js";
import { apart, bladeAt, PERIOD } from "../dungeon/pendulum.js";
import { Fight, manners } from "../fishing/fight.js";
import { ARTS, fightOf } from "../mobs/fight.js";
import { dealing } from "../mobs/strike.js";
import { sighted } from "../war/tourney/joust.js";
import { bot } from "./lib/bot.js";
import { probe } from "./lib/probe.js";

const WAYS = [0, 3, 5];
/** Zum Weg gehört in der Rechnung der eine Tick, bis das Bild steht. */
const away = (me, way) => pretendLag(me, way + 1);

// ------------------------------------------------------------------------------------------------------------ Monster
let calm = false;
/** Hier zählen nur die Künste: gewöhnliche Hiebe fallen weg. */
onDamage("Probe Verzug: nur Künste", 0, hit => {
  if (calm && hit.attacker && hit.target.typeId === "minecraft:player" && !dealing()) hit.cancel = true;
});
const log = [];
afterDamage("Probe Verzug", hit => void (calm && log.push({ to: hit.target.id, by: hit.attacker?.id })));

/** Kunst -> [Wesen, Abstand, so viele Ticks nach dem Ausholen fällt der Schlag, springen statt weggehen?] */
const CASES = {
  SLAM: ["zombie", 2, 0], BITE: ["spider", 1.9, 0], SWEEP: ["vindicator", 2, 2], BACKHAND: ["vindicator", 2, 1], SUNDER: ["vindicator", 2, 0], DISARM: ["zombie", 1.8, 0], TRIP: ["zombie", 2, 1, true],
};
probe("verzug_monster", async ({ ok, equal, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay(), lines = [];
  world.setTimeOfDay(18000);                                       // (am Tag verbrennen die Untoten)
  for (const z of [-4, 4]) dimension.fillBlocks(new BlockVolume({ x: at.x - 14, y: at.y, z: at.z + z }, { x: at.x + 14, y: at.y + 6, z: at.z + z }), "minecraft:glass");
  calm = true;
  await Promise.all(WAYS.map(async (way, i) => {
    const spot = { x: at.x - 6.5, y: at.y, z: at.z - 8.5 + i * 8.5 }, { me, act } = await player({ name: `Verzug${way}`, at: spot }), life = me.getComponent("minecraft:health");
    away(me, way);
    equal(late(me), way, "so lange wartet ein Treffer auf ihn");
    me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
    let seen = [];
    /** `when`: so viele Ticks nach dem Schlag, wie er ihn auf seinem Bild sieht, bringt er sich in Sicherheit (vorher: negativ). Wird er getroffen? */
    const round = async (name, when) => {
      const [short, far, after, jump] = CASES[name];
      for (const e of me.getEffects()) if (!e.typeId.endsWith("health_boost")) me.removeEffect(e.typeId);
      life.resetToMaxValue();
      me.clearVelocity();
      me.teleport(spot, { rotation: { x: 0, y: -90 } });
      const mob = dimension.spawnEntity(`minecraft:${short}`, { x: spot.x + far, y: spot.y, z: spot.z }), { id } = mob;
      await wait(8);
      const fight = fightOf(mob);
      fight.setStyle({ temper: "UNGESTUEM", move: null, tempo: 1 });
      mob.teleport({ x: spot.x + far, y: spot.y, z: spot.z }, { rotation: { x: 0, y: 90 } });
      fight.start(ARTS[name], me);
      const strike = fight.windup + 1 + after;                      // in diesem Tick fiele der Schlag in Java, und da sieht man ihn auch
      seen = [];
      for (let n = 1; n < strike + way + 8 && mob.isValid && fight.phase !== "idle"; n++) {
        await wait(1);
        // (bleibt der Treffer aus, sagt die rote Zeile, was um den Schlag herum war: Abschnitt, Kunst, Abstand)
        if (Math.abs(n - strike - way) <= 1) seen.push(`${fight.phase} ${fight.art?.name ?? "–"} ${mob.isValid ? Math.hypot(mob.location.x - me.location.x, mob.location.z - me.location.z).toFixed(1) : "fort"}`);
        if (n !== strike + when + way) continue;
        if (jump) act("jump");
        else me.teleport({ x: spot.x - 7, y: spot.y, z: spot.z });
      }
      const hits = log.filter(hit => hit.to === me.id && hit.by === id).length;
      if (mob.isValid) mob.remove();
      await wait(3);
      return hits;
    };
    for (const name of Object.keys(CASES)) {
      const early = await round(name, CASES[name][3] ? -4 : -2), tooLate = await round(name, 3);
      lines.push(`${name} Weg ${way}: rechtzeitig ${early}, zu spät ${tooLate}`);
      equal(early, 0, `${name}, Weg ${way}: wer auf seinem Bild rechtzeitig ${CASES[name][3] ? "sprang" : "fort war"}, wurde getroffen`);
      ok(tooLate > 0, `${name}, Weg ${way}: wer zu spät war, kam davon (${seen.join(", ")})`);
    }
    // Was ohne Ausholen beginnt, wartet nicht: Der Moorschlurfer packt gleich zu
    me.clearVelocity();
    me.teleport(spot, { rotation: { x: 0, y: -90 } });
    const mud = dimension.spawnEntity("kingdomsatwar:mire_shambler", { x: spot.x + 2, y: spot.y, z: spot.z });
    await wait(8);
    const mire = fightOf(mud);
    mire.setStyle({ temper: null, move: null, tempo: 1 });
    mire.start(mire.beast.arts.grasp, me);
    await wait(2);
    equal([mire.late, mire.art?.name, mire.phase], [0, "grasp", "act"], `Griff des Moorschlurfers, Weg ${way}: Aufschub, Kunst, Abschnitt nach zwei Ticks`);
    mud.remove();
  }));
  calm = false;
  world.setTimeOfDay(time);
  console.warn(`[KAW] VERZUG ${lines.sort().join(" | ")}`);
}, { seconds: 120 });

// ------------------------------------------------------------------------------------------------------------ Schmieden: Es lernt, wie weit er weg ist
probe("verzug_schmieden", async ({ ok, player, at, wait }) => {
  const scores = await Promise.all([...WAYS, 9].map(async (way, i) => {
    const { me } = await player({ name: `Schmied${way}`, at: { x: at.x - 6.5 + i * 4, y: at.y, z: at.z + 0.5 } }), sums = [];
    pretendLag(me);                                                // noch weiß es niemand
    for (let n = 0; n < 2; n++) {
      let hits;
      play(me, rhythm({ id: "minecraft:iron_sword" }), { at: me.location }).then(result => (hits = result ?? []));
      await bot(me, wait, { lag: way + 1 });
      for (let k = 0; k < 10 && !hits; k++) await wait(1);
      sums.push(hits?.reduce((a, b) => a + b, 0) ?? -1);
    }
    ok(Math.abs(lagOf(me) - way - 1) < 1.6, `Weg ${way}: gelernt sind ${lagOf(me).toFixed(1)} Ticks`);
    ok(sums[1] >= 7, `Weg ${way}: beim zweiten Mal ${sums[1]} von 10 Punkten`);
    return `Weg ${way}: ${sums.join(", dann ")} von 10, gelernt ${lagOf(me).toFixed(1)}`;
  }));
  console.warn(`[KAW] VERZUG Schmieden ${scores.join(" | ")}`);
}, { seconds: 90 });

// Wer erst zusieht und dann zuschlägt: Nach drei Läufen setzt der Server den Zeiger am Rand neu an. Kam der Schlag kurz danach an, galt er als daneben, obwohl der Zeiger auf seinem Bild genau im
// Ziel stand (über einen Realm jeder fünfte), und die Schätzung des Wegs geriet dabei ins Rutschen (behoben für 1.0.16).
probe("verzug_geduldig", async ({ ok, player, at, wait }) => {
  const lines = await Promise.all([...WAYS, 9].map(async (way, i) => {
    const { me } = await player({ name: `Geduld${way}`, at: { x: at.x - 6.5 + i * 4, y: at.y, z: at.z + 0.5 } }), points = [];
    away(me, way);
    for (let n = 0; n < 3; n++) {
      let hits;
      play(me, rhythm({ id: "minecraft:iron_sword" }), { at: me.location }).then(result => (hits = result ?? []));
      await bot(me, wait, { lag: way + 1, pass: 3 });
      for (let k = 0; k < 10 && !hits; k++) await wait(1);
      points.push(hits?.reduce((a, b) => a + b, 0) ?? -1);
    }
    ok(points.every(n => n >= 8), `Weg ${way}: beim dritten Durchgang zugeschlagen, ${points.join(", ")} von je 10 Punkten`);
    // dasselbe mit dem Messer am Schneidebrett
    let cut;
    play(me, chop(), { at: me.location }).then(result => (cut = result ?? -1));
    await bot(me, wait, { lag: way + 1, pass: 3 });
    for (let k = 0; k < 10 && cut === undefined; k++) await wait(1);
    ok(cut >= 80, `Weg ${way}: beim dritten Durchgang geschnitten, ${cut} von 100 Punkten`);
    ok(Math.abs(lagOf(me) - way - 1) < 1.6, `Weg ${way}: gelernt sind ${lagOf(me).toFixed(1)} Ticks`);
    return `Weg ${way}: ${points.join(", ")} von 10, geschnitten ${cut} von 100, gelernt ${lagOf(me).toFixed(1)}`;
  }));
  console.warn(`[KAW] VERZUG Geduldig ${lines.join(" | ")}`);
}, { seconds: 120 });

// ------------------------------------------------------------------------------------------------------------ Angeln: gleich viele Fänge, gleich, wie weit er weg ist
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
/** Fester Zufall: jedes Mal dieselben Fische. */
const dice = seed => () => {
  seed = (seed + 0x6D2B79F5) | 0;
  let n = Math.imul(seed ^ (seed >>> 15), 1 | seed);
  n = (n + Math.imul(n ^ (n >>> 7), 61 | n)) ^ n;
  return ((n ^ (n >>> 14)) >>> 0) / 4294967296;
};
/** Ein mittlerer Angler: Er sieht sein Bild, braucht fünf Ticks für die Hand, verschätzt sich um ein Zehntel der Säule und bleibt kurz bei dem, was er tut. `way`: sein Weg hin und zurück
 *  (Ticks); ohne: wie in Java, alles auf seinem eigenen Gerät. */
const REACT = 5, AHEAD = 7;
function lands(fish, way, seed) {
  const lag = way === undefined ? 0 : way + 1, early = clamp(Math.round(lag / 2), 0, 3), shift = clamp(Math.round(lag) - early, 0, 8), once = lag / 2;
  const fight = new Fight(fish, 0, false, dice(seed), manners("picture", Math.max(1, lag))), noise = dice(seed ^ 0x55aa), seen = [], keys = [], line = {};
  const shown = (name, t) => line[name].from + (line[name].to - line[name].from) * Math.min(1, (t - line[name].at) / AHEAD);
  let last = false, choice = false, until = 0, sent = -9;
  for (let t = 0; t < 2400 && !fight.result; t++) {
    const now = !!keys[Math.min(t - 1, Math.floor(t - once))], news = now !== last;
    fight.tick({ held: now, presses: now && news ? [0] : [], changes: news ? [{ ago: 0, held: now }] : [] }, shift);
    last = now;
    if (way === undefined) seen.push([fight.fish, fight.zone]);
    else {
      if (news || t - sent >= 4) {
        const [at, to] = fight.ahead(now, early, AHEAD);
        for (const name of ["fish", "zone"]) line[name] = { from: line[name] ? shown(name, t) : at[name], to: to[name], at: t };
        sent = t;
      }
      seen.push([shown("fish", t), shown("zone", t)]);
    }
    const i = Math.max(0, Math.floor(t - once) - REACT), [swims, zone] = seen[i], [swam, before] = seen[Math.max(0, i - 3)];
    if (t >= until) {
      const wrong = (noise() + noise() + noise() - 1.5) * 0.115, half = fight.size / 2;
      const next = zone + half + (zone - before) / 0.15 * 0.27 + wrong < clamp(swims + (swims - swam) / 0.15 * 0.15, half, 1 - half);
      if (next !== choice) until = t + 2;
      choice = next;
    }
    keys[t] = choice;
  }
  return fight.result === 1;
}
probe("verzug_angeln", async ({ ok, wait }) => {
  const lines = [], MANY = 40;
  for (const [name, fish] of Object.entries({ mittel: { difficulty: 0.6, rarity: 2, behavior: "floater" }, selten: { difficulty: 0.8, rarity: 3, behavior: "mixed" }, legendär: { difficulty: 0.95, rarity: 4, behavior: "darter" } })) {
    const caught = [];
    for (const way of [undefined, ...WAYS, 8]) {
      let n = 0;
      for (let i = 0; i < MANY; i++) {
        if (lands(fish, way, i * 7919 + 1)) n++;
        if (i % 2 === 1) await wait(1);
      }
      caught.push(n);
    }
    lines.push(`${name}: Java ${caught[0]}, sonst ${caught.slice(1).join("/")} von ${MANY}`);
    for (const [i, n] of caught.slice(1).entries()) ok(n >= caught[0] - MANY * 0.2, `${name}, Weg ${[...WAYS, 8][i]}: ${n} Fänge, in Java ${caught[0]}`);
  }
  console.warn(`[KAW] VERZUG Angeln (Weg ${[...WAYS, 8].join("/")}) ${lines.join(" | ")}`);
}, { seconds: 90 });

// ------------------------------------------------------------------------------------------------------------ Pendelbeil: Es trifft, wo man es sieht
probe("verzug_pendel", async ({ equal }) => {
  const own = { at: { x: 0, y: 125, z: 0 }, axis: "x", reach: 4.55, start: 1000 }, lines = [];
  const bites = ({ along, across, high }) => along <= 1.25 && across <= 0.55 && high <= 0.35 && high + 1.8 >= -0.45;
  for (const way of WAYS) {
    const me = { typeId: "minecraft:player", id: `Gänger${way}`, location: undefined };
    away(me, way);
    let wrong = 0, passes = 0;
    // Er geht quer durch die Ebene der Klinge, zu jedem Augenblick ihres Schwungs einmal
    for (let begin = 0; begin < PERIOD; begin++) {
      let sees = false, struck = false;
      for (let n = 0; n <= 60; n++) {
        const now = 1000 + begin + n, z = own.at.z + 0.5 + (n - 20) * 0.216, here = { x: 0.5, y: 120, z };
        // auf seinem Bild: die Klinge von vor `way` Ticks, er selbst dort, wo der Server ihn jetzt sieht
        const blade = bladeAt(own, now - way);
        sees ||= bites({ along: Math.abs(here.x - blade.x), across: Math.abs(here.z - blade.z), high: here.y - blade.y });
        me.location = here;
        struck ||= bites(apart(own, me, now));
      }
      passes++;
      if (sees !== struck) wrong++;
    }
    pretendLag(me);
    lines.push(`Weg ${way}: ${wrong} von ${passes} anders als gesehen`);
    equal(wrong, 0, `Weg ${way}: so oft geschah etwas anderes, als er sah`);
  }
  console.warn(`[KAW] VERZUG Pendelbeil ${lines.join(" | ")}`);
}, { seconds: 20 });

// ------------------------------------------------------------------------------------------------------------ Tjost: Es zählt, wohin er zielte
probe("verzug_tjost", async ({ equal, ok }) => {
  const lines = [];
  for (const way of WAYS) {
    const me = { typeId: "minecraft:player", id: `Ritter${way}` };
    away(me, way);
    // Beide reiten aufeinander zu; er hält genau auf den Helm, den er sieht (drei Ticks gleitet ein Wesen auf dem Bild nach, dazu kommt sein Weg)
    const foe = n => ({ x: 12 - 0.45 * n, z: 0 }), trail = [];
    let good = 0;
    for (let n = 0; n < 60; n++) {
      trail.unshift(foe(n));
      const eye = { x: -12 + 0.4 * n, z: 3.2 }, goal = foe(n - way - 3), long = Math.hypot(goal.x - eye.x, goal.z - eye.z), look = { x: (goal.x - eye.x) / long, z: (goal.z - eye.z) / long };
      if (sighted(trail, me).some(head => {
        const reach = (head.x - eye.x) * look.x + (head.z - eye.z) * look.z;
        return reach >= 2.5 && reach <= 5.5 && Math.hypot(eye.x + look.x * reach - head.x, eye.z + look.z * reach - head.z) <= 0.42;
      })) good++;
    }
    lines.push(`Weg ${way}: ${good} Ticks`);
    ok(good >= 3, `Weg ${way}: Wer auf den Helm zielt, den er sieht, trifft nur in ${good} Ticks`);
    equal(sighted(Array.from({ length: 13 }, (_, i) => i), me), Array.from({ length: 5 }, (_, i) => i + way), `Weg ${way}: welche Stellen gelten`);
    pretendLag(me);
  }
  console.warn(`[KAW] VERZUG Tjost: So lange zählt der Stoß auf den Helm – ${lines.join(" | ")}`);
}, { seconds: 20 });
