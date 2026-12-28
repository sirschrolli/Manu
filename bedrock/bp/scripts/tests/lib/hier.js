// Zu zweit gegen einen Boss, der dort kämpft, wo er wohnt (Nest, Schrein, Siegel, Hort ohne Kampfwelt, Mini-Boss). Nur die beiden halten das Land geladen, wie im Spiel: Nach dem Aufbau
// gibt die Probe es frei. Geprüft wird, was dabei doppelt sein, übrig bleiben oder fehlen könnte:
//   1. Beide wecken ihn im selben Tick: ein Boss.
//   2. Mitten im Kampf sind beide weit fort, das Land wird entladen, sie kommen wieder: Es ist derselbe, mit dem Leben, das ihm blieb, und er kämpft weiter (so auch in Java).
//   3. Er fällt, und beide sind im nächsten Augenblick fort: Er bleibt fort, sein Platz weiß es, und jeder hat seinen Sieg und seine Beute.
// (Nutzer, 27.12.2026: „… und die Bosse respawnen unendlich.“ Horte mit Kampfwelt: zu_zweit.js.)
import { BlockPermutation, EquipmentSlot, ItemStack } from "@minecraft/server";
import { allBosses, clearItem, victories, withArea } from "../../boss/core/index.js";
import { lairFound } from "../../boss/lairs.js";
import { phaseOf, setPhase, touch } from "../../boss/welten/lairs.js";
import { shelves, write } from "../../core/store.js";
import { reach, seal } from "../../story/state.js";
import { stage, steel } from "./boss.js";

const OWN = "kingdomsatwar:";
/** So hoch liegt der Boden dieser Plätze. */
export const Y = 150;
/** Dorthin gehen sie: auf die Platte aller Proben, die immer geladen ist. */
export const AWAY = { x: 0.5, y: 120, z: 0.5 };
const PHASE = { awake: 1, defeated: 2, fallen: 2, silenced: 2, conquered: 2 };

/** Ein Nest: Geweckt wird, wer fünf Blöcke neben seinen Schlafplatz tritt; die Geschichte sagt, wer das darf. (`build` legt einen Platz an, `look` findet ihn wieder.) */
const nest = (element, step, more) => ({ boss: `${element}_dragon_boss`, step, ...more,
  build(ctx) {
    for (const me of ctx.pair) reach(me, "found_circle");
    const place = this.look(ctx);
    if (element === "shadow") seal.data.broken = true;
    place.put(0);
    return place;
  },
  look({ dimension, x, z }) {
    const lair = lairFound(dimension, { x, y: Y - 7, z }, element, { x, y: Y, z }), { broken } = seal.data;
    // (danach gilt es als besiegt: So warnt und weckt es in den nächsten Proben niemanden)
    return { lair: { nest: `${dimension.id}|${x},${Y - 7},${z}`, element }, state: () => lair.phase, put: phase => Object.assign(lair, { phase, until: 0, missing: 0 }), clear: () => ((lair.phase = 2), (seal.data.broken = broken)) };
  } });
/** Ein Platz, der seinen Zustand selbst zeigt. */
const block = (name, boss, step, { up = 0, states = {}, ...more } = {}) => ({ boss, step, ...more,
  build(ctx) {
    const { dimension, x, z } = ctx, spot = { x, y: Y + up, z };
    more.ground?.(dimension, spot);
    dimension.setBlockPermutation(spot, BlockPermutation.resolve(OWN + name, states));
    return this.look(ctx);
  },
  look({ dimension, x, z }) {
    const spot = { x, y: Y + up, z }, core = () => dimension.getBlock(spot);
    return {
      core, lair: `${dimension.id}|${spot.x},${spot.y},${spot.z}`, clear: () => core()?.setType("minecraft:air"),
      put: phase => (typeof phase === "string" ? core().setPermutation(core().permutation.withState("kaw:phase", phase)) : setPhase(core(), phase)),
      state() {
        if (core()?.typeId !== OWN + name) return core() && "fort";
        const phase = core().permutation.getState("kaw:phase");
        return phase === undefined ? phaseOf(core()) : PHASE[phase] ?? 0;
      },
    };
  } });
