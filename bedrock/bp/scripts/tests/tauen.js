// Das Tauwetter (events/thaw.js): was schmilzt und was bleibt, wie schnell es geht, was es kostet – und dass Land, das erst im Warmen geladen wird, gleich frei ist.
import { BlockPermutation, BlockVolume, ListBlockVolume, world } from "@minecraft/server";
import { nextStart, season } from "../events/calendar.js";
import { isLoaded, pretend } from "../events/land.js";
import { checkSeason } from "../events/seasons.js";
import { forgetLand, melt } from "../events/thaw.js";
import { setSnowfall } from "../events/weather.js";
import { jump, rewind } from "./lib/ereignisse.js";
import { probe } from "./lib/probe.js";

const say = text => console.warn(`[KAW] MESSUNG Tauen: ${text}`);
const SNOW = "minecraft:snow_layer", ICE = "minecraft:ice";
/** Das Stück Land mit der Ecke bei `at`: ganz verschneit, dazu alles, was bleiben oder schmelzen soll. */
function lay(dimension, at) {
  const put = (dx, dy, dz, id, states) => dimension.setBlockPermutation({ x: at.x + dx, y: at.y + dy, z: at.z + dz }, BlockPermutation.resolve(id, states));
  const spots = [];
  for (let i = 0; i < 256; i++) spots.push({ x: at.x + (i & 15), y: at.y, z: at.z + (i >> 4) });
  // eine Pfütze mit Eis darauf: Wasser in einer Mulde
  for (const [dx, dz] of [[12, 12], [11, 12], [13, 12], [12, 11], [12, 13]]) for (const dy of [-2, -3]) put(dx, dy, dz, "minecraft:stone");
  put(12, -2, 12, "minecraft:water");
  dimension.fillBlocks(new ListBlockVolume(spots), BlockPermutation.resolve(SNOW, { height: 0 }));
  put(12, 0, 12, "minecraft:air");
  put(12, -1, 12, ICE);
  // ein Eisdach: Darunter ist nur Luft (im Gesamtlauf stand dort noch etwas von einer anderen Probe, und dann ist es kein Dach, sondern eine gefrorene Mulde)
  for (const [dx, dz] of [[10, 4], [9, 4], [11, 4], [10, 3], [10, 5]]) for (const dy of [-2, -3]) put(dx, dy, dz, "minecraft:stone");
  put(10, -2, 4, "minecraft:air");
  put(10, 0, 4, "minecraft:air");
  put(10, -1, 4, ICE);
  put(14, 0, 2, ICE);                                              // steht frei auf dem Boden
  put(14, 0, 14, "minecraft:packed_ice");
  put(8, 0, 8, "minecraft:snow");
  put(6, 0, 6, SNOW, { height: 7 });
  put(2, 3, 2, "minecraft:stone");                                 // ein Dach
  put(3, 3, 3, "minecraft:glass");
  put(4, 3, 4, "minecraft:oak_leaves", { persistent_bit: true });    // ein Baum, auch auf ihm liegt Schnee
  put(4, 4, 4, SNOW, { height: 0 });
}
const clean = (dimension, at) => {
  dimension.runCommand(`fill ${at.x} ${at.y} ${at.z} ${at.x + 15} ${at.y + 5} ${at.z + 15} air`);
  dimension.runCommand(`fill ${at.x} ${at.y - 1} ${at.z} ${at.x + 15} ${at.y - 1} ${at.z + 15} stone`);
  for (const [dx, dz] of [[11, 11], [9, 3]]) dimension.runCommand(`fill ${at.x + dx} ${at.y - 3} ${at.z + dz} ${at.x + dx + 2} ${at.y - 2} ${at.z + dz + 2} air`);
};
const count = (dimension, at) => {
  let n = 0;
  for (let i = 0; i < 256; i++) if (dimension.getBlock({ x: at.x + (i & 15), y: at.y, z: at.z + (i >> 4) })?.typeId === SNOW) n++;
  return n;
};
/** Lässt den Auftrag auf einmal laufen; sagt, was er zurückgab und wie lange das längste Stück und alles zusammen dauerte. */
function run(steps) {
  const start = Date.now();
  let worst = 0, n = 0;
  for (;;) {
    const from = Date.now(), { done, value } = steps.next();
    worst = Math.max(worst, Date.now() - from);
    n++;
    if (done) return { ...value, all: Date.now() - start, worst, n };
  }
}

