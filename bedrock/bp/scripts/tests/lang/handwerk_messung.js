// Messung für die Prüfer (keine Probe, die etwas verlangt): Was sieht ein Script am Rand des geladenen Landes? Gibt `getBlock` dort einen Block ohne Kennung, verlieren Bücher ihre Einträge
// (Leuchtfeuer, Lavakruste, Blöcke auf Zeit). Und überlebt ein mit `scheduleNamedTick` bestellter Augenblick, dass sein Land dazwischen entladen wird (Bovist, geheimer Hebel, Sprungfeder)?
import { system } from "@minecraft/server";
import { withArea } from "../../boss/core/area.js";
import { puff } from "../../blocks/touch.js";
import { probe } from "../lib/probe.js";

const say = (...parts) => console.warn(`[KAW] MESSUNG ${parts.map(p => (typeof p === "string" ? p : JSON.stringify(p))).join(" ")}`);

probe("handwerk_messung", async ({ ok, player, dimension, at, wait }) => {
  await player();
  const far = { x: at.x + 600, y: at.y, z: at.z }, look = () => {
    let loaded, block, id, air, error = "";
    try {
      loaded = dimension.isChunkLoaded(far);
      block = dimension.getBlock(far);
      id = block?.typeId;
      air = block?.isAir;
    } catch (e) {
      error = String(e).slice(0, 80);
    }
    return [loaded, !!block, id ?? "–", air ?? "–", error].join(" ");
  };
  let last;
  const follow = (when, ticks) => {
    let i = 0;
    const id = system.runInterval(() => {
      const now = look();
      if (now !== last) say(when, `Tick ${i}`, "geladen/Block/Kennung/Luft:", now);
      last = now;
      if (++i > ticks) system.clearRun(id);
    }, 1);
  };
  follow("Laden", 200);
  await withArea(dimension, far, 24, async () => {
    dimension.getBlock({ ...far, y: far.y - 1 }).setType("minecraft:stone");
    dimension.getBlock(far).setType("kingdomsatwar:puffball");
    await wait(10);
    puff(dimension.getBlock(far));
    say("Bovist", dimension.getBlock(far).permutation.getState("kaw:puffed"));
  });
  follow("Entladen", 400);
  await wait(420);
  follow("Wieder laden", 200);
  await withArea(dimension, far, 24, async () => {
    const seen = [];
    for (let i = 0; i < 28; i++) {
      seen.push(dimension.getBlock(far)?.permutation.getState("kaw:puffed"));
      await wait(10);
    }
    say("Bovist nach dem Laden, alle zehn Ticks:", seen);
    ok(seen.at(-1) === false, "ein Bovist bleibt nach dem Entladen für immer geplatzt");
    dimension.getBlock(far).setType("minecraft:air");
  });
}, { seconds: 150 });
