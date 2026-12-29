// Beim zweiten Mal führt ein Tor an dieselbe Stelle, auch wenn der beste Platz ringsum inzwischen ein anderer wäre (nebenan ist ein Bauplatz dazugekommen, oder der Riss steht auf einer
// Plattform, auf der von sich aus niemand ankäme): Dort drüben muss das Tor geladen sein. Bis 1.0.10 sah es dann verfallen aus, und ein zweites entstand, oder man kam mitten im Riss an.
import { system, world } from "@minecraft/server";
import { ask } from "../core/bus.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { work } from "../world/pace.js";
import { CELL, enter, PLANNED, settle, strike } from "../world/places.js";
import { landing, travel, travelling, watchTravel } from "../worlds/arrive.js";
import { allGates } from "../worlds/gates.js";
import { faeGate, rift } from "../worlds/masonry.js";
import { realmOf } from "../worlds/realms.js";
import { until } from "./lib/dungeon.js";
import { probe } from "./lib/probe.js";

const OWN = "kingdomsatwar:", OVER = "minecraft:overworld", FAE = `${OWN}fae_realm`, VOID = `${OWN}the_void`, ABYSS = `${OWN}the_abyss`;
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z), show = ({ x, y, z }) => [x, y, z].map(v => v.toFixed(1)).join(" ");

/** Stellt jemanden in einen Schleier und wartet, bis er drüben ist: wo er ankommt */
async function through(me, veil, to) {
  const from = system.currentTick, steps = [], seen = p => [0, 1].map(up => me.dimension.getBlock({ x: p.x, y: p.y + up, z: p.z })?.typeId ?? "nichts geladen");
  watchTravel((who, step) => steps.push(`${step} ${system.currentTick - from}`));
  me.teleport(veil, { dimension: me.dimension });
  for (let i = 0; i < 1600 && me.dimension.id !== to; i++) {
    await system.waitTicks(1);
    if (i === 5) steps.push(`steht bei ${show(me.location)} in ${seen(me.location)}`);
  }
  watchTravel(undefined);
  if (me.dimension.id !== to) console.warn(`[KAW] MESS Tor: nicht hindurch (${show(veil)} → ${to}): ${steps.join(", ")}; jetzt bei ${show(me.location)} in ${seen(me.location)}, unterwegs ${travelling(me)}`);
  await system.waitTicks(30);
  return { ...me.location, there: me.dimension.id === to };
}

probe("Tore: beim zweiten Mal dieselbe Stelle", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me } = await player({ mode: "Creative" }), base = { x: at.x, y: at.y, z: at.z }, veil = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, book = allGates(), kept = JSON.stringify(book);
  const WAYS = [
    ["fae", FAE, "gingerbread_house", () => work(faeGate(dimension, base, "x", "minecraft:stone_bricks"), "Feentor"), () => book.fae.filter(g => g.d === FAE)],
    ["void", VOID, "star_fountain", async () => (await work(rift(dimension, "void", base, "x"), "Riss"), book.rifts.push({ k: "void", d: OVER, at: [base.x, base.y, base.z], a: "x" })), () => book.rifts.filter(r => r.d === VOID)],
  ];
  try {
    // (Tore, die andere Proben hinterließen, zählen hier nicht)
    Object.assign(book, { fae: [], rifts: [] });
    for (const [name, to, kind, make, there] of WAYS) {
      dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 14} ${at.z + 6} air`);
      me.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 8.5 }, { dimension });
      await make();
      await wait(20);
      const before = there().length, first = await through(me, veil, to), gate = there().at(-1);
      if (!ok(first.there && there().length === before + 1, `${name}: das erste Mal (${me.dimension.id}, ${there().length - before} Tore)`)) continue;
      const own = gate.at.join(), [gx, gy, gz] = gate.at;
      me.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 8.5 }, { dimension });
      if (!ok(await until(() => !world.getDimension(to).isChunkLoaded({ x: gx, y: gy, z: gz }), 1200), `${name}: Das Tor drüben bleibt geladen – dann prüft diese Probe nichts`)) continue;
      // ein Bauplatz gleich daneben, auf dem noch nichts steht: Dort käme heute niemand mehr an (arrive.js: APART). Sein Rand liegt dicht am Tor: So lohnt sich schon der nächste Platz
      const cx = Math.floor(gx / CELL), cz = Math.floor(gz / CELL);
      settle(name, cx, cz);
      enter(name, cx, cz, { k: kind, v: 0, p: [gx + 18, gy, gz], s: PLANNED }, "b");
      const best = await landing(realmOf(name), gx, gz);
      console.warn(`[KAW] MESS ${name}: Tor bei ${own}, der beste Platz läge jetzt ${flat(best, { x: gx + 0.5, z: gz + 0.5 }).toFixed(0)} Blöcke daneben`);
      const again = await through(me, veil, to);
      strike(name, cx, cz, "b");
      equal(there().map(g => g.at.join()).slice(before), [own], `${name}: die Tore drüben nach dem zweiten Mal`);
      ok(again.there && flat(again, first) < 1.5, `${name}: beim ersten Mal bei ${show(first)}, beim zweiten bei ${show(again)}`);
      me.teleport({ x: at.x + 8.5, y: at.y, z: at.z + 8.5 }, { dimension });
      await wait(40);
    }
  } finally {
    Object.assign(book, JSON.parse(kept));
    dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 14} ${at.z + 6} air`);
  }
}, { seconds: 200 });