probe("Tauen: was schmilzt", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ at: { x: at.x - 6.5, y: at.y, z: at.z - 6.5 } });
  const here = { x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) }, id = (dx, dy, dz) => dimension.getBlock({ x: here.x + dx, y: here.y + dy, z: here.z + dz })?.typeId.slice(10);
  const odd = () => ({ pfuetze: id(12, -1, 12), eisdach: id(10, -1, 4), eisblock: id(14, 0, 2), packeis: id(14, 0, 14), schneeblock: id(8, 0, 8), hoch: id(6, 0, 6), unterDach: id(2, 0, 2), unterGlas: id(3, 0, 3),
    unterLaub: id(4, 0, 4), aufLaub: id(4, 4, 4) });
  equal([here.x & 15, here.z & 15], [0, 0], "die Probe steht in der Ecke eines Chunks");
  if (id(10, -2, 4) !== "air") say(`unter dem Platz für das Eisdach stand noch: ${id(10, -2, 4)}`);
  try {
    clean(dimension, here);
    lay(dimension, here);
    await wait(3);
    const before = count(dimension, here);
    ok(before > 245, `verschneit: ${before} von 256`);
    // Zu kalt, oder ein Land ohne Jahreszeiten: Nichts rührt sich
    for (const [place, now] of [["ice_plains", "summer"], ["desert", "summer"], ["taiga", "autumn"]]) {
      pretend.biome = place;
      equal([run(melt(dimension, here.x, here.z, { now, all: true })).melted, count(dimension, here)], [0, before], `${place} im ${now}`);
    }
    // Im Warmen erst geladen: alles auf einmal, bis auf das, was unter einem Dach liegt, gebaut ist oder gar nicht schmilzt
    pretend.biome = "plains";
    const done = run(melt(dimension, here.x, here.z, { now: "spring", all: true }));
    say(`ein ganz verschneiter Chunk auf einmal: ${done.melted} Stellen in ${done.all} ms, in ${done.n} Stücken, das längste ${done.worst} ms`);
    equal([count(dimension, here), done.left], [2, false], "nur unter dem Dach und unter dem Glas liegt noch Schnee");
    equal(odd(), { pfuetze: "water", eisdach: "ice", eisblock: "ice", packeis: "packed_ice", schneeblock: "snow", hoch: "air", unterDach: "snow_layer", unterGlas: "snow_layer", unterLaub: "air", aufLaub: "air" }, "was bleibt und was geht");
    // Nach und nach: jedes Mal etwa ein Fünftel, nach zehn Minuten (dreißigmal) ist es fort
    clean(dimension, here);
    lay(dimension, here);
    await wait(3);
    const once = run(melt(dimension, here.x, here.z, { now: "spring" })), after = count(dimension, here);
    ok(once.left && after > before * 0.68 && after < before * 0.9, `einmal: noch ${after} von ${before}`);
    let took = once.all, last = once;
    for (let i = 1; i < 30; i++) {
      last = run(melt(dimension, here.x, here.z, { now: "spring" }));
      took += last.all;
    }
    say(`dreißigmal nach und nach: zusammen ${took} ms, danach noch ${count(dimension, here) - 2} Stellen`);
    ok(count(dimension, here) <= 2 + 6, `nach zehn Minuten noch ${count(dimension, here) - 2} Stellen`);
    equal([id(12, -1, 12), id(6, 0, 6), id(10, -1, 4)].map((name, i) => (i === 0 ? name === "water" || name === "ice" : name)), [true, "air", "ice"], "auch hoher Schnee ist fort, das Eisdach bleibt");
  } finally {
    pretend.biome = undefined;
    clean(dimension, here);
  }
}, { seconds: 40 });

probe("Tauen: reihum und beim Laden", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ at: { x: at.x - 6.5, y: at.y, z: at.z - 6.5 } });
  const here = { x: Math.floor(at.x), y: Math.floor(at.y), z: Math.floor(at.z) }, before = world.getAbsoluteTime();
  const snow = () => {
    for (let i = 0; i < 256; i++) dimension.setBlockPermutation({ x: here.x + (i & 15), y: here.y, z: here.z + (i >> 4) }, BlockPermutation.resolve(SNOW, { height: 0 }));
  };
  try {
    clean(dimension, here);
    pretend.biome = "plains";
    // Winter: Es bleibt liegen, so lange man will
    await jump(nextStart("winter"), 6000, wait, 0);
    checkSeason();
    setSnowfall();
    snow();
    await wait(100);
    ok(count(dimension, here) === 256, `im Winter schmilzt nichts: ${count(dimension, here)}`);
    // Es wird Frühling, und er steht daneben: Es taut nach und nach
    await jump(nextStart("spring"), 6000, wait, 0);
    checkSeason();
    equal(season(), "spring", "Frühling");
    await wait(100);
    const soon = count(dimension, here);
    ok(soon > 180, `nach fünf Sekunden liegt das meiste noch: ${soon}`);
    await wait(420);
    const later = count(dimension, here);
    ok(later < soon + 1 && later < 240 && later > 100, `nach einer Runde ist ein Teil fort: ${later}`);
    // Kommt dasselbe Land erst jetzt dazu, ist es gleich ganz frei
    snow();
    forgetLand();
    let ticks = 0;
    while (count(dimension, here) && ticks < 400) {
      await wait(5);
      ticks += 5;
    }
    say(`eben geladenes Land ist nach ${ticks} Ticks frei`);
    ok(ticks <= 160, `nach ${ticks} Ticks noch ${count(dimension, here)} Stellen`);
    // Das war einmal: Was danach dort hingelegt wird, sucht keiner sofort wieder ab (sonst kostete jeder Ritt über bekanntes Land noch einmal dasselbe)
    snow();
    await wait(160);
    ok(count(dimension, here) > 200, `neuer Schnee auf bekanntem Land: nach acht Sekunden noch ${count(dimension, here)}`);
  } finally {
    pretend.biome = undefined;
    clean(dimension, here);
    setSnowfall();
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 60 });

