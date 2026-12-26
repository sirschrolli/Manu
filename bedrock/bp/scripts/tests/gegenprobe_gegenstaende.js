// Gegenprobe der Gegenstände: Ein Nebenhieb zählt den ganzen Angriff (Talente, Schmuck, Tränke), wer mit dem Zylinder verschwindet, den vergessen seine Jäger, die
// Gunst des Delfins gibt es wirklich, der Bergmannshammer lässt stehen, was mehr ist als ein Stein, und in den Schatzkammern liegt so viel Wertvolles wie in Java.
import { ItemStack, world } from "@minecraft/server";
import { apply, clear, level } from "../core/effects.js";
import { setStats, stat } from "../core/stats.js";
import { seenShare } from "../core/unseen.js";
import { attackOf } from "../gear/lib.js";
import { vanish } from "../gear/sets.js";
import { knownFoe, remember } from "../mobs/foes.js";
import { life, round, stage } from "./lib/fight.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:";
const near = (a, b, most = 0.3) => Math.abs(a - b) <= most;

probe("gegenprobe_nebenhiebe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  /** Ein Hieb auf die vordere Kuh; zurück kommt, was die andere verlor. */
  const blow = async (weapon, first, second) => {
    const cow = await s.dummy(...first), other = await s.dummy(...second);
    await s.hold(weapon);
    await s.face(cow);
    const before = life(other);
    await act("attack", cow.id);
    await wait(4);
    const lost = round(before - life(other));
    await s.reset();
    return lost;
  };
  for (const [weapon, first, second, of] of [
    ["steel_halberd", [2, 0], [3.8, 0], attack => attack * 0.6], ["abyssite_greatsword", [2, 0], [2, 1.6], attack => attack * 0.75], ["khopesh", [2, 0], [2, 1.1], attack => 1 + attack / 2],
  ]) {
    const base = attackOf(me, new ItemStack(OWN + weapon)), plain = await blow(weapon, first, second);
    setStats(me, "probe", { attack: 5 });
    const strong = await blow(weapon, first, second);
    setStats(me, "probe");
    ok(near(plain, of(base)) && near(strong, of(base + 5)), `${weapon}: daneben ${plain} statt ${round(of(base))}, mit fünf Punkten mehr ${strong} statt ${round(of(base + 5))}`);
  }
  const halberd = new ItemStack(`${OWN}steel_halberd`), base = attackOf(me, halberd);
  me.addEffect("strength", 100, { amplifier: 1 });
  const strong = attackOf(me, halberd) - base;
  me.removeEffect("strength");
  me.addEffect("weakness", 100);
  equal([strong, attackOf(me, halberd) - base], [6, -4], "Stärke II und Schwäche");
}, { seconds: 60 });

