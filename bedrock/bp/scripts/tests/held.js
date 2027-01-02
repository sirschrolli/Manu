// Der Held: Stufe, Erfahrung, Name über dem Kopf und die Heldenleiste.
import { ItemStack } from "@minecraft/server";
import { ask, emit, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { mana, maxMana, setMana, spendMana } from "../core/mana.js";
import { marked, playing } from "../core/screen.js";
import { setStats } from "../core/stats.js";
import { title } from "../core/text.js";
import { award, oreXp, setXp } from "../hero/level.js";
import { killXp } from "../hero/foes.js";
import { hudLine } from "../hero/hud.js";
import { set } from "../hero/settings.js";
import { hero, levelFor, levelOf, total } from "../hero/state.js";
import { waiting } from "../progress/catalogue.js";
import { give } from "../progress/engine.js";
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
  // (der erste Höhlentroll bringt auch einen Fortschritt, und der zählt extra: Den hat er hier schon)
  for (const entry of waiting("k", "kingdomsatwar:cave_troll")) give(me, entry);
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

probe("Held: Aufstieg auf dem Bildschirm", async ({ ok, equal, player, wait }) => {
  const { me } = await player(), opened = () => marked(me, "kaw:offen");
  await wait(20);
  // die erste Stufe öffnet alle acht Wege: drei davon stehen da, mit Bild (feste Stellen) und Namen; danach das nächste Ziel
  setXp(me, total(1));
  const [icons, ...names] = opened() ?? [""], said = text(marked(me, "kaw:stufe"));
  equal([playing(me), icons.length, names.filter(part => part.translate || part.rawtext).length], ["aufstieg_offen", 168, 3], "Talente öffnen sich");
  ok([0, 1, 2].every(i => /^\.*textures\/[\w/]+\.*$/.test(icons.slice(56 * i, 56 * i + 56))) && new Set([0, 1, 2].map(i => icons.slice(56 * i, 56 * i + 56))).size === 3, `drei Bilder: ${icons}`);
  ok(said.includes("level_up.title") && said.includes("level_up.point") && said.includes("level_up.goal"), `Titel, Punkte und Ziel: ${said}`);
  // die zweite nichts Neues, die hundertste wird groß gefeiert
  setXp(me, total(2));
  equal([playing(me), opened()], ["aufstieg", undefined], "ohne neue Talente");
  setXp(me, total(100));
  equal(playing(me), "aufstieg_gross", "volles Hundert");
  await wait(100);
  equal([marked(me, "kaw:szene"), marked(me, "kaw:stufe"), opened()], [undefined, undefined, undefined], "danach ist alles fort");
  // Die Bildmitte gehört immer nur einem: Steht dort ein großer Titel, wartet der Aufstieg (zwei kommen dann in einem Zug); läuft er, wartet der Titel
  title(me, "erster", undefined, { fadeIn: 0, stay: 20, fadeOut: 0 });
  setXp(me, total(101));
  setXp(me, total(103));
  equal([marked(me, "kaw:szene"), text(marked(me, "kaw:titel")).includes("erster")], [undefined, true], "der Aufstieg wartet");
  await wait(35);
  const both = text(marked(me, "kaw:stufe"));
  ok(playing(me)?.startsWith("aufstieg") && both.includes("103") && both.includes("level_up.points"), `beide in einem Zug: ${both}`);
  title(me, "zweiter", undefined, { fadeIn: 0, stay: 40, fadeOut: 0 });
  await wait(20);
  equal([!!playing(me), text(marked(me, "kaw:titel")).includes("zweiter")], [true, false], "der Titel wartet");
  for (let i = 0; i < 30 && playing(me); i++) await wait(4);
  await wait(6);
  // (entdeckt er inzwischen ein Reich, steht dessen Name da: Es gilt der letzte)
  ok(!playing(me) && !!marked(me, "kaw:titel"), `und kommt danach: ${playing(me)} ${text(marked(me, "kaw:titel"))}`);
});

probe("Held: Anzeige", async ({ ok, equal, player, wait }) => {
  const { me } = await player();
  setXp(me, total(47) + Math.round((total(48) - total(47)) / 2));
  await wait(12);
  // l2047a1x0500t0510: Stufe (zwei Ziffern), was oben links steht (0: nichts), was der Leiste fehlt und eben noch fehlte; r1bc0648§c23,5: eine Reihe Herzen (tools/kaw/leiste.py)
  const held = (from, to) => marked(me, "kaw:held")?.slice(from, to), hearts = () => marked(me, "kaw:leben"), golden = () => marked(me, "kaw:gold"), hint = () => text(marked(me, "kaw:satz"));
  const count = row => 2 * Number((/§.(.*)$/.exec(row ?? "")?.[1] || "NaN").replace("½", ".5").replace(",", "."));
  equal([held(0, 7), Math.abs(Number(held(8, 12)) - 500) < 9, held().length, marked(me, "kaw:satz")], ["l2047a0", true, 17, undefined], "halber Weg – und in Ruhe steht nichts oben links");
  equal(marked(me, "kaw:magie"), undefined, "volles Mana bleibt verborgen");
  setMana(me, 50);
  spendMana(me, 20);
  await wait(6);
  const lacks = String(1000 - Math.round(30000 / maxMana(me))).padStart(4, "0");
  equal(marked(me, "kaw:magie"), `a0x${lacks}s1000mana............m1c${lacks}e1n0030r000h1`, "Mana erscheint");
  await wait(60);
  ok(mana(me) > 33, `Mana kehrt wieder: ${mana(me)}`);
  // Neue Erfahrung: drei Sekunden lang steht die Anzeige da, dann verblasst sie und geht
  award(me, 40, "probe");
  award(me, 2, "probe");
  await wait(6);
  ok(/^a[12]$/.test(held(5, 7)) && /^n[12]/.test(marked(me, "kaw:neu")), `sie erscheint: ${marked(me, "kaw:held")} ${marked(me, "kaw:neu")}`);
  ok(["hero.level", "hero.points", "hero.plus", "42", "hero.to_next"].every(part => hint().includes(part)), `neue Erfahrung: ${hint()}`);
  await wait(48);
  ok(/^a[34]$/.test(held(5, 7)), `sie verblasst: ${marked(me, "kaw:held")}`);
  await wait(16);
  equal([held(5, 7), marked(me, "kaw:satz")], ["a0", undefined], "und geht");
  set(me, "hud", "always");
  await wait(24);
  ok(/^a[78]$/.test(held(5, 7)) && hint().includes("hero.level") && !hint().includes("hero.plus"), `wer will, hat sie immer da: ${marked(me, "kaw:held")} ${hint()}`);
  set(me, "hud", "bar");
  hudLine(me, "b", "zweite", 20);
  emit("hud_line", { player: me, source: "a", content: "erste", order: 10 });
  await wait(6);
  const lines = text(marked(me, "kaw:hudT"));
  ok(lines.indexOf("erste") >= 0 && lines.indexOf("erste") < lines.indexOf("zweite"), `Zeilen: ${lines}`);
  hudLine(me, "a");
  hudLine(me, "b");
  hudLine(me, "c", "kurz", 10, 10);
  await wait(6);
  ok(!text(marked(me, "kaw:hudT")).includes("zweite") && text(marked(me, "kaw:hudT")).includes("kurz"), `Zeile auf Zeit: ${text(marked(me, "kaw:hudT"))}`);
  await wait(12);
  equal(marked(me, "kaw:hudT"), undefined, "Zeilen wieder weg");
  // viele Herzen: eigene Anzeige in Schichten
  equal([hearts(), golden()], [undefined, undefined], "gewöhnliche Herzen");
  setStats(me, "probe", { health: 60 });
  await wait(12);
  ok(/^r1[a-hx][a-h]\d{4}§./.test(hearts()) && count(hearts()) > 20 && count(hearts()) <= 80, `Herzen in Schichten: ${hearts()}`);
  me.addEffect("absorption", 400, { amplifier: 3 });
  await wait(24);
  equal(golden(), "r1xk0204§p", "acht goldene Herzen (eine Zahl erst ab der zweiten Reihe)");
  me.applyDamage(5, { cause: "override" });
  await wait(24);
  equal(golden(), "r1xk0451§p", "fünf Punkte weniger");
  me.removeEffect("absorption");
  await wait(24);
  equal(golden(), undefined, "ohne Gold");
  const before = count(hearts());
  me.applyDamage(4, { cause: "override" });
  await wait(8);
  ok(count(hearts()) < before && /^w[12]\d{4}$/.test(marked(me, "kaw:weh")), `verlorenes Leben leuchtet nach: ${before} -> ${hearts()} ${marked(me, "kaw:weh")}`);
  me.addEffect("poison", 60);
  await wait(24);
  ok(/^r1[vx]v/.test(hearts()), `vergiftet: grüne Herzen: ${hearts()}`);
  me.removeEffect("poison");
  await wait(24);
  ok(/^r1[a-hx][a-h]/.test(hearts()), `wieder gesund: ${hearts()}`);
  setStats(me, "probe");
  await wait(12);
  equal(hearts(), undefined, "wieder gewöhnlich");
  equal(levelFor(hero(me).xp), 47, "Stufe bleibt");
});
