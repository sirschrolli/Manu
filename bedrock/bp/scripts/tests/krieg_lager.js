// Das Heer im Lager mit einem echten Spieler: Feldscher, Feldherrentisch (heilen, befördern, ausbilden, Proviant), Söldnertafel, Zelt in der Nacht,
// Feldküche, Truppen verleihen – und die Werkzeuge für Spielleiter.
import { BlockPermutation, InputPermissionCategory, ItemStack, system, world } from "@minecraft/server";
import { give, total as purse } from "../core/coins.js";
import { emit } from "../core/bus.js";
import { alive } from "../core/combat.js";
import { mark, marked, unmark } from "../core/screen.js";
import { gather, resetGroups } from "../story/group.js";
import { answers, probe } from "./lib/probe.js";
import { endTown, newTown } from "./lib/siedlung.js";
import { openAdmin } from "../core/admin.js";
import { buildYard, callArmy, callGang, giveTroops, setStanding } from "../war/admin.js";
import { everyFighter, fighterOf, fullLife, life, setShare } from "../war/fighter.js";
import { garrisonOf, march, station } from "../war/army/garrison.js";
import { bodyOfMan, dismiss, raise } from "../war/army/men.js";
import { lend, lendable, near, recall } from "../war/army/loans.js";
import { mercenariesAt, refill } from "../war/army/mercenaries.js";
import { missing } from "../war/army/provisions.js";
import { menOf } from "../war/army/roster.js";
import { FOLLOW, MEAL, PATROL } from "../war/army/types.js";
import { total } from "../war/army/veterancy.js";
import { camp, openBoard, openTable, promote, rankUp } from "../war/army/windows.js";
import { asleep, bedDown } from "../war/camp/bed.js";
import { campInfo, tentsNear } from "../war/camp/camp.js";
import { add, kitchenMeal, stock } from "../war/camp/kitchen.js";
import { freeBandits } from "../war/bounty/captive.js";
import { CLOSED, gangs, setState } from "../war/bounty/gangs.js";
import { standing } from "../war/realm/diplomacy.js";
import { realmOf } from "../war/realm/realms.js";
import { warriorsOf } from "../war/realm/warriors.js";
import { find, longEnough, obstruction } from "../war/tourney/lists.js";

const say = (...x) => console.warn(`[KAW] Lager: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v, (k, n) => (typeof n === "number" ? Math.round(n * 100) / 100 : n)))).join(" ")}`);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const clearMen = me => {
  for (const one of menOf(me.id)) dismiss(one);
};

