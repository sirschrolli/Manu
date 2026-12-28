// Proben für das, was die Blöcke der Mod von selbst tun (bp/scripts/blocks): bauen, stützen, verbinden, öffnen, wachsen, fallen, wirken.
import { BlockPermutation, BlockVolume, EnchantmentTypes, EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const K = "kingdomsatwar:";
const spot = (at, x, y = 0, z = 0) => ({ x: at.x + x, y: at.y + y, z: at.z + z });
const hold = (me, id, amount = 1) => me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Mainhand, id ? new ItemStack(id, amount) : undefined);
const held = me => me.getComponent("minecraft:equippable").getEquipment(EquipmentSlot.Mainhand)?.amount ?? 0;
const state = (d, at, name) => d.getBlock(at).permutation.getState(name);
const put = (d, at, id, states) => d.setBlockPermutation(at, BlockPermutation.resolve(id.includes(":") ? id : K + id, states));
const id = (d, at) => d.getBlock(at).typeId.replace(K, "").replace("minecraft:", "");
const items = (d, at, r = 3) => d.getEntities({ type: "minecraft:item", location: at, maxDistance: r }).map(e => `${e.getComponent("minecraft:item").itemStack.typeId.replace(/^.*:/, "")} ${e.getComponent("minecraft:item").itemStack.amount}`).sort();
const sweep = d => d.getEntities({ type: "minecraft:item" }).forEach(e => e.remove());

probe("Blöcke: stapeln", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 1.5 } }), a = spot(at, 0);
  hold(me, K + "medieval_stone_slab", 4);
  await act("useOnBlock", 0, spot(a, 0, -1), "Up"); await wait(10);
  equal([id(d, a), state(d, a, "kaw:double")], ["medieval_stone_slab", false], "eine Stufe");
  await act("useOnBlock", 0, a, "Up"); await wait(10);
  equal([state(d, a, "kaw:double"), held(me)], [true, 2], "zweite Stufe daraufgelegt");
  await act("useOnBlock", 0, a, "Up"); await wait(10);
  equal([id(d, spot(a, 0, 1)), held(me)], ["medieval_stone_slab", 1], "dritte Stufe steht darüber");
  const b = spot(at, 3);
  hold(me, K + "ash_layer", 9);
  for (let i = 0; i < 3; i++) { await act("useOnBlock", 0, i ? b : spot(b, 0, -1), "Up"); await wait(10); }
  equal([id(d, b), state(d, b, "kaw:layers"), held(me)], ["ash_layer", 3, 6], "drei Lagen Asche");
  const c = spot(at, -3);
  hold(me, K + "cockle_shells", 5);
  for (let i = 0; i < 4; i++) { await act("useOnBlock", 0, i ? c : spot(c, 0, -1), "Up"); await wait(10); }
  equal([id(d, c), state(d, c, "kaw:shells")], ["cockle_shells", 3], "drei Muscheln");
  hold(me, "minecraft:iron_axe");
  put(d, spot(at, 0, 0, 3), "shadow_log", { "minecraft:block_face": "east" });
  await act("useOnBlock", 0, spot(at, 0, 0, 3), "North"); await wait(10);
  equal([id(d, spot(at, 0, 0, 3)), state(d, spot(at, 0, 0, 3), "minecraft:block_face")], ["stripped_shadow_log", "east"], "entrindet");
  hold(me, "minecraft:iron_hoe");
  put(d, spot(at, 2, -1, 3), "shadow_grass");
  await act("useOnBlock", 0, spot(at, 2, -1, 3), "Up"); await wait(10);
  equal(id(d, spot(at, 2, -1, 3)), "shadow_farmland", "gepflügt");
  // Gras weicht, wenn man dorthin baut
  hold(me, "minecraft:stone", 8);
  put(d, spot(at, -2, -1, 3), "shadow_grass"); put(d, spot(at, -2, 0, 3), "shadow_sprouts");
  await act("useOnBlock", 0, spot(at, -2, 0, 3), "Up"); await wait(10);
  equal([id(d, spot(at, -2, 0, 3)), id(d, spot(at, -2, 1, 3))], ["stone", "air"], "Schattenhalme weichen");
}, { seconds: 60 });

