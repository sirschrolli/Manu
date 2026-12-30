// Zombies haben seit 2.0 ihr eigenes Verhalten (tools/kaw/untote_minds.py). Was sie bei Minecraft werden können, müssen sie weiter werden: Wer untergeht, ertrinkt, die Mumie wird im Wasser zum
// Zombie, der Dorfbewohner lässt sich heilen und behält seinen Beruf, und aus dem Dorfbewohner, den ein Zombie erschlägt, wird einer. Dazu: Manche schlagen Türen ein.
import { ItemStack, world } from "@minecraft/server";
import { lookKeys } from "../core/body.js";
import { fightOf } from "../mobs/fight.js";
import { CRAFTS, VILLAGER } from "../town/villagers.js";
import { probe } from "./lib/probe.js";

const M = id => `minecraft:${id}`;
probe("Zombies: was aus ihnen wird", async ({ ok, equal, player, dimension, at, wait }) => {
  const time = world.getTimeOfDay();
  world.setTimeOfDay(18000);
  const near = (id, spot, far = 3.5) => dimension.getEntities({ type: M(id), location: spot, maxDistance: far });
  // zwei Becken aus Glas, drei Blöcke tief
  const pools = [["zombie", "drowned", at.x - 11.5], ["husk", "zombie", at.x - 4.5]].map(([from, into, x]) => {
    const spot = { x, y: at.y, z: at.z + 9.5 }, a = { x: Math.floor(x), z: Math.floor(spot.z) };
    dimension.runCommand(`fill ${a.x - 2} ${at.y} ${a.z - 2} ${a.x + 2} ${at.y + 3} ${a.z + 2} glass`);
    dimension.runCommand(`fill ${a.x - 1} ${at.y} ${a.z - 1} ${a.x + 1} ${at.y + 3} ${a.z + 1} water`);
    const mob = dimension.spawnEntity(M(from), spot, { spawnEvent: "minecraft:as_adult", initialPersistence: true });
    mob.runCommand("replaceitem entity @s slot.armor.head 0 iron_helmet");
    return { from, into, spot, mob };
  });
  // Heilen: der Trank der Schwäche und ein goldener Apfel
  const { me } = await player({ name: "Heiler", at: { x: at.x + 8.5, y: at.y, z: at.z + 2.5 } }), ill = { x: at.x + 8.5, y: at.y, z: at.z + 0.5 };
  me.addEffect("resistance", 24000, { amplifier: 4, showParticles: false });
  dimension.runCommand(`fill ${at.x + 6} ${at.y} ${at.z - 2} ${at.x + 10} ${at.y + 2} ${at.z + 3} iron_bars hollow`);
  let sick;
  for (let i = 0; i < 12; i++) {
    sick = dimension.spawnEntity(M("zombie_villager_v2"), ill, { spawnEvent: "minecraft:spawn_skilled_adult", initialPersistence: true });
    await wait(3);
    if ((sick.getComponent("minecraft:variant")?.value ?? 0) > 0) break;
    sick.remove();
  }
  const job = sick.getComponent("minecraft:variant")?.value;
  sick.addEffect("weakness", 1200);
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(M("golden_apple"), 2));
  me.selectedSlotIndex = 0;
  await wait(2);
  sick.triggerEvent("villager_converted");
  // Ein Dorfbewohner wird erschlagen
  const folk = dimension.spawnEntity(M("villager_v2"), { x: at.x + 8.5, y: at.y, z: at.z - 9.5 }), biter = dimension.spawnEntity(M("zombie"), { x: at.x + 10, y: at.y, z: at.z - 9.5 }, { spawnEvent: "minecraft:as_adult" });
  await wait(4);
  fightOf(biter)?.setStyle({ temper: null, move: null, tempo: 1 });
  let bitten = -1;
  const done = {};
  // (die Heilung dauert drei bis fünf Minuten: hundert Sekunden und noch einmal achtzig bis zweihundert)
  for (let t = 0; t < 315 && Object.keys(done).length < 3; t++) {
    await wait(20);
    if (bitten < 0 && !folk.isValid) bitten = t;
    for (const { from, into, spot } of pools) if (!done[from] && near(into, spot).length && !near(from, spot).length) done[from] = [t, near(into, spot)[0].runCommand("testfor @s[hasitem={item=iron_helmet,location=slot.armor.head}]").successCount];
    const [well] = done.heal ? [] : dimension.getEntities({ type: VILLAGER, location: ill, maxDistance: 4 });      // (geheilt ist er einer von unseren: town/infection.js)
    if (well) done.heal = [t, (lookKeys(well)[0] ?? "").split("/")[0]];
  }
  console.warn(`[KAW] WANDEL ${JSON.stringify({ ...done, job, gebissen: bitten, dort: dimension.getEntities({ type: M("zombie_villager_v2"), location: { x: at.x + 8.5, y: at.y, z: at.z - 9.5 }, maxDistance: 12 }).length })}`);
  ok(done.zombie?.[1] === 1, `Zombie ertrinkt: ${JSON.stringify(done.zombie)}`);
  ok(done.husk?.[1] === 1, `Mumie im Wasser: ${JSON.stringify(done.husk)}`);
  ok(done.heal, "Der Dorfbewohner wird nicht geheilt");
  equal(done.heal?.[1], Object.keys(CRAFTS)[job], "Sein Beruf");
  ok(bitten >= 0, "Der Dorfbewohner lebt noch");
  world.setTimeOfDay(time);
}, { seconds: 340 });
