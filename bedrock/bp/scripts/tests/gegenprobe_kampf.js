// Gegenprobe zu den Monstern (docs/abdeckung/gegenprobe_be_kampf.md): was beim Vergleich mit der Java-Mod, Satz für Satz, gefehlt hatte.
import { marked } from "../core/screen.js";
import { leaderOf, rideOut } from "../mobs/beasts/centaur.js";
import { isFound } from "../mobs/beasts/fae.js";
import { fightOf } from "../mobs/fight.js";
import { coldness } from "../mobs/frost.js";
import { petrify } from "../mobs/stone.js";
import { probe } from "./lib/probe.js";

probe("Gegenprobe Kampf", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player({ name: "Prüfer", mode: "Creative" });
  const summon = (name, x = 6, z = 6) => dimension.spawnEntity(name.includes(":") ? name : `kingdomsatwar:${name}`, { x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 });
  const life = mob => (mob.isValid ? mob.getComponent("minecraft:health").currentValue : 0);
  const until = async (done, ticks, step = 4) => {
    for (let t = 0; t < ticks; t += step) {
      if (done()) return true;
      await wait(step);
    }
    return done();
  };

  // --- Wem Kälte und Stürze nichts anhaben (liest der Generator aus dem Java-Quelltext)
  const hurts = async (name, cause) => {
    const mob = summon(name);
    await wait(14);
    const before = life(mob);
    mob.applyDamage(4, { cause });
    await wait(2);
    const lost = before - life(mob);
    if (mob.isValid) mob.remove();
    return lost > 0;
  };
  ok(await hurts("minecraft:zombie", "freezing") && await hurts("minecraft:zombie", "fall"), "ein Untoter friert und stürzt");
  for (const name of ["yeti", "ice_spider", "frost_tortoise", "frost_spirit", "rime_wolf", "bear"]) equal(await hurts(name, "freezing"), false, `${name} friert nicht`);
  for (const name of ["soul_heron", "star_ray", "star_spiderling", "ghost_hound"]) equal(await hurts(name, "fall"), false, `${name} nimmt keinen Fallschaden`);

  // --- Ein geworfener Eisbrocken lässt sein Opfer frieren
  const cow = summon("minecraft:cow", 6, 0);
  await wait(10);
  const chunk = summon("ice_chunk", 3, 0), flight = chunk.getComponent("minecraft:projectile");
  chunk.teleport({ x: at.x + 4, y: at.y + 0.8, z: at.z + 0.5 });
  flight.owner = me;
  flight.shoot({ x: 1.2, y: 0, z: 0 });
  ok(await until(() => coldness(cow) > 0, 30, 1), `der Getroffene friert (${coldness(cow).toFixed(2)})`);
  if (cow.isValid) cow.remove();

  // --- Zentauren: Ein Anführer reitet weit hinaus, die anderen galoppieren ihm nach; fällt er, führt ein anderer
  const y = at.y - 1, [x0, z0] = [Math.floor(at.x), Math.floor(at.z)];
  const lane = () => dimension.runCommand(`fill ${x0 + 16} ${y} ${z0 - 8} ${x0 + 46} ${y} ${z0 + 8} stone`).successCount > 0;
  await until(() => {
    try {
      return lane();
    } catch {
      return false;
    }
  }, 200, 10);
  const band = [0, 1, 2].map(i => summon("centaur", -10 + i * 2, i * 2 - 2));
  await wait(30);
  const head = leaderOf(band[0]), rest = band.filter(c => c.id !== head.id), from = head.location;
  ok(band.every(c => leaderOf(c).id === head.id), "der Trupp ist sich einig, wer führt");
  rideOut(head, { x: at.x + 34, y: at.y, z: at.z });
  ok(await until(() => head.isValid && head.location.x > at.x + 24, 240), `der Anführer reitet hinaus (${from.x.toFixed(0)} bis ${head.isValid && head.location.x.toFixed(0)})`);
  const gap = () => Math.max(...rest.map(c => (c.isValid && head.isValid ? Math.hypot(c.location.x - head.location.x, c.location.z - head.location.z) : 99)));
  ok(await until(() => gap() < 16, 300), `die anderen folgen ihm (höchstens ${gap().toFixed(0)} Blöcke dahinter)`);
  head.remove();
  await wait(4);
  ok(rest.every(c => leaderOf(c).id === leaderOf(rest[0]).id && leaderOf(c).id !== head.id), "ohne ihn führt ein anderer");
  for (const c of rest) if (c.isValid) c.remove();
  dimension.runCommand(`fill ${x0 + 17} ${y} ${z0 - 8} ${x0 + 46} ${y} ${z0 + 8} air`);

  // --- Das Feen-Irrlicht führt zur nächsten Ruinentruhe (nicht zu der eines Spielers) und erlischt dort
  const chest = { x: at.x + 13, y: at.y, z: at.z - 12 }, own = { x: at.x + 3, y: at.y, z: at.z - 3 };
  for (const spot of [chest, own]) dimension.setBlockType(spot, "minecraft:chest");
  dimension.setBlockType({ ...chest, x: chest.x + 1 }, "kingdomsatwar:moonstone_bricks");
  me.setGameMode("Survival");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const wisp = summon("fae_wisp", 0, 2);
  await until(() => !wisp.isValid || wisp.location.x > at.x + 7, 500);
  const led = wisp.isValid ? { ...wisp.location } : undefined;
  me.teleport({ x: at.x + 10.5, y: at.y, z: at.z - 9.5 });
  ok(await until(() => !wisp.isValid, 400), `es führt zur Ruinentruhe (${led ? `${led.x.toFixed(0)} ${led.z.toFixed(0)}` : "gleich da"})`);
  ok(isFound(chest) && !isFound(own), "zu derselben führt keines mehr, und die Truhe daheim lässt es in Ruhe");
  for (const spot of [chest, own, { ...chest, x: chest.x + 1 }]) dimension.setBlockType(spot, "minecraft:air");
  me.setGameMode("Creative");

  // --- Splitterwächter: ruht wie eine Statue, erwacht durch einen Schlag, geht nach dem Kampf heim und ruht wieder
  const warden = summon("shard_warden", -10, 9);
  await wait(12);
  const fight = fightOf(warden), place = warden.location, turned = () => Math.abs(((warden.getRotation().y - face) % 360 + 540) % 360 - 180), face = warden.getRotation().y;
  equal(fight.data.awake, false, "er ruht");
  me.setGameMode("Survival");
  me.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 0.5 });
  await wait(60);
  ok(!fight.data.awake && turned() < 2, `ruhend dreht er sich nach niemandem um (${turned().toFixed(0)} Grad)`);
  me.setGameMode("Creative");
  const life0 = life(warden);
  warden.applyDamage(4, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(life0 - life(warden) > 0 && life0 - life(warden) <= 2.1, `seine Schale halbiert den Schlag (${(life0 - life(warden)).toFixed(1)} von 4)`);
  ok(fight.data.awake, "der Schlag weckt ihn");
  await wait(40);
  warden.teleport({ x: at.x + 5.5, y: at.y, z: at.z + 9.5 });
  const away = () => Math.hypot(warden.location.x - place.x, warden.location.z - place.z), far0 = away();
  ok(await until(() => away() < 2, 420, 10), `er geht heim (${far0.toFixed(1)} -> ${away().toFixed(1)} Blöcke vom Platz)`);
  ok(await until(() => !fight.data.awake, 260, 10), "dort ruht er wieder");
  // sein Splitter: ein Schlag im rechten Augenblick schickt ihn zurück
  me.setGameMode("Survival");
  me.addEffect("resistance", 600, { amplifier: 4, showParticles: false });
  warden.teleport({ x: at.x + 11.5, y: at.y, z: at.z + 0.5 });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: { x: at.x + 11.5, y: at.y + 1.6, z: at.z + 0.5 } });
  fight.start(fight.beast.arts.awaken, me);
  await until(() => fight.phase === "idle", 60, 2);
  const before = life(warden), shard = () => dimension.getEntities({ type: "kingdomsatwar:warden_shard" })[0];
  fight.start(fight.beast.arts.volley, me);
  let struck = 0, nearest = 99;
  for (let t = 0; t < 60; t++) {
    const flying = shard();
    if (flying) nearest = Math.min(nearest, Math.hypot(flying.location.x - me.location.x, flying.location.z - me.location.z));
    if (flying && t % 3 === 0) struck++, act("attack");
    await wait(1);
  }
  ok(struck > 0 && life(warden) < before, `der zurückgeschlagene Splitter trifft ihn (${before} -> ${life(warden).toFixed(1)}, ${struck} Schläge, nächster ${nearest.toFixed(1)})`);
  me.removeEffect("resistance");
  warden.remove();
  me.setGameMode("Creative");

  // --- Der Basilisk wird sichtbar zu Stein, und seinem Opfer wächst eine Kruste vom Bildrand herein
  const king = summon("basilisk", 10, 10);
  equal(king.getProperty("kingdomsatwar:stone"), 0, "der Basilisk hat zwei Häute");
  king.remove();
  me.setGameMode("Survival");
  petrify(me);
  await wait(2);
  equal(marked(me, "kaw:stein"), "s1000", "ganz versteinert: Die Kruste deckt fast alles zu");
  ok(await until(() => marked(me, "kaw:stein") === undefined, 120), "danach ist der Blick wieder frei");
}, { seconds: 150 });
