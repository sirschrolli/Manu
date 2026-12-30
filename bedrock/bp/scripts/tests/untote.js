// Die Zombies seit 2.0 (mobs/untote): Leben, Tempo und Gestalt, der Hieb mit Ausholen, ihre fünf eigenen Attacken, Taumeln, abgefallene Glieder, Kriechen und die Arten zu sterben.
import { InputPermissionCategory as Input, system, world } from "@minecraft/server";
import { afterDamage } from "../core/damage.js";
import { alive } from "../core/combat.js";
import { CLIPS, ROW } from "../data/untote.js";
import { FAMILIES } from "../data/combat.js";
import { ARTS, STYLE, fightOf } from "../mobs/fight.js";
import { holds, reaching } from "../mobs/untote/hands.js";
import { isBound } from "../mobs/untote/bound.js";
import { isFloored } from "../mobs/untote/floored.js";
import { lying } from "../mobs/untote/limbs.js";
import { ARM_L, ARM_R, HEAD, LEGS, hunt, zombieOf } from "../mobs/untote/body.js";
import { probe } from "./lib/probe.js";

const KINDS = ["zombie", "husk", "drowned", "zombie_villager_v2", "zombie_pigman"], M = id => `minecraft:${id}`;
const ADULT = { zombie_villager_v2: undefined, zombie_pigman: "spawn_adult" }, round = (n, k = 100) => Math.round(n * k) / k;
const say = (what, value) => console.warn(`[KAW] UNTOTE ${what}: ${JSON.stringify(value)}`);
const life = e => (e.isValid ? e.getComponent("minecraft:health").currentValue : 0);
const box = e => (e.isValid ? [round(e.getAABB().extent.x * 2), round(e.getAABB().extent.y * 2)] : null);
const zug = e => (e.isValid ? e.getProperty("kingdomsatwar:zug") % ROW : -1);

const log = [];
afterDamage("Probe Zombies", hit => void log.push({ tick: system.currentTick, to: hit.target.id, by: hit.attacker?.id, amount: round(hit.amount), cause: hit.cause }));

/** Ein Erwachsener ohne Temperament und ohne eigene Attacke, die von selbst käme. */
async function calm({ dimension, wait }, id, at, move = null) {
  let mob;
  for (let i = 0; i < 20; i++) {
    mob = dimension.spawnEntity(M(id), at, { initialPersistence: true, ...(id in ADULT ? (ADULT[id] ? { spawnEvent: ADULT[id] } : {}) : { spawnEvent: "minecraft:as_adult" }) });
    await wait(3);
    if (!mob.hasComponent("minecraft:is_baby")) break;
    mob.remove();
  }
  const f = fightOf(mob);
  f.leader = f.style.temper === "ANFUEHRER";
  f.setStyle({ temper: null, move, tempo: 1 });
  if (id !== "zombie_pigman") mob.runCommand("replaceitem entity @s slot.weapon.mainhand 0 air");      // (manche bringen ein Schwert mit, und mit einem Speer nehmen sie Anlauf)
  return { mob, f, z: zombieOf(f) };
}
const night = dimension => {
  world.setTimeOfDay(18000);
  dimension.setWeather("Clear");
};
async function hero({ player, wait }, name, at) {
  const { me, act } = await player({ name, at });
  me.addEffect("health_boost", 24000, { amplifier: 60, showParticles: false });
  await wait(2);
  me.getComponent("minecraft:health").resetToMaxValue();
  return { me, act };
}
const until = async (wait, what, ticks = 100) => {
  for (let i = 0; i < ticks; i++) {
    if (what()) return i;
    await wait(1);
  }
  return -1;
};

