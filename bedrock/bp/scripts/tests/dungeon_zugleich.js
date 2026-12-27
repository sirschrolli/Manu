// Zwei greifen im selben Augenblick nach demselben: Es gibt es nur einmal.
import { BlockPermutation } from "@minecraft/server";
import { take } from "../dungeon/temple.js";
import { probe } from "./lib/probe.js";

const IDOL = "kingdomsatwar:golden_idol";
const count = me => {
  const bag = me.getComponent("minecraft:inventory").container;
  return Array.from({ length: bag.size }, (_, i) => bag.getItem(i)).filter(stack => stack?.typeId === IDOL).reduce((sum, stack) => sum + stack.amount, 0);
};

probe("Tempel: zwei greifen nach dem Idol", async ({ equal, player, dimension, at, wait }) => {
  const pair = [(await player({ name: "Hand_a" })).me, (await player({ name: "Hand_b" })).me], spot = { x: at.x + 4, y: at.y, z: at.z + 4 };
  dimension.setBlockPermutation(spot, BlockPermutation.resolve(IDOL, { "kaw:armed": false }));
  // (so kommen zwei Griffe im selben Tick an: Das Spiel meldet beide, erst dann läuft das erste Script)
  const block = dimension.getBlock(spot);
  for (const me of pair) take(block, me);
  await wait(5);
  equal([pair.reduce((sum, me) => sum + count(me), 0), dimension.getBlock(spot)?.typeId], [1, "minecraft:air"], "Idole im Gepäck, Block danach");
}, { seconds: 30 });
