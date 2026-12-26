import { BlockPermutation, BlockVolume, ItemStack, world } from "@minecraft/server";
import { answers, probe } from "./lib/probe.js";
import { life, round, stage } from "./lib/fight.js";
import { answer, ask, on } from "../core/bus.js";
import { give } from "../core/effects.js";
import { boost, flightOf, wingsOf } from "../gear/wings.js";
import { markCount } from "../gear/reveal.js";
import { shine } from "../gear/beacon.js";
import { resting } from "../gear/lib.js";
import { cool, SEAS } from "../gear/sea.js";
import { throwDie } from "../gear/things.js";
const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const surveys = [];
on("survey", e => surveys.push([e.min, e.max]));

probe("gear_schwingen", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const body = me.getComponent("minecraft:equippable"), chest = () => body.getEquipment("Chest");
  for (const [name, faster] of [["fae_elytra", 0.5], ["star_wings", 0.9], ["creator_wings", 1], ["glitch_wings", 0], ["wyvernit_glider", 0]]) {
    const stack = new ItemStack(`kingdomsatwar:${name}`);
    stack.setDynamicProperty("kaw:probe", "bleibt");
    const life0 = stack.getComponent("minecraft:durability");
    if (life0) life0.damage = 5;
    s.put("Chest", stack);
    await wait(6);
    const ground = chest()?.typeId;
    me.teleport({ x: at.x - 10, y: at.y + 40, z: at.z - 14 }, { rotation: { x: 0, y: 0 } });
    await wait(10);
    const air = chest()?.typeId;
    await act("glide", true);
    await wait(20);
    const gliding = me.isGliding, known = ask("wings", { player: me }, "?"), before = me.getVelocity(), from = { ...me.location };
    const went = boost(me);
    await wait(1);
    const after = me.getVelocity(), jump = Math.hypot(me.location.x - from.x, me.location.y - from.y, me.location.z - from.z);
    const gain = Math.hypot(after.x, after.y, after.z) - Math.hypot(before.x, before.y, before.z);
    await wait(24);
    const flown = flightOf(me);
    await act("glide", false);
    me.teleport(s.home);
    await wait(12);
    const back = chest(), wear = back?.getComponent("minecraft:durability");
    say(name, "Boden", ground, "Luft", air, "gleitet", gliding, "heißt", known, "Schub", went, round(gain * 10) / 10, "Sprung", round(jump), "Flug", flown.glide, "zurück", back?.typeId, "Abnutzung", wear?.damage ?? "keine", back?.getDynamicProperty("kaw:probe"));
    ok(ground === `kingdomsatwar:${name}` && air === "minecraft:elytra" && back?.typeId === `kingdomsatwar:${name}` && back.getDynamicProperty("kaw:probe") === "bleibt", `${name}: Tausch ${ground} -> ${air} -> ${back?.typeId}`);
    ok(gliding && known === name, `${name}: gleitet ${gliding}, heißt ${known}`);
    if (faster) ok(went && gain > faster * 0.6, `${name}: Schub ${round(gain * 10) / 10}`);
    if (name === "glitch_wings") ok(went && jump > 5, `${name}: blinzelt ${round(jump)} Blöcke`);
    if (name === "wyvernit_glider") ok(!went, `${name} hat keinen Antrieb`);
    if (wear && name !== "creator_wings") ok(wear.damage > 5, `${name}: nutzt sich nicht ab`);
  }
  // Zerrissene tragen nicht, und wer damit fällt, erfährt es
  const torn = new ItemStack("kingdomsatwar:fae_elytra"), left = torn.getComponent("minecraft:durability");
  left.damage = left.maxDurability - 1;
  s.put("Chest", torn);
  await wait(4);
  const early = resting(me, "wings_torn");
  me.teleport({ x: at.x - 10, y: at.y + 60, z: at.z - 14 });
  await wait(30);
  ok(!early && resting(me, "wings_torn") > 0 && chest()?.typeId === "kingdomsatwar:fae_elytra" && !me.isGliding, `Zerrissene Schwingen: ${chest()?.typeId}, Hinweis ${resting(me, "wings_torn")}`);
  me.teleport(s.home);
  await wait(12);
  // Flugbann: Die Schwingen fallen aus, danach tragen sie wieder
  s.put("Chest", "fae_elytra");
  me.teleport({ x: at.x - 10, y: at.y + 60, z: at.z - 14 });
  await wait(10);
  await act("glide", true);
  await wait(10);
  const flew = me.isGliding;
  give(me, "flight_ban", 60, 0, { quiet: true });
  await wait(8);
  const sink = me.getVelocity().y;
  say("Flugbann: gleitet", me.isGliding, "sinkt", round(sink * 100) / 100, "trägt", chest()?.typeId);
  ok(flew && sink < -0.3 && chest()?.typeId === "kingdomsatwar:fae_elytra", `Flugbann: sinkt ${sink}, trägt ${chest()?.typeId}`);
  await wait(60);
  say("nach dem Bann", chest()?.typeId, wingsOf(me), "Höhe", round(me.location.y - at.y));
  s.put("Chest", "minecraft:elytra");
  me.teleport({ x: at.x - 10, y: at.y + 60, z: at.z - 14 });
  await wait(4);
  await act("glide", true);
  await wait(8);
  const plainFlew = me.isGliding;
  give(me, "flight_ban", 40, 0, { quiet: true });
  await wait(10);
  const stopped = me.getVelocity().y < -0.3;
  me.teleport(s.home);
  await wait(50);
  const elytra = chest(), whole = elytra?.getComponent("minecraft:durability");
  ok(plainFlew && stopped && whole?.damage < 5, `Flugbann der Elytren: ${plainFlew} ${stopped} ${whole?.damage}`);
  s.put("Chest");
  await s.reset();
}, { seconds: 120 });

