// Gegenprobe der Weltenbosse: was neben ihren Künsten versprochen ist. Ehrentitel vor dem Namen, der Schmied aus der Ferne getroffen (kämpft am Hort, der Speer
// liegt bis dahin auf dem Amboss), die Lichtketten am Schlund der Welten, kein Trank gegen den Schöpfer. (Der Sternenstrahl zum Überspringen: springen.js)
import { system } from "@minecraft/server";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { noted, phaseOf } from "../boss/welten/lairs.js";
import { shardAt } from "../boss/welten/common.js";
import { honour } from "../boss/welten/titles.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
probe("gegenprobe_horte", async t => {
  const { ok, wait, dimension } = t, x = 2600, place = await stage(dimension, { x, size: 34 }), at = { x, y: 120, z: 0 };
  const { me } = await t.player({ at: { x: x + 30.5, y: 120, z: 0.5 } }), body = steel(me);
  body.heal();
  // ---- Ehrentitel: der höhere ersetzt den anderen, beide stehen vor dem Namen
  const before = me.nameTag;
  honour(`${OWN}world_eater`, [me]);
  const reads = (color, german, english) => [german, english].some(word => me.nameTag.includes(`${color}${word}§r ${me.name}`));
  ok(reads("§6", "Weltenretter", "World Savior"), `Weltenretter: ${me.nameTag}`);
  honour(`${OWN}schrolli`, [me]);
  ok(reads("§d", "Gottbezwinger", "Godslayer") && !reads("§6", "Weltenretter", "World Savior") && !/Weltenretter|Savior/.test(me.nameTag), `Gottbezwinger: ${me.nameTag} (vorher ${before})`);

  // ---- Malleus, von weit her getroffen: Niemand steht nah genug für die Glutesse, also kämpft er auf seinem Dach
  dimension.runCommand(`setblock ${at.x} ${at.y} ${at.z} ${OWN}glut_anvil ["minecraft:cardinal_direction"="south"]`);
  const core = dimension.getBlock(at), id = `${dimension.id}|${at.x},${at.y},${at.z}`, shown = () => dimension.getBlock(at)?.permutation.getState("kaw:phase"), smith = () => allBosses().find(b => b.lair === id);
  for (let i = 0; i < 20 && !smith(); i++) await wait(5);
  const boss = smith();
  if (ok(boss?.state === "sleep" && shown() === "dormant", `Malleus wartet nicht (${boss?.state}, ${shown()})`)) {
    boss.wake(me);
    await wait(15);
    ok(boss.valid && boss.state === "awakening" && me.dimension.id === dimension.id && shown() === "dormant", `er erwacht nicht an seinem Amboss (${boss.state}, ${me.dimension.id}, ${shown()})`);
    for (let i = 0; i < 12 && !boss.fighting; i++) await wait(5);
    await wait(12);
    ok(boss.fighting && shown() === "awake", `er nimmt den Speer nicht (${boss.state}, ${shown()})`);
    me.teleport({ x: x + 6.5, y: 120, z: 0.5 });
    boss.health.setCurrentValue(1);
    boss.entity.applyDamage(1e4, { cause: "entityAttack", damagingEntity: me });
    for (let i = 0; i < 40 && boss.valid; i++) await wait(5);
    await wait(25);
    ok(phaseOf(core) === 2 && shown() === "cold" && noted(core).fresh === undefined, `der Amboss erkaltet nicht (${phaseOf(core)}, ${shown()}, ${noted(core).fresh})`);
  }
  smith()?.leave();
  dimension.getBlock(at).setType("minecraft:air");

  // ---- Der Schlund der Welten: sieben Splitter, sieben Ketten (hier nur, dass es ohne Fehler läuft)
  const seal = { x: x - 10, y: 116, z: -19 }, home = { x: seal.x + 0.5, y: seal.y + 4, z: seal.z + 19.5 };
  dimension.getBlock(seal).setType(`${OWN}hoard_seal`);
  const shards = [...Array(7).keys()].map(k => shardAt(home, k)).filter(p => Math.abs(p.x - x) < 34 && Math.abs(p.z) < 34);
  for (const p of shards) dimension.getBlock(p).setType(`${OWN}seal_shard`);
  me.teleport({ x: x + 30.5, y: 120, z: 0.5 });
  await wait(45);
  ok(shards.length === 7 && phaseOf(dimension.getBlock(seal)) === 0, `Schlund: ${shards.length} Splitter, Zustand ${phaseOf(dimension.getBlock(seal))}`);
  for (const p of [seal, ...shards]) dimension.getBlock(p).setType("minecraft:air");
  await wait(5);
  place.clean();
}, { seconds: 100 });

probe("gegenprobe_trank", async t => {
  const { ok, wait, dimension } = t, place = await stage(dimension, { x: 3000, size: 34 }), { me } = await t.player({ at: { x: 3012.5, y: 120, z: 0.5 } }), body = steel(me);
  body.heal();
  const boss = summonBoss(`${OWN}schrolli`, dimension, place.at, { home: place.at, awaken: true });
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  boss.idle = 1e6;
  boss.fury.hold(1e6);
  const full = boss.health.currentValue;
  for (const effect of ["poison", "wither", "weakness", "slowness"]) boss.entity.addEffect(effect, 400, { amplifier: 1, showParticles: false });
  boss.entity.applyDamage(30, { cause: "magic" });
  await wait(45);
  const left = boss.entity.getEffects().map(e => e.typeId.replace("minecraft:", ""));
  ok(!left.length && boss.health.currentValue >= full - 0.01, `Tränke wirken auf den Schöpfer (${left}, ${full} -> ${boss.health.currentValue})`);
  boss.leave();
  ok(system.currentTick > 0, "Uhr");
  await wait(3);
  place.clean();
}, { seconds: 60 });
