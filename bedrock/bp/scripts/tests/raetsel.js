// Die Rätselkarte: erwachen, zwei Wahrzeichen und ein Schatz in der wirklichen Welt, jedes am Ziel gelesen; alle Formen stehen fest auf dem Boden.
import { EquipmentSlot, ItemStack } from "@minecraft/server";
import { on } from "../core/bus.js";
import { wet } from "../story/ambush.js";
import { build, huntOf, MAP, mapOf, MARKS, open, read, sheet, STEPS, STONE, TREASURE } from "../story/riddle.js";
import { answers, probe } from "./lib/probe.js";
import { awake } from "./lib/wach.js";

probe("Rätselkarte", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me: anna } = await player({ name: "Annika", mode: "Creative" });
  const gear = anna.getComponent("minecraft:equippable"), heard = [];
  on("feat", ({ id }) => heard.push(id));
  /** Alle Blöcke dieser Art rings um einen Ort. */
  const near = ({ x, y, z }, id, r = 6) => {
    const found = [];
    for (let dx = -r; dx <= r; dx++) for (let dz = -r; dz <= r; dz++) for (let dy = -4; dy <= 9; dy++) if (dimension.getBlock({ x: x + dx, y: y + dy, z: z + dz })?.typeId === id) found.push({ x: x + dx, y: y + dy, z: z + dz });
    return found;
  };

  // --- jede Form einmal auf der Platte
  for (const [mark, sign] of [...MARKS.map(name => [name]), [TREASURE, "x"], [TREASURE]]) {
    build(dimension, { mark, sign, x: at.x, y: at.y, z: at.z });
    await wait(2);
    const stones = near(at, STONE);
    if (mark !== TREASURE) equal(stones.length, 1, `${mark}: ein Rätselstein`);
    else {
      const [chest] = near(at, "minecraft:chest"), filled = chest && Array.from({ length: 27 }, (_, i) => dimension.getBlock(chest).getComponent("minecraft:inventory").container.getItem(i)).filter(Boolean).length;
      ok(chest?.y === at.y - 3 && filled > 0, `die Truhe liegt zwei Spaten tief, ${filled} Dinge darin`);
      const { x, y, z } = at, earth = near(at, "minecraft:coarse_dirt").map(p => [p.x - Math.floor(x), p.y - Math.floor(y), p.z - Math.floor(z)]);
      if (sign) equal(earth, [[-1, -1, -1], [-1, -1, 1], [0, -1, 0], [1, -1, -1], [1, -1, 1]], "ein X aus grober Erde");
      else equal(earth.length, 8, "eine angefangene Jagd von 1.0.12: ein Ring");
      // Die Karte spricht von dem, was dort liegt
      const clue = { mark, sign, direction: 0, steps: 9, verse: 0 }, text = JSON.stringify(sheet(anna, { hunt: { start: at, found: 1, clues: [{ ...clue, mark: "lantern" }, clue] } }));
      ok(text.includes(sign ? "\"riddle.kingdomsatwar.verse.treasure.0" : "\"kaw.riddle.verse.treasure.0") && text.includes("kaw.riddle.from.lantern"), `der Vers zum ${sign ? "X" : "Ring"}`);
    }
    for (let dy = -4; dy <= 12; dy++) dimension.runCommand(`fill ${at.x - 8} ${at.y + dy} ${at.z - 8} ${at.x + 8} ${at.y + dy} ${at.z + 8} ${dy === -1 ? "stone" : "air"}`);
    await wait(1);
  }

  // --- mitten im Meer findet sich kein Weg, die Karte bleibt stumm und unverbraucht
  gear.setEquipment(EquipmentSlot.Mainhand, new ItemStack(MAP));
  // (nur, wenn auch ringsum keins ist: Sonst erwacht sie, und ihr Blatt wartet auf eine Antwort)
  const sea = Array.from({ length: 8 }, (_, i) => i * Math.PI / 4).every(turn => [120, 165, 210].every(far => wet(dimension, { x: at.x + Math.sin(turn) * far, z: at.z - Math.cos(turn) * far })));
  if (sea) {
    await open(anna);
    ok(!huntOf(mapOf(anna)), "über dem Meer bleibt sie stumm");
  }
  // --- an Land erwacht sie
  const land = ["plains", "forest", "savanna", "taiga"].map(id => dimension.calculateClosestBiomeFromSeed({ x: 0, y: 64, z: 0 }, `minecraft:${id}`, { boundingSize: { x: 4096, y: 128, z: 4096 } })).find(Boolean);
  if (!ok(land, "irgendwo ist Land")) return;
  anna.teleport({ x: land.x + 0.5, y: 140, z: land.z + 0.5 });
  await wait(20);
  const from = Date.now();
  answers(anna, []);
  await open(anna);
  const { hunt } = { hunt: huntOf(mapOf(anna)) };
  ok(hunt, `erwacht nach ${Math.round((Date.now() - from) / 100) / 10} s`);
  if (!hunt) return;
  console.warn(`[KAW] Rätselkarte: erwacht nach ${Math.round((Date.now() - from) / 100) / 10} s: ${hunt.clues.map(clue => `${clue.mark} ${clue.steps} Richtung ${clue.direction}`).join(", ")}`);
  equal(hunt.clues.map(clue => clue.mark === TREASURE), [false, false, true], "zwei Wahrzeichen, dann der Schatz");
  ok(hunt.clues[0].mark !== hunt.clues[1].mark, "zwei verschiedene");
  ok(hunt.clues.every((clue, i) => clue.steps >= STEPS[i][0] - 9 && clue.steps <= STEPS[i][1]), `Schritte ${hunt.clues.map(clue => clue.steps)}`);
  ok(hunt.clues[2].direction % 2 === 0, "der Schatz liegt in einer Hauptrichtung");
  equal((await read(anna)).now, undefined, "am falschen Ort bleibt der nächste Vers verborgen");
  ok(JSON.stringify(sheet(anna, { hunt })).includes("riddle.kingdomsatwar.hidden"), "die übrigen Verse sind verblasst");

  // --- von Ziel zu Ziel (ein Probenspieler lädt kein Land: Ohne ein eigenes Ladegebiet sähe er nur, was vom Bauen zufällig noch geladen ist)
  const go = awake(anna, 2);
  for (const [i, clue] of hunt.clues.entries()) {
    await go({ x: clue.x + 0.5, y: clue.y + 6, z: clue.z + 0.5 });
    // (kommt das Land beim ersten Mal nicht an, versucht es der Bauhof nach zwanzig Sekunden noch einmal: world/load.js)
    for (let k = 0; k < 220; k++) {
      await wait(5);
      try {
        if (near(clue, clue.mark === TREASURE ? "minecraft:chest" : STONE).length) break;
      } catch {
        // lädt noch
      }
    }
    const found = near(clue, clue.mark === TREASURE ? "minecraft:chest" : STONE);
    ok(found.length === 1, `${clue.mark} steht (${found.length})`);
    anna.teleport({ x: clue.x + 1.5, y: clue.y + 0.2, z: clue.z + 2.5 });
    await wait(3);
    const told = await read(anna);
    equal([told?.now, huntOf(mapOf(anna)).found], [i, i + 1], `Hinweis ${i + 1} gelöst`);
  }
  go.end();
  equal(heard, ["adventure/riddle_treasure"], "des Rätsels Lösung");
  equal((await read(anna)).now, undefined, "danach schweigt sie");
}, { seconds: 200 });
