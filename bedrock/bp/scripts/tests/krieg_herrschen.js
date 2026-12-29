// Herrschen mit dem Schwert: eigenes Land mit Grenzsteinen abstecken, den Heerbann rufen, Spione schicken; Bündnis und Fehde zwischen zwei Spielern; ein Heerhaufen
// vor der eigenen Siedlung – einmal unverteidigt (er plündert und zieht ab), einmal geschlagen.
import { ItemStack } from "@minecraft/server";
import { ask, on } from "../core/bus.js";
import { gameTime } from "../core/clock.js";
import { count, give, total } from "../core/coins.js";
import { STONE_ARMS } from "../data/war.js";
import { slay } from "./lib/herrscher.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";
import { dismiss, raise } from "../war/army/men.js";
import { menOf } from "../war/army/roster.js";
import { lordsAllied } from "../war/sides.js";
import { makePeace, pactIf, reset, sabotaged } from "../war/realm/state.js";
import { rumoured, standing } from "../war/realm/diplomacy.js";
import { landAt, morgen, realmsSeen, stonesOf } from "../war/realm/land.js";
import { deal, openLords } from "../war/realm/lordwindows.js";
import { bonds, standing as lordStanding } from "../war/realm/lords.js";
import { march, raids } from "../war/realm/raids.js";
import { realmAt, realmsAround } from "../war/realm/realms.js";
import { levy, levyWait, openLevy, openSpies, spyReturns, targets } from "../war/realm/reign.js";
import { warriorsOf } from "../war/realm/warriors.js";
import { afterDamage } from "../core/damage.js";
import { rise } from "../town/reign.js";
import { citizensOf, spawnCitizen } from "../town/citizens.js";