probe("Zombies: Leben, Gestalt, Tempo", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  const looks = {};
  for (const id of KINDS) {
    const { mob, f } = await calm(t, id, { x: at.x - 8.5, y: at.y, z: at.z - 8.5 });
    await wait(3);
    const whole = f.leader ? 92 : 80;                                         // (ein Anführer ist zäher)
    equal([life(mob), mob.getComponent("minecraft:health").effectiveMax], [whole, whole], `${id}: Leben`);
    ok(FAMILIES.UNTOTE.pool.length === 5 && f.familyName === "UNTOTE", `${id}: ${f.familyName} mit ${FAMILIES.UNTOTE.pool}`);
    mob.remove();
    const seen = [];
    for (let i = 0; i < 6; i++) {
      const one = dimension.spawnEntity(M(id), { x: at.x - 8.5, y: at.y, z: at.z - 8.5 });
      await wait(3);
      const child = one.hasComponent("minecraft:is_baby");
      if (child) ok(life(one) === 40 || life(one) === 48, `${id}: ein Kind hat ${life(one)} Leben`);           // (ein Anführer: 46, in Schritten von vier)
      seen.push([one.getProperty("kingdomsatwar:look") ?? null, child ? "Kind" : "", fightOf(one).style.move]);
      one.remove();
    }
    looks[id] = seen;
  }
  say("Gestalten", looks);
  // Tempo: drei Viertel von 2,28 Blöcken je Sekunde
  const { me } = await hero(t, "Untot1", { x: at.x + 13.5, y: at.y, z: at.z + 0.5 });
  const paces = {};
  for (const [what, change] of [["geht", () => undefined], ["kriecht", z => z.lose(LEGS)], ["gerufen", z => (hunt(me, 600), z.answer(me, 600))]]) {
    const { mob, z } = await calm(t, "zombie", { x: at.x - 12.5, y: at.y, z: at.z + 0.5 });
    change(z);
    let from, since;
    for (let i = 0; i < 500 && mob.isValid && paces[what] === undefined; i++) {
      const x = mob.location.x - at.x;
      if (from === undefined && x > -9) [from, since] = [x, i];
      if (from !== undefined && x > (what === "kriecht" ? -2 : 5)) paces[what] = round((x - from) / (i - since) * 20);
      await wait(1);
    }
    paces[`${what} Kasten`] = box(mob);
    if (mob.isValid) mob.remove();
  }
  say("Blöcke je Sekunde", paces);
  ok(paces.geht > 1.45 && paces.geht < 1.95, `gehen: ${paces.geht}`);
  ok(paces.kriecht > 0.6 && paces.kriecht < 1.1, `kriechen: ${paces.kriecht}`);
  ok(paces.gerufen > paces.geht * 1.25, `gerufen: ${paces.gerufen}`);
  equal(paces["kriecht Kasten"], [0.8, 0.68], "Kasten beim Kriechen");
}, { seconds: 150 });

probe("Zombies: der Hieb", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await hero(t, "Untot2", spot), found = {};
  for (const id of KINDS) {
    const { mob, z } = await calm(t, id, { x: spot.x + 1.4, y: spot.y, z: spot.z });
    if (id === "zombie_pigman") mob.applyDamage(1, { cause: "entityAttack", damagingEntity: me });
    const blows = [];
    log.length = 0;
    let last = 0;
    for (let i = 0; i < 160; i++) {
      const n = mob.getProperty("kingdomsatwar:zug");
      if (n && n !== last) blows.push([Object.keys(CLIPS).find(k => CLIPS[k][0] === n % ROW), system.currentTick]);
      last = n;
      if (i % 20 === 0) me.teleport(spot);
      await wait(1);
    }
    const hits = log.filter(h => h.to === me.id && h.by === mob.id), first = blows[0], hit = hits[0];
    found[id] = { blows: blows.map(([k]) => k), hits: hits.map(h => h.amount), after: hit && first ? hit.tick - first[1] : null };
    ok(blows.length >= 2 && hits.length >= 2, `${id}: ${blows.length} Hiebe, ${hits.length} Treffer`);
    ok(hit && first && hit.tick - first[1] >= 7 && hit.tick - first[1] <= 14, `${id}: trifft nach ${hit && first ? hit.tick - first[1] : "–"} Ticks`);
    ok(!z.prey || mob.isValid, id);
    mob.remove();
    me.getComponent("minecraft:health").resetToMaxValue();
  }
  say("Hiebe", found);
  // Wer beiseitegeht, während er ausholt, wird nicht getroffen
  const { mob } = await calm(t, "zombie", { x: spot.x + 1.4, y: spot.y, z: spot.z });
  log.length = 0;
  let dodged = 0;
  for (let i = 0; i < 200 && dodged < 3; i++) {
    if (zug(mob) && zug(mob) !== CLIPS.dreizack_wurf[0]) {
      me.teleport({ x: spot.x - 5, y: spot.y, z: spot.z });
      await wait(12);
      dodged++;
      me.teleport(spot);
      mob.teleport({ x: spot.x + 1.4, y: spot.y, z: spot.z });
      await wait(6);
    }
    await wait(1);
  }
  ok(dodged >= 2, `ausgewichen: ${dodged}`);
  equal(log.filter(h => h.to === me.id).length, 0, "Treffer trotz Ausweichens");
  mob.remove();
}, { seconds: 90 });