probe("Lager: Feldscher und Feldherrentisch", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), bag = me.getComponent("minecraft:inventory").container, table = { x: at.x + 2, y: at.y, z: at.z + 2 };
  dimension.setBlockType(table, "kingdomsatwar:recruitment_table");
  const knight = raise(me, "knight", dimension, { x: at.x - 3, y: at.y, z: at.z }), surgeon = raise(me, "field_surgeon", dimension, { x: at.x - 6, y: at.y, z: at.z });
  await wait(20);
  setShare(knight, 0.4);
  const low = life(knight);
  await wait(160);
  say("Feldscher", { vorher: low, nachher: life(knight), voll: fullLife(knight) });
  ok(life(knight) > low + 5, "der Feldscher verbindet ihn nicht");
  // alle heilen: der Feldscher im Lager halbiert den Preis
  setShare(knight, 0.5);
  give(me, 300);
  let before = purse(me);
  answers(me, ["gui.kingdomsatwar.recruitment.heal"]);
  await openTable(me, table);
  ok(life(knight) > fullLife(knight) - 0.5 && before > purse(me), `nicht geheilt: ${life(knight).toFixed(1)} von ${fullLife(knight)}, bezahlt ${before - purse(me)}`);
  // befördern braucht die Stufe, dann Sold und Eisen
  equal(rankUp(me, knight), "needs_level", "ohne Erfahrung kein Rang");
  knight.me.x = total(3);
  bag.addItem(new ItemStack("minecraft:iron_ingot", 16));
  const plain = fullLife(knight);
  equal([rankUp(me, knight), knight.me.r], ["trained", 1], "Veteran");
  await wait(3);
  ok(fullLife(knight) > plain * 1.2 && knight.entity.getProperty("kingdomsatwar:rank") === 1, `Leben ${plain} -> ${fullLife(knight)}`);
  // ausbilden: aus dem Ritter wird ein Waffenknecht, Name und Rang bleiben
  const { name } = knight.me;
  bag.addItem(new ItemStack("kingdomsatwar:steel_ingot", 16));
  equal(promote(me, knight, "man_at_arms"), "promoted", "Ausbildung");
  await wait(8);
  const fresh = camp(me, table).find(f => f.me.t === "man_at_arms");
  ok(!!fresh && fresh.me.name === name && fresh.me.r === 1 && fresh.entity.typeId === "kingdomsatwar:man_at_arms", `Waffenknecht ${fresh?.me.name} statt ${name}`);
  // ein Namensschild tauft ihn um
  const label = new ItemStack("minecraft:name_tag");
  label.nameTag = "Eisenhart";
  me.selectedSlotIndex = 0;
  bag.setItem(0, label);
  me.teleport({ x: fresh.entity.location.x + 1.8, y: at.y, z: fresh.entity.location.z });
  await wait(3);
  await act("lookAtEntity", fresh.entity.id);
  await act("interactEntity", fresh.entity.id);
  await wait(4);
  equal([fresh.me.name, fresh.entity.nameTag.includes("Eisenhart"), bag.getItem(0)?.typeId ?? null], ["Eisenhart", true, null], "Namensschild");
  // Proviant aus dem Gepäck
  for (const f of camp(me, table)) f.me.ra = 1;
  const lack = missing(menOf(me.id));
  bag.addItem(new ItemStack("minecraft:cooked_beef", 32));
  answers(me, ["gui.kingdomsatwar.recruitment.provisions"]);
  await openTable(me, table);
  ok(missing(menOf(me.id)) < lack, `Proviant fehlt noch immer: ${missing(menOf(me.id))} von ${lack}`);
  // das Schild über der Schnellleiste
  const target = fresh ?? surgeon;
  let plate = "";
  for (let i = 0; i < 6 && !plate.includes(target.me.name); i++) {
    await act("lookAtEntity", target.entity.id);
    await wait(10);
    plate = JSON.stringify(marked(me, "kaw:soldat") ?? "");
  }
  ok(/^\["s\d1\d{4}"/.test(plate) && plate.includes(target.me.name) && plate.includes("soldier.kingdomsatwar.level"), `kein Schild über dem Soldaten ${target.me.name}: ${plate.slice(0, 700)}`);
  // Unter dem Fadenkreuz steht immer nur eines: Eine Kombo geht vor
  mark(me, "kaw:kombo", ["k010", "§rProbe"]);
  await wait(22);
  equal(marked(me, "kaw:soldat"), undefined, "während einer Kombo steht dort kein Soldat");
  unmark(me, "kaw:kombo");
  clearMen(me);
  await wait(10);
}, { seconds: 60 });