probe("Blöcke: verbinden und stützen", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } });
  // Mauer: gerade durch, darüber eine zweite, daneben ein voller Block und ein Tor
  for (const x of [0, 1, 2]) put(d, spot(at, x), "medieval_stone_wall");
  put(d, spot(at, 3), "minecraft:stone"); await wait(4);
  const sides = p => ["north", "south", "west", "east"].filter(s => state(d, p, `minecraft:connection_${s}`)).join(" ");
  equal([sides(spot(at, 0)), sides(spot(at, 1)), sides(spot(at, 2))], ["east", "west east", "west east"], "Mauer verbindet sich");
  equal([state(d, spot(at, 1), "kaw:tall"), state(d, spot(at, 1), "kaw:post")], [false, false], "gerade Mauer ohne Pfosten");
  put(d, spot(at, 1, 1), "minecraft:stone"); await wait(4);
  equal(state(d, spot(at, 1), "kaw:tall"), true, "unter einem Block reicht sie hoch");
  put(d, spot(at, 0, 0, 1), "shadow_fence_gate", { "minecraft:cardinal_direction": "east" }); await wait(4);
  ok(/south/.test(sides(spot(at, 0))), `Mauer am Tor: ${sides(spot(at, 0))}`);
  for (const x of [-3, -4]) put(d, spot(at, x), "oak_table"); await wait(4);
  equal([state(d, spot(at, -3), "kaw:west"), state(d, spot(at, -4), "kaw:east")], [true, true], "Tische rücken zusammen");
  put(d, spot(at, -3, 0, 2), "leaded_glass_pane"); put(d, spot(at, -4, 0, 2), "leaded_glass_pane"); await wait(4);
  ok(/west/.test(sides(spot(at, -3, 0, 2))), "Scheiben verbinden sich");
  // Laterne hängt an der Decke, der Leuchter an der Wand; fehlt der Halt, fallen sie
  put(d, spot(at, 0, 3, 3), "minecraft:stone"); hold(me, K + "steel_lantern", 2);
  await act("useOnBlock", 0, spot(at, 0, 3, 3), "Down"); await wait(4);
  equal([id(d, spot(at, 0, 2, 3)), state(d, spot(at, 0, 2, 3), "kaw:hanging")], ["steel_lantern", true], "Laterne hängt");
  sweep(d); d.setBlockType(spot(at, 0, 3, 3), "minecraft:air"); await wait(6);
  equal([id(d, spot(at, 0, 2, 3)), items(d, spot(at, 0, 1, 3), 5)], ["air", ["steel_lantern 1"]], "ohne Decke fällt sie herunter");
  put(d, spot(at, -2, 3, 3), "minecraft:sea_lantern"); put(d, spot(at, -2, 2, 3), "chandelier"); put(d, spot(at, -3, 2, 3), "minecraft:stone"); await wait(6);
  equal(id(d, spot(at, -2, 2, 3)), "chandelier", "unter einer Seelaterne hält der Kronleuchter");
  put(d, spot(at, 3, 1, 3), "minecraft:stone"); hold(me, K + "candle_sconce", 1);
  await act("useOnBlock", 0, spot(at, 3, 1, 3), "North"); await wait(4);
  equal([id(d, spot(at, 3, 1, 2)), state(d, spot(at, 3, 1, 2), "minecraft:cardinal_direction")], ["candle_sconce", "north"], "Leuchter an der Wand");
  hold(me, K + "chandelier", 1);
  await act("useOnBlock", 0, spot(at, -1, -1, 3), "Up"); await wait(4);
  equal(id(d, spot(at, -1, 0, 3)), "air", "ein Kronleuchter steht nicht auf dem Boden");
  sweep(d); put(d, spot(at, 5, 0, 0), "amber_cluster"); d.setBlockType(spot(at, 5, -1, 0), "minecraft:air"); await wait(6);
  equal(id(d, spot(at, 5, 0, 0)), "air", "Bernstein fällt ohne Boden");
}, { seconds: 60 });

probe("Blöcke: Türen und Geheimnisse", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } });
  await act("lookAt", { x: at.x + 0.5, y: at.y + 1, z: at.z + 0.5 }); await wait(4);
  hold(me, K + "shadow_door", 2);
  await act("useOnBlock", 0, spot(at, 0, -1), "Up"); await wait(5);
  equal([id(d, at), id(d, spot(at, 0, 1)), state(d, spot(at, 0, 1), "minecraft:multi_block_part")], ["shadow_door", "shadow_door", 1], "Tür steht in zwei Teilen");
  hold(me); await act("interactBlock", at, "North"); await wait(5);
  equal([state(d, at, "kaw:open"), state(d, spot(at, 0, 1), "kaw:open")], [true, true], "Tür offen, beide Hälften");
  await act("interactBlock", spot(at, 0, 1), "North"); await wait(5);
  equal(state(d, at, "kaw:open"), false, "oben angetippt schließt sie");
  // (meist nach drei Ticks; erfährt sie nichts davon, sieht sie selbst nach, siehe „Türen am Strom“)
  put(d, spot(at, 1), "minecraft:redstone_block"); await wait(30);
  equal(state(d, at, "kaw:open"), true, "Redstone öffnet");
  d.setBlockType(spot(at, 1), "minecraft:air"); await wait(30);
  equal(state(d, at, "kaw:open"), false, "und schließt wieder");
  hold(me, K + "shadow_door", 1); await act("useOnBlock", 0, spot(at, state(d, at, "kaw:hinge") === "left" ? -1 : 1, -1), "Up"); await wait(5);
  const twin = spot(at, state(d, at, "kaw:hinge") === "left" ? -1 : 1);
  equal([id(d, twin), state(d, at, "kaw:hinge") !== state(d, twin, "kaw:hinge")], ["shadow_door", true], "Doppeltür: Die Angeln sitzen außen");
  put(d, spot(at, 4), "shadow_fence_gate", { "minecraft:cardinal_direction": "north" }); hold(me);
  me.teleport({ x: at.x + 4.5, y: at.y, z: at.z - 1.5 }, { rotation: { x: 0, y: 0 } }); await wait(4);
  await act("interactBlock", spot(at, 4), "North"); await wait(5);
  equal([state(d, spot(at, 4), "kaw:open"), state(d, spot(at, 4), "minecraft:cardinal_direction")], [true, "south"], "Tor schwingt vom Spieler weg");
  // Das lockere Buch öffnet Geheimsteine und lässt Stufen aus der Wand kommen
  put(d, spot(at, -3), "loose_book"); for (const y of [0, 1]) put(d, spot(at, -5, y), "secret_bricks");
  for (const [z, y] of [[2, 0], [3, 1]]) put(d, spot(at, -5, y, z), "step_stone", { "minecraft:cardinal_direction": "east" });
  me.teleport({ x: at.x - 2.5, y: at.y, z: at.z - 1.5 }); await wait(4);
  await act("interactBlock", spot(at, -3), "North"); await wait(16);
  equal([state(d, spot(at, -5, 1), "kaw:open"), id(d, spot(at, -4, 0, 2)), id(d, spot(at, -4, 1, 3))], [true, "secret_step", "secret_step"], "Buch gezogen: Durchgang und Treppe");
  await wait(20); await act("interactBlock", spot(at, -3), "North"); await wait(20);
  equal([state(d, spot(at, -5, 1), "kaw:open"), id(d, spot(at, -4, 0, 2))], [false, "air"], "noch einmal: wieder zu");
}, { seconds: 70 });

