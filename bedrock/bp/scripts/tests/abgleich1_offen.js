// Was beim Abgleich mit Java (26.12.) zuerst nur gerechnet war: Rüstungsbrecher an Bossen und an der Axt eines Soldaten, der Sturzhieb mit dem Streitkolben gegen einen Boss,
// das Saatkorn, wenn eine Siedlung nachholt, und ein Waldbrand im Regen.
import { ItemStack, world } from "@minecraft/server";
import { armored } from "../boss/core/health.js";
import { summonBoss } from "../boss/core/index.js";
import { rescale } from "../boss/core/party.js";
import { gauge, through } from "../core/armor.js";
import { hurt } from "../core/combat.js";
import { onDamage } from "../core/damage.js";
import { job } from "../core/time.js";
import { enchant } from "../craft/enchant.js";
import { nextStart } from "../events/calendar.js";
import { raining } from "../events/weather.js";
import { forgetBlazes, forgetShelter, strikeAt } from "../events/wildfire.js";
import { fightOf } from "../mobs/fight.js";
import { run } from "../town/catchup.js";
import { spawnCitizen } from "../town/citizens.js";
import { cropsOf, SEEDS } from "../town/jobs/farmer.js";
import { now, today } from "../town/state.js";
import { containerAt, countItem, houseChest, stirred } from "../town/storage.js";
import { gearOf } from "../war/army/gear.js";
import { dismiss, raise as enlist } from "../war/army/men.js";
import { stage, steel } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const round = v => Math.round(v * 1000) / 1000;

/** Jeder Hieb auf dieses Wesen ist genau zwölf Punkte wert, ehe seine Rüstung kommt. */
let fixed;
onDamage("Probe: genau zwölf Punkte", 99, hit => void (hit.target.id === fixed && gauge(hit, 12)));
const axe = level => (level ? enchant(new ItemStack("minecraft:iron_axe"), "armor_breaker", level) : new ItemStack("minecraft:iron_axe"));

probe("abgleich1_brecher", async ({ ok, player, dimension, wait }) => {
  const place = await stage(dimension, { x: 8600, size: 24 }), { me } = await player({ at: { x: place.at.x + 7, y: place.at.y, z: place.at.z } }), hand = me.getComponent("minecraft:equippable"), body = steel(me);
  const cost = async (entity, life, strike) => {
    await wait(27);                                                 // (so lange holt man in Java mit einer Axt aus; wer früher zuschlägt, trifft einen Boss schwächer: boss/core/swing.js)
    body.heal();
    const before = life.currentValue;
    fixed = entity.id;
    strike();
    fixed = undefined;
    return before - life.currentValue;
  };
  // Bosse: Ihre Rüstung hält je Stufe zwölf von hundert des Schadens weniger ab; auch ein Sturzhieb muss hindurch
  for (const name of ["crypt_king", "fire_dragon_boss"]) {
    const boss = summonBoss(`kingdomsatwar:${name}`, dimension, place.at, { home: place.at, awaken: false, target: me });
    if (!boss.fighting) boss.begin();
    rescale(boss, true, 1);
    const { armor, toughness } = boss.body, lost = {}, blow = (cause = "entityAttack") => () => boss.entity.applyDamage(5, { cause, damagingEntity: me });
    const calm = () => {
      if (boss.attack) boss.endAttack();
      boss.idle = 1e6;
      boss.fury?.hold(1e6);
      boss.data.hazard = 1e6;
    };
    for (const level of [0, 1, 3]) {
      calm();
      hand.setEquipment("Mainhand", axe(level));
      lost[level] = await cost(boss.entity, boss.health, blow()) * boss.tough;
    }
    hand.setEquipment("Mainhand");
    calm();
    lost.sturz = await cost(boss.entity, boss.health, blow("maceSmash")) * boss.tough;
    const want = level => armored(12, armor, toughness, 0.12 * level), zone = lost[0] / want(0);
    say(`${name} (Rüstung ${armor}, Härte ${toughness}): Rüstungsbrecher 0, 1, 3 kosten`, [0, 1, 3].map(level => round(lost[level])), "Java", [0, 1, 3].map(level => round(want(level) * zone)), "Trefferzone", round(zone), "Sturzhieb", round(lost.sturz));
    for (const level of [1, 3]) ok(Math.abs(lost[level] - want(level) * zone) < 0.03 * want(level) * zone, `${name}, Rüstungsbrecher ${level}: ${round(lost[level])} statt ${round(want(level) * zone)}`);
    ok(Math.abs(lost.sturz - lost[0]) < 0.03 * lost[0], `${name}: Der Sturzhieb kostet ${round(lost.sturz)}, ein Hieb ${round(lost[0])}`);
    boss.leave();
    await wait(4);
  }
  // Ein Soldat mit derselben Axt gegen einen gepanzerten Höhlentroll (sechs Punkte von Natur, zehn aus dem Dungeon)
  world.setTimeOfDay(18000);
  const { at } = place, troll = dimension.spawnEntity("kingdomsatwar:cave_troll", { x: at.x + 10, y: at.y, z: at.z + 10 }), life = troll.getComponent("minecraft:health");
  troll.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: 0, armor: 10 }));
  troll.addEffect("slowness", 600, { amplifier: 200, showParticles: false });
  const knight = enlist(me, "knight", dimension, { x: at.x - 10, y: at.y, z: at.z - 10 });
  await wait(12);
  fightOf(troll)?.setStyle({ temper: null, move: null, tempo: 1 });
  for (const level of [0, 3]) {
    knight.me.w = gearOf(axe(level));
    const lost = await cost(troll, life, () => hurt(troll, 5, knight.entity)), due = 12 * (1 - Math.max(0, 1 - through(12, 16, 0) - 0.12 * level));
    say("Soldat, Rüstungsbrecher", level, "gegen sechzehn Punkte Rüstung kostet", round(lost), "Java", round(due));
    ok(Math.abs(lost - due) <= 0.03 * due + 0.02, `Soldat, Rüstungsbrecher ${level}: ${round(lost)} statt ${round(due)}`);
  }
  dismiss(knight.me);
  if (troll.isValid) troll.remove();
  world.setTimeOfDay(6000);
  place.clean();
}, { seconds: 150 });

