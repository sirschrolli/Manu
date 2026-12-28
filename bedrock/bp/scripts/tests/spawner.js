// Spawner und Licht (mobs/cages.js). Was das Spiel selbst tut, wird hier nachgemessen – ändert es sich, fällt es auf: Riefe sein Spawner eines Tages auch im Hellen, kämen
// zweimal so viele. Danach: Das Script ruft im Hellen, wen es kennt oder errät, nie zu viele, nie ohne Platz, nicht für Bauende und nicht, wo es friedlich ist.
import { Difficulty, ItemStack, world } from "@minecraft/server";
import { awake, learn, look, silentFrom, tenant } from "../mobs/cages.js";
import { probe } from "./lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG Spawner: ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);
const CAGE = "minecraft:mob_spawner";

/** Sechs geschlossene Kammern, innen neun mal sieben und vier hoch. `rooms`: je Kammer { kind, light: Licht der Lampen, lamps: wo sie sitzen }. Gibt Hilfen zurück; `close` räumt auf. */
async function chambers({ dimension, at, wait }, list) {
  const y = Math.floor(at.y), x0 = Math.floor(at.x), z0 = Math.floor(at.z);
  const fill = (a, b, what) => dimension.runCommand(`fill ${a.join(" ")} ${b.join(" ")} ${what}`);
  const rooms = list.map((room, i) => ({ ...room, x: x0 - 11 + (i % 3) * 11, y, z: z0 - 5 + Math.floor(i / 3) * 10, seen: [] }));
  const mobs = () => dimension.getEntities({ location: at, maxDistance: 40, excludeTypes: ["minecraft:player", "minecraft:item"] });
  const roomOf = ({ x, z }) => rooms.find(r => Math.abs(x - r.x - 0.5) <= 5 && Math.abs(z - r.z - 0.5) <= 4);
  const listener = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid || entity.typeId === "minecraft:player" || entity.typeId === "minecraft:item") return;
    const { x, y: high, z } = entity.location;
    roomOf(entity.location)?.seen.push({ id: entity.typeId.split(":")[1], light: dimension.getLightLevel({ x: Math.floor(x), y: Math.floor(high + 0.01), z: Math.floor(z) }) });
  });
  for (const { x, z, light, lamps = [[-4, -3], [4, -3], [-4, 3], [4, 3], [0, 3], [0, -3]].map(([dx, dz]) => [dx, 3, dz]) } of rooms) {
    fill([x - 5, y, z - 4], [x + 5, y + 4, z + 4], "stone");
    fill([x - 4, y, z - 3], [x + 4, y + 3, z + 3], "air");
    if (light) for (const [dx, dy, dz] of lamps) dimension.setBlockType({ x: x + dx, y: y + dy, z: z + dz }, `minecraft:light_block_${light}`);
  }
  await wait(10);
  return {
    rooms, mobs, fill, y,
    clear: () => mobs().forEach(entity => entity.remove()),
    close() {
      world.afterEvents.entitySpawn.unsubscribe(listener);
      mobs().forEach(entity => entity.remove());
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
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack(`${kind.replace("_v2", "")}_spawn_egg`, 8));
  await act("useOnBlock", 0, { x, y, z }, "East");
  await wait(11);
}

/** Bis zu welchem Licht ruft das Spiel selbst? In jeder Kammer fällt es von einer Ecke her gleichmäßig ab: bei den Arten, die nur im Finstern kommen, auf mehr als der
 *  Hälfte des Bodens bis auf null, bei den anderen von 15 an. Gibt je Kammer zurück, wer kam. */
