// Gegenprobe der Siedlung: was beim Nachlesen von README und Java auffiel und nun stimmen muss (docs/abdeckung/gegenprobe_be_siedlung.md). Das Lager gehört
// den Baustellen der Reihe nach, eine Reparatur braucht nur, was fehlt, nichts geht beim Abreißen oder Entlassen verloren, vor Ungeheuern läuft man davon.
import { ItemStack, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { lead } from "../core/mind.js";
import { job } from "../core/time.js";
import { dist } from "../core/vec.js";
import { WALK, tally, walkTo } from "../core/walk.js";
import { callBloodMoon, isBloodMoon } from "../events/bloodmoon.js";
import { setAhead } from "../events/clock.js";
import { advice } from "../town/advice.js";
import { settle as settleBeds } from "../town/beds.js";
import { clearOf, inFront } from "../town/blueprint.js";
import { build } from "../town/catchup.js";
import { bodyOfPerson, dismiss, spawnCitizen } from "../town/citizens.js";
import { laid } from "../town/doorsteps.js";
import { dressOf } from "../town/dress.js";
import { alarm, raiseAlarm } from "../town/life.js";
import { menace } from "../town/people.js";
import { bounds, designs, inside, planOf, spot } from "../town/plans.js";
import { check, prefer, startSite } from "../town/sites.js";
import { P, clock, today } from "../town/state.js";
import { carry, put } from "../town/jobs/goods.js";
import { containerAt, countItem, houseChest, seek, stirred, storeAll, stray } from "../town/storage.js";
import { BUILDING_IDS } from "../town/types.js";
import { demolish, repair } from "../town/upkeep.js";
import { erect, finishNow, lack, workOf } from "../town/work.js";
import { Relief } from "../world/ground.js";
import { Dice } from "../world/random.js";
import { findSpot } from "../world/spot.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise, storage } from "./lib/siedlung.js";

/** Baustoffe als Stapel: [Holz, Stein, Metall] */
const piles = units => ["oak_planks", "cobblestone", "iron_ingot"].flatMap((id, m) => Array.from({ length: Math.ceil(units[m] / 64) }, (_, i) => [id, Math.min(64, units[m] - i * 64)]));
const done = generator => new Promise(resolve => job((function* () { resolve(yield* generator); })(), "Probe"));
const TURNS = [180, -90, 0, 90], AHEAD = [[0, -1], [1, 0], [0, 1], [-1, 0]];

probe("gegenprobe_siedlung", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(1500);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 14.5, y: at.y, z: at.z + 14.5 } });
  let town = newTown(me, dimension, { ...at }, "Nachlese");
  const barrel = { x: at.x, y: at.y, z: at.z + 2 };

  // --- Der Rahmen steht vor dem Spieler: jeder Entwurf, jede Blickrichtung, jede Drehung, auch nachdem man ihn festgehalten und gedreht hat
  let frames = 0;
  const wrong = [];
  for (const type of BUILDING_IDS) for (const d of type === "castle" || type === "custom" ? [] : designs(type)) for (let facing = 0; facing < 4; facing++) for (let turn = 0; turn < 4; turn++) for (const lead of [0, 1, 4]) {
    const viewer = { x: 100.3 + frames % 7 / 10, y: 64, z: 200.2 + frames % 5 / 7 }, [dx, dz] = AHEAD[facing], b = { type, d, r: (facing + 2 + turn) & 3, at: [0, 0, 0] };
    const target = [Math.floor(viewer.x) + dx * lead, 64, Math.floor(viewer.z) + dz * lead], clear = one => {
      const box = bounds(one), near = 0.3;
      return facing === 0 ? box.z1 + 1 <= viewer.z - near : facing === 2 ? box.z0 >= viewer.z + near : facing === 3 ? box.x1 + 1 <= viewer.x - near : box.x0 >= viewer.x + near;
    };
    b.at = inFront(b, target, facing, viewer);
    const held = clearOf({ location: viewer, getRotation: () => ({ x: 0, y: TURNS[facing] }) }, { ...b, r: (b.r + 1) & 3 });
    frames++;
    if (!clear(b)) wrong.push(`${type}/${d} ${facing}${turn}${lead}`);
    if (inside(bounds(held), { x: Math.floor(viewer.x), y: 64, z: Math.floor(viewer.z) })) wrong.push(`${type}/${d} ${facing}${turn}${lead} gedreht`);
  }
  ok(!wrong.length, `Der Rahmen umschließt den Spieler (${wrong.length} von ${frames}): ${wrong.slice(0, 5)}`);

  // --- Zwei Baustellen, ein Lager: Erst bedient sich die ältere
  const first = startSite(town, { type: "house", d: 8, r: 0, at: [at.x - 9, at.y, at.z - 9] }), second = startSite(town, { type: "house", d: 3, r: 0, at: [at.x + 9, at.y, at.z - 9] });
  const [a, b] = [first, second].map(site => workOf(town, site).demand());
  storage(town, dimension, barrel, piles([a[0] + 10, a[1] + 5, a[2]]));
  equal([...lack(town, first)], [0, 0, 0], "Der ersten Baustelle fehlt etwas");
  equal([...lack(town, second)], [Math.max(0, b[0] - 10), Math.max(0, b[1] - 5), b[2]], "Der zweiten fehlt, was die erste nicht übrig lässt");
  prefer(town, second);
  equal([...lack(town, second)], a.map((n, m) => Math.max(0, b[m] - n - [10, 5, 0][m])), "Vorgezogen: Jetzt bedient sich die andere zuerst");
  ok(lack(town, first).some(n => n > 0), "und der ersten fehlt nun etwas");
  second.wait = 2;
  ok(lack(town, second)[2] >= 1, "Worauf sie wartet, steht nicht dabei");
  town.sites.length = 0;

  // --- Ausbessern: Es fehlt nur, was fehlt
  const house = await raise(town, { type: "house", d: 8, r: 0, at: [at.x - 9, at.y, at.z - 9] }, wait), plan = planOf(house);
  let gone = 0;
  for (let i = 0; i < plan.n && gone < 6; i++) {
    const piece = plan.piece(i);
    if (piece.air || piece.plant || piece.mates?.length || piece.material !== 0 || plan.y[i] < 3) continue;
    const block = dimension.getBlock(spot(house, [plan.x[i], plan.y[i], plan.z[i]]));
    if (block?.typeId === piece.id && /_planks$|_log$/.test(piece.id)) block.setType("minecraft:air"), gone++;
  }
  equal(gone, 6, "Löcher im Haus");
  equal(await repair(me, town, house), "repair", "ausbessern");
  const mend = town.sites[0];
  await workOf(town, mend).weighing;
  const needs = workOf(town, mend).demand().reduce((x, y) => x + y, 0);
  ok(needs >= 6 && needs <= 12, `Für sechs Löcher braucht der Baumeister ${needs} Einheiten`);
  await done(finishNow(town, mend));

  // --- Was fehlt, liegt in einer Truhe zu weit vom Banner: Der Baumeister und der Rat sagen, in welcher
  const far = { x: at.x + 12, y: at.y, z: at.z + 9 };
  dimension.getBlock(far).setType("minecraft:barrel");
  const box = containerAt(dimension, far);
  box.addItem(new ItemStack("minecraft:iron_ingot", 12));
  await done(seek(town, 2));
  const found = what => stray(town, what) && dist(stray(town, what), far) === 0;
  ok(found(2), "Truhe mit Metall nicht gefunden");
  await done(seek(town, "minecraft:bell"));
  equal(stray(town, "minecraft:bell"), undefined, "Eine Glocke gibt es nirgends");
  box.addItem(new ItemStack("minecraft:bell"));
  await done(seek(town, "minecraft:bell"));
  ok(found("minecraft:bell"), "Truhe mit der Glocke nicht gefunden");
  dimension.getBlock(barrel).setType("minecraft:air");                    // ein leeres Lager: Er muss warten
  storage(town, dimension, barrel, [["bread", 32]]);
  startSite(town, { type: "house", d: 3, r: 0, at: [at.x + 9, at.y, at.z - 9] });
  box.addItem(new ItemStack("minecraft:cobblestone", 40));
  box.addItem(new ItemStack("minecraft:oak_planks", 40));
  const builder = spawnCitizen(town, "builder");
  builder.fed = today();
  for (let i = 0; i < 60 && town.sites[0].wait === undefined; i++) await wait(10);
  await wait(40);
  ok(town.sites[0].wait !== undefined, `Der Baumeister wartet nicht (${bodyOfPerson(builder)?.phase})`);
  const council = JSON.stringify(advice(town));
  ok(council.includes("advice.kingdomsatwar.stray") && council.includes("advice.kingdomsatwar.waiting"), `Der Rat nennt die Truhe nicht: ${council.slice(0, 300)}`);
  town.sites.length = 0;
  dimension.getBlock(far).setType("minecraft:air");

  // --- Entlassen, ohne dass das Lager Platz hat: Was er trug, liegt vor seinen Füßen
  dimension.getBlock(barrel).setType("minecraft:air");
  stirred(town);
  await wait(210);                                                        // (so lange merkt sich das Lager seine Truhen)
  for (const item of dimension.getEntities({ type: "minecraft:item" })) item.remove();      // was aus den Fässern fiel
  builder.mat = [70, 0, 3];
  builder.bag = { "minecraft:wheat": 5 };
  const where = { ...bodyOfPerson(builder).entity.location };
  dismiss(town, builder);
  await wait(5);
  const lying = {};
  for (const item of dimension.getEntities({ type: "minecraft:item", location: where, maxDistance: 8 })) {
    const { typeId, amount } = item.getComponent("minecraft:item").itemStack;
    lying[typeId] = (lying[typeId] ?? 0) + amount;
    item.remove();
  }
  equal([lying["minecraft:oak_planks"], lying["minecraft:iron_ingot"], lying["minecraft:wheat"]], [70, 3, 5], "liegt am Boden");

  // --- Abreißen in der Abwesenheit: Was in der Truhe lag, kommt ins Lager
  storage(town, dimension, barrel, [["bread", 1]]);
  const hut = await raise(town, { type: "lumber_hut", d: 1, r: 0, at: [at.x + 9, at.y, at.z - 9] }, wait), chest = houseChest(town, hut);
  if (ok(chest, "Die Hütte hat keine Truhe")) {
    containerAt(dimension, chest).addItem(new ItemStack("minecraft:diamond", 5));
    equal(demolish(me, town, hut), "demolish", "abreißen");
    await done(build(town, 6000));
    equal([countItem(town, "minecraft:diamond"), town.sites.length], [5, 0], "Diamanten aus der Truhe im Lager, Hütte fort");
  }

  // --- Eine Mine abreißen: Der Schacht wird zugeschüttet, oben wächst Gras
  const mine = await raise(town, { type: "mine", d: 2, r: 0, at: [at.x + 6, at.y, at.z + 6] }, wait), pit = bounds(mine);
  let hollow = 0;
  const count = () => {
    let n = 0;
    for (let x = pit.x0; x <= pit.x1; x++) for (let z = pit.z0; z <= pit.z1; z++) for (let y = pit.y0; y < at.y; y++) if (dimension.getBlock({ x, y, z })?.isAir) n++;
    return n;
  };
  hollow = count();
  ok(hollow > 50, `Die Mine hat keinen Schacht (${hollow})`);
  equal(demolish(me, town, mine), "demolish", "Mine abreißen");
  await done(finishNow(town, town.sites[0]));
  equal(count(), 0, `Hohlräume unter der abgerissenen Mine (vorher ${hollow})`);

  // --- Vor einem Ungeheuer, das nahe kommt, läuft er davon; eines am Waldrand stört ihn bei der Arbeit nicht
  endTown(town);
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 14} ${at.z + 16} air`);
  dimension.runCommand(`fill ${at.x - 16} ${at.y - 1} ${at.z - 16} ${at.x + 16} ${at.y - 1} ${at.z + 16} stone`);
  town = newTown(me, dimension, { ...at }, "Nachlese");
  storage(town, dimension, barrel, [["bread", 64]]);
  world.setTimeOfDay(9500);                                               // Feierabend: Er steht am Banner
  const peasant = spawnCitizen(town, "farmer");
  peasant.fed = today();
  await wait(40);
  const body = bodyOfPerson(peasant), { entity } = body, p = { ...entity.location };
  // --- Alarm schlägt nur, wer wirklich angreift
  const goat = dimension.spawnEntity("minecraft:goat", { x: at.x + 5, y: at.y, z: at.z }), wolf = dimension.spawnEntity("minecraft:wolf", { x: at.x - 5, y: at.y, z: at.z });
  wolf.getComponent("minecraft:tameable")?.tame(me);
  await wait(2);
  for (const [who, name] of [[goat, "eine Ziege"], [wolf, "der Hund des Herrn"], [me, "der Herr selbst"]]) {
    raiseAlarm(town, entity, who);
    ok(!alarm(town), `Alarm wegen: ${name}`);
  }
  for (const one of [goat, wolf]) one.remove();
  const tame = dimension.spawnEntity("minecraft:husk", { x: p.x + 3, y: at.y, z: p.z + 3 }), captive = dimension.spawnEntity("kingdomsatwar:bandit", { x: p.x - 3, y: at.y, z: p.z + 3 });
  tame.setDynamicProperty("kaw:owner", me.id);
  captive.setDynamicProperty("kaw:captive", "{}");
  equal(menace(entity, 10), undefined, "Angst vor dem, was dem Herrn gehört oder sich ergeben hat");
  for (const one of [tame, captive]) one.remove();
  const husk = dimension.spawnEntity("minecraft:husk", { x: p.x + 4, y: at.y, z: p.z });
  let fled = false, most = 0;
  for (let i = 0; i < 30; i++) {
    await wait(5);
    fled ||= body.doing === "fliehen";
    most = Math.max(most, dist(entity.location, p));                      // (der Zombie läuft ihm nach: gemessen wird, wie weit er kommt)
  }
  ok(fled && most > 6, `läuft nicht davon: ${body.doing}, höchstens ${most.toFixed(1)} Blöcke weit`);
  raiseAlarm(town, entity, husk);
  ok(alarm(town), "Kein Alarm bei einem Ungeheuer");
  if (husk.isValid) husk.remove();

  // --- Unter dem Blutmond liegt niemand im Bett: Wer schon schläft, steht wieder auf
  const home = await raise(town, { type: "house", d: 8, r: 0, at: [at.x - 9, at.y, at.z - 9] }, wait);
  ok(home && peasant.bed, "Er hat kein Bett");
  world.setTimeOfDay(12510);
  for (let i = 0; i < 120 && body.resting !== 1; i++) await wait(10);
  equal(body.resting, 1, "liegt im Bett");
  callBloodMoon(true);
  world.setTimeOfDay(12700);
  for (let i = 0; i < 40 && !isBloodMoon(); i++) await wait(5);
  equal(ask("sleepless"), true, "Der Blutmond scheint nicht");
  for (let i = 0; i < 30 && body.resting; i++) await wait(10);
  equal(body.resting, 0, "liegt unter dem Blutmond im Bett");
  ok(dist(entity.location, P(peasant.bed)) < 5, "ist aus dem Haus gelaufen");
  callBloodMoon(false);
  world.setTimeOfDay(23450);
  await wait(60);
  endTown(town);

  // --- Ein Händler im Schnee: Unter das niedrige Dach seines Stands stieße er sich den Kopf – er fegt und kommt hindurch, hinein wie hinaus
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 14} ${at.z + 16} air`);
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y} ${at.z + 6} snow_layer`);
  dimension.runCommand(`fill ${at.x - 1} ${at.y + 2} ${at.z - 1} ${at.x + 1} ${at.y + 2} ${at.z + 1} white_wool`);
  for (const x of [-1, 1]) dimension.runCommand(`fill ${at.x + x} ${at.y} ${at.z} ${at.x + x} ${at.y + 1} ${at.z} spruce_fence`);
  dimension.getBlock({ ...at }).setType("minecraft:air");
  const clerk = dimension.spawnEntity("kingdomsatwar:citizen", { x: at.x + 0.5, y: at.y + 0.3, z: at.z - 3.5 });
  lead(clerk);
  await wait(10);
  const before = { ...tally };
  for (const z of [0.5, 4.5]) {
    let result, ticks = 0;
    for (; ticks < 240 && result !== "there"; ticks += 2) {
      result = walkTo(clerk, { x: at.x + 0.5, y: at.y, z: at.z + z }, { speed: WALK, reach: 0.6 });
      await wait(2);
    }
    ok(result === "there" && ticks < 160, `unter das niedrige Dach (${z}): ${result} nach ${ticks} Ticks bei ${clerk.location.z.toFixed(2)}`);
  }
  equal([tally.hops - before.hops, tally.jumps - before.jumps], [0, 0], "ohne Versetzen");
  clerk.remove();

  // --- Die Herberge eines Dorfs trägt das Kleid seiner Bauweise
  for (const [kind, wall, tiles] of [["village_nordic", "minecraft:spruce_log", "kingdomsatwar:dark_slate_shingles"], ["village_clay", "kingdomsatwar:clay_plaster", "kingdomsatwar:light_roof_tiles"], ["village_stilt", "minecraft:mangrove_planks", "kingdomsatwar:wooden_shingles"]]) {
    dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 17} ${at.z + 16} air`);
    const { designs: fit, plan: style } = dressOf(kind, designs("inn")), b = { type: "inn", d: fit[0], r: 1, at: [at.x, at.y, at.z], plan: style }, area = bounds(b), all = {};
    equal(await done(erect(dimension, b)), true, `${kind}: Herberge gebaut`);
    for (let x = area.x0; x <= area.x1; x++) for (let z = area.z0; z <= area.z1; z++) for (let y = area.y0; y <= area.y1; y++) {
      const id = dimension.getBlock({ x, y, z })?.typeId;
      all[id] = (all[id] ?? 0) + 1;
    }
    ok(all[wall] > 100 && all[tiles] > 10, `${kind}: Wände ${all[wall]}, Dach ${all[tiles]}`);
    equal([all["minecraft:bed"], all["kingdomsatwar:inn_register"], all["kingdomsatwar:timber_frame"], all["kingdomsatwar:leaded_glass_pane"]], [8, 1, undefined, undefined], `${kind}: Betten, Gästebuch, kein Fachwerk`);
  }
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 17} ${at.z + 16} air`);      // (höher, als die nächste Probe selbst räumt)
}, { seconds: 360 });

probe("gegenprobe_siedlung2", async ({ ok, equal, player, dimension, at, wait }) => {
  world.setTimeOfDay(3000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 14.5, y: at.y, z: at.z + 14.5 } }), town = newTown(me, dimension, { ...at }, "Teichdorf");

  // --- Nicht ins Wasser gebaut: Ein Teich hält einen Bauplan auf, eine Pfütze nicht
  const b = { type: "house", d: 8, r: 0, at: [at.x - 8, at.y + 2, at.z - 8] }, box = bounds(b);
  const fill = (rim, low, high, id) => dimension.runCommand(`fill ${box.x0 - rim} ${at.y + low} ${box.z0 - rim} ${box.x1 + rim} ${at.y + high} ${box.z1 + rim} ${id}`);
  fill(1, 0, 1, "stone");
  equal(check(town, b, dimension), "placed", "auf trockenem Land");
  fill(0, 0, 1, "water");
  await wait(2);
  equal([check(town, b, dimension), check(town, b, dimension, { quick: true })], ["water", "water"], "im Teich (zwei Lagen Wasser)");
  fill(0, 0, 0, "stone");
  equal(check(town, b, dimension), "placed", "in einer Pfütze");
  fill(1, 0, 1, "air");

  // --- Luft im Beutel: Fällt ein anderer denselben Stamm, während der Holzfäller schlägt, trug er „minecraft:air“ heim – und beim Einlagern hing der ganze Server
  const lager = { x: at.x + 2, y: at.y, z: at.z + 2 };
  storage(town, dimension, lager, []);
  equal(storeAll(town, [["minecraft:air", 3], ["minecraft:oak_log", 70]], lager), [], "Luft bleibt nicht liegen, das Holz kommt an");
  equal([countItem(town, "minecraft:oak_log"), put(containerAt(dimension, lager), "minecraft:air", 5)], [70, 0], "Stämme im Lager, Luft in der Truhe");
  const pocket = { bag: {} };
  carry(pocket, "minecraft:air", 2), carry(pocket, "minecraft:oak_log", 2);
  equal(pocket.bag, { "minecraft:oak_log": 2 }, "in den Beutel kommt keine Luft");

  // --- Eine Sonnenfinsternis: Die Uhr der Welt steht auf Mitternacht, aber niemand geht zu Bett (und kein Tag vergeht)
  const farmer = spawnCitizen(town, "farmer");
  await wait(60);
  const body = bodyOfPerson(farmer), before = [body?.doing, today(), Math.floor(clock() / 1000)], real = world.getAbsoluteTime();
  try {
    setAhead(13000);
    world.setAbsoluteTime(real + 13000);
    await wait(100);
    equal([body?.doing, today(), Math.floor(clock() / 1000)], before, "in der Finsternis bleibt alles beim Alten");
    ok(world.getTimeOfDay() > 15500 && !body?.resting, `Uhr der Welt ${world.getTimeOfDay()}, ruht ${body?.resting}`);
  } finally {
    setAhead(0);
    world.setAbsoluteTime(real + 100);
  }
  world.setTimeOfDay(17000);
  await wait(100);
  equal(body?.doing, "schlafen", "in der wirklichen Nacht schon");
  world.setTimeOfDay(3000);

  // --- Ein Haus am Hang: Seine Tür hängt drei Blöcke über dem Boden. Wer dort wohnt, legt abends Stufen an und geht zu Fuß ins Bett, statt versetzt zu werden
  world.setTimeOfDay(3000);
  const hut = await raise(town, { type: "house", d: 8, r: 0, at: [at.x - 8, at.y + 3, at.z + 8] }, wait);
  settleBeds(town);
  await wait(100);
  const first = { ...tally }, steps = laid.length;
  world.setTimeOfDay(12600);
  for (let i = 0; i < 80 && body.resting !== 1; i++) await wait(10);
  equal([body.resting, laid.length - steps, tally.jumps - first.jumps, tally.hops - first.hops], [1, 1, 0, 0], `im Bett am Hang (${farmer.bed}, ${laid.at(-1)}): ruht, Stufen angelegt, versetzt, gehüpft`);
  ok(farmer.bed && inside(bounds(hut), P(farmer.bed)), `sein Bett steht im neuen Haus: ${farmer.bed}`);
  world.setTimeOfDay(3000);
  await wait(60);

  // --- Wo jemand siedelt, stellt der Bauhof der Welt nichts hin: kein Räuberlager auf dem Acker
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 12} ${at.z + 16} air`);
  const camp = () => done(findSpot("bandit_camp", { dimension, relief: new Relief(dimension), area: { x0: at.x - 15, z0: at.z - 15, x1: at.x + 15, z1: at.z + 15 }, x: at.x, z: at.z, dice: new Dice(1, 2) }));
  equal(await camp(), undefined, "Räuberlager mitten in der Siedlung");
  endTown(town);
  ok(await camp(), "ohne Siedlung passte es dorthin");
}, { seconds: 120 });
