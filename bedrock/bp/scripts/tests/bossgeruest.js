// Das Gerüst der Bosse: Zornangriffe (treffen, überspringen, Deckung), Himmelswacht gegen Elytren, Abheben und Landen, Speichern und Laden mitten im
// Kampf, Heimkehr, Abbild eines Horts als Insel. Boss: Pyrrhon.
import { BlockVolume, ItemStack, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { level } from "../core/effects.js";
import { marked } from "../core/screen.js";
import { octant } from "../boss/core/sight.js";
import { allBosses, endArena, startArena, summonBoss } from "../boss/core/index.js";

const ID = "kingdomsatwar:fire_dragon_boss";
const awake = async (boss, wait) => {
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  boss.idle = 1e6;
  boss.data.hazard = 1e6;
};

probe("bossgeruest", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 300, size: 40 }), { at } = place;
  const { me, act } = await player({ at: { x: at.x + 8, y: at.y, z: at.z } });
  const body = steel(me);
  body.heal();
  const boss = summonBoss(ID, dimension, at, { home: at });
  await awake(boss, wait);

  // Zornangriffe: am Boden trifft jeder, auf einem Sockel gehen Ringe und Strahlen unter ihm hindurch, hinter einer Mauer schadet die Vernichtung nicht
  const wound = [];
  const angry = async (name, spot, ticks = 100) => {
    boss.idle = 1e6;
    boss.fury.stop();
    boss.place(at, -90);
    me.teleport({ x: at.x + spot.x, y: at.y + (spot.y ?? 0), z: at.z + (spot.z ?? 0) });
    await wait(4);
    body.heal();
    body.take();
    const before = boss.data.hits ?? 0;
    boss.fury.start(name);
    for (let i = 0; i < 200 && boss.fury.current === name; i++) await wait(1);
    await wait(12);
    const hits = (boss.data.hits ?? 0) - before;
    wound.push(`${name}${spot.y ? "↑" : ""} ${hits}× [${body.take().map(v => Math.round(v * 10) / 10).slice(0, 5).join(" ")}]`);
    return hits;
  };
  for (const name of ["rain", "waves", "lines", "pull", "beams", "sectors", "nova_"]) ok(await angry(name, { x: 6 }) > 0, `Zornangriff ${name} trifft nicht`);
  const wall = new BlockVolume({ x: Math.floor(at.x) + 7, y: at.y, z: -4 }, { x: Math.floor(at.x) + 7, y: at.y + 5, z: 4 });
  dimension.fillBlocks(wall, "minecraft:obsidian");
  equal(await angry("nova_", { x: 9.5 }), 0, "hinter der Mauer trifft die Vernichtung");
  dimension.fillBlocks(wall, "minecraft:air");
  const column = { x: Math.floor(at.x) + 6, y: at.y, z: 0 };
  dimension.fillBlocks(new BlockVolume(column, { ...column, y: at.y + 1 }), "minecraft:obsidian");
  for (const name of ["waves", "beams"]) equal(await angry(name, { x: 6, y: 2, z: 0 }), 0, `${name} trifft auch hoch oben`);
  dimension.fillBlocks(new BlockVolume(column, { ...column, y: at.y + 1 }), "minecraft:air");
  console.warn(`[KAW] Zorn: ${wound.join(" | ")}`);
  boss.fury.stop();
  boss.fury.hold(1e6);

  // Abheben, kreisen, landen
  me.teleport({ x: at.x + 14, y: at.y, z: at.z });
  await wait(4);
  ok(boss.force("take_off", me), "Abheben lässt sich nicht auslösen");
  await wait(34);
  boss.idle = 1e6;
  await wait(60);
  const height = boss.pos.y - at.y;
  ok(boss.flying && height > 6, `er fliegt nicht (${boss.mode}, ${height.toFixed(1)} hoch)`);
  ok(boss.force("land", me), "Landen lässt sich nicht auslösen");
  for (let i = 0; i < 100 && boss.flying; i++) await wait(1);
  await wait(10);
  ok(!boss.flying && Math.abs(boss.pos.y - at.y) < 1.5, `er landet nicht (${boss.mode}, ${(boss.pos.y - at.y).toFixed(1)} hoch)`);
  boss.idle = 1e6;

  // Himmelswacht: Wer zu lange gleitet, den holt der Bannpfeil herunter
  me.getComponent("minecraft:equippable").setEquipment("Chest", new ItemStack("minecraft:elytra"));
  body.heal();
  const seen = new Set();                                    // was die Warnanzeige zeigt: erst die Winkel, dann den Pfeil
  let banned = false, glided = 0;
  for (let round = 0; round < 12 && !banned; round++) {
    me.teleport({ x: at.x + 20, y: at.y + 40, z: at.z - 20 });
    await wait(6);
    await act("glide", true);
    for (let i = 0; i < 20 && !banned; i++) {
      await wait(1);
      if (me.isGliding) glided++;
      if (marked(me, "kaw:bossV")) seen.add(marked(me, "kaw:bossP") ? "Pfeil" : "Winkel");
      banned = level(me, "flight_ban") > 0;
    }
  }
  ok(glided > 20, `der Probenspieler gleitet nicht (${glided} Ticks)`);
  ok(banned, "die Himmelswacht verhängt keinen Flugbann");
  equal([...seen].sort(), ["Pfeil", "Winkel"], "Warnanzeige der Himmelswacht");
  const south = { x: 0, y: 0, z: 1 };
  equal([[0, 0, 9], [-5, 0, 1], [0, -5, 1], [5, 0, 1], [0, 5, 1], [0, 0, -5], [-5, 0, -5]].map(([x, y, z]) => octant(south, { x, y, z })), [0, 2, 4, 6, 0, 4, 3], "Richtungen des Pfeils");
  await wait(40);
  ok(!marked(me, "kaw:bossV"), "die Warnanzeige bleibt stehen");
  await act("glide", false);
  me.getComponent("minecraft:equippable").setEquipment("Chest", undefined);

  // Entladen und wieder laden, mitten in der zweiten Phase
  me.teleport({ x: at.x + 10, y: at.y, z: at.z });
  await wait(5);
  body.heal();
  // die Leiste zeigt kurz, was geschah: einen Treffer, dann die neue Phase mit ihrem Edelstein
  boss.entity.applyDamage(4, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  ok(boss.entity.nameTag.includes("§9§4"), "die Leiste zeigt den Treffer nicht");
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.5);
  await wait(5);
  ok(boss.entity.nameTag.includes("§9§5§9§1"), "der Edelstein der ersten Phase zerspringt nicht");
  await wait(55);
  ok(!/§9§[45]/.test(boss.entity.nameTag), "die kurzen Zeichen bleiben stehen");
  const { id } = boss.entity, tough = boss.tough;
  equal(boss.phase, 2, "Phase vor dem Entladen");
  dimension.runCommand("tickingarea remove kaw_probe_300_0");
  me.teleport({ x: 0.5, y: 120, z: 0.5 });
  for (let i = 0; i < 60 && boss.valid; i++) await wait(10);
  ok(!boss.valid, "der Boss wird nicht entladen");
  dimension.runCommand("tickingarea add 260 0 -40 340 0 40 kaw_probe_300_0 true");
  let back;
  for (let i = 0; i < 60 && !back; i++) {
    await wait(10);
    back = allBosses().find(b => b.entity.id === id);
  }
  if (ok(back, "nach dem Laden kennt das Gerüst den Boss nicht mehr")) {
    await wait(5);
    equal([back.phase, back.state === "fight" || back.state === "returning", back.barOn, back.members.has(me.id)], [2, true, true, true], "Zustand nach dem Laden (Phase, wach, Leiste, Mitstreiter)");
    ok(Math.abs(back.tough - tough) < 1e-3 && Math.abs(back.share - 0.5) < 0.1, `Leben nach dem Laden: ${back.share.toFixed(2)}, zäh ${back.tough}`);
    equal([Math.round(back.home.x), Math.round(back.home.z)], [Math.round(at.x), Math.round(at.z)], "sein Platz");
    // niemand mehr da: Er kehrt heim, schläft ein und verschwindet (Drachen warten in ihrem Nest)
    back.health.setCurrentValue(back.health.effectiveMax * 0.99);
    back.lonely = 1e6;
    for (let i = 0; i < 80 && back.valid; i++) await wait(5);
    ok(!back.valid, `er schläft nicht wieder ein (${back.valid && back.state})`);
  }
  place.clean();
}, { seconds: 150 });

