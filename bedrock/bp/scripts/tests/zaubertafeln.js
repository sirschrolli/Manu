// Zaubertafeln liegen so gut wie nie in einer Truhe (Java 1.1.4: ModChestLootProvider.tablets, dort: Fix114GameTests.tablets): 0,0001 %. Die Erzmagier lassen ihre weiterhin fallen.
import { world } from "@minecraft/server";
import { probe } from "./lib/probe.js";

const CHESTS = ["chests/mage_tower_library", "chests/storm_watchtower", "chests/sunken_grotto"], MAGES = ["fire", "ice", "lightning", "nature", "earth", "water"];

probe("zaubertafeln", async ({ ok, wait }) => {
  const manager = world.getLootTableManager();
  for (const name of CHESTS) {
    const table = manager.getLootTable(name);
    if (!ok(table, `${name} fehlt`)) continue;
    let stacks = 0, tablets = 0;
    for (let i = 0; i < 1500; i++) {
      for (const stack of manager.generateLootFromTable(table) ?? []) stacks++, tablets += stack.typeId.endsWith("_spell_tablet");
      if (i % 25 === 24) await wait(1);
    }
    ok(!tablets && stacks > 1500, `${name}: ${tablets} Zaubertafeln unter ${stacks} Stapeln aus 1500 Truhen`);
  }
  // (in einem von fünf Kämpfen: unter 200 also etwa 40)
  for (const kind of MAGES) {
    const table = manager.getLootTable(`entities/${kind}_mage`);
    if (!ok(table, `Erzmagier ${kind}: keine Beute`)) continue;
    let tablets = 0;
    for (let i = 0; i < 200; i++) tablets += (manager.generateLootFromTable(table) ?? []).filter(stack => stack.typeId === `kingdomsatwar:${kind}_spell_tablet`).length;
    ok(tablets > 15 && tablets < 75, `Erzmagier ${kind}: ${tablets} Zaubertafeln aus 200 Kämpfen`);
    await wait(1);
  }
}, { seconds: 60 });
