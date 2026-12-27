// Krieg, wenn niemand dort ist: Wer reist, stirbt, sich abmeldet oder in eine Kampfwelt gezogen wird, lässt Land zurück, das entladen wird. Hier geschieht genau das, und danach muss alles
// genau einmal da sein: Söldner an der Tafel, der Gesandte am Hof, Soldaten samt Rössern, Rüstzeug, Kriegskasse. (Gefunden bei der Nachprüfung am 27.12.2026)
import { BlockPermutation, InputPermissionCategory, ItemStack, system, world } from "@minecraft/server";
import { startArena } from "../boss/core/index.js";
import { gameTime } from "../core/clock.js";
import { count, give, total as purse } from "../core/coins.js";
import { decides } from "../core/menu.js";
import { gearOf } from "../war/army/gear.js";
import { bodyOfMan, dismiss, raise } from "../war/army/men.js";
import { spawnMercenary } from "../war/army/mercenaries.js";
import { menOf } from "../war/army/roster.js";
import { HORSE, saddleUp } from "../war/army/steed.js";
import { total } from "../war/army/veterancy.js";
import { openSoldier, promote, rankUp } from "../war/army/windows.js";
import { asleep, bedDown } from "../war/camp/bed.js";
import { tentsNear } from "../war/camp/camp.js";
import { imprison } from "../war/realm/captives.js";
import { ensureEnvoy, sendEnvoy } from "../war/realm/envoy.js";
import { raids } from "../war/realm/raids.js";
import { greatRealms } from "../war/realm/realms.js";
import { prisoners } from "../war/realm/state.js";
import { engineOf, openEngine } from "../war/siege/engine.js";
import { setUp } from "../war/siege/kits.js";
import { launch } from "../war/siege/shots.js";
import { SIEGE } from "../war/siege/types.js";
import { stage } from "./lib/boss.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, storage } from "./lib/siedlung.js";
import { away } from "./lib/wieder.js";

