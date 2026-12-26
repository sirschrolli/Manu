// Bleibt jemand an Kanten hängen? Zwölf Leute laufen kreuz und quer über holpriges Land: Stufen, halbe Blöcke, Treppen, Zaunstücke, Hecken, Löcher,
// ein Bach, ein Weg mit Tor. Wer zwei Sekunden auf der Stelle tritt, während er gehen soll, hängt.
import { system } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { lead } from "../core/mind.js";
import { WALK, changed, course, standNear, standable, stopWalk, tally, trouble, walkTo, walking } from "../core/walk.js";

const CITIZEN = "kingdomsatwar:citizen", R = 14;
/** Immer dieselbe Landschaft (ein kleiner Zufall mit festem Anfang). */
function dice(seed) {
  let s = seed;
  return () => (s = (s * 1103515245 + 12345) % 2147483648) / 2147483648;
}

probe("walk_kanten", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  const roll = dice(2312), height = (x, z) => Math.max(0, Math.round(1.6 + Math.sin(x * 0.45) * 1.1 + Math.cos(z * 0.38 + x * 0.12) * 1.2));
  for (let x = -R; x <= R; x++) {
    for (let z = -R; z <= R; z++) {
      const h = height(x, z), set = (y, id, states = "") => dimension.runCommand(`setblock ${at.x + x} ${at.y + y} ${at.z + z} ${id} ${states}`);
      for (let y = 0; y < h; y++) dimension.setBlockType({ x: at.x + x, y: at.y + y, z: at.z + z }, y === h - 1 ? "minecraft:grass_block" : "minecraft:dirt");
      const r = roll();
      if (Math.abs(x) < 2 && z > -10 && z < 10 && h > 0) dimension.setBlockType({ x: at.x + x, y: at.y + h - 1, z: at.z + z }, z % 7 === 0 ? "minecraft:water" : "minecraft:grass_path");
      else if (r < 0.05) set(h, "oak_fence");
      else if (r < 0.09) set(h, "stone_block_slab");
      else if (r < 0.12) set(h, "oak_stairs", `["weirdo_direction"=${Math.floor(roll() * 4)}]`);
      else if (r < 0.15) set(h, "oak_leaves", '["persistent_bit"=true]');
      else if (r < 0.17) set(h, "cobblestone_wall");
      else if (r < 0.19 && h > 1) set(h - 1, "air");
      else if (r < 0.21) set(h, "sweet_berry_bush");
      else if (r < 0.23) set(h, "lantern");
    }
  }
  // ein Zaun quer durch, darin ein Tor
  for (let x = -R; x <= R; x++) dimension.runCommand(`setblock ${at.x + x} ${at.y + height(x, 11)} ${at.z + 11} ${x === 4 ? "fence_gate" : "oak_fence"}`);
  await wait(10);
  // (die Wegsuche merkt sich Blöcke ein paar Sekunden lang: Von der Probe davor weiß sie noch, dass hier alles leer war, und stellte sonst jemanden mitten in den Boden)
  for (let x = -R; x <= R; x++) for (let z = -R; z <= R; z++) for (let y = -1; y < 8; y++) changed(dimension, { x: at.x + x, y: at.y + y, z: at.z + z });
  const spot = () => {
    for (let i = 0; i < 60; i++) {
      const x = Math.floor(Math.random() * (2 * R - 1)) - R + 1, z = Math.floor(Math.random() * (2 * R - 1)) - R + 1, found = standNear(dimension, { x: at.x + x, y: at.y + height(x, z), z: at.z + z }, { to: 1, up: 2, down: 2 });
      if (found && standable(dimension, found)) return found;
    }
    return { x: at.x + 0.5, y: at.y + 4, z: at.z + 0.5 };
  };
  const folk = Array.from({ length: 12 }, () => dimension.spawnEntity(CITIZEN, spot()));
  folk.forEach(one => lead(one));
  const start = { ...tally }, moves = [];
  trouble.tell = (walk, what) => moves.push(`${what} bei ${walk.entity.location.x.toFixed(1)} ${walk.entity.location.y.toFixed(1)} ${walk.entity.location.z.toFixed(1)} nach ${walk.to.x} ${walk.to.y} ${walk.to.z}, erreichbar ${walk.reached}`);
  const runs = folk.map(entity => ({ entity, to: spot(), at: entity.location, still: 0, done: 0 })), stuck = [];
  const begun = system.currentTick;
  while (system.currentTick - begun < 700) {
    for (const run of runs) {
      const { entity } = run, result = walkTo(entity, run.to, { speed: WALK, reach: 0.9 });
      if (result === "there") run.done++, run.to = spot(), run.still = 0;
      const p = entity.location;
      if (result !== "going" || !walking(entity) || course(entity)?.pending || Math.hypot(p.x - run.at.x, p.y - run.at.y, p.z - run.at.z) > 0.3) run.at = p, run.still = 0;
      else if (++run.still === 20) stuck.push(`${p.x.toFixed(1)} ${p.y.toFixed(1)} ${p.z.toFixed(1)} auf ${dimension.getBlock({ ...p, y: p.y - 0.2 })?.typeId}, will nach ${run.to.x} ${run.to.y} ${run.to.z}`);
    }
    await wait(2);
  }
  trouble.tell = undefined;
  const done = runs.reduce((n, run) => n + run.done, 0), hops = tally.hops - start.hops, jumps = tally.jumps - start.jumps;
  console.warn(`[KAW] Kanten: ${done} Wege in ${system.currentTick - begun} Ticks, ${stuck.length}-mal hängen geblieben, ${hops} Hüpfer, ${jumps} versetzt, ${tally.lost - start.lost} ohne Weg`);
  for (const line of [...stuck, ...moves].slice(0, 12)) console.warn(`[KAW] ${line}`);
  ok(done >= 24, `Nur ${done} Wege geschafft`);
  ok(!stuck.length, `${stuck.length}-mal blieb jemand an einer Kante hängen`);
  ok(hops + jumps <= 2, `${hops + jumps}-mal musste jemand versetzt werden`);
  for (const one of folk) stopWalk(one), one.remove();
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 6} ${at.z + 16} air`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 80 });

// Auf Schnee steht man ein wenig höher: Unter Ästen, die zwei Blöcke über dem Boden hängen, passt dann keiner mehr hindurch. Sechs Leute müssen darum herum gehen.
probe("walk_schnee", async ({ ok, equal, player, dimension, at, wait }) => {
  await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 12, z: at.z + 0.5 } });
  for (let x = -10; x <= 10; x++) {
    for (let z = -10; z <= 10; z++) {
      dimension.runCommand(`setblock ${at.x + x} ${at.y} ${at.z + z} snow_layer ["height"=${(x * x + z) & 1}]`);
      if (Math.abs(x) < 2 && z < 7) dimension.runCommand(`setblock ${at.x + x} ${at.y + 2} ${at.z + z} spruce_leaves ["persistent_bit"=true]`);
    }
  }
  for (let x = -10; x <= 10; x++) for (let z = -10; z <= 10; z++) for (let y = -1; y < 4; y++) changed(dimension, { x: at.x + x, y: at.y + y, z: at.z + z });
  await wait(110);
  const runs = [-8, -5, -2, 1, 4, 6].map(z => ({ entity: dimension.spawnEntity(CITIZEN, { x: at.x - 7.5, y: at.y + 0.3, z: at.z + z + 0.5 }), to: { x: at.x + 7, y: at.y, z: at.z + z }, still: 0, stuck: 0, there: false }));
  for (const { entity } of runs) lead(entity);
  const begun = system.currentTick;
  while (system.currentTick - begun < 500 && runs.some(run => !run.there)) {
    for (const run of runs) {
      if (run.there) continue;
      const result = walkTo(run.entity, run.to, { speed: WALK, reach: 1.2, jump: false }), p = run.entity.location;
      if (result === "there") run.there = true;
      else if (!run.at || !walking(run.entity) || course(run.entity)?.pending || Math.hypot(p.x - run.at.x, p.z - run.at.z) > 0.2) [run.at, run.still] = [p, 0];
      else if (++run.still === 20) run.stuck++;
    }
    await wait(2);
  }
  equal(runs.filter(run => run.there).length, 6, "Kommen auf Schnee um die Äste herum an");
  equal(runs.reduce((n, run) => n + run.stuck, 0), 0, "Bleiben unter den Ästen hängen");
  ok(system.currentTick - begun < 400, `Der Umweg dauerte ${system.currentTick - begun} Ticks`);
  for (const { entity } of runs) {
    stopWalk(entity);
    entity.remove();
  }
}, { seconds: 45 });