probe("gear_werkzeug", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const block = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z });
  const items = () => dimension.getEntities({ type: "minecraft:item", location: s.home, maxDistance: 12 }).map(e => {
    const { itemStack: i } = e.getComponent("minecraft:item");
    return `${i.typeId.split(":")[1]}*${i.amount}`;
  });
  const mine = async (name, target, ticks) => {
    await s.hold(name);
    await s.face({ x: target.x + 0.5, y: target.y + 0.5, z: target.z + 0.5 });
    await act("breakBlock", target, "South");
    await wait(ticks);
  };
  // Bergmannshammer: drei mal drei Stein
  dimension.runCommand(`fill ${at.x - 2} ${at.y} ${at.z + 3} ${at.x + 2} ${at.y + 3} ${at.z + 3} stone`);
  await mine("miner_hammer", { x: at.x, y: at.y + 1, z: at.z + 3 }, 40);
  let gone = 0;
  for (let x = -1; x <= 1; x++) for (let y = 0; y <= 2; y++) if (block(x, y, 3)?.isAir) gone++;
  say("Hammer", gone, "Blöcke,", items(), "Abnutzung", s.damageOf(), "außen", block(2, 1, 3)?.typeId);
  ok(gone === 9 && block(2, 1, 3)?.typeId === "minecraft:stone", `Hammer: ${gone} Blöcke`);
  dimension.runCommand(`fill ${at.x - 2} ${at.y} ${at.z + 3} ${at.x + 2} ${at.y + 3} ${at.z + 3} air`);
  await s.reset();
  // Adernbrecher: eine Ader aus sieben
  for (const [x, y, z] of [[0, 1, 3], [0, 2, 3], [1, 2, 4], [1, 1, 4], [2, 1, 5], [-1, 1, 4], [0, 1, 4]]) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, "minecraft:iron_ore");
  dimension.setBlockType({ x: at.x - 3, y: at.y + 1, z: at.z + 3 }, "minecraft:iron_ore");
  await mine("vein_breaker", { x: at.x, y: at.y + 1, z: at.z + 3 }, 50);
  say("Ader", items(), "Abnutzung", s.damageOf(), "fern", block(-3, 1, 3)?.typeId);
  ok(block(2, 1, 5)?.isAir && block(1, 2, 4)?.isAir && block(-3, 1, 3)?.typeId === "minecraft:iron_ore", "Adernbrecher");
  await s.reset();
  // Glutspitzhacke: Eisenerz kommt als Barren
  await mine("ember_pickaxe", { x: at.x - 3, y: at.y + 1, z: at.z + 3 }, 40);
  say("Glut", items());
  ok(items().some(i => i.startsWith("iron_ingot")), `Glutspitzhacke: ${items()}`);
  await s.reset();
  // Axt, Hacke, Schaufel an Holz und Boden der Mod
  const spot = { x: at.x, y: at.y, z: at.z + 2 };
  for (const [tool, before, after] of [["steel_axe", "kingdomsatwar:glimmerwood_log", "kingdomsatwar:stripped_glimmerwood_log"], ["minecraft:iron_axe", "kingdomsatwar:shadow_wood", "kingdomsatwar:stripped_shadow_wood"],
    ["steel_hoe", "kingdomsatwar:shadow_soil", "kingdomsatwar:shadow_farmland"], ["steel_shovel", "kingdomsatwar:shadow_grass", "kingdomsatwar:shadow_path"], ["steel_axe", "minecraft:oak_log", "minecraft:stripped_oak_log"]]) {
    dimension.setBlockType(spot, before);
    await s.hold(tool);
    await act("lookAt", { x: spot.x + 0.5, y: spot.y + 1, z: spot.z + 0.5 });
    await act("useOnBlock", 0, spot, "Up");
    await wait(4);
    ok(dimension.getBlock(spot)?.typeId === after, `${tool} an ${before}: ${dimension.getBlock(spot)?.typeId}`);
  }
  dimension.setBlockType(spot, "minecraft:air");
  await s.reset();
  // Erzspürer
  for (const [x, z] of [[4, 4], [-5, 2], [3, -6]]) dimension.setBlockType({ x: at.x + x, y: at.y - 1, z: at.z + z }, "minecraft:diamond_ore");
  await s.hold("ore_seeker");
  await act("use", 0);
  await act("stopUse");
  await wait(2);
  ok(markCount(me) >= 3 && s.cooldown("ore_seeker") > 180, `Erzspürer: ${markCount(me)} Zeichen, Rest ${s.cooldown("ore_seeker")}`);
  for (const [x, z] of [[4, 4], [-5, 2], [3, -6]]) dimension.setBlockType({ x: at.x + x, y: at.y - 1, z: at.z + z }, "minecraft:stone");
  // Seelenklang
  const husk = await s.dummy(8, 0, "minecraft:husk");
  await s.hold("soul_chime");
  const marks = markCount(me);
  await act("use", 0);
  await act("stopUse");
  await wait(2);
  ok(markCount(me) > marks && s.cooldown("soul_chime") > 580, `Seelenklang: ${markCount(me) - marks} neue Zeichen, Rest ${s.cooldown("soul_chime")}`);
  husk.remove();
  // Würfel
  await wait(8);
  await s.hold("master_die");
  await act("use", 0);
  await act("stopUse");
  ok(s.cooldown("master_die") > 5900, `Würfel: Rest ${s.cooldown("master_die")}`);
  await s.reset();
  throwDie(me, 20);
  await wait(2);
  ok(me.getEffect("strength")?.amplifier === 1, "Zwanzig: Stärke II");
  await s.reset();
  throwDie(me, 1);
  await wait(2);
  ok(!!me.getEffect("weakness"), "Eins: Patzer");
  await s.reset();
  // Gezeitenhorn (ohne Bauwerke antwortet nur der Wind)
  await s.hold("tide_horn");
  await act("use", 0);
  await act("stopUse");
  ok(s.cooldown("tide_horn") > 40, `Horn: Rest ${s.cooldown("tide_horn")}`);
  // Am Ort eines Besiegten nimmt es ein Herz des Meeres aus dem Gepäck (in die andere Hand lässt Bedrock es nicht). Den Krakenschlund gibt es in der
  // Oberwelt nicht, darum darf ihn die Probe hierher legen
  let maw = { ...at }, calls = 0;
  answer("locate", ({ id }) => (id === "kraken_maw" ? maw : undefined));
  answer("defeated_here", () => maw && true);
  answer("recall_boss", () => maw && !!++calls);
  const bag = me.getComponent("minecraft:inventory").container, hearts = () => (bag.getItem(20)?.typeId === "minecraft:heart_of_the_sea" ? bag.getItem(20).amount : 0);
  const blow = async () => (await wait(70), await s.hold("tide_horn"), await act("use", 0), await act("stopUse"));
  await blow();
  ok(calls === 0, "ohne Gabe kommt niemand");
  bag.setItem(20, new ItemStack("minecraft:heart_of_the_sea", 2));
  await blow();
  ok(calls === 1 && hearts() === 1, `mit einem Herz: ${calls} Rufe, noch ${hearts()} Herzen`);
  await blow();
  ok(calls === 2 && hearts() === 0, `das letzte Herz: ${calls} Rufe, noch ${hearts()} Herzen`);
  maw = undefined;
  // Vermessungsstab: zwei Ecken, dann der Plan
  const tap = async (x, z) => {
    await act("lookAt", { x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 });
    await act("useOnBlock", 0, { x: at.x + x, y: at.y - 1, z: at.z + z }, "Up");
    await wait(12);
  };
  await wait(8);
  await s.hold("surveyors_rod");
  await tap(1, 2);
  await tap(-2, 3);
  await act("sneak", true);
  await wait(4);
  await tap(0, 2);
  say("Vermessen", surveys);
  ok(surveys.length === 1 && surveys[0][1].x - surveys[0][0].x === 3 && surveys[0][1].z - surveys[0][0].z === 1, `Vermessungsstab: ${JSON.stringify(surveys)}`);
  await s.reset();
  // Klingen zerschneiden Spinnweben, und es fällt der Faden
  const net = { x: at.x, y: at.y, z: at.z + 2 };
  for (const [blade, web] of [["steel_sword", "minecraft:web"], ["phase_blade", "minecraft:web"], ["throwing_knife", "minecraft:web"], ["steel_sword", "kingdomsatwar:star_web"], ["throwing_knife", "kingdomsatwar:star_web"], ["minecraft:iron_sword", "kingdomsatwar:star_web"]]) {
    dimension.setBlockType(net, web);
    await s.hold(blade);
    await act("lookAt", { x: net.x + 0.5, y: net.y + 0.5, z: net.z + 0.5 });
    await act("breakBlock", net, "North");
    await wait(14);
    const cut = dimension.getBlock(net).isAir, threads = dimension.getEntities({ type: "minecraft:item", location: s.home, maxDistance: 8 }).filter(e => e.getComponent("minecraft:item").itemStack.typeId === "minecraft:string");
    ok(cut && threads.length + (s.bag.getItem(1)?.typeId === "minecraft:string" ? 1 : 0) > 0, `${blade}: ${web} ${cut ? "zerschnitten, aber kein Faden" : "hält"}`);
    await act("stopBreak");
    dimension.setBlockType(net, "minecraft:air");
    for (const e of dimension.getEntities({ type: "minecraft:item", location: s.home, maxDistance: 12 })) e.remove();
    s.bag.setItem(1);
  }
  await s.reset();
  // Die Regeln des Urmeers (für die Probe gelten sie kurz auch hier): Lava bleibt im Eimer, der Schwamm nimmt nur sich selbst voll
  SEAS.add(dimension.id);
  const cell = { x: at.x + 1, y: at.y, z: at.z + 2 }, pool = { ...cell, x: cell.x + 1 }, box = { ...cell, x: at.x - 2 }, over = { ...box, y: box.y + 1 }, typeAt = p => dimension.getBlock(p)?.typeId.slice(10);
  await s.hold("minecraft:lava_bucket");
  await tap(1, 2);
  ok(s.bag.getItem(0)?.typeId === "minecraft:lava_bucket" && typeAt(cell) === "air", `Urmeer: ${s.bag.getItem(0)?.typeId}, dort ${typeAt(cell)}`);
  dimension.setBlockType(pool, "minecraft:water");
  await s.hold("minecraft:sponge", 2);
  await tap(1, 2);
  ok(typeAt(cell) === "wet_sponge" && /water/.test(typeAt(pool)) && s.bag.getItem(0)?.amount === 1, `Urmeer: Schwamm ${typeAt(cell)}, Wasser ${typeAt(pool)}, übrig ${s.bag.getItem(0)?.amount}`);
  dimension.setBlockType(pool, "minecraft:air");
  dimension.setBlockType(cell, "minecraft:air");
  dimension.setBlockPermutation(box, BlockPermutation.resolve("minecraft:dispenser", { facing_direction: 1 }));
  dimension.getBlock(box).getComponent("minecraft:inventory").container.setItem(3, new ItemStack("minecraft:bucket"));
  dimension.setBlockType(over, "minecraft:lava");
  const cooled = cool(me), full = dimension.getBlock(box).getComponent("minecraft:inventory").container.getItem(3)?.typeId;
  ok(cooled === 1 && !/lava/.test(typeAt(over)) && full === "minecraft:lava_bucket", `Urmeer: Werfer ${cooled} ${typeAt(over)} ${full}`);
  SEAS.delete(dimension.id);
  dimension.setBlockType(box, "minecraft:air");
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 4} ${at.x + 8} ${at.y + 1} ${at.z + 8} air replace flowing_water`);
  await s.reset();
  // Leuchtfeuer auf unseren Blöcken, bezahlt mit einem unserer Steine; darüber ein Notenblock-Klang aus Kristall
  const foot = (block, height) => dimension.fillBlocks(new BlockVolume({ x: at.x, y: at.y + height, z: at.z + 3 }, { x: at.x + 2, y: at.y + height, z: at.z + 5 }), block), lamp = { x: at.x + 1, y: at.y + 1, z: at.z + 4 };
  foot("kingdomsatwar:echo_crystal_block", 0);
  dimension.setBlockType(lamp, "minecraft:beacon");
  say("Notenblock", dimension.getBlock({ ...lamp, y: at.y }).getComponent("minecraft:instrument_sound")?.getInstrumentName("Up"));
  await s.hold("echo_crystal", 2);
  await act("lookAt", { x: lamp.x + 0.5, y: lamp.y + 0.5, z: lamp.z + 0.5 });
  answers(me, ["potion.digSpeed"]);
  await act("useOnBlock", 0, lamp, "North");
  await wait(8);
  ok(me.getEffect("haste")?.duration > 150 && s.bag.getItem(0)?.amount === 1, `Leuchtfeuer: Eile ${me.getEffect("haste")?.duration}, übrig ${s.bag.getItem(0)?.amount}`);
  dimension.setBlockType({ ...lamp, x: at.x }, "minecraft:air");
  dimension.setBlockType({ x: at.x, y: at.y, z: at.z + 3 }, "minecraft:stone");
  ok(shine(dimension.getBlock(lamp)) === 0, "Leuchtfeuer: leuchtet ohne Sockel");
  foot("minecraft:air", 1);
  foot("minecraft:air", 0);
  await s.reset();
  ok(life(me) > 0);
}, { seconds: 150 });
world.afterEvents.playerLeave.subscribe(() => {});
