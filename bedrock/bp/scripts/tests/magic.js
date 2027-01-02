// Der Aetherit-Stab: jeder Zauber auf jeder Stufe einmal mit dem Stab gezaubert und gemessen, dazu Mana, Ruhezeit, Meisterschaft, Zauberkreis
// und Magietisch.
import { ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { mana, maxMana, setMana } from "../core/mana.js";
import { open } from "./lib/augen.js";
import { answers, probe } from "./lib/probe.js";
import { burns, life, round, stage } from "./lib/fight.js";
import { chosen, choose, known, openSpells, RANKS, restOf, staffXp, withSpells } from "../magic/staff.js";
import { inscriptions, openTable } from "../magic/table.js";
import { castSpell, manaCost, ORDER } from "../magic/spells.js";
import { set } from "../hero/settings.js";
import { crack, hole, hoop, rays, row, shapesShown, single } from "../core/shapes.js";
import { foe } from "../gear/lib.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const ALL = level => Object.fromEntries(ORDER.map(name => [name, level]));

probe("magie_zauber", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const near = (is, want, text, slack = 0.4) => ok(Math.abs(is - want) <= slack, `${text}: ${round(is)} statt ${want}`);
  /** Zaubert mit einem Stab dieser Stufe (Kraft genau 1,05 wie ein Magister); hält ihn `hold` Ticks. */
  const cast = async (name, level, target, hold = 0) => {
    s.bag.setItem(0, withSpells(ALL(level), 5000));
    await wait(4);
    choose(me, name);
    setMana(me, 500);
    await s.face(target);
    const before = mana(me);
    await act("use", 0);
    if (hold) await wait(hold);
    await act("stopUse");
    return { mana: round(before - mana(me)), rest: restOf(me, name) };
  };
  const foes = async places => {
    const all = [];
    for (const [ahead, side] of places) all.push(await s.dummy(ahead, side));
    return all.map(e => ({ e, had: life(e) }));
  };
  const lost = list => list.map(({ e, had }) => round(had - life(e)));
  const p = 1.05, POWER = [1, 1.35, 1.7];

  for (const level of [1, 2, 3]) {
    const k = POWER[level - 1] * p;
    let list = await foes([[8, 0], [10, 2]]), cost = await cast("aether_bolt", level, list[0].e);
    await wait(3);
    say("Aether-Blitz", level, lost(list), cost);
    near(lost(list)[0], 6 * k, `Aether-Blitz ${level}`);
    near(lost(list)[1], level === 3 ? 3.6 * k : 0, `Aether-Blitz ${level}, zweites Ziel`);
    ok(cost.mana === manaCost("aether_bolt", level) && cost.rest > 0,`Aether-Blitz ${level}: ${JSON.stringify(cost)}`);
    await s.reset();

    list = await foes([[7, 0]]);
    cost = await cast("fire", level, list[0].e);
    await wait(16);
    say("Feuerblitz", level, lost(list), "brennt", burns(list[0].e), cost);
    ok(lost(list)[0] >= (level === 3 ? 7 : 5) * k - 0.5 && burns(list[0].e) > 20, `Feuerblitz ${level}: ${lost(list)}, brennt ${burns(list[0].e)}`);
    await s.reset();

    list = await foes([[5, 0]]);
    cost = await cast("ice", level, list[0].e);
    await wait(3);
    const slow = list[0].e.getEffect("slowness");
    say("Frosthauch", level, lost(list), slow?.amplifier, list[0].e.getEffects().map(e => e.typeId.slice(10)), cost);
    near(lost(list)[0], 4 * k, `Frosthauch ${level}`);
    await s.reset();

    list = await foes([[10, 0], [12, 1.5], [13, -1.5], [14.5, 0], [14, 3]]);
    cost = await cast("lightning", level, list[0].e);
    await wait(3);
    say("Blitzschlag", level, lost(list), "brennt", burns(list[0].e), cost);
    near(lost(list)[0], 5, `Blitzschlag ${level}`);
    ok(lost(list).slice(1).filter(n => n > 4.9).length >= [0, 2, 4][level - 1], `Blitzschlag ${level}: springt auf ${lost(list).slice(1)}`);
    await s.reset();

    me.removeEffect("resistance");
    me.applyDamage(12);
    await wait(12);
    const weak = life(me);
    list = await foes([[4, 0]]);
    cost = await cast("nature", level, list[0].e);
    await wait(1);
    say("Heilende Blüte", level, "geheilt", round(life(me) - weak), me.getEffects().map(e => `${e.typeId}${e.amplifier}`), "Wurzeln", list[0].e.getEffect("slowness")?.amplifier, cost);
    ok(life(me) - weak >= Math.min(12, (2 + 2 * level) * k) - 0.6 && me.getEffect("regeneration")?.amplifier === (level === 3 ? 2 : 1), `Heilende Blüte ${level}: ${round(life(me) - weak)}`);
    ok(level < 2 || me.getEffect("absorption")?.amplifier === level - 2, `Heilende Blüte ${level}: kein Schild`);
    await s.reset();

    list = await foes([[2.6, 0], [0, 3], [-2, -2]]);
    cost = await cast("earth", level, list[0].e);
    await wait(6);
    say("Erdstoß", level, lost(list), "weg bei", list.map(({ e }) => round(Math.hypot(e.location.x - s.home.x, e.location.z - s.home.z))), cost);
    for (const n of lost(list)) near(n, 6 * k, `Erdstoß ${level}`);
    await s.reset();

    list = await foes([[4, 0]]);
    list[0].e.setOnFire(10, true);
    me.setOnFire(10, true);
    dimension.setBlockType({ x: at.x + 2, y: at.y, z: at.z + 5 }, "minecraft:fire");
    cost = await cast("water", level, list[0].e);
    await wait(8);
    say("Woge", level, lost(list), "weg bei", round(list[0].e.location.z - s.home.z), "brennt", burns(list[0].e), burns(me), me.getEffects().map(e => e.typeId), cost);
    ok(list[0].e.location.z - s.home.z > 5.5 && !burns(list[0].e) && !burns(me) && me.getEffect("water_breathing"), `Woge ${level}`);
    ok(dimension.getBlock({ x: at.x + 2, y: at.y, z: at.z + 5 })?.typeId !== "minecraft:fire", `Woge ${level}: das Feuer brennt noch`);
    dimension.setBlockType({ x: at.x + 2, y: at.y, z: at.z + 5 }, "minecraft:air");
    await s.reset();
  }
  // Aufgeladen: anderthalbfache Kraft und Kosten
  const full = await foes([[8, 0]]), cost = await cast("aether_bolt", 1, full[0].e, 24);
  await wait(3);
  say("voll aufgeladen", lost(full), cost);
  near(lost(full)[0], 9 * p, "voll aufgeladen");
  ok(cost.mana === 15, `voll aufgeladen: ${JSON.stringify(cost)}`);
  await s.reset();
  // Der Frosthauch trägt: Wasser wird für ein paar Sekunden zu Eis
  dimension.runCommand(`fill ${at.x - 1} ${at.y - 1} ${at.z + 3} ${at.x + 1} ${at.y - 1} ${at.z + 5} water`);
  await wait(4);
  await cast("ice", 1, s.spot(4, 0, 0));
  await wait(3);
  const pond = () => dimension.getBlock({ x: at.x, y: at.y - 1, z: at.z + 4 })?.typeId;
  const frozen = pond();
  await wait(140);
  say("Eis", frozen, "danach", pond());
  ok(frozen === "minecraft:frosted_ice" && pond() === "minecraft:water", `Frosthauch: ${frozen}, danach ${pond()}`);
  dimension.runCommand(`fill ${at.x - 1} ${at.y - 1} ${at.z + 3} ${at.x + 1} ${at.y - 1} ${at.z + 5} stone`);
  await s.reset();
}, { seconds: 150 });

