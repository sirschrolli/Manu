// Eine Welt aus einer früheren Fassung, in der jemand schon im Nether war (dort steht eine Festung von Minecraft), und nun kommt diese Fassung. Bedrock speichert
// einen Chunk erst, wenn sich darin etwas ändert; unberührte erzeugt es neu, und dann nach unseren Regeln. Geprüft wird darum: Was jemand gesetzt hat, bleibt
// auf jeden Fall, von der Festung bleibt das meiste (Lücken von 16 × 16 Blöcken sind in Kauf genommen), daneben entsteht neues Land ohne Festung, und wo altes
// und neues Land aneinanderstoßen, springt das Gelände nicht. Das frühere Paket liegt im Ordner „vorher“ und bringt tools/strecke/nachlass/netherwelt.js mit
// (tools/bds.sh, Datei vorher/muster); AKTE=1.0.3 SAMEN=7 TESTS=netheralt
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { written } from "../../core/lands.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";

const say = text => console.warn(`[KAW] MESS ${text}`), PLAIN = ["air", "netherrack", "bedrock", "lava", "flowing_lava"].map(id => `minecraft:${id}`);
/** Muss zu tools/strecke/nachlass/netherwelt.js passen */
const OLD = { x0: 336, z0: 272, x1: 463, z1: 399 }, OPEN = { x0: -768, z0: -768, x1: -641, z1: -641 }, NEW = { x0: 624, z0: 272, x1: 719, z1: 399 }, OVER = { x0: 5008, z0: 5008, x1: 5135, z1: 5135 };
function* tally(dimension, { x0, z0, x1, z1 }) {
  const many = {};
  for (let x = x0; x <= x1; x += 16) for (let z = z0; z <= z1; z += 16) {
    for (const at of dimension.getBlocks(new BlockVolume({ x, y: 0, z }, { x: x + 15, y: 127, z: z + 15 }), { excludeTypes: PLAIN }, true).getBlockLocationIterator()) {
      const id = dimension.getBlock(at).typeId.replace("minecraft:", "");
      many[id] = (many[id] ?? 0) + 1;
    }
    yield;
  }
  return many;
}
const lands = (dimension, { x0, z0, x1, z1 }) => {
  const out = new Set();
  for (let x = x0 + 8; x <= x1; x += 16) for (let z = z0 + 8; z <= z1; z += 16) out.add(written(dimension, { x, y: 64, z }));
  return [...out];
};
/** Zeile für Zeile, Chunk für Chunk: a = altes Land, n = neues, ? = nicht geladen */
function chart(dimension, { x0, z0, x1, z1 }) {
  const rows = [];
  for (let z = z0 + 8; z <= z1; z += 16) {
    let row = "";
    for (let x = x0 + 8; x <= x1; x += 16) {
      let name;
      try {
        name = written(dimension, { x, y: 64, z });
      } catch {
        name = undefined;
      }
      row += name === undefined ? "?" : name.startsWith("minecraft:") ? "a" : "n";
    }
    rows.push(row);
  }
  return rows.join(" ");
}
/** Die Reihen von Chunks, in denen damals ein Goldblock gesetzt wurde: jede zweite */
const touched = z => Math.floor((z - OPEN.z0) / 16) % 2 === 0;
/** An wie vielen Stellen ist auf der einen Seite dieser Ebene Fels und auf der anderen keiner? (nur in den berührten Reihen: Dort ist links altes Land) */
function* seam(dimension, x) {
  let n = 0;
  for (let z = OPEN.z0; z <= OPEN.z1; z++) {
    if (!touched(z)) continue;
    for (let y = 2; y < 122; y++) if (!!dimension.getBlock({ x, y, z })?.isAir !== !!dimension.getBlock({ x: x + 1, y, z })?.isAir) n++;
    if (z % 8 === 0) yield;
  }
  return n;
}
probe("Alter Nether", async ({ ok, wait }) => {
  const nether = world.getDimension("nether"), before = JSON.parse(world.getDynamicProperty("kawprobe:nether") ?? "null");
  if (!ok(before?.nether_brick > 200, `In der alten Welt steht hier keine Festung (${before?.nether_brick})`)) return;
  await withLoaded(nether, OLD, async () => {
    await wait(20);
    const now = await work(tally(nether, OLD), "Probe"), bricks = JSON.parse(world.getDynamicProperty("kawprobe:ziegel") ?? "{}"), lost = [], map = chart(nether, OLD);
    for (let x = OLD.x0; x <= OLD.x1; x += 16) for (let z = OLD.z0; z <= OLD.z1; z += 16) {
      const n = (await work(tally(nether, { x0: x, z0: z, x1: x + 15, z1: z + 15 }), "Probe")).nether_brick ?? 0;
      if (n !== (bricks[`${x},${z}`] ?? 0)) lost.push(`${x},${z}: ${bricks[`${x},${z}`] ?? 0} -> ${n}`);
    }
    say(`Karte der Festungsgegend: ${map}; Netherziegel ${before.nether_brick} -> ${now.nether_brick}; Chunks mit anderen Ziegeln: ${lost.join("; ") || "keine"}`);
    const fresh = [...map].filter(c => c === "n").length;
    ok(fresh <= 12, `Von der erkundeten Festungsgegend sind ${fresh} von 64 Chunks neu entstanden`);
    ok(lost.length <= fresh, `Ziegel fehlen auch, wo der Chunk der alte ist: ${lost.join("; ")}`);
  }, "probe");
  await withLoaded(nether, NEW, async () => {
    await wait(60);
    const names = lands(nether, NEW), now = await work(tally(nether, NEW), "Probe");
    say(`Neu: ${names.join(", ")}; Netherziegel ${now.nether_brick ?? 0}`);
    ok(names.every(name => name.startsWith("kingdomsatwar:mc_")), `Neue Landschaften heißen ${names.join(", ")}`);
    ok((now.nether_brick ?? 0) < 20, `Im neuen Land stehen ${now.nether_brick} Netherziegel`);
  }, "probe");
  // Was jemand gebaut hat, bleibt auf jeden Fall: In jeder zweiten Reihe von Chunks liegt ein Goldblock von damals
  await withLoaded(nether, OPEN, async () => {
    await wait(40);
    let kept = 0, all = 0;
    for (let x = OPEN.x0; x <= OPEN.x1; x += 16) for (let z = OPEN.z0; z <= OPEN.z1; z += 32) {
      all++;
      if (nether.getBlock({ x: x + 8, y: 5, z: z + 8 })?.typeId === "minecraft:gold_block") kept++;
    }
    say(`Offene Gegend (jede zweite Zeile berührt): ${chart(nether, OPEN)}; ${kept} von ${all} Goldblöcken liegen noch`);
    ok(kept === all, `Von Spielern Gesetztes ist fort: ${all - kept} von ${all} Blöcken`);
  }, "probe");
  // Zum Vergleich die Oberwelt: Land, das damals fünfzehn Sekunden geladen war und in dem niemand etwas tat (dort ändert sich viel mehr von selbst)
  const over = world.getDimension("overworld");
  await withLoaded(over, OVER, () => say(`Oberwelt, unberührt: ${chart(over, OVER)}`), "probe");
  // Wo altes und neues Land aneinanderstoßen: Springt das Gelände? (Die berührten Reihen enden bei OPEN.x1)
  await withLoaded(nether, { ...OPEN, x0: OPEN.x1 - 48, x1: OPEN.x1 + 64 }, async () => {
    await wait(100);
    const edge = await work(seam(nether, OPEN.x1), "Probe"), inside = [];
    for (const x of [-32, -16, 16, 32, 48].map(d => OPEN.x1 + d)) inside.push(await work(seam(nether, x), "Probe"));
    say(`Karte am Rand: ${chart(nether, { ...OPEN, x0: OPEN.x1 - 47, x1: OPEN.x1 + 64 })}; Sprünge an der Kante ${edge}, sonst ${inside.join(" ")}`);
    ok(edge <= Math.max(...inside) * 1.6, `An der Kante springt das Gelände: ${edge} Stellen, sonst höchstens ${Math.max(...inside)}`);
  }, "probe");
}, { seconds: 260 });
