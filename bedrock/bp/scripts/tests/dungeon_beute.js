// Beute, Erfahrung und Fallen der Dungeons gegen Java: Die Zahlen der Tabelle sind Javas Verfahren (loot/LeanLootModifier, LuckLoot, DungeonMastery) in Python
// nachgerechnet, zwanzigtausend Truhen je Zeile.
import { ItemStack, system, world } from "@minecraft/server";
import { setStats } from "../core/stats.js";
import { enchant } from "../craft/enchant.js";
import { refit } from "../craft/gear.js";
import { NEEDED } from "../data/loot.js";
import { visitOf } from "../dungeon/banes.js";
import { mimic, open } from "../dungeon/curses/chests.js";
import { addXp } from "../craft/wisdom.js";
import { TAG } from "../dungeon/tags.js";
import { dart } from "../dungeon/darts.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { DungeonTraps_Type as Type } from "../dungeon/generated/rooms.js";
import { prepareRoom } from "../dungeon/construction.js";
import { bless, contents, fill, mark, marked, tableAt } from "../dungeon/loot.js";
import { sendHome, travel } from "../dungeon/passage.js";
import { entryOf } from "../dungeon/realm.js";
import { create, forget } from "../dungeon/record.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { impale, layoutOf } from "../dungeon/traps.js";
import { coldness } from "../mobs/frost.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

/** Truhe, Art, Ebene, Stufe, Glück: Stapel, Stücke und Unentbehrliches je Truhe in Java – und wie viele Stücke davon auf ihre 27 Plätze passen. */
const JAVA = [["dungeon_room", "crypt", 0, 0, 0, 1.6, 2.49, 0.11, 2.49], ["dungeon_room", "forge", 4, 3, 0, 9.99, 19.98, 0.12, 19.98], ["dungeon_treasure", "crypt", 2, 3, 0, 10.46, 17.93, 0.645, 17.93],
  ["dungeon_treasure", "ice", 4, 3, 0, 16.93, 33.75, 0.749, 33.21], ["dungeon_treasure", "ice", 6, 3, 0, 24.66, 59.46, 0.865, 52.3], ["dungeon_treasure", "nest", 0, 0, 8, 4.62, 9.83, 0.575, 9.83],
  ["dungeon_secret", "tomb", 3, 1, 4, 12.94, 29.16, 0.908, 29.13], ["dungeon_vault", "clockwork", 4, 3, 0, 33.97, 87.82, 2.673, 63.92], ["dungeon_vault", "clockwork", 4, 3, 10, 33.95, 87.98, 2.678, 64.03],
  ["dungeon_locked", "fungal", 2, 2, 0, 14.59, 40.05, 1.891, 40.04], ["dungeon_room", "sunken", 1, 0, 3, 2.83, 4.79, 0.109, 4.79]];
const many = stacks => stacks.reduce((sum, stack) => sum + stack.amount, 0), inside = box => Array.from({ length: box.size }, (_, i) => box.getItem(i)).filter(stack => stack);

