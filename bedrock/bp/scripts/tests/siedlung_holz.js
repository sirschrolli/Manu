// Findet der Holzfäller seinen Baum, in welcher Hütte er auch wohnt? Jede ist selbst aus Stämmen und Balken gebaut und hat Holzstapel daneben: Die sieht er sich mit an, und im zweiten Entwurf
// sind es so viele, dass er früher gar nicht mehr bis zu den Bäumen kam. (Welche Eichen in einer ganzen Siedlung er fällen darf und findet: lang/siedlung_baeume.js.)
import { world } from "@minecraft/server";
import { job } from "../core/time.js";
import { bodyOfPerson, spawnCitizen } from "../town/citizens.js";
import { findTree, grow } from "../town/jobs/lumberjack.js";
import { bounds, designs } from "../town/plans.js";
import { today } from "../town/state.js";
import { probe } from "./lib/probe.js";
import { endTown, newTown, raise } from "./lib/siedlung.js";

probe("siedlung_holz", async ({ equal, ok, player, dimension, at, wait }) => {
  world.setTimeOfDay(1000);
  const { me } = await player({ mode: "Creative", at: { x: at.x + 0.5, y: at.y + 9, z: at.z + 0.5 } });
  dimension.runCommand(`fill ${at.x - 24} ${at.y - 1} ${at.z - 24} ${at.x + 24} ${at.y - 1} ${at.z + 24} grass_block`);
  const found = [];
  for (const d of designs("lumber_hut")) {
    const town = newTown(me, dimension, { x: at.x - 16, y: at.y, z: at.z }, "Holzhausen"), hut = await raise(town, { type: "lumber_hut", d, r: 0, at: [at.x, at.y, at.z] }, wait), box = bounds(hut);
    const tree = { x: box.x1 + 6, y: at.y, z: at.z };
    ok(grow(dimension, tree, "minecraft:oak_sapling"), `Neben Hütte ${d} wächst kein Baum`);
    const got = await new Promise(resolve => job((function* () { resolve(yield* findTree(town, hut)); })(), "Probe"));
    found.push(`${d}: ${got ? `${got.base.x - tree.x},${got.base.y - tree.y},${got.base.z - tree.z}` : "keiner"}`);
    if (d === designs("lumber_hut").at(-1)) {
      // Und er fällt ihn auch
      const man = spawnCitizen(town, "lumberjack");
      man.fed = today();
      for (let i = 0; i < 60 && dimension.getBlock(tree)?.typeId === "minecraft:oak_log"; i++) await wait(10);
      ok(dimension.getBlock(tree)?.typeId !== "minecraft:oak_log", `Der Baum steht noch: ${bodyOfPerson(man)?.doing} (${bodyOfPerson(man)?.idle})`);
    }
    endTown(town);
    for (let y = at.y; y < at.y + 16; y += 8) dimension.runCommand(`fill ${at.x - 20} ${y} ${at.z - 16} ${at.x + 20} ${y + 7} ${at.z + 16} air`);
    dimension.runCommand(`fill ${at.x - 24} ${at.y - 1} ${at.z - 24} ${at.x + 24} ${at.y - 1} ${at.z + 24} grass_block`);
    await wait(5);                                                        // (dass das Banner fort ist, erfährt die Siedlung erst einen Tick später: Da soll hier noch keine neue stehen)
  }
  equal(found, designs("lumber_hut").map(d => `${d}: 0,0,0`), "Der Baum neben jeder der Hütten, vom Holzfäller gefunden");
}, { seconds: 60 });
