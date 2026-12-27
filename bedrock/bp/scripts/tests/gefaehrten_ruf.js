// „Zu mir rufen“, wo es einem Gefährten schlecht bekäme (Nachprüfung vom 27.12.2026):
//   – In einer Kampfwelt räumt das Ende des Kampfs alles fort, was kein Kämpfer ist. Bis 1.0.10 auch den ausgewachsenen Drachen, den sein Herr mittendrin zu sich gerufen hatte.
//   – In einem engen Stollen hat ein großer Drache keinen Platz: Er darf dort nicht in der Wand ersticken.
//   – Wer auf seinem Drachen sitzt, hat neben sich nur Luft: Der Wolf, den er ruft, darf nicht aus dem Himmel zu Tode stürzen.
//   – Wer schon auf ihm sitzt, dem gehorcht er danach noch.
import { BlockVolume, world } from "@minecraft/server";
import { endArena, inArena, startArena, summonBoss } from "../boss/core/index.js";
import { giveDragon } from "../companions/admin.js";
import { besides, bond, bringTo, call, companionsOf } from "../companions/bond.js";
import { SIT, stateOf } from "../companions/dragon/data.js";
import { command } from "../companions/dragon/index.js";
import { mountOf, mountUp, passengers } from "../companions/ride.js";
import { alive, health } from "../core/combat.js";
import { steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const say = (...x) => console.warn("[KAW] Ruf:", ...x.map(v => (typeof v === "string" ? v : JSON.stringify(v))));
const n = v => Math.round(v * 10) / 10;

probe("Gefährten: Ruf aus der Kampfwelt", async ({ ok, equal, player, dimension, at, wait }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return console.warn("[KAW] PROBE Ruf aus der Kampfwelt übersprungen: Die Bühnen fehlen im Paket");
  const { me } = await player({ at: { x: at.x + 2.5, y: at.y, z: at.z + 0.5 } }), body = steel(me);
  const dragon = giveDragon(me, "earth", 5), { id } = dragon, listed = () => companionsOf(me).some(([key]) => key === id);
  await wait(6);
  command(stateOf(dragon), SIT);
  dragon.teleport({ x: at.x - 9.5, y: at.y, z: at.z - 9.5 });
  await wait(4);
  body.heal();
  const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: at, lair: { probe: "ruf" }, players: [me], boss: (d, c) => summonBoss("kingdomsatwar:fire_dragon_boss", d, c, { home: c, awaken: true }) });
  if (!ok(fight && inArena(me, fight), "kein Kampf")) return;
  const came = await call(me, id);
  await wait(10);
  say("gerufen", came, "der Drache ist in", world.getEntity(id)?.dimension.id ?? "nirgends");
  body.heal();
  await endArena(fight, false);
  await wait(60);
  equal([me.dimension.id, !!world.getEntity(id)?.isValid, listed()], [dimension.id, true, true], "nach dem Kampf (der Herr daheim, der Drache lebt, im Buch)");
  equal([came, world.getEntity(id)?.dimension.id], [false, dimension.id], "in die Kampfwelt kommt er nicht, er wartet daheim");
  // daheim kommt er wieder
  ok(await call(me, id) === true, "nach dem Kampf hört er nicht");
  world.getEntity(id)?.remove();
}, { seconds: 60 });