const SOUTH = { "minecraft:cardinal_direction": "south" };
/** Der Block braucht festen Grund um sich, und er liegt unter dem Boden. */
const bed = (dimension, { x, y, z }) => {
  for (const dy of [-1, 0, 1]) for (const [a, b] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) dimension.getBlock({ x: x + a, y: y + dy, z: z + b })?.setType("minecraft:stone");
};
export const PLACES = {
  feuer: nest("fire", 6), eis: nest("ice", 6), blitz: nest("lightning", 6), natur: nest("nature", 6), erde: nest("earth", 7), schatten: nest("shadow", 9),
  wasser: nest("water", 17, { water: { radius: 14, depth: 13 } }),
  stein: block("keeper_stone", "stone_keeper", 5), kessel: block("witch_cauldron", "sea_witch", 5), glocke: block("soul_bell", "soul_shepherd", 5, { up: 5 }),
  gelege: block("weaver_nest", "star_weaver", 5), uhr: block("clock_heart", "hour_warden", 5, { up: -1 }), banner: block("raven_banner", "robber_knight", 5, { states: SOUTH }),
  flamme: block("flame_altar", "ignara", 5, { states: SOUTH }), leere: block("void_throne", "phasmor", 5, { states: SOUTH }), orgel: block("organ_desk", "sordin", 5, { states: SOUTH }),
  schlange: block("serpent_altar", "quetzara", 5, { states: SOUTH }),
  // die Käfige zahlen gerade aus: Das Siegel ist bereit
  siegel: block("arena_seal", "ventor", 6, { up: -1, ground(dimension, { x, y, z }) {
    for (const [a, b] of [[16, 0], [0, 16], [-16, 0]]) dimension.setBlockPermutation({ x: x + a, y: y + 1, z: z + b }, BlockPermutation.resolve("minecraft:trial_spawner", { trial_spawner_state: 3 }));
  } }),
  atoll: block("atoll_core", "reef_colossus", 6, { up: -3, ground: bed }),
  // (die Mitte des Schlunds liegt zweiundsiebzig Blöcke über dem Kern, auf dem Wasser; sie stehen auf Flößen)
  schlund: block("kraken_core", "kraken", 13, { up: -73, water: { radius: 30, depth: 4 }, ground(dimension, { x, y, z }) {
    for (const far of [13, -13]) for (const a of [-1, 0, 1]) for (const b of [-1, 0, 1]) dimension.getBlock({ x: x + far + a, y: y + 71, z: z + b }).setType("minecraft:oak_planks");
  }, dy: -1 }),
  // (der Kokon reißt auf, sobald sie erwacht, und hängt danach wieder da)
  kokon: block("moth_cocoon", "moth_queen", 4, { awake: "fort", after: 0, wake(pair, { core }) {
    const at = core();
    for (const me of pair) me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Mainhand, new ItemStack(`${OWN}fae_dust`, 1));
    for (const me of pair) touch(at, me);
  } }),
  // ein Mini-Boss, den ein Bauwerk aufstellt (world/places.js, `populate`); Sieg und Beute hat allein, wer zuletzt traf
  kerker: { boss: "gorrak", step: 5, solo: true, awake: null, after: null, build({ dimension, at }) {
    dimension.spawnEntity(`${OWN}gorrak`, at, { initialPersistence: true }).setDynamicProperty("kaw:place", "probe");
    return { state: () => null, clear() {} };
  } },
};

