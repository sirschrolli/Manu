// Was die Hüter auszeichnet und was man gegen sie tun kann: Panzer brechen, Lanze am Schild, wegsehen, das Rückspulen stören, von hinten treffen –
// dazu Heimkehr und Schlaf, und dass sie nach dem Laden dort weitermachen, wo sie waren.
import { BlockPermutation, BlockVolume, EquipmentSlot, ItemStack } from "@minecraft/server";
import { allBosses, summonBoss } from "../boss/core/index.js";
import { refuge } from "../boss/core/reward.js";
import { emit, on } from "../core/bus.js";
import { probe } from "./lib/probe.js";
import { stage, steel } from "./lib/boss.js";

/** Ein wacher Hüter auf seinem Platz, der von selbst nichts tut. */
async function duel({ ok, player, dimension, wait }, name, x, { z = 800, d = 8, size = 30 } = {}) {
  const place = await stage(dimension, { x, y: 230, z, size }), { at } = place;
  const { me, act } = await player({ at: { x: at.x + d, y: 230, z: at.z } }), body = steel(me);
  body.heal();
  const boss = summonBoss(`kingdomsatwar:${name}`, dimension, at, { home: at, awaken: true });
  for (let i = 0; i < 40 && !boss.fighting; i++) await wait(5);
  ok(boss.fighting, `${name}: erwacht nicht`);
  const calm = () => {
    if (boss.attack) boss.endAttack();
    boss.idle = 1e6;
    boss.fury?.hold(1e6);
  };
  calm();
  const face = async (far, turn = 0) => {
    calm();
    boss.place(at, -90 + turn);
    boss.head = boss.yaw;
    me.teleport({ x: at.x + far, y: 230, z: at.z }, { facingLocation: boss.center });
    await wait(5);
    body.heal();
    body.take();
  };
  const strike = amount => boss.entity.applyDamage(amount, { cause: "entityAttack", damagingEntity: me });
  return { place, at, me, act, body, boss, calm, face, strike, end: () => (boss.valid && boss.leave(), place.clean()) };
}

probe("bosse3_steinhueter", async t => {
  const { ok, wait } = t, { boss, face, strike, calm, end } = await duel(t, "stone_keeper", 400);
  await face(4);
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.48);
  for (let i = 0; i < 30 && !(boss.data.armor > 0); i++) await wait(5);
  ok(boss.data.armor > 0, "kein Kristallpanzer bei halbem Leben");
  await wait(20);
  calm();
  const before = boss.health.currentValue;
  strike(100);
  await wait(3);
  const armored = before - boss.health.currentValue;
  for (let i = 0; i < 6 && boss.data.armor > 0; i++) strike(100), await wait(12);
  await wait(4);
  ok(boss.attack?.name === "stagger", `der Panzer bricht nicht (${boss.data.armor}, ${boss.attack?.name})`);
  const weak = boss.health.currentValue;
  strike(100);
  await wait(3);
  const bare = weak - boss.health.currentValue;
  ok(bare > armored * 2.5, `taumelnd trifft man ihn nicht härter (${armored.toFixed(1)} gegen ${bare.toFixed(1)})`);
  end();
}, { seconds: 60 });

probe("bosse3_stundenwaechter", async t => {
  const { ok, wait } = t, { boss, me, at, face, strike, end } = await duel(t, "hour_warden", 600);
  // wegsehen: Die Zeit läuft weiter. Hinsehen: Er erstarrt, und der Wächter steht hinter ihm
  await face(9);
  me.teleport(me.location, { facingLocation: { x: at.x + 60, y: 231, z: at.z } });
  boss.force("time_stop", me);
  await wait(37);
  ok(!me.getEffect("mining_fatigue"), "erstarrt, obwohl er wegsieht");
  await face(9);
  boss.force("time_stop", me);
  await wait(38);
  ok(me.getEffect("mining_fatigue") && me.getEffect("slowness"), "erstarrt nicht, obwohl er hinsieht");
  await wait(8);
  ok(boss.pos.x > me.location.x, `steht nicht in seinem Rücken (${(boss.pos.x - me.location.x).toFixed(1)})`);
  await wait(50);
  ok(!me.getEffect("mining_fatigue"), "bleibt erstarrt");
  // zurückspulen: Er heilt, bis ihn jemand hart trifft
  await face(4);
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.6);
  boss.phase = 1;
  boss.force("rewind", me);
  await wait(50);
  ok(boss.share > 0.65, `heilt nicht (${boss.share.toFixed(2)})`);
  strike(400);
  await wait(4);
  ok(boss.attack?.name === "stagger", `lässt sich nicht stören (${boss.attack?.name})`);
  end();
}, { seconds: 60 });

