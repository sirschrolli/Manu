// Zu zweit im Dungeon: die Flüche der Gruppe, der Tod und die Abrechnung, Zusehen und der Wiederbelebungsschrein, wer nicht wieder hinein darf – und
// Manuel vor dem Schlund.
import { BlockPermutation, ItemStack, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { drawn } from "../core/menu.js";
import { marked as shown } from "../core/screen.js";
import { stat } from "../core/stats.js";
import { visitOf } from "../dungeon/banes.js";
import { addXp } from "../craft/wisdom.js";
import { carrierOf, homecoming } from "../dungeon/curses/group.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { mark, marked } from "../dungeon/loot.js";
import { attend, rootOf, table } from "../dungeon/master.js";
import { sendHome, travel } from "../dungeon/passage.js";
import { entryOf } from "../dungeon/realm.js";
import { byGate, choice, choose, create, forget } from "../dungeon/record.js";
import { tap } from "../dungeon/rooms.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { watching } from "../dungeon/watch.js";
import { until } from "./lib/dungeon.js";
import { answers, probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
probe("Dungeon zu zweit", async ({ ok, equal, player, wait, dimension: over, at: middle }) => {
  const { me: a, act: actA } = await player({ name: "Probe_A" }), { me: b, act: actB } = await player({ name: "Probe_B", at: { x: middle.x + 2.5, y: middle.y, z: middle.z - 4.5 } });
  const x = Math.floor(middle.x) - 6, y = Math.floor(middle.y), z = Math.floor(middle.z), door = BlockPermutation.resolve(`${OWN}dungeon_gate`, { "kaw:axis": "x", "kaw:theme": "nest" });
  for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockPermutation({ x: x + dx, y: y + dy, z }, door);

  // ---- Manuel vor dem Schlund
  const gate = rootOf(over, { x: x + 1, y: y + 2, z });
  equal([gate?.x, gate?.y, gate?.z, gate?.theme], [x, y, z, "nest"], "Fuß des Schlunds");
  attend(gate);
  await wait(5);
  const manuels = () => over.getEntities({ type: `${OWN}dungeon_master`, location: gate, maxDistance: 16 });
  equal(manuels().length, 1, "Manuel vor dem Schlund");
  attend(gate);
  equal(manuels().length, 1, "nur ein Manuel");
  const [manuel] = manuels();
  if (manuel) {
    a.teleport({ x: manuel.location.x + 1.5, y, z: manuel.location.z });
    await wait(2);
    answers(a, [drawn(a) ? 1 : "kaw.dungeon.master.choose"]);
    await table(manuel, a);
    equal(choice(gate), 1, "Manuel: Stufe 1");
    answers(a, [3, true]);
    await table(manuel, a);
    equal(choice(gate), 3, "Manuel: Stufe 3");
    await wait(3);
    equal(manuels().length, 0, "Manuel wartet jetzt am Ende");
  }

  // ---- Durch den echten Schlund: Was dahinter liegt, würfelt der Ort
  a.teleport({ x: x + 0.5, y, z: z - 2.5 });
  await wait(45);
  a.teleport({ x: x + 0.5, y, z: z + 0.2 });
  await until(() => byGate(gate), 60);
  const first = byGate(gate);
  if (ok(first, "Hinter dem Schlund liegt nichts")) {
    equal([first.theme.id(), first.mastery, first.own.length], ["nest", 3, 5], "Art, Stufe, Flüche");
    ok(await until(() => first.contains(a), 500), "A kommt nicht an");
    await wait(20);
    sendHome(a, first);
    await until(() => a.dimension.id === over.id, 200);
    forget(first);
  }
  choose(gate, 0);

  // ---- Zu zweit hinein
  const dungeon = create({ gate: { d: over.id, x, y, z, axis: "x" }, theme: DungeonTheme.NEST, seed: 9, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension } = dungeon, home = { d: over.id, x: x + 0.5, y, z: z - 2.5, yaw: 180 };
  await Promise.all([a, b].map(p => travel(p, dungeon, home)));
  if (!ok(dungeon.contains(a) && dungeon.contains(b), "nicht beide angekommen")) return forget(dungeon);
  const sweeper = system.runInterval(() => dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).forEach(mob => mob.remove()), 5);
  try {
    await together();
  } finally {
    system.clearRun(sweeper);
    for (const p of [a, b]) if (p.isValid && dungeon.contains(p)) sendHome(p, dungeon);
    for (let dx = -1; dx <= 1; dx++) for (let dy = 0; dy < 4; dy++) over.setBlockType({ x: x + dx, y: y + dy, z }, "minecraft:air");
    manuels().forEach(e => e.remove());
    forget(dungeon);
  }
  async function together() {
    const here = entryOf(dungeon, 0), life = p => p.getComponent("minecraft:health"), bag = p => p.getComponent("minecraft:inventory").container;
    const curse = async (...names) => {
      dungeon.own = names.map(name => DungeonBane[name]);
      await until(() => visitOf(a)?.banes === dungeon.own && visitOf(b)?.banes === dungeon.own, 60);
    };
    const calm = async (apart = 0) => {
      for (const p of [a, b]) {
        for (const { typeId } of p.getEffects()) p.removeEffect(typeId);
        life(p).resetToMaxValue();
      }
      a.teleport({ ...here, x: here.x - apart / 2 });
      b.teleport({ ...here, x: here.x + apart / 2 });
      await wait(12);
    };
    await curse("LONELY_PATHS"), await calm(1);
    ok(await until(() => a.getEffect("slowness") && b.getEffect("weakness"), 40), "Einsame Pfade");
    await curse("BLOOD_BOND"), await calm(4);
    a.applyDamage(6, { cause: "magic" });
    await wait(3);
    ok(life(a).currentValue < 20 && life(b).currentValue < 20 && life(b).currentValue > life(a).currentValue, `Blutsbande: ${life(a).currentValue} und ${life(b).currentValue}`);
    await curse("SHARED_SUFFERING"), await calm(2);
    a.addEffect("poison", 300);
    ok(await until(() => b.getEffect("poison"), 60), "Geteiltes Leid");
    await curse("UNEQUAL_POWERS"), await calm(2);
    await wait(12);
    equal([a, b].map(p => Math.sign(Math.round(100 * (stat(p, "melee"))))).sort(), [-1, 1], `Ungleiche Kräfte: ${stat(a, "melee")} ${stat(b, "melee")}`);
    await curse("CHAINED"), await calm(0);
    b.teleport({ ...here, x: here.x + 5, z: here.z });
    a.teleport({ ...here, x: here.x - 4, z: here.z });
    ok(await until(() => Math.hypot(a.location.x - b.location.x, a.location.z - b.location.z) < 7.5, 80), `Aneinandergekettet: ${Math.hypot(a.location.x - b.location.x, a.location.z - b.location.z)}`);
    await curse("TRAITOR"), await calm(2);
    ok(await until(() => [a.id, b.id].includes(dungeon.data.traitor), 30), "Kein Verräter");
    // Er heilt sich um das, was er den Gefährten antut
    const [traitor, victim] = dungeon.data.traitor === a.id ? [a, b] : [b, a];
    life(traitor).setCurrentValue(8);
    victim.applyDamage(5, { cause: "entityAttack", damagingEntity: traitor });
    await wait(2);
    const lost = life(victim).effectiveMax - life(victim).currentValue, healed = life(traitor).currentValue - 8;
    ok(lost > 0 && Math.abs(healed - lost) < 1.1, `Verräter: Er heilt ${healed} für ${lost} Schaden`);
    // Wo Spieler einander sonst nichts tun können (kein PvP), zählt der Schlag als Wucht: so viel wie die Waffe, im Bruderzwist doppelt; der Verräter heilt sich darum
    const pvp = world.gameRules.pvp, sword = ask("weapon_damage", { player: traitor, stack: new ItemStack("minecraft:iron_sword") }, 1), act = traitor === a ? actA : actB;
    const blow = async () => {
      await calm(1.8);
      traitor.getComponent("minecraft:equippable").setEquipment("Mainhand", new ItemStack("minecraft:iron_sword"));
      life(traitor).setCurrentValue(6);
      await wait(4);
      await act("lookAtEntity", victim.id);
      await act("attack", victim.id);
      if (!world.gameRules.pvp) await act("attack");                       // (den mit Ziel führt das Spiel dann vielleicht gar nicht aus)
      await wait(3);
      return [life(victim).effectiveMax - life(victim).currentValue, life(traitor).currentValue - 6].map(n => Math.round(n * 10) / 10);
    };
    const heard = [], ears = [world.afterEvents.entityHitEntity.subscribe(e => e.damagingEntity?.typeId === "minecraft:player" && heard.push(`Hieb ${e.damagingEntity.name}`)), world.afterEvents.playerSwingStart.subscribe(e => heard.push(`Schwung ${e.player.name} ${e.swingSource}`))];
    const openly = await blow();
    console.warn(`[KAW] Verräter mit PvP (Schaden, geheilt): ${openly}; gemeldet: ${heard.splice(0).join(", ")}`);
    world.gameRules.pvp = false;
    try {
      const betrayed = await blow();
      console.warn(`[KAW] ohne PvP gemeldet: ${heard.splice(0).join(", ")}`);
      await curse("CAT_EYES");
      const peace = await blow();
      await curse("STRIFE");
      const strife = await blow();
      ok(sword > 4 && Math.abs(betrayed[0] - sword) < 1.1 && Math.abs(betrayed[1] - betrayed[0]) < 1.1, `Verräter ohne PvP: ${betrayed} bei Waffe ${sword}`);
      equal(peace, [0, 0], "ohne Fluch bleibt es friedlich");
      ok(Math.abs(strife[0] - 2 * sword) < 1.1 && strife[1] === 0, `Bruderzwist ohne PvP: ${strife} bei Waffe ${sword}`);
      // Und der Schwarze Peter springt auch dort auf den, den man schlägt
      await curse("BLACK_PETER"), await wait(12);
      const first = carrierOf(dungeon), [from, to] = first === a.id ? [a, b] : [b, a];
      await calm(1.8);
      const strikes = from === a ? actA : actB;
      await strikes("lookAtEntity", to.id);
      await strikes("attack");
      await wait(3);
      equal([[a.id, b.id].includes(first), carrierOf(dungeon) === to.id], [true, true], "Schwarzer Peter ohne PvP: Er springt über");
      console.warn(`[KAW] Schläge ohne PvP (Schaden, geheilt): Verräter ${betrayed}, ohne Fluch ${peace}, Bruderzwist ${strife}; Waffe ${sword}`);
    } finally {
      world.gameRules.pvp = pvp;
      world.afterEvents.entityHitEntity.unsubscribe(ears[0]), world.afterEvents.playerSwingStart.unsubscribe(ears[1]);
      traitor.getComponent("minecraft:equippable").setEquipment("Mainhand");
    }
    // Geteilte Erfahrung: jeder bekommt anderthalbmal so viel (die Kugeln selbst legt das Spiel dem hin, der den Gegner erschlug)
    await curse("SHARED_EXPERIENCE");
    const before = [a.getTotalXp(), b.getTotalXp()];
    addXp(a, 20, dimension, a.location);
    equal([a.getTotalXp() - before[0], b.getTotalXp() - before[1]], [10, 30], "Geteilte Erfahrung");
    await curse("THE_MARK"), await calm(2);
    await wait(12);
    await curse("BLACK_PETER"), await wait(12);
    await curse("SHARED_HOMECOMING"), await calm(3);
    equal(homecoming(a)?.map(p => p.name), [b.name], "Gemeinsame Heimkehr");
    await curse("CAT_EYES"), await calm(3);

    // ---- A fällt: Beute fort, die Hälfte bleibt; er sieht zu – und kommt am Schrein mit allem zurück
    bag(a).clearAll();
    bag(a).setItem(10, mark(new ItemStack("minecraft:gold_ingot", 5)));
    bag(a).setItem(11, new ItemStack("minecraft:dirt", 10));
    await wait(2);
    /** Tödlich getroffen: Ein Gefährte ist in der Nähe, also liegt er erst am Boden – und gibt auf (er duckt sich zwei Sekunden lang). */
    const fall = async () => {
      a.applyDamage(1000, { cause: "magic" });
      await wait(6);
      ok(ask("downed", { player: a }) && life(a).currentValue > 0, `A liegt nicht am Boden: ${life(a).currentValue}`);
      await actA("sneak", true);
      ok(await until(() => life(a).currentValue <= 0, 80), "A gibt auf und stirbt nicht");
      await actA("sneak", false);
      await wait(20);
    };
    await fall();
    answers(a, [true]);
    await actA("respawn");
    if (ok(await until(() => watching(a), 200), `A sieht nicht zu: ${a.dimension.id}, ${life(a).currentValue}`)) {
      equal(a.getGameMode(), "Spectator", "Zuschauer");
      ok(await until(() => shown(a, "kaw:blick")?.[0] === "k01x0000", 20), `seine Tafel: ${JSON.stringify(shown(a, "kaw:blick"))}`);
      const spot = { x: Math.floor(here.x) + 2, y: Math.floor(here.y), z: Math.floor(here.z) };
      dimension.setBlockPermutation(spot, BlockPermutation.resolve(`${OWN}revive_shrine`, { "kaw:lit": true, "minecraft:cardinal_direction": "south" }));
      equal(tap(b, dimension.getBlock(spot)), 1, "Schrein");
      await wait(10);
      equal(shown(a, "kaw:blick"), undefined, "die Tafel ist weg");
      equal([watching(a), a.getGameMode(), dungeon.contains(a), bag(a).getItem(10)?.amount, marked(bag(a).getItem(10)), bag(a).getItem(11)?.amount], [false, "Survival", true, 5, true, 10], "am Schrein zurück");
      ok(life(a).currentValue > 5 && life(a).currentValue < 15, `halbes Leben: ${life(a).currentValue}`);
      equal(tap(b, dimension.getBlock(spot)), 0, "Der Schrein ist erloschen");
      dimension.setBlockType(spot, "minecraft:air");
    }
    // ---- A fällt noch einmal und will nicht zusehen: vor dem Schlund, und hinein darf er nicht, solange B noch darin ist
    await calm(3);
    await fall();
    answers(a, [false]);
    await actA("respawn");
    ok(await until(() => a.isValid && a.dimension.id === over.id && life(a).currentValue > 0, 200), "A erwacht nicht");
    await wait(45);
    equal([bag(a).getItem(10)?.typeId, bag(a).getItem(11)?.amount], [undefined, 5], "Nach dem Tod im Gepäck");
    ok(Math.hypot(a.location.x - home.x, a.location.z - home.z) < 2, `A steht nicht vor dem Schlund: ${JSON.stringify(a.location)}`);
    a.teleport({ x: x + 0.5, y, z: z + 0.2 });
    await wait(30);
    equal(a.dimension.id, over.id, "Der Gefallene kommt wieder hinein");

  }
}, { seconds: 170 });
