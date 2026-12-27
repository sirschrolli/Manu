// Der Server hält an – auf einem Realm geschieht das jedes Mal, wenn der Letzte geht: Danach steht alles genau einmal da, Gefolge und Posten, das Ross unter seinem Reiter, der Schütze am
// Katapult, die Söldner an der Tafel (am nächsten Morgen), das Turnier und ein Heerhaufen vor der Siedlung. (hält den Server einmal an: „NEUSTART“; allein laufen lassen)
import { BlockPermutation, world } from "@minecraft/server";
import { count, give } from "../../core/coins.js";
import { shelves } from "../../core/store.js";
import { bodyOfMan, raise } from "../../war/army/men.js";
import { mercenariesAt } from "../../war/army/mercenaries.js";
import { menOf } from "../../war/army/roster.js";
import { HORSE } from "../../war/army/steed.js";
import { HOLD, PATROL } from "../../war/army/types.js";
import { allTowns } from "../../war/links.js";
import { march, raids } from "../../war/realm/raids.js";
import { greatRealms } from "../../war/realm/realms.js";
import { makeEnemy } from "../../war/realm/state.js";
import { warriorsOf } from "../../war/realm/warriors.js";
import { man, soldiersOn } from "../../war/siege/crew.js";
import { engineOf } from "../../war/siege/engine.js";
import { setUp } from "../../war/siege/kits.js";
import { SIEGE } from "../../war/siege/types.js";
import { forgetDay } from "../../war/tourney/ranking.js";
import { enlist, running } from "../../war/tourney/tournament.js";
import { stage } from "../lib/boss.js";
import { probe } from "../lib/probe.js";
import { newTown, storage } from "../lib/siedlung.js";
import { rename } from "../lib/wieder.js";

const NOTE = "kaw_probe:krieg", Y = 120, Z = -2600, CAMP = 12400, FRONT = 13200, KNIGHT = "kingdomsatwar:tourney_knight";
const say = (...x) => console.warn(`[KAW] Krieg nach dem Neustart: ${x.map(v => (typeof v === "string" ? v : JSON.stringify(v))).join(" ")}`);
const board = { x: CAMP + 4, y: Y, z: Z }, tavern = { x: CAMP + 22, y: Y, z: Z + 22 }, chest = { x: FRONT + 2, y: Y, z: Z }, post = { x: CAMP - 22, y: Y, z: Z };