probe("bosse3_kuno", async t => {
  const { ok, equal, dimension, wait } = t, { boss, me, act, at, body, face, strike, calm, end } = await duel(t, "robber_knight", 800, { d: 12, size: 34 });
  // ein gehobener Schild bricht die Lanze – der von Minecraft und unsere, auch der Buckler
  for (const shield of ["minecraft:shield", "kingdomsatwar:steel_buckler"]) {
    me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Offhand, new ItemStack(shield));
    for (let i = 0; i < 200 && (boss.attack || me.getItemCooldown("shield") > 0); i++) await wait(1);
    await face(13);
    await act("sneak", true);
    await wait(6);
    boss.force("charge", me);
    for (let i = 0; i < 60 && boss.attack?.name !== "stagger"; i++) await wait(1);
    equal(boss.attack?.name, "stagger", `die Lanze bricht nicht am Schild (${shield})`);
    await act("sneak", false);
    me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Offhand, undefined);
  }
  // ohne Schild trifft sie
  await face(13);
  boss.force("charge", me);
  await wait(40);
  ok(Math.max(0, ...body.take()) >= 12, "der Lanzenritt trifft nicht");
  // halbes Leben: Das Ross wirft ihn ab
  await face(5);
  equal(Math.round(boss.entity.getAABB().extent.y * 20) / 10, 3.3, "Höhe zu Pferd");
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.48);
  await wait(75);
  calm();
  ok(boss.data.foot, "bleibt im Sattel");
  equal(Math.round(boss.entity.getAABB().extent.y * 20) / 10, 2.4, "Höhe zu Fuß");
  equal(dimension.getEntities({ type: "kingdomsatwar:warhorse", location: at, maxDistance: 40 }).length, 1, "fliehendes Ross");
  // Schildwall: von vorn nichts, von hinten schon
  await face(3);
  boss.force("wall", me);
  await wait(14);
  const front = boss.health.currentValue;
  strike(60);
  await wait(3);
  equal(Math.round(boss.health.currentValue), Math.round(front), "der Schildwall lässt von vorn etwas durch");
  me.teleport({ x: at.x - 3, y: 230, z: at.z }, { facingLocation: boss.center });
  await wait(2);
  strike(60);
  await wait(3);
  ok(boss.health.currentValue < front - 2, "auch von hinten kommt nichts durch");
  end();
}, { seconds: 90 });

