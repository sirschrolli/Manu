// Spawner und Licht (mobs/cages.js): Ruft das Spiel selbst, schweigt das Script; schweigt das Spiel, ruft das Script – nie beide im Takt. Dazu: Es ruft, wen es kennt oder
// errät, nie zu viele, nie ohne Platz, nicht für Bauende und nicht, wo es friedlich ist.
import { Difficulty, ItemStack, world } from "@minecraft/server";
import { awake, forget, learn, look, record, tenant } from "../mobs/cages.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG Spawner: ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const CAGE = "minecraft:mob_spawner", NOBODY = ["minecraft:player", "minecraft:item"];
const mobsAt = (dimension, at) => dimension.getEntities({ location: at, maxDistance: 40, excludeTypes: NOBODY });

/** Sechs geschlossene Kammern, innen neun mal sieben und vier hoch, hell von oben: `light` ist das Licht der ganzen Decke (0: finster). `close` räumt auf. */
async function chambers({ dimension, at, wait }, list) {
  const y = Math.floor(at.y), x0 = Math.floor(at.x), z0 = Math.floor(at.z);
  const fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  forget();                                                          // (die Käfige der vorigen Probe standen an denselben Stellen)
  const rooms = list.map((room, i) => ({ ...room, x: x0 - 11 + (i % 3) * 11, y, z: z0 - 5 + Math.floor(i / 3) * 10, seen: [] }));
  const listener = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid || NOBODY.includes(entity.typeId)) return;
    const { x, z } = entity.location;
    rooms.find(r => Math.abs(x - r.x - 0.5) <= 5 && Math.abs(z - r.z - 0.5) <= 4)?.seen.push(entity.typeId.split(":")[1]);
  });
  for (const { x, z, light } of rooms) {
    fill([x - 5, y, z - 4], [x + 5, y + 4, z + 4], "stone");
    fill([x - 4, y, z - 3], [x + 4, y + 3, z + 3], "air");
    if (light) fill([x - 4, y + 3, z - 3], [x + 4, y + 3, z + 3], `light_block_${light}`);
  }
  await wait(10);
  return {
    rooms, fill, y,
    clear: () => mobsAt(dimension, at).forEach(entity => entity.remove()),
    close() {
      world.afterEvents.entitySpawn.unsubscribe(listener);
      mobsAt(dimension, at).forEach(entity => entity.remove());
      fill([x0 - 17, y, z0 - 10], [x0 + 17, y + 5, z0 + 10], "air");
    },
  };
}
/** Setzt einen Spawner und stellt ihn mit einem Ei ein: Nach einer Sekunde ruft er zum ersten Mal. (Ein Probenspieler kann nur etwa alle zehn Ticks etwas benutzen: Ohne die
 *  Pause danach griff das Ei beim nächsten nicht, und der Käfig blieb leer.) */
async function cage({ dimension, wait }, { me, act }, { x, y, z, kind }) {
  dimension.setBlockType({ x, y, z }, CAGE);
  me.teleport({ x: x + 2.5, y, z: z + 0.5 });
  await wait(1);
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(`${kind}_spawn_egg`, 8));
  await act("useOnBlock", 0, { x, y, z }, "East");
  await wait(11);
}
const strong = me => me.addEffect("resistance", 6000, { amplifier: 4, showParticles: false });