// Das Spiel meldet einer Tür ihren Strom nicht immer (blocks/doors.js): kurz angetippt, von Hand bewegt, ein Draht, der nur vorbeiführt
probe("Blöcke: Türen am Strom", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } }), took = { auf: [], zu: [], kurz: [] };
  const until = async (here, open) => {
    for (let n = 0; n < 60; n++) {
      if (state(d, here, "kaw:open") === open) return n;
      await wait(1);
    }
    return 60;
  };
  for (const dx of [-6, 0, 7]) {
    const here = spot(at, dx), power = spot(at, dx + 1), touch = async part => { await act("interactBlock", spot(here, 0, part), "North"); await wait(5); };
    me.teleport({ x: here.x + 0.5, y: here.y, z: here.z - 2.5 });
    await act("lookAt", { x: here.x + 0.5, y: here.y + 1, z: here.z + 0.5 });
    await wait(4);
    hold(me, K + "shadow_door", 2);
    await act("useOnBlock", 0, spot(here, 0, -1), "Up");
    await wait(5);
    hold(me);
    for (let i = 0; i < 8; i++) {
      // von Hand auf und zu, dann Strom, und nach einer Weile keiner mehr
      await touch(0);
      await touch(1);
      put(d, power, "minecraft:redstone_block");
      took.auf.push(await until(here, true));
      await wait(25);
      equal(state(d, here, "kaw:open"), true, "mit Strom bleibt sie offen");
      d.setBlockType(power, "minecraft:air");
      took.zu.push(await until(here, false));
      await wait(15);
      // nur ganz kurz Strom
      put(d, power, "minecraft:redstone_block");
      await until(here, true);
      d.setBlockType(power, "minecraft:air");
      took.kurz.push(await until(here, false));
      await wait(15);
    }
    // Von Hand geschlossen bleibt sie zu, auch wenn der Strom noch da ist und wenn er geht
    put(d, power, "minecraft:redstone_block");
    await until(here, true);
    await wait(20);
    await touch(0);
    await wait(30);
    const shut = state(d, here, "kaw:open");
    d.setBlockType(power, "minecraft:air");
    await wait(30);
    equal([shut, state(d, here, "kaw:open")], [false, false], "von Hand geschlossen bleibt sie zu");
    // Ein Draht, der hinter ihr vorbeiführt, gilt ihr nicht
    for (let x = -2; x <= 2; x++) put(d, spot(here, x, 0, 1), "minecraft:redstone_wire");
    put(d, spot(here, 3, 0, 1), "minecraft:redstone_block");
    await wait(40);
    equal([d.getBlock(spot(here, 0, 0, 1)).getRedstonePower() > 0, state(d, here, "kaw:open")], [true, false], "ein Draht, der nur vorbeiführt, öffnet sie nicht");
    for (let x = -2; x <= 3; x++) d.setBlockType(spot(here, x, 0, 1), "minecraft:air");
    await wait(10);
    d.setBlockType(here, "minecraft:air");
    await wait(5);
  }
  sweep(d);
  console.warn(`[KAW] MESSUNG Türen am Strom: auf nach ${took.auf.join(" ")}, zu nach ${took.zu.join(" ")}, nach kurzem Strom zu nach ${took.kurz.join(" ")} Ticks`);
  ok(Math.max(...took.auf) < 30, `geht erst nach ${Math.max(...took.auf)} Ticks auf`);
  ok(Math.max(...took.zu, ...took.kurz) < 30, `geht erst nach ${Math.max(...took.zu, ...took.kurz)} Ticks zu`);
}, { seconds: 200 });