/** Auf dem Totenacker steigen die Toten aus den Gräbern (er liegt in vier Richtungen), und seine Ernte heilt ihn. */
probe("bosse3_nekromant", async t => {
  const { ok, equal, dimension, wait } = t, { boss, me, at, face, calm, end } = await duel(t, "necromancer", 1600, { d: 9, size: 26 });
  for (const yaw of [90, 180, 270]) {
    emit("person_placed", { entity: boss.entity, place: { kind: "graveyard", x: Math.floor(at.x), y: at.y, z: Math.floor(at.z) }, occasion: "boss", details: { yaw } });
    const { graves } = boss.data.keep;
    equal(graves.length, 26, `Gräber bei ${yaw}`);
    boss.dismiss();
    await face(9);
    boss.force("raise", me);
    await wait(28);
    const risen = dimension.getEntities({ location: at, maxDistance: 26 }).filter(e => /zombie|skeleton/.test(e.typeId));
    ok(risen.length >= 3 && risen.every(({ location: l }) => graves.some(([x, , z]) => Math.hypot(x + 0.5 - l.x, z + 0.5 - l.z) < 1.2)), `die Toten steigen nicht aus den Gräbern (${yaw}: ${risen.length})`);
  }
  // Sie kriechen heraus: erst tief in der Erde und unverwundbar, nach zwanzig Ticks stehen sie oben
  boss.dismiss();
  await face(9);
  boss.force("raise", me);
  const risen = () => dimension.getEntities({ location: at, maxDistance: 26 }).filter(e => /zombie|skeleton/.test(e.typeId)), low = [], hardy = [];
  for (let i = 0; i < 40 && !risen().length; i++) await wait(1);
  for (let i = 0; i < 12; i++) {
    low.push(Math.min(...risen().map(e => e.location.y - at.y)));
    if (i === 4) for (const e of risen()) hardy.push(e.applyDamage(5, { cause: "entityAttack", damagingEntity: me }));
    await wait(2);
  }
  const heights = low.map(y => +y.toFixed(2)), hale = risen().every(e => e.getComponent("minecraft:health").currentValue === e.getComponent("minecraft:health").effectiveMax);
  ok(heights[0] < -1.2 && heights.at(-1) > -0.1 && heights.every((y, i) => !i || y >= heights[i - 1] - 0.05), `die Toten steigen nicht aus der Erde: ${heights}`);
  ok(hardy.length >= 3 && hale, "solange die Erde sie hält, trifft sie etwas");
  calm();
  boss.health.setCurrentValue(boss.health.effectiveMax * 0.35);
  await wait(6);
  calm();
  const weak = boss.health.currentValue;
  ok(boss.minionCount() >= 3, "keine Diener zum Ernten");
  boss.force("harvest", me);
  await wait(36);
  equal(boss.minionCount(), 0, "die Ernte lässt Diener übrig");
  ok(boss.health.currentValue > weak + 5, `die Ernte heilt nicht (${weak.toFixed(0)} -> ${boss.health.currentValue.toFixed(0)})`);
  end();
}, { seconds: 60 });

/** „Mein Name ist Niemand“: Ein Hieb auf Augenhöhe blendet den Zyklopen; geblendet trifft man ihn doppelt. */
probe("bosse3_zyklop", async t => {
  const { ok, equal, dimension, wait } = t, { boss, me, act, at, face, strike, end } = await duel(t, "cyclops", 1800, { d: 6, size: 20 }), feats = [];
  on("feat", ({ id }) => feats.push(id));
  await face(2.5);
  await act("attack", boss.entity.id);
  await wait(4);
  ok(boss.attack?.name !== "blind", "ein Hieb vom Boden blendet ihn");
  const clear = boss.health.currentValue;
  strike(20);
  await wait(3);
  const plain = clear - boss.health.currentValue;
  await wait(12);
  await face(2.5);
  const x = Math.floor(at.x + 2.5), z = Math.floor(at.z);
  dimension.fillBlocks(new BlockVolume({ x, y: 230, z }, { x, y: 231, z }), "minecraft:stone");
  me.teleport({ x: x + 0.5, y: 232, z: z + 0.5 }, { facingLocation: boss.center });
  await wait(4);
  await act("attack", boss.entity.id);
  await wait(4);
  equal(boss.attack?.name, "blind", "ein Hieb ins Auge blendet ihn nicht");
  ok(feats.includes("adventure/nobody"), "der Fortschritt „Mein Name ist Niemand“ fehlt");
  await wait(10);
  const dim = boss.health.currentValue;
  strike(20);
  await wait(3);
  ok(dim - boss.health.currentValue > plain * 1.8, `geblendet schadet ihm nicht alles doppelt (${plain.toFixed(1)} gegen ${(dim - boss.health.currentValue).toFixed(1)})`);
  for (let i = 0; i < 40 && boss.attack?.name === "blind"; i++) await wait(5);
  ok(boss.attack?.name !== "blind", "bleibt geblendet");
  // Wie bei Odysseus genügt ein Schneeball: von vorn ins Auge – nicht vor die Brust, nicht von hinten, und nicht gleich noch einmal
  const snowball = async (high, side, type = "minecraft:snowball") => {
    feats.length = 0;
    await face(5);
    const from = boss.point(0, high, 3.5 * side), to = boss.point(0, high, 0), shot = dimension.spawnEntity(type, from).getComponent("minecraft:projectile");
    shot.owner = me;
    shot.shoot({ x: (to.x - from.x) / 3, y: 0.06, z: (to.z - from.z) / 3 });
    await wait(9);
    const blind = boss.attack?.name === "blind";
    if (blind) boss.endAttack();
    return blind;
  };
  const watchful = await snowball(3.38, 1);
  boss.data.wary = 0;
  equal([watchful, await snowball(1.6, 1), await snowball(3.38, -1), await snowball(3.38, 1)], [false, false, false, true], "Schneebälle: auf der Hut, Brust, Hinterkopf, Auge");
  ok(feats.includes("adventure/nobody"), "der Fortschritt fehlt nach dem Schneeball");
  const shots = [];
  for (const type of ["minecraft:egg", "minecraft:arrow", "kingdomsatwar:steel_arrow_shot", "kingdomsatwar:thrown_javelin", "kingdomsatwar:storm_trident"]) {
    boss.data.wary = 0;
    if (!(await snowball(3.38, 1, type))) shots.push(type);
    boss.data.wary = 0;
    if (await snowball(1.6, 1, type)) shots.push(`${type} vor die Brust`);
  }
  equal(shots, [], "Ei, Pfeil, Stahlpfeil, Speer und Dreizack: ins Auge ja, vor die Brust nein");
  end();
}, { seconds: 60 });