probe("magie_gestalten", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), s = stage({ me, act: async () => {}, dimension, at, wait });
  await s.reset();
  world.setTimeOfDay(6000);
  const prop = (e, name) => e.getProperty(`kingdomsatwar:${name}`), shapes = () => dimension.getEntities({ type: "kingdomsatwar:spell_fx" });
  const flying = () => dimension.getEntities({ type: "kingdomsatwar:spell_projectile" }).map(e => prop(e, "look")).sort();
  const codes = e => [0, 1].flatMap(half => Array.from({ length: 6 }, (_, i) => Math.floor(prop(e, `h${half}`) / 8 ** i) % 8)).slice(0, prop(e, "count"));
  me.teleport(s.home, { rotation: { x: 0, y: 0 } });
  const cow = await s.dummy(4);
  await wait(4);
  // Erdstoß III: ein Wesen für alle zwölf Spitzen, dazu eine einzelne unter dem Getroffenen; wo ein Block im Weg liegt, steht die Spitze höher
  dimension.runCommand(`fill ${at.x - 5} ${at.y} ${at.z + 2} ${at.x + 5} ${at.y} ${at.z + 5} stone`);
  castSpell(me, "earth", 3);
  await wait(2);
  const [ring] = shapes().filter(e => prop(e, "count") === 12);
  ok(ring && prop(ring, "form") === 0 && Math.abs(prop(ring, "far") - 3.4) < 0.01 && Math.abs(prop(ring, "size") - 0.74) < 0.01 && prop(ring, "life") === 20, "Erdstoß III: zwölf Spitzen im Kreis");
  const heights = ring ? codes(ring) : [];
  say("Höhen der Spitzen", heights);
  ok(heights.filter(n => n === 6).length >= 3 && heights.filter(n => n === 4).length >= 5, `auf dem Stein einen Block höher: ${heights}`);
  ok(ring && !foe(me, ring), "niemand hält es für einen Gegner");
  await wait(14);
  ok(ring?.isValid, "nach sechzehn Ticks steht es noch");
  await wait(10);
  equal([shapes().length, shapesShown()], [0, 0], "danach ist alles fort");
  dimension.runCommand(`fill ${at.x - 5} ${at.y} ${at.z + 2} ${at.x + 5} ${at.y} ${at.z + 5} air`);
  await s.reset();
  const other = await s.dummy(4);
  me.teleport(s.home, { rotation: { x: 0, y: 0 } });
  await wait(4);
  // Je Zauber die richtige Gestalt: Kristalle und Kerker, Ranken, Welle
  const cast = async (name, level) => {
    other.teleport(s.spot(4));                       // (Frosthauch und Woge stoßen ihn fort)
    await wait(1);
    castSpell(me, name, level);
    await wait(2);
    const found = shapes().map(e => [prop(e, "form"), prop(e, "count")]).sort((a, b) => a[0] - b[0]);
    await wait(66);
    return found;
  };
  equal(await cast("ice", 1), [[1, 5]], "Frosthauch I: fünf Kristalle hintereinander");
  equal(await cast("ice", 3), [[1, 9], [2, 0]], "Frosthauch III: neun, dazu der Kerker");
  equal(await cast("nature", 3), [[3, 3]], "Heilende Blüte III: Ranken um den Gegner");
  other.teleport(s.spot(4, 0, 0));
  equal(await cast("water", 2), [[4, 0]], "Woge: eine Flutwelle");
  equal(shapes().length, 0, "alles fort");
  // Der Fächer: außen Feuerblitze, in der Mitte ein Phönix – jeder in seiner eigenen Gestalt
  other.teleport({ x: at.x, y: at.y, z: at.z - 12 });
  await wait(2);
  castSpell(me, "fire", 3);
  await wait(2);
  equal(flying(), [0, 2, 2], "Feuerblitz III: ein Phönix, zwei Feuerblitze");
  dimension.getEntities({ type: "kingdomsatwar:spell_projectile" }).forEach(e => e.remove());
  await wait(6);
  castSpell(me, "fire", 1);
  await wait(2);
  equal(flying(), [2], "Feuerblitz I");
  dimension.getEntities({ type: "kingdomsatwar:spell_projectile" }).forEach(e => e.remove());
  // Was die Bosse brauchen: jede Gestalt entsteht und vergeht
  const kinds = ["spike", "vine", "moon", "coral", "fist", "flower", "web", "cog", "bars"];
  equal(kinds.map((kind, i) => Boolean(single(dimension, { ...s.home, x: s.home.x + i - 3 }, kind, { size: 0.8, ticks: 10, tint: 0xd8c890 }))), kinds.map(() => true), "einzelne Stücke");
  await wait(2);
  equal(shapes().map(e => [prop(e, "form"), prop(e, "tint")]).sort((a, b) => a[0] - b[0]), [5, 6, 7, 8, 9, 10, 13, 14, 15].map(form => [form, 0xd8c890]), "neun Gestalten, getönt");
  await wait(12);
  // Sechzehn Spitzen in einer Reihe: zwei Wesen, das zweite kommt, wenn das erste seine zwölf gesetzt hat
  ok(row(dimension, s.home, 0, { count: 16, step: 0.5, pace: 1, ticks: 8 }), "Reihe");
  await wait(2);
  equal(shapes().map(e => prop(e, "count")), [12], "die ersten zwölf");
  await wait(12);
  equal(shapes().map(e => prop(e, "count")).sort((a, b) => b - a), [12, 4], "dann die übrigen vier");
  await wait(18);
  equal(shapes().length, 0, "und alle vergehen");
  ok(hoop(dimension, s.home, 0.6, 40, { ticks: 8, tint: 0xffd24a }), "Bebenring");
  await wait(2);
  equal(shapes().map(e => ["form", "size", "far", "life", "pace", "tint"].map(name => Math.round(prop(e, name) * 10) / 10)), [[12, 0.6, 40, 8, 1, 0xffd24a]], "Bebenring: woher, wie weit, wie hoch");
  await wait(8);
  // Was im Zorn der Bosse aufreißt: ein Riss nach Westen (zwölf Blöcke: fünf Stücke), ein Schwarzes Loch, vier Strahlen andersherum
  const looks = names => shapes().map(e => names.map(name => Math.round(prop(e, name) * 10) / 10));
  const signsOf = [
    [crack(dimension, s.home, { ...s.home, x: s.home.x - 12 }, { ticks: 8, tint: 0xff6a1a }), ["form", "count", "far", "yaw", "life", "pace", "tint"], [16, 5, 12, 90, 8, 4, 0xff6a1a], "Riss"],
    [hole(dimension, s.home, { ticks: 8, tint: 0xc060ff }), ["form", "size", "life", "tint"], [17, 2.4, 8, 0xc060ff], "Schwarzes Loch"],
    [rays(dimension, s.home, 30, { ticks: 8, spin: -2.2, tint: 0xffe070 }), ["form", "count", "far", "yaw", "pace", "tint"], [18, 1, 15, 30, 2.2, 0xffe070], "Strahlen"],
  ];
  ok(signsOf.every(([entity]) => entity), "Riss, Loch und Strahlen sind da");
  await wait(2);
  const seen = looks(["form"]).flat().sort();
  equal(seen, [16, 17, 18], "drei neue Gestalten");
  for (const [entity, names, want, text] of signsOf) equal(names.map(name => Math.round(prop(entity, name) * 10) / 10), want, text);
  await wait(10);
  equal(shapes().length, 0, "Riss, Loch und Strahlen vergehen");
  // Zu viele auf einmal: Der Rest wird mit Teilchen gezeichnet
  const all = Array.from({ length: 40 }, (_, i) => single(dimension, { ...s.home, x: s.home.x + (i % 10) - 5, z: s.home.z + Math.floor(i / 10) }, "spike", { ticks: 8 }));
  equal([all.filter(Boolean).length, shapesShown()], [32, 32], "höchstens zweiunddreißig zugleich");
  await wait(12);
  equal([shapes().length, shapesShown()], [0, 0], "wieder leer");
  if (cow.isValid) cow.remove();
  await s.reset();
}, { seconds: 60 });

