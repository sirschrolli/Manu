// Nur der Kampf gegen den Blitzdrachen, dreimal hintereinander, für den Vergleich zweier Fassungen auf demselben Rechner. Vor jedem Durchgang ruht der Bauhof; setzt
// er trotzdem etwas, steht es in der Zeile „je Sekunde“ (StructureManager.place), und der Durchgang zählt nicht.   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_drache … 420
import { allBosses } from "../../boss/core/index.js";
import { stage, steel } from "../lib/boss.js";
import { measure, phase, quiet, resting } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

probe("Lebendig: Drache", async ({ ok, player, dimension, wait }) => {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 34 }), { at } = place, people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Held${i + 1}`, at: { x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) } })).me);
  const bodies = people.map(steel), circle = () => {
    bodies.forEach(body => body.heal());
    people.forEach((one, i) => Math.hypot(one.location.x - at.x, one.location.z - at.z) > 26 && one.teleport({ x: at.x + 9 * Math.cos(i * 2.1), y: at.y, z: at.z + 9 * Math.sin(i * 2.1) }));
  };
  for (let round = 1; round <= 3; round++) {
    console.warn(`[KAW] Bauhof ruht nach ${await resting(wait, 3000)} s`);
    circle();
    const e = dimension.spawnEntity("kingdomsatwar:lightning_dragon_boss", at);
    await wait(5);
    const boss = allBosses().find(b => b.entity.id === e.id);
    if (!ok(boss, "kein Boss")) break;
    if (boss.state === "sleep") boss.awaken();
    for (let i = 0; i < 60 && !boss.fighting; i++) await wait(5);
    boss.phase = 3;
    await measure(`Drache ${round}`, { wait, seconds: 20, counting: 10, profile: 0, each: circle });
    if (boss.valid) boss.leave();
    dimension.getEntities({ location: at, maxDistance: 60, excludeTypes: ["minecraft:player"] }).forEach(other => other.remove());
    await wait(40);
  }
  phase("Ende");
  place.clean();
}, { seconds: 400 });