probe("Dungeon: Beute wie in Java", async ({ ok, wait, dimension, at }) => {
  const N = 400, block = { x: Math.floor(at.x) + 3, y: Math.floor(at.y), z: Math.floor(at.z) };
  dimension.setBlockType(block, "minecraft:chest");
  const box = dimension.getBlock(block).getComponent("minecraft:inventory").container;
  for (const [kind, theme, floor, mastery, power, stacks, pieces, needed, fits] of JAVA) {
    const sum = [0, 0, 0], late = [0, 0], here = `${kind} ${theme}, Ebene ${floor}, Stufe ${mastery}, Glück ${power}`;
    let clean = true;
    for (let i = 0; i < N; i++) {
      const got = contents({ theme, mastery }, kind, floor, power);
      sum[0] += got.length, sum[1] += many(got), sum[2] += got.filter(stack => NEEDED.has(stack.typeId)).length;
      clean &&= got.every(marked);
      if (i % 2) {
        // Beim Bau gefüllt, vom Glücklichen geöffnet: im Mittel dasselbe
        box.clearAll();
        fill(box, contents({ theme, mastery }, kind, floor));
        bless({ theme, mastery }, kind, floor, box, power);
        late[0]++, late[1] += many(inside(box));
      }
      if (i % 25 === 24) await wait(1);
    }
    const [a, b, c] = sum.map(n => n / N), near = (value, wanted, slack) => Math.abs(value - wanted) < Math.max(slack * wanted, 6 * Math.sqrt(wanted / N));
    ok(near(a, stacks, 0.08) && near(b, pieces, 0.1) && near(c, needed, 0.2), `${here}: ${a.toFixed(2)} Stapel, ${b.toFixed(2)} Stücke, ${c.toFixed(2)} Unentbehrliches statt ${stacks}, ${pieces}, ${needed}`);
    ok(clean, `${here}: Beute ohne Zeichen`);
    ok(near(late[1] / late[0], fits, 0.1), `${here}, in der Truhe: ${(late[1] / late[0]).toFixed(2)} Stücke statt ${fits}`);
    console.warn(`[KAW] Beute ${here}: ${a.toFixed(2)} Stapel (Java ${stacks}), ${b.toFixed(2)} Stücke (${pieces}), ${c.toFixed(2)} Unentbehrliches (${needed}), in der Truhe ${(late[1] / late[0]).toFixed(2)} Stücke (${fits})`);
  }
  // Größere Stapel liegen geteilt, solange Platz ist – und nichts geht dabei verloren
  box.clearAll();
  fill(box, [new ItemStack("minecraft:gold_ingot", 40), new ItemStack("minecraft:iron_ingot", 30), new ItemStack("minecraft:iron_sword")]);
  ok(inside(box).length >= 5 && many(inside(box)) === 71, `geteilt: ${inside(box).length} Stapel, ${many(inside(box))} Stücke`);
  dimension.setBlockType(block, "minecraft:air");
}, { seconds: 90 });

