// Proben für das, was es nur in Bedrock gibt: die neuen Erze (Werkzeug, Beute, Glück, Behutsamkeit), Blauregen (Setzling, Trauben, Blütenteppich) und die Dinge vom
// Drachenfriedhof. Ob die beiden Landschaften entstehen, prüft worldgen.js.
import { BlockPermutation, BlockTypes, BlockVolume, EnchantmentTypes, EquipmentSlot, ItemStack, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const K = "kingdomsatwar:";
const spot = (at, x, y = 0, z = 0) => ({ x: at.x + x, y: at.y + y, z: at.z + z });
const hold = (me, id, amount = 1) => me.getComponent("minecraft:equippable").setEquipment(EquipmentSlot.Mainhand, id ? new ItemStack(id, amount) : undefined);
const held = me => me.getComponent("minecraft:equippable").getEquipment(EquipmentSlot.Mainhand)?.amount ?? 0;
const put = (d, at, id, states) => d.setBlockPermutation(at, BlockPermutation.resolve(id.includes(":") ? id : K + id, states));
const id = (d, at) => d.getBlock(at).typeId.replace(K, "").replace("minecraft:", "");
const items = (d, at, r = 3) => d.getEntities({ type: "minecraft:item", location: at, maxDistance: r }).map(e => `${e.getComponent("minecraft:item").itemStack.typeId.replace(/^.*:/, "")} ${e.getComponent("minecraft:item").itemStack.amount}`).sort();
const sweep = d => d.getEntities({ type: "minecraft:item" }).forEach(e => e.remove());

/** Erz -> [was es gibt, mindestens, höchstens (ohne Glück), Spitzhacke] */
const ORES = {
  tin_ore: ["raw_tin", 1, 1, "stone"], titanium_ore: ["raw_titanium", 1, 1, "iron"], ruby_ore: ["ruby", 1, 1, "iron"], sapphire_ore: ["sapphire", 1, 1, "iron"],
  rune_ore: ["rune_shard", 2, 4, "iron"], dragon_fossil: ["fossil_bone", 1, 2, "iron"],
};
probe("Neues Land: Beute der Erze", ({ ok }) => {
  const manager = world.getLootTableManager(), tool = (...charms) => {
    const stack = new ItemStack("minecraft:netherite_pickaxe");
    for (const [name, level] of charms) stack.getComponent("minecraft:enchantable").addEnchantment({ type: EnchantmentTypes.get(name), level });
    return stack;
  };
  const plain = tool(), luck = tool(["fortune", 3]);
  for (const [ore, [gives, low, high, tier]] of Object.entries(ORES)) {
    for (const name of [ore, `deepslate_${ore}`, `rust_${ore}`]) {
      const type = BlockTypes.get(K + name);
      if (!type) continue;
      const roll = with_ => Array.from({ length: 160 }, () => manager.generateLootFromBlockType(type, with_) ?? []);
      const count = list => list.filter(s => s.typeId === K + gives).reduce((n, s) => n + s.amount, 0);
      const usual = roll(plain).map(count), lucky = roll(luck).map(count), mean = a => a.reduce((x, y) => x + y, 0) / a.length;
      ok(Math.min(...usual) === low && Math.max(...usual) === high, `${name}: ${Math.min(...usual)} bis ${Math.max(...usual)} ${gives}`);
      ok(mean(lucky) > mean(usual) * 1.5, `${name}: Glück III gibt ${mean(lucky).toFixed(2)} statt ${mean(usual).toFixed(2)}`);
      const block = BlockPermutation.resolve(K + name);
      ok(block.hasTag(`minecraft:${tier}_tier_destructible`), `${name}: Stufe ${tier} fehlt`);
      if (ore === "dragon_fossil") {
        const teeth = Array.from({ length: 1500 }, () => manager.generateLootFromBlockType(type, plain) ?? []).filter(l => l.some(s => s.typeId === K + "fossil_tooth")).length;
        ok(teeth > 60 && teeth < 190, `${name}: ${teeth} Zähne aus 1500`);
      }
    }
  }
});

probe("Neues Land: abbauen", async ({ equal, ok, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.7 } });      // so weit weg, dass er nichts aufhebt
  for (const [name, tool, loot] of [["tin_ore", "minecraft:wooden_pickaxe", []], ["tin_ore", "minecraft:stone_pickaxe", ["raw_tin 1"]], ["titanium_ore", "minecraft:stone_pickaxe", []],
    ["ruby_ore", "minecraft:iron_pickaxe", ["ruby 1"]], ["dragon_bone_block", "minecraft:iron_pickaxe", ["dragon_bone_block 1"]], ["red_earth", "minecraft:iron_shovel", ["red_earth 1"]],
    ["wisteria_log", "minecraft:iron_axe", ["wisteria_log 1"]], ["violet_wisteria_vines", "minecraft:shears", ["violet_wisteria_vines 1"]], ["dragon_fang", "minecraft:iron_pickaxe", ["dragon_fang 1"]]]) {
    sweep(d); d.runCommand(`fill ${at.x - 1} ${at.y} ${at.z} ${at.x + 1} ${at.y + 2} ${at.z + 1} air`);
    if (name.endsWith("vines")) put(d, spot(at, 0, 1), "minecraft:stone");
    put(d, at, name); hold(me, tool); await wait(12);
    if (id(d, at) === "air") { put(d, at, name); await wait(4); }              // (der Schlag von eben war noch nicht zu Ende und hat gleich den nächsten Block mitgenommen)
    await act("breakBlock", at, "North");
    for (let i = 0; i < 400 && id(d, at) !== "air"; i++) await wait(1);
    await act("stop"); await wait(8);
    ok(id(d, at) === "air", `${name} ist mit ${tool} nicht abzubauen`);
    equal(items(d, at, 4), loot, `${name} mit ${tool}`);
  }
}, { seconds: 150 });

