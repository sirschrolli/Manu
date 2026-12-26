// Gegenprobe zu den Monstern (docs/abdeckung/gegenprobe_be_kampf.md): was beim Vergleich mit der Java-Mod, Satz für Satz, gefehlt hatte.
import { Potions, system } from "@minecraft/server";
import { marked } from "../core/screen.js";
import { leaderOf, rideOut } from "../mobs/beasts/centaur.js";
import { isFound } from "../mobs/beasts/fae.js";
import { ARTS, fightOf } from "../mobs/fight.js";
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

  // --- Ein geworfener Eisbrocken lässt sein Opfer frieren (trifft er nicht, weil es einen Schritt tat: noch einmal)
  let chill = 0;
  for (let i = 0; i < 4 && !chill; i++) {
    const cow = summon("minecraft:cow", 6, 0);
    await wait(10);
    cow.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 0.5 });
    const chunk = summon("ice_chunk", 3, 0), flight = chunk.getComponent("minecraft:projectile");
    chunk.teleport({ x: at.x + 4, y: at.y + 0.8, z: at.z + 0.5 });
    flight.owner = me;
    flight.shoot({ x: 1.2, y: 0, z: 0 });
    await until(() => coldness(cow) > 0, 30, 1);
    chill = coldness(cow);
    for (const e of [cow, chunk]) if (e.isValid) e.remove();
  }
  ok(chill > 0, `der Getroffene friert (${chill.toFixed(2)})`);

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

  // --- Ein Ghast stirbt an seinem eigenen Feuerball, auch an dem aus einem Fächer
  me.setGameMode("Survival");
  me.addEffect("resistance", 1200, { amplifier: 4, showParticles: false });
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, ghast = summon("minecraft:ghast", 13, 0), face2 = mob => mob.isValid && me.teleport(spot, { facingLocation: { ...mob.location, y: mob.location.y + 2.4 } });
  ghast.teleport({ x: at.x + 13.5, y: at.y + 2, z: at.z + 0.5 });
  await wait(12);
  let volleys = 0;
  while (ghast.isValid && volleys < 9) {
    volleys++;
    ghast.teleport({ x: at.x + 13.5, y: at.y + 2, z: at.z + 0.5 });
    face2(ghast);
    await wait(2);
    if (!ghast.isValid) break;                                     // (der letzte zurückgeschlagene Ball traf ihn gerade eben)
    const smoky = fightOf(ghast);
    smoky.start(ARTS.VOLLEY, me);
    for (let t = 0; t < 80 && ghast.isValid && smoky.phase !== "idle" || t < 40 && ghast.isValid; t += 2) {
      face2(ghast);
      await act("attack");
    }
  }
  ok(!ghast.isValid || life(ghast) <= 0, `der Ghast stirbt am zurückgeschlagenen Feuerball (nach ${volleys} Fächern)`);
  if (ghast.isValid) ghast.remove();
  dimension.runCommand(`fill ${x0 - 16} ${y} ${z0 - 16} ${x0 + 16} ${y} ${z0 + 16} stone`);
  dimension.runCommand(`fill ${x0 - 16} ${y + 1} ${z0 - 16} ${x0 + 16} ${y + 4} ${z0 + 16} air replace fire`);

  // --- Der Schattenpirscher: ohne Gegner durchscheinend, auf der Jagd fast unsichtbar, angesehen ganz da
  const stalker = summon("shade_stalker", 12, 0), sight = () => (stalker.isValid ? stalker.getProperty("kingdomsatwar:sight") : -1);
  me.teleport(spot, { facingLocation: { x: at.x - 12, y: at.y + 1.6, z: at.z + 0.5 } });
  ok(await until(() => sight() === 1, 60, 2), `im Rücken fast unsichtbar (${sight()})`);
  for (let t = 0; t < 30 && sight() !== 2; t++) me.teleport(spot, { facingLocation: { ...stalker.location, y: stalker.location.y + 1.2 } }), await wait(2);
  equal(sight(), 2, "wer ihn ansieht, sieht ihn ganz");
  me.setGameMode("Creative");
  ok(await until(() => sight() === 0, 80, 2), `ohne Gegner durchscheinend (${sight()})`);
  stalker.remove();

  // --- Der Rissjäger weicht jedem zweiten Geschoss aus und steht gleich darauf hinter dem Schützen (von nahem springt er sonst nie: Reichweite ab sechs Blöcken)
  me.setGameMode("Survival");
  const hound = summon("rift_hound", 4, 0);
  await until(() => fightOf(hound)?.lastFoe, 60, 2);
  let shots = 0, dodged = false;
  for (; shots < 24 && !dodged && hound.isValid; shots++) {
    const { phase, next } = fightOf(hound), here = hound.location, was = life(hound);
    if (phase !== "idle" || next.phase > system.currentTick + 60) {
      await wait(10);
      continue;
    }
    const arrow = dimension.spawnEntity("minecraft:arrow", { x: here.x, y: here.y + 2.6, z: here.z }), flight = arrow.getComponent("minecraft:projectile");
    flight.owner = me;
    flight.shoot({ x: 0, y: -1.6, z: 0 });
    for (let t = 0; t < 8 && !dodged; t++) await wait(1), (dodged = fightOf(hound)?.art?.name === "phase" && life(hound) >= was);
    if (arrow.isValid) arrow.remove();
  }
  ok(dodged, `der Rissjäger springt vor dem Pfeil davon (nach ${shots} Schüssen)`);
  if (hound.isValid) hound.remove();
  me.removeEffect("resistance");
  me.setGameMode("Creative");

  // --- Der Hai jagt Fische, wenn sonst niemand schwimmt
  const pool = [x0 + 2, y + 1, z0 + 2, x0 + 15, y + 6, z0 + 15];
  dimension.runCommand(`fill ${pool.join(" ")} glass`);
  dimension.runCommand(`fill ${x0 + 3} ${y + 1} ${z0 + 3} ${x0 + 14} ${y + 6} ${z0 + 14} water`);
  await wait(4);
  const shark = summon("shark", 5, 5), cod = summon("minecraft:cod", 11, 11);
  for (const mob of [shark, cod]) mob.teleport({ ...mob.location, y: at.y + 2 });
  ok(await until(() => !cod.isValid || life(cod) <= 0, 1200, 10), `der Hai fängt den Fisch (${cod.isValid ? life(cod) : "gefressen"})`);
  if (cod.isValid) cod.remove();
  // … und eine Tritonwache hält ihn vom Dorf fern, auch wenn er noch niemandem etwas getan hat
  const guard = summon("triton", 11, 11), fit = life(shark);
  guard.teleport({ ...guard.location, y: at.y + 2 });
  ok(await until(() => !shark.isValid || life(shark) < fit, 400, 10), `die Tritonwache greift den Hai von selbst an (${fit} -> ${shark.isValid ? life(shark).toFixed(1) : "tot"})`);
  if (guard.isValid) guard.remove();
  if (shark.isValid) shark.remove();
  dimension.runCommand(`fill ${pool.join(" ")} air`);

  // --- Unsere Untoten: Heilung verletzt sie, was Lebende verletzt, heilt sie, Gift und Regeneration berühren sie nicht (ein Räuber ist ein Lebender)
  const feels = async (name, effect, amplifier = 0) => {
    const mob = summon(name, 8, 8);
    await wait(8);
    const body = mob.getComponent("minecraft:health");
    body.setCurrentValue(body.effectiveMax * 0.6);
    await wait(2);
    const was = life(mob);
    mob.addEffect(effect, effect.startsWith("instant") ? 1 : 80, { amplifier });
    await wait(effect.startsWith("instant") ? 6 : 60);
    const change = life(mob) - was;
    if (mob.isValid) mob.remove();
    return Math.round(change);
  };
  for (const [name, wanted] of [["grave_warden", [-6, 4, -12, 0, 0]], ["crypt_crawler", [-6, 4, -12, 0, 0]], ["bandit", [4, -6, 8, true, true]]]) {
    const out = [await feels(name, "instant_health"), await feels(name, "instant_damage"), await feels(name, "instant_health", 1)];
    const slowly = [await feels(name, "regeneration", 1), await feels(name, "poison", 1)];
    equal([...out, ...slowly.map((n, i) => (wanted[3 + i] === true ? n !== 0 : n))], wanted, `${name}: Heilung, Schaden, starke Heilung, Regeneration, Gift (${[...out, ...slowly]})`);
  }
  // … auch aus einem geworfenen Trank
  const ghoul = summon("grave_warden", 3, 0), belt = me.getComponent("minecraft:equippable");
  await wait(8);
  const whole = life(ghoul);
  me.setGameMode("Survival");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: { ...ghoul.location, y: ghoul.location.y + 1 } });
  belt.setEquipment("Mainhand", Potions.resolve("minecraft:healing", "ThrownSplash"));
  await wait(2);
  await act("use", me.selectedSlotIndex);
  ok(await until(() => life(ghoul) < whole, 60, 2), `ein Heiltrank verletzt ihn (${whole} -> ${life(ghoul).toFixed(1)}, ${belt.getEquipment("Mainhand")?.typeId ?? "geworfen"})`);
  if (ghoul.isValid) ghoul.remove();
  belt.setEquipment("Mainhand", undefined);
  me.setGameMode("Creative");

  // --- Yeti, Mammut und Schneeleopard gehen auf Pulverschnee, ein Rind sinkt ein
  dimension.runCommand(`fill ${x0 + 2} ${y + 1} ${z0 + 2} ${x0 + 14} ${y + 2} ${z0 + 14} powder_snow`);
  await wait(4);
  const depth = [];
  for (const name of ["yeti", "mammoth", "snow_leopard", "minecraft:cow"]) {
    const mob = summon(name, 8, 8);
    mob.teleport({ x: at.x + 8.5, y: at.y + 2.02, z: at.z + 8.5 });
    await wait(30);
    depth.push(mob.isValid ? mob.location.y - at.y > 1.9 : `${name} fort`);
    if (mob.isValid) mob.remove();
  }
  equal(depth, [true, true, true, false], "Yeti, Mammut und Schneeleopard sinken im Pulverschnee nicht ein");
  dimension.runCommand(`fill ${x0 + 2} ${y + 1} ${z0 + 2} ${x0 + 14} ${y + 2} ${z0 + 14} air`);

  // --- Greift der Moorschlurfer zu, dann statt eines Hiebs
  me.setGameMode("Survival");
  // (er steht zu weit weg, um von selbst zu schlagen, und kommt nicht vom Fleck)
  const mud = summon("mire_shambler", 4, 0), body = me.getComponent("minecraft:health"), stuck = () => {
    mud.teleport({ x: at.x + 4.7, y: at.y, z: at.z + 0.5 });
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  };
  mud.addEffect("slowness", 1200, { amplifier: 200, showParticles: false });
  await wait(6);
  const mire = fightOf(mud);
  // (ohne eigenen Kampfstil: Sonst stampft er manchmal auf, statt zu greifen – das kostet achtzehn von zwanzig Leben, einen Starken mehr –, und nach einem Toten greift niemand)
  mire.setStyle({ temper: null, move: null, tempo: 1 });
  let gripped = false, blows = 0, lost = 0;
  for (let i = 0; i < 40 && !gripped; i++) {
    if (mire.phase !== "idle") {
      await wait(10);
      continue;
    }
    mire.next.grasp = 0;
    mire.next.throwing = system.currentTick + 400;
    stuck();
    await wait(12);
    body.resetToMaxValue();
    me.applyDamage(3, { cause: "entityAttack", damagingEntity: mud });
    await wait(2);
    lost = body.effectiveMax - body.currentValue;
    // (blieb der Hieb aus, darf sich der Griff einen Augenblick Zeit lassen)
    for (let t = 0; t < 10 && lost === 0 && mire.art?.name !== "grasp"; t++) await wait(1);
    gripped = mire.art?.name === "grasp";
    if (!gripped) blows++;
    await wait(gripped ? 0 : 10);
  }
  ok(gripped && lost === 0, `der Moorschlurfer greift zu, statt zu schlagen (nach ${blows} Hieben, dabei ${lost.toFixed(1)} Schaden)`);
  if (mud.isValid) mud.remove();
  me.setGameMode("Creative");
  body.resetToMaxValue();

  // --- Der Basilisk wird sichtbar zu Stein, und seinem Opfer wächst eine Kruste vom Bildrand herein
  const king = summon("basilisk", 10, 10);
  equal(king.getProperty("kingdomsatwar:stone"), 0, "der Basilisk hat zwei Häute");
  king.remove();
  me.setGameMode("Survival");
  petrify(me);
  await wait(2);
  equal(marked(me, "kaw:stein"), "s1000", "ganz versteinert: Die Kruste deckt fast alles zu");
  ok(await until(() => marked(me, "kaw:stein") === undefined, 120), "danach ist der Blick wieder frei");
}, { seconds: 330 });
