// Was kosten unsere Wesen den Server, auch ganz ohne Script? Je Art vierzig Stück auf einer Platte mit Mauer, dazu ein Spieler, der sie anlockt.
// LAST=1 TESTS=wesenlast … 700     (die Rechenzeit je Lage misst tools/auslastung.py von außen; Vergleich: Zombie, Kuh, Dorfbewohner von Minecraft)
import { EntityTypes, system, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";

const phase = name => console.warn(`[KAW] PHASE ${name}`), say = text => console.warn(`[KAW] MESS ${text}`), COUNT = 40;
const KINDS = ["minecraft:zombie", "minecraft:skeleton", "minecraft:cow", "minecraft:villager_v2", ...("bandit bandit_archer cave_troll bear deer goat fox goose rabbit owl butterfly werewolf rime_wolf crypt_crawler bone_caller "
  + "ice_spider shroom_walker clockwork_soldier kobold wildcat lindworm griffin will_o_wisp basilisk soldier archer pikeman citizen settler raven horse_rider shade_stalker").split(" ").map(id => `kingdomsatwar:${id}`)];

probe("Wesenlast", async ({ ok, player, dimension, at, wait }) => {
  const { me } = await player({ name: "Köder" });
  me.addEffect("resistance", 99999, { amplifier: 5, showParticles: false });
  me.addEffect("regeneration", 99999, { amplifier: 5, showParticles: false });
  for (const [x0, z0, x1, z1] of [[-16, -16, 16, -16], [-16, 16, 16, 16], [-16, -16, -16, 16], [16, -16, 16, 16]]) dimension.runCommand(`fill ${at.x + x0} ${at.y} ${at.z + z0} ${at.x + x1} ${at.y + 5} ${at.z + z1} glass`);
  await wait(60);
  const clear = () => {
    for (const e of dimension.getEntities({ location: at, maxDistance: 60 })) if (e.typeId !== "minecraft:player") e.remove();
  };
  phase("leer");
  await wait(200);
  phase("Pause");
  const all = new Set(EntityTypes.getAll().map(t => t.id)), kinds = KINDS.filter(id => all.has(id));
  say(`${kinds.length} Arten; gibt es nicht: ${KINDS.filter(id => !all.has(id)).join(", ") || "–"}`);
  for (const id of kinds) {
    clear();
    me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 0.5 });
    let there = 0;
    for (let i = 0; i < COUNT; i++) {
      const a = (i / COUNT) * Math.PI * 2, r = 6 + (i % 3) * 3;
      try {
        dimension.spawnEntity(id, { x: at.x + 0.5 + Math.cos(a) * r, y: at.y + 0.1, z: at.z + 0.5 + Math.sin(a) * r }, { initialPersistence: true });
        there++;
      } catch (error) {
        say(`${id}: ${error}`);
        break;
      }
    }
    await wait(60);
    phase(id.split(":")[1]);
    const start = Date.now(), tick = system.currentTick;
    await wait(200);
    const took = Date.now() - start;
    phase("Pause");
    say(`${id}: ${there} gesetzt, ${dimension.getEntities({ type: id, location: at, maxDistance: 60 }).length} danach noch da, ${(took / (system.currentTick - tick)).toFixed(1)} ms je Tick`);
  }
  clear();
  world.getDimension("overworld").runCommand(`fill ${at.x - 16} ${at.y} ${at.z - 16} ${at.x + 16} ${at.y + 5} ${at.z + 16} air`);
  ok(kinds.length > 20, "gemessen");
}, { seconds: 680 });