probe("Neues Land: Blauregen", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 3.5 } });
  put(d, spot(at, 0, -1), "minecraft:grass_block"); put(d, at, "wisteria_sapling", { "kaw:stage": 1 }); hold(me, "minecraft:bone_meal", 60); await wait(4);
  for (let i = 0; i < 25 && id(d, at) === "wisteria_sapling"; i++) { await act("useOnBlock", 0, at, "Up"); await wait(10); }
  const count = test => { let n = 0; for (let x = -9; x <= 9; x++) for (let y = 0; y < 16; y++) for (let z = -9; z <= 9; z++) if (test.test(id(d, spot(at, x, y, z)))) n++; return n; };
  ok(/^wisteria_(log|wood)$/.test(id(d, at)), `aus dem Setzling wird ein Stamm, nicht ${id(d, at)}`);
  const crown = count(/_wisteria_leaves$/), hangs = count(/_wisteria_vines/);
  ok(crown > 30 && hangs > 5, `Krone ${crown}, Trauben ${hangs}`);
  // der Stamm fällt: Laub und Trauben hinterher
  for (let y = -1; y < 16; y++) for (let x = -9; x <= 9; x++) for (let z = -9; z <= 9; z++) if (/^wisteria_(log|wood)$/.test(id(d, spot(at, x, y, z)))) d.runCommand(`setblock ${at.x + x} ${at.y + y} ${at.z + z} air destroy`);
  await wait(640);
  const left = [count(/_wisteria_leaves$/), count(/_wisteria_vines/)];
  ok(left[0] === 0 && left[1] === 0, `nach dem Fällen noch ${left[0]} Blätter und ${left[1]} Trauben`);
  // Blütenteppich: auf festem Grund und auf Wasser, nicht in der Luft
  d.runCommand(`fill ${at.x + 4} ${at.y - 1} ${at.z} ${at.x + 5} ${at.y - 1} ${at.z + 1} water`); put(d, spot(at, 4), "violet_wisteria_petals"); put(d, spot(at, 2), "pink_wisteria_petals"); await wait(4);
  put(d, spot(at, 4, 0, 1), "minecraft:stone"); put(d, spot(at, 2, 0, 1), "minecraft:stone"); await wait(10);
  equal([id(d, spot(at, 4)), id(d, spot(at, 2))], ["violet_wisteria_petals", "pink_wisteria_petals"], "Blüten liegen auf Wasser und Stein");
  put(d, spot(at, 2, -1), "minecraft:air"); await wait(10);
  equal(id(d, spot(at, 2)), "air", "ohne Grund fallen sie ab");
  d.runCommand(`fill ${at.x + 2} ${at.y - 1} ${at.z} ${at.x + 5} ${at.y - 1} ${at.z + 1} stone`);
  // Taliris im Topf
  put(d, spot(at, -2), "minecraft:flower_pot"); hold(me, K + "vale_iris", 2); await wait(12); me.teleport({ x: at.x - 1.5, y: at.y, z: at.z - 2.5 }); await wait(4);
  await act("useOnBlock", 0, spot(at, -2), "North"); await wait(10);
  ok(held(me) === 1, `Taliris im Topf: noch ${held(me)} in der Hand, da steht ${id(d, spot(at, -2))}`);
}, { seconds: 150 });