probe("insel", async ({ ok, equal, player, dimension, at, wait }) => {
  // ein kleiner Hort: Hügel aus Erde mit Goldblock, Truhe und Laterne, tief hinab Stein
  const fill = (a, b, block) => dimension.fillBlocks(new BlockVolume({ x: at.x + a[0], y: at.y + a[1], z: at.z + a[2] }, { x: at.x + b[0], y: at.y + b[1], z: at.z + b[2] }), block);
  fill([-15, -12, -15], [15, -2, 15], "minecraft:stone");
  fill([-15, -1, -15], [15, -1, 15], "minecraft:grass_block");
  fill([0, 0, 0], [0, 0, 0], "minecraft:gold_block");
  fill([3, 0, 0], [3, 0, 0], "minecraft:chest");
  fill([-3, 0, 0], [-3, 0, 0], "minecraft:lantern");
  const { me } = await player({ at: { x: at.x + 5.5, y: at.y, z: at.z + 5.5 } });
  steel(me).heal();
  const begin = system.currentTick;
  const fight = await startArena({ world: "moon_stage", island: { radius: 14, below: 10, above: 12, taper: 0.9, salt: 11 }, dimension, focus: at, lair: { probe: "insel" }, players: [me],
    boss: (d, c) => summonBoss(ID, d, c, { home: c }) });
  const ticks = system.currentTick - begin;
  if (!ok(fight, "die Insel entsteht nicht")) return;
  await wait(10);
  const there = world.getDimension("kingdomsatwar:moon_stage"), c = fight.center;
  const block = (x, y, z) => there.getBlock({ x: c.x + x, y: c.y + y, z: c.z + z })?.typeId;
  equal([block(0, 0, 0), block(3, 0, 0), block(-3, 0, 0), block(0, -1, 0), block(0, -5, 0)], ["minecraft:gold_block", "minecraft:chest", "minecraft:lantern", "minecraft:grass_block", "minecraft:stone"], "Abbild des Horts");
  equal([block(14, -1, 14), block(13, -9, 0), block(0, -13, 0)], ["minecraft:air", "minecraft:air", "minecraft:air"], "der Rand ist nicht abgeschnitten");
  let cells = 0, kept = 0;
  for (let x = -14; x <= 14; x++) for (let z = -14; z <= 14; z++) if (x * x + z * z <= 196) (cells++, block(x, -1, z) !== "minecraft:air" && kept++);
  ok(kept > cells * 0.6 && kept < cells * 0.98, `zerklüfteter Rand: ${kept} von ${cells}`);
  ok(me.dimension.id === "kingdomsatwar:moon_stage" && me.isOnGround, `der Spieler steht nicht auf der Insel (${me.dimension.id}, ${JSON.stringify(me.location)})`);
  console.warn(`[KAW] Insel: ${ticks} Ticks, Boden ${kept}/${cells}`);
  await endArena(fight, false);
  await wait(10);
  equal(me.dimension.id, "minecraft:overworld", "danach wieder daheim");
  fill([-15, -12, -15], [15, -2, 15], "minecraft:air");
}, { seconds: 60 });
