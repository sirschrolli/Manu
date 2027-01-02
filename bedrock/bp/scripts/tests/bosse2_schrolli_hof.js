// Schrollis letzter Kampf von Anfang bis Ende, wie im Spiel: das letzte Kapitel, der Funke im Altar, die Schöpfung, drei Gestalten auf drei Bühnen, Schwingenwehr und Neuschöpfung, sein Ende
// vor dem Thron – und die Beute kommt heim. Danach ein freier Kampf in jeder Gestalt.
import { ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";
import { brawl, field } from "./lib/welten.js";
import { on } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { allBosses, arenaWorld, bossIn, fightAt } from "../boss/core/index.js";
import { noted } from "../boss/welten/lairs.js";
import { become } from "../boss/welten/schrolli.js";
import { frozen } from "../boss/welten/schrolli_zeit.js";
import { honoured } from "../boss/welten/titles.js";
import { setChapter } from "../story/admin.js";
import { silence } from "../story/narrator.js";
import { current, resetPlayer, resetWorld } from "../story/state.js";

const ID = "kingdomsatwar:schrolli", OWN = "kingdomsatwar:", music = [], defeated = [];
on("fight_music", ({ theme }) => theme && music.push(theme));
on("boss_defeated", e => e.id === ID && defeated.push(e));
const flatTo = (e, c) => Math.hypot(e.location.x - c.x, e.location.z - c.z);

probe("schrolli_hof", async t => {
  const { ok, wait, dimension } = t, x = 1600, place = await stage(dimension, { x, size: 34 }), at = { x, y: 120, z: 0 };
  const { me, act } = await t.player({ at: { x: x + 2.6, y: 120, z: 0.5 } }), body = steel(me), gear = me.getComponent("minecraft:equippable");
  body.heal();
  dimension.runCommand(`setblock ${x} 120 0 ${OWN}creator_altar ["minecraft:cardinal_direction"="south"]`);
  const core = dimension.getBlock(at), id = `${dimension.id}|${x},120,0`, shown = () => dimension.getBlock(at).permutation.getState("kaw:phase"), held = () => gear.getEquipment("Mainhand");
  // eine Hand am Altar, wie im Spiel
  const press = async () => {
    await act("lookAt", { x: x + 0.5, y: 120.6, z: 0.5 });
    await act("interactBlock", at, "East");
    await wait(4);
  };
  const spark = () => gear.setEquipment("Mainhand", new ItemStack(`${OWN}creator_spark`, 1));
  await wait(15);
  // zu früh: Die Geschichte ist noch nicht beim Schöpfer, der Funke bleibt in der Hand
  setChapter(me, "abyss");
  spark();
  await press();
  ok(shown() === "empty" && !noted(core).spark && held()?.typeId === `${OWN}creator_spark`, `der Altar nimmt den Funken zu früh (${shown()}, ${held()?.typeId})`);
  // der Weltenfresser ist gefallen: Der Funke gehört in den Altar, eine zweite Berührung weckt ihn, und nach fünf Sekunden hebt das Licht alle hinüber
  setChapter(me, "creator");
  await press();
  ok(shown() === "armed" && !held(), `der Funke liegt nicht im Altar (${shown()}, ${held()?.typeId})`);
  await press();
  let fight, boss;
  for (let i = 0; i < 100 && !boss; i++) {
    await wait(5);
    fight = fightAt(id);
    boss = fight ? bossIn(fight) : undefined;
  }
  if (!ok(boss, `kein Kampf (${!!fight}, ${me.dimension.id})`)) return place.clean();
  ok(arenaWorld(me.dimension) === "creation" && shown() === "awake", `nicht in der Schöpfung (${me.dimension.id}, ${shown()})`);
  for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
  ok(boss.fighting && boss.mode === "air" && boss.bar === "schrolli", `erwacht nicht (${boss.state}, ${boss.mode}, ${boss.bar})`);
  const quiet = () => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury.hold(1e6);
    body.heal();
  };
  quiet();
  // der erste tödliche Treffer: die Wahre Gestalt, auf dem Firmament
  const strike = () => boss.entity.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  const kill = async () => {
    boss.data.keep.done = "supernova;apocalypse;recreation;solar;solar2;";
    boss.health.setCurrentValue(1);
    await wait(2);
    strike();
    await wait(4);
  };
  for (const [form, row, bar, wide] of [[2, 1, "schrolli_true", 3.12], [3, 2, "schrolli_almighty", 3.72]]) {
    const z0 = boss.home.z, begin = Date.now();
    await kill();
    ok(boss.valid && boss.state === "fight" && boss.scene, `Gestalt ${form}: stirbt, statt sich zu wandeln (${boss.state})`);
    strike();
    let ticks = 0;
    const lights = new Set();                                  // was dabei auf der Bühne seiner Anzeige lag
    for (; ticks < 900 && boss.scene; ticks += 2) {
      await wait(2);
      quiet();
      lights.add(marked(me, "kaw:szene") ?? "");
    }
    ok([...lights].some(l => l.includes(String(form + 1))) && lights.has(""), `Gestalt ${form}: Der Name der neuen Bühne steht nicht im Licht oder bleibt stehen (${[...lights]})`);
    console.warn(`[KAW] schrolli: Verwandlung ${form} dauerte ${ticks} Ticks, ${Math.round((Date.now() - begin) / 1000)} s`);
    await wait(3);
    ok(boss.data.keep.form === form && boss.share > 0.99 && !boss.data.hidden && boss.bar === bar, `Gestalt ${form}: ${boss.data.keep.form}, Leben ${boss.share.toFixed(2)}, Leiste ${boss.bar}, verborgen ${boss.data.hidden}`);
    ok(fight.row === row && Math.abs(boss.home.z - z0) > 1000 && flatTo(me, boss.home) < 34 && Math.abs(boss.pos.x - boss.home.x) < 30 && Math.abs(boss.pos.z - boss.home.z) < 30, `Gestalt ${form}: Bühne ${fight.row}, Spieler ${flatTo(me, boss.home).toFixed(1)} von der Mitte, Boss ${JSON.stringify(boss.pos)}, Heim ${JSON.stringify(boss.home)}`);
    ok(Math.abs(boss.entity.getAABB().extent.x * 2 - wide) < 0.1, `Gestalt ${form}: ${(boss.entity.getAABB().extent.x * 2).toFixed(2)} breit`);
    const floor = boss.ground(boss.home, 2, 12);
    ok(Math.abs(floor.y - me.location.y) < 1.1 && Math.abs(floor.y - boss.home.y) < 3 && me.isOnGround, `Gestalt ${form}: kein Boden (Mitte ${floor.y - boss.home.y}, Spieler ${(me.location.y - boss.home.y).toFixed(1)}, ${me.isOnGround})`);
  }
  await wait(25);
  ok(["music.creation_battle", "music.creation_true", "music.creation_almighty"].every(m => music.includes(m)), `Musik: ${music}`);
  // der dritte: Er vergeht wirklich
  quiet();
  await kill();
  ok(boss.state === "dying", `fällt nicht (${boss.state})`);
  me.teleport({ x: boss.home.x + 6, y: boss.home.y, z: boss.home.z + 6 });
  for (let i = 0; i < 70 && boss.valid; i++) await wait(5);
  ok(!boss.valid && defeated.length === 1 && defeated[0].players.some(p => p.id === me.id), `Sieg: ${boss.valid}, ${defeated.length}`);
  ok(honoured(me, "godslayer"), "kein Gottbezwinger");
  const lying = me.dimension.getEntities({ type: "minecraft:item" }).filter(e => flatTo(e, boss.home) < 60);
  ok(lying.length > 0 && lying.every(e => e.location.z < boss.home.z - 18 && e.location.y > boss.home.y - 2), `Beute vor dem Thron: ${lying.map(e => `${e.getComponent("minecraft:item").itemStack.typeId.replace(OWN, "")} ${(e.location.z - boss.home.z).toFixed(0)}/${(e.location.y - boss.home.y).toFixed(0)}`)}`);
  for (let i = 0; i < 80 && fightAt(id); i++) await wait(5);
  await wait(10);
  const home = dimension.getEntities({ type: "minecraft:item", location: { x, y: 121, z: 0 }, maxDistance: 30 }), bag = me.getComponent("minecraft:inventory").container;
  ok(me.dimension.id === dimension.id && (home.length > 0 || bag.emptySlotsCount < bag.size), `kehrt nicht mit der Beute heim (${me.dimension.id}, ${home.length})`);
  await wait(15);
  ok(shown() === "empty" && !noted(core).spark, `der Funke ist nicht verglüht (${shown()})`);
  // … und die Geschichte ist zu Ende erzählt
  ok(current(me).id === "end", `die Geschichte endet nicht (Kapitel ${current(me).id})`);
  silence(me);
  resetWorld();
  resetPlayer(me);
  bag.clearAll();
  await act("stop");
  dimension.getBlock(at).setType("minecraft:air");
  place.clean();
}, { seconds: 260 });