/** Alle drei Fragen an einem Platz. `die`: Sie gehen nicht, sie sterben mitten im Kampf. */
export async function pairHere(t, name, { x, z = -3600, size = 36, die = false }) {
  const spec = PLACES[name], { player, dimension, wait } = t, ID = OWN + spec.boss, at = { x: x + 0.5, y: Y, z: z + 0.5 };
  const both = [await player({ name: `${name}_a` }), await player({ name: `${name}_b` })], pair = both.map(p => p.me), own = () => allBosses().filter(b => b.id === ID);
  const edge = () => pair.forEach((me, i) => me.teleport({ x: at.x + 31, y: Y, z: at.z + 2 * i - 1 }));
  edge();
  let ground = await stage(dimension, { x, y: Y, z, size, water: spec.water });
  edge();
  pair.forEach(me => steel(me).heal());
  const place = spec.build({ dimension, x, z, at, pair });
  await wait(80);
  ground.drop();                                             // ab hier halten nur noch die beiden das Land geladen
  try {
    await askPair(t, name, { ...spec, die }, { dimension, at, both, own, place, step: () => pair.forEach((me, i) => me.teleport({ x: at.x + (i ? -spec.step : spec.step), y: Y + (spec.dy ?? 0), z: at.z })) });
  } finally {
    pair.forEach(me => me.teleport(AWAY));
    ground = await stage(dimension, { x, y: Y, z, size, floor: "minecraft:air", water: spec.water });
    await wait(20);
    for (const boss of own()) boss.leave();
    place.clear();
    ground.clean();
  }
}
/** Die drei Fragen selbst: Das Land um `at` halten nur noch die beiden (`both`), `step()` stellt sie vor ihn, `own()` nennt, wer zu diesem Platz gehört, `place.state()` seinen Zustand. */
export async function askPair(t, name, spec, { dimension, at, both, own, place, step }) {
  const { ok, equal, wait } = t, pair = both.map(p => p.me), bodies = pair.map(steel), say = text => console.warn(`[KAW] ${name} zu zweit: ${text}`);
  const away = () => pair.forEach(me => me.teleport(AWAY, { dimension: t.dimension }));
  const there = () => {
    try {
      return !!dimension.getBlock(at);
    } catch {
      return false;
    }
  };
  await wait(40);
  if (!ok(there(), `${name}: Sie halten das Land nicht`)) return;

  /** Sieht zu: { most: so viele, die nicht im Sterben liegen, zugleich, first: nach so vielen Ticks war der erste da, way: seine Zustände } */
  const observe = async (ticks, enough = () => false) => {
    const way = [];
    let most = 0, first;
    for (let k = 0; k < ticks && !enough(k); k++) {
      await wait(1);
      const list = own(), now = list.map(b => b.state).join("+") || "keiner";
      most = Math.max(most, list.filter(b => b.state !== "dying").length);
      if (list.length) first ??= k;
      if (way.at(-1)?.split(":")[1] !== now) way.push(`${k}:${now}`);
      if (k % 10 === 0) bodies.forEach(body => body.heal());
    }
    return { most, first, way: way.join(" ") };
  };
  /** Beide sind fort, bis das Land entladen ist. */
  const leave = async (how = away) => {
    const life = own()[0]?.share;
    how();
    let ticks = 0;
    for (; ticks < 1200 && there(); ticks += 5) await wait(5);
    say(`fort bei ${life === undefined ? "–" : Math.round(life * 100)} % – das Land war nach ${ticks} Ticks entladen`);
    ok(!there(), `${name}: Das Land bleibt geladen`);
    await wait(60);
  };
  /** Sie kommen zurück: Ein Probenspieler hält nur Land, das schon geladen ist, wenn er kommt. */
  const back = () => withArea(dimension, at, 24, async () => {
    step();
    await wait(20);
  });
  const killed = async () => {
    for (const me of pair) me.setSpawnPoint({ ...AWAY, dimension: t.dimension });
    pair.forEach(me => me.kill());
    await wait(10);
    for (const { act } of both) await act("respawn");
    await wait(10);
    away();
    bodies.splice(0, 2, ...pair.map(steel));                 // (der Tod nahm ihnen die Zähigkeit)
    bodies.forEach(body => body.heal());
  };

  const { awake = 1, after = 2 } = spec;
  step();
  spec.wake?.(pair, place);
  const one = await observe(160);
  say(`geweckt: ${one.way}`);
  equal([one.most, place.state()], [1, awake], `${name}: Beide wecken ihn im selben Tick (Bosse, Zustand)`);
  const boss = own()[0];
  if (!ok(boss, `${name}: kein Boss`)) return;
  await observe(400, () => boss.fighting);
  ok(boss.fighting, `${name}: kämpft nicht (${boss.state})`);
  const { entityId, id: ID } = boss;
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.7);
  await observe(10);

  await leave(spec.die ? () => void killed() : undefined);
  equal(own().length, 0, `${name}: Er ist nicht entladen`);
  await back();
  const two = await observe(500, k => k > 200 && own()[0]?.fighting), again = own()[0];
  say(`zurück: ${two.way}, ${again ? `${Math.round(again.share * 100)} %` : ""}`);
  equal([two.most, again?.entity.id === entityId, place.state()], [1, true, awake], `${name}: Sie kommen mitten im Kampf wieder (Bosse, derselbe, Zustand)`);
  if (!ok(again?.fighting, `${name}: kämpft danach nicht weiter (${again?.state})`)) return;
  ok(again.share > 0.65 && again.share < 1, `${name}: Sein Leben stimmt nicht mehr (${again.share.toFixed(2)})`);

  const wins = pair.map(me => victories(me, ID)), bags = pair.map(me => me.getComponent("minecraft:inventory").container);
  bags.forEach(bag => bag.clearAll());
  pair.forEach(me => again.join(me, true));
  Object.assign(again, { phase: 4, lastStand: true });
  // (Karkinos ist im Sand vergraben unverwundbar: dann eben, sobald er wieder auftaucht)
  for (let k = 0; k < 300 && again.valid && again.state !== "dying"; k++) {
    again.health.setCurrentValue(1);
    again.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: pair[0] });
    await wait(1);
  }
  ok(!again.valid || again.state === "dying", `${name}: fällt nicht (${again.state})`);
  await leave();
  await back();
  const three = await observe(500);
  say(`nach dem Sieg: ${three.way}`);
  equal([three.most, own().length, place.state()], [0, 0, after], `${name}: Er ist gefallen, und beide waren gleich fort (Bosse, übrig, Zustand; am Platz: ${place.core?.()?.typeId})`);
  equal(pair.map((me, i) => victories(me, ID) - wins[i]), [1, spec.solo ? 0 : 1], `${name}: Siege`);
  const goods = dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 90 }).length, carried = bags.map(bag => bag.size - bag.emptySlotsCount);
  say(`Beute: ${goods} Stapel am Boden, ${carried} im Gepäck`);
  ok(goods + carried[0] > 0 && (spec.solo || carried[1] > 0), `${name}: Es fehlt Beute (${goods} am Boden, ${carried} im Gepäck)`);
}
/**
 * Einer kommt erst später aus dem Speicher als sein Platz, so wie auf einem langsamen Realm oder wenn er weit daneben stand. `rest`: So zeigt der Platz, dass er ruht.
 */
