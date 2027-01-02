// Die Tore zu den eigenen Welten, jedes für sich: öffnen, hindurchgehen, dort auf festem Grund vor dem Gegenstück stehen, zurückkommen. Geht eines nicht,
// sagen die anderen trotzdem die Wahrheit.
import { ItemStack } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { ask } from "../core/bus.js";
import { marked } from "../core/screen.js";
import { seal } from "../story/state.js";
import { isFirm } from "../world/ground.js";
import { withLoaded } from "../world/load.js";
import { allGates } from "../worlds/gates.js";

const OWN = "kingdomsatwar:", HOME = "minecraft:overworld";
/** Was jede Torprobe braucht: `enter` geht durch einen Schleier, `back` durch das Gegenstück, vor dem man steht. */
async function traveller({ ok, equal, player, dimension, wait }) {
  const { me, act } = await player({ mode: "Creative" });
  const here = () => `${me.location.x.toFixed(1)} ${me.location.y.toFixed(1)} ${me.location.z.toFixed(1)}`;
  const block = (dy = 0) => { try { return me.dimension.getBlock({ x: me.location.x, y: me.location.y + dy, z: me.location.z }); } catch { return undefined; } };
  const enter = async (place, to, name, seconds = 60) => {
    const from = Date.now();
    me.teleport({ x: place.x + 0.5, y: place.y, z: place.z + 0.5 });
    let light;
    for (let i = 0; i < seconds * 20 && me.dimension.id !== to; i++) light ??= marked(me, "kaw:tor"), await wait(1);
    if (!equal(me.dimension.id, to, `${name}: andere Welt`)) return false;
    console.warn(`[KAW] ${name}: nach ${Date.now() - from} ms in ${to} bei ${here()}`);
    await wait(20);
    ok(light && marked(me, "kaw:tor") === undefined, `${name}: Schimmer vor den Augen ${light}, danach ${marked(me, "kaw:tor")}`);
    ok(isFirm(block(-0.5)), `${name}: steht auf ${block(-0.5)?.typeId}`);
    ok(block(0.1) && !isFirm(block(0.1)), `${name}: steckt in ${block(0.1)?.typeId}`);
    await wait(30);
    return equal(me.dimension.id, to, `${name}: bleibt dort`);
  };
  const find = (id, range = 8) => {
    const c = me.location;
    for (let r = 0; r <= range; r++) for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) {
      if (Math.max(Math.abs(x), Math.abs(z)) !== r) continue;
      for (let y = -2; y <= 4; y++) {
        const at = { x: Math.floor(c.x + x), y: Math.floor(c.y + y), z: Math.floor(c.z + z) };
        try { if (me.dimension.getBlock(at)?.typeId === id) return at; } catch { /* nicht geladen */ }
      }
    }
    return undefined;
  };
  const back = async (id, name, to = HOME) => {
    const veil = find(id);
    return ok(veil, `${name}: Gegenstück bei ${here()} nicht gefunden`) && enter(veil, to, `${name} zurück`);
  };
  /** Rahmen aus einem Stein, innen `wide` mal `high` */
  const frame = (name, x, y, z, wide, high) => {
    for (let a = -1; a <= wide; a++) for (let b = -1; b <= high; b++) if (a === -1 || a === wide || b === -1 || b === high) dimension.setBlockType({ x: x + a, y: y + b, z }, OWN + name);
  };
  const near = (place, range) => Math.hypot(me.location.x - place.x, me.location.z - place.z) < range;
  return { me, act, here, block, enter, back, frame, near };
}
const LONG = { seconds: 170 };

probe("Tor: Feentor", async context => {
  const { ok, equal, dimension, at, wait } = context, { me, enter, back, frame, near, here } = await traveller(context);
  const p = { x: at.x - 10, y: at.y + 1, z: at.z - 10 }, before = allGates().fae.length;
  frame("moonstone_bricks", p.x, p.y, p.z, 2, 3);
  await wait(5);
  ok(ask("use_gate", { player: me, key: "fae_dust", block: dimension.getBlock({ x: p.x, y: p.y - 1, z: p.z }), face: "Up" }, false), "entzündet");
  equal(dimension.getBlock(p)?.typeId, `${OWN}fae_portal`, "Schleier im Rahmen");
  if (!(await enter(p, `${OWN}fae_realm`, "Feentor")) || !(await back(`${OWN}fae_portal`, "Feentor"))) return;
  ok(near(p, 6), `zurück am alten Tor (${here()})`);
  equal(allGates().fae.length, before + 2, "zwei Feentore mehr");
}, LONG);