probe("Zombies: ihre Attacken", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  const spot = { x: at.x - 6.5, y: at.y, z: at.z + 0.5 }, { me, act } = await hero(t, "Untot3", spot), east = far => ({ x: spot.x + far, y: spot.y, z: spot.z });
  const run = async (name, far, id = "zombie") => {
    const one = await calm(t, id, east(far));
    one.mob.teleport(east(far), { rotation: { x: 0, y: 90 } });
    me.teleport(spot, { rotation: { x: 0, y: -90 } });
    me.getComponent("minecraft:health").resetToMaxValue();
    log.length = 0;
    one.f.start(ARTS[name], me);
    return one;
  };
  const taken = mob => log.filter(h => h.to === me.id && h.by === mob.id).map(h => h.amount);
  // Umwerfen
  let one = await run("TOPPLE", 2.3);
  ok(await until(wait, () => isFloored(me), 40) > 0, "Umwerfen: Er liegt nicht am Boden");
  const flatBox = box(one.mob), bound = isBound(me, "Umgeworfen");
  await wait(32);
  say("Umwerfen", { treffer: taken(one.mob), kasten: flatBox, danach: box(one.mob), steht: !isFloored(me), gebunden: [bound, isBound(me, "Umgeworfen")] });
  ok(taken(one.mob).length === 1 && taken(one.mob)[0] > 3, `Umwerfen: ${taken(one.mob)}`);
  equal(flatBox, [1.1, 0.68], "Umwerfen: Er liegt flach");
  await wait(14);
  equal(box(one.mob), [0.6, 1.9], "Umwerfen: Er steht wieder");
  ok(!isFloored(me) && !isBound(me, "Umgeworfen"), "Umwerfen: Der Spieler steht wieder auf");
  one.mob.remove();
  // Galle
  one = await run("BILE", 6, "husk");
  const pool = () => dimension.getEntities({ type: "kingdomsatwar:bile_puddle" })[0];
  ok(await until(wait, pool, 50) > 0, "Galle: keine Pfütze");
  const puddle = pool();
  await wait(45);
  const slowed = me.getEffect("slowness")?.amplifier;
  say("Galle", { treffer: taken(one.mob), pfuetze: puddle?.isValid ? [round(puddle.location.x - spot.x), round(puddle.location.z - spot.z), puddle.getProperty("kingdomsatwar:look")] : null, langsam: slowed });
  ok(taken(one.mob).length >= 2, `Galle: ${taken(one.mob)}`);
  ok(slowed >= 1, `Galle: Langsamkeit ${slowed}`);
  one.mob.remove();
  await wait(130);
  ok(!pool(), "Galle: Sie trocknet nicht ein");
  me.runCommand("effect @s clear slowness");
  // Armwurf
  one = await run("ARM_THROW", 9);
  one.f.style = { ...one.f.style, move: "ARM_THROW" };
  let flying;
  await until(wait, () => (flying ??= dimension.getEntities({ type: "kingdomsatwar:thrown_arm" })[0]), 60);
  await until(wait, () => log.some(h => h.to === me.id), 40);
  await wait(30);
  const arms = lying().map(({ limb, state }) => [round(limb.location.x - spot.x), round(limb.location.y - spot.y), state, limb.getProperty("kingdomsatwar:part")]);
  say("Armwurf", { flog: !!flying, treffer: taken(one.mob), fehlt: one.z.lost, liegt: arms, kann: one.f.style.move });
  ok(flying && taken(one.mob).length === 1, `Armwurf: ${taken(one.mob)}`);
  equal([one.z.lost, one.mob.getProperty("kingdomsatwar:lost")], [ARM_L, ARM_L], "Armwurf: Der Arm ist ab");
  ok(one.f.style.move !== "ARM_THROW", "Armwurf: Er lernt nichts Neues");
  ok(arms.length === 1 && arms[0][2] === 1 && Math.abs(arms[0][1]) < 0.3, `Armwurf: ${JSON.stringify(arms)}`);
  one.mob.remove();
  // Hände aus dem Boden: Sie halten fest, bis man auf sie einschlägt
  one = await run("GRAVE_HANDS", 7);
  one.f.global = Infinity;
  ok(await until(wait, () => holds(me), 50) > 0, "Hände: Sie greifen nicht");
  await wait(16);
  // (die Sperre setzt das Gerät durch: Einen Probenspieler hielte sie nicht)
  const stuck = [Input.LateralMovement, Input.Jump].map(what => me.inputPermissions.isPermissionCategoryEnabled(what)), pace = round(me.getComponent("minecraft:movement").currentValue, 1e3), hands = reaching()[0];
  for (let i = 0; i < 14 && hands?.hands.isValid && hands.sinks === undefined; i++) {
    act("attack", hands.hands.id);
    await wait(3);
  }
  say("Hände", { treffer: taken(one.mob), darf: stuck, tempo: pace, frei: !holds(me), rest: hands?.life });
  equal([stuck, pace], [[false, false], 0.01], "Hände: Er kommt vom Fleck");
  ok(taken(one.mob).length >= 1, "Hände: Sie zerren nicht");
  ok(!holds(me) && !isBound(me, "Hände aus dem Boden"), "Hände: Schläge befreien nicht");
  equal([Input.LateralMovement, Input.Jump].map(what => me.inputPermissions.isPermissionCategoryEnabled(what)), [true, true], "Hände: Er hängt noch immer fest");
  await wait(14);
  ok(!hands?.hands.isValid, "Hände: Sie sinken nicht zurück");
  one.mob.remove();
  // … und fällt der Zombie, lassen sie los
  one = await run("GRAVE_HANDS", 7);
  await until(wait, () => holds(me), 50);
  one.mob.applyDamage(500, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(!holds(me), "Hände: Sie halten noch, obwohl der Zombie fiel");
  await wait(70);
  // Die Horde
  one = await run("HORDE", 9);
  one.mob.remove();
  dimension.runCommand(`fill ${at.x + 6} ${at.y} ${at.z - 16} ${at.x + 6} ${at.y + 3} ${at.z + 12} stone`);
  const others = [];
  for (const z of [-6, 0, 5]) others.push(await calm(t, "zombie", { x: at.x + 12.5, y: at.y, z: at.z + z + 0.5 }));
  one = await calm(t, "zombie", east(8), "HORDE");
  await wait(20);
  const before = others.map(({ mob }) => mob.location);
  me.teleport(spot);
  one.f.start(ARTS.HORDE, me);
  await wait(20);
  const heard = others.map(({ z }) => !!z.hurry);
  await wait(110);
  const moved = others.map(({ mob }, i) => (mob.isValid ? round(Math.hypot(mob.location.x - before[i].x, mob.location.z - before[i].z), 10) : -1));
  say("Horde", { hören: heard, unterwegs: moved, tag: me.hasTag("kaw_beute") });
  equal(heard, [true, true, true], "Horde: Wer hört den Ruf?");
  ok(moved.filter(n => n > 3).length >= 2, `Horde: ${moved}`);
  await wait(110);
  equal(others.filter(({ z }) => z.hurry).length, 0, "Horde: Sie eilen noch immer");
  ok(!me.hasTag("kaw_beute"), "Horde: Der Spieler gilt noch als Beute");
}, { seconds: 120 });

