// Ansteckung und Heilung der Dorfbewohner (town/infection.js): Ein Untoter macht aus der Bäckerin eine untote Bäckerin; geheilt ist sie wieder genau, wer sie war.
import { system, world } from "@minecraft/server";
import { lookKeys } from "../core/body.js";
import { bodyOf } from "../core/mind.js";
import { infect, pictureOf } from "../town/infection.js";
import { CRAFTS, VILLAGER, setup } from "../town/villagers.js";
import { probe } from "./lib/probe.js";

probe("Ansteckung", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ name: "Heilerin", mode: "Creative" });
  const time = world.getTimeOfDay(), hard = world.getDifficulty(), UNDEAD = "minecraft:zombie_villager_v2";
  world.setTimeOfDay(18000);
  world.setDifficulty("Hard");
  const until = async (done, ticks, step = 4) => {
    for (let t = 0; t < ticks; t += step) {
      if (done()) return true;
      await wait(step);
    }
    return done();
  };
  const all = (type, near = 60) => dimension.getEntities({ type, location: at, maxDistance: near });
  const biter = dimension.spawnEntity("minecraft:zombie", { x: at.x - 13, y: at.y, z: at.z - 13 });
  // Alle siebzehn Berufe werden zu Untoten in ihrer Tracht
  const jobs = Object.keys(CRAFTS), pictures = [];
  for (const [i, job] of [...jobs, "baker"].entries()) {
    const face = i % 3, spot = { x: at.x + 6.5, y: at.y, z: at.z + 0.5 }, folk = dimension.spawnEntity(VILLAGER, spot);
    await wait(3);
    setup(folk, { job, variant: face, name: `Muster-${i}` });
    folk.applyDamage(200, { cause: "entityAttack", damagingEntity: biter });
    await until(() => all(UNDEAD).some(e => e.nameTag === `Muster-${i}`), 30, 2);
    const undead = all(UNDEAD).find(e => e.nameTag === `Muster-${i}`);
    pictures.push(undead ? pictureOf(undead) - (jobs.indexOf(job) * 3 + face) : `${job} fehlt`);
    // Erschlagen, nicht nur fort: Wer verschwindet, kehrt wieder (siehe unten)
    await wait(6);
    undead?.kill();
    await until(() => !undead?.isValid, 40, 2);
    if (folk.isValid) folk.remove();
  }
  equal(pictures, pictures.map(() => 0), "jeder trägt als Untoter die Tracht seines Berufs und sein Gesicht");

  // Zwei Pferche: Sonst liefen die Untoten in den langen Minuten der Heilung von der Platte
  for (const side of [6, -7]) {
    const [x, y, z] = [Math.floor(at.x) + side, Math.floor(at.y), Math.floor(at.z) + 4];
    dimension.runCommand(`fill ${x - 2} ${y} ${z - 2} ${x + 2} ${y + 2} ${z + 2} glass`);
    dimension.runCommand(`fill ${x - 1} ${y} ${z - 1} ${x + 1} ${y + 2} ${z + 1} air`);
  }
  // Die Bäckerin mit Bett und Arbeitsplatz
  const spot = { x: at.x + 6.5, y: at.y, z: at.z + 4.5 }, baker = dimension.spawnEntity(VILLAGER, spot);
  await wait(3);
  setup(baker, { job: "baker", variant: 2, name: "Brigitte Probe", details: { home: { x: 1, y: 119, z: 1 }, bed: { x: 3, y: 120, z: 3 }, work: { x: 5, y: 120, z: 5 } } });
  await wait(2);
  const before = baker.getDynamicProperty("kaw:folk"), clothes = lookKeys(baker)[0];
  baker.addTag("kaw_probe_tag");
  baker.applyDamage(3, { cause: "entityAttack", damagingEntity: biter });
  await wait(12);
  ok(baker.isValid && !all(UNDEAD).length, "ein leichter Hieb steckt niemanden an");
  baker.applyDamage(200, { cause: "entityAttack", damagingEntity: biter });
  ok(await until(() => all(UNDEAD).length === 1 && !all(VILLAGER).length, 40, 2), `erschlagen steht sie als Untote auf (${all(UNDEAD).length} Untote, ${all(VILLAGER).length} Bewohner)`);
  equal(all(UNDEAD)[0]?.nameTag, "Brigitte Probe", "sie behält ihren Namen");
  // Räumt das Spiel sie fort (weil lange niemand in der Nähe war), ist sie wieder da, sobald jemand kommt
  await wait(6);
  const first = all(UNDEAD)[0]?.id;
  all(UNDEAD)[0]?.remove();
  ok(await until(() => all(UNDEAD).length === 1, 700, 10), "wer angesteckt ist, verschwindet nicht für immer");
  await wait(4);
  const undead = all(UNDEAD)[0];
  ok(undead?.id !== first && undead?.nameTag === "Brigitte Probe" && pictureOf(undead) === jobs.indexOf("baker") * 3 + 2, `und trägt noch immer ihre Tracht (${undead?.nameTag}, Bild ${undead && pictureOf(undead)})`);
  // Eine, die schon als Untote erschien. Die Heilung dauert drei bis fünf Minuten, wie bei Minecraft
  const other = dimension.spawnEntity(UNDEAD, { x: at.x - 6.5, y: at.y, z: at.z + 4.5 });
  await wait(4);
  const picture = pictureOf(other);
  // Ein Kartograf: Geheilt ist er einen Augenblick lang Minecrafts Dorfbewohner und hat seinen Beruf schon, ehe einer von uns an seine Stelle tritt. Das Spiel würfelt
  // dann sofort aus, was er verkauft; vor dem Stillstand der Fassung 1.0.4 schützt allein sein eigener Handel (tools/kaw/strewn.py, tests/karten.js)
  const karl = dimension.spawnEntity(VILLAGER, { x: at.x - 5.5, y: at.y, z: at.z + 4.5 });
  await wait(3);
  setup(karl, { job: "cartographer", variant: 1, name: "Karl Probe" });
  await wait(2);
  infect(karl);
  ok(await until(() => all(UNDEAD).some(e => e.nameTag === "Karl Probe"), 40, 2), "auch ein Kartograf steckt sich an");
  biter.remove();
  const early = [], heal = world.afterEvents.entitySpawn.subscribe(({ entity, cause }) => cause === "Transformed" && entity.isValid && entity.typeId === "minecraft:villager_v2"
    && early.push(entity.getComponent("minecraft:variant")?.value ?? 0));
  let last = Date.now(), gap = 0;
  const clock = system.runInterval(() => {
    gap = Math.max(gap, Date.now() - last);
    last = Date.now();
  }, 1);
  for (const mob of all(UNDEAD)) mob.addEffect("weakness", 200), mob.triggerEvent("villager_converted");
  const healed = await until(() => all(VILLAGER).length === 3, 6600, 20);
  system.clearRun(clock);
  world.afterEvents.entitySpawn.unsubscribe(heal);
  ok(healed && !all(UNDEAD).length && !all("minecraft:villager_v2").length, `geheilt (${all(VILLAGER).length} Bewohner, ${all(UNDEAD).length} Untote, ${all("minecraft:villager_v2").length} von Minecraft)`);
  await wait(4);
  const mapper = all(VILLAGER).find(e => e.nameTag === "Karl Probe");
  console.warn(`[KAW] HEILUNG Berufe im Augenblick der Heilung: ${early.join(", ")}; längste Pause des Spiels ${gap} ms`);
  equal([early.length, early.includes(6), mapper && lookKeys(mapper)[0]], [3, true, "cartographer/1"], "der Kartograf hat seinen Beruf vor der Verwandlung und behält ihn");
  ok(gap < 1500, `beim Heilen steht das Spiel höchstens ${gap} ms still`);
  const again = all(VILLAGER).find(e => e.nameTag === "Brigitte Probe"), fresh = all(VILLAGER).find(e => !/^(?:Brigitte|Karl) Probe$/.test(e.nameTag));
  equal([again?.getDynamicProperty("kaw:folk"), again && lookKeys(again)[0], again?.hasTag("kaw_probe_tag")], [before, clothes, true], "sie ist wieder genau, wer sie war: Beruf, Gesicht, Bett, Arbeitsplatz");
  equal(again && bodyOf(again)?.folk.job, "baker", "und lebt wieder als Bäckerin");
  equal(fresh && lookKeys(fresh)[0], `${jobs[Math.floor(picture / 3)]}/${picture % 3}`, "wer schon als Untoter erschien, wird ein Bewohner in seiner Tracht");
  ok(fresh?.nameTag, "und bekommt einen Namen");
  world.setTimeOfDay(time);
  world.setDifficulty(hard);
}, { seconds: 420 });