const Y = 120, Z = 300, SOLDIERS = { families: ["kaw_soldier"] }, say = (...x) => console.warn(`[KAW] Fort: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z), wait = ticks => system.waitTicks(ticks);
const there = (dimension, at) => {
  try {
    return !!dimension.getBlock(at);
  } catch {
    return false;
  }
};
/** Wartet höchstens so viele Ticks darauf; gibt zurück, wie viele es waren (nichts: vergeblich). */
async function until(ticks, done) {
  for (let i = 0; i <= ticks; i += 2) {
    if (done()) return i;
    await wait(2);
  }
  return undefined;
}
/** Gibt das Land frei, bis es entladen ist – und verlangt es wieder. */
async function leave(ok, dimension, ground, name) {
  ground.drop();
  ok(await until(1600, () => !there(dimension, ground.at)) !== undefined, `${name}: Das Land wird nicht entladen`);
  await wait(40);
}
async function back(ok, dimension, ground, name) {
  ground.claim();
  ok(await until(1000, () => there(dimension, ground.at)) !== undefined, `${name}: Das Land kommt nicht wieder`);
}
const tough = me => {
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
};
const farewell = me => menOf(me.id).forEach(dismiss);
const button = (buttons, key) => buttons.findIndex(({ text }) => JSON.stringify(text).includes(key));

probe("Fort: Söldnertafel", async ({ ok, equal, dimension }) => {
  const ground = await stage(dimension, { x: 6400, y: Y, z: Z, size: 20 }), board = { x: 6400, y: Y, z: Z }, waiting = () => dimension.getEntities({ ...SOLDIERS, location: board, maxDistance: 40 });
  try {
    dimension.setBlockType(board, "kingdomsatwar:mercenary_board");
    await until(800, () => waiting().length >= 3);
    await wait(20);
    equal(waiting().length, 3, "am ersten Tag warten drei");
    const seen = [];
    for (const day of [1, 2]) {
      if (day === 1) for (let i = 0; i < 4; i++) spawnMercenary(dimension, board, { x: board.x - 3.5 + i * 2, y: Y, z: Z + 8.5 }, "swordsman", 0);      // so sah es in Welten bis 1.0.10 aus
      else waiting()[0]?.remove();                                         // einen hat jemand angeheuert: Am nächsten Tag kommt ein anderer
      await wait(5);
      await leave(ok, dimension, ground, "Tafel");
      world.setAbsoluteTime(world.getAbsoluteTime() + 24000);
      await back(ok, dimension, ground, "Tafel");
      await wait(20);
      await until(560, () => waiting().length === 3);                      // (die Tafel sieht alle neunzig bis hundertdreißig Ticks nach)
      await wait(20);
      seen.push(waiting().length);
    }
    equal(seen, [3, 3], "jeden Morgen kommt jemand zurück ins Dorf: Söldner an der Tafel");
  } finally {
    dimension.setBlockType(board, "minecraft:air");
    ground.clean();
  }
}, { seconds: 300 });

probe("Fort: der Gesandte", async ({ ok, equal, dimension }) => {
  const ground = await stage(dimension, { x: 6400, y: Y, z: Z + 500, size: 20 }), spot = { x: 6400, y: Y, z: Z + 500 }, realm = greatRealms()[0], place = { id: "probe:hof", dimension, entry: { r: realm.id, s: 3 }, spec: { people: [] }, anchor: () => spot };
  const court = () => dimension.getEntities({ type: "kingdomsatwar:realm_envoy", location: spot, maxDistance: 40 });
  // im Spiel wird alle hundert Ticks gefragt, irgendwann: hier in jedem Tick, dann ist der falsche sicher dabei
  let clock;
  const ask = on => (on ? (clock = system.runInterval(() => ensureEnvoy(place, realm), 1)) : system.clearRun(clock));
  try {
    sendEnvoy(place, realm);
    await wait(20);
    const seen = [];
    for (let i = 0; i < 2; i++) {
      await leave(ok, dimension, ground, "Hof");
      ask(true);
      await back(ok, dimension, ground, "Hof");
      await wait(150);
      ask(false);
      seen.push(court().length);
    }
    equal(seen, [1, 1], "wer zweimal an den Hof kommt, findet Gesandte");
    sendEnvoy(place, realm);                                               // (so sah es in Welten bis 1.0.10 aus)
    await wait(5);
    ensureEnvoy(place, realm);
    await wait(5);
    equal(court().length, 1, "ein überzähliger geht");
    court().forEach(one => one.remove());
    await wait(5);
    ask(true);
    await wait(400);
    equal(court().length, 1, "ist er wirklich fort, kommt ein neuer");
  } finally {
    ask(false);
    ground.clean();
  }
}, { seconds: 200 });

probe("Fort: Soldaten nach einem verlorenen Bosskampf", async ({ ok, equal, player, dimension, at }) => {
  if (!world.structureManager.get("kaw:arena/arcane_sphere_fire_0")) return say("übersprungen: Die Bühnen fehlen im Paket");
  const { me, act } = await player(), altar = await stage(dimension, { x: 6800, y: Y, z: Z, size: 24 }), home = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, spot = altar.at;
  try {
    tough(me);
    me.setSpawnPoint({ dimension, x: at.x, y: at.y, z: at.z });
    me.teleport(spot);
    const men = [0, 1, 2, 3].map(i => raise(me, "swordsman", dimension, { x: spot.x + 3 + i * 1.5, y: Y, z: spot.z + 3 }).me);
    await wait(30);
    altar.drop();                                                          // ab hier hält nur noch er das Land geladen
    const fight = await startArena({ world: "arcane_sphere", stage: "fire", dimension, focus: { x: 6800, y: Y, z: Z }, lair: { probe: "krieg_fort" }, players: [me] });
    if (!ok(fight, "kein Kampf")) return;
    await wait(170);                                                       // (alle fünf Sekunden merkt sich jeder, wo er steht)
    const where = men.map(one => bodyOfMan(one)?.entity.dimension.id.split(":")[1]);
    say("drüben", where, men.map(one => one.d));
    equal(where, men.map(() => "arcane_sphere"), "seine Leute kommen mit und haben dort ihren Verstand");
    me.kill();
    await wait(140);                                                       // (so lange sieht einer den Bildschirm „Du bist gestorben“ an)
    await act("respawn");
    await until(400, () => me.dimension.id === dimension.id);
    me.teleport(home, { dimension });
    const near = () => men.filter(one => {
      const f = bodyOfMan(one);
      return f && f.entity.dimension.id === dimension.id && flat(f.entity.location, me.location) < 40;
    }).length, took = await until(900, () => near() === men.length);
    say("wieder daheim nach", took ?? "über 900", "Ticks", near(), men.map(one => one.d));
    equal(near(), men.length, "der Herr ist gefallen und erwacht daheim: Seine Leute kommen nach");
    // und am Altar steht niemand zweimal
    await back(ok, dimension, altar, "Altar");
    await wait(200);
    equal(dimension.getEntities(SOLDIERS).length, men.length, "am Altar steht keiner ein zweites Mal");
  } finally {
    farewell(me);
    altar.claim();
    await until(1000, () => there(dimension, spot));
    altar.clean();
  }
}, { seconds: 240 });

probe("Fort: der Lanzenreiter und sein Ross", async ({ ok, equal, player, dimension, at }) => {
  const { me } = await player(), field = await stage(dimension, { x: 7200, y: Y, z: Z, size: 24 }), horses = () => dimension.getEntities({ type: HORSE }).length, folk = () => dimension.getEntities(SOLDIERS).length;
  try {
    tough(me);
    me.teleport(field.at);
    const rider = raise(me, "lancer", dimension, { x: 7204, y: Y, z: Z }).me, foot = raise(me, "swordsman", dimension, { x: 7196, y: Y, z: Z }).me, rides = () => !!bodyOfMan(rider)?.mount?.isValid;
    ok(await until(400, rides) !== undefined, "er bekommt kein Ross");
    equal([horses(), folk()], [1, 2], "vor der Reise (Rösser, Leute)");
    // und eines, dessen Reiter es nicht mehr gibt (entlassen, während sein Ross in entladenem Land stand)
    const left = saddleUp(dimension, { x: 7200.5, y: Y, z: Z + 12.5 }, { lord: me.id }), lost = () => dimension.getEntities({ type: HORSE }).find(horse => horse.id === left.id);
    left.setDynamicProperty("kaw:rider", "fort");
    field.drop();
    // der Herr fliegt davon (auf dem Drachen, mit Schwingen): Solange er in der Luft ist, holt er niemanden nach, und hinter ihm wird das Land entladen
    let gone = false;
    for (let i = 0; i < 400 && !gone; i++) {
      me.teleport({ x: at.x + 0.5, y: at.y + 40, z: at.z + 0.5 });
      await wait(4);
      gone = !there(dimension, field.at);
    }
    ok(gone, "das Land wird nicht entladen");
    await wait(20);
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    ok(await until(400, () => bodyOfMan(rider) && bodyOfMan(foot)) !== undefined, "sie kommen nicht nach");
    await until(200, rides);
    equal([rides(), horses(), folk()], [true, 1, 2], "er ist gelandet, seine Leute sind wieder bei ihm (im Sattel, Rösser, Leute)");
    await back(ok, dimension, field, "Feld");
    await wait(200);
    equal([rides(), horses(), folk()], [true, 2, 2], "jemand kommt dorthin zurück, wo sie standen (im Sattel, Rösser mit dem herrenlosen, Leute)");
    equal([!!lost(), lost()?.getDynamicProperty("kaw:rider")], [true, undefined], "das herrenlose Ross ist wieder ein Pferd wie andere");
    // gefangen: Sein Ross gehört nun dem Herrn, und wer freikommt, weiß nichts mehr davon
    const realm = greatRealms()[0], cell = prisoners(realm.id, me.id);
    imprison({ ...rider, st: "1", os: ["2"] }, realm);
    equal([cell.at(-1)?.name, cell.at(-1)?.st, cell.at(-1)?.os], [rider.name, undefined, undefined], "im Kerker");
    cell.pop();
  } finally {
    farewell(me);
    for (const horse of dimension.getEntities({ type: HORSE })) horse.remove();
    if (!there(dimension, field.at)) await back(ok, dimension, field, "Feld");
    field.clean();
  }
}, { seconds: 200 });

probe("Fort: der Herr meldet sich ab", async ({ ok, equal, player, dimension }) => {
  const { me } = await player(), field = await stage(dimension, { x: 7600, y: Y, z: Z, size: 24 }), horses = () => dimension.getEntities({ type: HORSE }).length, folk = () => dimension.getEntities(SOLDIERS).length;
  let lord = me;
  try {
    tough(me);
    me.teleport(field.at);
    const men = ["lancer", "swordsman", "archer"].map((type, i) => raise(me, type, dimension, { x: 7603 + 2 * i, y: Y, z: Z + 3 }).me);
    await until(400, () => bodyOfMan(men[0])?.mount?.isValid);
    // eben noch schoss jemand mit der Balliste: Der Bolzen steckt im Boden
    const bolts = () => dimension.getEntities({ type: "kingdomsatwar:siege_projectile" }).length;
    launch(dimension, { type: SIEGE.ballista, side: { lord: me.id }, by: me, engine: "0", pickup: false }, { x: 7590.5, y: Y + 3, z: Z - 9.5 }, { x: 1, y: -1, z: 0 });
    await wait(30);
    equal(bolts(), 1, "der Bolzen steckt");
    lord = await away(me, async () => {
      await leave(ok, dimension, field, "Feld");
      await back(ok, dimension, field, "Feld");
    });
    if (!ok(lord, "er kommt nicht wieder")) return;
    tough(lord);
    await wait(200);
    equal([men.filter(one => one.o === lord.id && bodyOfMan(one)).length, folk(), !!bodyOfMan(men[0])?.mount?.isValid, horses()], [3, 3, true, 1], "er kommt wieder (seine Leute, alle Leute, im Sattel, Rösser)");
    equal(bolts(), 0, "Bolzen, die nie mehr jemand wegräumt");
  } finally {
    farewell(lord);
    for (const horse of dimension.getEntities({ type: HORSE })) horse.remove();
    field.clean();
  }
}, { seconds: 200 });

probe("Fort: im Zelt", async ({ equal, player, dimension, at }) => {
  const { me: anna } = await player(), { me: bert } = await player({ at: { x: at.x + 8.5, y: at.y, z: at.z + 0.5 } }), sphere = "kingdomsatwar:arcane_sphere", moves = me => me.inputPermissions.isPermissionCategoryEnabled(InputPermissionCategory.Movement);
  // so steht es in einer Welt, die zuging, während ein Soldat darin schlief: zugedeckt
  for (const [i, z] of [0, 1].entries()) dimension.setBlockPermutation({ x: at.x + 5, y: at.y, z: at.z - z }, BlockPermutation.resolve("kingdomsatwar:tent", { "minecraft:cardinal_direction": "north", "minecraft:multi_block_part": i, "kaw:occupied": true }));
  const covered = () => [0, 1].filter(z => dimension.getBlock({ x: at.x + 5, y: at.y, z: at.z - z })?.permutation.getState("kaw:occupied")).length;
  await until(200, () => tentsNear(dimension, anna.location).length);
  await until(200, () => !covered());
  equal([tentsNear(dimension, anna.location).length, covered()], [1, 0], "ein leeres Zelt ist nicht zugedeckt (Zelte, zugedeckte Teile)");
  const [tent] = tentsNear(dimension, anna.location);
  try {
    world.setTimeOfDay(15000);
    tough(anna);
    bedDown(anna, tent);
    await wait(4);
    bedDown(bert, tent);
    await wait(4);
    equal([asleep(anna), asleep(bert)], [true, false], "zwei in einem Zelt");
    // nebenan weckt jemand einen Boss, und alle ringsum werden in seine Kampfwelt gezogen
    anna.teleport({ x: 0.5, y: 160, z: 0.5 }, { dimension: world.getDimension(sphere) });
    await wait(40);
    equal([asleep(anna), moves(anna), anna.dimension.id, flat(anna.location, { x: 0.5, z: 0.5 }) < 3], [false, true, sphere, true], "aus dem Schlaf in eine Kampfwelt gezogen (schläft, darf sich rühren, Welt, steht dort noch)");
  } finally {
    world.setTimeOfDay(6000);
    anna.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, { dimension });
    await wait(20);
  }
}, { seconds: 60 });

probe("Fort: der Bolzen der Balliste", async ({ ok, equal, player, dimension, at }) => {
  // In der Java-Mod bleibt er stecken, und wer ihn verschossen hat, hebt ihn wieder auf. Hier war er mit dem Einschlag fort
  const { me } = await player(), bolts = () => dimension.getEntities({ type: "kingdomsatwar:siege_projectile", location: at, maxDistance: 40 }), mine = () => count(me, "kingdomsatwar:ballista_bolt");
  launch(dimension, { type: SIEGE.ballista, side: { lord: me.id }, by: me, engine: "0", pickup: true }, { x: at.x + 5.5, y: at.y + 4, z: at.z + 0.5 }, { x: 1, y: -1, z: 0 });
  await wait(40);
  const [bolt] = bolts();
  if (!ok(bolt, "er steckt nicht im Boden")) return;
  const p = bolt.location;
  me.teleport({ x: p.x, y: at.y, z: p.z });
  await until(60, mine);
  equal([mine(), bolts().length], [1, 0], "aufgehoben (im Gepäck, noch im Boden)");
}, { seconds: 30 });

probe("Fort: das Fenster ist noch offen", async ({ equal, player, dimension, at }) => {
  const { me } = await player(), bag = me.getComponent("minecraft:inventory").container, sword = "minecraft:diamond_sword", stone = "kingdomsatwar:siege_stone";
  const lying = () => dimension.getEntities({ type: "minecraft:item", location: at, maxDistance: 40 }), swords = () => count(me, sword) + lying().filter(e => e.getComponent("minecraft:item")?.itemStack.typeId === sword).length;
  const tidy = () => {
    bag.clearAll();
    lying().forEach(e => e.remove());
    farewell(me);
  };
  /** Er überlegt noch, da geschieht `meanwhile`; dann erst drückt er auf diesen Knopf. */
  const ponder = (key, meanwhile) => {
    let done = false;
    decides(me, async ({ buttons }) => {
      if (!done) {
        done = true;
        meanwhile();
        await wait(10);
      }
      return buttons ? button(buttons, key) : true;
    });
  };
  const open = async (name, fn) => {
    try {
      await fn();
    } catch (error) {
      say(name, String(error));
    }
    await wait(10);
  };
  for (const [name, key] of [["Ausrüstung zurück", "kaw.war.order.gear"], ["Entlassen", "kaw.war.order.dismiss"]]) {
    const f = raise(me, "swordsman", dimension, { x: at.x + 3, y: at.y, z: at.z + 3 });
    f.me.w = gearOf(new ItemStack(sword));
    await wait(10);
    ponder(key, () => f.entity.kill());
    await open(name, () => openSoldier(me, f));
    equal(swords(), 1, `${name}: Der Mann fiel, während das Fenster offen war – Schwerter`);
    tidy();
  }
  // ausbilden, wer inzwischen gefallen ist: Es kostet nichts
  const recruit = raise(me, "swordsman", dimension, { x: at.x + 3, y: at.y, z: at.z + 3 }), purchase = () => [purse(me), count(me, "minecraft:iron_ingot"), count(me, "kingdomsatwar:steel_ingot")];
  recruit.me.x = total(3);
  give(me, 900);
  bag.addItem(new ItemStack("minecraft:iron_ingot", 16));
  bag.addItem(new ItemStack("kingdomsatwar:steel_ingot", 8));
  await wait(10);
  recruit.entity.kill();
  await wait(10);
  const before = purchase();
  await open("Rang", () => rankUp(me, recruit));
  await open("Ritter", () => promote(me, recruit, "knight"));
  equal(purchase(), before, "für einen Gefallenen bezahlt (Bronze, Eisen, Stahl)");
  tidy();
  // das Gerät zerbrach, während jemand davorstand und laden wollte
  const engine = setUp(dimension, { x: at.x + 6.5, y: at.y, z: at.z + 6.5 }, SIEGE.catapult, { owner: me.id });
  bag.addItem(new ItemStack(stone, 10));
  await wait(10);
  const g = engineOf(engine);
  ponder("kaw.war.siege.load", () => engine.remove());
  await open("Laden", () => openEngine(me, g));
  equal(count(me, stone), 10, "das Katapult ist fort, die Steinkugeln bleiben");
  tidy();
}, { seconds: 60 });

probe("Fort: Kriegskasse", async ({ ok, equal, player, dimension, at }) => {
  const { me } = await player(), banner = { x: at.x + 6, y: at.y, z: at.z + 6 }, town = newTown(me, dimension, banner), far = { x: 8000, y: Y, z: Z };
  const box = storage(town, dimension, { x: banner.x, y: at.y, z: banner.z + 2 }, []).getComponent("minecraft:inventory").container;
  // im Lager ist noch ein einziger Platz frei: Das Silber passt hinein, der Rest fällt ans Banner
  for (let i = 0; i < box.size - 1; i++) box.setItem(i, new ItemStack("minecraft:dirt", 64));
  const silver = () => Array.from({ length: box.size }, (_, i) => box.getItem(i)).reduce((sum, stack) => sum + (stack?.typeId === "kingdomsatwar:silver_coin" ? stack.amount : 0), 0);
  let ground;
  try {
    // der letzte Krieger fiel weit draußen, als am Banner schon niemand mehr war
    raids().push({ id: "raid9900", realm: greatRealms()[0].id, player: me.id, town: town.id, name: town.name, dim: dimension.id, banner: [far.x, far.y, far.z], muster: [far.x, far.y, far.z], started: gameTime(), number: 1, total: 1, dead: 1, waiting: [], quiet: 0 });
    await wait(130);
    ok(silver() <= 4, `ein Sieg, das Banner ist nicht geladen: ${silver()} Silber im Lager statt höchstens 4`);
    ground = await stage(dimension, { ...far, size: 16 });
    await wait(60);
    const goods = dimension.getEntities({ type: "minecraft:item", location: ground.at, maxDistance: 20 }).map(e => e.getComponent("minecraft:item")?.itemStack).reduce((all, stack) => ({ ...all, [stack.typeId]: (all[stack.typeId] ?? 0) + stack.amount }), {});
    equal([silver(), goods["minecraft:iron_ingot"], goods["minecraft:arrow"], raids().length], [4, 3, 12, 0], "jemand ist wieder am Banner: genau eine Kriegskasse (Silber, Eisen, Pfeile, offene Züge)");
  } finally {
    raids().splice(0);
    endTown(town);
    ground?.clean();
  }
}, { seconds: 120 });
