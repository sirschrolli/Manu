// Zwei Fallen auf langen geraden Strecken: eine Mauerecke gleich neben der Linie (wer schräg auf sie zuläuft, bleibt mit der Schulter hängen) und Leute,
// die mitten im Weg stehen. Beides muss schnell vorbei sein: Niemand darf länger als eine Sekunde auf der Stelle treten.
import { system } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { around } from "./lib/umgebung.js";
import { lead } from "../core/mind.js";
import { STROLL, WALK, course, stopWalk, tally, walkTo } from "../core/walk.js";

const CITIZEN = "kingdomsatwar:citizen", say = text => console.warn(`[KAW] ${text}`);

probe("walk_ecken", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  const X = at.x - 15, Y = at.y, Z = at.z - 15, wall = (x, z, high = 2) => {
    for (let y = 0; y < high; y++) dimension.setBlockType({ x: X + x, y: Y + y, z: Z + z }, "minecraft:stone_bricks");
  };
  const spot = (x, z) => ({ x: X + x, y: Y, z: Z + z }), lanes = [], statues = [];
  // Ecken: ein Pfeiler links oder rechts der Linie, der Läufer beginnt ein Stück daneben
  for (let i = 0; i < 8; i++) {
    const z = 1 + i * 2, side = i % 2 ? 1 : -1, off = 0.12 * (i >> 1);
    wall(8, z + (side > 0 ? 1 : 0));
    lanes.push({ name: `Ecke ${i}`, from: spot(3 + (i % 3) * 0.3, z + 1 + side * (0.2 - off)), to: spot(26.5, z + 1 - side * (0.5 + 0.25 * (i % 3))) });
  }
  // Leute: einer, zwei nebeneinander, drei hintereinander mitten im Weg; einer in einem Gang, der drei Blöcke breit ist
  for (const [name, z, crowd] of [["Einer", 19.5, [[12, 0]]], ["Zwei", 22.5, [[12, -0.4], [12, 0.4]]], ["Drei", 25.5, [[10, 0], [12, 0.1], [14, -0.1]]]]) {
    lanes.push({ name, from: spot(3.5, z), to: spot(26.5, z) });
    for (const [x, dz] of crowd) statues.push(dimension.spawnEntity(CITIZEN, spot(x, z + dz)));
  }
  for (let x = 6; x < 20; x++) wall(x, 27), wall(x, 31);
  lanes.push({ name: "Gang", from: spot(3.5, 29.5), to: spot(26.5, 29.5), speed: STROLL });
  statues.push(dimension.spawnEntity(CITIZEN, spot(13, 29.5)));
  for (const one of lanes) one.entity = dimension.spawnEntity(CITIZEN, one.from), one.still = 0, one.worst = 0;
  for (const one of [...statues, ...lanes.map(l => l.entity)]) lead(one);
  await wait(15);
  const start = system.currentTick;
  for (const one of lanes) one.at = one.entity.location;
  while (lanes.some(l => !l.done) && system.currentTick - start < 420) {
    for (const one of lanes) {
      if (one.done) continue;
      if (walkTo(one.entity, one.to, { speed: one.speed ?? WALK, reach: 0.6 }) === "there") {
        one.done = system.currentTick - start;
        continue;
      }
      const p = one.entity.location;
      if (course(one.entity)?.pending || Math.hypot(p.x - one.at.x, p.z - one.at.z) > 0.25) one.at = p, one.still = 0;
      else if ((one.still += 2) > one.worst) one.worst = one.still, one.still === 24 && (one.where = `bei ${(p.x - X).toFixed(1)} ${(p.z - Z).toFixed(1)}, ${around(one.entity, 1)}`);
    }
    await wait(2);
  }
  for (const { name, done, worst, where } of lanes) {
    say(`${name}: ${done ? `da nach ${done} Ticks` : "nicht da"}, längstens ${worst} Ticks auf der Stelle${where ? ` ${where}` : ""}`);
    ok(done, `${name}: nicht angekommen`);
    ok(worst <= 24, `${name}: ${worst} Ticks auf der Stelle getreten`);
  }
  say(JSON.stringify(tally));
  for (const one of [...statues, ...lanes.map(l => l.entity)]) stopWalk(one), one.remove();
  dimension.runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 3} ${at.z + 16} air`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
}, { seconds: 45 });