probe("Lager: Söldner", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), board = { x: at.x + 4, y: at.y, z: at.z + 4 };
  me.teleport({ x: at.x + 4.5, y: at.y, z: at.z + 1.5 });
  dimension.setBlockPermutation(board, BlockPermutation.resolve("kingdomsatwar:mercenary_board", { "minecraft:cardinal_direction": "north" }));
  refill(dimension, board);
  await wait(10);
  const men = mercenariesAt(dimension, board);
  say("Söldner", men.map(f => [f.me.t, f.me.r, f.me.name]));
  ok(men.length >= 1 && men.length <= 3, `${men.length} Söldner`);
  give(me, 5000);
  const before = purse(me), first = men[0];
  answers(me, [0, "gui.kingdomsatwar.mercenaries.hire"]);
  await openBoard(me, board);
  await wait(10);
  equal([menOf(me.id).length, before > purse(me), !!first.me.hall], [1, true, false], "angeheuert und bezahlt");
  for (const f of mercenariesAt(dimension, board)) f.entity.remove();
  clearMen(me);
  // die Dorfwache dient keinem, auch wenn jemand danebensteht; aus dem Ei gehört er dem, der ihn holt
  const spot = { x: at.x + 2.5, y: at.y, z: at.z + 1.5 }, watchman = dimension.spawnEntity("kingdomsatwar:swordsman", spot);
  emit("person_placed", { entity: watchman, place: { kind: "village_timber", id: "probe", x: spot.x, y: spot.y, z: spot.z, data: {} }, details: {} });
  const own = dimension.spawnEntity("kingdomsatwar:archer", { ...spot, z: at.z - 2.5 }), wolf = dimension.spawnEntity("minecraft:zombie", { ...spot, x: at.x - 6.5 });
  await wait(30);
  const f = fighterOf(watchman);
  equal([!!f?.side.guard, f?.me.m, f?.me.o ?? null, menOf(me.id).length, fighterOf(own)?.side.lord === me.id], [true, PATROL, null, 1, true], "Dorfwache und Rekrut");
  for (let i = 0; i < 50 && alive(wolf); i++) await wait(10);
  ok(!alive(wolf), "die Dorfwache lässt den Zombie laufen");
  for (const e of [watchman, wolf]) if (e.isValid) e.remove();
  clearMen(me);
}, { seconds: 60 });

probe("Lager: Zelt und Feldküche", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player(), base = { x: at.x + 5, y: at.y, z: at.z };
  // das Zelt ist zwei Blöcke lang: Fuß vorn, Kopf in Blickrichtung
  me.selectedSlotIndex = 0;
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("kingdomsatwar:tent"));
  for (const [i, z] of [0, 1].entries()) dimension.setBlockPermutation({ x: base.x, y: base.y, z: base.z - z }, BlockPermutation.resolve("kingdomsatwar:tent", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": i }));
  // von Hand aufgestellt sind es auch zwei Blöcke, und bricht man einen ab, ist das ganze Zelt fort
  const spot = { x: at.x - 9, y: at.y, z: at.z - 9 }, cloth = () => [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]].map(([x, z]) => ({ x: spot.x + x, y: at.y, z: spot.z + z })).filter(p => dimension.getBlock(p).typeId === "kingdomsatwar:tent");
  me.teleport({ x: spot.x + 0.5, y: at.y, z: spot.z + 3 }, { facingLocation: { x: spot.x + 0.5, y: at.y, z: spot.z } });
  await wait(3);
  await act("useOnBlock", 0, { ...spot, y: at.y - 1 }, "Up");
  await wait(4);
  equal(cloth().length, 2, "Zelt aus der Hand");
  if (cloth().length) dimension.runCommand(`setblock ${cloth()[0].x} ${at.y} ${cloth()[0].z} air destroy`);
  await wait(4);
  equal(cloth().length, 0, "abgebaut");
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
  const pot = { x: at.x - 4, y: at.y, z: at.z };
  dimension.setBlockType(pot, "kingdomsatwar:field_kitchen");
  await wait(100);
  equal(tentsNear(dimension, me.location).length, 1, "ein Zelt im Umkreis");
  // Eintopf
  equal(add(dimension, pot, 6, 20), 20, "Essen in den Kessel");
  await wait(2);
  equal([stock(dimension, pot), dimension.getBlock(pot).permutation.getState("kaw:stew")], [120, true], "der Kessel ist voll und dampft");
  equal(campInfo(dimension, me.location).tents ?? tentsNear(dimension, me.location).length, 1, "das Band am Tisch zählt das Zelt");
  const man = raise(me, "swordsman", dimension, { x: at.x + 1, y: at.y, z: at.z + 4 });
  await wait(10);
  equal([kitchenMeal(dimension, man.entity.location, man), stock(dimension, pot)], [true, 120 - MEAL], "er isst warm");
  // nachts sucht die Patrouille das Zelt und schläft darin
  world.setTimeOfDay(15000);
  Object.assign(man.me, { ca: false, m: PATROL, p: [at.x + 1, at.y, at.z + 4] });              // (auf dem Schlachtzug wacht er)
  setShare(man, 0.6);
  let slept = false;
  for (let i = 0; i < 60 && !slept; i++) {
    await wait(10);
    slept = man.entity.getProperty("kingdomsatwar:rest") === 1;
  }
  say("Nachtruhe", { schläft: slept, Abstand: flat(man.entity.location, { x: base.x + 0.5, z: base.z }), Leben: life(man) });
  ok(slept && flat(man.entity.location, { x: base.x + 0.5, z: base.z - 0.5 }) < 1.6, "er legt sich nicht ins Zelt");
  await wait(80);                                                          // (wer nur kurz lag, hat nicht durchgeschlafen)
  world.setTimeOfDay(1000);
  await wait(60);
  equal(man.entity.getProperty("kingdomsatwar:rest"), 0, "am Morgen steht er auf");
  ok(life(man) > fullLife(man) - 0.5, `ganz geheilt am Morgen: ${life(man)} von ${fullLife(man)}`);
  world.setTimeOfDay(6000);
  clearMen(me);
}, { seconds: 80 });