probe("magie_stab", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait });
  await s.reset();
  const staff = () => s.bag.getItem(0);
  // Ein frischer Stab: nur der Aether-Blitz; er bekommt seine Beschreibung
  await s.hold("aetherit_staff");
  await wait(24);
  equal([known(staff()), chosen(staff()), staff().getLore().length > 4], [{ aether_bolt: 1 }, "aether_bolt", true], "frischer Stab");
  say("Beschreibung", staff().getRawLore());
  // Ohne Mana geht nichts, danach kommt es wieder
  const cow = await s.dummy(8);
  await s.face(cow);
  setMana(me, 4);
  const had = life(cow);
  await act("use", 0);
  await act("stopUse");
  await wait(3);
  equal(life(cow), had, "ohne Mana kein Zauber");
  await wait(40);
  ok(mana(me) > 8, `Mana kehrt wieder: ${round(mana(me))}`);
  setMana(me, 100);
  await act("use", 0);
  await act("stopUse");
  await wait(2);
  ok(life(cow) < had, "mit Mana zaubert er");
  ok(me.getItemCooldown("kaw_aetherit_staff") > 5, `Ruhezeit am Stab: ${me.getItemCooldown("kaw_aetherit_staff")}`);
  // Nur auf den Block getippt (am Handy): zaubert auch
  await wait(24);
  const again = life(cow);
  await s.face(cow);
  await act("useOnBlock", 0, { x: at.x, y: at.y - 1, z: at.z + 2 }, "Up");
  await wait(8);
  ok(life(cow) < again, "auf einen Block getippt: zaubert");
  ok(ask("wants_mana", { player: me }), "mit dem Stab in der Hand ist die Manaleiste zu sehen");
  cow.remove();
  await wait(20);

  // Aufstieg: 999 Erfahrung und ein Treffer (ins Leere gezaubert lernt er nichts)
  s.bag.setItem(0, withSpells({ fire: 2 }, 999));
  await wait(4);
  equal(staff().typeId, "kingdomsatwar:aetherit_staff_fire", "noch Lehrling, der Kristall rot vom Feuer");
  choose(me, "aether_bolt");
  await act("use", 0);
  await act("stopUse");
  await wait(6);
  equal(staffXp(staff()), 999, "Erfahrung für einen Zauber ins Leere");
  const husk = await s.dummy(6, 0, "minecraft:husk");
  await s.face(husk);
  await wait(20);
  await act("use", 0);
  await act("stopUse");
  await wait(6);
  equal([staff().typeId, staffXp(staff()), known(staff()).fire, ask("staff_level", { player: me }), maxMana(me), ask("meter", { player: me, id: "staff" }), ask("meter", { player: me, id: "spell/fire" })],
    ["kingdomsatwar:aetherit_staff_adept", 1004, 2, 1, 120, 2, 2], "Aufstieg zum Adepten");
  // Wer mit einem Zauber fällt, bringt fünf für den Treffer und zwanzig für den Sieg
  await wait(20);
  husk.getComponent("minecraft:health").setCurrentValue(1);
  await act("use", 0);
  await act("stopUse");
  await wait(6);
  equal(staffXp(staff()), 1029, "Erfahrung für den Sieg");

  // Blättern: ducken und einen Platz weiter
  await act("sneak", true);
  await wait(3);
  me.selectedSlotIndex = 1;
  await wait(5);
  equal([me.selectedSlotIndex, chosen(staff()), staff().typeId], [0, "fire", "kingdomsatwar:aetherit_staff_adept_fire"], "geblättert");
  me.selectedSlotIndex = 8;
  await wait(5);
  equal([me.selectedSlotIndex, chosen(staff()), staff().typeId], [0, "aether_bolt", "kingdomsatwar:aetherit_staff_adept"], "zurückgeblättert");
  me.selectedSlotIndex = 4;
  await wait(5);
  equal(me.selectedSlotIndex, 4, "wer weiter springt, wechselt den Gegenstand");
  me.selectedSlotIndex = 0;
  await wait(5);
  // Zauberkreis: ducken und benutzen
  answers(me, ["spell.kingdomsatwar.fire"]);
  await act("use", 0);
  await act("stopUse");
  await wait(8);
  equal(chosen(staff()), "fire", "im Zauberkreis gewählt");
  await act("sneak", false);
  set(me, "windows", "plain");
  answers(me, ["spell.kingdomsatwar.aether_bolt"]);
  await openSpells(me);
  equal(chosen(staff()), "aether_bolt", "und in der Liste");
  set(me, "windows", "normal");
  answers(me, ["spell.kingdomsatwar.fire"]);
  await openSpells(me);
  equal(chosen(staff()), "fire", "und zurück auf der Scheibe");

  // Jeder Zauber ruht für sich
  me.startItemCooldown("kaw_aetherit_staff", 0);
  setMana(me, 100);
  await wait(4);
  await act("use", 0);
  await act("stopUse");
  await wait(2);
  const fire = me.getItemCooldown("kaw_aetherit_staff");
  choose(me, "aether_bolt");
  await wait(1);
  say("Ruhezeit Feuer", fire, "nach dem Wechsel", me.getItemCooldown("kaw_aetherit_staff"));
  ok(fire > 10 && me.getItemCooldown("kaw_aetherit_staff") === 0, `Ruhezeiten: Feuer ${fire}, Aether ${me.getItemCooldown("kaw_aetherit_staff")}`);

  // Magietisch
  const table = { x: at.x + 2, y: at.y, z: at.z + 2 };
  dimension.setBlockType(table, "kingdomsatwar:magic_table");
  s.bag.clearAll();
  s.bag.setItem(0, withSpells({}, 0));
  await wait(3);
  me.resetLevel();
  me.addLevels(20);
  equal(inscriptions(me, staff()).map(p => [p.name, p.lacks]), [["aether_bolt", "gems"]], "ohne alles nur der Aether-Blitz, und es fehlt Aetherit");
  s.bag.setItem(3, new ItemStack("kingdomsatwar:aetherit", 10));
  s.bag.setItem(4, new ItemStack("kingdomsatwar:ice_spell_tablet", 2));
  s.bag.setItem(5, new ItemStack("kingdomsatwar:fire_rune", 1));
  const WRITE = "gui.kingdomsatwar.magic_table.inscribe";
  set(me, "windows", "normal");
  answers(me, ["spell.kingdomsatwar.ice", WRITE, "spell.kingdomsatwar.ice", WRITE]);
  await act("lookAt", { x: table.x + 0.5, y: table.y + 0.5, z: table.z + 0.5 });
  await act("interactBlock", table, "North");
  await wait(6);
  equal([known(staff()), me.level, s.bag.getItem(3)?.amount, s.bag.getItem(4)?.amount], [{ aether_bolt: 1, ice: 1 }, 17, 9, 1], "Frosthauch eingeschrieben");
  await openTable(me, table);
  equal([known(staff()).ice, me.level, s.bag.getItem(3)?.amount, s.bag.getItem(4)], [2, 11, 7, undefined], "Frosthauch II");
  // Dasselbe mit den einfachen Fenstern: Liste und Nachfrage
  set(me, "windows", "plain");
  answers(me, ["spell.kingdomsatwar.fire", true, "spell.kingdomsatwar.aether_bolt", true]);
  await openTable(me, table);
  equal([known(staff()).fire, me.level, s.bag.getItem(5)], [1, 8, undefined], "die alte Rune gilt als Tafel");
  await openTable(me, table);
  equal([known(staff()).aether_bolt, me.level, s.bag.getItem(3)?.amount], [2, 4, 3], "Aether-Blitz II ohne Tafel");
  dimension.setBlockType(table, "minecraft:air");
  ok(RANKS.length === 6 && typeof openSpells === "function");
  s.bag.clearAll();
  await s.reset();
}, { seconds: 90 });

