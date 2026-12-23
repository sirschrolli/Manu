// Golems: bauen, flicken, scheren (das kann das Spiel – hier steht, dass es mit unserem Paket noch geht), der Eisenwächter eines Dorfs und wen er schlägt.
import { ItemStack, system } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { health } from "../core/combat.js";
import { left, level } from "../core/effects.js";
import { GOLEM, HOME, offerFlower, summonSentinel } from "../helpers/sentinels.js";
import { OWN_GOLEM } from "../events/vampire/villages.js";
import { SPIDERS, mossy, openMossy, setMossy } from "../helpers/mosslings.js";
import { answers, probe } from "./lib/probe.js";

const near = (dimension, type, at, maxDistance = 8) => dimension.getEntities({ type, location: at, maxDistance });
/** Wartet, bis etwas stimmt (höchstens `ticks`), und sagt, ob. */
async function until(check, ticks = 200) {
  for (let i = 0; i < ticks; i += 4) {
    if (check()) return true;
    await system.waitTicks(4);
  }
  return !!check();
}
const clear = (dimension, ...entities) => {
  for (const e of entities.flat()) if (e?.isValid) e.remove();
  for (const e of dimension.getEntities({ type: "minecraft:item" })) e.remove();
};

probe("golems", async ({ ok, equal, player, dimension, at }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const block = (x, y, z, id) => dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, id);
  const spot = (x, y, z) => ({ x: Math.floor(at.x) + x, y: at.y + y, z: Math.floor(at.z) + z });
  // Der Kürbis kommt auf den obersten Block: Dann steht da ein Golem
  async function build(blocks, top) {
    for (const [x, y, z, id] of blocks) block(x, y, z, id);
    bag.setItem(0, new ItemStack("minecraft:carved_pumpkin"));
    await act("lookAt", spot(...top));
    await act("useOnBlock", 0, spot(...top), "Up");
    await system.waitTicks(10);
  }
  await build([[4, 0, 0, "minecraft:iron_block"], [4, 1, 0, "minecraft:iron_block"], [4, 1, 1, "minecraft:iron_block"], [4, 1, -1, "minecraft:iron_block"]], [4, 1, 0]);
  const [iron] = near(dimension, GOLEM, at);
  if (ok(iron, "vier Eisenblöcke und ein Kürbis: kein Eisenwächter")) {
    ok(iron.hasTag(OWN_GOLEM), "der gebaute gilt nicht als eigener");
    equal(health(iron)?.effectiveMax, 100, "Leben des Eisenwächters");
    health(iron).setCurrentValue(40);
    bag.setItem(0, new ItemStack("minecraft:iron_ingot", 4));
    await act("interactEntity", iron.id);
    await system.waitTicks(5);
    equal(health(iron).currentValue, 65, "Eisenbarren flickt");
    equal(bag.getItem(0)?.amount, 3, "ein Barren ist weg");
  }
  await build([[-4, 0, 0, "minecraft:snow"], [-4, 1, 0, "minecraft:snow"]], [-4, 1, 0]);
  const [snow] = near(dimension, "minecraft:snow_golem", at);
  if (ok(snow, "zwei Schneeblöcke und ein Kürbis: kein Schneemann")) {
    bag.setItem(0, new ItemStack("minecraft:shears"));
    await act("interactEntity", snow.id);
    await system.waitTicks(5);
    ok(snow.isValid && snow.getComponent("minecraft:is_sheared"), "die Schere nimmt ihm den Kürbis nicht ab");
  }
  await build([[0, 0, 5, "minecraft:copper_block"]], [0, 0, 5]);
  const [copper] = near(dimension, "minecraft:copper_golem", at, 10);
  if (ok(copper, "Kupferblock und Kürbis: kein Kupferknecht")) {
    equal(copper.getProperty("minecraft:oxidation_level"), "unoxidized", "er ist blank");
    equal(copper.getProperty("minecraft:has_flower"), false, "ohne Blume");
  }
  ok(["", "exposed_", "weathered_", "oxidized_"].every(stage => {
    dimension.runCommand(`setblock ${at.x + 6} ${at.y} ${Math.floor(at.z) + 6} ${stage}copper_golem_statue`);
    const found = dimension.getBlock({ x: at.x + 6, y: at.y, z: at.z + 6 })?.typeId;
    dimension.setBlockType({ x: at.x + 6, y: at.y, z: at.z + 6 }, "minecraft:air");
    return found === `minecraft:${stage}copper_golem_statue`;
  }), "Statuen in vier Stufen");
  clear(dimension, iron, snow, copper);
}, { seconds: 60 });