probe("Lager: Leinen brennt", async ({ ok, dimension, at, wait }) => {
  const { doFireTick, randomTickSpeed } = world.gameRules, seen = (places, id) => places.filter(p => dimension.getBlock(p)?.typeId === id).length;
  world.gameRules.doFireTick = true;
  // drei Zelte, neben jedem Feuer auf Netherstein (das geht nicht aus): Leinen brennt wie Wolle, und mit der einen Hälfte fällt die andere
  const tents = [0, 5, 10].map(i => ({ x: at.x + i, y: at.y, z: at.z - 6 })), halves = tents.flatMap(p => [p, { ...p, z: p.z - 1 }]);
  for (const p of tents) {
    for (const i of [0, 1]) dimension.setBlockPermutation({ ...p, z: p.z - i }, BlockPermutation.resolve("kingdomsatwar:tent", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": i }));
    for (const side of [-1, 1]) {
      dimension.setBlockType({ x: p.x + side, y: p.y - 1, z: p.z }, "minecraft:netherrack");
      dimension.setBlockType({ x: p.x + side, y: p.y, z: p.z }, "minecraft:fire");
    }
  }
  // (zum Vergleich Wolle an genauso einem Feuer)
  const wool = [0, 5, 10].map(i => ({ x: at.x + i, y: at.y, z: at.z - 11 }));
  for (const p of wool) {
    dimension.setBlockType(p, "minecraft:white_wool");
    for (const side of [-1, 1]) {
      dimension.setBlockType({ x: p.x + side, y: p.y - 1, z: p.z }, "minecraft:netherrack");
      dimension.setBlockType({ x: p.x + side, y: p.y, z: p.z }, "minecraft:fire");
    }
  }
  let ticks = 0;
  const after = [];
  while (seen(halves, "kingdomsatwar:tent") === 6 && ticks < 1200) {
    await wait(20);
    ticks += 20;
    after.push([seen(halves, "kingdomsatwar:tent"), seen(wool, "minecraft:white_wool")]);
  }
  await wait(5);
  const left = seen(halves, "kingdomsatwar:tent");
  say("Zelte am Feuer", { Ticks: ticks, Hälften: left, Verlauf: after });
  ok(left < 6, "kein Zelt brennt ab");
  ok(left % 2 === 0, "ein halbes Zelt steht noch");
  // Lava steckt auch an, was selbst nicht verbrennt (Seide) – das Laub der Meeresbäume lässt sie in Ruhe
  world.gameRules.randomTickSpeed = 300;
  const pools = Object.fromEntries(["silk_block", "coralwood_leaves", "medieval_stone"].map((name, i) => {
    const lava = { x: at.x - 10 + i * 8, y: at.y - 1, z: at.z + 8 }, above = [];
    for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) {
      if (x || z) dimension.setBlockType({ x: lava.x + x, y: lava.y, z: lava.z + z }, `kingdomsatwar:${name}`);
      for (const y of [1, 2]) above.push({ x: lava.x + x, y: lava.y + y, z: lava.z + z });
    }
    dimension.setBlockType(lava, "minecraft:lava");
    return [name, { above, lit: 0 }];
  }));
  for (let i = 0; i < 300; i++) {
    await wait(1);
    for (const pool of Object.values(pools)) pool.lit += seen(pool.above, "minecraft:fire") > 0;
  }
  Object.assign(world.gameRules, { doFireTick, randomTickSpeed });
  say("Lava daneben", Object.fromEntries(Object.entries(pools).map(([name, pool]) => [name, pool.lit])));
  ok(pools.silk_block.lit > 0, "Lava steckt Seide nicht an");
  ok(!pools.coralwood_leaves.lit && !pools.medieval_stone.lit, "Lava steckt an, was sie in Ruhe lassen soll");
}, { seconds: 100 });

probe("Lager: selbst im Zelt", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), base = { x: at.x + 5, y: at.y, z: at.z }, moves = () => me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Movement);
  for (const [i, z] of [0, 1].entries()) dimension.setBlockPermutation({ x: base.x, y: base.y, z: base.z - z }, BlockPermutation.resolve("kingdomsatwar:tent", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": i }));
  await wait(100);
  const tent = tentsNear(dimension, me.location)[0];
  world.setTimeOfDay(15000);
  bedDown(me, tent);
  await wait(10);
  equal([asleep(me), moves()], [true, false], "er liegt im Zelt");
  for (let i = 0; i < 20 && asleep(me); i++) await wait(10);
  equal([asleep(me), moves(), world.getTimeOfDay() < 2000], [false, true, true], "am Morgen steht er auf und darf sich rühren");
  // die Welt ging zu, während er lag: Beim Wiederkommen (hier: nach dem Tod) ist er frei
  world.setTimeOfDay(15000);
  bedDown(me, tent);
  await wait(10);
  me.kill();
  await wait(5);
  system.sendScriptEvent("kawprobe:do", JSON.stringify({ name: me.name, action: "respawn", args: [] }));
  await wait(25);
  ok(!asleep(me) && moves(), "nach dem Tod im Zelt kommt er nicht mehr vom Fleck");
  world.setTimeOfDay(6000);
}, { seconds: 50 });

