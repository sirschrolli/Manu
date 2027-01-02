// Zwei Leute an demselben Ding der Siedlung, und einer hat noch ein Fenster davor offen: Der Marktstand und der Kartentisch werden abgebaut, während ihr Besitzer in die Kasse greift, Ware
// zurücknimmt oder nachlegt; zwei Regenten lassen dasselbe Haus ausbessern und abreißen; zwei heuern denselben Söldner an; zwei betreten ein Dorf, dem der Priester fehlt. Nichts davon darf
// doppelt geschehen, und keine Münze und kein Korn darf dabei mehr oder weniger werden.
import { ItemStack } from "@minecraft/server";
import { emit } from "../core/bus.js";
import { COINS, count, give, total } from "../core/coins.js";
import { decides } from "../core/menu.js";
import { bodyOf } from "../core/mind.js";
import { openTable, tableAt } from "../town/maptable.js";
import { planOf, spot as spotOf } from "../town/plans.js";
import { openShop } from "../town/shop.js";
import { cancelSite, groundAt, placeSite } from "../town/sites.js";
import { openStall, stallAt } from "../town/stall.js";
import { TRAVELER, setup } from "../town/travelers.js";
import { raw } from "../core/text.js";
import { demolish, repair } from "../town/upkeep.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise } from "./lib/siedlung.js";

const K = "kingdomsatwar:", WHEAT = "minecraft:wheat", PRIEST = `${K}priest`;
const lying = (dimension, at, id) => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 24 }).map(e => e.getComponent("minecraft:item").itemStack).filter(s => s.typeId === id).reduce((n, s) => n + s.amount, 0);

