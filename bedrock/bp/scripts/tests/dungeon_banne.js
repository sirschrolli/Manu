// Orte unter einem Bann (Labyrinth des Minotaurus, Fallentempel) und die Ebenen des Tiefen Kerkers: Auf der Probenplatte steht für die Probe je ein Eintrag im Verzeichnis der Bauwerke.
import { ItemStack } from "@minecraft/server";
import { on, ask } from "../core/bus.js";
import { level, look } from "../dungeon/depths.js";
import { mayBreak, wardAt } from "../dungeon/wards.js";
import { CELL, enter, entryAt, placeAt, strike } from "../world/places.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const feats = [];
on("feat", ({ id }) => feats.push(id));
probe("Banne und Tiefer Kerker", async ({ ok, equal, player, wait, dimension, at }) => {
  const { me } = await player(), x = Math.floor(at.x), y = Math.floor(at.y), z = Math.floor(at.z), cx = Math.floor(x / CELL), cz = Math.floor(z / CELL), before = entryAt("overworld", cx, cz)?.entry;
  const stand = kind => enter("overworld", cx, cz, { k: kind, v: 0, p: [x, y, z], s: 3 }), floor = dimension.getBlock({ x, y: y - 1, z }), torch = { x: x + 3, y, z }, web = { x: x + 4, y, z };
  dimension.setBlockType(torch, "minecraft:torch");
  dimension.setBlockType(web, "minecraft:web");
  try {
    // ---- Labyrinth
    stand("labyrinth");
    equal([placeAt(dimension, me.location)?.kind, wardAt(dimension, me.location)?.name, wardAt(dimension, { x: x + 60, y, z })?.name], ["labyrinth", "labyrinth", undefined], "Labyrinth");
    equal([mayBreak(me, floor) === true, mayBreak(me, dimension.getBlock(torch)), mayBreak(me, dimension.getBlock(web), undefined) === true, mayBreak(me, dimension.getBlock(web), new ItemStack("minecraft:iron_sword"))], [false, true, false, true], "Abbauen im Labyrinth");
    // Klingen zerschneiden Spinnweben, Hämmer, Speere, Stäbe und Keulen nicht (auch wenn sie für das Spiel als Schwert gelten)
    const cuts = id => mayBreak(me, dimension.getBlock(web), new ItemStack(`kingdomsatwar:${id}`)) === true;
    equal([["khopesh", "phase_blade", "soul_scythe"].filter(id => !cuts(id)), ["draconium_warhammer", "steel_halberd", "frost_spear", "shepherd_crook", "bog_club"].filter(cuts)], [[], []], "was eine Klinge ist");
    equal(ask("may_break", { player: me, block: floor }), false, "Druckwellen im Labyrinth");
    // auf der Mauer: Die Hecke setzt ihn in den Gang darunter
    dimension.setBlockType({ x: x + 6, y: y + 4, z: z + 6 }, "minecraft:stone");
    me.teleport({ x: x + 6.5, y: y + 5, z: z + 6.5 });
    ok(await until(() => me.location.y < y + 1, 60), `Er steht noch auf der Mauer: ${me.location.y}`);
    dimension.setBlockType({ x: x + 6, y: y + 4, z: z + 6 }, "minecraft:air");
    me.setGameMode("Creative");
    equal(mayBreak(me, floor), true, "Im Kreativmodus gilt kein Bann");
    me.setGameMode("Survival");
    // ---- Fallentempel
    stand("trap_temple");
    equal([wardAt(dimension, me.location)?.name, mayBreak(me, floor) === true, mayBreak(me, dimension.getBlock(torch))], ["trap_temple", false, true], "Fallentempel");
    // ---- Tiefer Kerker
    equal([-14, -9, -8, -23, -41, 0].map(level), [0, 0, -1, 1, 3, -1], "Ebenen des Tiefen Kerkers");
    const place = stand("deep_dungeon"), deep = { id: place.id, kind: "deep_dungeon", y: y + 41 };
    feats.length = 0;
    equal([look(me, deep), feats.includes("adventure/deep_dungeon_bottom"), look(me, { ...deep, y: y + 6 }), look(me, undefined)], [3, true, -1, undefined], "Bis auf den Grund");
  } finally {
    if (before) enter("overworld", cx, cz, before);
    else strike("overworld", cx, cz);
    for (const spot of [torch, web]) dimension.setBlockType(spot, "minecraft:air");
  }
  await wait(2);
  equal(wardAt(dimension, me.location), undefined, "danach");
}, { seconds: 40 });