probe("Blöcke: wachsen", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } });
  put(d, spot(at, 0, -1), "minecraft:farmland", { moisturized_amount: 7 }); put(d, at, "tomatoes");
  hold(me, "minecraft:bone_meal", 20);
  await act("useOnBlock", 0, at, "Up"); await wait(4);
  ok(state(d, at, "kaw:age") >= 2 && held(me) === 19, `Knochenmehl: Alter ${state(d, at, "kaw:age")}, noch ${held(me)}`);
  put(d, spot(at, 2, -1), "minecraft:grass_block"); put(d, spot(at, 2), "strawberry_bush", { "kaw:age": 3 }); hold(me); sweep(d);
  await act("interactBlock", spot(at, 2), "North"); await wait(5);
  const picked = items(d, spot(at, 2), 3).concat([...Array(36).keys()].map(i => me.getComponent("minecraft:inventory").container.getItem(i)).filter(s => s?.typeId === K + "strawberries").map(s => `strawberries ${s.amount}`));
  ok(state(d, spot(at, 2), "kaw:age") === 1 && picked.some(p => /^strawberries [23]$/.test(p)), `gepflückt: ${picked}`);
  // ein Setzling wird ein Baum – aber nicht durch ein Haus
  put(d, spot(at, -8, -1, 8), "shadow_soil"); put(d, spot(at, -8, 0, 8), "shadow_sapling", { "kaw:stage": 1 });
  me.teleport({ x: at.x - 7.5, y: at.y, z: at.z + 5.5 }); hold(me, "minecraft:bone_meal", 40); await wait(4);
  for (let i = 0; i < 12 && id(d, spot(at, -8, 0, 8)) === "shadow_sapling"; i++) { await act("useOnBlock", 0, spot(at, -8, 0, 8), "Up"); await wait(12); }
  equal(id(d, spot(at, -8, 0, 8)), "shadow_log", "Setzling wird ein Schattenbaum");
  const leaves = () => { let n = 0; for (let x = -15; x <= 0; x++) for (let y = 0; y < 14; y++) for (let z = 1; z <= 16; z++) if (id(d, spot(at, x, y, z)) === "shadow_leaves") n++; return n; };
  const before = leaves(); ok(before > 20, `Laub: ${before}`);
  // der Stamm fällt, das Laub hinterher
  for (let y = 0; y < 14; y++) for (let x = -13; x <= -3; x++) for (let z = 3; z <= 13; z++) if (/shadow_(log|wood)/.test(id(d, spot(at, x, y, z)))) d.runCommand(`setblock ${at.x + x} ${at.y + y} ${at.z + z} air destroy`);
  await wait(620); const after = leaves(); ok(after === 0, `nach dem Fällen noch ${after} von ${before} Blättern`);
  // zu eng: Der Setzling bleibt einer
  put(d, spot(at, 8, -1, 8), "shadow_soil"); put(d, spot(at, 8, 0, 8), "shadow_sapling", { "kaw:stage": 1 }); d.runCommand(`fill ${at.x + 5} ${at.y + 2} ${at.z + 5} ${at.x + 11} ${at.y + 2} ${at.z + 11} stone`);
  me.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 5.5 }); hold(me, "minecraft:bone_meal", 40); await wait(4);
  for (let i = 0; i < 6; i++) { await act("useOnBlock", 0, spot(at, 8, 0, 8), "Up"); await wait(8); }
  equal([id(d, spot(at, 8, 0, 8)), id(d, spot(at, 8, 2, 8))], ["shadow_sapling", "stone"], "unter einem Dach wächst nichts");
}, { seconds: 120 });

probe("Blöcke: Setzlinge von Minecraft", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } });
  const count = (name, a, r = 7) => {
    let n = 0;
    for (const where of d.getBlocks(new BlockVolume(spot(a, -r, 0, -r), spot(a, r, 34, r)), { includeTypes: [`minecraft:${name}`] }, true).getBlockLocationIterator()) n += where ? 1 : 0;
    return n;
  };
  const go = async a => { me.teleport({ x: a.x + 0.5, y: at.y, z: a.z - 1.5 }); await wait(4); };
  // gepflanzt und zweimal alt geworden: eine Eiche in neuer Gestalt (die von Minecraft hätte sechs Stämme und keine 60 Blätter)
  const a = spot(at, -8, 0, 7); put(d, spot(a, 0, -1), "minecraft:grass_block");
  await go(a); hold(me, "minecraft:oak_sapling"); await wait(4);
  await act("useOnBlock", 0, spot(a, 0, -1), "Up"); await wait(6);
  equal(id(d, a), "oak_sapling", "gepflanzt");
  put(d, a, "minecraft:oak_sapling", { age_bit: true }); await wait(45);
  equal([id(d, a), state(d, a, "age_bit")], ["oak_sapling", false], "beim ersten Mal treibt er nur aus");
  put(d, a, "minecraft:oak_sapling", { age_bit: true }); await wait(60);
  ok(id(d, a) === "oak_log" && count("oak_log", a) >= 8 && count("oak_leaves", a) > 80, `Eiche: ${count("oak_log", a)} Stämme, ${count("oak_leaves", a)} Blätter`);
  // vier im Quadrat und Knochenmehl: eine Schwarzeiche; einer allein wird nie eine
  const b = spot(at, 6, 0, 7);
  for (const [x, z] of [[0, 0], [1, 0], [0, 1], [1, 1]]) { put(d, spot(b, x, -1, z), "minecraft:grass_block"); if (x + z) put(d, spot(b, x, 0, z), "minecraft:dark_oak_sapling"); }
  await go(b); hold(me, "minecraft:bone_meal", 64);
  const meal = async () => { for (let i = 0; i < 14 && id(d, spot(b, 1)) === "dark_oak_sapling"; i++) { await act("useOnBlock", 0, spot(b, 1), "Up"); await wait(10); } };
  await meal(); equal(id(d, spot(b, 1)), "dark_oak_sapling", "drei Schwarzeichen sind zu wenig");
  put(d, b, "minecraft:dark_oak_sapling"); await meal(); await wait(20);
  ok(id(d, b) === "dark_oak_log" && count("dark_oak_log", b) >= 20 && count("dark_oak_leaves", b) > 120, `Schwarzeiche: ${count("dark_oak_log", b)} Stämme, ${count("dark_oak_leaves", b)} Blätter`);
  // am Hang: Wurzeln weichen dem Hügel aus und hängen nicht in der Luft
  const c = spot(at, -1, 0, -8); put(d, spot(c, 0, -1), "minecraft:grass_block"); put(d, spot(c, 1), "minecraft:stone");
  d.runCommand(`fill ${c.x - 4} ${c.y - 1} ${c.z - 2} ${c.x - 1} ${c.y - 1} ${c.z + 2} air`); put(d, c, "minecraft:jungle_sapling");
  await go(c); hold(me, "minecraft:bone_meal", 64);
  for (let i = 0; i < 30 && id(d, c) === "jungle_sapling"; i++) { await act("useOnBlock", 0, c, "Up"); await wait(10); }
  await wait(20);
  equal([id(d, c), id(d, spot(c, 1)), id(d, spot(c, -1))], ["jungle_log", "stone", "air"], "ein Urwaldbaum am Hang");
}, { seconds: 150 });