/** Allein gelassen kehren sie heim und schlafen, heil und wie neu; geladen machen sie weiter, wo sie waren. */
probe("bosse3_heimkehr", async t => {
  const { ok, equal, wait, dimension } = t;
  for (const [name, x] of [["robber_knight", 1000], ["star_weaver", 1200], ["sea_witch", 1400]]) {
    const { boss, me, at, calm, place } = await duel(t, name, x, { size: 26 });
    boss.health.setCurrentValue(boss.health.effectiveMax * 0.45);
    await wait(90);
    calm();
    equal(boss.phase, 2, `${name}: zweiter Akt`);
    const def = boss.def, { patience } = def;
    def.patience = 30;
    me.teleport({ x: at.x + 70, y: 260, z: at.z });
    me.addEffect("slow_falling", 400, { amplifier: 0 });
    for (let i = 0; i < 60 && boss.state !== "sleep"; i++) await wait(5);
    def.patience = patience;
    equal(boss.state, "sleep", `${name}: schläft nicht wieder`);
    await wait(5);
    ok(boss.share > 0.99 && boss.phase === 1, `${name}: nicht heil (${boss.share.toFixed(2)}, Akt ${boss.phase})`);
    ok(Math.hypot(boss.pos.x - at.x, boss.pos.z - at.z) < 1.5, `${name}: nicht an seinem Platz`);
    equal(Math.round((boss.pos.y - at.y) * 2) / 2, name === "star_weaver" ? 7 : 0, `${name}: Höhe im Schlaf`);
    // noch einmal wecken, in den zweiten Akt – und dann vergisst ihn die Welt für einen Augenblick
    me.teleport({ x: at.x + 6, y: 230, z: at.z });
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    ok(boss.fighting, `${name}: erwacht nicht noch einmal`);
    boss.health.setCurrentValue(boss.health.effectiveMax * 0.45);
    await wait(90);
    calm();
    boss.save();
    const id = boss.entity.id, share = boss.share;
    dimension.runCommand(`tickingarea remove kaw_probe_${x}_800`);
    me.teleport({ x: 0.5, y: 120, z: 0.5 });
    for (let i = 0; i < 80 && boss.entity.isValid; i++) await wait(5);
    if (!ok(!boss.entity.isValid, `${name}: wird nicht entladen`)) continue;
    await wait(20);
    dimension.runCommand(`tickingarea add ${x - 26} 0 774 ${x + 26} 0 826 kaw_probe_${x}_800 true`);
    let again;
    for (let i = 0; i < 80 && !again; i++) {
      await wait(5);
      again = allBosses().find(b => b.entity.id === id);
    }
    if (ok(again, `${name}: kommt nicht wieder`)) {
      equal(again.phase, 2, `${name}: Akt nach dem Laden`);
      ok(Math.abs(again.share - share) < 0.08, `${name}: Leben nach dem Laden (${again.share.toFixed(2)} statt ${share.toFixed(2)})`);
      ok(again.fighting, `${name}: kämpft nach dem Laden nicht (${again.state})`);
      if (name === "robber_knight") equal(again.data.foot, true, "Kuno sitzt nach dem Laden wieder im Sattel");
      again.leave();
    }
    await wait(5);
    place.clean();
  }
}, { seconds: 200 });