probe("Zombies: Treffer und Tod", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await hero(t, "Untot4", spot);
  me.addEffect("resistance", 24000, { amplifier: 4, showParticles: false });
  const strike = (mob, amount, cause = "entityAttack") => mob.applyDamage(amount, { cause, damagingEntity: me }), east = far => ({ x: spot.x + far, y: spot.y, z: spot.z });
  // Taumeln: von vorn, von hinten, von der Seite
  const reels = {};
  for (const [what, yaw] of [["vorn", 90], ["hinten", -90], ["rechts", 0], ["links", 180]]) {
    // (sobald er mich bemerkt, dreht er sich um: dann noch einmal)
    for (let i = 0, turned = 99; i < 8 && turned > 20; i++) {
      const { mob } = await calm(t, "zombie", east(3));
      mob.teleport(east(3), { rotation: { x: 0, y: yaw } });
      strike(mob, 5);
      turned = Math.abs(((mob.getRotation().y - yaw + 540) % 360) - 180);
      await wait(2);
      const n = zug(mob);
      reels[what] = Object.keys(CLIPS).find(k => CLIPS[k][0] === n);
      mob.remove();
    }
  }
  say("taumelt", reels);
  equal(Object.values(reels), ["taumelt_vorn", "taumelt_hinten", "taumelt_rechts", "taumelt_links"], "Taumeln");
  // Was ihnen abfällt: über viele, und keiner verliert den Arm mit der Waffe
  const lost = { arme: 0, beine: 0, bewaffnet: 0 }, N = 24;
  for (let round_ = 0; round_ < 3; round_++) {
    const herd = [];
    for (let i = 0; i < N / 3; i++) {
      const one = await calm(t, "zombie", { x: at.x - 12.5 + i * 3, y: at.y, z: at.z + 9.5 });
      one.mob.runCommand(`replaceitem entity @s slot.weapon.mainhand 0 ${i % 2 ? "iron_sword" : "air"}`);
      one.mob.runCommand("replaceitem entity @s slot.armor.head 0 air");
      herd.push({ ...one, sword: i % 2 === 1 });
    }
    await wait(2);
    for (const { mob } of herd) strike(mob, 40);                                  // auf die Hälfte
    await wait(14);
    for (const { mob, sword } of herd) {
      const n = mob.getProperty("kingdomsatwar:lost");
      if (n & (ARM_L | ARM_R)) lost.arme++;
      if (sword && n & ARM_R) lost.bewaffnet++;
    }
    for (const { mob } of herd) strike(mob, 20);                                  // auf ein Viertel
    await wait(14);
    for (const { mob } of herd) if (mob.getProperty("kingdomsatwar:lost") & LEGS) lost.beine++;
    if (round_ === 0) say("ein Rudel", herd.map(({ mob }) => [life(mob), mob.getProperty("kingdomsatwar:lost"), box(mob)?.join("x")]));
    for (const { mob } of herd) mob.remove();
    await wait(2);
  }
  say("abgefallen", { von: N, ...lost, liegen: lying().length });
  ok(lost.arme >= 5 && lost.arme <= 20, `Arme: ${lost.arme} von ${N}`);
  ok(lost.beine >= 4 && lost.beine <= 19, `Beine: ${lost.beine} von ${N}`);
  equal(lost.bewaffnet, 0, "Arm mit der Waffe");
  ok(lying().length <= 24, `${lying().length} Glieder`);
  // Sterben
  const ends = {}, deaths = [];
  const hears = world.afterEvents.entityDie.subscribe(({ deadEntity, damageSource }) => void deaths.push({ id: deadEntity.id, by: damageSource.damagingEntity?.id, tick: system.currentTick }));
  const orbs = () => dimension.getEntities({ type: "minecraft:xp_orb", location: spot, maxDistance: 24 }).length;
  for (const id of KINDS) {
    const { mob } = await calm(t, id, east(2.5)), name = mob.id, since = system.currentTick;
    log.length = 0;
    strike(mob, 500);
    await wait(2);
    // Wer auf Treffer hört, erfährt den letzten, wenn er fällt – mit dem, was er war – und danach nichts mehr
    equal(log.filter(h => h.to === name).map(h => [h.by === me.id, h.amount >= 80 && h.amount <= 500, h.cause]), [[true, true, "entityAttack"]], `${id}: der letzte Treffer`);
    const n = zug(mob), end = Object.keys(CLIPS).find(k => CLIPS[k][0] === n), stands = mob.isValid && !alive(mob), at0 = mob.isValid ? mob.location : undefined;
    log.length = 0;
    await wait(10);
    strike(mob, 50);
    await wait(12);
    const slid = mob.isValid ? round(Math.hypot(mob.location.x - at0.x, mob.location.z - at0.z)) : -1, fell = mob.isValid ? box(mob) : null;
    const gone = await until(wait, () => deaths.some(d => d.id === name), 60), dead = deaths.find(d => d.id === name);
    ends[id] = { end, stands, slid, fell, ticks: dead ? dead.tick - since : null, by: dead?.by === me.id, hits: log.filter(h => h.by === name).length };
    ok(/^tod_/.test(end ?? ""), `${id}: fällt mit ${end}`);
    ok(stands && gone >= 0, `${id}: ${JSON.stringify(ends[id])}`);
    ok(dead && dead.tick - since >= 38 && dead.tick - since <= 62, `${id}: tot nach ${dead ? dead.tick - since : "–"} Ticks`);
    ok(dead?.by === me.id, `${id}: Wer ihn erschlug, ist nicht mehr bekannt`);
    equal(ends[id].hits, 0, `${id}: schlägt noch im Fallen`);
    equal(log.filter(h => h.to === name).map(h => h.amount), [], `${id}: Treffer, nachdem er schon fiel`);
    await wait(3);
  }
  await wait(10);
  say("Tode", ends);
  ok(orbs() > 0, "keine Erfahrung");
  // Kopflos nur ohne Helm; ein Kriechender stirbt im Kriechen; Kinder fallen auch
  const kinds = {};
  for (let i = 0; i < 26; i++) {
    const { mob, z } = await calm(t, "zombie", { x: at.x - 13 + i, y: at.y, z: at.z - 9.5 });
    if (i % 5 === 4) z.lose(LEGS);
    strike(mob, 100);                                                             // (ein Anführer hat 92)
    await wait(2);
    const end = Object.keys(CLIPS).find(k => CLIPS[k][0] === zug(mob));
    kinds[end] = (kinds[end] ?? 0) + 1;
    if (end === "tod_kopf") ok(mob.getProperty("kingdomsatwar:lost") & HEAD, "ohne Kopf, aber er sitzt noch");
  }
  say("Arten", kinds);
  ok(Object.keys(kinds).length >= 4 && kinds.tod_kriecht === 5, `Arten zu sterben: ${JSON.stringify(kinds)}`);
  await wait(70);
  equal(dimension.getEntities({ type: "minecraft:zombie", location: spot, maxDistance: 30 }).length, 0, "Es liegen noch welche herum");
  world.afterEvents.entityDie.unsubscribe(hears);
}, { seconds: 120 });

