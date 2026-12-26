// Holpriges Land für Fußgänger: Stufen, halbe Blöcke, Treppen, Zaunstücke, Hecken, Löcher, ein Bach, ein Weg mit Tor – und zwölf Leute, die kreuz und quer
// darüber laufen. Wer zwei Sekunden auf der Stelle tritt, während er gehen soll, hängt. (tests/walk_kanten.js, tests/lang/kanten_oft.js)
import { system } from "@minecraft/server";
import { lead } from "../../core/mind.js";
import { WALK, changed, course, standNear, standable, stopWalk, tally, trouble, walkTo, walking } from "../../core/walk.js";

const CITIZEN = "kingdomsatwar:citizen", R = 14;
/** Immer dieselbe Landschaft (ein kleiner Zufall mit festem Anfang). */
function dice(seed) {
  let s = seed;
  return () => (s = (s * 1103515245 + 12345) % 2147483648) / 2147483648;
}

/** Baut die Landschaft; gibt zurück, wo man auf ihr stehen kann (jedes Mal woanders). */
export async function rough({ player, dimension, at, wait }) {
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
  // Die Wegsuche weiß noch fünf Sekunden lang, was hier vorher stand (nämlich nichts): Ohne Bescheid stellte `spot` die ersten Leute mitten in die Erde (gefunden
  // von be_siedlung: siebenmal „hängt“ auf y 120, wo das Land zwei Blöcke hoch ist)
  for (let x = -R - 1; x <= R + 1; x++) for (let z = -R - 1; z <= R + 1; z++) for (let y = -1; y <= 7; y++) changed(dimension, { x: at.x + x, y: at.y + y, z: at.z + z });
  await wait(10);
  const spot = () => {
    for (let i = 0; i < 60; i++) {
      const x = Math.floor(Math.random() * (2 * R - 1)) - R + 1, z = Math.floor(Math.random() * (2 * R - 1)) - R + 1, found = standNear(dimension, { x: at.x + x, y: at.y + height(x, z), z: at.z + z }, { to: 1, up: 2, down: 2 });
      if (found && standable(dimension, found)) return found;
    }
    return { x: at.x + 0.5, y: at.y + 4, z: at.z + 0.5 };
  };
  return {
    spot,
    clear() {
      dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 6} ${at.z + 16} air`);
      me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    },
  };
}

/** Zwölf Leute gehen `ticks` lang umher: { done, stuck, moves, hops, jumps, lost, searches, waited } */
export async function crowd({ dimension, wait }, spot, ticks = 700) {
  const folk = Array.from({ length: 12 }, () => dimension.spawnEntity(CITIZEN, spot()));
  folk.forEach(one => lead(one));
  const start = { ...tally }, moves = [];
  trouble.tell = (walk, what) => moves.push(`${what} bei ${walk.entity.location.x.toFixed(1)} ${walk.entity.location.y.toFixed(1)} ${walk.entity.location.z.toFixed(1)} nach ${walk.to.x} ${walk.to.y} ${walk.to.z}, erreichbar ${walk.reached}`);
  const runs = folk.map(entity => ({ entity, to: spot(), at: entity.location, still: 0, done: 0 })), stuck = [];
  const begun = system.currentTick;
  while (system.currentTick - begun < ticks) {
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
  const since = Object.fromEntries(Object.entries(tally).map(([key, n]) => [key, n - start[key]]));
  for (const one of folk) stopWalk(one), one.remove();
  return { ...since, done: runs.reduce((n, run) => n + run.done, 0), stuck, moves };
}