probe("siedlung_zwei", async ({ ok, equal, player, dimension, at, wait }) => {
  const a = await player({ name: "Anna", at: { x: at.x + 0.5, y: at.y, z: at.z + 2.5 } }), b = await player({ name: "Bert", mode: "Creative", at: { x: at.x + 2.5, y: at.y, z: at.z + 1.5 } });
  const anna = a.me, bert = b.me, bag = anna.getComponent("minecraft:inventory").container, spot = { x: at.x, y: at.y, z: at.z }, key = `${dimension.id}|${at.x},${at.y},${at.z}`;
  const sweep = () => dimension.runCommand("kill @e[type=item]"), coins = () => total(anna) + total(bert) + COINS.reduce((sum, coin) => sum + lying(dimension, at, coin.item) * coin.value, 0);
  const wheat = () => count(anna, WHEAT) + count(bert, WHEAT) + lying(dimension, at, WHEAT);
  /** Bert zerschlägt es, während Annas Fenster offen steht. */
  const smash = async () => {
    await b.act("breakBlock", spot, "Up");
    await wait(4);
    if (!dimension.getBlock(spot).isAir) dimension.runCommand(`setblock ${spot.x} ${spot.y} ${spot.z} air destroy`);
    await wait(24);
  };
  /** Anna antwortet der Reihe nach; vor der letzten Antwort ist der Stand schon fort. */
  const late = list => {
    const left = [...list];
    decides(anna, () => {
      const want = left.shift();
      return left.length || want === undefined ? want : smash().then(() => want);
    });
  };
  const places = {
    Marktstand: { open: () => openStall(anna, key), load: "kaw.town.stall.add", async set() {
      bag.setItem(8, new ItemStack(`${K}market_stall`));
      anna.selectedSlotIndex = 8;
      await a.act("useOnBlock", 8, { x: at.x, y: at.y - 1, z: at.z }, "Up");
      await wait(5);
      return stallAt(dimension, spot, anna);
    } },
    Kartentisch: { open: () => openTable(anna, key), load: "kaw.town.table.load", async set() {
      dimension.setBlockType(spot, `${K}map_table`);
      return Object.assign(tableAt(dimension, spot, anna), { scouted: true });
    } },
  };
  for (const [name, { open, load, set }] of Object.entries(places)) {
    for (const [what, list] of [["in die Kasse greift", ["kaw.town.stall.cash"]], ["Ware zurücknimmt", ["wheat"]], ["nachlegt", [load, "wheat", [64]]]]) {
      anna.runCommand("clear @s"), bert.runCommand("clear @s"), sweep();
      const own = await set();
      if (!ok(own.o === anna.id, `${name}: gehört ${own.on}`)) return;
      Object.assign(own, { till: 100, next: 1e6 });
      own.g.push({ id: WHEAT, n: 40 });
      bag.setItem(0, new ItemStack(WHEAT, 64));
      late(list);
      await open();
      await wait(10);
      ok(dimension.getBlock(spot).isAir, `${name}: steht noch`);
      equal([coins(), wheat()], [100, 104], `${name} abgebaut, während sie ${what} (Münzen, Weizen in der ganzen Gegend)`);
      if (!dimension.getBlock(spot).isAir) dimension.runCommand(`fill ${at.x} ${at.y} ${at.z} ${at.x} ${at.y + 1} ${at.z} air`), await wait(25);
    }
  }
  anna.runCommand("clear @s"), bert.runCommand("clear @s"), sweep();

  // Zwei Regenten vor demselben Haus (der Boden der Probe reicht nicht ganz unter das Feld)
  const floor = (x0, z0, x1, z1, id) => dimension.runCommand(`fill ${at.x + x0} ${at.y - 1} ${at.z + z0} ${at.x + x1} ${at.y - 1} ${at.z + z1} ${id}`);
  floor(-26, -4, -17, 26, "stone"), floor(-16, 17, 6, 26, "stone");
  const town = newTown(anna, dimension, { x: at.x + 6, y: at.y, z: at.z });
  town.rulers.push({ id: bert.id, name: bert.name });
  // (dem gekrönten Herrn baut man umsonst: Gibt sein Mitregent den Bau auf, bekommt er nichts, was nie bezahlt wurde)
  town.crowned = true;
  const laid = placeSite(anna, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 9] });
  // (geht es nicht, steht im Protokoll, wie hoch der Boden wo liegt: Eine Probe davor hat etwas stehen lassen)
  if (laid !== "placed") for (let z = 0; z <= 27; z++) console.warn(`[KAW] BODEN ${z}: ${Array.from({ length: 28 }, (_, x) => (groundAt(dimension, at.x - 24 + x, at.z + z)?.y ?? NaN) - at.y).join(" ")}`);
  equal(laid, "placed", "Die Gekrönte lässt ein Feld anlegen");
  if (town.sites[0]) cancelSite(bert, town, town.sites[0]);
  equal([coins(), town.sites.length], [0, 0], "Ihr Mitregent gibt es auf (Münzen, Baustellen)");
  town.crowned = false;
  const field = await raise(town, { type: "field", d: 0, r: 0, at: [at.x - 9, at.y, at.z + 9] }, wait), plan = field && planOf(field);
  if (!ok(field, "Das Feld steht nicht")) return;
  for (let i = 0, n = 0; i < plan.n && n < 6; i++) {
    if (plan.piece(i).air || plan.piece(i).plant || plan.y[i] < 0) continue;
    dimension.getBlock(spotOf(field, [plan.x[i], plan.y[i], plan.z[i]])).setType("minecraft:air");
    n++;
  }
  await wait(5);
  const kinds = () => town.sites.map(site => site.kind), said = await Promise.all([repair(anna, town, field), repair(bert, town, field)]);
  equal([kinds(), said.sort()], [["repair"], ["busy", "repair"]], "Beide lassen dasselbe Feld ausbessern");
  town.sites.length = 0;
  const wish = repair(anna, town, field), order = demolish(bert, town, field), result = await wish;
  equal([kinds(), order, town.buildings.length], [["demolish"], "demolish", 0], `Einer lässt es ausbessern, der andere abreißen (Antwort: ${result})`);
  endTown(town);

  // Zwei heuern im selben Augenblick denselben Söldner an: Einer bekommt ihn, der andere behält sein Geld
  const man = dimension.spawnEntity(TRAVELER, { x: at.x + 1.5, y: at.y, z: at.z + 3.5 }, { initialPersistence: true });
  setup(man, { kind: "mercenary" });
  await wait(5);
  bert.runCommand("gamemode survival @s");
  await wait(2);
  for (const me of [anna, bert]) {
    give(me, 162);
    // (wer ihn nicht mehr bekommt, dem bietet er sich auch nicht mehr an)
    let asked = false;
    decides(me, ({ buttons }) => {
      const at = asked ? -1 : buttons.findIndex(({ text }) => JSON.stringify(raw(text)).includes("hire.offer"));
      asked = true;
      return at < 0 ? undefined : at;
    });
  }
  await Promise.all([openShop(anna, man), openShop(bert, man)]);
  await wait(5);
  const lord = bodyOf(man)?.trip.lord, money = [anna, bert].map(me => [me.id === lord, total(me) < 162]);
  ok(money.filter(([his]) => his).length === 1 && money.every(([his, paid]) => his === paid), `Söldner (Herr, bezahlt): ${JSON.stringify(money)}`);
  man.remove();

  // Zwei betreten im selben Augenblick ein Dorf, dem der Priester fehlt
  const x = at.x + 4.5, y = at.y, z = at.z - 6.5, site = { id: "overworld/probe", kind: "village_timber", entry: { s: 3 }, data: {}, turn: 0, dimension, save() {}, people: () => [{ id: PRIEST, x, y, z, details: {} }] };
  const priests = () => dimension.getEntities({ type: PRIEST, location: { x, y, z }, maxDistance: 48 });
  for (const one of priests()) one.remove();
  for (const me of [anna, bert]) emit("place_entered", { player: me, id: "probe", first: false, place: site });
  await wait(175);
  equal(priests().length, 1, "Priester im Dorf");
  for (const one of priests()) one.remove();
  floor(-26, -4, -17, 26, "air"), floor(-16, 17, 6, 26, "air");
}, { seconds: 90 });