/** Beim Nachholen legt der Bauer von jeder Ernte ein Saatkorn zurück in die Erde, wie bei der Arbeit: Ins Lager kommt nur, was übrig bleibt. */
probe("abgleich1_saatkorn", async ({ ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(5000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } }), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  storage(town, dimension, { x: at.x + 2, y: at.y, z: at.z }, [["oak_log", 64], ["bread", 64], ["bread", 64], ["bread", 64], ["bread", 64]]);
  const field = await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 9] }, wait), farmer = spawnCitizen(town, "farmer");
  farmer.fed = today();
  await wait(30);
  const crops = [...new Set(cropsOf(field).map(c => c.piece.id))], tools = world.getLootTableManager(), hoe = new ItemStack("minecraft:iron_hoe"), goods = {};
  // was eine reife Pflanze im Mittel hergibt, und was nach dem Nachsäen davon bleibt
  for (const id of crops) {
    const c = cropsOf(field).find(one => one.piece.id === id), state = c.piece.permutation(0), ripe = state.withState(state.getState("growth") === undefined ? "kaw:age" : "growth", 7), seed = SEEDS[id], sum = { all: 0, left: 0, other: {} };
    for (let i = 0; i < 600; i++) {
      const loot = tools.generateLootFromBlockPermutation(ripe, hoe) ?? [], seeds = loot.filter(stack => stack.typeId === seed).reduce((n, stack) => n + stack.amount, 0);
      sum.all += seeds / 600;
      sum.left += Math.max(0, seeds - 1) / 600;
      for (const stack of loot) if (stack.typeId !== seed) sum.other[stack.typeId] = (sum.other[stack.typeId] ?? 0) + stack.amount / 600;
    }
    goods[id] = { seed, ...sum };
  }
  // (was niemand dringend braucht, liegt in der Truhe des Felds)
  const chest = containerAt(dimension, houseChest(town, field)), kept = id => Array.from({ length: chest.size }, (_, i) => chest.getItem(i)).reduce((n, stack) => n + (stack?.typeId === id ? stack.amount : 0), 0);
  const count = id => (stirred(town), countItem(town, id) + kept(id)), before = Object.fromEntries(crops.flatMap(id => [goods[id].seed, ...Object.keys(goods[id].other)]).map(id => [id, count(id)]));
  for (let i = 0; i < 12; i++) await new Promise(resolve => job((function* () { resolve(yield* run(town, now() - 24000, now())); })()));
  // wie oft er erntete, sagt der Weizen: ein Bündel je Ernte (bei Möhren und Kartoffeln ist die Frucht selbst die Saat)
  const beds = id => cropsOf(field).filter(c => c.piece.id === id).length, gained = id => count(id) - before[id], rate = gained("minecraft:wheat") / beds("minecraft:wheat");
  ok(rate * beds("minecraft:wheat") > 40, `nur ${gained("minecraft:wheat")} Bündel Weizen`);
  for (const id of crops) {
    const { seed, all, left } = goods[id], harvests = rate * beds(id), each = gained(seed) / harvests;
    say(`Saatkorn, ${id}: je Ernte fallen im Mittel`, round(all), "Samen, nach dem Säen bleiben", round(left), "– nachgeholt", gained(seed), "aus rund", Math.round(harvests), "Ernten, je Ernte", round(each));
    ok(Math.abs(each - left) < 0.25 * left + 0.15 && each < all - 0.4, `${id}: ${round(each)} Samen je Ernte im Lager statt ${round(left)}`);
  }
  endTown(town);
}, { seconds: 60 });