probe("Dungeon: Glück, Erfahrung, Fallengespür", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), home = { ...me.location }, d = me.dimension.id, life = me.getComponent("minecraft:health"), worn = me.getComponent("minecraft:equippable");
  // (ein Eisgewölbe mit einem Düsenfeld auf der obersten Ebene)
  let dungeon, vents;
  for (let seed = 800; !vents && seed < 860; seed++) {
    if (dungeon) forget(dungeon);
    dungeon = create({ theme: DungeonTheme.ICE, seed, banes: [DungeonBane.CAT_EYES], stage: 0 });
    vents = dungeon.plan.rooms().find(room => room.floor === 0 && layoutOf(dungeon, room)?.type === Type.VENTS);
  }
  if (!ok(vents, "kein Düsenfeld")) return forget(dungeon);
  await travel(me, dungeon, { d, ...home, yaw: 0 });
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  const { dimension } = dungeon, here = entryOf(dungeon, 0), hits = [];
  const watcher = world.afterEvents.entityHurt.subscribe(({ hurtEntity, damage, damageSource }) => hurtEntity.isValid && hurtEntity.id === me.id && hits.push([damageSource.cause, damage]));
  const sweeper = system.runInterval(() => dimension.getEntities({ tags: ["kaw_dungeon_mob"] }).forEach(mob => mob.remove()), 5);
  const curse = async (...names) => {
    dungeon.own = names.map(name => DungeonBane[name]);
    await until(() => visitOf(me)?.banes === dungeon.own, 60);
  };
  const calm = async () => {
    for (const { typeId } of me.getEffects()) me.removeEffect(typeId);
    await wait(12);
    life.resetToMaxValue();
    hits.length = 0;
  };
  const wear = async (...sets) => {
    for (const slot of ["Head", "Chest", "Legs", "Feet"]) worn.setEquipment(slot, undefined);
    for (const [slot, stack] of sets) worn.setEquipment(slot, stack);
    refit(me);
    await wait(21);                                                    // (was ein Script anlegt, sieht gear/armor.js erst bei seinem Blick je Sekunde)
  };
  const boots = level => ["Feet", enchant(new ItemStack("minecraft:leather_boots"), "trap_sense", level)], warden = (slot, part) => [slot, new ItemStack(`kingdomsatwar:dungeon_warden_${part}`)];
  try {
    // ---- Die Truhe: Wer Glück hat, findet beim ersten Öffnen mehr (beim zweiten nicht noch einmal)
    const chest = [0, 1, 2].map(k => ({ x: Math.floor(here.x) + 2, y: Math.floor(here.y), z: Math.floor(here.z) + k })).find(spot => !mimic(spot)), now = fn => fn(), room = dungeon.roomAt(chest);
    equal(tableAt(dungeon, room, chest), "dungeon_room", "Truhe am Eingang");
    dimension.setBlockType(chest, "minecraft:chest");
    const box = dimension.getBlock(chest).getComponent("minecraft:inventory").container, put = () => {
      dungeon.data.chests = {};
      box.clearAll();
      box.setItem(0, new ItemStack("minecraft:iron_ingot", 10));
      box.setItem(1, mark(new ItemStack("minecraft:clay_ball", 3)));
    };
    put();
    open(me, dimension.getBlock(chest), undefined, now);
    equal(many(inside(box)), 13, "ohne Glück bleibt es dabei");
    setStats(me, "probe", { luck: 4000 });
    put();
    open(me, dimension.getBlock(chest), undefined, now);
    const once = many(inside(box));
    // (die Beute weicht der des Glücklichen; was nicht aus dem Dungeon stammt, bleibt)
    ok(once > 10 && inside(box).some(stack => stack.typeId === "minecraft:iron_ingot" && stack.amount >= 10) && !inside(box).some(stack => stack.typeId === "minecraft:clay_ball"),
      `mit Glück liegt anderes darin: ${inside(box).map(stack => `${stack.amount} ${stack.typeId}`)}`);
    open(me, dimension.getBlock(chest), undefined, now);
    equal(many(inside(box)), once, "nur beim ersten Öffnen");
    setStats(me, "probe");
    dimension.setBlockType(chest, "minecraft:air");

    // ---- Erfahrung: Champions dreifach, Weisheit doppelt
    const orbs = [], floor = { spawnXp: (_, n) => orbs.push(n) }, xp = champion => (orbs.length = 0, addXp(me, 14, floor, me.location, { hasTag: tag => champion && tag === TAG.champion }), orbs[0] ?? 0);
    equal([xp(false), xp(true)], [0, 28], "Erfahrung obendrauf: gewöhnlich, Champion");
    await curse("WISDOM");
    equal([xp(false), xp(true)], [14, 70], "Erfahrung unter Weisheit");
    await curse("CAT_EYES");

    // ---- Stacheln: mit Fallengespür weniger Schaden und keine Bremse; Pfeile aus der Wand ebenso; mit vier Vierteln gar nichts
    const spikes = async () => (await calm(), impale(me), await wait(2), [hits.length > 0, !!me.getEffect("slowness")]);
    const shot = async () => {
      await calm();
      const from = { x: me.location.x, y: me.location.y + 1.1, z: me.location.z - 2.2 };
      dart(dimension, from, { x: 0, z: 1 }, { speed: 1.8, spread: 0 });
      await wait(10);
      return hits.filter(([cause]) => cause === "projectile").reduce((sum, [, damage]) => sum + damage, 0);
    };
    await wear();
    me.teleport(here, { rotation: { x: 0, y: 180 } });
    equal(await spikes(), [true, true], "Stacheln: getroffen, gebremst");
    const bare = await shot();
    await wear(boots(1));
    equal(await spikes(), [true, false], "Stacheln mit Fallengespür: getroffen, nicht gebremst");
    await wear(boots(2));
    const sensed = await shot();
    ok(bare >= 3 && sensed > 0 && sensed <= bare * 0.6, `Pfeil aus der Wand: ${bare}, mit Fallengespür II ${sensed}`);
    await wear(boots(2), warden("Legs", "leggings"), warden("Head", "helmet"));
    equal([await spikes(), await shot()], [[false, false], 0], "Fallengespür II und zwei Teile der Wächterrüstung: nichts");
    await wear();

    // ---- Eisdüsen kühlen aus
    await prepareRoom(dungeon, vents);
    await until(() => dungeon.built(vents), 200);
    const { x, z } = layoutOf(dungeon, vents).ventsA[0];
    await calm();
    me.teleport({ x: dungeon.corner.x + x + 0.5, y: layoutOf(dungeon, vents).y0, z: dungeon.corner.z + z + 0.5 }, { keepVelocity: false });
    // (ob der Frost dabei auch beißt, hängt wie in Java am Takt: Solange die Düse trifft, zählt der kleinere Schaden nicht)
    let cold = 0;
    ok(await until(() => ((cold = Math.max(cold, coldness(me))), cold >= 1), 200), `Eisdüse: Er kühlt nicht aus (${cold.toFixed(2)}, ${JSON.stringify(hits.slice(0, 6))})`);
    await wait(30);
    cold = Math.max(cold, coldness(me));
    ok(cold <= 200 / 140 + 0.01, `Wie kalt ihm wird: ${cold.toFixed(2)}`);
  } finally {
    world.afterEvents.entityHurt.unsubscribe(watcher);
    system.clearRun(sweeper);
    setStats(me, "probe");
    await wear();
    if (dungeon.contains(me)) sendHome(me, dungeon);
    forget(dungeon);
  }
}, { seconds: 120 });