probe("gegenprobe_dinge", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  // Zylinder: Wer ihn jagte, verliert ihn aus den Augen
  const hunter = await s.dummy(6, 0, "minecraft:husk");
  remember(hunter, me);
  const hunted = knownFoe(hunter)?.id === me.id;
  s.put("Head", "mystic_top_hat");
  vanish(me);
  equal([hunted, knownFoe(hunter)?.id, seenShare(me), !!me.getEffect("invisibility")], [true, undefined, 0.21, true], "Verschwindetrick");
  await wait(86);
  equal([seenShare(me), !!me.getEffect("invisibility")], [1, false], "Verschwindetrick vorbei");
  s.put("Head");
  await s.reset();
  // Gunst des Delfins: aus dem Essen, und danach ist sie vorbei
  const calm = stat(me, "swim");
  me.getComponent("minecraft:player.hunger").setCurrentValue(6);
  await s.hold("sushi_platter");
  await act("use", 0);
  await wait(44);
  await act("stopUse");
  await wait(3);
  const fed = [level(me, "dolphins_grace"), stat(me, "swim") - calm, !!me.getEffect("water_breathing"), !!me.getEffect("conduit_power")];
  equal(fed, [1, 1, true, false], "Sushiplatte: Gunst des Delfins und Unterwasseratmung");
  clear(me, "dolphins_grace");
  apply(me, "dolphins_grace", 30);
  const on = stat(me, "swim") - calm;
  await wait(45);
  equal([on, stat(me, "swim") - calm], [1, 0], "Gunst des Delfins an und aus");
  // Bergmannshammer: Monsterspawner und Endertruhe bleiben stehen
  const block = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z });
  dimension.runCommand(`fill ${at.x - 2} ${at.y} ${at.z + 3} ${at.x + 2} ${at.y + 3} ${at.z + 3} stone`);
  const whole = { "minecraft:mob_spawner": [1, 1], "minecraft:ender_chest": [-1, 1], [`${OWN}still`]: [0, 2] };
  for (const [id, [x, y]] of Object.entries(whole)) block(x, y, 3).setType(id);
  // (nur was eine Spitzhacke abbaut, käme überhaupt in Frage)
  equal(Object.values(whole).map(([x, y]) => block(x, y, 3).permutation.hasTag("minecraft:is_pickaxe_item_destructible")), [true, true, true], "Spitzhackenblöcke");
  await s.hold("miner_hammer");
  await s.face({ x: at.x + 0.5, y: at.y + 1.5, z: at.z + 3.5 });
  await act("breakBlock", { x: at.x, y: at.y + 1, z: at.z + 3 }, "South");
  await wait(40);
  const gone = [-1, 0, 1].flatMap(x => [0, 1, 2].map(y => block(x, y, 3))).filter(b => b.isAir).length;
  equal([gone, ...Object.entries(whole).map(([id, [x, y]]) => block(x, y, 3).typeId === id)], [6, true, true, true], "Hammer neben Spawner, Endertruhe und Brennblase");
  dimension.runCommand(`fill ${at.x - 2} ${at.y} ${at.z + 3} ${at.x + 2} ${at.y + 3} ${at.z + 3} air`);
  s.bag.clearAll();
  await s.reset();
}, { seconds: 60 });

/** Truhe -> [so viel Wertvolles liegt in Java im Schnitt darin, was dazu zählt] (gerechnet mit den Tabellen der Mod, samt der kargen Beute) */
const HOARDS = {
  thorn_castle_treasury: [1.005, "diamond emerald gold_ingot golden_apple heart_crystal mana_crystal totem_of_undying"],
  chain_keep_hoard: [0.999, "diamond emerald gold_ingot golden_apple heart_crystal mana_crystal netherite_scrap"],
  ember_dungeon_vault: [0.933, "diamond experience_bottle gold_block gold_ingot golden_apple heart_crystal mana_crystal netherite_scrap wither_skeleton_skull"],
  smuggler_cove_hoard: [1.078, "diamond emerald gemstone gold_ingot golden_apple heart_crystal heart_of_the_sea mana_crystal nautilus_shell"],
  pirate_ship_captain: [0.484, "emerald gemstone gold_ingot heart_crystal mana_crystal waystone_compass"], secret_cache: [0.447, "emerald experience_bottle gemstone gold_ingot heart_crystal mana_crystal"],
};
probe("gegenprobe_schatzkammern", async ({ ok, wait }) => {
  const tables = world.getLootTableManager(), TIMES = 150;
  let all = 0, wanted = 0;
  for (const [name, [java, list]] of Object.entries(HOARDS)) {
    const table = tables.getLootTable(`chests/site/${name}`), precious = new Set(list.split(" "));
    if (!ok(table, `${name}: keine Beutetabelle`)) continue;
    let found = 0, empty = 0;
    for (let i = 0; i < TIMES; i++) {
      const stacks = tables.generateLootFromTable(table) ?? [];
      if (!stacks.length) empty++;
      for (const stack of stacks) if (precious.has(stack.typeId.split(":")[1])) found += stack.amount;
      if (i % 25 === 24) await wait(1);
    }
    console.warn(`[KAW] MESSUNG ${name}: im Schnitt ${(found / TIMES).toFixed(2)} Wertvolles (Java ${java}), leer ${empty} von ${TIMES}`);
    ok(empty === 0, `${name}: ${empty} von ${TIMES} Truhen leer`);
    ok(found / TIMES > java * 0.5, `${name}: nur ${(found / TIMES).toFixed(2)} statt ${java}`);
    all += found / TIMES;
    wanted += java;
  }
  ok(Math.abs(all / wanted - 1) < 0.25, `zusammen ${all.toFixed(2)} statt ${wanted.toFixed(2)}`);
}, { seconds: 40 });