probe("Lager: Garnison", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), town = newTown(me, dimension, { x: at.x + 6, y: at.y, z: at.z + 6 });
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const men = ["swordsman", "archer"].map((type, i) => raise(me, type, dimension, { x: at.x - 6 + i * 2, y: at.y, z: at.z - 6 }));
  await wait(10);
  ok(men.every(f => station(f)?.id === town.id && !f.me.ca), "in die Garnison geschickt");
  await wait(160);
  const near = f => f.entity.isValid && flat(f.entity.location, { x: at.x + 6.5, z: at.z + 6.5 }) < 12;
  ok(men.every(near) && garrisonOf(town).length === 2, `nicht am Stadtbanner: ${men.map(f => f.entity.isValid && f.entity.location.x.toFixed(1))}`);
  // einer war weit fort, als er heimgeschickt wurde: Er wartet als Eintrag und steht wieder da, sobald die Siedlung wach ist
  const { me: far } = men[0];
  men[0].dead = true;
  delete far.e;
  men[0].entity.remove();
  await wait(50);
  const back = bodyOfMan(far);
  ok(!!back?.entity.isValid && near(back) && garrisonOf(town).length === 2, "der Heimgekehrte steht nicht wieder da");
  equal([march([back, men[1]]), back?.me.m, back?.me.ca], ["marched", FOLLOW, true], "auf den Schlachtzug");
  clearMen(me);
  endTown(town);
}, { seconds: 50 });

