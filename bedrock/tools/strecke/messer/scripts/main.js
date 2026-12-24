// Die Messstrecke (tools/bds.sh, STRECKE=3): Drei Spieler stehen, rennen und reiten durch neues Land und dieselben Wege zurück. Gemessen wird, was ein Spieler
// merkt: Kommen die Ticks pünktlich, und ist das Land da, bevor er es betritt? Dieselbe Strecke mit und ohne Addon – der Unterschied ist, was wir kosten.
import { system, world } from "@minecraft/server";

const VIEW = Number("SICHTWEITE") || 8, WAYS = [["Nord", 0.2, -1], ["Ost", 1, 0.2], ["Süd", -0.2, 1]].slice(0, Number("SPIELER") || 3);
const wait = n => system.waitTicks(n), say = text => console.warn(`[KAW] STRECKE ${text}`), send = (id, data) => system.sendScriptEvent(id, JSON.stringify(data));

// --- die Uhr: Abstand der Ticks
let last = 0, gaps = [];
system.runInterval(() => {
  const now = Date.now();
  if (last) gaps.push(now - last);
  last = now;
}, 1);

// --- was die Augen melden, und was das Addon laden lässt (zaehler.js)
let asked = 0, came = [];
const seen = new Set(), ours = new Map();
system.afterEvents.scriptEventReceive.subscribe(({ id, message }) => {
  const data = JSON.parse(message);
  if (id === "kawstrecke:verlangt") asked += data.fresh;
  if (id === "kawstrecke:da") {
    came.push(data.ms);
    seen.add(`${data.x},${data.z}`);
  }
  if (id === "kawstrecke:land") {
    land.areas++;
    for (let x = data.x0 >> 4; x <= data.x1 >> 4; x++) {
      for (let z = data.z0 >> 4; z <= data.z1 >> 4; z++) {
        const key = `${x},${z}`;
        land.chunks++;
        if (!ours.has(key)) ours.set(key, seen.has(key));
      }
    }
  }
}, { namespaces: ["kawstrecke"] });
let land = { areas: 0, chunks: 0 };

// --- die Spieler
const people = [];
const loaded = (dimension, x, z) => {
  try {
    return dimension.isChunkLoaded({ x, y: 64, z });
  } catch {
    return false;
  }
};
async function join(name, at) {
  send("kawprobe:spawn", { name, at, mode: "Survival" });
  for (;;) {
    await wait(5);
    const me = world.getAllPlayers().find(p => p.name === name);
    if (!me) continue;
    me.addEffect("resistance", 99999, { amplifier: 5, showParticles: false });
    return me;
  }
}
const look = (p, r = VIEW) => {
  const cx = Math.floor(p.x / 16), cz = Math.floor(p.z / 16);
  if (p.cx === cx && p.cz === cz && p.r === r) return;
  Object.assign(p, { cx, cz, r });
  send("kawauge:sieh", { n: p.n, dimension: "minecraft:overworld", cx, cz, r });
};

/** Misst eine Lage: `seconds` lang, jeder mit `speed` Blöcken je Sekunde nach der Uhr (hinkt der Server, reitet ein echter Spieler trotzdem weiter). */
async function phase(name, seconds, speed = 0, way = 1) {
  const dimension = world.getDimension("overworld"), start = Date.now();
  let before = start, ahead = 0, blind = 0, n = 0, low = 99;
  gaps = [];
  asked = 0;
  came = [];
  land = { areas: 0, chunks: 0 };
  const known = ours.size;
  console.warn(`[KAW] PHASE ${name}`);
  while (Date.now() - start < seconds * 1000) {
    const now = Date.now(), took = (now - before) / 1000;
    before = now;
    for (const p of people) {
      if (speed) {
        const x = p.x + p.dx * speed * took * way, z = p.z + p.dz * speed * took * way;
        // (wo noch nichts ist, wartet er: So geht es einem echten Spieler auch)
        if (loaded(dimension, x, z)) {
          Object.assign(p, { x, z });
          const top = dimension.getTopmostBlock({ x, z });
          p.me.teleport({ x, y: (top?.y ?? 100) + 1, z }, { rotation: { x: 0, y: (Math.atan2(-p.dx * way, p.dz * way) * 180) / Math.PI } });
        } else blind++;
      } else if (!loaded(dimension, p.x, p.z)) blind++;
      look(p);
      n++;
      let free = 0;
      const [dx, dz] = speed ? [p.dx * way, p.dz * way] : [p.dx, p.dz];
      while (free < VIEW && loaded(dimension, p.x + dx * 16 * (free + 1), p.z + dz * 16 * (free + 1))) free++;
      ahead += free;
      low = Math.min(low, free);
    }
    await wait(2);
  }
  const ticks = gaps.slice(), sorted = came.slice().sort((a, b) => a - b), over = ms => ticks.filter(t => t > ms).length, sum = ticks.reduce((a, b) => a + b, 0), s = ms => (ms / 1000).toFixed(1);
  const extra = [...ours].slice(known).filter(([key]) => !seen.has(key)).length;
  say(`${name}: ${ticks.length} Ticks, im Mittel ${(sum / ticks.length).toFixed(1)} ms (${((ticks.length * 1000) / sum).toFixed(1)} je Sekunde); über 55 ms ${over(55)}, über 75 ms ${over(75)}, über 150 ms ${over(150)}, längster ${Math.max(...ticks)} ms`);
  say(`${name}: Sicht ${asked} Chunks verlangt, ${came.length} da, im Mittel nach ${sorted.length ? s(sorted.reduce((a, b) => a + b, 0) / sorted.length) : "-"} s, 95 % nach ${sorted.length ? s(sorted[Math.floor(sorted.length * 0.95)]) : "-"} s; voraus im Mittel ${(ahead / n).toFixed(1)} von ${VIEW} Chunks da (mindestens ${low}), ${((blind / n) * 100).toFixed(1)} % der Zeit ohne Boden; Addon: ${land.areas} Gebiete, ${land.chunks} Chunks, davon ${extra} neu und in keines Spielers Sicht`);
}

world.afterEvents.worldLoad.subscribe(() => system.run(async () => {
  try {
    const dimension = world.getDimension("overworld");
    for (const rule of ["domobspawning true", "dodaylightcycle false", "doweathercycle false"]) dimension.runCommand(`gamerule ${rule}`);
    world.setTimeOfDay(3000);
    await phase("leer", 10);
    for (const [i, [name, dx, dz]] of WAYS.entries()) {
      const p = { n: i + 1, dx: dx / Math.hypot(dx, dz), dz: dz / Math.hypot(dx, dz), x: 8 + dx * 24, z: 8 + dz * 24 };
      p.me = await join(name, { x: p.x, y: 120, z: p.z });
      people.push(p);
      send("kawstrecke:bereit", { id: p.me.id });
      look(p);
    }
    await phase("kommen an", 40);
    await phase("stehen in neuem Land", 40);
    await phase("rennen in neues Land", 45, 5.6);
    await phase("reiten in neues Land", 45, 11);
    await phase("stehen danach", 40);
    await phase("reiten zurück durch bebautes Land", 50, 11, -1);
    await phase("stehen in bebautem Land", 30);
    console.warn("[KAW] PHASE Ende");
  } catch (error) {
    console.error(`[KAW] STRECKE ${error} ${error.stack}`);
  }
  await wait(40);
  console.warn("[KAW] PROBEN ENDE");
}));
