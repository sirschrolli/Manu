// Der Rückweg nach Tod, Abmelden und Neustart: Wer im Feenreich stirbt, erwacht daheim ohne fremden Dunst und findet durch dasselbe Tor an dieselbe Stelle;
// wer mitten in der Reise geht, hinterlässt nichts; und nach einem Neustart des Servers führt das Tor noch immer dorthin. (hält den Server einmal an: „NEUSTART“)
import { system, world } from "@minecraft/server";
import { isFirm } from "../../world/ground.js";
import { work } from "../../world/pace.js";
import { travelling } from "../../worlds/arrive.js";
import { allGates } from "../../worlds/gates.js";
import { faeGate } from "../../worlds/masonry.js";
import { probe } from "../lib/probe.js";

const KEY = "kaw_probe:heim", FAE = "kingdomsatwar:fae_realm", OVER = "minecraft:overworld";
const flat = (a, b) => Math.hypot(a.x - b.x, a.z - b.z);
const foreign = player => player.fogSettings.getStack().filter(f => f.includes("land_"));

probe("Der Weg nach Hause", async ({ ok: check, player, dimension, at, wait }) => {
  // (was vor dem Neustart schiefging, zählte sonst niemand)
  const before = [], ok = (is, text) => (is || before.push(text), check(is, text)), equal = (is, wanted, text) => ok(JSON.stringify(is) === JSON.stringify(wanted), `${text}: ${JSON.stringify(is)} statt ${JSON.stringify(wanted)}`);
  const saved = world.getDynamicProperty(KEY), base = { x: at.x, y: at.y, z: at.z }, veil = { x: at.x + 0.5, y: at.y, z: at.z + 0.5 }, aside = { x: at.x + 5.5, y: at.y, z: at.z + 5.5 };
  const through = async me => {
    me.teleport(aside, { dimension });
    await wait(12);
    me.teleport(veil);
    for (let i = 0; i < 900 && !(me.dimension.id === FAE && !travelling(me)); i++) await wait(1);
    return me.dimension.id === FAE ? { ...me.location } : undefined;
  };
  await work(faeGate(dimension, base, "x", "minecraft:stone_bricks"), "Feentor");
  if (saved === undefined) {
    const { me, act: own } = await player({ at: aside }), first = await through(me);
    if (!ok(first, "kommt nicht im Feenreich an")) return;
    ok(foreign(me).length === 1, `im Feenreich ${foreign(me).length} Schichten Dunst`);
    const gates = allGates().fae.length;
    me.kill();
    await wait(20);
    await own("respawn");                                     // (ein simulierter Spieler erwacht nicht von selbst)
    for (let i = 0; i < 200 && !(me.isValid && me.dimension.id === OVER && me.getComponent("minecraft:health").currentValue > 0); i++) await wait(1);
    equal(me.dimension.id, OVER, "erwacht nach dem Tod daheim");
    await wait(40);
    ok(me.isOnGround && me.getComponent("minecraft:health").currentValue > 15, `daheim nicht heil auf dem Boden (${JSON.stringify(me.location)})`);
    equal(foreign(me), [], "fremder Dunst nach dem Tod");
    const again = await through(me);
    ok(again && flat(again, first) < 3, `nach dem Tod an anderer Stelle (${again && flat(again, first).toFixed(1)})`);
    equal(allGates().fae.length, gates, "neue Tore nach dem Tod");
    // einer geht mitten im Dunkeln
    const { me: gone, act } = await player({ at: aside });
    gone.teleport(veil);
    for (let i = 0; i < 200 && !travelling(gone); i++) await wait(1);
    ok(travelling(gone), "ist nicht unterwegs");
    const id = gone.id;
    await act("leave");
    await wait(100);
    ok(!travelling({ id }), "der Gegangene gilt noch als unterwegs");
    world.setDynamicProperty(KEY, JSON.stringify({ first, gates, before }));
    console.warn(`[KAW] Vor dem Neustart schlecht: ${JSON.stringify(before)}`);
    await wait(60);
    console.warn("[KAW] NEUSTART");
    return void (await wait(600));
  }
  world.setDynamicProperty(KEY, undefined);
  const { first, gates, before: earlier } = JSON.parse(saved), { me } = await player({ at: aside }), from = system.currentTick, there = await through(me);
  equal(earlier, [], "vor dem Neustart");
  ok(there && flat(there, first) < 3, `nach dem Neustart an anderer Stelle (${there && flat(there, first).toFixed(1)})`);
  equal(allGates().fae.length, gates, "neue Tore nach dem Neustart");
  const below = me.dimension.getBlock({ x: me.location.x, y: me.location.y - 0.3, z: me.location.z });
  ok(below && isFirm(below), `steht nach dem Neustart auf ${below?.typeId}`);
  console.warn(`[KAW] Nach dem Neustart drüben nach ${((system.currentTick - from) / 20).toFixed(1)} s`);
}, { seconds: 200 });