async function measure(tools, kinds, rounds) {
  const { ok, equal, player, dimension, at, wait } = tools, builder = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 } });
  const list = kinds.map(name => (name.includes(":") ? name : `minecraft:${name}`));
  const { rooms, clear, close, y } = await chambers(tools, list.map(kind => ({ kind, light: silentFrom(kind) > 1 ? 15 : 7, lamps: [[-4, 0, -3]] })));
  const table = lights => Object.fromEntries([...lights.reduce((map, light) => map.set(light, (map.get(light) ?? 0) + 1), new Map())].sort((a, b) => a[0] - b[0]));
  try {
    for (let round = 0; round < rounds; round++) {
      for (const room of rooms) await cage(tools, builder, room);
      // (mitten über allen: Er muss auf sechzehn Blöcke heran sein, sonst ruft keiner)
      builder.me.teleport({ x: at.x + 0.5, y: y + 6, z: at.z + 0.5 });
      await wait(60);
      for (const { x, z } of rooms) dimension.setBlockType({ x, y, z }, "minecraft:air");
      clear();
      await wait(2);
    }
    for (const { kind, seen } of rooms) {
      say(`${kind}: ${seen.length} gerufen, je Licht`, table(seen.map(mob => mob.light)));
      ok(seen.length > 0, `${kind}: Der Spawner ruft gar nicht – die Messung taugt nichts`);
      equal(seen.filter(mob => mob.light >= silentFrom(kind) || `minecraft:${mob.id}` !== kind && !kind.endsWith(`:${mob.id}`)), [], `${kind} kommt nur unter Licht ${silentFrom(kind)}`);
    }
  } finally {
    close();
  }
}
probe("Spawner des Spiels", tools => measure(tools, ["zombie", "skeleton", "cave_spider", "spider", "blaze", "magma_cube"], 8), { seconds: 100 });
probe("Spawner des Spiels, zweiter Teil", tools => measure(tools, ["silverfish", "creeper", "husk", "stray", "enderman", "kingdomsatwar:crystal_crawler"], 8), { seconds: 100 });
probe("Spawner des Spiels, dritter Teil", tools => measure(tools, ["bogged", "witch", "drowned", "zombie_villager_v2"], 8), { seconds: 80 });

// Nachts im Freien gibt es kein Licht außer dem des Himmels (4): Das stört ihn nicht
probe("Spawner des Spiels, nachts im Freien", async ({ ok, player, dimension, at, wait }) => {
  const builder = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } }), y = Math.floor(at.y), before = world.getAbsoluteTime(), seen = [];
  const listener = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid || entity.typeId === "minecraft:player" || entity.typeId === "minecraft:item") return;
    seen.push([entity.typeId.split(":")[1], dimension.getLightLevel(entity.location), dimension.getSkyLightLevel(entity.location)]);
  });
  const mobs = () => dimension.getEntities({ location: at, maxDistance: 40, excludeTypes: ["minecraft:player", "minecraft:item"] });
  try {
    world.setAbsoluteTime(Math.floor(before / 24000) * 24000 + 18000);
    await wait(10);
    const spots = [-10, 0, 10].map(dx => ({ x: Math.floor(at.x) + dx, y, z: Math.floor(at.z) + 6, kind: "minecraft:zombie" }));
    for (let round = 0; round < 8; round++) {
      for (const spot of spots) await cage({ dimension, wait }, builder, spot);
      builder.me.teleport({ x: at.x + 0.5, y, z: at.z + 0.5 });
      await wait(60);
      for (const spot of spots) dimension.setBlockType({ x: spot.x, y, z: spot.z }, "minecraft:air");
      mobs().forEach(entity => entity.remove());
      await wait(2);
    }
    say(`nachts im Freien: ${seen.length} gerufen [Art, Licht, Himmel]`, seen.slice(0, 6), "Licht dort", dimension.getLightLevel({ x: at.x, y, z: at.z }), dimension.getSkyLightLevel({ x: at.x, y, z: at.z }));
    ok(seen.length > 0, "nachts im Freien ruft er selbst");
    // Darum hält sich das Script dort zurück; am Tag ruft es (dieser Käfig ist leer: Von selbst kommt hier niemand)
    const [spot] = spots, { me } = await player({ name: "Nachtwache", at: { x: at.x + 0.5, y: at.y, z: at.z + 0.5 } });
    me.addEffect("resistance", 2400, { amplifier: 4, showParticles: false });
    dimension.setBlockType({ x: spot.x, y, z: spot.z }, CAGE);
    learn(dimension, spot, "minecraft:zombie");
    const calls = async () => {
      seen.length = 0;
      for (let i = 0; i < 4; i++) {
        awake();
        await wait(22);
      }
      return seen.length;
    };
    await wait(25);
    const night = await calls();
    world.setAbsoluteTime(Math.floor(before / 24000) * 24000 + 6000);
    await wait(10);
    const day = await calls();
    ok(night === 0 && day > 0, `im Freien ruft das Script nur am Tag: nachts ${night}, mittags ${day}`);
    dimension.setBlockType({ x: spot.x, y, z: spot.z }, "minecraft:air");
  } finally {
    world.afterEvents.entitySpawn.unsubscribe(listener);
    mobs().forEach(entity => entity.remove());
    world.setAbsoluteTime(before);
  }
}, { seconds: 90 });