probe("Spawner: das Spiel oder das Script", async tools => {
  const { equal, ok, player, dimension, at, wait } = tools, roof = { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 };
  const game = name => `minecraft:${name}`, builder = await player({ name: "Bauherr", mode: "Creative", at: roof });
  // Zombie im Finstern und im Hellen, Lohe bei Licht 8 und bei 13, Skelett und Magmawürfel im Hellen. Unter einer Decke mit Licht n ist es am Boden n − 3
  const { rooms, clear, close, y } = await chambers(tools, [{ kind: game("zombie"), light: 0 }, { kind: game("zombie"), light: 15 }, { kind: game("blaze"), light: 11 }, { kind: game("blaze"), light: 15 },
    { kind: game("skeleton"), light: 15 }, { kind: game("magma_cube"), light: 15 }]);
  try {
    for (const room of rooms) await cage(tools, builder, room);
    // (wer nie im Dunkeln rief, den kennt das Script noch nicht: Hier sagen wir es ihm)
    for (const room of [rooms[1], rooms[3], rooms[4], rooms[5]]) learn(dimension, room, room.kind);
    const { me } = await player({ name: "Kerzler", at: roof });
    strong(me);
    builder.me.teleport(roof);
    await wait(25);
    clear();
    rooms.forEach(room => (room.seen.length = 0));
    // Fünfundsiebzig Sekunden: Das Script hört erst fünfzehn lang hin
    for (let i = 0; i < 15; i++) {
      await wait(100);
      if (i % 2) clear();
    }
    const light = ({ x, z }) => dimension.getLightLevel({ x: x + 2, y, z: z + 1 }), told = rooms.map(room => record(dimension, room));
    say("in 75 Sekunden [Art, Licht am Boden, das Spiel rief, das Script rief]", rooms.map((room, i) => [room.kind.slice(10), light(room), told[i]?.game, told[i]?.own]));
    const [dark, bright, dim, glare, bones, magma] = told;
    ok(dark.game > 0 && dark.own === 0, `Zombie im Finstern: Nur das Spiel ruft (${dark.game}, das Script ${dark.own})`);
    ok(bright.game === 0 && bright.own > 2, `Zombie im Hellen: Nur das Script ruft (${bright.own}, das Spiel ${bright.game})`);
    ok(dim.game > 0 && dim.own <= 8, `Lohe bei Licht 8: Das Spiel ruft (${dim.game}), das Script höchstens zweimal am Anfang (${dim.own})`);
    ok(glare.game === 0 && glare.own > 2, `Lohe bei Licht 12: Nur das Script ruft (${glare.own}, das Spiel ${glare.game})`);
    // Welche der beiden Regeln auch für sie gilt: Im Takt ruft immer nur einer
    for (const [name, one] of [["Skelett", bones], ["Magmawürfel", magma]]) ok(one.game + one.own > 2 && (one.game === 0 || one.own <= 4), `${name} im Hellen: das Spiel ${one.game}, das Script ${one.own}`);
    equal(rooms.map(room => room.seen.every(id => game(id) === room.kind)), rooms.map(() => true), "überall kommt, wer darin sitzt");
    equal([tenant(dimension, rooms[0]), tenant(dimension, rooms[2])], [game("zombie"), game("blaze")], "vom Spiel gelernt");
  } finally {
    close();
  }
}, { seconds: 140 });

probe("Spawner: nachts im Freien", async tools => {
  const { ok, player, dimension, at, wait } = tools, y = Math.floor(at.y), spot = { x: Math.floor(at.x) + 6, y, z: Math.floor(at.z) + 6, kind: "minecraft:zombie" }, before = world.getAbsoluteTime(), dawn = Math.floor(before / 24000) * 24000;
  // (die Wache steht auf einem Podest: Am Boden schöben die Zombies sie von der Platte)
  const stand = what => dimension.runCommand(`fill ${Math.floor(at.x) - 1} ${y + 5} ${Math.floor(at.z) - 1} ${Math.floor(at.x) + 1} ${y + 5} ${Math.floor(at.z) + 1} ${what}`);
  forget();
  stand("stone");
  const builder = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), { me } = await player({ name: "Nachtwache", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 } });
  strong(me);
  try {
    world.setAbsoluteTime(dawn + 18000);
    await wait(10);
    await cage(tools, builder, spot);
    builder.me.teleport({ x: at.x + 0.5, y, z: at.z + 0.5 });
    // Nachts (Licht 4) ruft das Spiel selbst
    for (let i = 0; i < 10; i++) {
      await wait(100);
      if (i % 2) mobsAt(dimension, at).forEach(entity => entity.remove());
    }
    const { game, own } = record(dimension, spot);
    // Am Tag schweigt es, und das Script übernimmt
    world.setAbsoluteTime(dawn + 6000);
    mobsAt(dimension, at).forEach(entity => entity.remove());
    await wait(5);
    awake();
    await wait(60);
    const day = { ...record(dimension, spot) };
    say("im Freien [das Spiel, das Script]: nachts in fünfzig Sekunden", [game, own], "mittags in drei", [day.game - game, day.own - own]);
    ok(game > 0 && own === 0, `nachts ruft nur das Spiel: ${game}, das Script ${own}`);
    ok(day.own > own && day.game === game, `mittags ruft nur das Script: ${day.own - own}, das Spiel ${day.game - game}`);
  } finally {
    dimension.setBlockType({ x: spot.x, y, z: spot.z }, "minecraft:air");
    stand("air");
    mobsAt(dimension, at).forEach(entity => entity.remove());
    world.setAbsoluteTime(before);
  }
}, { seconds: 90 });

