// Der Held: Stufe, Erfahrung, Name über dem Kopf und die Heldenleiste.
import { ItemStack } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { mana, maxMana, setMana, spendMana } from "../core/mana.js";
import { marked } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { award, oreXp, setXp } from "../hero/level.js";
import { killXp } from "../hero/foes.js";
import { bar, hudLine } from "../hero/hud.js";
import { hero, levelFor, levelOf, total } from "../hero/state.js";
import { dummy, enchanted, hold, life, slay } from "./lib/hero.js";
import { probe } from "./lib/probe.js";

const text = value => JSON.stringify(value ?? "");
probe("Held: Stufe", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const xp = () => hero(me).xp;
  const gained = async (what, wanted, run, ticks = 3) => {
    const before = xp();
    await run();
    await wait(ticks);
    equal(xp() - before, wanted, what);
  };
  equal([levelOf(me), xp()], [0, 0], "Anfang");
  ok(me.nameTag.includes("0") && me.nameTag.includes(me.name), `Name am Anfang: ${me.nameTag}`);
  const ups = [];
  on("level_up", ({ player: who, level, before }) => who.id === me.id && ups.push([before, level]));
  award(me, total(1), "probe");
  equal(levelOf(me), 1, "erste Stufe");
  equal(ups, [[0, 1]], "Meldung des Aufstiegs");
  equal(me.nameTag, `§6[§e1§6]§r ${me.name}`, "Name mit Stufe");
  equal(ask("hero_level", { player: me }, -1), 1, "Frage nach der Stufe");
  // Siege
  const spot = { x: at.x + 3.5, y: at.y, z: at.z + 3.5 };
  for (const id of ["minecraft:zombie", "minecraft:wither_skeleton", "kingdomsatwar:cave_troll"]) {
    const foe = dummy(dimension, id, spot);
    await wait(1);
    const wanted = killXp(foe);
    ok(wanted > 0, `${id} bringt nichts`);
    await gained(id, wanted, () => slay(foe, me));
  }
  const cow = dimension.spawnEntity("minecraft:cow", spot);
  await wait(1);
  await gained("Kuh", 0, () => slay(cow, me));
  // Gefährten: ein Viertel
  const wolf = dimension.spawnEntity("minecraft:wolf", spot);
  wolf.getComponent("minecraft:tameable").tame(me);
  const prey = dummy(dimension, "minecraft:zombie", spot);
  await wait(2);
  await gained("Wolf besiegt Zombie", Math.max(1, Math.round(killXp(prey) / 4)), () => slay(prey, wolf));
  wolf.remove();
  // Erze
  const pick = new ItemStack("minecraft:iron_pickaxe"), silk = enchanted("minecraft:diamond_pickaxe", "silk_touch", 1);
  equal([oreXp("minecraft:diamond_ore", pick) > 0, oreXp("minecraft:diamond_ore", new ItemStack("minecraft:stone_pickaxe")), oreXp("minecraft:diamond_ore", silk), oreXp("minecraft:stone", pick), oreXp("minecraft:mob_spawner", undefined)],
    [true, 0, 0, 0, 1000], "Erfahrung für Erze");
  hold(me, pick);
  const ore = { x: at.x + 1, y: at.y, z: at.z + 2 };
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { facingLocation: { x: ore.x + 0.5, y: ore.y + 0.5, z: ore.z + 0.5 } });
  dimension.setBlockType(ore, "minecraft:diamond_ore");
  await wait(5);
  await gained("Diamanterz abgebaut", oreXp("minecraft:diamond_ore", pick), async () => {
    await act("breakBlock", ore);
    for (let i = 0; i < 60 && dimension.getBlock(ore).typeId !== "minecraft:air"; i++) await wait(2);
  });
  equal(dimension.getBlock(ore).typeId, "minecraft:air", `Erz ist weg (Leben ${life(me)}, steht bei ${JSON.stringify(me.location)}, Hand ${me.getComponent("minecraft:equippable").getEquipment("Mainhand")?.typeId})`);
  // Entdeckung, Fortschritt, fremde Erfahrung
  hero(me).biomes = ["anderswo"];
  await gained("neues Biom", 20, () => wait(65));                    // er sieht alle drei Sekunden nach
  await gained("Fortschritt", 150, () => emit("achievement", { player: me, id: "probe", frame: "challenge" }));
  await gained("Fortschritt ohne Rahmen", 0, () => emit("achievement", { player: me, id: "probe" }));
  await gained("Auftrag über den Bus", 7, () => emit("hero_xp", { player: me, amount: 7, reason: "quest" }));
  setStats(me, "probe", { xp: 0.5 });
  await gained("mit 50 % mehr", 15, () => award(me, 10, "probe"));
  setStats(me, "probe");
  me.addEffect("speed", 5);
  // ganz oben ist Schluss
  setXp(me, total(1000) - 5);
  award(me, 100, "probe");
  equal([levelOf(me), xp()], [1000, total(1000)], "Stufe 1000");
  await gained("nach Stufe 1000", 0, () => award(me, 100, "probe"));
  setXp(me, total(50));
  equal(levelOf(me), 50, "zurückgesetzt");
  ok(gameTime() > 0, "Spielzeit läuft");
});