const say = (...x) => console.warn(`[KAW] Herrschen: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
const feats = [];
on("feat", ({ player, id }) => feats.push(`${player?.name} ${id}`));
const clearMen = me => {
  for (const one of menOf(me.id)) dismiss(one);
};

probe("Herrschen: Land, Heerbann, Spione", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z + 2 }), bag = me.getComponent("minecraft:inventory").container, realm = realmAt(at.x - 13, at.z - 13);   // (wo der erste Stein steht: Mancher Weltsame hat die Grenze zweier Reiche mitten auf der Probenplatte)
  const has = id => feats.includes(`${me.name} ${id}`);
  if (realm) reset(realm.id);
  me.selectedSlotIndex = 0;
  bag.setItem(0, new ItemStack("kingdomsatwar:border_stone", 8));
  const put = async (x, z) => {
    me.teleport({ x: x + 0.5, y: at.y, z: z + (z > 0 ? -1.5 : 2.5) });
    await wait(3);
    await act("useOnBlock", 0, { x, y: at.y - 1, z }, "Up");
    await wait(5);
    return dimension.getBlock({ x, y: at.y, z })?.typeId === "kingdomsatwar:border_stone";
  };
  // fremdes Land: Beim ersten Mal wird gewarnt, beim zweiten ist es Landnahme und Krieg
  const first = await put(at.x - 13, at.z - 13), second = await put(at.x - 13, at.z - 13);
  if (realm) equal([first, second, standing(realm, me.id), bag.getItem(0)?.amount], [false, true, "war", 7], "Landnahme");
  else ok(second || first, "kein Stein");
  const arms = dimension.getBlock({ x: at.x - 13, y: at.y, z: at.z - 13 }).permutation, sides = ["minecraft:cardinal_direction", "kaw:front", "kaw:front_more", "kaw:back", "kaw:back_more"].map(name => arms.getState(name));
  const outside = sides[0] === "south" ? realmAt(at.x - 13, at.z - 21) : realmAt(at.x - 21, at.z - 13);
  equal([["south", "east"].includes(sides[0]), sides[1], sides[2], STONE_ARMS[sides[3] + 16 * sides[4] - 1] ?? null], [true, 1, 0, outside?.design ?? null], "Wappen auf dem Stein");
  const insist = async (x, z) => await put(x, z) || await put(x, z);          // (liegt der Platz schon in einem anderen Reich, warnt es erst)
  ok(await insist(at.x + 13, at.z - 13) && await insist(at.x, at.z + 13), "die anderen Steine stehen nicht");
  equal([stonesOf(town).length, landAt(dimension.id, { x: at.x, y: at.y, z: at.z - 11 })?.id, morgen(town) > 0, has("kingdoms/own_land")], [3, town.id, true, true], "eigenes Land");
  // Heerbann aus zwei Lehensdörfern
  town.rule.fiefs = 2;
  answers(me, ["gui.kingdomsatwar.town.reign.levy.call"]);
  await openLevy(me, town);
  await wait(10);
  equal([menOf(me.id).length, menOf(me.id).every(m => m.lv > gameTime()), levyWait(town), levy(me, town).ok, has("kingdoms/levy")], [4, true, 3, false, true], "Heerbann");
  for (const m of menOf(me.id)) m.lv = gameTime() - 1;
  await wait(130);
  equal(menOf(me.id).length, 0, "nach einem Tag gehen sie heim");
  // Spione
  const court = realmsAround(at.x, at.z, 3000).find(r => r.id !== realm?.id);
  reset(court.id);
  if (!realmsSeen(me).includes(court.id)) realmsSeen(me).push(court.id);
  ok(targets(me).includes(court), "das Reich ist nicht bekannt");
  give(me, 60);
  const purse = total(me);
  answers(me, [targets(me).indexOf(court), "gui.kingdomsatwar.town.reign.mission.plans", "kaw.war.spy.send"]);
  await openSpies(me, town);
  equal([purse - total(me), spyReturns(town, "success"), (pactIf(court.id, me.id)?.intel ?? 0) > gameTime(), has("kingdoms/spy")], [18, "success", true, true], "Pläne gestohlen");
  for (const [mission, done] of [["sabotage", () => sabotaged(court.id)], ["rumours", () => rumoured(court, me.id)]]) {
    give(me, 18);
    answers(me, [targets(me).indexOf(court), `gui.kingdomsatwar.town.reign.mission.${mission}`, "kaw.war.spy.send"]);
    await openSpies(me, town);
    equal([spyReturns(town, "success"), !!done()], ["success", true], mission);
  }
  give(me, 18);
  answers(me, [targets(me).indexOf(court), "gui.kingdomsatwar.town.reign.mission.plans", "kaw.war.spy.send"]);
  await openSpies(me, town);
  equal([spyReturns(town, "caught"), standing(court, me.id)], ["caught", "war"], "gefasst: Krieg");
  for (const r of [realm, court]) if (r) reset(r.id);
  endTown(town);
}, { seconds: 90 });

probe("Herrschen: Reiche der Spieler", async ({ equal, player, dimension, at, wait }) => {
  const { me: anna } = await player({ name: "Annegret", at: { x: at.x - 3.5, y: at.y, z: at.z + 0.5 } }), { me: bert } = await player({ name: "Bertram", at: { x: at.x + 3.5, y: at.y, z: at.z + 0.5 } });
  const a = newTown(anna, dimension, { x: at.x - 8, y: at.y, z: at.z + 5 }, "Annastadt"), b = newTown(bert, dimension, { x: at.x + 8, y: at.y, z: at.z + 5 }, "Bertsheim"), G = "gui.kingdomsatwar.town.realms.do.";
  await wait(5);
  answers(anna, [0, `${G}alliance`, true]);
  await openLords(anna);
  equal(lordStanding(a.id, b.id), "peace", "erst nur angeboten");
  answers(bert, [0, `${G}accept`, true]);
  await openLords(bert);
  await wait(45);
  equal([lordStanding(a.id, b.id), lordsAllied(anna.id, bert.id), ["Annegret", "Bertram"].every(n => feats.includes(`${n} kingdoms/lords_alliance`))], ["alliance", true, true], "Bündnis");
  equal([deal(anna, a, b, "dissolve").ok, deal(anna, a, b, "war").ok, lordStanding(b.id, a.id), ask("feud", { player: anna, other: bert }, false)], [true, true, "war", true], "Fehde");
  equal([deal(bert, b, a, "peace").ok, deal(anna, a, b, "accept").ok, lordStanding(a.id, b.id)], [true, true, "truce"], "Frieden");
  equal([deal(bert, b, a, "fealty").ok, deal(anna, a, b, "accept").ok, lordStanding(a.id, b.id), feats.includes("Annegret kingdoms/liege")], [true, true, "vassal", true], "Lehnseid");
  equal(deal(anna, a, b, "release").ok, true, "freigelassen");
  Object.assign(bonds(), { bonds: [], truces: [], fealties: {} });
  for (const town of [a, b]) endTown(town);
}, { seconds: 60 });

probe("Herrschen: Heerhaufen vor der Siedlung", async ({ ok, equal, player, dimension, at, wait }) => {
  // (weit genug fort: Wen sie sehen, den greifen sie an, ehe sie ans Plündern denken)
  const away = { x: at.x - 34.5, y: at.y, z: at.z + 34.5 }, { me } = await player({ at: away }), realm = realmsAround(at.x, at.z, 3000).find(r => !r.great), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  // ebenes Feld bis zum Sammelplatz: Unten im Gelände kämen je nach Welt nicht alle an
  const field = block => {
    for (const [x, z] of [[-48, -48], [1, -48], [-48, 1], [1, 1]]) dimension.runCommand(`fill ${at.x + x} ${at.y - 1} ${at.z + z} ${at.x + x + 48} ${at.y - 1} ${at.z + z + 48} ${block}`);
  };
  field("stone");
  await wait(5);
  const barrel = storage(town, dimension, { x: at.x + 2, y: at.y, z: at.z }, [["bread", 60], ["oak_log", 40]]), box = barrel.getComponent("minecraft:inventory").container;
  const stock = () => [...Array(box.size).keys()].reduce((n, i) => n + (box.getItem(i)?.amount ?? 0), 0), before = stock();
  reset(realm.id);
  let raid = march(realm, me, town, { roles: ["captain", "footman", "footman"] });
  if (!ok(!!raid, "kein Sammelplatz")) return endTown(town);
  // niemand am Banner: Sie plündern und ziehen ab
  for (let i = 0; i < 90 && raids().includes(raid); i++) {
    await wait(20);
    if (me.location.y < at.y - 3) me.teleport(away);
  }
  say("geplündert", { Sammelplatz: raid.muster, gefallen: raid.dead, vorher: before, nachher: stock(), vorbei: !raids().includes(raid), abgezogen: raid.home !== undefined });
  ok(!raids().includes(raid) && raid.home !== undefined && stock() < before && stock() > before * 0.5, `nicht geplündert: ${before} -> ${stock()}`);
  equal(warriorsOf(realm.id, f => f.w.raid === raid.id).length, 0, "sie sind abgezogen");
  // jetzt steht einer am Banner, und der Heerhaufen fällt: Die Kriegskasse liegt im Lager
  makePeace(realm.id, me.id);
  raid = march(realm, me, town, { roles: ["captain", "footman"] });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 3.5 });
  const guard = raise(me, "knight", dimension, { x: at.x - 2, y: at.y, z: at.z + 2 });
  await wait(40);
  await slay(warriorsOf(realm.id, one => one.w.raid === raid.id), guard.entity, wait);
  await wait(50);
  const silver = [...Array(box.size).keys()].reduce((n, i) => n + (box.getItem(i)?.typeId === "kingdomsatwar:silver_coin" ? box.getItem(i).amount : 0), 0);
  ok(!raids().includes(raid) && silver + count(me, "kingdomsatwar:silver_coin") >= 4 && feats.includes(`${me.name} war/warband`), `kein Sieg: Silber ${silver}`);
  clearMen(me);
  reset(realm.id);
  endTown(town);
  field("air");
}, { seconds: 140 });

probe("Herrschen: Aufstand", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 12.5, y: at.y, z: at.z + 12.5 } }), town = newTown(me, dimension, { x: at.x, y: at.y, z: at.z }, "Unruhig");
  for (const job of ["farmer", "farmer", "lumberjack", "miner", "innkeeper"]) spawnCitizen(town, job);
  await wait(20);
  const folk = citizensOf(town), far = b => Math.hypot(b.entity.location.x - at.x, b.entity.location.z - at.z), blows = [];
  equal(folk.length, 5, "fünf Bürger");
  folk.forEach((b, i) => b.entity.teleport({ x: at.x - 12.5 + i, y: at.y, z: at.z - 11.5 }));
  // ohne Gegner (ihr Herr ist im Kreativmodus): Sie rotten sich am Banner zusammen
  ok(rise(town, 4), "kein Aufstand");
  const rebels = folk.filter(b => b.me.rebel);
  await wait(200);
  ok(rebels.every(b => far(b) < 8), `nicht am Banner: ${rebels.map(b => far(b).toFixed(1))}`);
  // das Heer ihres Herrn stellt sich ihnen, von selbst
  afterDamage("Probe: Aufstand", hit => rebels.some(b => b.entity.id === hit.attacker?.id) && blows.push(`${hit.target.typeId.slice(10)} ${hit.amount.toFixed(1)}`));
  const men = ["swordsman", "knight", "spearman"].map((type, i) => raise(me, type, dimension, { x: at.x + 7 + i, y: at.y, z: at.z + 7 }));
  let met = false;
  for (let i = 0; i < 60 && town.rule.rebels.length; i++) {
    met ||= men.some(f => rebels.some(b => b.entity.id === f.target?.id));
    await wait(10);
  }
  ok(met, "Das Heer sieht nur zu");
  say("Aufstand", { übrig: town.rule.rebels.length, Hiebe: blows.slice(0, 8), Leben: men.map(f => f.entity.isValid) });
  equal([town.rule.rebels.length, town.people.length, town.rule.mood >= 40], [0, 5, true], "niedergeschlagen, und niemand ist gefallen");
  ok(blows.some(text => /knight|swordsman|spearman/.test(text)), "sie greifen auch die Soldaten an");
  await wait(40);                                                          // (ein Soldat prüft sein Ziel nur alle zwanzig bis dreißig Ticks)
  ok(citizensOf(town).every(b => !b.me.rebel && b.entity.getComponent("minecraft:health").currentValue === 20), "danach ist jeder wieder bei Kräften");
  ok(men.every(f => !rebels.some(b => b.entity.id === f.target?.id)), "und das Heer lässt von ihnen ab");
  clearMen(me);
  // der Herr selbst: drei Schaden je Hieb, die Schwierigkeit rechnet das Spiel dazu
  me.setGameMode("Survival");
  me.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 0.5 });
  blows.length = 0;
  ok(rise(town, 2), "kein zweiter Aufstand");
  for (const b of citizensOf(town).filter(one => one.me.rebel)) rebels.push(b);
  await wait(100);
  ok(blows.some(text => text.startsWith("player")), `Sie lassen ihren Herrn in Ruhe: ${blows}`);
  say("gegen den Herrn", blows.slice(0, 5));
  endTown(town);
}, { seconds: 90 });