// Was über dem Magietisch schwebt: da, solange jemand in der Nähe ist; es zeigt, was der Stab kann, und beim Einschreiben wirbelt er hoch
probe("magie_tisch", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), table = { x: at.x + 2, y: at.y, z: at.z + 2 };
  await s.reset();
  const floating = () => dimension.getEntities({ type: "kingdomsatwar:table_fx", location: table, maxDistance: 3 });
  const says = (...names) => names.map(name => floating()[0]?.getProperty(`kingdomsatwar:${name}`));
  const appears = async (want, most = 12) => {
    for (let i = 0; i < most && !!floating().length !== want; i++) await wait(10);
    return floating().length;
  };
  dimension.setBlockType(table, "kingdomsatwar:magic_table");
  set(me, "windows", "normal");
  s.bag.clearAll();
  s.bag.setItem(0, withSpells({ aether_bolt: 1, ice: 1 }, 1000));
  s.bag.setItem(3, new ItemStack("kingdomsatwar:aetherit", 10));
  s.bag.setItem(4, new ItemStack("kingdomsatwar:fire_spell_tablet", 1));
  me.resetLevel();
  me.addLevels(20);
  equal(await appears(true), 1, "über dem Tisch schwebt etwas");
  for (let i = 0; i < 30 && says("near")[0] !== true; i++) await wait(1);          // (sein Takt beginnt versetzt: core/time.js)
  equal(says("lit", "near", "staff", "ritual"), [0b101, true, 0, 0], "es zeigt Aether-Blitz und Frosthauch");
  ok(!foe(me, floating()[0]), "niemand hält es für einen Gegner");
  answers(me, ["spell.kingdomsatwar.fire", "gui.kingdomsatwar.magic_table.inscribe"]);
  await openTable(me, table);
  await wait(3);
  equal(says("ritual", "staff"), [2, 1 + 7 + 2], "der Stab des Adepten wirbelt, noch in der Farbe des Frosthauchs");
  await wait(26);
  equal(says("ritual", "staff", "lit"), [2, 1 + 7 + 1, 0b111], "sein Kristall nimmt die Farbe des Feuers an, das Zeichen leuchtet");
  await wait(26);
  equal(says("ritual", "staff"), [0, 0], "danach ist er wieder in der Hand");
  dimension.setBlockType(table, "minecraft:air");
  equal(await appears(false, 3), 0, "ohne Tisch schwebt nichts");
  dimension.setBlockType(table, "kingdomsatwar:magic_table");
  equal(await appears(true), 1, "neuer Tisch");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 20.5 });
  equal(await appears(false, 14), 0, "wer geht, lässt nichts zurück");
  dimension.setBlockType(table, "minecraft:air");
  s.bag.clearAll();
  await s.reset();
}, { seconds: 60 });