export async function lateHere(t, name, { x, z = -3600, size = 34, rest = 0 }) {
  const spec = PLACES[name], { ok, equal, player, dimension, wait } = t, ID = OWN + spec.boss, at = { x: x + 0.5, y: Y, z: z + 0.5 }, far = { x: at.x + 30, y: Y, z: at.z };
  const { me } = await player({ name: `${name}_spaet` }), body = steel(me), ground = await stage(dimension, { x, y: Y, z, size, water: spec.water });
  me.teleport(far);
  body.heal();
  const place = spec.build({ dimension, x, z, at, pair: [me] }), own = () => allBosses().filter(b => b.id === ID);
  /** So kommt er aus dem Speicher: Er trägt schon alles bei sich, bevor das Gerüst ihn sieht. */
  const come = (state = "fight", more = {}) => {
    const entity = dimension.spawnEntity(ID, { x: at.x + 8, y: Y, z: at.z });
    write(entity, "kaw:boss", { state, ticks: 0, mode: "ground", phase: 1, last: false, home: at, lair: place.lair, tough: 1, hard: 1, members: [], ...more });
    return entity;
  };
  const until = async (ticks, done) => {
    for (let i = 0; i < ticks && !done(); i += 5) await wait(5), body.heal();
  };
  try {
    await wait(140);                                         // (am Schrein steht inzwischen schon der nächste und schläft: Wer noch kämpft, geht ihm vor)
    const first = come();
    await wait(60);
    equal([first.isValid, own().length, place.state()], [true, 1, 1], `${name}: Sein Platz ruht schon wieder – er ist der eine`);
    me.teleport({ x: at.x + spec.step, y: Y + (spec.dy ?? 0), z: at.z });
    let most = 0;
    for (let i = 0; i < 60; i++) await wait(2), (most = Math.max(most, own().length)), i % 5 || body.heal();
    equal([most, own()[0]?.entity.id === first.id], [1, true], `${name}: Jemand tritt heran, und es bleibt der eine`);
    const second = come();
    await wait(40);
    equal([first.isValid, second.isValid, own().length], [true, false, 1], `${name}: Während er kämpft, kommt noch einer`);
    const boss = own()[0], wins = victories(me, ID);
    boss.join(me, true);
    Object.assign(boss, { phase: 4, lastStand: true });
    boss.health.setCurrentValue(1);
    boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
    await until(400, () => !own().length);
    await wait(10);
    equal([own().length, place.state(), victories(me, ID) - wins], [0, 2, 1], `${name}: besiegt`);
    me.teleport(far);
    const third = come();
    await wait(50);
    equal([third.isValid, own().length, place.state()], [false, 0, 2], `${name}: Danach kommt noch einer aus dem Speicher`);
    // (so liegt er in einer Welt, in der noch niemand Buch führte, wem der Platz gehört)
    delete shelves.books.find(one => one.key === "kaw:boss_platz").data[place.lair.nest ?? place.lair];
    const old = come();
    await wait(50);
    equal([old.isValid, own().length, place.state()], [false, 0, 2], `${name}: … und einer aus einer früheren Fassung`);

    // der Server hielt an, während er starb; inzwischen steht dort vielleicht schon der nächste
    place.put(rest);
    await wait(100);
    const dying = come("dying", { won: { by: me.id, as: "player", all: [me.id] } });
    await until(400, () => !dying.isValid);
    await wait(30);
    equal([dying.isValid, own().length, place.state(), victories(me, ID) - wins], [false, 0, 2, 2], `${name}: Er stirbt zu Ende, und sein Platz ist besiegt (Siege)`);
  } finally {
    me.teleport(AWAY);
    for (const boss of own()) boss.leave();
    place.clear();
    ground.clean();
  }
}
/** Mehrere Plätze zugleich, weit auseinander. */
export const together = (names, { x = 3000, ...more } = {}) => t => Promise.all(names.map(async (name, i) => {
  await t.wait(i * 10);
  return pairHere(t, name, { x: x + i * 350, ...more });
}));
