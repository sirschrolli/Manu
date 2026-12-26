// Leistung alles Lebendigen, Teil 3: Was kostet ein Wesen je Art? Je vierzig auf dem Platz, drei Spieler dabei – erst im Kreativmodus (niemand greift an),
// die Angriffslustigen danach noch einmal gegen Spieler im Überlebensmodus. Die Rechenzeit misst tools/auslastung.py von außen („RECHENZEIT Wesen …“).
//   SCHWACH=50 LAST=1 BETA=1 TESTS=lebendig_wesen … 1500
import { EntityTypes } from "@minecraft/server";
import { stage, steel } from "../lib/boss.js";
import { measure, phase, quiet } from "../lib/messung.js";
import { probe } from "../lib/probe.js";

const CALM = ["minecraft:zombie", "minecraft:villager_v2", "minecraft:cow", "minecraft:wolf", "minecraft:pillager", "villager", "citizen", "umbrer", "umbrer_guard", "fairy", "mermaid", "traveler", "realm_footman", "realm_archer", "realm_knight", "realm_lord", "bandit", "bandit_archer", "knight", "archer", "fox", "deer", "bear", "wild_boar", "goat",
  "rabbit", "owl", "raven", "carrier_pigeon", "butterfly", "goose", "flamingo", "griffin", "mammoth", "snow_leopard", "bloodhound", "camel", "truffle_pig", "werewolf", "cave_troll", "kobold", "lindworm", "yeti", "centaur", "mire_shambler", "mire_snapper", "will_o_wisp",
  "basilisk", "mimic", "distortling", "shade_stalker", "ash_wraith", "ember_wyrm", "rift_hound", "chorus_maw", "warhorse", "fire_dragon", "fire_dragon_boss", "glimmer_moth", "cattle", "sheep", "chicken", "village_ghost", "spiderling", "crypt_crawler", "thorn_wight", "seat", "schlangenglied"];
const WILD = ["minecraft:zombie", "minecraft:skeleton", "minecraft:spider", "minecraft:pillager", "bandit", "bandit_archer", "werewolf", "cave_troll", "kobold", "lindworm", "yeti", "mire_shambler", "distortling", "shade_stalker", "ash_wraith", "rift_hound", "crypt_crawler", "thorn_wight", "ember_salamander", "stone_statue", "clockwork_soldier"];
const full = name => (name.includes(":") ? name : `kingdomsatwar:${name}`);

probe("Lebendig: Wesen", async ({ ok, player, dimension, wait }) => {
  quiet(0, 400);
  const place = await stage(dimension, { x: 0, y: 230, z: 400, size: 26 }), { at } = place, people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Held${i + 1}`, at: { x: at.x + 3 * Math.cos(i * 2.1), y: at.y, z: at.z + 3 * Math.sin(i * 2.1) } })).me);
  const bodies = people.map(steel), back = () => people.forEach((me, i) => {
    bodies[i].heal();
    if (Math.hypot(me.location.x - at.x, me.location.z - at.z) > 14 || Math.abs(me.location.y - at.y) > 8) me.teleport({ x: at.x + 3 * Math.cos(i * 2.1), y: at.y, z: at.z + 3 * Math.sin(i * 2.1) });
  });
  const gone = () => dimension.getEntities({ location: at, maxDistance: 70, excludeTypes: ["minecraft:player"] }).forEach(e => e.remove());
  const mode = which => people.forEach(me => me.setGameMode(which));
  for (const [how, set, names] of [["ruhig", "Creative", CALM], ["im Kampf", "Survival", WILD]]) {
    mode(set);
    await wait(40);
    await measure(`Wesen keine ${how}`, { wait, seconds: 10, counting: 0, profile: 0, each: back });
    for (const name of names) {
      const id = full(name);
      if (!EntityTypes.get(id)) {
        console.warn(`[KAW] ${id} gibt es nicht`);
        continue;
      }
      let n = 0;
      for (let i = 0; i < 40; i++) {
        const a = i / 40 * Math.PI * 2, r = 8 + i % 4 * 3;
        try {
          dimension.spawnEntity(id, { x: at.x + Math.cos(a) * r, y: at.y + 0.2, z: at.z + Math.sin(a) * r });
          n++;
        } catch (error) {
          console.warn(`[KAW] ${id}: ${error}`);
          break;
        }
      }
      if (!n) continue;
      await wait(60);
      await measure(`Wesen ${name} ${how}`, { wait, seconds: 10, counting: 0, profile: 0, each: back });
      gone();
      await wait(8);
    }
  }
  phase("Ende");
  ok(true, "gemessen");
  place.clean();
}, { seconds: 1700 });