probe("Sprungfeder", async ({ ok, equal, player, wait, dimension, at }) => {
  const { me } = await player(), x = Math.floor(at.x) + 3, y = Math.floor(at.y), z = Math.floor(at.z), life = me.getComponent("minecraft:health"), plate = () => dimension.getBlock({ x, y, z });
  const above = { x: x + 0.5, y: y + 0.3, z: z + 0.5 };
  dimension.setBlockType({ x, y: y - 1, z }, "minecraft:stone");
  dimension.setBlockType({ x, y, z }, "kingdomsatwar:spring_plate");
  await wait(2);
  try {
    // Wer schleicht, geht darüber hinweg
    me.isSneaking = true;
    me.teleport(above);
    await wait(12);
    equal(plate().permutation.getState("kaw:sprung"), false, "Schleichen löst sie nicht aus");
    me.isSneaking = false;
    let top = y, sprung = false;
    for (let i = 0; i < 40; i++) {
      await wait(1);
      top = Math.max(top, me.location.y);
      sprung ||= plate().permutation.getState("kaw:sprung");
    }
    console.warn(`[KAW] Sprungfeder: ${(top - y).toFixed(2)} Blöcke hoch, ${Math.hypot(me.location.x - above.x, me.location.z - above.z).toFixed(2)} weit`);
    ok(sprung && top - y > 4 && top - y < 6.5, `geschleudert: ${sprung}, ${(top - y).toFixed(2)} Blöcke hoch (Java 5,1)`);
    equal(plate().permutation.getState("kaw:sprung"), false, "wieder gespannt");
    // Wer aus großer Höhe auf sie fällt, dem geschieht nichts
    me.isSneaking = true;
    life.resetToMaxValue();
    me.teleport({ ...above, y: y + 14 });
    await wait(50);
    equal([Math.round(life.currentValue), Math.floor(me.location.x), Math.floor(me.location.z)], [Math.round(life.effectiveMax), x, z], "auf die Feder gefallen: kein Schaden");
  } finally {
    me.isSneaking = false;
    dimension.setBlockType({ x, y, z }, "minecraft:air");
  }
}, { seconds: 40 });