// Wer reitet, lässt Land hinter sich, das gerade erst taut: Es wird entladen, mitten in der Arbeit. Kommt er wieder, ist es bald frei – und nichts geht schief.
probe("Tauen: entladen, während es taut", async ({ ok, equal, player, dimension, wait }) => {
  const { me } = await player(), home = { ...me.location }, corner = { x: 6000, z: 6000 }, wide = 96, before = world.getAbsoluteTime(), manager = world.tickingAreaManager;
  const load = () => manager.createTickingArea("tauen", { dimension, from: { x: corner.x, y: 0, z: corner.z }, to: { x: corner.x + wide - 1, y: 0, z: corner.z + wide - 1 } });
  const tiles = [];
  for (let x = corner.x; x < corner.x + wide; x += 16) for (let z = corner.z; z < corner.z + wide; z += 16) tiles.push(new BlockVolume({ x, y: 200, z }, { x: x + 15, y: 200, z: z + 15 }));
  const left = () => tiles.map(tile => dimension.getBlocks(tile, { includeTypes: [SNOW] }, true).getCapacity()), sum = list => list.reduce((a, b) => a + b, 0);
  try {
    pretend.biome = "plains";
    await jump(nextStart("winter"), 6000, wait, 0);
    checkSeason();
    setSnowfall();
    await load();
    for (const tile of tiles) {
      dimension.fillBlocks(new BlockVolume({ ...tile.from, y: 199 }, { ...tile.to, y: 199 }), "minecraft:stone");
      dimension.fillBlocks(tile, BlockPermutation.resolve(SNOW, { height: 0 }));
    }
    const middle = { x: corner.x + wide / 2, y: 201, z: corner.z + wide / 2 };
    me.teleport(middle);
    await wait(5);
    equal(sum(left()), wide * wide, "alles verschneit");
    await jump(nextStart("spring"), 6000, wait, 0);
    checkSeason();
    await wait(45);
    for (let round = 0; round < 4; round++) {
      for (const tile of tiles) dimension.fillBlocks(tile, BlockPermutation.resolve(SNOW, { height: 0 }));
      forgetLand();
      // sobald die ersten Stücke frei sind, ist das Land fort
      let now = left(), ticks = 0;
      for (; ticks < 200 && sum(now) === wide * wide; ticks++) {
        await wait(1);
        now = left();
      }
      const open = now.filter(n => n === 256).length;
      ok(ticks < 200 && open > 0, `das Tauen begann nach ${ticks} Ticks, ${open} von ${tiles.length} Stücken lagen noch voll`);
      // (er reitet fort: Auch wo er steht, bliebe es geladen)
      manager.removeTickingArea("tauen");
      me.teleport(home);
      let gone = 0;
      for (; gone < 600 && isLoaded(dimension, corner.x + 32, corner.z + 32); gone++) await wait(1);
      ok(gone < 600, "das Land wurde nie entladen");
      await wait(60);
      await load();
      const still = sum(left());
      me.teleport(middle);
      let back = 0;
      for (; back < 400 && sum(left()); back += 5) await wait(5);
      say(`entladen nach ${ticks} Ticks mit ${open} vollen Stücken (fort nach ${gone}), beim Wiederkommen noch ${still} Stellen, nach ${back} Ticks frei`);
      equal(sum(left()), 0, `Durchgang ${round + 1}: Nach dem Wiederkommen liegt noch Schnee`);
    }
  } finally {
    pretend.biome = undefined;
    if (!manager.hasTickingArea("tauen")) await load();
    dimension.runCommand(`fill ${corner.x} 199 ${corner.z} ${corner.x + wide - 1} 200 ${corner.z + wide - 1} air`);
    manager.removeTickingArea("tauen");
    me.teleport(home);
    setSnowfall();
    await rewind(before, wait);
    checkSeason();
  }
}, { seconds: 240 });
