// Probe: Karten mit Ziel, Ausgrabungen, der Archäologe.
import { BlockVolume, ItemStack, world } from "@minecraft/server";
import { emit, on } from "../core/bus.js";
import { count, give, total } from "../core/coins.js";
import { shop } from "../core/trade.js";
import { legendsOf } from "../craft/campfire.js";
import { TITLES } from "../data/town_goods.js";
import { tabletsOf } from "../finds/digs.js";
import { chart, goal, isMap, KINDS, mapTo } from "../finds/maps.js";
import { answers, probe } from "./lib/probe.js";

const MOD = "kingdomsatwar:";

probe("maps", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  ok(Object.values(KINDS).every(k => new ItemStack(MOD + k.item).maxAmount === 1), "jede Karte gibt es");
  // zu einem festen Ort: Punkt auf der Ortungsleiste, solange man sie hält
  const legend = mapTo("legend", { x: at.x + 300, y: 64, z: at.z - 300, dimension }, { label: { text: "Sagenkarte: Probe" } });
  equal([goal(legend).x, goal(legend).z, goal(legend).d], [at.x + 300, at.z - 300, "minecraft:overworld"], "Ziel gemerkt");
  equal(legend.getLore().length, 1, "der genaue Name steht daran");
  // (der Wegweiser der Geschichte setzt seinen Punkt, wann er will: Hier zählt nur, was dorthin zeigt, wohin die Karte führt)
  const points = () => me.locatorBar.getAllWaypoints().map(point => point.getDimensionLocation()).filter(({ x, z }) => Math.hypot(x - at.x - 300, z - at.z + 300) < 3).length;
  equal(points(), 0, "ohne Karte kein Punkt");
  bag.setItem(0, legend);
  await wait(25);
  equal(points(), 1, "roter Punkt, solange man sie hält");
  // aufschlagen
  let opened;
  on("map_read", ({ player: who, kind }) => void (opened = [who.id === me.id, kind]));
  answers(me, [0]);
  await act("use", 0);
  await wait(10);
  equal(opened, [true, "legend"], "Antippen schlägt sie auf");
  bag.setItem(0);
  await wait(25);
  equal(points(), 0, "weggelegt: der Punkt verschwindet");
  // zwei Karten zu Ausgrabungen führen zu zwei verschiedenen; dorthin, wo man steht, keine
  const one = await chart("dig_site", { from: me.location }), two = await chart("dig_site", { from: me.location });
  if (ok(one && two, "Karten zu Ausgrabungen")) {
    const a = goal(one), b = goal(two), far = Math.round(Math.hypot(a.x - me.location.x, a.z - me.location.z));
    ok(a.id && a.id !== b.id, "jede führt zu einer anderen");
    ok(far > 48, `nicht zur eigenen (${far} Blöcke)`);
    console.warn(`[KAW] Ausgrabung in ${far} Blöcken, die zweite in ${Math.round(Math.hypot(b.x - me.location.x, b.z - me.location.z))}`);
  }
  for (const kind of ["village", "mage_tower", "nest", "realm", "seal_circle", "dungeon", "pirate_treasure", "tide_shrine"]) {
    const map = await chart(kind, { from: me.location });
    const to = map && goal(map);
    ok(to, `Karte: ${kind}`);
    if (to) console.warn(`[KAW] Karte ${kind}: ${to.id ?? "-"} ${to.x} ${to.z} ${JSON.stringify(to.label ?? "")}`);
  }
  // am Lagerfeuer gehört: Der Wanderer zeichnet den Ort auf
  legendsOf(me).push({ site: "gruft", x: 500, z: 700, found: false });
  emit("saga_heard", { player: me, site: "gruft", count: 1 });
  const saga = Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).find(s => s?.typeId === `${MOD}legend_map`);
  equal(saga && [goal(saga).x, goal(saga).z], [500, 700], "Sagenkarte vom Wanderer");
  // eine Karte aus der Truhe sucht sich ihr Ziel, sobald man sie in die Hand nimmt
  bag.setItem(0, new ItemStack(`${MOD}pirate_treasure_map`));
  for (let i = 0; i < 20 && !goal(bag.getItem(0)); i++) await wait(10);
  ok(isMap(bag.getItem(0).typeId) && goal(bag.getItem(0)), "eine leere Karte findet ihr Ziel in der Hand");
}, { seconds: 90 });

probe("digs", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  me.selectedSlotIndex = 0;
  // Fundstellen: die Kachel setzen, pinseln, bis etwas herausfällt
  const corner = { x: at.x - 16, y: at.y, z: at.z - 16 };
  world.structureManager.place("kaw:site/dig_site/0_0", dimension, corner);
  await wait(10);
  const spots = [...dimension.getBlocks(new BlockVolume(corner, { x: corner.x + 31, y: corner.y + 20, z: corner.z + 31 }), { includeTypes: ["minecraft:suspicious_gravel", "minecraft:suspicious_sand"] }, true).getBlockLocationIterator()];
  equal(spots.length, 12, "zwölf Fundstellen");
  const finds = [];
  for (const spot of spots.slice(0, 6)) {
    // freistellen und davor hinstellen
    for (const [x, y, z] of [[0, 1, 0], [0, 2, 0], [1, 1, 0], [1, 2, 0], [1, 0, 0], [2, 0, 0], [2, 1, 0], [2, 2, 0], [1, 3, 0], [2, 3, 0]]) dimension.getBlock({ x: spot.x + x, y: spot.y + y, z: spot.z + z })?.setType("minecraft:air");
    dimension.getBlock({ x: spot.x + 2, y: spot.y - 1, z: spot.z })?.setType("minecraft:stone");
    dimension.getBlock({ x: spot.x + 1, y: spot.y - 1, z: spot.z })?.setType("minecraft:stone");
    bag.clearAll();
    bag.setItem(0, new ItemStack("minecraft:brush"));
    me.teleport({ x: spot.x + 2.3, y: spot.y, z: spot.z + 0.5 });
    await act("lookAt", { x: spot.x + 0.9, y: spot.y + 0.5, z: spot.z + 0.5 });
    await wait(5);
    // (ein simulierter Spieler pinselt nur, wenn er immer wieder ansetzt)
    let strokes = 0;
    for (; strokes < 40 && dimension.getBlock(spot).typeId.startsWith("minecraft:suspicious"); strokes++) {
      await act("useOnBlock", 0, spot, "East");
      await wait(3);
    }
    await act("stopUse");
    await wait(4);
    const got = dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 6 }).map(e => e.getComponent("minecraft:item").itemStack.typeId);
    for (let i = 1; i < bag.size; i++) if (bag.getItem(i)) got.push(bag.getItem(i).typeId);
    finds.push([dimension.getBlock(spot).typeId, strokes, ...got].join(" "));
    dimension.getEntities({ type: "minecraft:item", location: spot, maxDistance: 6 }).forEach(e => e.remove());
  }
  console.warn(`[KAW] gepinselt: ${finds.join(" | ")}`);
  ok(finds.every(f => f.split(" ").length > 2), "jede Fundstelle gibt etwas her");
}, { seconds: 90 });