// Was Zauberkreis und Magietisch zeigen, in allen Lagen, fürs Protokoll: tools/fenster.py zeichnet daraus die Fenster
probe("magie_fenster", async ({ ok, player, dimension, at, wait }) => {
  const { me, act } = await player(), s = stage({ me, act, dimension, at, wait }), table = { x: at.x + 2, y: at.y, z: at.z + 2 };
  await s.reset();
  open();
  dimension.setBlockType(table, "kingdomsatwar:magic_table");
  set(me, "windows", "normal");
  const look = async (levels, xp, spell, things = [], levelsOfMe = 0) => {
    s.bag.clearAll();
    s.bag.setItem(0, withSpells(levels, xp));
    things.forEach(([id, n], i) => s.bag.setItem(2 + i, new ItemStack(`kingdomsatwar:${id}`, n)));
    me.resetLevel();
    me.addLevels(levelsOfMe);
    await wait(4);
    choose(me, spell);
    for (const show of [() => openSpells(me), () => openTable(me, table)]) {
      answers(me, []);
      await show();
      await wait(2);
    }
  };
  await look({ aether_bolt: 1 }, 0, "aether_bolt");
  await look({ aether_bolt: 2, fire: 2, ice: 1 }, 2400, "fire", [["aetherit", 12], ["ice_spell_tablet", 1], ["nature_spell_tablet", 1]], 23);
  await look({ aether_bolt: 1, lightning: 3, nature: 2, earth: 1 }, 12000, "nature", [["aetherit", 1], ["water_spell_tablet", 1]], 2);
  await look(ALL(3), 100000, "lightning", [["aetherit", 30]], 40);
  ok(true);
  dimension.setBlockType(table, "minecraft:air");
  s.bag.clearAll();
  await s.reset();
}, { seconds: 40 });