probe("Held: Anzeige", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  setXp(me, total(47) + Math.round((total(48) - total(47)) / 2));
  await wait(12);
  const field = name => marked(me, `kaw:hud${name}`);
  equal([field("L"), text(field("P")).includes(`${bar(0.5)}§r`)], ["§e47", true], "Stufe, halber Weg");
  ok(text(field("P")).includes("hud.kingdomsatwar.hero.points"), `freie Punkte: ${text(field("P"))}`);
  equal([field("W"), field("A")], ["", ""], "volles Mana bleibt verborgen");
  setMana(me, 50);
  spendMana(me, 20);
  await wait(6);
  equal([field("W"), field("A")], [`${bar(30 / maxMana(me))}§r§b30§7/${maxMana(me)}`, "mana"], "Mana erscheint");
  await wait(60);
  ok(mana(me) > 33, `Mana kehrt wieder: ${mana(me)}`);
  award(me, 40, "probe");
  award(me, 2, "probe");
  await wait(6);
  ok(text(field("P")).includes("hero.plus") && text(field("P")).includes("42"), `neue Erfahrung: ${text(field("P"))}`);
  hudLine(me, "b", "zweite", 20);
  emit("hud_line", { player: me, source: "a", content: "erste", order: 10 });
  await wait(6);
  ok(text(field("T")).indexOf("erste") >= 0 && text(field("T")).indexOf("erste") < text(field("T")).indexOf("zweite"), `Zeilen: ${text(field("T"))}`);
  hudLine(me, "a");
  hudLine(me, "b");
  await wait(6);
  equal(field("T"), [], "Zeilen wieder weg");
  // viele Herzen: eigene Anzeige in Schichten
  equal([field("H"), field("G")], ["", ""], "gewöhnliche Herzen");
  setStats(me, "probe", { health: 60 });
  await wait(12);
  ok(/^\d{3}$/.test(field("H")) && Number(field("H")) > 20 && Number(field("H")) <= 80, `Herzen in Schichten: ${field("H")}`);
  me.addEffect("absorption", 400, { amplifier: 3 });
  await wait(24);
  equal(field("K"), "16", "acht goldene Herzen");
  me.applyDamage(5, { cause: "override" });
  await wait(24);
  equal(field("K"), "11", "fünf Punkte weniger");
  me.removeEffect("absorption");
  await wait(24);
  equal(field("K"), "", "ohne Gold");
  me.addEffect("poison", 60);
  await wait(24);
  ok(/^g\d{3}$/.test(field("H")), `vergiftet: grüne Herzen: ${field("H")}`);
  me.removeEffect("poison");
  await wait(24);
  ok(/^\d{3}$/.test(field("H")), `wieder gesund: ${field("H")}`);
  setStats(me, "probe");
  await wait(12);
  equal(field("H"), "", "wieder gewöhnlich");
  equal(levelFor(hero(me).xp), 47, "Stufe bleibt");
});