probe("krieg_neustart", async ({ ok, equal, player, dimension, wait }) => {
  const saved = JSON.parse(world.getDynamicProperty(NOTE) ?? "null"), { me } = await player({ name: "Anna" }), realm = greatRealms()[1];
  me.addEffect("resistance", 20000, { amplifier: 255, showParticles: false });
  me.addEffect("slow_falling", 20000, { amplifier: 1, showParticles: false });
  const of = (what, all = dimension.getEntities()) => all.filter(e => e.isValid && (e.typeId === what || e.matches({ families: [what] }))).length, engine = () => dimension.getEntities({ type: "kingdomsatwar:catapult" })[0];
  const men = () => menOf(me.id), one = type => men().find(m => m.t === type), body = type => one(type) && bodyOfMan(one(type));
  /** Alles, was es genau einmal geben soll. */
  const camp = () => ({
    Leute: men().length, Körper: men().filter(bodyOfMan).length, Soldaten: of("kaw_soldier"), Rösser: of(HORSE), Ritter: of(KNIGHT), imSattel: !!body("lancer")?.mount?.isValid,
    Posten: !!body("archer") && Math.hypot(body("archer").entity.location.x - post.x - 0.5, body("archer").entity.location.z - post.z - 0.5) < 3, amKatapult: engine() && engineOf(engine()) ? soldiersOn(engineOf(engine())).length : -1,
    Söldner: mercenariesAt(dimension, tavern).length,
  });
  const until = async (ticks, done) => {
    for (let i = 0; i < ticks && !done(); i += 5) await wait(5);
    return !!done();
  };
  const seat = { x: CAMP + 2.5, y: Y, z: Z - 13.5 };
  if (!saved) {
    const places = [await stage(dimension, { x: CAMP, y: Y, z: Z, size: 40 }), await stage(dimension, { x: FRONT, y: Y, z: Z, size: 56 })];
    me.teleport(seat);
    const tilt = BlockPermutation.resolve("kingdomsatwar:tilt", { "kaw:axis": "z" });
    for (let i = 0; i < 20; i++) dimension.setBlockPermutation({ x: CAMP, y: Y, z: Z - 10 + i }, tilt);
    dimension.setBlockType(board, "kingdomsatwar:tourney_board");
    dimension.setBlockType(tavern, "kingdomsatwar:mercenary_board");
    for (const type of ["lancer", "swordsman"]) raise(me, type, dimension, { x: CAMP + 6, y: Y, z: Z - 14 });
    raise(me, "archer", dimension, post, { more: { m: HOLD, ca: false, p: [post.x, post.y, post.z] } });
    raise(me, "crossbowman", dimension, { x: post.x, y: Y, z: Z + 18 }, { more: { m: PATROL, ca: false, p: [post.x, Y, Z + 18] } });
    raise(me, "engineer", dimension, { x: CAMP + 20, y: Y, z: Z + 3 });
    const catapult = setUp(dimension, { x: CAMP + 22.5, y: Y, z: Z + 0.5 }, SIEGE.catapult, { owner: me.id });
    await wait(20);
    man(me, engineOf(catapult));
    await until(600, () => camp().amKatapult === 1 && camp().imSattel && camp().Söldner === 3);
    give(me, 60);
    forgetDay(me);
    ok(enlist(dimension, board, me).good, "kein Turnier");
    await until(400, () => running(dimension, board)?.phase === "ready");
    const town = newTown(me, dimension, { x: FRONT, y: Y, z: Z });
    storage(town, dimension, chest, [["bread", 10]]);
    makeEnemy(realm.id, me.id);
    ok(march(realm, me, town, { roles: ["footman", "footman", "footman"] }), "kein Heerhaufen");
    await wait(40);
    equal([camp(), warriorsOf(realm.id).length, raids().length], [{ Leute: 5, Körper: 5, Soldaten: 8, Rösser: 2, Ritter: 1, imSattel: true, Posten: true, amKatapult: 1, Söldner: 3 }, 3, 1], "vor dem Neustart");
    world.setDynamicProperty(NOTE, JSON.stringify({ id: me.id, town: town.id }));
    places.forEach(place => place.drop());
    await wait(40);
    console.warn("[KAW] NEUSTART");
    await wait(2000);
    return;
  }

  world.setDynamicProperty(NOTE, undefined);
  // Ein echter Spieler behält seine Kennung, ein Probenspieler bekommt eine neue: überall, wo die alte steht
  const change = value => rename(value, saved.id, me.id), open = new Set();
  for (const own of shelves.books) {
    if (!own.loaded) continue;
    open.add(own.key);
    change(own.value);
    own.touch();
  }
  const raw = holder => holder.getDynamicPropertyIds().forEach(key => {
    const value = holder.getDynamicProperty(key);
    if (typeof value === "string" && value.includes(saved.id) && !(holder === world && open.has(key.split("#")[0]))) holder.setDynamicProperty(key, change(value));
  });
  raw(world);
  const hold = (x, size) => dimension.runCommand(`tickingarea add ${x - size} 0 ${Z - size} ${x + size} 0 ${Z + size} kaw_probe_${x} true`), there = x => {
    try {
      return !!dimension.getBlock({ x, y: Y, z: Z });
    } catch {
      return false;
    }
  };
  say("Leute in der Stammrolle", men().length, "Turniere", !!running(dimension, board), "Züge", raids().length);
  world.setAbsoluteTime(world.getAbsoluteTime() + 24000);
  hold(CAMP, 40);
  ok(await until(1000, () => there(CAMP)), "das Lager lädt nicht");
  await wait(5);
  for (const entity of dimension.getEntities()) if (entity.typeId !== "minecraft:player") raw(entity);
  me.teleport(seat);
  await wait(60);
  say("drei Sekunden danach", camp(), running(dimension, board)?.phase ?? "kein Turnier");
  await wait(400);
  const now = camp(), rides = running(dimension, board);
  say("zwanzig Sekunden danach", now, rides?.phase ?? "kein Turnier");
  equal(now, { Leute: 5, Körper: 5, Soldaten: 8, Rösser: rides ? 2 : 1, Ritter: rides ? 1 : 0, imSattel: true, Posten: true, amKatapult: 1, Söldner: 3 }, "nach dem Neustart (alles genau einmal; Ritter und sein Ross nur, solange das Turnier läuft)");
  // und an der Front wartet der Heerhaufen, wie er stand
  hold(FRONT, 56);
  ok(await until(1000, () => there(FRONT)), "die Front lädt nicht");
  await wait(5);
  for (const entity of dimension.getEntities()) if (entity.typeId !== "minecraft:player") raw(entity);
  me.teleport({ x: FRONT + 12.5, y: Y, z: Z + 0.5 });
  await wait(200);
  const [raid] = raids();
  equal([warriorsOf(realm.id).length, raids().length, raid?.dead, allTowns().some(town => town.id === saved.town)], [3, 1, 0, true], "der Heerhaufen (Krieger, Züge, gefallen, Siedlung)");
  const before = count(me, "kingdomsatwar:silver_coin"), box = () => dimension.getBlock(chest).getComponent("minecraft:inventory").container;
  for (const f of warriorsOf(realm.id)) f.entity.kill();
  await wait(100);
  const silver = Array.from({ length: box().size }, (_, i) => box().getItem(i)).reduce((sum, stack) => sum + (stack?.typeId === "kingdomsatwar:silver_coin" ? stack.amount : 0), 0) + count(me, "kingdomsatwar:silver_coin") - before;
  equal([silver, raids().length], [2 + 2 * (raid?.number ?? 0), 0], "geschlagen: eine Kriegskasse (Silber, Züge)");
}, { seconds: 300 });
