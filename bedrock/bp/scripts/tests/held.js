// Der Held: Stufe, Erfahrung, Name über dem Kopf und die Heldenleiste.
import { ItemStack } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { mana, maxMana, setMana, spendMana } from "../core/mana.js";
import { marked } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { award, oreXp, setXp } from "../hero/level.js";
import { killXp } from "../hero/foes.js";
import { hudLine } from "../hero/hud.js";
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
  // l0047a1x0500h000k00r00t0000: Stufe, Tafel, was fehlt, Herzen, goldene, Rüstung, Tode (tools/kaw/leiste.py)
  const held = (from, to) => marked(me, "kaw:held")?.slice(from, to), hearts = () => held(12, 16), golden = () => held(16, 19), hint = () => text(marked(me, "kaw:satz"));
  equal([held(0, 7), Math.abs(Number(held(8, 12)) - 500) < 9, held().length], ["l0047a1", true, 27], "Stufe, halber Weg");
  ok(hint().includes("hud.kingdomsatwar.hero.points"), `freie Punkte: ${hint()}`);
  equal(marked(me, "kaw:magie"), undefined, "volles Mana bleibt verborgen");
  setMana(me, 50);
  spendMana(me, 20);
  await wait(6);
  equal(marked(me, "kaw:magie")?.trimEnd(), `a1x${String(1000 - Math.round(30000 / maxMana(me))).padStart(4, "0")}s1000mana............§b30§7/${maxMana(me)}`, "Mana erscheint");
  await wait(60);
  ok(mana(me) > 33, `Mana kehrt wieder: ${mana(me)}`);
  award(me, 40, "probe");
  award(me, 2, "probe");
  await wait(6);
  ok(hint().includes("hero.plus") && hint().includes("42"), `neue Erfahrung: ${hint()}`);
  hudLine(me, "b", "zweite", 20);
  emit("hud_line", { player: me, source: "a", content: "erste", order: 10 });
  await wait(6);
  const lines = text(marked(me, "kaw:hudT"));
  ok(lines.indexOf("erste") >= 0 && lines.indexOf("erste") < lines.indexOf("zweite"), `Zeilen: ${lines}`);
  hudLine(me, "a");
  hudLine(me, "b");
  await wait(6);
  equal(marked(me, "kaw:hudT"), undefined, "Zeilen wieder weg");
  // viele Herzen: eigene Anzeige in Schichten
  equal(held(12, 22), "h000k00r00", "gewöhnliche Herzen");
  setStats(me, "probe", { health: 60 });
  await wait(12);
  ok(/^h\d{3}$/.test(hearts()) && Number(hearts().slice(1)) > 20 && Number(hearts().slice(1)) <= 80, `Herzen in Schichten: ${hearts()}`);
  me.addEffect("absorption", 400, { amplifier: 3 });
  await wait(24);
  equal(golden(), "k16", "acht goldene Herzen");
  me.applyDamage(5, { cause: "override" });
  await wait(24);
  equal(golden(), "k11", "fünf Punkte weniger");
  me.removeEffect("absorption");
  await wait(24);
  equal(golden(), "k00", "ohne Gold");
  me.addEffect("poison", 60);
  await wait(24);
  ok(/^g\d{3}$/.test(hearts()), `vergiftet: grüne Herzen: ${hearts()}`);
  me.removeEffect("poison");
  await wait(24);
  ok(/^h\d{3}$/.test(hearts()), `wieder gesund: ${hearts()}`);
  setStats(me, "probe");
  await wait(12);
  equal(hearts(), "h000", "wieder gewöhnlich");
  equal(levelFor(hero(me).xp), 47, "Stufe bleibt");
});
