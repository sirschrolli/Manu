// Was bleibt nach dem Bauen am Boden liegen? Jeder Gegenstand, der dabei abfällt (Samen, Blumen, Setzlinge …), liegt fünf Minuten da, sobald jemand hinkommt:
// Hunderte davon kosten jedes Gerät mehr als das ganze Bauwerk.   TESTS=liegt_herum … 420
import { world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { SITES } from "../../world/generated/sites.js";
import { watchBuilding } from "../../world/load.js";
import { nearest, realize } from "../../world/plan.js";

const KINDS = ["village_timber", "village_clay", "village_nordic", "realm_castle", "labyrinth", "charcoal_camp", "graveyard", "sunken_temple", "coral_palace", "nature_dragon_lair", "ice_dragon_lair", "dwarf_hall"];
probe("liegt herum", async ({ ok, dimension, wait }) => {
  let phase = "", counts = new Map();
  watchBuilding(text => (phase = text.split(" ")[0]));
  const heard = world.afterEvents.entitySpawn.subscribe(({ entity }) => {
    if (!entity.isValid || entity.typeId !== "minecraft:item") return;
    const what = `${phase}: ${entity.getComponent("minecraft:item")?.itemStack.typeId.replace(/^\w+:/, "")}`;
    counts.set(what, (counts.get(what) ?? 0) + 1);
  });
  const start = Date.now();
  let most = 0, n = 0;
  for (const kind of KINDS.filter(k => SITES[k])) {
    if (Date.now() - start > 330000) break;
    counts = new Map();
    const goal = await nearest(kind, dimension, { x: 300, y: 64, z: 300 }), place = goal && (await realize(goal));
    if (!place?.standing) {
      console.warn(`[KAW] MESS ${kind}: steht nicht`);
      continue;
    }
    await wait(5);
    const sum = [...counts.values()].reduce((a, b) => a + b, 0);
    n++;
    // (ein paar Setzlinge vom letzten Laub sind normal, dutzende nicht)
    most = Math.max(most, sum);
    ok(sum < 40, `${kind}: ${sum} Gegenstände blieben liegen`);
    console.warn(`[KAW] MESS ${kind}/${place.entry.v}: ${sum} Gegenstände – ${[...counts].sort((a, b) => b[1] - a[1]).slice(0, 14).map(([k, n]) => `${n} ${k}`).join(", ")}`);
  }
  world.afterEvents.entitySpawn.unsubscribe(heard);
  ok(n > 0, "nichts gebaut");
  console.warn(`[KAW] MESS ${n} Bauwerke, höchstens ${most} Gegenstände an einem`);
}, { seconds: 400 });
