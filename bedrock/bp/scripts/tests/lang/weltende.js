// Was weiß der Spielstand eines Spielers, wenn die Welt zugeht, während er darin steht (im eigenen Spiel jedes Mal, auf einem Realm, wenn er anhält)? Gemessen am 27.12.2026: Das Spiel meldet dann
// nicht mehr, dass er geht (`playerLeave`), nur noch, dass die Welt zugeht (`shutdown`). Was erst beim Gehen gesichert wird, ist also fort – so ging der eben getrunkene Trank verloren, und wer
// versteinert war, kam nie mehr vom Fleck. Hält den Server einmal an („NEUSTART“); allein laufen lassen.
import { StructureSaveMode, system, world } from "@minecraft/server";
import { give } from "../../core/effects.js";
import { petrify } from "../../mobs/stone.js";
import { probe } from "../lib/probe.js";

const NOTE = "kaw:probe_weltende", KEY = "kaw:effects";
let me, heard;
// (zuletzt angemeldet: Es sieht, was die anderen noch geschrieben haben)
system.run(() => {
  world.beforeEvents.playerLeave.subscribe(() => me && (heard += " er geht;"));
  system.beforeEvents.shutdown.subscribe(() => me && world.setDynamicProperty(NOTE, `${heard} die Welt geht zu; im Spielstand ${me.getDynamicProperty(KEY)}`));
});

probe("Weltende: was gesichert ist", async ({ ok, player, wait }) => {
  if (world.structureManager.get(NOTE)) {
    world.structureManager.delete(NOTE);
    const seen = world.getDynamicProperty(NOTE);
    console.warn(`[KAW] WELTENDE ${seen}`);
    ok(/"petrified":\[\d+,0\]/.test(seen), `versteinert, steht aber nicht im Spielstand: ${seen}`);
    ok(/"stone_skin":\[5\d\d\d,0\]/.test(seen), `der eben getrunkene Trank steht nicht im Spielstand: ${seen}`);
    return void world.setDynamicProperty(NOTE, undefined);
  }
  const { me: one } = await player();
  await wait(20);
  world.structureManager.createEmpty(NOTE, { x: 1, y: 1, z: 1 }, StructureSaveMode.World);
  give(one, "stone_skin", 6000);
  petrify(one);
  await wait(2);
  [me, heard] = [one, ""];
  console.warn("[KAW] NEUSTART");
  await wait(200);
}, { seconds: 60 });
