// Liegt in den Truhen der Bauwerke, die der Weltgenerator setzt, wirklich Beute? Je Truhe: von welcher Seite sie sich öffnen lässt und was danach darin ist.   TESTS=truhen … 500
import { BlockVolume, world } from "@minecraft/server";
import { probe } from "../lib/probe.js";
import { tempo } from "../../world/climate.js";
import { seek } from "../../world/grid.js";
import { withLoaded } from "../../world/load.js";
import { work } from "../../world/pace.js";
import { placesNear } from "../../world/places.js";

const say = text => console.warn(`[KAW] MESS ${text}`);
const KINDS = ["fire_mage_tower", "earth_mage_tower", "graveyard", "witch_tree", "robber_castle", "crypt", "frost_grotto", "senn_hut"];
probe("Truhen", async ({ ok, player, wait }) => {
  const { me, act } = await player({ name: "Finder" }), dimension = world.getDimension("overworld");
  me.addEffect("resistance", 99999, { amplifier: 5, showParticles: false });
  dimension.runCommand("gamerule domobspawning false");
  tempo.rest = 0;
  for (const kind of KINDS) {
    const told = await work(seek(dimension, kind, { x: 5000, z: 5000 }, 7000), "Suche");
    if (!told) {
      say(`${kind}: nirgends`);
      continue;
    }
    const { box } = told;
    await withLoaded(dimension, { x0: box.x0 - 16, z0: box.z0 - 16, x1: box.x1 + 16, z1: box.z1 + 16 }, async () => {
      for (let i = 0; i < 40 && !placesNear(dimension, told, 60, kind).length; i++) await wait(5);
      await wait(40);
      let full = 0, all = 0;
      for (let y = -64; y < 256; y += 32) {
        for (const at of [...dimension.getBlocks(new BlockVolume({ x: box.x0, y, z: box.z0 }, { x: box.x1, y: y + 31, z: box.z1 }), { includeTypes: ["minecraft:chest"] }, true).getBlockLocationIterator()]) {
          const count = () => { const bag = dimension.getBlock(at)?.getComponent("minecraft:inventory")?.container; return bag ? bag.size - bag.emptySlotsCount : "kein Behälter"; };
          const id = (x, y, z) => dimension.getBlock({ x: at.x + x, y: at.y + y, z: at.z + z })?.typeId.split(":")[1], before = count(), tries = [];
          all++;
          for (const [dx, dz, face] of [[0, 1, "South"], [0, -1, "North"], [1, 0, "East"], [-1, 0, "West"]]) {
            if (!dimension.getBlock({ x: at.x + dx, y: at.y, z: at.z + dz })?.isAir || !dimension.getBlock({ x: at.x + dx, y: at.y + 1, z: at.z + dz })?.isAir) continue;
            me.teleport({ x: at.x + dx + 0.5, y: at.y, z: at.z + dz + 0.5 }, { facingLocation: { x: at.x + 0.5, y: at.y + 0.5, z: at.z + 0.5 } });
            await wait(10);
            const { x, y, z } = me.location, said = await act("interactBlock", at, face);
            await wait(10);
            tries.push(`${face} ${JSON.stringify(said)} von ${(x - at.x).toFixed(1)}/${(y - at.y).toFixed(1)}/${(z - at.z).toFixed(1)} -> ${count()}`);
            if (count()) break;
          }
          if (count() > 0) full++;
          say(`${kind} ${at.x},${at.y},${at.z}: oben ${id(0, 1, 0)} unten ${id(0, -1, 0)} N ${id(0, 0, -1)} S ${id(0, 0, 1)} O ${id(1, 0, 0)} W ${id(-1, 0, 0)}; vorher ${before}; ${tries.join("; ") || "keine freie Seite"}`);
        }
        await wait(1);
      }
      ok(full === all, `${kind}/${told.variant}: ${full} von ${all} Truhen haben Beute`);
    }, "probe");
  }
}, { seconds: 480 });