probe("schrolli_frei", async t => {
  const { ok, wait } = t, { boss, me, act, body, place, at } = await field(t, ID, { x: 2000, size: 48, away: 10 });
  for (const form of [1, 2, 3]) {
    if (form > 1) become(boss, form);
    boss.health.setCurrentValue(boss.health.effectiveMax * 0.62);
    boss.data.keep.done = "supernova;apocalypse;recreation;solar;solar2;";
    boss.data.recent = [];
    await brawl(t, boss, me, act, body, { seconds: 45, least: 5 });
    ok(boss.valid && boss.fighting, `Gestalt ${form}: ${boss.valid && boss.state}`);
    if (!boss.valid) return place.clean();
    for (let i = 0; i < 60 && frozen(me); i++) await wait(2);
  }
  // die Neuschöpfung lässt sich unterbrechen: Er stürzt und taumelt
  become(boss, 2);
  if (boss.attack) boss.endAttack();
  boss.idle = 1e6;
  boss.data.keep.done = "supernova;apocalypse;";
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.2);
  boss.setMode("air");
  boss.place({ x: at.x, y: at.y + 6, z: at.z });
  await wait(6);
  ok(boss.attack?.name === "recreation", `Neuschöpfung beginnt nicht (${boss.attack?.name}, ${boss.share.toFixed(2)})`);
  await wait(30);
  for (let i = 0; i < 4; i++) {
    boss.entity.applyDamage(120, { cause: "entityAttack", damagingEntity: me });
    await wait(12);
  }
  ok(boss.attack?.name === "stunned", `lässt sich nicht unterbrechen (${boss.attack?.name}, ${boss.data.channel})`);
  await wait(40);
  ok(boss.pos.y - at.y < 1.5, `stürzt nicht (${(boss.pos.y - at.y).toFixed(1)})`);
  // die Schwingenwehr: von vorn pariert er und schlägt zurück
  // (Was noch von der Neuschöpfung nachwirkt, stößt den Probenspieler manchmal im selben Augenblick fort, und er schlägt ins Leere: dann noch einmal)
  const tries = [];
  for (let k = 0; k < 3 && tries.at(-1)?.[0] !== "counter"; k++) {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.setMode(boss.still);
    boss.place(at, -90);
    me.teleport({ x: at.x + 3.6, y: at.y, z: at.z }, { facingLocation: { x: at.x, y: at.y + 2, z: at.z } });
    await wait(4);
    boss.force("guard", me);
    await wait(10);
    const before = boss.health.currentValue, far = Math.hypot(me.location.x - boss.pos.x, me.location.z - boss.pos.z);
    await act("attack", boss.entity.id);
    await wait(4);
    tries.push([boss.attack?.name, Math.round(boss.health.currentValue - before), Math.round(far * 10) / 10, Math.round((me.location.y - at.y) * 10) / 10, frozen(me)]);
  }
  if (tries.length > 1) console.warn(`[KAW] Schwingenwehr, Versuche [Kunst danach, Leben, Abstand, Höhe, erstarrt]: ${JSON.stringify(tries)}`);
  ok(tries.at(-1)[0] === "counter" && tries.every(([, lost]) => lost >= 0), `pariert nicht: ${JSON.stringify(tries)}`);
  boss.leave();
  await wait(3);
  place.clean();
}, { seconds: 260 });