probe("Blöcke: von selbst", async ({ ok, equal, dimension: d, at, wait }) => {
  d.runCommand("gamerule randomtickspeed 600");
  try {
    for (const x of [0, 2, 4]) { put(d, spot(at, x, -1), "minecraft:farmland", { moisturized_amount: 7 }); put(d, spot(at, x), ["tomatoes", "barley", "grapes"][x / 2]); }
    put(d, spot(at, 0, -1, 4), "shadow_grass"); for (const x of [-1, 1]) put(d, spot(at, x, -1, 4), "shadow_soil");
    put(d, spot(at, 4, -1, 4), "shadow_grass"); put(d, spot(at, 4, 0, 4), "minecraft:stone");
    put(d, spot(at, -5, 5), "minecraft:stone"); put(d, spot(at, -5, 4), "glow_vines");
    put(d, spot(at, 8, -1, 0), "enderwood_planks"); put(d, spot(at, 8, 0, 0), "shadow_leaves", { "kaw:persistent": true });
    await wait(400);
    // (seit alles halb so schnell wächst, trifft es ein Feld auch einmal selten: dann noch etwas länger)
    const old = () => [0, 2, 4].map(x => state(d, spot(at, x), "kaw:age")); for (let i = 0; i < 8 && Math.min(...old()) < 3; i++) await wait(100);
    const ages = old(); ok(Math.min(...ages) >= 3, `Felder gewachsen: ${ages}`);
    equal([id(d, spot(at, -1, -1, 4)), id(d, spot(at, 1, -1, 4))], ["shadow_grass", "shadow_grass"], "Schattengras breitet sich aus");
    equal(id(d, spot(at, 4, -1, 4)), "shadow_soil", "unter einem Stein geht es ein");
    ok(id(d, spot(at, -5, 3)).startsWith("glow_vines"), `Ranke gewachsen: ${id(d, spot(at, -5, 3))}`);
    equal(id(d, spot(at, 8, 0, 0)), "shadow_leaves", "gesetztes Laub bleibt");
  } finally {
    d.runCommand("gamerule randomtickspeed 1");
  }
  // Sand der Mod fällt
  put(d, spot(at, 0, 8, -6), "ash_block"); await wait(40);
  equal([id(d, spot(at, 0, 8, -6)), id(d, spot(at, 0, 0, -6))], ["air", "ash_block"], "Asche fällt bis auf den Boden");
  put(d, spot(at, 3, 0, -6), "minecraft:stone"); for (const y of [1, 2, 3]) put(d, spot(at, 3, y, -6), "rubble"); await wait(4);
  d.setBlockType(spot(at, 3, 0, -6), "minecraft:air"); await wait(30);
  equal([0, 1, 2, 3].map(y => id(d, spot(at, 3, y, -6))), ["rubble", "rubble", "rubble", "air"], "ein Stapel Geröll rutscht nach");
}, { seconds: 90 });

