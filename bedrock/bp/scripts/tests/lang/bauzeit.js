// Wie lange dauern Dorf, Burg und Drachennest, wenn jemand 230 oder 90 Blöcke weit weg steht?   TESTS=bauzeit … 480
import { on } from "../../core/bus.js";
import { probe } from "../lib/probe.js";
import { watchBuilding } from "../../world/load.js";
import { nearest, prepareUnique, realize } from "../../world/plan.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
/** Wann mit einer Art begonnen wurde */
const begun = new Map();
let heard = () => undefined;
on("place_built", ({ place }) => heard(place));

probe("Bauzeit", async ({ ok, player, dimension }) => {
  const { me } = await player({ mode: "Creative" });
  await prepareUnique();
  watchBuilding(text => {
    const [word, kind] = text.split(" ");
    if (word === "baue") begun.set(kind, Date.now());
  });
  for (const kind of ["village_timber", "village_nordic", "realm_castle", "nature_dragon_lair", "ice_dragon_lair", "labyrinth"]) {
    for (const far of kind.includes("lair") ? [90] : [230, 90]) {
      const goal = await nearest(kind, dimension, { x: -4000 + far * 20, y: 64, z: 4000 });
      if (!goal || goal.standing) continue;
      me.teleport({ x: goal.x + far, y: 150, z: goal.z });
      const from = Date.now();
      let stood;
      heard = place => {
        if (place.kind === kind) stood ??= Date.now();
      };
      const place = await realize(goal);
      const s = ms => (ms / 1000).toFixed(0);
      say(`Bauzeit ${kind}, jemand in ${far} Blöcken: steht nach ${stood ? s(stood - from) : "?"} s (vom ersten Block ${s(stood - begun.get(kind))} s), samt Umgebung nach ${s(Date.now() - from)} s${place?.standing ? "" : " – STEHT NICHT"}`);
      ok(place?.standing, `${kind} steht nicht: ${JSON.stringify(place?.entry)}`);
    }
  }
  heard = () => undefined;
  ok(true, "gemessen");
}, { seconds: 420 });