probe("Spawner bei Licht", async tools => {
  const { equal, ok, player, dimension, at, wait } = tools, builder = await player({ name: "Bauherr", mode: "Creative", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 } });
  const lit = { light: 15 };
  const { rooms, clear, close, fill, y } = await chambers(tools, [{ kind: "minecraft:skeleton" }, lit, lit, lit, lit, lit]), [dark, skeletons, web, plain, full, farm] = rooms;
  const names = room => [...new Set(room.seen.map(mob => mob.id))], fresh = () => rooms.forEach(room => (room.seen.length = 0));
  try {
    // Im Dunkeln ruft er selbst, und das Script merkt sich, wen
    await cage(tools, builder, dark);
    builder.me.teleport({ x: at.x + 0.5, y: y + 6, z: at.z + 0.5 });
    for (let i = 0; i < 40 && !dark.seen.length; i++) await wait(5);
    equal([names(dark), tenant(dimension, dark)], [["skeleton"], "minecraft:skeleton"], "im Dunkeln gelernt");
    dimension.setBlockType(dark, "minecraft:air");
    clear();
    // Fünf helle Kammern: gelernt, erraten (Spinnweben), unbekannt, zugebaut, und eine mit einem Tier darin (diese Käfige sind leer: Von selbst kommt hier niemand)
    for (const { x, z } of [skeletons, web, plain, full, farm]) dimension.setBlockType({ x, y, z }, CAGE);
    learn(dimension, skeletons, "minecraft:skeleton");
    learn(dimension, full, "minecraft:skeleton");
    learn(dimension, farm, "minecraft:pig");
    dimension.setBlockType({ x: web.x + 4, y: y + 3, z: web.z }, "minecraft:web");
    fill([full.x - 4, y, full.z - 3], [full.x + 4, y + 3, full.z + 3], "stone");
    dimension.setBlockType(full, CAGE);
    await wait(5);
    equal([skeletons, web, plain].map(room => tenant(dimension, room)), ["minecraft:skeleton", "minecraft:cave_spider", "minecraft:zombie"], "wer darin sitzt");
    fresh();
    look();
    awake();
    await wait(60);
    equal(rooms.map(room => room.seen.length), [0, 0, 0, 0, 0, 0], "für Bauende kommt niemand");
    // Jetzt steht jemand auf dem Dach, der wirklich spielt
    const { me } = await player({ name: "Kerzler", at: { x: at.x + 0.5, y: at.y + 6, z: at.z + 0.5 } });
    me.addEffect("resistance", 2400, { amplifier: 4, showParticles: false });
    await wait(25);
    awake();
    await wait(50);
    say("bei Licht kamen", rooms.map(room => [names(room), room.seen.length, Math.min(...room.seen.map(mob => mob.light))]));
    equal([skeletons, web, plain, full, farm].map(names), [["skeleton"], ["cave_spider"], ["zombie"], [], []], "im Hellen kommt, wer darin sitzt");
    ok([skeletons, web, plain].every(room => room.seen.length <= 8 && room.seen.every(mob => mob.light >= 1)), "höchstens vier auf einmal, und nur ins Helle");
    // Nie mehr als sechs
    for (let i = 0; i < 8; i++) {
      awake();
      await wait(22);
    }
    const crowd = [skeletons, web, plain].map(room => dimension.getEntities({ location: { x: room.x - 4, y: y - 4, z: room.z - 4 }, volume: { x: 9, y: 9, z: 9 }, excludeTypes: ["minecraft:player", "minecraft:item"] }).length);
    ok(crowd.every(n => n >= 4 && n <= 6), `höchstens sechs um jeden Käfig: ${crowd}`);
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