probe("Blöcke: berühren", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } }), life = () => me.getComponent("minecraft:health").currentValue, heal = () => me.getComponent("minecraft:health").resetToMaxValue();
  put(d, at, "oak_chair", { "minecraft:cardinal_direction": "north" }); hold(me); await act("interactBlock", at, "North"); await wait(6);
  const ride = me.getComponent("minecraft:riding")?.entityRidingOn; ok(ride?.typeId === K + "seat", "er sitzt");
  if (ride) { console.warn(`[KAW] SITZ Wesen ${(ride.location.y - at.y).toFixed(2)}, Spieler ${(me.location.y - at.y).toFixed(2)}, Blick ${me.getRotation().y.toFixed(0)}`); ride.getComponent("minecraft:rideable").ejectRiders(); }
  await wait(24); equal(d.getEntities({ type: K + "seat" }).length, 0, "der Sitz verschwindet");
  const stand = async (x, z, name, ticks, y = -1) => { me.extinguishFire(false); heal(); put(d, spot(at, x, y, z), name); me.teleport({ x: at.x + x + 0.5, y: at.y, z: at.z + z + 0.5 }); await wait(ticks); const lost = me.getComponent("minecraft:health").effectiveMax - life(); me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 5.5 }); await wait(12); return lost; };
  const vent = await stand(4, 0, "ember_vent", 24); ok(vent >= 2, `Glutschlot: ${vent} Schaden`);
  const calm = await stand(-4, 0, "medieval_stone", 24); equal(calm, 0, "auf Stein nichts");
  heal(); put(d, spot(at, 0, 0, 5), "bramble"); me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 4.5 }); await act("move", 0, 1, 1); await wait(24); await act("stop");
  ok(life() < me.getComponent("minecraft:health").effectiveMax, "Dornen stechen"); me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 5.5 }); await wait(30);
  heal(); for (const y of [-1, -2, -3]) for (const x of [7, 8, 9]) for (const z of [-1, 0, 1]) put(d, spot(at, x, y, z), y === -3 || x !== 8 || z !== 0 ? "minecraft:stone" : "quicksand");
  me.teleport({ x: at.x + 8.5, y: at.y + 0.1, z: at.z + 0.5 }); await wait(30); const sunk = at.y - me.location.y; await wait(50); const deeper = at.y - me.location.y;
  ok(sunk > 0.3 && sunk < 1.3 && deeper > sunk + 0.2 && deeper < 1.95, `Treibsand: nach 1,5 s ${sunk.toFixed(2)}, nach 4 s ${deeper.toFixed(2)} Blöcke tief`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 5.5 }); await wait(10);
  put(d, spot(at, -8, 0, 0), "puffball"); me.teleport({ x: at.x - 7.5, y: at.y + 1.2, z: at.z + 0.5 }); await wait(16);
  ok(state(d, spot(at, -8, 0, 0), "kaw:puffed") && me.getEffect("nausea"), "Bovist staubt");
}, { seconds: 90 });

// Was gerade erst stand und schon wieder fort ist, und was am Rand des geladenen Gebiets wächst: Kein Baustein darf darüber stolpern.
probe("Blöcke: fort und am Rand", async ({ ok, player, dimension: d, at, wait }) => {
  await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 9.5 }, mode: "Creative" });
  const said = [], real = console.error;
  console.error = (...words) => (said.push(String(words[0]).split("\n")[0]), real(...words));
  try {
    const FLEETING = [["medieval_stone_wall"], ["leaded_glass_pane"], ["oak_table"], ["azure_mushroom_cap"], ["night_crystal_cluster"], ["ghostcap"], ["steel_lantern"], ["icicle"], ["shadow_fence_gate"], ["shadow_trapdoor"],
      ["shadow_log"], ["rose_glimmer_leaves"], ["glow_vines_plant"], ["glow_vines"], ["shadow_sand"], ["rubble"], ["ash_layer"], ["shadow_sapling"], ["strawberry_bush"], ["secret_stone_bricks"], ["step_stone"], ["loose_book"],
      ["puffball"], ["spider_eggs"], ["silk_cocoon"], ["float_crystal"], ["shadow_farmland"], ["oak_chair"], ["candle_sconce"]];
    for (const then of ["minecraft:air", "minecraft:stone", "minecraft:barrel", K + "timber_frame"]) {
      FLEETING.forEach(([name], i) => { const p = spot(at, (i % 6) * 2 - 6, 0, Math.floor(i / 6) * 2 - 4); put(d, spot(p, 1), "minecraft:stone"); put(d, p, name); put(d, spot(p, 1), "minecraft:air"); put(d, p, then); });
      await wait(3);
      FLEETING.forEach(([name], i) => { const p = spot(at, (i % 6) * 2 - 6, 0, Math.floor(i / 6) * 2 - 4); put(d, p, name); });
      await wait(2);
      FLEETING.forEach((_, i) => { const p = spot(at, (i % 6) * 2 - 6, 0, Math.floor(i / 6) * 2 - 4); put(d, spot(p, 0, -1), "minecraft:air"); put(d, p, then); put(d, spot(p, 0, -1), "minecraft:stone"); });
      await wait(8);
    }
    // bis an den Rand: die letzten geladenen Säulen in allen vier Richtungen, dort Gras, Acker, Feldfrüchte, Ranken und Tang
    const edge = (dx, dz) => { let r = 0; while (r < 400 && d.isChunkLoaded({ x: at.x + dx * (r + 1), y: at.y, z: at.z + dz * (r + 1) })) r++; return { x: at.x + dx * r, y: at.y, z: at.z + dz * r }; };
    let rows = 0;
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const far = edge(dx, dz);
      for (let back = 0; back < 40; back++) {
        const p = spot(far, -dx * back, 0, -dz * back);
        try {
          put(d, p, "shadow_soil"); put(d, spot(p, 0, 1), "shadow_grass"); put(d, spot(p, 0, 3), "shadow_farmland"); put(d, spot(p, 0, 4), "shadow_tubers"); put(d, spot(p, 0, 8), "minecraft:stone"); put(d, spot(p, 0, 7), "glow_vines"); rows++;
        } catch (error) { if (!/Unloaded|OutOfWorld/.test(String(error))) throw error; }
      }
    }
    ok(rows > 20, `nur ${rows} Säulen am Rand gesetzt`);
    d.runCommand("gamerule randomtickspeed 900"); await wait(60); d.runCommand("gamerule randomtickspeed 1"); await wait(4);
  } finally { console.error = real; }
  const wrong = said.filter(line => /Fehler in/.test(line));
  ok(!wrong.length, `${wrong.length} Meldungen: ${[...new Set(wrong)].slice(0, 6).join(" | ")}`);
}, { seconds: 90 });

