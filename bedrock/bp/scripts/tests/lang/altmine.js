// Eine Welt aus der Fassung 1.0.3, in der jemand eine halbe Mine erkundet und dort gebaut hat – und nun kommt diese Fassung. Die Mine bleibt, auch in ihrer anderen Hälfte, die erst
// jetzt entsteht; eine andere, die noch niemand kennt, verschwindet. Das frühere Paket liegt im Ordner „vorher“ und bringt tools/strecke/nachlass/minenwelt.js mit; AKTE=1.0.3 SAMEN=7
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { isNewLand } from "../../core/lands.js";
import { hasOldLand } from "../../world/era.js";
import { hold } from "../../world/mines.js";

const say = text => console.warn(`[KAW] MESS ${text}`), WOOD = ["rail", "oak_fence", "dark_oak_fence", "oak_planks", "dark_oak_planks"].map(id => `minecraft:${id}`), MARK = "kingdomsatwar:mine_mark";
probe("Alte Mine", async ({ ok, wait }) => {
  const d = world.getDimension("overworld"), manager = world.tickingAreaManager, before = world.getDynamicProperty("kawprobe:mine");
  if (!ok(before > 500, `Das frühere Paket hat keine Mine hinterlassen: ${before}`)) return;
  const west = { x0: -336, z0: -368, x1: -257, z1: -209 };
  const wood = ({ x0, z0, x1, z1 }) => {
    let n = 0;
    for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) n += d.getBlocks(new BlockVolume({ x, y: -63, z }, { x: x + 15, y: 62, z: z + 15 }), { includeTypes: WOOD }, true).getCapacity();
    return n;
  };
  /** Jeder Balken, jeder Pfosten, jede Schiene in einem Kasten: „x y z“ -> Sorte */
  const where = ({ x0, z0, x1, z1 }) => {
    const out = new Map();
    for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
      for (const at of d.getBlocks(new BlockVolume({ x, y: -63, z }, { x: x + 15, y: 62, z: z + 15 }), { includeTypes: WOOD }, true).getBlockLocationIterator()) out.set(`${at.x} ${at.y} ${at.z}`, d.getBlock(at)?.typeId);
    }
    return out;
  };
  /** Was um eine Stelle herum heiß ist */
  const heat = key => {
    const [x, y, z] = key.split(" ").map(Number), hot = {};
    for (let a = -3; a <= 3; a++) for (let b = -3; b <= 3; b++) for (let c = -3; c <= 3; c++) {
      const id = d.getBlock({ x: x + a, y: y + b, z: z + c })?.typeId ?? "";
      if (/lava|fire|magma/.test(id)) hot[id.slice(10)] = (hot[id.slice(10)] ?? 0) + 1;
    }
    return `${key} neben ${JSON.stringify(hot)}`;
  };
  const marks = ({ x0, z0, x1, z1 }) => {
    let n = 0;
    for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) if (d.getBlock({ x: x + 8, y: -64, z: z + 8 })?.typeId === MARK) n++;
    return n;
  };
  const visit = async (name, box) => {
    await manager.createTickingArea(name, { dimension: d, from: { x: box.x0, y: 0, z: box.z0 }, to: { x: box.x1, y: 0, z: box.z1 } });
    // (erst zählen, was da ist, dann dürfen die Merksteine ticken)
    await wait(100);
    const first = wood(box), waiting = marks(box), before = where(west);
    // (was verschwindet auch ohne uns?)
    await wait(200);
    const calm = where(west), known = calm.size, alone = [...before.keys()].filter(key => !calm.has(key));
    hold.on = false;
    for (let i = 0; i < 40 && marks(box); i++) await wait(20);
    const now = where(west), lost = [...calm.keys()].filter(key => !now.has(key));
    return { first, waiting, known, alone, lost, left: marks(box), after: wood(box) };
  };
  // (in Minen liegt Lava: Gemessen verbrannten in dreißig Sekunden siebzig Balken und Pfosten, ganz ohne uns. Ohne Feuer muss alles auf den Block genau stimmen.)
  d.runCommand("gamerule dofiretick false");
  hold.on = true;
  const east = { x0: -256, z0: -368, x1: -177, z1: -209 }, far = { x0: 1600, z0: -1600, x1: 1759, z1: -1441 };
  const all = await visit("alt", { ...west, x1: east.x1 }), [w, e] = [wood(west), wood(east)];
  say(`alte Welt ${hasOldLand()}, Westen alt ${isNewLand(d, { x: -300, y: 64, z: -300 }) === false}, Osten neu ${isNewLand(d, { x: -200, y: 64, z: -300 })}; ${all.waiting} Merksteine; Holz im Westen damals ${before}, vor den Merksteinen ${all.known}, danach ${w}, im Osten ${e} (vorher zusammen ${all.first})`);
  // Fehlt dort etwas: welche Sorte, in welchem Chunk?
  const then = JSON.parse(world.getDynamicProperty("kawprobe:minenholz")), missing = [];
  for (const [key, counts] of Object.entries(then)) {
    const [x, z] = key.split(" ").map(Number), now = WOOD.map(id => d.getBlocks(new BlockVolume({ x, y: -63, z }, { x: x + 15, y: 62, z: z + 15 }), { includeTypes: [id] }, true).getCapacity());
    if (now.some((n, i) => n !== counts[i])) missing.push(`${key} (${isNewLand(d, { x: x + 8, y: 64, z: z + 8 }) ? "neu" : "alt"}): ${WOOD.map((id, i) => (now[i] === counts[i] ? "" : `${id.slice(10)} ${counts[i]} -> ${now[i]}`)).filter(Boolean).join(", ")}`);
  }
  say(`In zehn Sekunden ohne Räumer verschwanden im Westen ${all.alone.length}: ${all.alone.map(heat).join(" | ")}; danach mit Räumer ${all.lost.length}: ${all.lost.map(heat).join(" | ")}`);
  say(`Unterschiede im Westen gegen damals: ${missing.join(" | ") || "keine"}`);
  ok(w === all.known, `Unser Räumer hat im erkundeten Westen etwas genommen: ${all.known} -> ${w}`);
  ok(w === before, `Im erkundeten Westen waren es ${before}, jetzt ${w}`);
  ok(!all.left && w + e >= all.first * 0.98 && e > 200, `Im Osten blieben ${e} von ${all.first - w}, ${all.left} Merksteine warten`);
  manager.removeTickingArea("alt");
  await wait(40);
  hold.on = true;
  const other = await visit("neu", far);
  say(`andere Mine: ${other.first} -> ${other.after}, ${other.waiting} Merksteine, davon übrig ${other.left}`);
  ok(!other.left && other.after * 20 < other.first, `Eine Mine, die niemand kennt, steht noch: ${other.after} von ${other.first}`);
  manager.removeTickingArea("neu");
}, { seconds: 200 });