probe("sentinel", async ({ ok, equal, player, dimension, at }) => {
  const { me, act } = await player({ mode: "Creative" });          // (der Räuber schlüge ihn sonst gleich tot)
  // Ein Zaun ringsum: Wer erschrickt, läuft sonst über den Rand der Platte
  const [x0, z0] = [Math.floor(at.x) - 14, Math.floor(at.z) - 14], fence = [[0, 0, 28, 0], [0, 28, 28, 28], [0, 0, 0, 28], [28, 0, 28, 28]];
  for (const [a, b, c, d] of fence) dimension.runCommand(`fill ${x0 + a} ${at.y} ${z0 + b} ${x0 + c} ${at.y + 2} ${z0 + d} glass`);
  // Er tritt an ihn heran und schlägt, bis es sitzt (der Bewohner weicht zurück)
  async function strike(whom) {
    for (let i = 0; i < 8 && whom.isValid; i++) {
      const life = health(whom).currentValue, he = whom.location;
      me.teleport({ x: he.x - 1.5, y: at.y, z: he.z });
      await act("lookAtEntity", whom.id);
      await act("attack", whom.id);
      await system.waitTicks(4);
      if (whom.isValid && health(whom).currentValue < life) return true;
    }
    return false;
  }
  const place = { kind: "village_plains", dimension, id: "probe" };
  // (ein Rüstungsständer statt des Soldaten: Der hörte auf den Spieler nebenan und schlüge mit ihm zu)
  const guard = dimension.spawnEntity("minecraft:armor_stand", { x: at.x - 6, y: at.y, z: at.z });
  emit("person_placed", { entity: guard, place, occasion: "wache", details: { sentinel: true } });
  await until(() => near(dimension, GOLEM, at, 30).length, 100);
  const golems = near(dimension, GOLEM, at, 30), golem = golems[0];
  if (!ok(golems.length === 1, `die Wache holt einen Eisenwächter: ${golems.length}`)) return;
  ok(golem.getDynamicProperty(HOME), "er kennt seinen Posten");
  equal(summonSentinel(dimension, at), undefined, "ein zweiter kommt nicht");
  if (guard.isValid) guard.remove();

  // Unser eigenes Ungeheuer greift er von sich aus an
  const beast = dimension.spawnEntity("kingdomsatwar:bandit", { x: at.x + 2, y: at.y, z: at.z - 8 });
  ok(await until(() => !beast.isValid || health(beast)?.currentValue < health(beast)?.effectiveMax, 300), "gegen einen Räuber hilft er nicht");
  if (beast.isValid) beast.kill();                                 // (nicht `remove`: Er jagte ihm noch eine Weile nach)
  const at2 = { x: at.x + 6, y: at.y, z: at.z + 4 };
  const villager = dimension.spawnEntity("kingdomsatwar:villager", at2);
  // Wer einen Bewohner schlägt (ein Wolf ist sonst kein Feind)
  const wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x + 4, y: at.y, z: at.z + 4 });
  await system.waitTicks(20);
  villager.applyDamage(1, { cause: "entityAttack", damagingEntity: wolf });
  ok(await until(() => !wolf.isValid || health(wolf)?.currentValue < health(wolf)?.effectiveMax, 300), "den Wolf, der einen Bewohner biss, lässt er in Ruhe");
  if (wolf.isValid) wolf.kill();
  // Ein Spieler schlägt einen Bewohner
  me.setGameMode("Survival");
  me.addEffect("resistance", 1200, { amplifier: 3, showParticles: false });
  await system.waitTicks(40);
  if (villager.isValid) golem.teleport({ x: villager.location.x > at.x ? villager.location.x - 7 : villager.location.x + 7, y: at.y, z: villager.location.z });   // (in Hörweite)
  if (!villager.isValid) ok(false, "der Bewohner ist fort");
  else {
    const before = health(me).currentValue;
    ok(await strike(villager), "der Schlag trifft den Bewohner nicht");
    ok(await until(() => health(me).currentValue < before, 300), "der Spieler, der einen Bewohner schlug, kommt ungeschoren davon");
  }
  golem.remove();
  // Der gebaute hält still
  const own = dimension.spawnEntity(GOLEM, { x: at.x + 2, y: at.y, z: at.z + 2 });
  own.triggerEvent("minecraft:from_player");
  await system.waitTicks(10);
  if (villager.isValid) {
    health(me).resetToMaxValue();
    const before = health(me).currentValue;
    ok(await strike(villager), "der zweite Schlag trifft den Bewohner nicht");
    await system.waitTicks(120);
    ok(health(me).currentValue >= before, "der eigene Eisenwächter schlägt seinen Herrn");
  }
  // Die Mohnblume
  if (villager.isValid) {
    own.teleport({ x: villager.location.x + 2, y: at.y, z: villager.location.z });
    ok(offerFlower(own), "er bietet dem Bewohner keine Blume an");
    await system.waitTicks(5);
    const holds = () => dimension.runCommand("testfor @e[type=iron_golem,hasitem={item=poppy,location=slot.weapon.mainhand}]").successCount;
    equal(holds(), 1, "die Mohnblume in der Hand");
    await system.waitTicks(110);
    equal(holds(), 0, "danach ist die Hand leer");
  }
  // Verlaufen: ungesehen steht er wieder auf seinem Posten
  me.teleport({ x: at.x, y: at.y, z: at.z });
  const pad = x => dimension.runCommand(`fill ${x - 3} ${at.y - 1} -3 ${x + 3} ${at.y - 1} 3 stone`);
  pad(-43), pad(43);
  own.teleport({ x: 43.5, y: at.y, z: 0.5 });
  own.setDynamicProperty(HOME, { x: -42.5, y: at.y, z: 0.5 });
  ok(await until(() => own.isValid && own.location.x < -30, 260), `er findet nicht zurück: ${own.isValid && Math.round(own.location.x)}`);
  for (const x of [-43, 43]) dimension.runCommand(`fill ${x - 3} ${at.y - 1} -3 ${x + 3} ${at.y - 1} 3 air`);
  clear(dimension, own, villager);
}, { seconds: 100 });