/** Im Regen erlischt ein Waldbrand, wo ihn der Regen erreicht; unter einem Dach brennt er weiter. Wer hineingerät, brennt acht Sekunden. */
probe("abgleich1_regenbrand", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 13.5 } }), before = world.getAbsoluteTime();
  world.setAbsoluteTime((nextStart("summer") + 3) * 24000 + before % 24000);        // (im Winter schneit es)
  await wait(45);
  forgetShelter();
  const plots = { "im Regen": -8, "unter einem Dach": 8 }, box = x => [{ x: x - 4, y: at.y, z: at.z - 4 }, { x: x + 4, y: at.y + 7, z: at.z + 4 }];
  const count = (dx, id) => {
    const [a, b] = box(at.x + dx);
    let n = 0;
    for (let x = a.x; x <= b.x; x++) for (let y = a.y; y <= b.y; y++) for (let z = a.z; z <= b.z; z++) if (dimension.getBlock({ x, y, z })?.typeId === id) n++;
    return n;
  };
  for (const dx of Object.values(plots)) {
    const x = at.x + dx;
    dimension.runCommand(`fill ${x - 4} ${at.y - 1} ${at.z - 4} ${x + 4} ${at.y - 1} ${at.z + 4} grass_block`);
    dimension.runCommand(`fill ${x - 2} ${at.y + 3} ${at.z - 2} ${x + 2} ${at.y + 5} ${at.z + 2} oak_leaves ["persistent_bit"=false,"update_bit"=false]`);
    dimension.runCommand(`fill ${x} ${at.y} ${at.z} ${x} ${at.y + 4} ${at.z} oak_log`);
    if (dx > 0) dimension.runCommand(`fill ${x - 6} ${at.y + 11} ${at.z - 6} ${x + 6} ${at.y + 11} ${at.z + 6} stone`);
  }
  const all = count(8, "minecraft:oak_leaves"), most = {}, gone = {}, trail = {};
  dimension.setWeather("Rain", 6000);
  for (let i = 0; i < 60 && !raining(); i++) await wait(5);
  ok(raining(), "es regnet nicht");
  for (const [name, dx] of Object.entries(plots)) {
    strikeAt(dimension, { x: at.x + dx + 1, y: at.y + 5, z: at.z + 1 });
    [most[name], trail[name]] = [0, []];
  }
  for (let t = 0; t < 800; t += 20) {
    await wait(20);
    for (const [name, dx] of Object.entries(plots)) {
      const n = count(dx, "kingdomsatwar:wildfire");
      most[name] = Math.max(most[name], n);
      if (!n) gone[name] ??= t + 20;
      if (t % 100 === 0) trail[name].push(n);
    }
  }
  const left = Object.fromEntries(Object.entries(plots).map(([name, dx]) => [name, count(dx, "minecraft:oak_leaves")]));
  say("Waldbrand, Blätter anfangs", all, "übrig", left, "meiste Flammen", most, "aus nach Ticks", gone, "Flammen alle fünf Sekunden", trail);
  ok(left["im Regen"] > left["unter einem Dach"] && most["im Regen"] < most["unter einem Dach"], `Regen löscht nicht: ${JSON.stringify([left, most])}`);
  // Wer in eine Flamme tritt
  forgetBlazes();
  for (const dx of Object.values(plots)) dimension.runCommand(`fill ${at.x + dx - 4} ${at.y} ${at.z - 4} ${at.x + dx + 4} ${at.y + 7} ${at.z + 4} air`);
  dimension.setWeather("Clear");
  await wait(20);
  dimension.runCommand(`fill ${at.x + 7} ${at.y} ${at.z} ${at.x + 9} ${at.y} ${at.z} oak_log`);
  strikeAt(dimension, { x: at.x + 8, y: at.y, z: at.z });
  me.teleport({ x: at.x + 8.5, y: at.y + 1, z: at.z + 0.5 });
  let burns = 0;
  for (let i = 0; i < 12; i++) {
    await wait(2);
    burns = Math.max(burns, me.getComponent("minecraft:onfire")?.onFireTicksRemaining ?? 0);
  }
  say("Wer in eine Flamme tritt, brennt noch", burns, "Ticks");
  ok(burns >= 140 && burns <= 160, `er brennt ${burns} Ticks statt hundertsechzig`);
  forgetBlazes();
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 13.5 });
  me.extinguishFire(false);
  dimension.runCommand(`fill ${at.x - 14} ${at.y} ${at.z - 6} ${at.x + 14} ${at.y + 11} ${at.z + 6} air`);
  await wait(25);
  world.setAbsoluteTime(before);
}, { seconds: 90 });