probe("Gefährten: Ruf im Stollen", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player(), y = at.y, hurts = [];
  const dragon = giveDragon(me, "fire", 5), { id } = dragon;
  const heed = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => void (hurtEntity.id === id && hurts.push(`${damageSource.cause} ${n(damage)}`)));
  await wait(6);
  command(stateOf(dragon), SIT);
  dragon.teleport({ x: 13.5, y, z: 13.5 });
  // Fels, so weit er überhaupt sucht, darin ein Gang: einen Block breit, zwei hoch
  dimension.fillBlocks(new BlockVolume({ x: -10, y, z: -10 }, { x: 10, y: y + 9, z: 10 }), "minecraft:stone");
  dimension.fillBlocks(new BlockVolume({ x: -10, y, z: 0 }, { x: 10, y: y + 1, z: 0 }), "minecraft:air");
  me.teleport({ x: 0.5, y, z: 0.5 }, { rotation: { x: 0, y: 90 } });
  await wait(6);
  const { extent } = dragon.getAABB(), spot = besides(dimension, me.location, 2.5 + extent.x * 2, Math.ceil(extent.y * 2));
  say("Stollen: der Drache ist halb so groß", extent, "ein Platz wäre", spot, "dort ist", dimension.getBlock(spot)?.typeId);
  const whole = health(dragon).currentValue, came = await call(me, id), seen = [];
  for (let i = 0; i < 160 && alive(world.getEntity(id)); i++) {
    await wait(1);
    if (i % 40 === 0) seen.push(world.getEntity(id)?.isValid ? [n(health(world.getEntity(id)).currentValue), ...Object.values(world.getEntity(id).location).map(n)] : "fort");
  }
  const now = world.getEntity(id);
  say("Stollen: gekommen", came, "Leben", whole, seen, "Schaden", [...new Set(hurts)]);
  ok(alive(now) && health(now).currentValue >= whole, `er erstickt in der Wand (${n(whole)} → ${now?.isValid ? n(health(now).currentValue) : "tot"} in acht Sekunden)`);
  world.afterEvents.entityHurt.unsubscribe(heed);
  now?.remove();
  dimension.fillBlocks(new BlockVolume({ x: -10, y, z: -10 }, { x: 10, y: y + 9, z: 10 }), "minecraft:air");
}, { seconds: 40 });

probe("Gefährten: Ruf im Flug", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), dragon = giveDragon(me, "fire", 5), pack = {};
  try {
    await wait(6);
    for (const [i, id] of ["minecraft:wolf", "kingdomsatwar:bloodhound"].entries()) {
      const pet = (pack[id] = dimension.spawnEntity(id, { x: at.x + 8.5 + 2 * i, y: at.y, z: at.z + 8.5 }, { initialPersistence: true }));
      pet.getComponent("minecraft:tameable")?.tame(me);
      bond(pet, me, 1);
    }
    dragon.teleport({ x: 0.5, y: at.y + 30, z: 0.5 });
    await wait(2);
    mountUp(dragon, me);
    await wait(10);
    if (!ok(me.location.y > at.y + 15, `er fliegt nicht (${stateOf(dragon).lage}, ${n(me.location.y - at.y)} Blöcke hoch)`)) return;
    const after = {};
    for (const [id, pet] of Object.entries(pack)) {
      const from = me.location.y - at.y, before = health(pet).currentValue, came = await bringTo(me, pet.id), high = came?.isValid ? came.location.y - at.y : undefined;
      await wait(80);
      after[id] = [n(from), n(high ?? -1), n(before), pet.isValid && alive(pet) ? n(health(pet).currentValue) : 0];
    }
    say("im Flug gerufen (der Reiter so hoch, das Tier kam so hoch an, Leben vorher und danach)", after);
    equal(Object.entries(after).filter(([, [, , before, life]]) => life < before).map(([id]) => id), [], "aus dem Himmel gestürzt");
  } finally {
    for (const pet of [dragon, ...Object.values(pack)]) if (pet.isValid) pet.remove();
  }
}, { seconds: 40 });

probe("Gefährten: Ruf aus dem Sattel", async ({ ok, equal, player, at, wait }) => {
  const { me } = await player();
  const dragon = giveDragon(me, "ice", 4), { id } = dragon, state = stateOf(dragon);
  await wait(6);
  dragon.teleport({ x: 0.5, y: at.y, z: 0.5 });
  mountUp(dragon, me);
  await wait(6);
  if (!ok(!!mountOf(dragon) && state.lage === "ridden", `er sitzt nicht auf (${state.lage})`)) return;
  await call(me, id);
  await wait(4);
  const sits = passengers(dragon).some(rider => rider.id === me.id);
  equal([sits, state.lage], [true, "ridden"], "wer oben sitzt und ihn ruft (sitzt noch, der Drache gehorcht noch)");
  dragon.remove();
}, { seconds: 20 });