probe("Zombies: aus einer älteren Welt", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  // So kommt einer herein, den es schon vor 2.0 gab: mit einer Attacke, die Zombies nicht mehr haben, halbem Leben und ohne Gestalt
  const { mob } = await calm(t, "zombie", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  mob.setDynamicProperty("kaw:untot", undefined);
  mob.runCommand("effect @s clear health_boost");
  await wait(2);
  mob.setDynamicProperty(STYLE, JSON.stringify({ temper: "ZAEH", move: "LUNGE", tempo: 1 }));
  const { fights, Fight } = await import("../mobs/fight.js");
  fights.delete(mob.id);
  const f = new Fight(mob);
  fights.set(mob.id, f);
  await wait(4);
  say("alt", { leben: [life(mob), mob.getComponent("minecraft:health").effectiveMax], kann: f.style.move });
  equal([life(mob), mob.getComponent("minecraft:health").effectiveMax], [80, 80], "Leben");
  ok(FAMILIES.UNTOTE.pool.includes(f.style.move), `Er kann noch ${f.style.move}`);
  mob.remove();
  // Hielt die Welt an, während einer fiel, ist es beim nächsten Laden um ihn geschehen
  const { mob: falling } = await calm(t, "husk", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  falling.setDynamicProperty("kaw:faellt", "1");
  fights.delete(falling.id);
  fights.set(falling.id, new Fight(falling));
  await wait(30);
  ok(!falling.isValid || !alive(falling) || life(falling) <= 0, "Ein Gefallener steht wieder auf");
});

probe("Zombies: Kinder, Dreizack, Sonne", async t => {
  const { ok, equal, dimension, at, wait } = t;
  night(dimension);
  const spot = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { me } = await hero(t, "Untot5", spot);
  // Ein Kind: halb so viel Leben, ihm fällt nichts ab, es taumelt nicht, und keine der Attacken – aber es schlägt zu und fällt wie die Großen
  const child = dimension.spawnEntity("minecraft:zombie", { x: spot.x + 6, y: spot.y, z: spot.z }, { spawnEvent: "minecraft:as_baby" });
  await wait(4);
  const f = fightOf(child), z = zombieOf(f);
  ok([40, 48].includes(life(child)), `Kind: ${life(child)} Leben`);
  child.applyDamage(28, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  equal([child.getProperty("kingdomsatwar:lost"), z.stiff, z.ready], [0, 0, false], "Kind: abgefallen, taumelt, kann");
  log.length = 0;
  await until(wait, () => log.some(h => h.by === child.id && h.to === me.id), 160);
  ok(log.some(h => h.by === child.id && h.to === me.id), "Kind: Es trifft nie");
  child.applyDamage(200, { cause: "entityAttack", damagingEntity: me });
  await wait(3);
  ok(child.isValid && zug(child) >= CLIPS.tod_vorn[0], `Kind: fällt mit ${zug(child)}`);
  await wait(70);
  ok(!child.isValid || life(child) <= 0, "Kind: liegt noch da");
  // Zombies bleiben langsam: Temperament und Raserei ändern an ihrem Tempo nur halb so viel wie bei anderen Monstern
  const wild = await calm(t, "zombie", { x: at.x - 10.5, y: at.y, z: at.z - 10.5 }), legs = () => wild.mob.getComponent("minecraft:movement"), share = () => round(legs().currentValue / legs().defaultValue, 1e3);
  const pace = [share()];
  wild.f.setStyle({ temper: "UNGESTUEM", move: null, tempo: 1 });
  pace.push(share());
  wild.f.setStyle({ temper: "RASEND", move: null, tempo: 1 });
  wild.f.frenzy();
  pace.push(share());
  equal(pace, [1, 1.075, 1.15], "Tempo: ruhig, ungestüm, rasend");
  wild.mob.remove();
  // Ein Ertrunkener mit Dreizack wirft ihn – und das sieht man
  me.teleport({ x: at.x - 8.5, y: at.y, z: at.z + 0.5 });
  const sailor = dimension.spawnEntity("minecraft:drowned", { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { spawnEvent: "minecraft:as_ranged_adult" });
  await wait(3);
  fightOf(sailor).setStyle({ temper: null, move: null, tempo: 1 });
  sailor.runCommand("replaceitem entity @s slot.weapon.mainhand 0 trident");
  let threw = 0;
  await until(wait, () => {
    threw += zug(sailor) === CLIPS.dreizack_wurf[0] ? 1 : 0;
    return threw > 2;
  }, 200);
  ok(threw > 2, `Dreizack: ${threw}`);
  sailor.remove();
  // In der Sonne brennt er, die Mumie nicht
  world.setTimeOfDay(6000);
  const day = [];
  for (const id of ["zombie", "husk"]) {
    const { mob } = await calm(t, id, { x: at.x + 8.5, y: at.y, z: at.z - 8.5 });
    mob.runCommand("replaceitem entity @s slot.armor.head 0 air");
    await wait(60);
    day.push(!!mob.getComponent("minecraft:onfire"));
    mob.remove();
  }
  equal(day, [true, false], "Wer brennt in der Sonne?");
  night(dimension);
}, { seconds: 90 });
