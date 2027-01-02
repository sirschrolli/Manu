// Blöcke auf Zeit (Eis, Dornen, Netze der Bosse): Danach steht wieder da, was vorher war – nur was jemand inzwischen selbst dorthin gesetzt hat, bleibt stehen.
import { placeFor } from "../boss/core/temp.js";
import { probe } from "./lib/probe.js";

probe("auf_zeit", async ({ equal, dimension, at, wait }) => {
  const spot = i => ({ x: at.x + 2 + i * 2, y: at.y, z: at.z + 4 }), ids = () => [0, 1, 2, 3].map(i => dimension.getBlock(spot(i))?.typeId.replace("minecraft:", ""));
  dimension.setBlockType({ ...spot(1), y: at.y - 1 }, "minecraft:grass_block");
  dimension.setBlockType(spot(1), "minecraft:short_grass");
  equal([0, 1, 2, 3].map(i => placeFor(dimension, spot(i), "minecraft:packed_ice", 30)), [true, true, true, true], "gesetzt");
  await wait(5);
  equal(ids(), ["packed_ice", "packed_ice", "packed_ice", "packed_ice"], "steht");
  dimension.setBlockType(spot(2), "minecraft:cobblestone");       // hier hat jemand das Eis durch seinen eigenen Stein ersetzt
  dimension.setBlockType(spot(3), "minecraft:air");               // hier nur zerschlagen
  await wait(45);
  equal(ids(), ["air", "short_grass", "cobblestone", "air"], "danach");
  for (let i = 0; i < 4; i++) dimension.setBlockType(spot(i), "minecraft:air");
}, { seconds: 20 });