probe("Neues Land: Friedhof", async ({ ok, equal, player, dimension: d, at, wait }) => {
  const { me, act } = await player({ at: { x: at.x + 0.5, y: at.y, z: at.z - 2.5 } });
  // Ein Reißzahn hält an jeder Seite und zeigt von ihr weg; der Dorn piekst, die Knochenblüte wächst auf roter Erde
  put(d, spot(at, 0, 1, 1), "dragon_bone_block"); hold(me, K + "dragon_fang", 4); await wait(12);
  await act("useOnBlock", 0, spot(at, 0, 1, 1), "North"); await wait(8);
  equal([id(d, spot(at, 0, 1)), d.getBlock(spot(at, 0, 1)).permutation.getState("minecraft:block_face")], ["dragon_fang", "north"], "Reißzahn an der Seite");
  put(d, spot(at, 0, 1, 1), "minecraft:air"); await wait(8);
  equal(id(d, spot(at, 0, 1)), "air", "ohne Knochen fällt er ab");
  put(d, spot(at, 0, -1), "red_earth"); hold(me, K + "bone_bloom", 2); await wait(8);
  await act("useOnBlock", 0, spot(at, 0, -1), "Up"); await wait(8);
  equal(id(d, at), "bone_bloom", "Knochenblüte auf roter Erde");
  put(d, spot(at, 3), "dragon_thorn"); const pig = d.spawnEntity("minecraft:pig", { x: at.x + 3.5, y: at.y, z: at.z + 0.5 }), full = pig.getComponent("minecraft:health").currentValue;
  for (let i = 0; i < 12 && pig.isValid; i++) { pig.applyImpulse({ x: i % 2 ? 0.12 : -0.12, y: 0, z: 0 }); await wait(5); }
  ok(!pig.isValid || pig.getComponent("minecraft:health").currentValue < full, "der Dorn tut nichts");
  if (pig.isValid) pig.remove();
  put(d, spot(at, 0, -1), "minecraft:stone");
}, { seconds: 90 });

/** Jede Form, aus der die beiden Landschaften gebaut sind: Sie lässt sich setzen, und es steht so viel da, wie sie haben soll. */
const FORMS = { dragon_skull: 120, dragon_ribs: 100, dragon_arches: 150, dragon_tail: 30, dragon_claw: 80, dragon_wing: 60, bone_shards: 5, rust_spire: 40, rust_boulder: 15, withered_tree: 12,
  vale_pond: 100, vale_bridge: 200, vale_arbor: 120, rune_boulder: 15, violet_wisteria_tree: 60, white_wisteria_tree: 60, pink_wisteria_tree: 60, violet_wisteria_bush: 8 };
probe("Neues Land: Formen und Funde", async ({ ok, dimension: d, at, wait }) => {
  const box = (low, high) => new BlockVolume({ x: at.x - 9, y: at.y + low, z: at.z - 9 }, { x: at.x + 9, y: at.y + high, z: at.z + 9 });
  const count = () => { let n = 0; for (const where of d.getBlocks(box(-3, 17), { excludeTypes: ["minecraft:air", "minecraft:stone", "minecraft:grass_block", "minecraft:dirt"] }, true).getBlockLocationIterator()) n += where ? 1 : 0; return n; };
  const clear = () => { for (const y of [0, 9]) d.fillBlocks(box(y, y + 8), "minecraft:air"); d.fillBlocks(box(-5, -2), "minecraft:stone"); d.fillBlocks(box(-1, -1), "minecraft:grass_block"); sweep(d); };
  const small = [];
  for (const [form, least] of Object.entries(FORMS)) {
    clear(); await wait(1);
    let done = false;
    try { done = d.placeFeature(`${K}${form}_at`, at, true); } catch (error) { ok(false, `${form}: ${String(error).slice(0, 140)}`); continue; }
    await wait(2);
    const n = count();
    if (!done || n < least) small.push(`${form} ${n} von ${least}`);
  }
  ok(!small.length, `zu wenig gebaut: ${small.join(", ")}`);
  // Truhe, Fass und Pinselstellen tragen ihre Beute
  const manager = world.getLootTableManager();
  for (const [table, gives] of [["chests/site/dragon_graveyard", "fossil_bone"], ["chests/site/vale_arbor", "rune_shard"], ["archaeology/dragon_graveyard", "fossil_bone"]]) {
    const found = manager.getLootTable(table);
    if (!ok(found, `Beutetabelle ${table} fehlt`)) continue;
    const names = new Set(Array.from({ length: 80 }, () => manager.generateLootFromTable(found) ?? []).flat().map(stack => stack.typeId));
    ok(names.has(K + gives), `${table}: kein ${gives}, nur ${[...names].slice(0, 8).join(", ")}`);
  }
  for (const [form, chest] of [["lying_dragon_gold_0", "minecraft:chest"], ["vale_arbor", "minecraft:barrel"]]) {
    clear(); await wait(1); d.placeFeature(`${K}${form}_at`, at, true); await wait(2);
    let there; for (const where of d.getBlocks(box(-2, 4), { includeTypes: [chest] }, true).getBlockLocationIterator()) there = d.getBlock(where);
    ok(there?.getComponent("minecraft:inventory"), `${form}: ${chest} fehlt`);
  }
  clear();
}, { seconds: 90 });