probe("archaeologist", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me, act } = await player();
  const bag = me.getComponent("minecraft:inventory").container;
  const seen = new Set();
  for (let i = 0; i < 12; i++) {
    const one = dimension.spawnEntity(`${MOD}archaeologist`, { x: at.x + 6.5, y: at.y, z: at.z + 0.5 });
    seen.add(one.getProperty("kingdomsatwar:look"));
    one.remove();
  }
  ok(seen.size > 1, `verschiedene Gesichter (${[...seen]})`);
  const trader = dimension.spawnEntity(`${MOD}archaeologist`, { x: at.x + 2.5, y: at.y, z: at.z + 0.5 });
  await wait(10);
  const titles = TITLES.archaeologist[trader.getProperty("kingdomsatwar:look") === 2 ? 1 : 0].map(title => `§6${title.split("%")[0]}`);
  ok(titles.some(title => trader.nameTag.startsWith(title) && trader.nameTag.length > title.length + 2), `Titel und Name: ${trader.nameTag}`);
  // Bis 1.0.4 stand über ihm nur der Vorname: Er behält ihn und bekommt seinen Titel
  trader.setDynamicProperty("kaw:name", undefined);
  trader.nameTag = "§6Balthasar";
  await wait(50);
  ok(titles.some(title => trader.nameTag === `${title}Balthasar`), `einer von früher heißt jetzt „${trader.nameTag}“`);
  // verkaufen: Münzen und zwei verschiedene Tafeln, mit dem Schieber
  bag.clearAll();
  bag.setItem(3, new ItemStack(`${MOD}ancient_coin`, 5));
  bag.setItem(4, new ItemStack(`${MOD}clay_tablet_2`));
  bag.setItem(5, new ItemStack(`${MOD}clay_tablet_5`));
  const before = shop(trader).left;
  answers(me, ["ancient_coin", [5], "clay_tablet", [2], "kaw.trade.bye"]);
  await act("lookAtEntity", trader.id);
  await act("interactEntity", trader.id);
  await wait(30);
  equal(total(me), 5 * 4 + 2 * 13, "fünf Münzen zu vier Bronze, zwei Tafeln zu dreizehn (Härte)");
  equal([count(me, `${MOD}ancient_coin`), count(me, `${MOD}clay_tablet_2`), count(me, `${MOD}clay_tablet_5`)], [0, 0, 0], "die Ware ist fort");
  equal(before - shop(trader).left, 7, "sieben Handel zählen zur Grenze");
  // kaufen: ein Pinsel, und die Karte, die erst beim Handel entsteht
  give(me, 400, "Probe");
  const purse = total(me);
  answers(me, ["item.brush", [1], "map.dig_site", "kaw.trade.bye"]);
  await act("interactEntity", trader.id);
  await wait(60);
  // (weit und breit das nächste zu suchen, dauert auf einem schwachen Server ein paar Sekunden)
  let took = 3;
  for (; took < 12 && !count(me, `${MOD}map_dig_site`); took++) await wait(20);
  console.warn(`[KAW] MESS Karte beim Archäologen nach ${took} s`);
  equal(count(me, "minecraft:brush"), 1, "ein Pinsel");
  equal(count(me, `${MOD}map_dig_site`), 1, "eine Karte zu einer anderen Grabung");
  equal(purse - total(me), 27 + 243, "bezahlt: Pinsel 27, Karte 243 (Härte, Karten doppelt)");
  // zu weit geschoben: zurück am Tisch
  trader.teleport({ x: at.x + 14, y: at.y, z: at.z + 0.5 });
  const astray = () => Math.abs(trader.location.x - at.x - 2.5) > 5;
  for (let i = 0; i < 12 && astray(); i++) await wait(10);        // (ein Stück geht er auch selbst)
  ok(!astray(), `wieder am Tisch (${trader.location.x.toFixed(1)})`);
  trader.applyDamage(50);
  await wait(3);
  ok(trader.isValid && trader.getComponent("minecraft:health").currentValue === 20, "niemand kann ihm etwas tun");
  // Tontafeln lesen
  bag.clearAll();
  bag.setItem(0, new ItemStack(`${MOD}clay_tablet_4`));
  me.selectedSlotIndex = 0;
  await wait(4);
  answers(me, [0]);
  await act("use", 0);
  await wait(8);
  equal(tabletsOf(me), [4], "gelesen und gemerkt");
}, { seconds: 90 });