probe("Lager: Verleihen und Werkzeuge", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player(), { me: friend } = await player({ at: { x: at.x + 3.5, y: at.y, z: at.z + 3.5 } });
  for (const p of [me, friend]) p.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  const men = giveTroops(me, ["swordsman", "archer", "spearman"]);
  await wait(10);
  equal([men.length, menOf(me.id).length], [3, 3], "Truppe geschenkt");
  resetGroups();
  gather(me, [me, friend]);
  equal([near(me).map(p => p.id), lendable(me).length], [[friend.id], 3], "ein Freund ist in der Nähe");
  equal(lend(me, friend, men.slice(0, 2)), 2, "zwei verliehen");
  await wait(20);
  equal([menOf(friend.id).length, menOf(me.id).length, men[0].side.lord === friend.id], [2, 1, true], "sie dienen jetzt dem anderen");
  equal(recall(me), 2, "zurückgerufen");
  await wait(5);
  equal([menOf(friend.id).length, menOf(me.id).length, men[0].me.m], [0, 3, FOLLOW], "wieder daheim");
  clearMen(me);
  // Werkzeuge: Haltung eines Reichs, feindliches Heer, Turnierplatz, Räuberlager
  const realm = realmOf("rabenstein");
  equal(["war", "peace", "trade", "alliance", "conquered"].map(state => setStanding(me, realm, state)), ["war", "peace", "trade", "alliance", "conquered"], "Haltung gesetzt");
  setStanding(me, realm, "peace");
  const foes = callArmy(me, realm);
  await wait(80);
  say("Heer", foes.map(f => f.role.id), standing(realm, me.id));
  ok(foes.length >= 5 && standing(realm, me.id) === "war" && foes.some(f => f.entity.isValid && f.target), "das feindliche Heer greift nicht an");
  for (const f of warriorsOf(realm.id)) f.entity.remove();
  setStanding(me, realm, "peace");
  me.setRotation({ x: 0, y: 0 });
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z - 12.5 }, { rotation: { x: 0, y: 0 } });
  await wait(5);
  const { board, horse } = buildYard(me);
  await wait(5);
  const l = find(dimension, board);
  ok(!!l && longEnough(l) && !obstruction(dimension, l) && horse.isValid, `Turnierplatz: ${JSON.stringify(l)} ${JSON.stringify(l && obstruction(dimension, l))}`);
  horse.remove();
  const gang = callGang(me);
  await wait(10);
  ok(!!gang && freeBandits(dimension, gang, 30).length >= 3, `Räuberlager: ${gang && freeBandits(dimension, gang, 30).length}`);
  for (const e of freeBandits(dimension, at, 90)) e.remove();
  for (const one of gangs()) setState(one, CLOSED);
  // der Eintrag im Menü der Spielleiter (in der Mitte der Platte, damit kein Ross hinunterfällt)
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 7.5 });
  answers(me, ["kaw.war.admin.title", "kaw.war.admin.troops", "kaw.war.admin.troops.riders"]);
  await openAdmin(me);
  await wait(25);
  const riders = menOf(me.id);
  // (wo es für ein Ross zu eng ist, bekommt der Reiter seines erst, wenn er Platz hat: Dann treten sie hinaus)
  for (let i = 0; i < 8 && dimension.getEntities({ type: "kingdomsatwar:warhorse" }).length < 4; i++) {
    [...everyFighter()].filter(f => f.me?.t === "lancer" && !f.mount?.isValid).forEach((f, k) => f.entity.teleport({ x: at.x - 8 + k * 4, y: at.y, z: at.z + 12.5 }));
    await wait(20);
  }
  say("Rosse", [...everyFighter()].filter(f => f.me?.t === "lancer").map(f => [f.me.n, f.mount?.isValid, Math.round(f.entity.location.x), Math.round(f.entity.location.y), Math.round(f.entity.location.z)]), dimension.getEntities({ type: "kingdomsatwar:warhorse" }).map(h => [h.getProperty("kingdomsatwar:cloth"), Math.round(h.location.x), Math.round(h.location.z)]));
  ok(riders.length === 4 && dimension.getEntities({ type: "kingdomsatwar:warhorse" }).length >= 4 && dimension.getEntities({ type: "kingdomsatwar:warhorse" }).every(h => h.getProperty("kingdomsatwar:cloth") === 12), `Lanzenreiter: ${riders.length}`);
  ok(alive(me), "");
  clearMen(me);
}, { seconds: 90 });
