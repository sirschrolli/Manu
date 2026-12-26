// In einer Welt aus 1.0.4 fehlt manchem Tiefen Kerker alles, was unter der Erde liegt (anchors.js: `hollowed`). Wird er wieder ganz, sobald niemand hinsieht – und bleibt er, wie er
// ist, wenn dort unten schon jemand gebaut hat? Hier wird der Keller zugeschüttet und das Land für alt erklärt.      TESTS=kellerlos … 420
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { awake } from "../lib/wach.js";
import { eagerly } from "../../world/climate.js";
import { isFresh } from "../../world/era.js";
import { PUZZLE } from "../../world/generated/puzzle.js";
import { seek } from "../../world/grid.js";
import { watchBuilding, withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { cellPlaces } from "../../world/places.js";
import { marksOf, missing, stands } from "../../world/torn.js";
import { mendNow } from "../../world/yard.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
probe("Haus ohne Keller", async ({ ok, player, dimension, wait }) => {
  const steps = [], seen = new Set(), { me } = await player({ mode: "Creative" }), go = awake(me);
  watchBuilding(text => /Keller|unten war|baue nach|nachgebaut/.test(text) && steps.push(text));
  for (const lived of [false, true]) {
    const told = await eagerly(work(seek(dimension, "deep_dungeon", { x: 0, z: 0 }, 9000, f => !seen.has(`${f.cx},${f.cz}`)), "Suche"));
    if (!ok(told, "ein Tiefer Kerker")) return;
    seen.add(`${told.cx},${told.cz}`);
    const b = told.box, find = () => [...cellPlaces("overworld", told.cx, told.cz)].find(place => place.kind === "deep_dungeon" && place.standing), wide = { x0: b.x0 - 16, z0: b.z0 - 16, x1: b.x1 + 16, z1: b.z1 + 16 };
    me.teleport({ x: b.x1 + 700, y: 200, z: b.z0 });
    await withLoaded(dimension, wide, async () => {
      for (let i = 0; i < 60 && !(find() && !find().entry.f); i++) await wait(10);
      const place = find();
      if (!ok(place, "er steht im Verzeichnis")) return;
      const { box, entry } = place;
      for (let cx = box.x0 >> 4; cx <= box.x1 >> 4; cx++) for (let cz = box.z0 >> 4; cz <= box.z1 >> 4; cz++) {
        const from = { x: Math.max(box.x0, cx * 16), z: Math.max(box.z0, cz * 16) }, to = { x: Math.min(box.x1, cx * 16 + 15), z: Math.min(box.z1, cz * 16 + 15) };
        dimension.fillBlocks(new BlockVolume({ ...from, y: box.y0 }, { ...to, y: place.y - 2 }), "minecraft:stone");
        const mark = dimension.getBlock({ x: cx * 16 + PUZZLE.edition, y: -64, z: cz * 16 + 4 });
        mark.setPermutation(mark.permutation.withState("infiniburn_bit", false));
        ok(isFresh(dimension, cx, cz) === false, `${cx},${cz} gilt als alt`);
        await wait(2);
      }
      const x = Math.floor((box.x0 + box.x1) / 2), z = Math.floor((box.z0 + box.z1) / 2);
      if (lived) for (const [dx, id] of [[0, "chest"], [1, "crafting_table"], [2, "torch"]]) dimension.setBlockType({ x: x + dx, y: place.y - 20, z }, `minecraft:${id}`);
      entry.t = 1;
      entry.e = 1;
      place.save();
    }, "probe");
    const place = find(), { box } = place, count = async () => {
      const marks = await work(marksOf(place, -1), "Spuren");
      return [[...marks.values()].filter(list => !missing(stands(dimension, list) ?? 0, list)).length, marks.size];
    };
    // (erst nah heran: Dort fällt es auf; dann so weit fort, dass der Bauhof anfängt)
    await go({ x: (box.x0 + box.x1) / 2, y: 200, z: (box.z0 + box.z1) / 2 });
    for (let i = 0; i < 30 && place.entry.t; i++) await wait(10);
    ok(place.entry.u === 1, `es fällt auf (${JSON.stringify([place.entry.t, place.entry.u, place.entry.c])})`);
    await go({ x: box.x1 + 110, y: 200, z: (box.z0 + box.z1) / 2 });
    for (let i = 0; i < 60 && place.entry.u; i++) await wait(20);
    // (ist der Server beschäftigt, wartet der Bauhof bis zu drei Minuten auf einen ruhigen Augenblick)
    if (place.entry.u) say(`der Bauhof wartet noch: ${await mendNow(place) ? "jetzt gleich" : "nein"}`);
    await withLoaded(dimension, wide, async () => {
      // (die Treppenecken kommen zuletzt, sobald alles geladen ist)
      await go({ x: (box.x0 + box.x1) / 2, y: 200, z: (box.z0 + box.z1) / 2 });
      for (let i = 0; i < 40 && place.entry.f; i++) await wait(10);
      const [right, all] = await count(), chest = dimension.getBlock({ x: Math.floor((box.x0 + box.x1) / 2), y: place.y - 20, z: Math.floor((box.z0 + box.z1) / 2) })?.typeId;
      say(`${told.x},${place.y},${told.z}: unten stimmen ${right} von ${all} Chunks; ${steps.splice(0).join(" | ")}`);
      if (lived) ok(!right && chest === "minecraft:chest", `was dort unten jemand gebaut hat, bleibt (${right} von ${all}, ${chest})`);
      else ok(right === all && all > 0, `der Keller ist wieder da (${right} von ${all})`);
      ok(!place.entry.u && !place.entry.f, `nichts mehr zu tun (${JSON.stringify([place.entry.u, place.entry.f])})`);
    }, "probe");
  }
  go.end();
  watchBuilding(undefined);
}, { seconds: 400 });