// Womit man wie lange gräbt und was dabei herauskommt: gemessen mit einem echten Spieler, gerechnet wie in Java.
probe("Blöcke: abbauen", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 1.5 } });
  const dig = async (name, tool, states) => {
    sweep(d); d.runCommand(`fill ${at.x - 1} ${at.y} ${at.z} ${at.x + 1} ${at.y + 2} ${at.z + 1} air`); put(d, at, name, states); hold(me, tool); await wait(12);
    let ticks = -1;
    await act("breakBlock", at, "North");
    for (let i = 0; i < 400; i++) { if (id(d, at) === "air") { ticks = i; break; } await wait(1); }
    await act("stop"); await wait(6);
    return [ticks, items(d, at, 4)];
  };
  // Block, Werkzeug, Ticks wie in Java (±25 %), Beute (undefined: nicht geprüft)
  for (const [name, tool, wanted, loot] of [
    ["medieval_stone", "minecraft:iron_pickaxe", 8, ["medieval_stone 1"]], ["medieval_stone", undefined, 150, []], ["shadow_stone", "minecraft:diamond_pickaxe", 6, ["cobbled_shadow_stone 1"]],
    ["shadow_log", "minecraft:iron_axe", 10, ["shadow_log 1"]], ["shadow_soil", "minecraft:iron_shovel", 3, ["shadow_soil 1"]], ["mithril_ore", "minecraft:stone_pickaxe", undefined, []],
    ["mithril_ore", "minecraft:iron_pickaxe", 20, ["raw_mithril 1"]], ["shadow_grass", "minecraft:iron_shovel", 3, ["shadow_soil 1"]],
  ]) {
    let got;
    try { got = await dig(name, tool); } catch (error) { console.warn(`[KAW] ABBAU ${name}: ${error}`); continue; }
    console.warn(`[KAW] ABBAU ${name} mit ${tool}: ${got[0]} Ticks (Java ${wanted}), ${got[1].join(", ") || "nichts"}`);
    if (wanted) ok(got[0] >= 0 && Math.abs(got[0] - wanted) <= Math.max(3, wanted * 0.25), `${name} mit ${tool}: ${got[0]} statt ${wanted} Ticks`);
    if (loot) equal(got[1], loot, `${name} mit ${tool}: Beute`);
  }
  // Türen, hohe Pflanzen und Statuen fallen als Ganzes und genau einmal
  for (const [name, tool, parts, loot] of [["shadow_door", "minecraft:iron_axe", 2, ["shadow_door 1"]], ["knight_statue", "minecraft:iron_pickaxe", 2, ["knight_statue 1"]], ["rose_arch", undefined, 3, ["rose_arch 1"]], ["moon_fern", "minecraft:shears", 2, undefined]]) {
    for (const part of [0, parts - 1]) {
      sweep(d); d.runCommand(`fill ${at.x - 1} ${at.y} ${at.z} ${at.x + 1} ${at.y + 3} ${at.z + 1} air`); put(d, spot(at, 0, -1), name === "moon_fern" ? "shadow_grass" : "minecraft:stone");
      for (let p = 0; p < parts; p++) put(d, spot(at, 0, p), name, { "minecraft:multi_block_part": p });
      hold(me, tool); await wait(12);
      await act("breakBlock", spot(at, 0, part), "North");
      for (let i = 0; i < 200 && id(d, spot(at, 0, part)) !== "air"; i++) await wait(1);
      await act("stop"); await wait(8);
      const left = Array.from({ length: parts }, (_, p) => id(d, spot(at, 0, p))), got = items(d, at, 5);
      equal(left, Array(parts).fill("air"), `${name}, Teil ${part}: alle Teile fort`);
      if (loot) equal(got, loot, `${name}, Teil ${part}: Beute`); else console.warn(`[KAW] ABBAU ${name} Teil ${part}: ${got.join(", ")}`);
    }
  }
  // … auch, wenn sie eine Explosion trifft: höchstens einmal
  for (const [name, parts] of [["shadow_door", 2], ["knight_statue", 2], ["rose_arch", 3]]) {
    sweep(d); put(d, spot(at, 0, -1), "minecraft:obsidian");
    for (let p = 0; p < parts; p++) put(d, spot(at, 0, p), name, { "minecraft:multi_block_part": p });
    await wait(4); me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 14.5 }); await wait(4);
    d.createExplosion({ x: at.x + 1.5, y: at.y + 1, z: at.z + 0.5 }, 2.5, { breaksBlocks: true }); await wait(8);
    const got = items(d, at, 8).filter(i => i.startsWith(name)), left = Array.from({ length: parts }, (_, p) => id(d, spot(at, 0, p))).filter(n => n === name).length;
    ok((left === 0 || left === parts) && got.length <= 1 && (!got.length || got[0] === `${name} 1`), `${name} nach der Explosion: ${left} Teile stehen, Beute ${got.join(", ") || "keine"}`);
    for (let p = 0; p < parts; p++) put(d, spot(at, 0, p), "minecraft:air");
  }
  put(d, spot(at, 0, -1), "minecraft:stone");
}, { seconds: 180 });