probe("Tor: Leerenriss", async context => {
  const { ok, equal, dimension, at, wait } = context, { me, enter, back, near, here } = await traveller(context);
  me.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 8.5 }, { rotation: { x: 0, y: 180 } });
  await wait(5);
  const ground = dimension.getBlock({ x: at.x + 6, y: at.y - 1, z: at.z + 4 }), bottom = { x: at.x + 6, y: at.y, z: at.z + 2 }, heart = { ...bottom, y: bottom.y + 1 };
  equal(ask("use_gate", { player: me, key: "rift_key", block: ground, face: "Up" }, false), false, "der Rissschlüssel öffnet in der Oberwelt nichts");
  ok(ask("use_gate", { player: me, key: "shadow_heart", block: ground, face: "Up" }, false), "das Herz öffnet einen Riss");
  await wait(100);
  if (!equal(dimension.getBlock(heart)?.typeId, `${OWN}void_rift`, "der Riss steht")) return;
  if ((await enter(bottom, `${OWN}the_void`, "Leerenriss")) && (await back(`${OWN}void_rift`, "Leerenriss"))) ok(near(bottom, 6), `zurück am Riss (${here()})`);
  me.teleport({ x: at.x + 0.5, y: at.y, z: at.z + 8.5 }, { dimension });
  await wait(20);
  ok(ask("use_gate", { player: me, key: "shadow_heart", block: dimension.getBlock(heart), face: "North" }, false), "das Herz schließt ihn");
  await wait(20);
  ok(dimension.getBlock(heart)?.isAir, "der Riss ist zu");
}, LONG);

probe("Tor: Abgrundriss", async context => {
  const { ok, equal, wait } = context, { me, enter, back, near, here } = await traveller(context);
  await ask("travel", { player: me, to: `${OWN}the_void`, at: { x: 1500, y: 100, z: 1500 } });
  if (!equal(me.dimension.id, `${OWN}the_void`, "in der Leere")) return;
  const start = me.location, deck = { x: Math.floor(start.x), y: Math.floor(start.y) + 12, z: Math.floor(start.z) }, bottom = { x: deck.x, y: deck.y, z: deck.z - 1 }, own = me.dimension;
  const hold = work => withLoaded(own, { x0: deck.x - 16, z0: deck.z - 16, x1: deck.x + 16, z1: deck.z + 16 }, work, "probe");
  await hold(async () => {
    for (let x = -7; x <= 7; x++) for (let z = -7; z <= 7; z++) for (let y = -1; y <= 14; y++) own.setBlockType({ x: deck.x + x, y: deck.y + y, z: deck.z + z }, y < 0 ? `${OWN}void_stone` : "minecraft:air");
    me.teleport({ x: deck.x + 0.5, y: deck.y, z: deck.z + 5.5 }, { rotation: { x: 0, y: 180 } });
    await wait(10);
    ok(ask("use_gate", { player: me, key: "rift_key", block: own.getBlock({ x: deck.x, y: deck.y - 1, z: deck.z + 1 }), face: "Up" }, false), "der Schlüssel öffnet einen Riss");
    await wait(110);
    equal(own.getBlock({ ...bottom, y: bottom.y + 1 })?.typeId, `${OWN}abyss_rift`, "der Riss steht");
    await enter(bottom, `${OWN}the_abyss`, "Abgrundriss");
  });
  if (me.dimension.id !== `${OWN}the_abyss`) return;
  // ins Nichts: am Anker wieder ausgespuckt
  const anchor = { ...me.location };
  me.teleport({ x: anchor.x + 3, y: -45, z: anchor.z });
  await wait(40);
  ok(near(anchor, 4) && me.location.y > 0, `Sturz: am Anker ausgespuckt (${here()}, Anker ${anchor.x.toFixed(0)} ${anchor.y.toFixed(0)} ${anchor.z.toFixed(0)})`);
  await withLoaded(me.dimension, { x0: anchor.x - 12, z0: anchor.z - 12, x1: anchor.x + 12, z1: anchor.z + 12 }, async () => {
    if (await back(`${OWN}abyss_rift`, "Abgrundriss", `${OWN}the_void`)) ok(near(bottom, 6), `zurück am Riss (${here()})`);
  }, "probe");
}, LONG);

probe("Tor: Schattentor", async context => {
  const { ok, dimension, at } = context, { enter, back, near, here } = await traveller(context);
  const old = seal.data.center;
  seal.data.center = { x: at.x, y: at.y - 1, z: at.z - 4 };
  try {
    for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) dimension.setBlockType({ x: at.x + x, y: at.y - 1, z: at.z - 4 + z }, `${OWN}shadow_portal`), dimension.setBlockType({ x: at.x + x, y: at.y - 2, z: at.z - 4 + z }, "minecraft:stone");
    if (!(await enter({ x: at.x, y: at.y - 1, z: at.z - 4 }, `${OWN}shadow_world`, "Schattentor"))) return;
    if (await back(`${OWN}shadow_portal`, "Schattentor")) ok(near(at, 5), `zurück am Siegelkreis (${here()})`);
  } finally {
    seal.data.center = old;
  }
}, LONG);

