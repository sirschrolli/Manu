// Vier Spieler graben sich zur selben Zeit an vier weit entfernten Stellen in die Schattenwelt und laufen dort unten weiter: Was kostet das den Server je Tick, und was bleibt im
// Speicher der Scripts? Läuft auch gegen eine Fassung ohne worlds/depths.js (dort stehen sie auf der alten Sohle) – so vergleicht man vorher und nachher.
//   LAST=1 TESTS=tiefe_last … 600
// braucht: @minecraft/debug-utilities 1.0.0-beta
import { BlockVolume, system, world } from "@minecraft/server";
import { collectRuntimeStats } from "@minecraft/debug-utilities";
import { ask } from "../../core/bus.js";
import { withLoaded } from "../../world/load.js";
import { watch } from "../../world/pace.js";
import { realmOf } from "../../worlds/realms.js";
import { ensure, pieceOf, settled } from "../../worlds/settle.js";
import { probe } from "../lib/probe.js";

const spent = new Map();
let last = 0, gaps = [], tick = 0, own = 0, shares = [];
system.runInterval(() => {
  const now = Date.now();
  if (last) gaps.push(now - last);
  last = now;
}, 1);
/** Rechenzeit des Bauhofs je Tick, und wie viel davon auf die Tiefe geht */
watch.cost = (name, ms) => {
  spent.set(name, (spent.get(name) ?? 0) + ms);
  if (name !== "Tiefe") return;
  if (tick !== system.currentTick) {
    if (tick) shares.push(own);
    [tick, own] = [system.currentTick, 0];
  }
  own += ms;
};
const report = name => {
  gaps.sort((a, b) => a - b);
  shares.sort((a, b) => a - b);
  const at = (list, q) => list[Math.min(list.length - 1, Math.floor(list.length * q))] ?? 0, stats = collectRuntimeStats();
  console.warn(`[KAW] LAST ${name}: ${gaps.length} Ticks, Mitte ${at(gaps, 0.5)} ms, 95 % ${at(gaps, 0.95)}, 99 % ${at(gaps, 0.99)}, längster ${gaps.at(-1)}; über 60 ms ${gaps.filter(g => g > 60).length}`);
  console.warn(`[KAW] LAST ${name}: Tiefe in ${shares.length} Ticks, je Tick Mitte ${at(shares, 0.5)} ms, 95 % ${at(shares, 0.95)}, höchstens ${shares.at(-1) ?? 0}; zusammen ${[...spent].map(([k, v]) => `${k} ${v}`).join(", ") || "nichts"} ms`);
  console.warn(`[KAW] LAST ${name}: Speicher der Scripts ${(Number(stats.memoryAllocatedSize) / 1048576).toFixed(1)} MB`);
  gaps = [];
  shares = [];
  spent.clear();
};

probe("Last in der Tiefe", async ({ ok, player, wait }) => {
  const realm = realmOf("shadow"), dimension = world.getDimension(realm.id), places = [[40, 40], [640, 40], [40, 640], [640, 640]], people = [];
  for (const [x, z] of places) {
    const { me } = await player({ mode: "Creative" });
    await ask("travel", { player: me, to: realm.id, at: { x, y: 90, z } });
    people.push({ me, x, z });
  }
  // (sie landen vielleicht ein Stück weiter weg: Das Land hier entsteht dann nur auf Wunsch)
  for (const [x, z] of places) await Promise.race([ensure(realm, x, z, 72), wait(2400)]);
  const all = () => places.every(([x, z]) => [-1, 0, 1].every(a => [-1, 0, 1].every(b => settled(realm, x + a * 64, z + b * 64))));
  for (let i = 0; i < 60 && !all(); i++) await wait(20);
  ok(all(), "das Land ist nicht fertig geworden");
  const inside = async (k, fn) => (k < 0 ? fn() : withLoaded(dimension, { x0: people[k].x - 40, z0: people[k].z - 56, x1: people[k].x + 72, z1: people[k].z + 56 }, () => inside(k - 1, fn), `probe${k}`));
  await inside(3, async () => {
    for (const p of people) {
      const piece = await pieceOf(realm, p.x >> 6, p.z >> 6);                     // (im Gedächtnis sind nur die letzten achtzig)
      p.sole = piece.layers[0].low[(p.x - piece.X) * 64 + p.z - piece.Z];
      dimension.fillBlocks(new BlockVolume({ x: p.x - 1, y: p.sole + 2, z: p.z - 1 }, { x: p.x + 1, y: p.sole + 5, z: p.z + 1 }), "minecraft:air");
      p.me.teleport({ x: p.x + 0.5, y: 150, z: p.z + 0.5 });
    }
    await wait(200);
    report("Anlauf");
    await wait(600);
    report("vier stehen oben");
    // alle vier zugleich hinunter
    const hold = async (ticks, at) => {
      for (let i = 0; i < ticks; i += 4) {
        for (const p of people) p.me.teleport(at(p, i));
        await wait(4);
      }
    };
    await hold(600, p => ({ x: p.x + 0.5, y: p.sole + 3, z: p.z + 0.5 }));
    report("vier graben sich hinunter");
    // … und laufen in der Tiefe zwei Chunks weit nach Osten (vier Blöcke je Sekunde)
    await hold(600, (p, i) => ({ x: p.x + 0.5 + Math.min(32, i * 0.2), y: p.sole - 6, z: p.z + 0.5 }));
    report("vier laufen unten");
    await hold(600, p => ({ x: p.x + 32.5, y: p.sole - 6, z: p.z + 0.5 }));
    report("vier stehen unten");
    for (const p of people) p.me.teleport({ x: p.x + 0.5, y: 150, z: p.z + 0.5 });
    await wait(600);
    report("vier wieder oben");
  });
  ok(true, "");
}, { seconds: 900 });