probe("Tore: zurück vor einen Riss auf einer Plattform", async ({ ok, player, dimension, wait }) => {
  const { me } = await player({ mode: "Creative" }), empty = world.getDimension(VOID), book = allGates(), kept = JSON.stringify(book);
  await travel(me, "void", { x: 900, y: 100, z: 900 });
  if (!ok(me.dimension.id === VOID, "nicht in der Leere")) return;
  // hoch über den Inseln, wie hinter dem Thron
  const deck = { x: Math.floor(me.location.x) + 60, y: 200, z: Math.floor(me.location.z) + 60 }, bottom = { ...deck }, box = { x0: deck.x - 16, z0: deck.z - 16, x1: deck.x + 16, z1: deck.z + 16 };
  try {
    await withLoaded(empty, box, async () => {
      for (let x = -6; x <= 6; x++) for (let z = -6; z <= 6; z++) empty.setBlockType({ x: deck.x + x, y: deck.y - 1, z: deck.z + z }, `${OWN}void_stone`);
      await work(rift(empty, "abyss", bottom, "x"), "Riss");
      book.rifts.push({ k: "abyss", d: VOID, at: [bottom.x, bottom.y, bottom.z], a: "x" });
      me.teleport({ x: deck.x + 0.5, y: deck.y, z: deck.z + 4.5 });
      await wait(20);
      await through(me, { x: bottom.x + 0.5, y: bottom.y, z: bottom.z + 0.5 }, ABYSS);
    }, "probe");
    if (!ok(me.dimension.id === ABYSS, `nicht im Abgrund, sondern in ${me.dimension.id}`)) return;
    const [x, y, z] = book.rifts.findLast(r => r.d === ABYSS).at, home = await through(me, { x: x + 0.5, y, z: z + 0.5 }, VOID);
    ok(home.there && flat(home, { x: bottom.x + 0.5, z: bottom.z + 0.5 }) > 1.5 && flat(home, { x: bottom.x + 0.5, z: bottom.z + 0.5 }) < 3, `Er kommt bei ${show(home)} an, der Riss steht bei ${show(bottom)}`);
    const under = empty.getBlock({ x: home.x, y: home.y - 0.5, z: home.z });
    ok(isFirm(under), `darunter ist ${under?.typeId ?? "nichts geladen"}`);
  } finally {
    Object.assign(book, JSON.parse(kept));
    me.teleport({ x: 0.5, y: 120, z: 0.5 }, { dimension });
    await wait(20);
  }
}, { seconds: 200 });

probe("Tore: ein Freund schließt den Riss, während der andere drüben ist", async ({ ok, equal, player, dimension, at, wait }) => {
  const { me: gone } = await player({ name: "Drueben", mode: "Creative" }), { me: friend } = await player({ name: "Daheim", mode: "Creative", at: { x: at.x + 9.5, y: at.y, z: at.z + 9.5 } });
  const base = { x: at.x, y: at.y, z: at.z }, veil = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, out = { x: at.x + 8.5, y: at.y, z: at.z + 8.5 }, heart = { ...base, y: base.y + 2 }, book = allGates(), kept = JSON.stringify(book);
  const shut = () => ask("use_gate", { player: friend, key: "shadow_heart", block: dimension.getBlock(heart), face: "North" }, false), kind = () => dimension.getBlock(heart)?.typeId;
  dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 14} ${at.z + 6} air`);
  try {
    gone.teleport(out, { dimension });
    await work(rift(dimension, "void", base, "x"), "Riss");
    book.rifts.push({ k: "void", d: OVER, at: [base.x, base.y, base.z], a: "x" });
    await wait(20);
    if (!ok((await through(gone, veil, VOID)).there, "nicht in der Leere")) return;
    ok(shut(), "Das Herz schließt den Riss nicht");
    await wait(20);
    equal(kind(), "minecraft:air", "geschlossen");
    // Er kommt zurück: Der Riss reißt wieder auf – und gilt auch wieder
    const [x, y, z] = book.rifts.findLast(r => r.d === VOID).at;
    ok((await through(gone, { x: x + 0.5, y, z: z + 0.5 }, OVER)).there, `er kommt nicht zurück (${gone.dimension.id})`);
    equal(kind(), `${OWN}void_rift`, "wieder aufgerissen");
    gone.teleport(out, { dimension });
    await wait(40);
    ok((await through(gone, veil, VOID)).there, "Der Riss steht da und führt nirgendwohin");
    gone.teleport(out, { dimension });
    await wait(40);
    ok(shut(), "Er lässt sich nicht mehr schließen");
  } finally {
    await wait(20);
    Object.assign(book, JSON.parse(kept));
    dimension.runCommand(`fill ${at.x - 6} ${at.y} ${at.z - 6} ${at.x + 6} ${at.y + 14} ${at.z + 6} air`);
  }
}, { seconds: 200 });