probe("mosslings", async ({ ok, equal, player, dimension, at }) => {
  const { me } = await player({ mode: "Creative" });
  const spawn = (id, i) => dimension.spawnEntity(id, { x: at.x - 9 + (i % 5) * 4.5, y: at.y, z: at.z - 4 + Math.floor(i / 5) * 8 });
  const moss = e => (e.typeId.startsWith("kingdomsatwar:") ? e.getProperty("kingdomsatwar:moos") : e.runCommand("testfor @s[hasitem={item=moss_carpet,location=slot.weapon.offhand}]").successCount === 1);
  const before = SPIDERS.map(spawn);
  await system.waitTicks(5);
  ok(before.every(e => !moss(e)), "sonst sind es Spinnen");
  answers(me, ["kingdomsatwar.configuration.spiderLook.moosling"]);
  await openMossy(me);
  await system.waitTicks(3);
  ok(mossy(), "der Schalter steht auf Mooslinge");
  for (const e of before) ok(e.isValid && moss(e), `${e.isValid && e.typeId} ist kein Moosling geworden`);
  const later = ["minecraft:cave_spider", "kingdomsatwar:spiderling"].map(spawn);
  await system.waitTicks(5);
  for (const e of later) ok(moss(e), `neu erschienen: ${e.typeId}`);
  later[0].kill();
  await system.waitTicks(40);
  equal(dimension.getEntities({ type: "minecraft:item" }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:moss_carpet").length, 0, "Teppiche auf dem Boden");
  setMossy(false);
  await system.waitTicks(3);
  ok(before.every(e => e.isValid && !moss(e)), "wieder Spinnen");
  clear(dimension, before, later);
}, { seconds: 30 });

probe("jellyfish bucket", async ({ ok, equal, player, dimension, at }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container, FULL = "kingdomsatwar:glow_jellyfish_bucket";
  const jelly = dimension.spawnEntity("kingdomsatwar:glow_jellyfish", { x: at.x + 1.5, y: at.y, z: at.z });
  await system.waitTicks(3);
  jelly.setProperty("kingdomsatwar:look", 2);
  await system.waitTicks(3);                                       // (eine Eigenschaft gilt erst im nächsten Tick)
  jelly.nameTag = "Glimmer";
  bag.setItem(0, new ItemStack("minecraft:water_bucket"));
  await act("interactEntity", jelly.id);
  await system.waitTicks(5);
  ok(!jelly.isValid && bag.getItem(0)?.typeId === FULL, `gefangen: ${bag.getItem(0)?.typeId}`);
  const spot = { x: Math.floor(at.x) + 2, y: at.y - 1, z: Math.floor(at.z) };
  await act("lookAt", spot);
  await act("useOnBlock", 0, spot, "Up");
  await system.waitTicks(10);
  const [again] = near(dimension, "kingdomsatwar:glow_jellyfish", at, 8);
  if (ok(again, "sie schwimmt nicht wieder")) equal(`${again.getProperty("kingdomsatwar:look")} ${again.nameTag}`, "2 Glimmer", "Gestalt und Name");
  equal(dimension.getBlock({ x: spot.x, y: at.y, z: spot.z })?.typeId, "minecraft:water", "Wasser ausgegossen");
  equal(bag.getItem(0)?.typeId, "minecraft:bucket", "der leere Eimer");
  dimension.setBlockType({ x: spot.x, y: at.y, z: spot.z }, "minecraft:air");
  clear(dimension, again);
}, { seconds: 20 });

probe("tipped arrows", async ({ ok, equal, player, dimension, at }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container, TIP = "kingdomsatwar:tipped_arrow_long_stone_skin";
  const count = id => Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(s => s?.typeId === id).reduce((n, s) => n + s.amount, 0);
  bag.setItem(0, new ItemStack("minecraft:bow"));
  bag.setItem(1, new ItemStack(TIP, 3));
  bag.setItem(2, new ItemStack("minecraft:arrow", 5));
  const cow = dimension.spawnEntity("minecraft:cow", { x: at.x + 6, y: at.y, z: at.z });
  cow.addEffect("slowness", 400, { amplifier: 9, showParticles: false });
  const shoot = async () => {
    await act("lookAtEntity", cow.id);
    await act("use", 0);
    await system.waitTicks(24);
    await act("stopUse");
    await system.waitTicks(16);
  };
  for (let i = 0; i < 3 && cow.isValid && !level(cow, "stone_skin"); i++) await shoot();
  ok(cow.isValid && level(cow, "stone_skin") > 0, "der Trank wirkt beim Getroffenen nicht");
  equal(left(cow, "stone_skin") > 100, true, "ein Achtel der langen Zeit");
  ok(count(TIP) < 3, "ein getränkter Pfeil ist fort");
  equal(count("minecraft:arrow"), 5, "die gewöhnlichen bleiben");
  // daneben: Man hebt den getränkten wieder auf
  const before = count(TIP);
  await act("lookAt", { x: at.x - 5, y: at.y - 1, z: at.z });
  await act("use", 0);
  await system.waitTicks(12);
  await act("stopUse");
  await system.waitTicks(20);
  equal(count(TIP), before - 1, "verschossen");
  const [shot] = near(dimension, "kingdomsatwar:tipped_arrow_shot", at, 16);
  if (ok(shot, "er steckt nicht im Boden")) {
    me.teleport(shot.location);
    await system.waitTicks(20);
    equal(count(TIP), before, "wieder aufgehoben");
  }
  clear(dimension, cow, near(dimension, "kingdomsatwar:tipped_arrow_shot", at, 30));
}, { seconds: 40 });
