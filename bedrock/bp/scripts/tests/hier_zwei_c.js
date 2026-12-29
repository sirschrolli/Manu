// Die beiden Bosse ohne Bossgerüst, zu zweit, und niemand sonst hält die Gegend geladen (wie tests/lib/hier.js): die Wilde Jagd, die mit dem Sturm kommt und mit ihm vergeht, und der
// Herrscher eines Reichs, der bleibt, bis er fällt.
import { withArea } from "../boss/core/index.js";
import { on } from "../core/bus.js";
import { storm } from "../events/hunt/hunt.js";
import { allHunts, startHunt } from "../events/hunt/index.js";
import { fighterOf, share, setShare } from "../war/fighter.js";
import { greatRealms } from "../war/realm/realms.js";
import { muster } from "../war/realm/warriors.js";
import { stage, steel } from "./lib/boss.js";
import { AWAY, Y } from "./lib/hier.js";
import { topple } from "./lib/herrscher.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", won = [];
on("enemy_killed", ({ player, id }) => won.push(`${player?.name} ${id.replace(OWN, "")}`));

/** Zwei auf freiem Feld, das nur sie geladen halten: { pair, leave: beide sind fort, bis es entladen ist, back: beide kommen wieder } */
async function duo({ ok, player, dimension, wait }, name, x, size) {
  const at = { x: x + 0.5, y: Y, z: -3599.5 }, pair = [(await player({ name: `${name}_a` })).me, (await player({ name: `${name}_b` })).me], bodies = pair.map(steel);
  const step = () => pair.forEach((me, i) => me.teleport({ x: at.x + 6 - 12 * i, y: Y, z: at.z })), heal = () => bodies.forEach(body => body.heal());
  const ground = await stage(dimension, { x, y: Y, z: -3600, size });
  const there = () => {
    try {
      return !!dimension.getBlock(at);
    } catch {
      return false;
    }
  };
  step();
  heal();
  await wait(40);
  ground.drop();
  await wait(40);
  ok(there(), `${name}: Sie halten das Land nicht`);
  return {
    at, pair, heal,
    async leave() {
      pair.forEach(me => me.teleport(AWAY));
      for (let i = 0; i < 240 && there(); i++) await wait(5);
      ok(!there(), `${name}: Das Land bleibt geladen`);
      await wait(60);
    },
    back: () => withArea(dimension, at, 24, async () => {
      step();
      await wait(20);
      heal();
    }),
    async clean() {
      pair.forEach(me => me.teleport(AWAY));
      (await stage(dimension, { x, y: Y, z: -3600, size, floor: "minecraft:air" })).clean();
    },
  };
}

probe("hier_zwei_jagd", async t => {
  const { ok, equal, dimension, wait } = t, { at, pair, heal, leave, back, clean } = await duo(t, "jagd", 7300, 44);
  const ghosts = () => ["wild_huntsman", "ghost_rider", "ghost_hound"].flatMap(name => dimension.getEntities({ type: OWN + name }));
  const goods = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 90 }).length;
  storm.forced = true;
  try {
    for (const dies of [false, true]) {
      const hunt = startHunt(pair[0]);
      if (!ok(hunt, "keine Jagd")) return;
      for (let i = 0; i < 60 && hunt.phase === "ride"; i++) await wait(4);
      equal([hunt.phase, allHunts().length], ["hunt", 1], "sie wittert einen von beiden");
      await wait(30);
      heal();
      if (dies) {
        // (er fällt über dem Platz. Seine Beute wirft das Spiel selbst aus, wie bei jedem Monster: `goods` sagt, wann)
        hunt.lord.entity.teleport({ x: at.x, y: Y + 4, z: at.z });
        await wait(2);
        hunt.lord.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: pair[0] });
        const seen = [];
        for (const ticks of [1, 4, 10, 15]) await wait(ticks), seen.push(goods());
        console.warn(`[KAW] Jäger gefallen: Beute nach 1, 5, 15 und 30 Ticks: ${seen}`);
      }
      await leave();
      await back();
      let most = 0;
      for (let i = 0; i < 40; i++) await wait(5), (most = Math.max(most, i > 10 ? ghosts().length : 0));
      equal([most, allHunts().length], [0, 0], `${dies ? "Der Jäger fällt, und beide sind fort" : "Beide sind mitten in der Jagd fort"}: Danach ist niemand mehr da`);
    }
    equal(won.filter(line => line.includes("wild_huntsman")), ["jagd_a wild_huntsman"], "ein Sieg");
    ok(goods() > 0, "seine Beute fehlt");
  } finally {
    storm.forced = undefined;
    for (const e of ghosts()) e.remove();
    await clean();
  }
}, { seconds: 200 });

probe("hier_zwei_herrscher", async t => {
  const { ok, equal, dimension, wait } = t, { at, pair, heal, leave, back, clean } = await duo(t, "reich", 7300, 34), ID = `${OWN}realm_lord`;
  const lords = () => dimension.getEntities({ type: ID });
  try {
    const lord = muster(dimension, "lord", greatRealms()[0], { x: at.x, y: Y, z: at.z + 6 }, {}, 180), { id } = lord.entity;
    for (const me of pair) lord.entity.applyDamage(5, { cause: "entityAttack", damagingEntity: me }), await wait(12);
    setShare(lord, 0.7);
    for (let i = 0; i < 10; i++) await wait(4), heal();
    const left = share(lord);
    await leave();
    equal(lords().length, 0, "er ist nicht entladen");
    await back();
    let most = 0;
    for (let i = 0; i < 60; i++) await wait(2), (most = Math.max(most, lords().length)), i % 5 || heal();
    const again = lords()[0], f = again && fighterOf(again);
    equal([most, again?.id === id, f?.w.m?.length], [1, true, 2], "Sie kommen mitten im Kampf wieder (Herrscher, derselbe, Mitstreiter)");
    if (!ok(f, "er führt keinen Krieger mehr")) return;
    ok(Math.abs(share(f) - left) < 0.2, `sein Leben stimmt nicht mehr (${left.toFixed(2)} -> ${share(f).toFixed(2)})`);
    const fate = await topple(f, pair[0], wait, undefined);
    await leave();
    await back();
    most = 0;
    for (let i = 0; i < 60; i++) await wait(2), (most = Math.max(most, lords().length));
    equal([fate, most, fighterOf(lords()[0])?.brain?.fate(), won.filter(line => line.includes("realm_lord")).sort()], [1, 1, 1, ["reich_a realm_lord", "reich_b realm_lord"]],
      "Er kniet, beide waren gleich fort, und er kniet noch immer (Herrscher, Siege)");
  } finally {
    for (const e of lords()) e.remove();
    await clean();
  }
}, { seconds: 150 });
