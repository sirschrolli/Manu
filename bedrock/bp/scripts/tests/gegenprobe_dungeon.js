// Gegenprobe der Dungeons: was der erste Blick übersah – Dauer des Opfers, Rang neben der Heldenstufe, Champions, kalte Totems, verborgene Herzen,
// Spiegelbilder mit dem Leben des Spielers, und nur ein Schatten je Gefallenem.
import { EquipmentSlot, ItemStack, system } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { visitOf } from "../dungeon/banes.js";
import { DungeonBane } from "../dungeon/generated/bane.js";
import { image } from "../dungeon/mirror/fight.js";
import { summon } from "../dungeon/mobs.js";
import { awaken, sendHome, travel } from "../dungeon/passage.js";
import { add } from "../dungeon/ranks.js";
import { entryOf } from "../dungeon/realm.js";
import { create, forget } from "../dungeon/record.js";
import { tap } from "../dungeon/rooms.js";
import { TAG } from "../dungeon/tags.js";
import { DungeonTheme } from "../dungeon/theme.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

probe("Gegenprobe Dungeon", async ({ ok, equal, player, wait }) => {
  const { me, act } = await player(), { me: mate } = await player(), home = { ...me.location }, over = me.dimension.id;
  const dungeon = create({ theme: DungeonTheme.CRYPT, seed: 477, banes: [DungeonBane.CAT_EYES], stage: 0 }), { dimension } = dungeon;
  // Unterwegs ist es dunkel: Was ihn dabei trifft, tut ihm nichts (danach schon wieder)
  const life = me.getComponent("minecraft:health"), trip = travel(me, dungeon, { d: over, ...home, yaw: 0 }), whole = life.currentValue;
  me.applyDamage(3);
  equal(life.currentValue, whole, "im Schlund getroffen");
  await trip;
  if (!ok(dungeon.contains(me), "nicht angekommen")) return forget(dungeon);
  me.applyDamage(3);
  ok(life.currentValue < whole, "im Dungeon trifft es ihn wieder");
  life.resetToMaxValue();
  const here = entryOf(dungeon, 0), worn = me.getComponent("minecraft:equippable"), own = new Set();
  const sweeper = system.runInterval(() => dimension.getEntities({ tags: [TAG.mob] }).forEach(mob => own.has(mob.id) || mob.hasTag("kaw_schatten") || mob.remove()), 5);
  const curse = async (who, ...names) => {
    dungeon.own = names.map(name => DungeonBane[name]);
    await until(() => who.every(p => visitOf(p)?.banes === dungeon.own), 60);
  };
  try {
    // Opferaltar: drei Minuten
    const stone = { x: Math.floor(here.x) + 2, y: Math.floor(here.y), z: Math.floor(here.z) + 1 };
    dimension.runCommand(`setblock ${stone.x} ${stone.y} ${stone.z} kingdomsatwar:sacrifice_altar ["kaw:lit"=true]`);
    equal(tap(me, dimension.getBlock(stone), undefined), "blood", "ein Blutopfer");
    ok(me.getEffect("strength")?.duration > 3500 && me.getEffect("resistance")?.duration > 3500, `drei Minuten Kraft: ${me.getEffect("strength")?.duration}`);
    dimension.setBlockType(stone, "minecraft:air");
    life.resetToMaxValue();
    // Der Rang steht unter dem Namen, die Heldenstufe bleibt davor
    add(me, 4);
    ok(/^§6\[§e\d+§6\]§r .+\n§7(Gruftgänger|Crypt Walker)/.test(me.nameTag), `Rang und Stufe: ${JSON.stringify(me.nameTag)}`);
    // Champions: goldener Name, halber Rückstoß
    const foe = champion => {
      const at = { x: here.x, y: here.y, z: here.z + 2 }, mob = summon(dungeon, undefined, { type: "kingdomsatwar:grave_warden", at, yaw: 180, tags: champion ? [TAG.mob, TAG.champion] : [TAG.mob],
        factor: { max_health: 2.5, attack_damage: 1, movement_speed: 1 }, armor: 0, worn: {}, name: champion ? { translate: "entity.kingdomsatwar.champion" } : undefined, data: {} });
      own.add(mob.id);
      return mob;
    };
    const flown = [];
    for (const champion of [false, true]) {
      const mob = foe(champion);
      if (champion) ok(/^§6(Grabwächter|Grave Warden) \(Champion\)$/.test(mob.nameTag), `Name: ${mob.nameTag}`);
      me.teleport(here, { facingLocation: mob.location });
      mob.addEffect("slowness", 200, { amplifier: 250, showParticles: false });
      await wait(8);
      const { x, z } = mob.location;
      await act("attack", mob.id);
      await wait(12);
      flown.push(Math.hypot(mob.location.x - x, mob.location.z - z));
      mob.remove();
    }
    ok(flown[0] > 0.2 && flown[1] < flown[0] * 0.85, `Rückstoß: gewöhnlich ${flown[0].toFixed(2)}, Champion ${flown[1].toFixed(2)}`);
    life.resetToMaxValue();
    // Viele Herzen – und „Blindes Vertrauen“: Auch die Herzen in Schichten sind fort
    setStats(me, "probe", { health: 60 });
    await wait(24);
    const hearts = () => marked(me, "kaw:leben");
    ok(/^r1/.test(hearts()), `Schichten: ${hearts()}`);
    await curse([me], "BLIND_TRUST");
    await wait(24);
    equal([ask("no_hearts", { player: me }), hearts()], [true, undefined], "Blindes Vertrauen");
    await curse([me], "CAT_EYES");
    await wait(24);
    ok(/^r1/.test(hearts()), "danach sind sie wieder da");
    // Ein Spiegelbild hat so viel Leben wie er – und wie jeder Feind mit der Härte der Mod das Doppelte
    const twin = image(dimension, { x: here.x + 2, y: here.y, z: here.z + 2 }, me, new ItemStack("minecraft:iron_sword"));
    await wait(10);
    equal(Math.round(twin.getComponent("minecraft:health").currentValue), 160, "Spiegelbild: doppelte Lebenskraft des Spielers");
    twin.remove();
    setStats(me, "probe");
    await wait(4);
    // Sterblichkeit: Das Totem bleibt kalt – und in der Hand
    await curse([me], "MORTALITY", "MERCY");
    life.resetToMaxValue();
    worn.setEquipment(EquipmentSlot.Offhand, new ItemStack("minecraft:totem_of_undying"));
    await wait(12);
    me.applyDamage(1000, { cause: "magic" });
    ok(await until(() => life.currentValue <= 0, 40), `Totem trotz Sterblichkeit: ${life.currentValue}, ${me.getEffects().map(e => e.typeId)}`);
    await wait(10);
    equal(me.getDynamicProperty("kaw:kaltes_totem"), 1, "gemerkt, falls er jetzt die Welt verlässt");
    await act("respawn");
    ok(await until(() => me.dimension.id === over && life.currentValue > 0, 100), "wieder erwacht");
    await wait(5);
    equal([worn.getEquipment(EquipmentSlot.Offhand)?.typeId, me.getDynamicProperty("kaw:kaltes_totem")], ["minecraft:totem_of_undying", undefined], "das Totem ist noch da");
    worn.setEquipment(EquipmentSlot.Offhand, undefined);
    // … und ging die Welt auf dem Todesbildschirm zu, liegt es danach im Gepäck
    const { container } = me.getComponent("minecraft:inventory"), totems = () => Array.from({ length: container.size }, (_, i) => container.getItem(i)).filter(stack => stack?.typeId === "minecraft:totem_of_undying").length, had = totems();
    me.setDynamicProperty("kaw:kaltes_totem", 1);
    awaken(me);
    awaken(me);
    equal([totems() - had, me.getDynamicProperty("kaw:kaltes_totem")], [1, undefined], "nach einem Neustart genau eines");
    for (let i = 0; i < container.size; i++) if (container.getItem(i)?.typeId === "minecraft:totem_of_undying") container.setItem(i, undefined);
    // Gefallene Schatten: genau einer
    await Promise.all([me, mate].map(p => travel(p, dungeon, { d: over, ...home, yaw: 0 })));
    if (!ok(dungeon.contains(me) && dungeon.contains(mate), "nicht beide angekommen")) return;
    await curse([me, mate], "FALLEN_SHADOWS");
    const shades = () => dimension.getEntities({ type: "kingdomsatwar:mirror_image", tags: ["kaw_schatten"] });
    await wait(12);
    me.applyDamage(1000, { cause: "magic" });
    await wait(6);
    await act("sneak", true);
    await until(() => life.currentValue <= 0, 80);
    await act("sneak", false);
    await wait(12);
    equal([life.currentValue <= 0, shades().length], [true, 1], "ein Schatten je Gefallenem");
    shades().forEach(e => e.remove());
    await act("respawn");
    await wait(30);
  } finally {
    system.clearRun(sweeper);
    setStats(me, "probe");
    for (const p of [me, mate]) if (p.isValid && dungeon.contains(p)) sendHome(p, dungeon);
    await wait(20);
    forget(dungeon);
  }
}, { seconds: 90 });