// Sordin hört wie der Tiefenhüter: Wer still steht oder schleicht, weckt ihn nicht – ein Schritt, ein Block, eine Truhe schon
probe("bosse3_sordin_hoert", async ({ ok, equal, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 0, y: 230, z: 1000, size: 30 }), { at } = place, spot = { x: 0, y: 230, z: 1000 }, { me, act } = await player({ at: { x: at.x + 18, y: 230, z: at.z } }), body = steel(me);
  body.heal();
  dimension.setBlockPermutation(spot, BlockPermutation.resolve("kingdomsatwar:organ_desk", { "minecraft:cardinal_direction": "south" }));
  const find = () => allBosses().find(b => b.name === "sordin" && b.dimension.id === dimension.id);
  for (let i = 0; i < 40 && !find(); i++) await wait(5);
  const boss = find();
  if (!ok(boss, "Sordin spielt nicht")) return place.clean();
  const home = { x: at.x + 18, y: 230, z: at.z }, sleeps = async (what, does) => {
    me.teleport(home, { rotation: { x: 0, y: 0 } });
    await wait(12);
    await does?.();
    await wait(24);
    await act("stop");
    equal(boss.state, "sleep", `${what} weckt ihn`);
  };
  await sleeps("Stillstehen");
  me.isSneaking = true;
  await sleeps("Schleichen", () => act("move", 0, 1, 0.4));
  me.isSneaking = false;
  me.teleport(home, { rotation: { x: 0, y: 0 } });
  await act("move", 0, 1, 1);
  await wait(20);
  await act("stop");
  ok(boss.state !== "sleep", "er hört Schritte nicht");
  boss.leave();
  dimension.setBlockType(spot, "minecraft:air");
  await wait(3);
  place.clean();
}, { seconds: 60 });

// Beute fällt nie in Lava oder ins Leere: Dann liegt sie beim Sieger
probe("bosse3_beute", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 160, y: 230, z: 1000, size: 16 }), { at } = place, { me } = await player({ at: { x: at.x + 9, y: 230, z: at.z } });
  const boss = summonBoss("kingdomsatwar:gorrak", dimension, at, { home: at, awaken: false }), near = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
  await wait(5);
  ok(near(refuge(boss, [me]), boss.pos) < 0.5, "auf festem Boden liegt sie beim Boss");
  dimension.fillBlocks(new BlockVolume({ x: at.x - 4, y: 229, z: at.z - 4 }, { x: at.x + 4, y: 229, z: at.z + 4 }), "minecraft:lava");
  dimension.fillBlocks(new BlockVolume({ x: at.x - 0.5, y: 229, z: at.z - 0.5 }, { x: at.x - 0.5, y: 229, z: at.z - 0.5 }), "minecraft:stone");
  await wait(2);
  boss.pos = boss.entity.location;
  ok(near(refuge(boss, [me]), me.location) < 0.5, "über Lava liegt sie beim Sieger");
  boss.leave();
  place.clean();
}, { seconds: 40 });
