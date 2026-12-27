// Wer sein Tier in eine Kampfwelt ruft, verliert es nicht: Es kommt nach dem Kampf mit heim, ob gewonnen oder verloren, und auch, wenn es dort noch vom letzten Mal steht. Was niemandem
// gehört, räumt der Kampf wie bisher weg. (Gefunden am 27.12.: Bis 1.0.10 war ein gerufener Drache nach dem Kampf für immer fort.)
import { world } from "@minecraft/server";
import { bossIn, endArena, fightOf, startArena, summonBoss, withArea } from "../boss/core/index.js";
import { steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

probe("arena_gefaehrte", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE arena_gefaehrte übersprungen: Die Bühnen fehlen im Paket");
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), body = steel(me), sphere = world.getDimension("kingdomsatwar:arcane_sphere");
  const begin = lair => startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: lair }, players: [me], boss: (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true }) });
  const near = (dx = 2) => ({ x: me.location.x + dx, y: me.location.y + 0.2, z: me.location.z });
  /** Ein zahmer Wolf neben ihm. */
  const dog = where => {
    const wolf = where.spawnEntity("minecraft:wolf", near());
    wolf.getComponent("minecraft:tameable").tame(me);
    return wolf;
  };
  const home = e => e.isValid && e.dimension.id === dimension.id && Math.hypot(e.location.x - at.x, e.location.z - at.z) < 12;
  const until = async (done, ticks = 400) => {
    for (let k = 0; k < ticks && !done(); k += 5) await wait(5), body.heal();
    return done();
  };
  body.heal();
  for (const [won, text] of [[false, "verloren"], [true, "gewonnen"]]) {
    const fight = await begin(won ? 32 : 31);
    if (!ok(fight, `${text}: kein Kampf`)) return;
    await wait(30);
    const wolf = dog(sphere), cow = sphere.spawnEntity("minecraft:cow", near(-3));
    await wait(10);
    if (won) {
      const boss = bossIn(fight);
      await until(() => boss.fighting, 300);
      Object.assign(boss, { phase: 4, lastStand: true });
      boss.health.setCurrentValue(1);
      boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
    } else await endArena(fight, false);
    ok(await until(() => !fightOf(me) && me.dimension.id === dimension.id), `${text}: Er ist nicht daheim`);
    await wait(20);
    ok(home(wolf), `${text}: Sein Wolf ist nicht daheim (${wolf.isValid ? `${wolf.dimension.id} ${JSON.stringify(wolf.location)}` : "fort"})`);
    ok(!cow.isValid || cow.dimension.id === sphere.id, `${text}: Die fremde Kuh kam mit`);
    if (wolf.isValid) wolf.remove();
  }
  // Er steht noch vom letzten Mal dort (Kampf vorbei, aber die Heimkehr misslang, oder er lag im Speicher)
  const first = await begin(33), center = first && { ...first.center };
  if (!ok(first, "kein dritter Kampf")) return;
  await wait(20);
  await endArena(first, false);
  await until(() => me.dimension.id === dimension.id);
  let left;
  await withArea(sphere, center, 24, async () => {
    left = sphere.spawnEntity("minecraft:wolf", { x: center.x + 4.5, y: center.y + 1, z: center.z + 4.5 });
    left.getComponent("minecraft:tameable").tame(me);
    await wait(10);
  });
  const id = left.id, last = await begin(34);
  await wait(30);
  ok(last && world.getEntity(id)?.isValid, "der Wolf vom letzten Mal lebt noch");
  await endArena(last, false);
  await until(() => me.dimension.id === dimension.id);
  await wait(20);
  const back = world.getEntity(id);
  ok(back && home(back), `der Wolf vom letzten Mal ist nicht daheim (${back?.isValid ? `${back.dimension.id} ${JSON.stringify(back.location)}` : "fort"})`);
  if (back?.isValid) back.remove();
  equal(fightOf(me), undefined, "kein Kampf mehr");
}, { seconds: 150 });