probe("Tor: Gezeitentor", async context => {
  const { ok, equal, dimension, at, wait } = context, { me, act, enter, back, frame, near, here } = await traveller(context);
  const q = { x: at.x + 6, y: at.y + 1, z: at.z - 12 };
  frame("tide_stone_bricks", q.x, q.y, q.z, 3, 4);
  me.teleport({ x: q.x + 1.5, y: at.y, z: q.z + 3.5 }, { rotation: { x: 0, y: 180 } });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:heart_of_the_sea"));
  await wait(5);
  await act("useOnBlock", 0, { x: q.x + 1, y: q.y - 1, z: q.z }, 1);
  await wait(10);
  if (!equal(dimension.getBlock({ x: q.x + 1, y: q.y, z: q.z })?.typeId, `${OWN}tide_gate`, "geweckt")) return;
  // Davor und dahinter steht das Wasser zwei Blöcke hoch, wie im Versunkenen Tempel: Auch dort kommt man vor dem Schleier an, nicht darin
  const box = (z0, z1, y0, y1, grow, block) => dimension.runCommand(`fill ${q.x - 1 - grow} ${y0} ${z0} ${q.x + 3 + grow} ${y1} ${z1} ${block}`);
  for (const [z0, z1] of [[q.z + 1, q.z + 4], [q.z - 4, q.z - 1]]) {
    box(z0, z1, at.y, at.y, 1, "stone");
    box(z0, z1, q.y, q.y + 1, 1, "glass");
    box(Math.max(z0, q.z - 3), Math.min(z1, q.z + 3), q.y, q.y + 1, 0, "water");
  }
  if ((await enter({ x: q.x + 1, y: q.y, z: q.z }, `${OWN}urmeer`, "Gezeitentor", 90)) && (await back(`${OWN}tide_gate`, "Gezeitentor"))) {
    ok(near(q, 6), `zurück am alten Tor (${here()})`);
    ok(Math.abs(Math.abs(me.location.z - q.z - 0.5) - 2) < 0.9, `zwei Blöcke vor dem Schleier (${here()}, Schleier bei z ${q.z + 0.5})`);
  }
  box(q.z - 4, q.z - 1, at.y, q.y + 1, 1, "air");
  box(q.z + 1, q.z + 4, at.y, q.y + 1, 1, "air");
}, LONG);

probe("Tor: gebrochener Rahmen", async context => {
  const { ok, equal, dimension, at, wait } = context, { me, act, frame } = await traveller(context);
  const p = { x: at.x - 10, y: at.y + 1, z: at.z - 10 }, q = { x: at.x + 6, y: at.y + 1, z: at.z - 10 }, wake = place => ask("use_gate", { player: me, key: "fae_dust", block: dimension.getBlock({ ...place, y: place.y - 1 }), face: "Up" }, false);
  for (const place of [p, q]) {
    frame("moonstone_bricks", place.x, place.y, place.z, 2, 3);
    await wait(2);
    ok(wake(place), "entzündet");
  }
  me.teleport({ x: q.x + 0.5, y: at.y, z: q.z + 3.5 }, { rotation: { x: 0, y: 180 } });
  await wait(10);
  await act("breakBlock", { x: q.x - 1, y: q.y, z: q.z }, "South");
  await wait(10);
  equal([{ x: q.x - 1, y: q.y, z: q.z }, q, { x: q.x + 1, y: q.y + 2, z: q.z }].map(spot => dimension.getBlock(spot)?.typeId), Array(3).fill("minecraft:air"), "das Tor ist erloschen");
  equal(dimension.getBlock(p)?.typeId, `${OWN}fae_portal`, "das andere leuchtet noch");
}, { seconds: 60 });

probe("Ankunft im Gedränge", async context => {
  // andere halten viel geladen (Siedlungen, Bosse, Dungeons): Wer reist, kommt trotzdem an
  const { ok, equal, dimension, wait } = context, { me, here, block } = await traveller(context);
  let over = false;
  const crowd = [0, 1].map(i => withLoaded(dimension, { x0: 2000 + i * 400, z0: 2000, x1: 2170 + i * 400, z1: 2170 }, async () => {
    while (!over) await wait(10);
  }, `gedränge${i}`));
  await wait(60);
  const from = Date.now();
  await ask("travel", { player: me, to: `${OWN}shadow_world`, at: { x: -2000, y: 90, z: 2000 } });
  over = true;
  equal(me.dimension.id, `${OWN}shadow_world`, "angekommen");
  ok(Date.now() - from < 40000, `braucht ${Date.now() - from} ms`);
  ok(isFirm(block(-0.5)), `steht auf ${block(-0.5)?.typeId} (${here()})`);
  console.warn(`[KAW] Ankunft im Gedränge nach ${Date.now() - from} ms`);
  await Promise.all(crowd);
}, LONG);
