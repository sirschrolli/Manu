// Die Tore zu den eigenen Welten: öffnen, hindurchgehen, dort vor dem Gegenstück stehen, zurückkommen.
import { ItemStack, system, world } from "@minecraft/server";
import { probe } from "./lib/probe.js";
import { ask } from "../core/bus.js";
import { isFirm } from "../world/ground.js";
import { seal } from "../story/state.js";
import { allGates } from "../worlds/gates.js";

const OWN = "kingdomsatwar:";
probe("Tore", async ({ ok, equal, player, dimension, at, wait, act: _ }) => {
  const { me, act } = await player({ mode: "Creative" });
  const here = () => `${me.location.x.toFixed(1)} ${me.location.y.toFixed(1)} ${me.location.z.toFixed(1)}`;
  const block = (dy = 0) => { try { return me.dimension.getBlock({ x: me.location.x, y: me.location.y + dy, z: me.location.z }); } catch { return undefined; } };
  /** Stellt sich in den Schleier und wartet, bis er in der anderen Welt ist. */
  const enter = async (place, to, name, seconds = 60) => {
    const from = Date.now();
    me.teleport({ x: place.x + 0.5, y: place.y, z: place.z + 0.5 });
    for (let i = 0; i < seconds * 4 && me.dimension.id !== to; i++) await wait(5);
    equal(me.dimension.id, to, `${name}: andere Welt`);
    await wait(50);
    ok(isFirm(block(-0.5)), `${name}: steht auf ${block(-0.5)?.typeId}`);
    ok(block(0.1) && !isFirm(block(0.1)), `${name}: steckt in ${block(0.1)?.typeId}`);
    console.warn(`[KAW] ${name}: nach ${Date.now() - from} ms in ${me.dimension.id} bei ${here()}`);
    equal(me.dimension.id, to, `${name}: bleibt dort`);
  };
  const find = (id, range = 8) => {
    const c = me.location;
    for (let r = 0; r <= range; r++) for (let x = -r; x <= r; x++) for (let z = -r; z <= r; z++) {
      if (Math.max(Math.abs(x), Math.abs(z)) !== r) continue;
      for (let y = -2; y <= 4; y++) if (me.dimension.getBlock({ x: c.x + x, y: c.y + y, z: c.z + z })?.typeId === id) return { x: Math.floor(c.x + x), y: Math.floor(c.y + y), z: Math.floor(c.z + z) };
    }
    return undefined;
  };
  const back = async (id, name, to = "minecraft:overworld") => {
    const veil = find(id);
    ok(veil, `${name}: Gegenstück bei ${here()} nicht gefunden`);
    if (veil) await enter(veil, to, `${name} zurück`);
  };

  // ---- Feentor
  const frame = (name, x, y, z, wide, high) => {
    for (let a = -1; a <= wide; a++) for (let b = -1; b <= high; b++) if (a === -1 || a === wide || b === -1 || b === high) dimension.setBlockType({ x: x + a, y: y + b, z }, OWN + name);
  };
  const p = { x: at.x - 10, y: at.y + 1, z: at.z - 10 };
  frame("moonstone_bricks", p.x, p.y, p.z, 2, 3);
  await wait(5);
  ok(ask("use_gate", { player: me, key: "fae_dust", block: dimension.getBlock({ x: p.x, y: p.y - 1, z: p.z }), face: "Up" }, false), "Feentor entzündet");
  equal(dimension.getBlock(p)?.typeId, `${OWN}fae_portal`, "Schleier im Rahmen");
  await enter(p, `${OWN}fae_realm`, "Feentor");
  await back(`${OWN}fae_portal`, "Feentor");
  ok(Math.hypot(me.location.x - p.x, me.location.z - p.z) < 6, `Feentor zurück: am alten Tor (${here()})`);
  equal(allGates().fae.length, 2, "zwei Feentore");

  // ---- Leerenriss, von dort in den Abgrund
  me.teleport({ x: at.x + 6.5, y: at.y, z: at.z + 8.5 }, { rotation: { x: 0, y: 180 } });
  await wait(5);
  const ground = dimension.getBlock({ x: at.x + 6, y: at.y - 1, z: at.z + 4 });
  equal(ask("use_gate", { player: me, key: "rift_key", block: ground, face: "Up" }, false), false, "Rissschlüssel in der Oberwelt");
  ok(ask("use_gate", { player: me, key: "shadow_heart", block: ground, face: "Up" }, false), "Leerenriss öffnet sich");
  await wait(100);
  const bottom = { x: at.x + 6, y: at.y, z: at.z + 2 };
  equal(dimension.getBlock({ ...bottom, y: bottom.y + 1 })?.typeId, `${OWN}void_rift`, "der Riss steht");
  await enter(bottom, `${OWN}the_void`, "Leerenriss");
  const inVoid = { ...me.location };
  const floor = me.dimension.getBlock({ x: inVoid.x, y: inVoid.y - 1, z: inVoid.z });
  // ein Schritt zur Seite, damit die beiden Risse Abstand haben: einen eigenen Steg bauen
  const deck = { x: Math.floor(inVoid.x) + 20, y: Math.floor(inVoid.y), z: Math.floor(inVoid.z) };
  for (let x = -6; x <= 6; x++) for (let z = -6; z <= 6; z++) for (let y = -1; y <= 14; y++) me.dimension.setBlockType({ x: deck.x + x, y: deck.y + y, z: deck.z + z }, y < 0 ? `${OWN}void_stone` : "minecraft:air");
  me.teleport({ x: deck.x + 0.5, y: deck.y, z: deck.z + 5.5 }, { rotation: { x: 0, y: 180 } });
  await wait(5);
  ok(ask("use_gate", { player: me, key: "rift_key", block: me.dimension.getBlock({ x: deck.x, y: deck.y - 1, z: deck.z + 1 }), face: "Up" }, false), "Abgrundriss öffnet sich");
  await wait(110);
  equal(me.dimension.getBlock({ x: deck.x, y: deck.y + 1, z: deck.z - 1 })?.typeId, `${OWN}abyss_rift`, "der Abgrundriss steht");
  await enter({ x: deck.x, y: deck.y, z: deck.z - 1 }, `${OWN}the_abyss`, "Abgrundriss");
  // ins Nichts: am Anker wieder ausgespuckt
  const anchor = { ...me.location };
  me.teleport({ x: anchor.x + 3, y: -45, z: anchor.z });
  await wait(40);
  ok(Math.hypot(me.location.x - anchor.x, me.location.z - anchor.z) < 4 && me.location.y > 0, `Sturz: am Anker ausgespuckt (${here()}, Anker ${anchor.x.toFixed(0)} ${anchor.y.toFixed(0)} ${anchor.z.toFixed(0)})`);
  await back(`${OWN}abyss_rift`, "Abgrundriss", `${OWN}the_void`);
  me.teleport({ x: inVoid.x, y: inVoid.y, z: inVoid.z });
  await wait(10);
  await back(`${OWN}void_rift`, "Leerenriss");
  ok(isFirm(floor), "Ankerinsel hat Boden");
  // schließen
  ok(ask("use_gate", { player: me, key: "shadow_heart", block: dimension.getBlock({ ...bottom, y: bottom.y + 1 }), face: "North" }, false), "Leerenriss schließt sich");
  await wait(20);
  ok(dimension.getBlock({ ...bottom, y: bottom.y + 1 })?.isAir, "der Riss ist zu");

  // ---- Schattentor
  const old = seal.data.center;
  seal.data.center = { x: at.x, y: at.y - 1, z: at.z - 4 };
  for (let x = -1; x <= 1; x++) for (let z = -1; z <= 1; z++) dimension.setBlockType({ x: at.x + x, y: at.y - 1, z: at.z - 4 + z }, `${OWN}shadow_portal`), dimension.setBlockType({ x: at.x + x, y: at.y - 2, z: at.z - 4 + z }, "minecraft:stone");
  await enter({ x: at.x, y: at.y - 1, z: at.z - 4 }, `${OWN}shadow_world`, "Schattentor");
  await back(`${OWN}shadow_portal`, "Schattentor");
  ok(Math.hypot(me.location.x - at.x, me.location.z - at.z) < 5, `Schattentor zurück: am Siegelkreis (${here()})`);
  seal.data.center = old;

  // ---- Gezeitentor
  const q = { x: at.x + 6, y: at.y + 1, z: at.z - 12 };
  frame("tide_stone_bricks", q.x, q.y, q.z, 3, 4);
  me.teleport({ x: q.x + 1.5, y: at.y, z: q.z + 3.5 }, { rotation: { x: 0, y: 180 } });
  me.getComponent("minecraft:inventory").container.setItem(0, new ItemStack("minecraft:heart_of_the_sea"));
  await wait(5);
  await act("useOnBlock", 0, { x: q.x + 1, y: q.y - 1, z: q.z }, 1);
  await wait(10);
  equal(dimension.getBlock({ x: q.x + 1, y: q.y, z: q.z })?.typeId, `${OWN}tide_gate`, "Gezeitentor geweckt");
  await enter({ x: q.x + 1, y: q.y, z: q.z }, `${OWN}urmeer`, "Gezeitentor", 90);
  await back(`${OWN}tide_gate`, "Gezeitentor");
  void system;
  void world;
}, { seconds: 600 });
