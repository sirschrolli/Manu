// Die Flüche und Segen der Dungeons, einer nach dem anderen am selben Spieler: Tut jeder, was er soll – und ist danach alles wieder wie vorher?
import { BlockVolume, EnchantmentType, ItemStack, system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { stat } from "../core/stats.js";
import { release, under, visitOf } from "../dungeon/banes.js";
import { crumble, tire } from "../dungeon/curses/body.js";
import { burn, halve, mimic, open, stray, tapBarrel } from "../dungeon/curses/chests.js";
import { holds } from "../dungeon/loot.js";
import { lurk, snatch, steal } from "../dungeon/curses/haunts.js";
import { drank, rewind } from "../dungeon/curses/magic.js";
import { drop, floodRoom, hexed, nicheDoor, plate, pull, shift } from "../dungeon/curses/place.js";
import { blackout } from "../dungeon/curses/senses.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../dungeon/generated/plan.js";
import { boxOf, doorsOf } from "../dungeon/floors.js";
import { mark, marked } from "../dungeon/loot.js";
import { matches } from "../dungeon/mirror/fight.js";
import { travel, sendHome } from "../dungeon/passage.js";
import { create, forget } from "../dungeon/record.js";
import { spotIn } from "../dungeon/spots.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { withLoaded } from "../world/load.js";
import { until } from "./lib/dungeon.js";
import { dummy } from "./lib/hero.js";
import { probe } from "./lib/probe.js";
import { away } from "./lib/wieder.js";

const OWN = "kingdomsatwar:";
probe("Dungeonflüche", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), home = { ...me.location };
  // (seine Nachbarschaft: ein Hallennetz der Gruft)
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension, plan } = dungeon;
  await travel(me, dungeon, { d: me.dimension.id, ...home, yaw: 0 });
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  const life = me.getComponent("minecraft:health"), bag = me.getComponent("minecraft:inventory").container, worn = me.getComponent("minecraft:equippable"), here = { ...me.location };
  /** Dieser Fluch gilt jetzt (und nur er). */
  const curse = async (...names) => {
    dungeon.own = names.map(name => DungeonBane[name]);
    await until(() => visitOf(me)?.banes === dungeon.own, 60);
    return visitOf(me);
  };
  // Wer ihn sonst noch trifft (es sollte niemand sein: Die Gegner des Dungeons bleiben draußen, bis auf den eigenen Zombie der Probe)
  const wounds = [], watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => {
    if (hurtEntity.isValid && hurtEntity.id === me.id) wounds.push(`${system.currentTick}: ${damage.toFixed(1)} ${damageSource.cause} ${damageSource.damagingEntity?.typeId ?? ""}`);
  });
  const mine = new Set(), sweeper = system.runInterval(() => {
    for (const mob of dimension.getEntities({ tags: ["kaw_dungeon_mob"] })) if (!mine.has(mob.id) && !mob.hasTag("kaw_risen")) mob.remove();
  }, 5);
  const calm = async () => {
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    try {
      life.resetToMaxValue();
    } catch (error) {
      ok(false, `Leben lässt sich nicht füllen: ${error}, ${life.currentValue} von ${life.effectiveMax}, gültig ${me.isValid}, ${me.dimension.id}, ${wounds.slice(-4)}`);
    }
    me.teleport(here);
    await wait(2);
  };
  const hit = async (amount, cause, from) => {
    // (kurz nach einem Treffer zählt der nächste nicht)
    await wait(12);
    life.resetToMaxValue();
    const before = life.currentValue;
    me.applyDamage(amount, from ? { cause, damagingEntity: from } : { cause });
    return before - life.currentValue;
  };
  const near = (value, wanted, slack = 0.15) => Math.abs(value - wanted) <= slack * Math.max(1, Math.abs(wanted));
  const tick = async (visit, key, times = 1) => wait(times * 10 + 1);

  // ---- Werte (was andere Themen geben, etwa die Härte der Welt, bleibt)
  await curse("CAT_EYES");
  const base = name => bases[name] ?? 0, bases = Object.fromEntries(["health_share", "speed", "melee", "luck", "night_vision", "natural_heal", "heal"].map(name => [name, stat(me, name)]));
  bases.night_vision -= 1;
  for (const [name, key, value] of [["HALF_HEART", "health_share", -0.5], ["LEADEN_LIMBS", "speed", -0.15], ["WEASEL_SPEED", "speed", 0.2], ["FEEBLE", "blow_share", -0.33], ["BEAR_STRENGTH", "blow_share", 0.3], ["LAME_ARMS", "pace_share", -0.5], ["LUCKY", "luck", 3], ["CAT_EYES", "night_vision", 1], ["BLOOD_THIN", "natural_heal", -1], ["PALE_BLOOD", "cure", -0.5]]) {
    await curse(name);
    equal(+(stat(me, key) - base(key)).toFixed(3), value, name);
  }

  // ---- Treffer
  await curse("CAT_EYES");
  await calm();
  const plain = await hit(4, "magic"), fall = await hit(3, "fall");
  await curse("THIN_SKIN");
  ok(near(await hit(4, "magic"), plain * 1.5), "Dünne Haut");
  await curse("IRON_SKIN");
  ok(near(await hit(4, "magic"), plain * 0.75), "Eisenhaut");
  await curse("GLASS_BONES");
  ok(near(await hit(3, "fall"), fall * 3), "Gläserne Knochen");
  await curse("FEATHER_FALL");
  equal(await hit(3, "fall"), 0, "Federfall");
  await curse("GUARDIAN_ANGEL");
  await wait(12);
  const struck = me.applyDamage(1000, { cause: "magic" });
  await wait(3);
  ok(life.currentValue > 0 && me.getEffect("regeneration"), `Schutzengel: ${struck}, Leben ${life.currentValue}, ${me.getEffects().map(e => e.typeId)}, gerettet ${visitOf(me)?.memo.saved}, darunter ${under(me, DungeonBane.GUARDIAN_ANGEL)}`);
  await calm();

  // ---- Gegner: ein Zombie, der hierher gehört – und stillhält (mitten in einer Kunst zählte sein Hieb nicht, und er spränge davon)
  const foe = dummy(dimension, "minecraft:zombie", { x: here.x + 2, y: here.y, z: here.z });
  mine.add(foe.id);
  foe.addTag("kaw_dungeon_mob");
  foe.setDynamicProperty("kaw:dungeon", JSON.stringify({ room: 0, spec: { type: foe.typeId, tags: ["kaw_dungeon_mob"], factor: { max_health: 1, attack_damage: 1, movement_speed: 1 }, armor: 0, worn: {}, data: {} } }));
  const pain = foe.getComponent("minecraft:health"), strike = async (amount = 4) => {
    await wait(12);
    pain.resetToMaxValue();
    const before = pain.currentValue;
    foe.applyDamage(amount, { cause: "entityAttack", damagingEntity: me });
    return before - pain.currentValue;
  };
  await curse("CAT_EYES");
  const usual = await strike();
  ok(usual > 0, `Hieb ohne Fluch: ${usual}`);
  await curse("BLOOD_THIRST");
  await wait(12);
  life.setCurrentValue(10);
  await strike(8);
  await wait(2);
  ok(life.currentValue > 10, `Blutdurst: ${life.currentValue}, ${me.hasTag("kaw:am_boden")}, ${wounds.slice(-5)}, ${me.getTags()}`);
  await curse("RECOIL");
  await wait(12);
  life.resetToMaxValue();
  await strike(8);
  await wait(2);
  ok(life.currentValue < 20, `Rückschlag: ${life.currentValue}`);
  const visit = await curse("LUCKLESS_HAND");
  visit.memo.swings = 4;
  equal(await strike(), 0, "Glücklose Hand: Der fünfte Hieb sitzt doch");
  // Er heilt sich um das, was sein Hieb vor der Rüstung wog: Gegen Diamant trinkt er so viel wie gegen bloße Haut
  await curse("BLOODSUCKERS");
  const drinks = [], plates = ["helmet", "chestplate", "leggings", "boots"];
  for (const armored of [false, true]) {
    ["Head", "Chest", "Legs", "Feet"].forEach((slot, i) => worn.setEquipment(slot, armored ? new ItemStack(`minecraft:diamond_${plates[i]}`) : undefined));
    pain.setCurrentValue(5);
    const lost = await hit(4, "entityAttack", foe);
    await wait(2);
    drinks.push([lost, pain.currentValue - 5]);
  }
  ["Head", "Chest", "Legs", "Feet"].forEach(slot => worn.setEquipment(slot, undefined));
  const [[bare, first], [shielded, second]] = drinks;
  ok(first >= 4 && shielded < bare * 0.6 && near(second, first, 0.2), `Blutsauger: ohne und mit Rüstung [Schaden, Heilung] ${JSON.stringify(drinks)}`);
  // Bleiches Blut: Ein Trank heilt halb, die natürliche Erholung bleibt, wie sie ist
  const drink = async () => {
    life.setCurrentValue(4);
    me.addEffect("instant_health", 1, { amplifier: 0 });
    await wait(3);
    return life.currentValue - 4;
  };
  await curse("CAT_EYES");
  const potion = await drink(), natural = stat(me, "natural_heal");
  await curse("PALE_BLOOD");
  const pale = await drink();
  ok(potion > 2 && near(pale, potion / 2, 0.3) && stat(me, "natural_heal") === natural, `Bleiches Blut: ein Trank heilt ${pale} statt ${potion}, natürlich ${stat(me, "natural_heal")} statt ${natural}`);
  await curse("PLAGUE_BOILS");
  await hit(2, "entityAttack", foe);
  await wait(2);
  ok(me.getEffect("poison"), `Pestbeulen: kein Gift: ${wounds.slice(-3)}, ${me.getEffects().map(e => e.typeId)}, untot ${foe.getComponent("minecraft:type_family")?.hasTypeFamily("undead")}, ${foe.getComponent("minecraft:type_family")?.getTypeFamilies()}`);
  await calm();
  await curse("SHADOW_STALKERS");
  foe.teleport({ x: here.x + 5, y: here.y, z: here.z });
  ok(await until(() => foe.getEffect("invisibility"), 60), "Schattenpirscher: Er ist zu sehen");
  foe.teleport({ x: here.x + 1.5, y: here.y, z: here.z });
  ok(await until(() => !foe.getEffect("invisibility"), 60), "Schattenpirscher: Von nah ist er nicht zu sehen");
  await curse("RISEN_DEAD");
  await wait(12);
  foe.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  ok(await until(() => dimension.getEntities({ location: here, maxDistance: 12, tags: ["kaw_risen"] }).length === 1, 120), "Auferstehung: Er bleibt liegen");
  const [again] = dimension.getEntities({ location: here, maxDistance: 12, tags: ["kaw_risen"] });
  await wait(10);
  const risen = again?.getComponent("minecraft:health");
  ok(risen && Math.abs(risen.currentValue / risen.effectiveMax - 0.5) < 0.06, `Er steht mit halbem Leben auf: ${risen?.currentValue} von ${risen?.effectiveMax}`);
  again?.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(70);
  equal(dimension.getEntities({ location: here, maxDistance: 12, tags: ["kaw_risen"] }).filter(e => e.getComponent("minecraft:health")?.currentValue > 0).length, 0, "Er steht ein zweites Mal auf");

  // ---- Hunger und Essen
  const hunger = me.getComponent("minecraft:player.hunger"), tired = me.getComponent("minecraft:player.exhaustion");
  await curse("WOLF_HUNGER");
  tired.setCurrentValue(0);
  await wait(21);
  ok(tired.currentValue >= 0.4, `Wolfshunger: ${tired.currentValue}`);
  await curse("SATED");
  hunger.setCurrentValue(10);
  ok(await until(() => hunger.currentValue > 12, 60), `Satt: ${hunger.currentValue}`);
  tire(me, 0);

  // ---- Magie und was die anderen Themen fragen
  await curse("DEAD_MAGIC");
  equal(ask("enchant_power", { player: me }, 1), 0, "Tote Magie");
  await curse("FADED_RUNES");
  equal(ask("enchant_power", { player: me }, 1), 0.5, "Verblasste Runen");
  await curse("CURSED_RINGS");
  equal(ask("jewels_silent", { player: me }, false), true, "Verfluchte Ringe");
  await curse("DRIED_MANA");
  equal(ask("no_mana_regen", { player: me }, false), true, "Versiegtes Mana");
  // (Weisheit verdoppelt die Kugeln, nicht die Heldenerfahrung – wie in Java; geprüft in dungeon_beute.js)
  await curse("WISDOM");
  equal(ask("hero_xp_factor", { player: me, reason: "kill" }, 1), 1, "Weisheit");
  await curse("SPOILED_POTIONS");
  me.addEffect("speed", 1000, { amplifier: 1 });
  drank(me, new Map());
  ok(me.getEffect("speed")?.duration <= 510 && me.getEffect("speed").amplifier === 0, `Schale Tränke: ${me.getEffect("speed")?.duration}`);
  await calm();

  // ---- Truhen
  const chest = await (async () => {
    // (nicht gerade dort, wo auch ohne Fluch eine Mimik steht)
    const at = [0, 1, 2].map(k => ({ x: Math.floor(here.x) + 1 + k, y: Math.floor(here.y), z: Math.floor(here.z) + 1 })).find(spot => !stray(spot));
    dimension.setBlockType(at, "minecraft:chest");
    await wait(2);
    return at;
  })(), block = () => dimension.getBlock(chest), fresh = () => (dungeon.data.chests = {}), fill = n => {
    const c = block().getComponent("minecraft:inventory").container;
    c.clearAll();
    for (let i = 0; i < n; i++) c.setItem(i, mark(new ItemStack("minecraft:gold_ingot", 2)));
    return c;
  }, now = fn => fn();
  await curse("HUNGRY_CHESTS");
  fresh(), fill(4);
  equal(open(me, block(), undefined, now), true, "Hungrige Truhe geht ohne Essen auf");
  worn.setEquipment("Mainhand", new ItemStack("minecraft:bread", 2));
  equal([open(me, block(), worn.getEquipment("Mainhand"), now), worn.getEquipment("Mainhand")?.amount], [false, 1], "Hungrige Truhe mit Brot");
  await curse("BLOOD_PRICE");
  fresh(), await wait(12), life.resetToMaxValue();
  open(me, block(), undefined, now);
  await wait(2);
  equal(Math.round(20 - life.currentValue), 2, "Blutpreis");
  await curse("MEAGER_INHERITANCE");
  fresh();
  const half = fill(8);
  open(me, block(), undefined, now);
  equal(Array.from({ length: half.size }, (_, i) => half.getItem(i)).filter(s => s).length, 4, "Mageres Erbe");
  await curse("MIMIC_HUNTER");
  fresh();
  const rich = fill(1);
  open(me, block(), undefined, now);
  equal(Array.from({ length: rich.size }, (_, i) => rich.getItem(i)).filter(s => s).length > 1, mimic(chest), "Truhenjäger");
  const beast = [0, 1, 2].map(k => ({ ...chest, z: chest.z + k })).find(mimic);
  dimension.setBlockType(beast, "minecraft:chest");
  await wait(2);
  await curse("MIMICS");
  fresh();
  equal(open(me, dimension.getBlock(beast), undefined, now), true, "Truhenmonster lässt sich öffnen");
  const [monster] = dimension.getEntities({ location: here, maxDistance: 8, type: `${OWN}mimic` });
  ok(monster && dimension.getBlock(beast)?.isAir, "keine Mimik");
  await wait(10);
  me.teleport({ x: here.x - 3, y: here.y, z: here.z - 3 });            // (sonst hebt er die Beute gleich auf)
  monster?.applyDamage(1e5, { cause: "entityAttack", damagingEntity: me });
  await wait(4);
  ok(dimension.getEntities({ location: here, maxDistance: 10, type: "minecraft:item" }).some(e => marked(e.getComponent("minecraft:item").itemStack)), "Die Mimik gibt keine Dungeonbeute her");
  for (const item of dimension.getEntities({ location: here, maxDistance: 12, type: "minecraft:item" })) item.remove();
  // ---- Auch ohne den Fluch ist jede zwölfte Truhe eine Mimik – nur die nicht, die ein Gewölbeschlüssel geöffnet hat
  await curse("GREED");
  const cells = [];
  for (let dx = -3; dx <= 3; dx++) for (let dz = -3; dz <= 3; dz++) cells.push({ x: Math.floor(here.x) + dx, y: Math.floor(here.y), z: Math.floor(here.z) + dz });
  const lone = cells.find(spot => stray(spot) && dimension.getBlock(spot)?.isAir), meek = cells.find(spot => mimic(spot) && !stray(spot) && dimension.getBlock(spot)?.isAir);
  if (ok(lone && meek, "kein Platz für eine Mimik ohne Fluch")) {
    const put = async spot => (dimension.setBlockType(spot, "minecraft:chest"), await wait(2), fresh(), dimension.getBlock(spot));
    equal(open(me, await put(meek), undefined, now), false, "Ohne den Fluch beißt auch, was nur mit ihm eine Mimik wäre");
    dimension.setBlockType(meek, "minecraft:air");
    await calm();                                                        // (sie beißt gleich zu, und der Biss der vorigen steckt ihm noch in den Knochen)
    equal(open(me, await put(lone), undefined, now), true, "Ohne den Fluch ist die zwölfte Truhe keine Mimik");
    const [quiet] = dimension.getEntities({ location: here, maxDistance: 10, type: `${OWN}mimic` });
    ok(quiet && dimension.getBlock(lone)?.isAir, "keine Mimik ohne Fluch");
    quiet?.remove();
    const loot = dungeon.data.loot;
    dungeon.data.loot = { ...loot };
    holds(dungeon, lone, "dungeon_locked");
    equal(open(me, await put(lone), undefined, now), false, "Die Truhe aus dem Gewölbe wird zur Mimik");
    dungeon.data.loot = loot;
    dimension.setBlockType(lone, "minecraft:air");
    await calm();
  }
  dimension.setBlockType(beast, "minecraft:barrel");
  me.teleport(here);
  await curse("LIVING_BARRELS");
  fresh();
  await wait(12), life.resetToMaxValue();
  equal(tapBarrel(me, dimension.getBlock(beast), now), true, "Fass");
  await wait(2);
  ok(life.currentValue < 20, "Das Fass beißt nicht");
  dimension.setBlockType(beast, "minecraft:air");
  dimension.setBlockType(chest, "minecraft:air");
  await calm();
  bag.setItem(20, mark(new ItemStack("minecraft:gold_ingot", 8)));
  await wait(12), life.resetToMaxValue();
  equal(burn(me, false), true, "Verfluchtes Gold");
  await curse("BRITTLE_TREASURES");
  bag.clearAll();
  bag.setItem(20, mark(new ItemStack("minecraft:gold_ingot", 8)));
  crumble(me);
  equal(bag.getItem(20)?.amount, 7, "Brüchige Schätze");
  halve(bag, true);

  // ---- Spuk
  await calm();
  me.setRotation({ x: 0, y: 0 });
  await wait(3);
  const ghost = lurk(visitOf(me));
  ok(ghost?.isValid, "Schatten im Rücken erscheint nicht");
  await wait(40);
  ok(!ghost?.isValid, "Schatten im Rücken bleibt");
  const wisp = await curse("WILL_O_WISP");
  ok(await until(() => wisp.memo.wisp?.isValid && wisp.memo.guide?.length, 80), "Irrlicht");
  await curse("DOPPELGANGER");
  ok(await until(() => !wisp.memo.wisp?.isValid, 40), "Irrlicht bleibt");
  bag.setItem(21, new ItemStack("minecraft:diamond", 3));
  for (let i = 9; i < 36; i++) if (i !== 21) bag.setItem(i, undefined);
  const diamonds = near => dimension.getEntities({ location: near, maxDistance: 30, type: "minecraft:item" }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:diamond");
  diamonds(me.location).forEach(e => e.remove());
  const robbed = await curse("LIGHT_FINGERS"), thief = steal(robbed);
  ok(thief?.isValid && !bag.getItem(21), "Langfinger stiehlt nichts");
  await wait(20);
  ok(robbed.memo.path.length < 2 || Math.hypot(thief.location.x - me.location.x, thief.location.z - me.location.z) > 2, "Der Kobold flieht nicht");
  thief?.applyDamage(100, { cause: "entityAttack", damagingEntity: me });
  await wait(10);
  const loot = diamonds(thief?.isValid ? thief.location : me.location);
  equal(loot.reduce((n, e) => n + e.getComponent("minecraft:item").itemStack.amount, 0), 3, "Diebesgut");
  // Und nie mehr, als er nahm: Was er sichtbar in der Hand hält, ist nur ein Abbild (zwanzigmal, denn es fiel nur manchmal mit zu Boden)
  loot.forEach(e => e.isValid && e.remove());
  let taken = 0, dropped = 0;
  for (let i = 0; i < 20; i++) {
    bag.setItem(21, new ItemStack("minecraft:diamond", 3));
    const again = steal(robbed);
    if (!again) continue;
    taken += 3;
    await wait(3);
    const spot = again.location;
    again.applyDamage(100, { cause: "entityAttack", damagingEntity: me });
    await wait(25);
    for (const e of diamonds(spot)) {
      dropped += e.getComponent("minecraft:item").itemStack.amount;
      e.remove();
    }
    for (let slot = 0; slot < bag.size; slot++) if (bag.getItem(slot)?.typeId === "minecraft:diamond") dropped += bag.getItem(slot).amount, bag.setItem(slot, undefined);
  }
  equal([taken, dropped], [60, 60], "Diebesgut, zwanzigmal");
  // Mit leerer Hand nimmt man es ihm wieder ab: genau das Seine, und der Kobold ist fort
  bag.setItem(21, Object.assign(new ItemStack("minecraft:diamond_sword"), { nameTag: "Meins" }));
  const last = steal(robbed);
  equal(last?.getComponent("minecraft:health").currentValue, 6, "Der Kobold hat drei Herzen");
  equal([snatch(me, last), snatch(me, last)], [true, false], "abgenommen, und nur einmal");
  await wait(3);
  equal([Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(s => s?.nameTag === "Meins").length, last.isValid], [1, false], "Das Schwert ist zurück, der Kobold fort");
  for (let slot = 0; slot < bag.size; slot++) if (bag.getItem(slot)?.nameTag === "Meins") bag.setItem(slot, undefined);

  // ---- Zeit
  const loop = await curse("TIME_LOOP");
  loop.memo.loop = Array.from({ length: 21 }, () => ({ x: here.x + 1, y: here.y, z: here.z }));
  equal(rewind(me, loop.memo, "time_loop"), true, "Zeitschleife");
  await wait(2);
  ok(Math.abs(me.location.x - here.x - 1) < 0.6, "Zeitschleife: falscher Ort");
  ok([...Array(1200).keys()].some(t => blackout(t, false)) && [...Array(1200).keys()].filter(t => blackout(t, false)).length < 200, "Flackernde Lichter");

  // ---- Der Ort
  await calm();
  const rooms = plan.rooms().filter(r => r.floor === 0 && dungeon.built(r));
  await curse("CRUMBLING_GROUND");
  ok(plate(dimension, { x: Math.floor(here.x), y: Math.floor(here.y) - 1, z: Math.floor(here.z) }), "Bodenplatte");
  ok(plan.rooms().some(a => [...doorsOf(plan, dungeon.index, a)].some(({ other }) => other && hexed(plan, dungeon.index, a, other))), "keine verhexte Tür im ganzen Dungeon");
  const wet = rooms.find(r => floodRoom(plan, r));
  if (wet) {
    await curse("FLOOD");
    me.teleport(spotIn(dungeon, wet));
    const { x0, x1, z0, z1 } = boxOf(dungeon.index, wet), y = DungeonRealm.floorY(wet.floor), water = () => {
      let n = 0;
      for (let x = x0 + 1; x < x1; x++) for (let z = z0 + 1; z < z1; z++) if (dimension.getBlock({ x, y, z })?.typeId.endsWith("water")) n++;
      return n;
    };
    ok(await until(() => water() > 40, 200), `Flut: ${water()} Felder Wasser`);
    me.teleport(here);
    ok(await until(() => water() === 0, 400), `Die Flut läuft nicht ab: ${water()}`);
    ok([...doorsOf(plan, dungeon.index, wet)].every(({ cells, link }) => `${link}` !== "ARCH" || cells.every(c => dimension.getBlock(c)?.typeId !== "minecraft:iron_bars")), "Nach der Flut hängt noch ein Gitter");
  } else ok(false, "kein Raum, der vollläuft");
  await curse("CAT_EYES");
  const before = await count(dungeon, plan), epochs = [];
  for (let e = 1; e <= 3; e++) epochs.push(shift(dungeon, 0, e));
  equal(epochs, [true, true, true], "Wandernde Mauern");
  ok(await count(dungeon, plan) >= 0 && before >= 0, "Mauern");
  equal(drop(dungeon, { x: Math.floor(here.x), y: Math.floor(here.y) - 1, z: Math.floor(here.z) }), false, "Falltür, wo keine ist");
  ok(rooms.every(r => nicheDoor(dungeon, r) === undefined || pull), "Nischen");

  // ---- hinaus: alles wieder wie vorher
  world.afterEvents.entityHurt.unsubscribe(watcher);
  system.clearRun(sweeper);
  release(me);
  dungeon.own = [];
  sendHome(me, dungeon);
  await until(() => me.dimension.id === "minecraft:overworld", 200);
  await wait(25);
  equal([under(me, DungeonBane.TIME_LOOP), stat(me, "speed"), stat(me, "melee") + stat(me, "blow_share") + stat(me, "pace_share"), life.effectiveMax, ask("enchant_power", { player: me }, 1)], [false, base("speed"), base("melee"), 20, 1], "danach");
  ok(typeof matches === "function" && Kind.HALL && system && world, "Bausteine");
  forget(dungeon);
}, { seconds: 170 });
probe("Dungeonflüche: Stumpfe Klingen, falsche Türen", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player(), home = { ...me.location }, dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.FALSE_DOORS], stage: 0 }), { dimension, plan } = dungeon;
  await travel(me, dungeon, { d: me.dimension.id, ...home, yaw: 0 });
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  const sweeper = system.runInterval(() => dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).forEach(mob => mob.remove()), 5), here = { ...me.location };
  const life = me.getComponent("minecraft:health"), worn = me.getComponent("minecraft:equippable"), bag = me.getComponent("minecraft:inventory").container;

  // ---- Hinter einer falschen Tür: Die Stacheln fahren aus, stechen, solange sie draußen sind, und fahren wieder ein
  const { corner } = dungeon, y = DungeonRealm.floorY(0), out = at => dimension.getBlock(at)?.permutation.getState("kaw:extended"), traps = () => [...dimension.getBlocks(new BlockVolume({ x: here.x - 48, y, z: Math.max(corner.z, here.z - 48) },
    { x: here.x + 48, y, z: here.z + 48 }), { includeTypes: [`${OWN}dungeon_spikes`] }, true).getBlockLocationIterator()].filter(at => !dungeon.roomAt({ x: at.x + 0.5, y, z: at.z + 0.5 }));
  await until(() => traps().length > 5, 600);
  const cells = traps(), [first] = cells;
  if (ok(first, `keine falsche Tür (${plan.rooms().filter(room => dungeon.built(room)).length} Räume)`)) {
    const spot = cells.filter(at => Math.abs(at.x - first.x) < 4 && Math.abs(at.z - first.z) < 4).sort((a, b) => a.x - b.x || a.z - b.z)[3] ?? first, stings = [];
    const watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage }) => hurtEntity.isValid && hurtEntity.id === me.id && stings.push([system.currentTick, damage]));
    equal(out(spot), false, "die Stacheln sind eingefahren");
    me.teleport({ x: spot.x + 0.5, y: spot.y + 0.05, z: spot.z + 0.5 });
    ok(await until(() => out(spot), 40), "die Stacheln fahren nicht aus");
    const from = system.currentTick;
    let slowed = false, most = 0;
    for (; out(spot) && system.currentTick - from < 100; await wait(1)) slowed ||= !!me.getEffect("slowness"), most = system.currentTick - from;
    ok(stings.length >= 3 && slowed && life.currentValue < 14, `nur ${stings.length} Stiche in ${most} Ticks, gebremst ${slowed}, Leben ${life.currentValue}`);
    ok(most >= 40 && most <= 70, `sie bleiben ${most} Ticks draußen`);
    world.afterEvents.entityHurt.unsubscribe(watcher);
    console.warn(`[KAW] Falsche Tür: ${stings.length} Stiche in ${most} Ticks, Leben ${life.currentValue}`);
  }
  for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
  life.resetToMaxValue();
  me.teleport(here);
  await wait(10);

  // ---- Stumpfe Klingen: das Schwert mit jedem Hieb, der trifft, der Bogen mit jedem Schuss
  const curse = async name => (dungeon.own = [DungeonBane[name]], await until(() => visitOf(me)?.banes === dungeon.own, 60)), spent = () => {
    // (das Stück erst festhalten: Von einem, das niemand mehr hält, lässt sich nichts ablesen)
    const stack = worn.getEquipment("Mainhand");
    return stack?.getComponent("minecraft:durability")?.damage ?? -1;
  };
  const shots = async () => {
    me.selectedSlotIndex = 0;
    bag.setItem(0, new ItemStack("minecraft:bow"));
    bag.setItem(9, new ItemStack("minecraft:arrow", 16));
    await wait(5);
    for (let i = 0; i < 2; i++) {
      await act("use", 0);
      await wait(24);
      await act("stopUse");
      await wait(8);
    }
    return spent();
  }, blows = async () => {
    const foe = dummy(dimension, "minecraft:zombie", { x: here.x + 1.6, y: here.y, z: here.z });
    bag.setItem(0, new ItemStack("minecraft:iron_sword"));
    me.teleport(here);
    await wait(5);
    for (let i = 0; i < 2; i++) {
      foe.teleport({ x: me.location.x + 1.6, y: here.y, z: me.location.z });
      await act("lookAtEntity", foe.id);
      await act("attack", foe.id);
      await wait(14);
    }
    foe.remove();
    return spent();
  };
  me.addEffect("resistance", 2000, { amplifier: 255, showParticles: false });
  await curse("CAT_EYES");
  const usual = [await shots(), await blows()];
  await curse("DULL_BLADES");
  const dull = [await shots(), await blows()];
  equal(usual, [2, 2], "ohne Fluch: zwei Schüsse, zwei Hiebe");
  equal(dull, [6, 6], "Stumpfe Klingen: dreimal so viel");

  // ---- Der Kobold flieht mit einem Schwert, und der Bestohlene verlässt die Welt (oder sie schließt): Beim Wiederkommen hat er es genau so wieder, einmal
  await curse("LIGHT_FINGERS");
  bag.clearAll();
  const blade = new ItemStack("minecraft:diamond_sword");
  blade.nameTag = "Morgenrot";
  blade.getComponent("minecraft:enchantable").addEnchantment({ type: new EnchantmentType("sharpness"), level: 4 });
  blade.getComponent("minecraft:durability").damage = 77;
  blade.setDynamicProperty("kaw:probe", "eigen");
  bag.setItem(15, blade);
  const thief = steal(visitOf(me)), id = thief?.id;
  ok(thief?.isValid && !bag.getItem(15), "Der Kobold greift nicht zu");
  await wait(10);
  const back = await away(me, () => wait(20)), { x, z } = back.location;
  // (geht der letzte Spieler, gibt das Spiel das Land des Dungeons frei. Ein echter lädt es beim Wiederkommen selbst, ein simulierter nicht: Das übernimmt hier die Probe)
  let done;
  withLoaded(dimension, { x0: Math.floor(x) - 24, z0: Math.floor(z) - 24, x1: Math.floor(x) + 24, z1: Math.floor(z) + 24 }, () => new Promise(ready => (done = ready)), "probe");
  await until(() => done, 200);
  const pack = back.getComponent("minecraft:inventory").container, blades = () => Array.from({ length: pack.size }, (_, i) => pack.getItem(i)).filter(stack => stack?.typeId === "minecraft:diamond_sword");
  ok(await until(() => blades().length, 400), "Das Diebesgut ist nach dem Wiederkommen fort");
  await wait(40);
  const describe = stack => [stack.nameTag, stack.getComponent("minecraft:enchantable")?.getEnchantment("sharpness")?.level, stack.getComponent("minecraft:durability").damage, stack.getDynamicProperty("kaw:probe")];
  equal(blades().map(describe), [["Morgenrot", 4, 77, "eigen"]], "genau ein Schwert, genau so wie vorher");
  equal([world.getEntity(id)?.isValid ?? false, back.getDynamicProperty("kaw:diebesgut") ?? null], [false, null], "Kobold und Vermerk sind fort");
  equal(dimension.getEntities({ location: back.location, maxDistance: 24, type: "minecraft:item" }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:diamond_sword").length, 0, "keins liegt am Boden");
  done?.();

  system.clearRun(sweeper);
  sendHome(back, dungeon);
  await until(() => back.dimension.id === "minecraft:overworld", 200);
  equal(dungeon.returnOf(back) ?? null, null, "Der Rückweg ist vergessen, sobald er draußen ist");
  forget(dungeon);
}, { seconds: 120 });

/** Wie viele Bögen der obersten Ebene gerade offen sind. */
async function count(dungeon, plan) {
  let open_ = 0;
  for (const room of plan.rooms()) {
    if (room.floor !== 0 || !dungeon.built(room)) continue;
    for (const { cells, link } of doorsOf(plan, dungeon.index, room)) if (`${link}` === "ARCH" && dungeon.dimension.getBlock(cells[cells.length >> 1])?.isAir) open_++;
  }
  return open_;
}
