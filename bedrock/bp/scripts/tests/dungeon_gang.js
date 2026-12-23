// Ein Dungeon von Anfang bis Ende, zu Fuß. Welche Art drankommt, sagt der Samen der Welt (SAMEN=7: das Uhrwerk); SAMEN=9 und Ziffern dahinter spielt
// mehrere nacheinander (SAMEN=90123: Gruft, Schmiede, Eis, Versunkenes).
import { world } from "@minecraft/server";
import { on } from "../core/bus.js";
import { DungeonPlan_Kind as Kind, DungeonRealm } from "../dungeon/generated/plan.js";
import { marked } from "../dungeon/loot.js";
import { forget } from "../dungeon/record.js";
import { THEMES } from "../dungeon/theme.js";
import { play, until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const told = [];
on("dungeon_entered", e => told.push(`entered ${e.theme}`));
on("dungeon_cleared", e => told.push(`cleared ${e.theme} ${e.floors}`));

world.afterEvents.worldLoad.subscribe(() => {
  const seed = world.seed, themes = /^9\d+$/.test(seed) ? [...seed.slice(1)].map(n => THEMES[n % 8]) : [THEMES[Math.abs(Number(seed) || 0) % 8]];
  for (const theme of themes) {
    probe(`Dungeon ${theme}`, async tools => {
      const { ok, equal, player, wait } = tools, { me } = await player();
      told.length = 0;
      const { dungeon, home } = await play(tools, me, theme);
      if (!home) return forget(dungeon);
      equal(told, [`entered ${theme}`, `cleared ${theme} ${dungeon.plan.floors}`], "Ansagen");
      // Schatzkammer: Truhen gefüllt und gezeichnet, das helle Tor führt heim
      const vault = dungeon.plan.first(Kind.VAULT), { corner, dimension } = dungeon, chests = [];
      let exit;
      for (let x = vault.i0 * 14; x <= vault.i0 * 14 + 14; x++) for (let z = vault.j0 * 14; z <= vault.j0 * 14 + 14; z++) for (let y = 0; y < 5; y++) {
        const block = dimension.getBlock({ x: corner.x + x, y: DungeonRealm.floorY(vault.floor) + y, z: corner.z + z });
        if (block?.typeId === "minecraft:chest") chests.push(block.getComponent("minecraft:inventory").container);
        if (block?.typeId === "kingdomsatwar:dungeon_exit") exit ??= block.location;
      }
      ok(chests.length >= 1, "keine Truhe in der Schatzkammer");
      const stacks = chests.map(c => Array.from({ length: c.size }, (_, i) => c.getItem(i)).filter(s => s));
      ok(stacks.every(list => list.length && list.every(marked)), `Truhen: ${stacks.map(l => `${l.length}/${l.filter(marked).length}`).join(" ")}`);
      if (stacks[0]?.[0]) me.getComponent("minecraft:inventory").container.setItem(3, stacks[0][0]);
      await wait(45);
      if (!ok(exit, "kein helles Tor")) return forget(dungeon);
      me.teleport({ x: exit.x + 0.5, y: exit.y, z: exit.z + 0.5 });
      ok(await until(() => me.dimension.id === "minecraft:overworld", 200), "das Tor führt nicht heim");
      await wait(10);
      ok(Math.hypot(me.location.x - home.x, me.location.z - home.z) < 1.5, `nicht am alten Ort: ${me.location.x.toFixed(1)} ${me.location.z.toFixed(1)}`);
      const mine = me.getComponent("minecraft:inventory").container.getItem(3);
      ok(mine && !marked(mine), "die Beute gehört ihm nicht");
      forget(dungeon);
    }, { seconds: 150 });
  }
});
