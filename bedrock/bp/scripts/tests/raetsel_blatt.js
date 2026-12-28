// Die Rätselkarte als gemaltes Blatt (tools/kaw/riddle_ui.py): was in jedem Stand auf welchem Platz steht – und seine Formulardaten fürs Nachzeichnen
// (tools/fenster.py PAKET PROTOKOLL ZIEL).
import { EquipmentSlot, ItemStack } from "@minecraft/server";
import { pretendDevice } from "../core/device.js";
import { decides } from "../core/menu.js";
import { LEAF, PAGES } from "../data/windows.js";
import { MAP, open as unroll, TREASURE } from "../story/riddle.js";
import { open, scene } from "./lib/augen.js";
import { probe } from "./lib/probe.js";

probe("Blatt der Rätselkarte", async ({ equal, player, at, wait }) => {
  const { me } = await player({ name: "Annika" });
  const gear = me.getComponent("minecraft:equippable");
  open();
  pretendDevice(me, "KeyboardAndMouse");
  let seen;
  decides(me, window => void (seen = window));
  /** Das Blatt mit `found` gelösten Hinweisen; `near`: Sie steht am nächsten Ziel und löst ihn beim Lesen. Gibt je Platz, was dort steht. */
  const show = async (title, found, near) => {
    const clue = (mark, i, more) => ({ mark, direction: [1, 7, 0][i], steps: [170, 140, 12][i], verse: i % 2, ...(near && i === found ? { x: Math.floor(at.x), z: Math.floor(at.z) } : { x: at.x + 900, z: at.z + 900 }), y: at.y, ...more });
    const map = new ItemStack(MAP), clues = [clue("cairn", 0), clue("lantern", 1), clue(TREASURE, 2, { sign: "x" })];
    map.setDynamicProperty("kaw:riddle", JSON.stringify({ start: { x: at.x - 300, y: at.y, z: at.z }, found, clues }));
    gear.setEquipment(EquipmentSlot.Mainhand, map);
    await wait(3);
    scene(title);
    seen = undefined;
    await unroll(me);
    const text = place => JSON.stringify(seen?.buttons[place]?.ready ?? ""), filled = from => [0, 1, 2].filter(i => text(from + i) !== "\"\"");
    return { page: seen?.page, old: filled(LEAF.old), now: filled(LEAF.now), verse: filled(LEAF.verse), hidden: filled(LEAF.hidden), stamp: text(LEAF.stamp).includes(".solved"), hint: text(LEAF.hint).includes(".hint"), text };
  };
  const sheet = (old, now, verse, hidden, solved) => ({ page: PAGES.riddle, old, now, verse, hidden, stamp: solved, hint: !solved });
  const bare = ({ text: _, ...rest }) => rest;
  const first = await show("eben entrollt", 0);
  equal(bare(first), sheet([], [], [0], [0], false), "der erste Vers, die beiden anderen verblasst");
  equal(["way.first", "dir.1", "verse.cairn.0"].filter(key => !first.text(LEAF.verse).includes(`riddle.kingdomsatwar.${key}`)), [], "er sagt, wohin");
  equal([0, 1, 2, 3].map(i => first.text(LEAF.rose + i).match(/compass\.(\w+)/)?.[1]), ["north", "south", "west", "east"], "die Windrose nennt die Himmelsgegenden der Verse");
  equal(first.text(LEAF.start).includes("kaw.riddle.start"), true, "unten steht, wo sie entrollt wurde");
  const second = await show("am ersten Ziel gelesen", 0, true);
  equal(bare(second), sheet([], [0], [1], [1], false), "der eben gelöste ist abgehakt und hervorgehoben, der nächste Vers steht da");
  equal(["riddle.kingdomsatwar.from.cairn", "kaw.riddle.verse.lantern.1"].filter(key => !second.text(LEAF.verse + 1).includes(key)), [], "er geht vom letzten Wahrzeichen aus");
  equal(bare(await show("zwei gelöst, unterwegs", 2)), sheet([0, 1], [], [2], [], false), "der letzte Vers, nichts mehr verblasst");
  equal(bare(await show("am Schatz gelesen", 2, true)), sheet([0, 1], [2], [], [], true), "gehoben: der Stempel statt des Rats");
  gear.setEquipment(EquipmentSlot.Mainhand, undefined);
}, { seconds: 30 });