// Behutsamkeit: Damit fällt in Bedrock jeder eigene Block als er selbst. Felder, Kristalle und Angeschnittenes geben trotzdem ihre Beute (blocks/silk.js).
probe("Blöcke: Behutsamkeit", async ({ equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 1.5 } });
  const tool = new ItemStack("minecraft:netherite_pickaxe");
  tool.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get("silk_touch"), level: 1 });
  const mine = async (name, states, ground = "minecraft:stone") => {
    sweep(d); put(d, spot(at, 0, -1), ground); put(d, at, name, states);
    me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Mainhand, tool); await wait(4);
    await act("breakBlock", at, "Up"); await wait(24);
    const bag = me.getComponent("minecraft:inventory").container, found = items(d, at, 4);
    for (let i = 1; i < 36; i++) { const s = bag.getItem(i); if (s && s.typeId !== K + "chronicle") { found.push(`${s.typeId.replace(/^.*:/, "")} ${s.amount}`); bag.setItem(i); } }
    return found.sort();
  };
  const ripe = await mine("tomatoes", { "kaw:age": 7 }, "minecraft:farmland");
  equal([ripe.some(t => t.startsWith("tomato ")), ripe.some(t => t.startsWith("tomatoes "))], [true, false], `reife Tomaten: ${ripe}`);
  equal(await mine("heart_crystal_formation"), ["heart_crystal 1"], "Herzkristall");
  equal(await mine("medieval_stone_slab", { "kaw:double": true }), ["medieval_stone_slab 2"], "doppelte Stufe");
  equal(await mine("feast", { "kaw:servings_eaten": 2 }), [], "halb gegessener Braten");
  equal([await mine("mithril_ore"), await mine("shadow_stone")], [["mithril_ore 1"], ["shadow_stone 1"]], "Erz und Gestein fallen als sie selbst");
}, { seconds: 90 });

// Im Wasser: die heiße Quelle trägt hinauf, Mondseerosen schwimmen, Meeresblöcke behalten ihr Wasser; dazu unsere Blumen im Topf.
probe("Blöcke: Wasser und Töpfe", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 3.5 } });
  me.addEffect("water_breathing", 4000); me.addEffect("fire_resistance", 4000);
  const x = at.x + 6, z = at.z + 4;
  d.runCommand(`fill ${x - 2} ${at.y} ${z - 2} ${x + 2} ${at.y + 9} ${z + 2} glass`); d.runCommand(`fill ${x - 1} ${at.y + 1} ${z - 1} ${x + 1} ${at.y + 9} ${z + 1} water`);
  put(d, { x, y: at.y, z }, "hydrothermal_vent"); put(d, { x: x - 1, y: at.y + 1, z: z - 1 }, "purple_sea_anemone"); d.getBlock({ x: x - 1, y: at.y + 1, z: z - 1 }).setWaterlogged(true);
  me.teleport({ x: x + 0.5, y: at.y + 1.3, z: z + 0.5 }); await wait(70);
  ok(me.location.y - at.y > 5, `die Quelle trägt ihn nicht: ${(me.location.y - at.y).toFixed(1)}`);
  ok(d.getBlock({ x: x - 1, y: at.y + 1, z: z - 1 }).isWaterlogged && id(d, { x: x - 1, y: at.y + 1, z: z - 1 }) === "purple_sea_anemone", "Anemone steht nass");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 3.5 }); await wait(10);
  d.runCommand(`fill ${at.x} ${at.y - 1} ${at.z} ${at.x + 1} ${at.y - 1} ${at.z + 1} water`); hold(me, K + "moon_lily", 2); await wait(6);
  await act("useOnBlock", 0, spot(at, 0, -1), "Up"); await wait(10);
  equal([id(d, at), held(me)], ["moon_lily", 1], "Mondseerose auf dem Wasser");
  d.runCommand(`fill ${at.x} ${at.y - 1} ${at.z} ${at.x + 1} ${at.y} ${at.z + 1} air`); d.runCommand(`fill ${at.x} ${at.y - 1} ${at.z} ${at.x + 1} ${at.y - 1} ${at.z + 1} stone`);
  put(d, spot(at, -2), "minecraft:flower_pot"); hold(me, K + "ender_bell", 2); await wait(12);
  await act("useOnBlock", 0, spot(at, -2), "North"); await wait(10);
  ok(held(me) === 1, `Enderglocke im Topf: noch ${held(me)} in der Hand, da steht ${id(d, spot(at, -2))}`);
  put(d, spot(at, -4), "potted_ender_bell"); hold(me); await wait(4); await act("interactBlock", spot(at, -4), "North"); await wait(8);
  equal(id(d, spot(at, -4)), "flower_pot", "Antippen nimmt die Enderglocke heraus");
}, { seconds: 90 });
