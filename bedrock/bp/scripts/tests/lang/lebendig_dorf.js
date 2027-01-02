// Was in einem Dorf kostet wie viel? Erst alles, dann fehlt nacheinander das Liegende, die Wachen, die Bewohner und alles übrige Lebendige; was dann noch bleibt,
// kosten die Blöcke. Die Rechenzeit misst tools/auslastung.py von außen, je PHASE.   LAST=1 BETA=1 TESTS=lebendig_dorf … 600
import { world } from "@minecraft/server";
import { measure, phase } from "../lib/messung.js";
import { stay } from "../lib/ortschaft.js";
import { probe } from "../lib/probe.js";

const short = { seconds: 20, counting: 0, profile: 0 };
probe("Lebendig: Dorf", async ({ ok, player, wait }) => {
  const people = [];
  for (let i = 0; i < 3; i++) people.push((await player({ name: `Gast${i + 1}`, mode: "Creative" })).me);
  world.setAbsoluteTime(24000 * 30 + 3000);
  await wait(60);
  await measure("leer (drei Spieler)", { wait, ...short });
  const found = await stay("village_timber", people, wait, async () => {
    const { dimension } = people[0], everything = () => dimension.getEntities({ excludeTypes: ["minecraft:player"] });
    await measure("Dorf mit allem", { wait, ...short });
    for (const [name, gone] of [["ohne Liegendes", e => e.typeId === "minecraft:item"], ["ohne Golem", e => e.typeId === "minecraft:iron_golem"], ["ohne Wachen", e => /swordsman|archer|knight|shieldbearer|spearman|crossbowman|golem/.test(e.typeId)],
      ["ohne Bewohner", e => e.typeId === "kingdomsatwar:villager"], ["ohne alles Lebendige", () => true]]) {
      const drop = () => everything().filter(gone).forEach(e => e.remove());
      drop();
      await wait(40);
      await measure(`Dorf ${name}`, { wait, ...short, each: drop });
    }
  });
  ok(found, "kein Dorf");
  phase("Ende");
}, { seconds: 700 });