probe("Spawner: wen und wie viele", async tools => {
  const { equal, ok, player, dimension, at, wait } = tools, roof = { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 }, builder = await player({ name: "Baumeisterin", mode: "Creative", at: roof });
  const lit = { light: 15 };
  const { rooms, clear, close, fill, y } = await chambers(tools, [lit, lit, lit, lit, lit, lit]), [skeletons, web, plain, full, farm] = rooms;
  const names = room => [...new Set(room.seen)], fresh = () => rooms.forEach(room => (room.seen.length = 0));
  try {
    // Fünf helle Kammern: gelernt, erraten (Spinnweben), unbekannt, zugebaut, und eine mit einem Tier darin (alle Käfige sind leer: Das Spiel ruft hier niemanden)
    for (const { x, z } of [skeletons, web, plain, full, farm]) dimension.setBlockType({ x, y, z }, CAGE);
    learn(dimension, skeletons, "minecraft:skeleton");
    learn(dimension, full, "minecraft:skeleton");
    learn(dimension, farm, "minecraft:pig");
    dimension.setBlockType({ x: web.x + 4, y: y + 2, z: web.z }, "minecraft:web");
    fill([full.x - 4, y, full.z - 3], [full.x + 4, y + 3, full.z + 3], "stone");
    dimension.setBlockType(full, CAGE);
    await wait(5);
    equal([skeletons, web, plain].map(room => tenant(dimension, room)), ["minecraft:skeleton", "minecraft:cave_spider", "minecraft:zombie"], "wer darin sitzt");
    fresh();
    look();
    awake();
    await wait(60);
    equal([rooms.map(room => room.seen.length), record(dimension, plain)], [[0, 0, 0, 0, 0, 0], undefined], "für Bauende kommt niemand");
    // Jetzt steht jemand auf dem Dach, der wirklich spielt: Erst hört das Script hin
    const { me } = await player({ name: "Kerzlerin", at: roof });
    strong(me);
    builder.me.teleport(roof);
    await wait(100);
    equal(rooms.map(room => room.seen.length), [0, 0, 0, 0, 0, 0], "in den ersten fünf Sekunden hört es nur hin");
    awake();
    await wait(50);
    say("bei Licht kamen", rooms.map(room => [names(room), room.seen.length]));
    equal([skeletons, web, plain, full, farm].map(names), [["skeleton"], ["cave_spider"], ["zombie"], [], ["pig"]], "im Hellen kommt, wer darin sitzt");
    ok([skeletons, web, plain, farm].every(room => room.seen.length <= 4), "höchstens vier auf einmal");
    // Nie mehr als sechs
    for (let i = 0; i < 8; i++) {
      awake();
      await wait(22);
    }
    const crowd = [skeletons, web, plain].map(room => dimension.getEntities({ location: { x: room.x - 4, y: y - 4, z: room.z - 4 }, volume: { x: 9, y: 9, z: 9 }, excludeTypes: NOBODY }).map(entity => entity.typeId.split(":")[1]));
    ok(crowd.every(list => list.length >= 4 && list.length <= 6), `höchstens sechs um jeden Käfig: ${crowd.map(list => `${list.length} ${[...new Set(list)].map(id => `${id}×${list.filter(one => one === id).length}`)}`).join(" | ")}; es sitzen ${[skeletons, web, plain].map(room => tenant(dimension, room))}`);
    // Eine Spinne mit einem Skelett auf dem Rücken: Der Käfig bleibt bei Spinnen
    const mount = dimension.spawnEntity("minecraft:cave_spider", { x: web.x + 2.5, y, z: web.z + 0.5 }, { spawnEvent: "minecraft:entity_spawned_with_default_jockey" });
    await wait(4);
    const riders = dimension.getEntities({ type: "minecraft:skeleton", location: web, maxDistance: 6 });
    say("Reiter auf der Spinne", riders.map(entity => [entity.typeId, entity.getComponent("minecraft:riding")?.entityRidingOn?.typeId]));
    ok(riders.length === 1, "die Spinne brachte keinen Reiter mit");
    equal(tenant(dimension, web), "minecraft:cave_spider", "ein Reiter lehrt nichts");
    for (const entity of [mount, ...riders]) if (entity.isValid) entity.remove();
    // Umlernen braucht zwei, ein einzelner kann sich verirrt haben
    learn(dimension, plain, "minecraft:creeper");
    learn(dimension, plain, "minecraft:creeper");
    learn(dimension, plain, "minecraft:spider");
    equal(tenant(dimension, plain), "minecraft:creeper", "einmal ist keinmal");
    // Friedlich: niemand
    clear();
    fresh();
    world.setDifficulty(Difficulty.Peaceful);
    awake();
    look();
    await wait(3);
    world.setDifficulty(Difficulty.Hard);
    equal(rooms.map(room => room.seen.length), [0, 0, 0, 0, 0, 0], "auf Friedlich kommt niemand");
    // Was kostet das Nachsehen?
    const start = Date.now();
    for (let i = 0; i < 100; i++) look();
    say(`hundertmal nachsehen (ein Spieler, fünf Käfige): ${Date.now() - start} ms`);
  } finally {
    world.setDifficulty(Difficulty.Hard);
    close();
  }
}, { seconds: 90 });
